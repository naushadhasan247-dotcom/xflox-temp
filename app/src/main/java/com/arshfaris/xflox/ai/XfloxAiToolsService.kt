package com.arshfaris.xflox.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "XfloxAiToolsService"
private const val MODEL_STEP_TIMEOUT_MS = 25_000L
private const val FINAL_MODEL_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_AUDIO_BYTES = 14 * 1024 * 1024
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:404|429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "not found",
    "is not supported"
)

class XfloxAiToolsService {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val firebaseGeneralChain: List<GenerativeModel> by lazy {
        XaiSupportService.GEMINI_CHAT_MODEL_CHAIN.mapIndexed { index, modelName ->
            val level = if (index == XaiSupportService.GEMINI_CHAT_MODEL_CHAIN.lastIndex) {
                ThinkingLevel.MINIMAL
            } else {
                ThinkingLevel.LOW
            }
            createGeneralModel(modelName = modelName, level = level)
        }
    }

    private val smartRepliesSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(description = "A concise natural chat reply under 8 words"),
                description = "Exactly 3 distinct natural reply options matching the conversation language and tone"
            )
        )
    )

    private fun smartRepliesConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartRepliesSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val firebaseRepliesChain: List<GenerativeModel> by lazy {
        XaiSupportService.GEMINI_CHAT_MODEL_CHAIN.mapIndexed { index, modelName ->
            val level = if (index == XaiSupportService.GEMINI_CHAT_MODEL_CHAIN.lastIndex) {
                ThinkingLevel.MINIMAL
            } else {
                ThinkingLevel.LOW
            }
            Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = smartRepliesConfig(level)
            )
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message ||
                XaiSupportService.isKeyRejectedHttpError(400, message) ||
                NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
            ) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        val rawLower = e.message.orEmpty().lowercase()
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(rawLower) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in rawLower }
    }

    private suspend fun callGeminiRestWithKeyFallback(
        parts: JSONArray,
        responseMimeType: String? = null
    ): String = withContext(Dispatchers.IO) {
        val apiKeys = AppConfig.GEMINI_API_KEYS
        if (apiKeys.isEmpty()) {
            throw IllegalStateException("No Gemini API key configured.")
        }
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", parts)
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.65)
                    put("maxOutputTokens", 1024)
                    if (!responseMimeType.isNullOrBlank()) {
                        put("responseMimeType", responseMimeType)
                    }
                }
            )
        }

        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        var lastError: Exception? = null

        for ((keyIndex, apiKey) in apiKeys.withIndex()) {
            val keyLabel = if (keyIndex == 0) "GEMINI_API_KEY" else "GEMINI_API_KEY_${keyIndex + 1}"
            for (modelName in XaiSupportService.GEMINI_CHAT_MODEL_CHAIN) {
                currentCoroutineContext().ensureActive()
                val request = Request.Builder()
                    .url("$GEMINI_API_BASE/$modelName:generateContent")
                    .addHeader("x-goog-api-key", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                try {
                    var rejectedKey = false
                    httpClient.newCall(request).execute().use { response ->
                        val rawBody = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val parsedErr = runCatching {
                                JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
                            }.getOrDefault("").ifBlank { "HTTP ${response.code}" }

                            if (XaiSupportService.isKeyRejectedHttpError(response.code, parsedErr)) {
                                Log.w(TAG, "$keyLabel rejected on $modelName; moving to backup key")
                                lastError = IllegalStateException(parsedErr)
                                rejectedKey = true
                                return@use
                            }
                            if (XaiSupportService.isModelFallbackHttpStatus(response.code, parsedErr)) {
                                Log.w(TAG, "$keyLabel $modelName returned HTTP ${response.code}; switching model")
                                lastError = IllegalStateException(parsedErr)
                                return@use
                            }
                            throw IllegalStateException(parsedErr)
                        }
                        val txt = extractTextFromGeminiJson(rawBody)
                        if (txt.isNotBlank()) {
                            return@withContext txt
                        }
                        lastError = IllegalStateException("Gemini returned empty output.")
                    }
                    if (rejectedKey) break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "$keyLabel $modelName failed; switching fallback", e)
                }
            }
        }
        throw lastError ?: IllegalStateException("All Gemini keys & models failed.")
    }

    private fun extractTextFromGeminiJson(rawBody: String): String = runCatching {
        val parts = JSONObject(rawBody)
            .optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return@runCatching ""
        buildString {
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (t.isNotEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(t)
                }
            }
        }.trim()
    }.getOrDefault("")

    private suspend fun <T> runWithFallback(
        models: List<GenerativeModel> = firebaseGeneralChain,
        block: suspend (GenerativeModel) -> T
    ): T {
        var lastError: Exception? = null
        for ((index, model) in models.withIndex()) {
            val timeoutMs = if (index == models.lastIndex) FINAL_MODEL_TIMEOUT_MS else MODEL_STEP_TIMEOUT_MS
            try {
                return withTimeout(timeoutMs) { block(model) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "AI Tools model #${index + 1} timed out; failing over", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e) || index == models.lastIndex) {
                    throw e
                }
                lastError = e
                Log.w(TAG, "AI Tools model #${index + 1} failed transiently; failing over", e)
            }
        }
        throw lastError ?: IllegalStateException("All AI Tools fallback models failed.")
    }

    suspend fun generateCaptionAndHashtags(
        context: Context,
        mediaUri: Uri,
        isVideo: Boolean,
        destinationLabel: String,
        filterName: String
    ): Result<String> = try {
        val bitmap = if (!isVideo) loadScaledBitmap(context, mediaUri, 960) else null
        val promptText = if (bitmap != null) {
            "Write a short, engaging social media caption (1-2 lines max, natural vibe) plus 4 to 5 trending hashtags for this photo being shared to $destinationLabel (filter: $filterName). Return ONLY the caption followed by hashtags, no quotes or extra labels."
        } else {
            "Write a short, catchy social media caption (1-2 lines max) plus 4 to 5 trending hashtags for a $destinationLabel video clip (visual filter style: $filterName). Return ONLY the caption and hashtags, no quotes or markdown."
        }

        val generated = try {
            if (AppConfig.isGeminiConfigured()) {
                val restParts = JSONArray().apply {
                    if (bitmap != null) {
                        val baos = ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                        put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", "image/jpeg")
                                    .put("data", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
                            )
                        )
                    }
                    put(JSONObject().put("text", promptText))
                }
                callGeminiRestWithKeyFallback(restParts)
            } else {
                ""
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }.ifBlank {
            runWithFallback { model ->
                val requestContent = content {
                    if (bitmap != null) {
                        image(bitmap)
                    }
                    text(promptText)
                }
                val buffer = StringBuilder()
                model.generateContentStream(requestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }
        }
        bitmap?.recycle()

        if (generated.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty caption. Please try again."))
        } else {
            Result.success(generated.take(220))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Caption generation timed out", e)
        Result.failure(IllegalStateException("Caption generation timed out. Check connection and try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Caption generation failed", e)
        Result.failure(e)
    }

    suspend fun translateChatMessage(
        text: String,
        preferredLanguageLabel: String = ""
    ): Result<String> {
        val clean = text.trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Message is empty"))
        }
        return try {
            val targetHint = if (preferredLanguageLabel.contains("Hindi", ignoreCase = true)) {
                "If the message is in English, translate it into natural conversational Hindi (Devanagari). If it is already Hindi or Hinglish, translate it into clear natural English."
            } else {
                "Detect the language automatically: if the message is in Hindi/Hinglish/Urdu/other non-English language, translate into clear natural English; if it is in English, translate into natural Hindi (Devanagari)."
            }
            val prompt = "$targetHint Return ONLY the translated text without quotes or commentary.\n\nMessage:\n$clean"

            val translated = try {
                if (AppConfig.isGeminiConfigured()) {
                    callGeminiRestWithKeyFallback(
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                } else {
                    ""
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }.ifBlank {
                runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString().trim()
                }
            }
            if (translated.isBlank()) {
                Result.failure(IllegalStateException("Translation returned empty output."))
            } else {
                Result.success(translated)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(IllegalStateException("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun transcribeVoiceNote(audioUrl: String): Result<String> {
        if (audioUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("Voice note URL missing"))
        }
        return try {
            val (bytes, mimeType) = downloadAudioBytes(audioUrl)
            val transcript = try {
                if (AppConfig.isGeminiConfigured()) {
                    val restParts = JSONArray().apply {
                        put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", mimeType)
                                    .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                            )
                        )
                        put(
                            JSONObject().put(
                                "text",
                                "Transcribe the spoken audio accurately in its original language (Hindi, Hinglish, or English). Return ONLY the transcript text."
                            )
                        )
                    }
                    callGeminiRestWithKeyFallback(restParts)
                } else {
                    ""
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }.ifBlank {
                val promptContent = content {
                    inlineData(bytes, mimeType)
                    text("Transcribe the spoken audio accurately in its original language (Hindi, Hinglish, or English). Return ONLY the transcript text.")
                }
                runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(promptContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString().trim()
                }
            }
            if (transcript.isBlank()) {
                Result.failure(IllegalStateException("Could not detect clear speech in this voice note."))
            } else {
                Result.success(transcript)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Voice transcription timed out", e)
            Result.failure(IllegalStateException("Voice transcription timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice transcription failed", e)
            Result.failure(e)
        }
    }

    suspend fun suggestSmartReplies(
        recentMessages: List<Pair<Boolean, String>>,
        peerName: String
    ): Result<List<String>> {
        if (recentMessages.isEmpty()) {
            return Result.failure(IllegalArgumentException("Send or receive a message first to get smart replies"))
        }
        return try {
            val transcript = recentMessages.takeLast(6).joinToString("\n") { (isMine, msgText) ->
                val who = if (isMine) "Me" else peerName.ifBlank { "Friend" }
                "$who: ${msgText.take(140)}"
            }
            val prompt = "Based on this real chat conversation, return a JSON object {\"replies\": [\"...\", \"...\", \"...\"]} with 3 short, natural reply suggestions I can send next (match the user's language: Hindi, Hinglish, or English). Keep each reply under 7 words.\n\n$transcript"

            val jsonText = try {
                if (AppConfig.isGeminiConfigured()) {
                    callGeminiRestWithKeyFallback(
                        parts = JSONArray().put(JSONObject().put("text", prompt)),
                        responseMimeType = "application/json"
                    )
                } else {
                    ""
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }.ifBlank {
                runWithFallback(models = firebaseRepliesChain) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Smart reply model returned empty output."))
            }
            val arr = JSONObject(jsonText).optJSONArray("replies")
            val suggestions = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }.distinct().take(3)

            if (suggestions.isEmpty()) {
                Result.failure(IllegalStateException("No reply suggestions generated."))
            } else {
                Result.success(suggestions)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart replies timed out", e)
            Result.failure(IllegalStateException("Smart replies timed out. Try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart replies failed", e)
            Result.failure(e)
        }
    }

    private suspend fun downloadAudioBytes(url: String): Pair<ByteArray, String> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Could not download voice note (HTTP ${response.code})")
                }
                val body = response.body
                    ?: throw IllegalStateException("Voice note audio was empty")
                val bytes = body.bytes()
                if (bytes.isEmpty()) {
                    throw IllegalStateException("Voice note audio was empty")
                }
                if (bytes.size > MAX_INLINE_AUDIO_BYTES) {
                    throw IllegalStateException("Voice note is too large for transcription (>14MB)")
                }
                val contentType = response.header("Content-Type")
                    ?.substringBefore(";")
                    ?.trim()
                    ?.takeIf { it.startsWith("audio/") }
                    ?: when {
                        url.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg"
                        url.endsWith(".ogg", ignoreCase = true) -> "audio/ogg"
                        url.endsWith(".wav", ignoreCase = true) -> "audio/wav"
                        else -> "audio/mp4"
                    }
                bytes to contentType
            }
        }

    private suspend fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val w = info.size.width.coerceAtLeast(1)
                        val h = info.size.height.coerceAtLeast(1)
                        val scale = minOf(1f, maxDim.toFloat() / maxOf(w, h))
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, boundsOpts)
                    }
                    var sample = 1
                    val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (longest / sample > maxDim) {
                        sample *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, decodeOpts)
                    }
                } ?: return@withContext null

                val w = decoded.width
                val h = decoded.height
                if (maxOf(w, h) <= maxDim) {
                    decoded
                } else {
                    val ratio = maxDim.toFloat() / maxOf(w, h)
                    Bitmap.createScaledBitmap(
                        decoded,
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1),
                        true
                    ).also {
                        if (it !== decoded) decoded.recycle()
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
}
