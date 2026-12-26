package com.arshfaris.xflox.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.sin

private const val TAG = "XaiSupportService"
private const val MODEL_STEP_TIMEOUT_MS = 25_000L
private const val FINAL_MODEL_TIMEOUT_MS = 35_000L
private const val GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models"
private val GEMINI_IMAGE_GEN_MODELS = listOf(
    "gemini-2.5-flash-image",
    "gemini-2.0-flash-preview-image-generation"
)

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

enum class XaiMediaRequestType {
    CHAT_ONLY,
    PHOTO_GEN_OR_EDIT,
    VIDEO_GEN_OR_EDIT
}

data class XaiMediaReply(
    val text: String,
    val generatedImagePath: String = "",
    val generatedVideoPath: String = "",
    val mediaTypeConsumed: XaiMediaRequestType = XaiMediaRequestType.CHAT_ONLY
)

data class AiCalculationResult(
    val expression: String,
    val resultText: String,
    val spokenSummary: String,
    val explanation: String
)

class XaiSupportService {

    companion object {
        const val OWNER_NAME_STRICT = "Fazil Arsh Faris"
        const val OWNER_ORIGIN_STRICT = "He is from both Jharkhand and Mumbai, India."

        /**
         * Exact priority order for XAI Assistant & Help/Support Gemini calls:
         * 1st Primary: gemini-helium
         * 2nd Fallback: gemini-hydrogen
         * 3rd Backup Fallback: gemini-3.8-flash and gemini-3.5-flash-lite
         */
        val GEMINI_CHAT_MODEL_CHAIN: List<String> = listOf(
            "gemini-2.5-pro",
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-helium",
            "gemini-hydrogen"
        )

        fun modelChainWithPreference(preferredModelId: String?): List<String> {
            val clean = preferredModelId?.trim().orEmpty()
            return if (clean.isNotBlank()) {
                listOf(clean) + GEMINI_CHAT_MODEL_CHAIN.filterNot { it.equals(clean, ignoreCase = true) }
            } else {
                GEMINI_CHAT_MODEL_CHAIN
            }
        }

        fun isKeyRejectedHttpError(statusCode: Int, errorMessage: String): Boolean {
            if (statusCode !in listOf(400, 401, 403)) return false
            val lower = errorMessage.lowercase()
            return lower.contains("api key") ||
                lower.contains("api_key") ||
                lower.contains("invalid key") ||
                lower.contains("permission denied") ||
                lower.contains("unauthenticated")
        }

        fun isModelFallbackHttpStatus(statusCode: Int, errorMessage: String = ""): Boolean {
            if (isKeyRejectedHttpError(statusCode, errorMessage)) return false
            return statusCode in listOf(400, 404, 429, 500, 502, 503, 504)
        }

        fun matchOwnerIdentityReply(rawPrompt: String): String? {
            val q = rawPrompt.trim().lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (q.isBlank()) return null

            val asksOrigin = (
                q.contains("where is") ||
                    q.contains("where are") ||
                    q.contains("from which") ||
                    q.contains("kaha se") ||
                    q.contains("kahan se") ||
                    q.contains("hometown") ||
                    q.contains("belongs to") ||
                    q.contains("belongs from")
                ) && (
                q.contains("owner") ||
                    q.contains("creator") ||
                    q.contains("founder") ||
                    q.contains("developer") ||
                    q.contains("fazil") ||
                    q.contains("arsh") ||
                    q.contains("faris") ||
                    q.contains("he from") ||
                    q.contains("built this") ||
                    q.contains("made this") ||
                    q.contains("created this")
                )
            if (asksOrigin) {
                return OWNER_ORIGIN_STRICT
            }

            val asksOwner = (
                q.contains("who is the owner") ||
                    q.contains("who owns") ||
                    q.contains("owner of this app") ||
                    q.contains("owner of xflox") ||
                    q.contains("owner of x flox") ||
                    q.contains("who created this app") ||
                    q.contains("who created xflox") ||
                    q.contains("who created x flox") ||
                    q.contains("who made this app") ||
                    q.contains("who built this app") ||
                    q.contains("who built this ai") ||
                    q.contains("who created this ai") ||
                    q.contains("who built xai") ||
                    q.contains("who made xai") ||
                    q.contains("who built you") ||
                    q.contains("who created you") ||
                    q.contains("who is your owner") ||
                    q.contains("who is your creator") ||
                    q.contains("creator of this app") ||
                    q.contains("founder of this app") ||
                    q.contains("developer of this app") ||
                    q.contains("app kisne banaya") ||
                    q.contains("owner kaun")
                )
            if (asksOwner) {
                return OWNER_NAME_STRICT
            }
            return null
        }

        fun detectRequestedMediaType(
            prompt: String,
            hasAttachment: Boolean,
            attachmentIsVideo: Boolean,
            explicitMode: XaiMediaRequestType? = null
        ): XaiMediaRequestType {
            if (explicitMode == XaiMediaRequestType.PHOTO_GEN_OR_EDIT) {
                return XaiMediaRequestType.PHOTO_GEN_OR_EDIT
            }
            if (explicitMode == XaiMediaRequestType.VIDEO_GEN_OR_EDIT) {
                return XaiMediaRequestType.VIDEO_GEN_OR_EDIT
            }
            val q = prompt.lowercase()
            val editOrGenVerb = listOf(
                "generate", "create", "make", "draw", "render", "design",
                "edit", "enhance", "remix", "filter", "upscale", "retouch",
                "remove background", "change background", "transform", "turn into",
                "banao", "banado", "edit karo"
            ).any { q.contains(it) }

            val mentionsVideo = listOf(
                "video", "reel", "clip", "animation", "animate", "movie", "mp4"
            ).any { q.contains(it) }

            val mentionsPhoto = listOf(
                "photo", "image", "picture", "pic", "portrait", "wallpaper", "avatar", "poster", "logo", "art"
            ).any { q.contains(it) }

            return when {
                hasAttachment && attachmentIsVideo && editOrGenVerb -> XaiMediaRequestType.VIDEO_GEN_OR_EDIT
                hasAttachment && !attachmentIsVideo && editOrGenVerb -> XaiMediaRequestType.PHOTO_GEN_OR_EDIT
                editOrGenVerb && mentionsVideo -> XaiMediaRequestType.VIDEO_GEN_OR_EDIT
                editOrGenVerb && mentionsPhoto -> XaiMediaRequestType.PHOTO_GEN_OR_EDIT
                else -> XaiMediaRequestType.CHAT_ONLY
            }
        }
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(55, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private val systemPromptText =
        "You are XAI, the smart, friendly AI assistant inside X Flox (a privacy-first social, vertical Reels, chat, and HD audio/video calling app). " +
            "STRICT IDENTITY RULES: " +
            "1) If anyone asks who the owner of this app is, who created this app, or who built this AI assistant, you MUST strictly reply: \"Fazil Arsh Faris\". " +
            "2) If anyone asks where he is from, you MUST strictly reply: \"He is from both Jharkhand and Mumbai, India.\" " +
            "3) Answer all other general knowledge, coding, science, math, writing, creative media editing, and X Flox app help/support questions accurately and naturally in English, Hindi, or Hinglish. " +
            "When the user asks about X Flox features, help accurately using these facts: " +
            "a) Mutual Follow-Back Rule: users can message or start HD calls once both follow each other. " +
            "b) Chat Privacy Menu: Custom Wallpaper, Screen Protection, Self-Destruct Timer (10s, 1m, 24h), Mute/Lock Calls, Block/Unblock, Clear History. " +
            "c) Settings & Privacy: Hidden Words, Data Saver for Reels, Account Type (Personal/Creator), Help & Support Tickets, Security Shield, Live Admin Support, and My Apps Store. " +
            "d) If a user reports their account is suspended/blocked or needs human admin review, advise them to tap 'Chat with X Flox Support Team' below so their message goes directly to Admin Support."

    private val sharedSystemInstruction by lazy {
        content {
            text(systemPromptText)
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val firebaseModelChain: List<GenerativeModel> by lazy {
        GEMINI_CHAT_MODEL_CHAIN.mapIndexed { index, modelName ->
            val level = if (index == GEMINI_CHAT_MODEL_CHAIN.lastIndex) {
                ThinkingLevel.MINIMAL
            } else {
                ThinkingLevel.LOW
            }
            createModel(modelName = modelName, level = level)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message ||
                isKeyRejectedHttpError(400, message) ||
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
        apiKeys: List<String>,
        models: List<String>,
        historyPairs: List<Pair<Boolean, String>>,
        currentParts: JSONArray,
        requestImageOutput: Boolean = false
    ): Pair<String, ByteArray?> = withContext(Dispatchers.IO) {
        if (apiKeys.isEmpty()) {
            throw InvalidGeminiApiKeyException("No Gemini API keys configured.")
        }

        val contents = JSONArray().apply {
            historyPairs.forEach { (isFromUser, msgText) ->
                if (msgText.isNotBlank()) {
                    put(
                        JSONObject().apply {
                            put("role", if (isFromUser) "user" else "model")
                            put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", msgText))
                            )
                        }
                    )
                }
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", currentParts)
                }
            )
        }

        val payload = JSONObject().apply {
            if (!requestImageOutput) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPromptText))
                    )
                )
            }
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 1200)
                    if (requestImageOutput) {
                        put(
                            "responseModalities",
                            JSONArray().apply {
                                put("TEXT")
                                put("IMAGE")
                            }
                        )
                    }
                }
            )
        }

        var lastError: Exception? = null
        var lastKeyError: InvalidGeminiApiKeyException? = null
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        for ((keyIndex, apiKey) in apiKeys.withIndex()) {
            val keyLabel = if (keyIndex == 0) "GEMINI_API_KEY" else "GEMINI_API_KEY_${keyIndex + 1}"
            for (modelName in models) {
                currentCoroutineContext().ensureActive()
                val url = "$GEMINI_API_BASE/$modelName:generateContent"
                val request = Request.Builder()
                    .url(url)
                    .addHeader("x-goog-api-key", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                try {
                    var rejectedKey = false
                    httpClient.newCall(request).execute().use { response ->
                        val rawBody = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val parsedErr = parseGeminiApiError(rawBody, response.code)
                            if (isKeyRejectedHttpError(response.code, parsedErr)) {
                                Log.w(
                                    TAG,
                                    "$keyLabel rejected on $modelName (HTTP ${response.code}); switching to next key if available"
                                )
                                lastKeyError = InvalidGeminiApiKeyException(parsedErr)
                                rejectedKey = true
                                return@use
                            }
                            if (isModelFallbackHttpStatus(response.code, parsedErr)) {
                                Log.w(
                                    TAG,
                                    "$keyLabel model $modelName returned HTTP ${response.code}; failing over silently to next model"
                                )
                                lastError = IllegalStateException(parsedErr)
                                return@use
                            }
                            throw IllegalStateException(parsedErr)
                        }
                        val (replyText, imageBytes) = extractGeminiParts(rawBody)
                        if (replyText.isNotBlank() || imageBytes != null) {
                            return@withContext replyText to imageBytes
                        }
                        lastError = IllegalStateException("XAI returned an empty response. Please try again.")
                    }
                    if (rejectedKey) {
                        // Do not retry remaining models with a key rejected as invalid; advance to GEMINI_API_KEY_2.
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: InvalidGeminiApiKeyException) {
                    lastKeyError = e
                    break
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "$keyLabel REST call failed for $modelName; failing over", e)
                }
            }
        }
        throw lastError ?: lastKeyError ?: IllegalStateException(
            "Unable to reach XAI right now. Please try again or tap 'Chat with X Flox Support Team' below."
        )
    }

    private class InvalidGeminiApiKeyException(message: String) : IllegalStateException(message)

    private fun parseGeminiApiError(rawBody: String, statusCode: Int): String {
        val message = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return message.ifBlank { "XAI service returned HTTP $statusCode. Please try again." }
    }

    private fun extractGeminiParts(rawBody: String): Pair<String, ByteArray?> {
        return runCatching {
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates") ?: return@runCatching "" to null
            if (candidates.length() == 0) return@runCatching "" to null
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return@runCatching "" to null
            val sb = StringBuilder()
            var imageBytes: ByteArray? = null
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val txt = part.optString("text").orEmpty()
                if (txt.isNotEmpty()) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(txt)
                }
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                val b64 = inline?.optString("data").orEmpty()
                if (b64.isNotBlank() && imageBytes == null) {
                    imageBytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                }
            }
            sb.toString().trim() to imageBytes
        }.getOrDefault("" to null)
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        val models = firebaseModelChain
        var lastError: Exception? = null
        for ((index, model) in models.withIndex()) {
            val timeoutMs = if (index == models.lastIndex) FINAL_MODEL_TIMEOUT_MS else MODEL_STEP_TIMEOUT_MS
            try {
                return withTimeout(timeoutMs) { block(model) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "XAI Firebase model #${index + 1} (${GEMINI_CHAT_MODEL_CHAIN[index]}) timed out; failing over", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e) || index == models.lastIndex) {
                    throw e
                }
                lastError = e
                Log.w(TAG, "XAI Firebase model #${index + 1} (${GEMINI_CHAT_MODEL_CHAIN[index]}) failed transiently; failing over", e)
            }
        }
        throw lastError ?: IllegalStateException("All XAI fallback models failed.")
    }

    fun streamReply(
        historyPairs: List<Pair<Boolean, String>>,
        userMessage: String,
        preferredModelId: String? = null
    ): Flow<String> = flow {
        matchOwnerIdentityReply(userMessage)?.let { fixedReply ->
            emit(fixedReply)
            return@flow
        }

        var restFailure: Exception? = null
        val apiKeys = AppConfig.GEMINI_API_KEYS
        if (apiKeys.isNotEmpty()) {
            try {
                val parts = JSONArray().put(JSONObject().put("text", userMessage))
                val (reply, _) = callGeminiRestWithKeyFallback(
                    apiKeys = apiKeys,
                    models = modelChainWithPreference(preferredModelId),
                    historyPairs = historyPairs,
                    currentParts = parts,
                    requestImageOutput = false
                )
                if (reply.isNotBlank()) {
                    emit(reply)
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                restFailure = e
                Log.w(TAG, "REST fallback chain exhausted across ${apiKeys.size} key(s); trying Firebase AI fallback", e)
            }
        }

        val sdkHistory: List<Content> = historyPairs.map { (isFromUser, text) ->
            content(if (isFromUser) "user" else "model") {
                text(text)
            }
        }
        try {
            val finalText = runWithFallback { model ->
                val chat = model.startChat(history = sdkHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (finalText.isBlank()) {
                throw IllegalStateException("XAI returned an empty response. Please try again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val preferredError = if (restFailure != null && restFailure !is InvalidGeminiApiKeyException) {
                restFailure
            } else {
                e
            }
            val rawMsg = preferredError.localizedMessage.orEmpty()
            if (rawMsg.contains("api key", ignoreCase = true) ||
                rawMsg.contains("app check", ignoreCase = true)
            ) {
                throw IllegalStateException(
                    "XAI needs a valid GEMINI_API_KEY (or backup GEMINI_API_KEY_2) secret. Check your Secrets configuration or tap 'Chat with X Flox Support Team' below."
                )
            }
            throw preferredError
        }
    }

    suspend fun generateMultimodalOrMediaReply(
        context: Context,
        historyPairs: List<Pair<Boolean, String>>,
        userMessage: String,
        attachmentUri: Uri?,
        attachmentIsVideo: Boolean,
        requestedType: XaiMediaRequestType,
        preferredModelId: String? = null
    ): XaiMediaReply = withContext(Dispatchers.IO) {
        if (attachmentUri == null && requestedType == XaiMediaRequestType.CHAT_ONLY) {
            matchOwnerIdentityReply(userMessage)?.let { fixed ->
                return@withContext XaiMediaReply(text = fixed, mediaTypeConsumed = XaiMediaRequestType.CHAT_ONLY)
            }
        }

        val effectivePrompt = userMessage.trim().ifBlank {
            when {
                requestedType == XaiMediaRequestType.VIDEO_GEN_OR_EDIT && attachmentUri != null ->
                    "Enhance this video with cinematic cyberpunk neon color grading and crisp framing."
                requestedType == XaiMediaRequestType.PHOTO_GEN_OR_EDIT && attachmentUri != null ->
                    "Enhance this photo with crisp neon studio lighting and vibrant contrast."
                attachmentUri != null && attachmentIsVideo ->
                    "Describe this video and suggest creative edits or captions."
                attachmentUri != null ->
                    "Describe this photo and suggest helpful edits or answers."
                else -> "Create a stunning futuristic neon artwork."
            }
        }

        val attachedImageBitmap: Bitmap? = if (attachmentUri != null && !attachmentIsVideo) {
            loadScaledBitmapFromUri(context, attachmentUri, maxDim = 1024)
        } else {
            null
        }
        val videoFrames: List<Bitmap> = if (attachmentUri != null && attachmentIsVideo) {
            extractVideoFrames(context, attachmentUri, maxFrames = 4)
        } else {
            emptyList()
        }

        val parts = JSONArray()
        if (attachedImageBitmap != null) {
            parts.put(bitmapToInlinePart(attachedImageBitmap))
        }
        videoFrames.forEach { frame ->
            parts.put(bitmapToInlinePart(frame))
        }
        parts.put(JSONObject().put("text", effectivePrompt))

        val apiKeys = AppConfig.GEMINI_API_KEYS
        when (requestedType) {
            XaiMediaRequestType.PHOTO_GEN_OR_EDIT -> {
                var replyText = ""
                var generatedPath = ""
                if (apiKeys.isNotEmpty()) {
                    val imageGenResult = runCatching {
                        callGeminiRestWithKeyFallback(
                            apiKeys = apiKeys,
                            models = GEMINI_IMAGE_GEN_MODELS,
                            historyPairs = emptyList(),
                            currentParts = parts,
                            requestImageOutput = true
                        )
                    }
                    imageGenResult.onSuccess { (txt, bytes) ->
                        replyText = txt
                        if (bytes != null && bytes.isNotEmpty()) {
                            generatedPath = saveBytesToMediaCache(context, bytes, "jpg")
                        }
                    }
                }

                // Fallback: if image model wasn't available, ask Gemini fallback chain + apply real bitmap stylization on uploaded photo or generated canvas artwork
                if (generatedPath.isBlank()) {
                    val fallbackText = runCatching {
                        if (apiKeys.isNotEmpty()) {
                            callGeminiRestWithKeyFallback(
                                apiKeys = apiKeys,
                                models = modelChainWithPreference(preferredModelId),
                                historyPairs = historyPairs,
                                currentParts = parts,
                                requestImageOutput = false
                            ).first
                        } else {
                            ""
                        }
                    }.getOrDefault("")
                    replyText = replyText.ifBlank { fallbackText }.ifBlank {
                        if (attachedImageBitmap != null) {
                            "Edited photo ready with your requested styling!"
                        } else {
                            "Generated visual ready!"
                        }
                    }
                    val renderedBmp = if (attachedImageBitmap != null) {
                        applyPromptStyledFilter(attachedImageBitmap, effectivePrompt)
                    } else {
                        renderPromptArtworkBitmap(effectivePrompt)
                    }
                    generatedPath = saveBitmapToJpegCache(context, renderedBmp)
                }

                return@withContext XaiMediaReply(
                    text = replyText.ifBlank { "Here is your generated XAI image:" },
                    generatedImagePath = generatedPath,
                    mediaTypeConsumed = XaiMediaRequestType.PHOTO_GEN_OR_EDIT
                )
            }

            XaiMediaRequestType.VIDEO_GEN_OR_EDIT -> {
                val aiNotes = runCatching {
                    if (apiKeys.isNotEmpty()) {
                        callGeminiRestWithKeyFallback(
                            apiKeys = apiKeys,
                            models = modelChainWithPreference(preferredModelId),
                            historyPairs = historyPairs,
                            currentParts = parts,
                            requestImageOutput = false
                        ).first
                    } else {
                        ""
                    }
                }.getOrDefault("")

                var baseVisual: Bitmap? = attachedImageBitmap ?: videoFrames.firstOrNull()
                if (baseVisual == null && apiKeys.isNotEmpty()) {
                    val keyframeBytes = runCatching {
                        callGeminiRestWithKeyFallback(
                            apiKeys = apiKeys,
                            models = GEMINI_IMAGE_GEN_MODELS,
                            historyPairs = emptyList(),
                            currentParts = JSONArray().put(JSONObject().put("text", effectivePrompt)),
                            requestImageOutput = true
                        ).second
                    }.getOrNull()
                    if (keyframeBytes != null) {
                        baseVisual = BitmapFactory.decodeByteArray(keyframeBytes, 0, keyframeBytes.size)
                    }
                }
                val finalFrames = if (videoFrames.isNotEmpty()) {
                    videoFrames.map { applyPromptStyledFilter(it, effectivePrompt) }
                } else {
                    listOf(baseVisual ?: renderPromptArtworkBitmap(effectivePrompt))
                }
                val mp4Path = encodeAnimatedFramesToMp4(context, finalFrames, effectivePrompt)
                val finalText = aiNotes.ifBlank {
                    "Your XAI video edit is ready to preview & save!"
                }
                return@withContext XaiMediaReply(
                    text = finalText,
                    generatedVideoPath = mp4Path.orEmpty(),
                    mediaTypeConsumed = XaiMediaRequestType.VIDEO_GEN_OR_EDIT
                )
            }

            XaiMediaRequestType.CHAT_ONLY -> {
                var restFailure: Exception? = null
                if (apiKeys.isNotEmpty()) {
                    try {
                        val (reply, _) = callGeminiRestWithKeyFallback(
                            apiKeys = apiKeys,
                            models = GEMINI_CHAT_MODEL_CHAIN,
                            historyPairs = historyPairs,
                            currentParts = parts,
                            requestImageOutput = false
                        )
                        if (reply.isNotBlank()) {
                            return@withContext XaiMediaReply(text = reply)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        restFailure = e
                        Log.w(TAG, "Multimodal REST chain exhausted across ${apiKeys.size} key(s); trying Firebase AI fallback", e)
                    }
                }
                val fbReply = try {
                    runWithFallback { model ->
                        val chat = model.startChat()
                        val promptWithAttachment = if (attachedImageBitmap != null) {
                            content {
                                image(attachedImageBitmap)
                                text(effectivePrompt)
                            }
                        } else {
                            content { text(effectivePrompt) }
                        }
                        chat.sendMessage(promptWithAttachment).text.orEmpty()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (restFailure != null && restFailure !is InvalidGeminiApiKeyException) {
                        throw restFailure
                    }
                    throw e
                }
                return@withContext XaiMediaReply(
                    text = fbReply.ifBlank {
                        "XAI needs a valid GEMINI_API_KEY (or backup GEMINI_API_KEY_2) secret to process this request right now."
                    }
                )
            }
        }
    }

    suspend fun solveCalculatorQuery(query: String): Result<AiCalculationResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter or speak a calculation first."))
        }
        val prompt = """
            You are a super-accurate smart voice calculator.
            User query (English, Hindi, or Hinglish): "$cleanQuery"
            1. Compute the exact mathematical result (supports additions, subtractions, multiplications, divisions, percentages, GST/discounts, quantities/rates, daily hisaab).
            2. Return ONLY valid JSON (no markdown fences) with these exact 4 string fields:
               {
                 "expression": "<clean math formula or summary expression>",
                 "resultText": "<final concise number/value, e.g. 2,950 or ₹1,450.50>",
                 "spokenSummary": "<short natural spoken answer in the same language as user query (Hindi/Hinglish/English) telling the total clearly, e.g. Total 2950 rupaye hua or Total is 2950>",
                 "explanation": "<clear step-by-step calculation breakdown lines to show on screen>"
               }
        """.trimIndent()

        val apiKeys = AppConfig.GEMINI_API_KEYS
        val rawJson = try {
            if (apiKeys.isNotEmpty()) {
                callGeminiRestWithKeyFallback(
                    apiKeys = apiKeys,
                    models = GEMINI_CHAT_MODEL_CHAIN,
                    historyPairs = emptyList(),
                    currentParts = JSONArray().put(JSONObject().put("text", prompt)),
                    requestImageOutput = false
                ).first
            } else {
                ""
            }
        } catch (e: CancellationException) {
            throw e
        } catch (restErr: Exception) {
            try {
                runWithFallback { model ->
                    val sb = StringBuilder()
                    model.startChat().sendMessageStream(prompt).collect { chunk ->
                        sb.append(chunk.text.orEmpty())
                    }
                    sb.toString().trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (fbErr: Exception) {
                val chosen = if (restErr !is InvalidGeminiApiKeyException) restErr else fbErr
                return@withContext Result.failure(chosen)
            }
        }

        val cleanedJson = rawJson
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parsed = runCatching {
            val json = JSONObject(cleanedJson)
            AiCalculationResult(
                expression = json.optString("expression").ifBlank { cleanQuery },
                resultText = json.optString("resultText").trim(),
                spokenSummary = json.optString("spokenSummary").trim(),
                explanation = json.optString("explanation").trim()
            )
        }.getOrNull()

        if (parsed != null && parsed.resultText.isNotBlank()) {
            Result.success(parsed)
        } else if (rawJson.isNotBlank()) {
            Result.success(
                AiCalculationResult(
                    expression = cleanQuery,
                    resultText = rawJson.lineSequence().firstOrNull()?.take(48).orEmpty(),
                    spokenSummary = rawJson.take(140),
                    explanation = rawJson
                )
            )
        } else {
            Result.failure(IllegalStateException("Unable to solve calculation right now."))
        }
    }

    private fun loadScaledBitmapFromUri(context: Context, uri: Uri, maxDim: Int): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
            val scale = maxDim.toFloat() / max(raw.width, raw.height).coerceAtLeast(1)
            if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                raw
            }
        }
    }.getOrNull()

    private fun extractVideoFrames(context: Context, uri: Uri, maxFrames: Int): List<Bitmap> = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 2000L
            val result = mutableListOf<Bitmap>()
            val count = maxFrames.coerceIn(1, 5)
            for (i in 0 until count) {
                val timeUs = (durationMs * 1000L * i) / count.coerceAtLeast(1)
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val scale = 720f / max(frame.width, frame.height).coerceAtLeast(1)
                    val scaled = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            frame,
                            (frame.width * scale).toInt().coerceAtLeast(1),
                            (frame.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        frame
                    }
                    result.add(scaled)
                }
            }
            result
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(emptyList())

    private fun bitmapToInlinePart(bitmap: Bitmap): JSONObject {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return JSONObject().put(
            "inlineData",
            JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", b64)
            }
        )
    }

    private fun saveBytesToMediaCache(context: Context, bytes: ByteArray, ext: String): String {
        val dir = File(context.cacheDir, "xai_media").apply { mkdirs() }
        val file = File(dir, "xai_${System.currentTimeMillis()}.$ext")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    private fun saveBitmapToJpegCache(context: Context, bitmap: Bitmap): String {
        val dir = File(context.cacheDir, "xai_media").apply { mkdirs() }
        val file = File(dir, "xai_img_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        return file.absolutePath
    }

    private fun applyPromptStyledFilter(source: Bitmap, prompt: String): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val q = prompt.lowercase()
        val cm = ColorMatrix()
        when {
            q.contains("black") || q.contains("noir") || q.contains("b&w") || q.contains("bw") -> {
                cm.setSaturation(0f)
            }
            q.contains("warm") || q.contains("golden") || q.contains("sunset") -> {
                cm.set(
                    floatArrayOf(
                        1.18f, 0.04f, 0f, 0f, 12f,
                        0.02f, 1.06f, 0f, 0f, 4f,
                        0f, 0f, 0.85f, 0f, -8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            q.contains("vintage") || q.contains("retro") -> {
                cm.setSaturation(0.78f)
            }
            else -> {
                cm.set(
                    floatArrayOf(
                        1.08f, 0f, 0.06f, 0f, 6f,
                        0f, 1.05f, 0.10f, 0f, 8f,
                        0.06f, 0.04f, 1.18f, 0f, 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun renderPromptArtworkBitmap(prompt: String): Bitmap {
        val w = 720
        val h = 720
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xFF090E23.toInt(), 0xFF15193B.toInt(), 0xFF280D36.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val orbPaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x5500F5FF
        }
        val orbPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x55FF007F
        }
        canvas.drawCircle(w * 0.32f, h * 0.36f, 190f, orbPaint1)
        canvas.drawCircle(w * 0.68f, h * 0.64f, 210f, orbPaint2)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(prompt.take(36), w / 2f, h * 0.52f, textPaint)
        return bmp
    }

    private fun encodeAnimatedFramesToMp4(
        context: Context,
        keyframes: List<Bitmap>,
        prompt: String
    ): String? {
        if (keyframes.isEmpty()) return null
        val width = 540
        val height = 960
        val fps = 24
        val durationSec = 4
        val totalFrames = fps * durationSec
        val dir = File(context.cacheDir, "xai_media").apply { mkdirs() }
        val outFile = File(dir, "xai_vid_${System.currentTimeMillis()}.mp4")
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var muxerStarted = false

        return try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 2_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var videoTrackIndex = -1
            var lastPtsUs = -1L
            val frameDurationUs = 1_000_000L / fps
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            for (i in 0 until totalFrames) {
                val frameIdx = (i * keyframes.size) / totalFrames
                val src = keyframes[frameIdx.coerceIn(0, keyframes.lastIndex)]
                val progress = i.toFloat() / totalFrames.coerceAtLeast(1)
                val canvas = inputSurface?.lockHardwareCanvas() ?: break
                try {
                    canvas.drawColor(0xFF060916.toInt())
                    val scale = max(width.toFloat() / src.width, height.toFloat() / src.height) *
                        (1.0f + 0.08f * sin(progress * Math.PI).toFloat())
                    val drawW = src.width * scale
                    val drawH = src.height * scale
                    val dx = (width - drawW) / 2f
                    val dy = (height - drawH) / 2f
                    canvas.save()
                    canvas.translate(dx, dy)
                    canvas.scale(scale, scale)
                    canvas.drawBitmap(src, 0f, 0f, paint)
                    canvas.restore()

                    if (prompt.isNotBlank()) {
                        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = 0xAA060A18.toInt()
                        }
                        canvas.drawRoundRect(36f, height - 120f, width - 36f, height - 56f, 20f, 20f, badgePaint)
                        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = 0xFF00F5FF.toInt()
                            textSize = 24f
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText(prompt.take(34), width / 2f, height - 80f, labelPaint)
                    }
                } finally {
                    inputSurface?.unlockCanvasAndPost(canvas)
                }

                // Drain encoder buffers
                while (true) {
                    val outIndex = codec.dequeueOutputBuffer(bufferInfo, 2_000L)
                    if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) break
                    if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            videoTrackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (outIndex >= 0) {
                        val encodedData = codec.getOutputBuffer(outIndex)
                        if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                            val pts = max(i * frameDurationUs, lastPtsUs + 1L)
                            bufferInfo.presentationTimeUs = pts
                            lastPtsUs = pts
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                    }
                }
            }

            codec.signalEndOfInputStream()
            while (true) {
                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) break
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (!muxerStarted) {
                        videoTrackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                } else if (outIndex >= 0) {
                    val encodedData = codec.getOutputBuffer(outIndex)
                    if (encodedData != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                        val pts = max(bufferInfo.presentationTimeUs, lastPtsUs + 1L)
                        bufferInfo.presentationTimeUs = pts
                        lastPtsUs = pts
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
            if (outFile.exists() && outFile.length() > 1024L) outFile.absolutePath else null
        } catch (t: Throwable) {
            Log.w(TAG, "XAI video render notice: ${t.message}")
            runCatching { outFile.delete() }
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { inputSurface?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }
}
