package com.arshfaris.xflox.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class SupabaseStorageService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun uploadMedia(
        uri: Uri,
        folder: String,
        fallbackMimeType: String = "image/jpeg",
        extension: String = "jpg"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            var lastError: Throwable? = null

            // 1. Primary: Cloudinary for all user reels, vlogs, feed posts, stories & profile photos
            if (AppConfig.isCloudinaryConfigured()) {
                val cloudinaryResult = uploadToCloudinary(
                    uri = uri,
                    folder = folder,
                    fallbackMimeType = fallbackMimeType,
                    extension = extension
                )
                if (cloudinaryResult.isSuccess) {
                    return@withContext cloudinaryResult
                }
                lastError = cloudinaryResult.exceptionOrNull()
                Log.w(
                    "MediaStorage",
                    "Cloudinary upload fallback triggered: ${lastError?.message}"
                )
            }

            // 2. Secondary fallback: Supabase Storage bucket
            if (AppConfig.isSupabaseConfigured()) {
                val supabaseResult = uploadToSupabase(
                    uri = uri,
                    folder = folder,
                    fallbackMimeType = fallbackMimeType,
                    extension = extension
                )
                if (supabaseResult.isSuccess) {
                    return@withContext supabaseResult
                }
                lastError = supabaseResult.exceptionOrNull() ?: lastError
                Log.w(
                    "MediaStorage",
                    "Supabase Storage upload fallback triggered: ${supabaseResult.exceptionOrNull()?.message}"
                )
            }

            // 3. Last-resort fallback: Firebase Storage (attempted without requiring Google Sign-In)
            val fbResult = runCatching {
                uploadToFirebaseStorage(
                    uri = uri,
                    folder = folder,
                    fallbackMimeType = fallbackMimeType,
                    extension = extension
                )
            }.getOrNull()
            if (fbResult != null && fbResult.isSuccess) {
                return@withContext fbResult
            }
            lastError = fbResult?.exceptionOrNull() ?: lastError

            Result.failure(
                lastError ?: IllegalStateException(
                    "Media upload failed. Check your internet connection and storage configuration."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uploads Reel videos directly to Firebase Storage (`reels/<uid>/<uuid>.mp4`)
     * so Supabase storage capacity is preserved exclusively for chat/profile data.
     */
    suspend fun uploadReelToFirebaseStorage(
        uri: Uri,
        userId: String,
        extension: String = "mp4"
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeUid = userId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "guest" }
        val ext = extension.trim().lowercase().ifBlank { "mp4" }
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
            val fileName = "${UUID.randomUUID()}.$ext"
            val objectPath = "reels/$safeUid/$fileName"
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()

            val ref = Firebase.storage.reference.child(objectPath)
            ref.putFile(uri, metadata).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Firebase Storage reel upload failed. Check Storage rules in Firebase Console."
                )
            )
        }
    }

    private suspend fun uploadToFirebaseStorage(
        uri: Uri,
        folder: String,
        fallbackMimeType: String,
        extension: String
    ): Result<String> = try {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: fallbackMimeType
        val safeFolder = folder.trim('/').replace(Regex("[^a-zA-Z0-9/_-]"), "_")
        val fileName = "${UUID.randomUUID()}.$extension"
        val objectPath = "xflox/$safeFolder/$fileName"
        val metadata = StorageMetadata.Builder()
            .setContentType(mimeType)
            .build()

        val ref = Firebase.storage.reference.child(objectPath)
        ref.putFile(uri, metadata).await()
        val downloadUrl = ref.downloadUrl.await().toString()
        Result.success(downloadUrl)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun uploadToCloudinary(
        uri: Uri,
        folder: String,
        fallbackMimeType: String,
        extension: String
    ): Result<String> {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: fallbackMimeType
        val isVideoOrAudio = mimeType.startsWith("video/") ||
            mimeType.startsWith("audio/") ||
            extension.equals("mp4", ignoreCase = true) ||
            extension.equals("m4a", ignoreCase = true) ||
            extension.equals("aac", ignoreCase = true) ||
            extension.equals("mp3", ignoreCase = true)
        val resourceType = if (isVideoOrAudio) "video" else "image"

        val cloudName = AppConfig.CLOUDINARY_CLOUD_NAME
        val uploadPreset = AppConfig.CLOUDINARY_UPLOAD_PRESET
        val fileName = "${UUID.randomUUID()}.$extension"
        val safeFolder = "xflox/${folder.trim('/')}"
        val uploadUrl = "https://api.cloudinary.com/v1_1/$cloudName/$resourceType/upload"

        val mediaBody = object : RequestBody() {
            override fun contentType() = mimeType.toMediaType()

            override fun writeTo(sink: BufferedSink) {
                val inputStream = resolver.openInputStream(uri)
                    ?: throw IllegalStateException("Unable to read selected file")
                inputStream.use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        sink.write(buffer, 0, read)
                    }
                }
            }
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, mediaBody)
            .addFormDataPart("upload_preset", uploadPreset)
            .addFormDataPart("folder", safeFolder)

        val apiKey = AppConfig.CLOUDINARY_API_KEY
        if (apiKey.isNotBlank() && !apiKey.endsWith("_DEFAULT_VALUE", ignoreCase = true)) {
            multipart.addFormDataPart("api_key", apiKey)
        }

        val request = Request.Builder()
            .url(uploadUrl)
            .post(multipart.build())
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errorMessage = runCatching {
                    JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrNull().orEmpty().ifBlank { "Upload failed (${response.code})" }
                return Result.failure(IllegalStateException(errorMessage))
            }

            val json = JSONObject(rawBody)
            val secureUrl = json.optString("secure_url")
                .ifBlank { json.optString("url").replaceFirst("http://", "https://") }
            if (secureUrl.isBlank()) {
                return Result.failure(IllegalStateException("Upload completed without a media link"))
            }
            return Result.success(secureUrl)
        }
    }

    private suspend fun uploadToSupabase(
        uri: Uri,
        folder: String,
        fallbackMimeType: String,
        extension: String
    ): Result<String> = SupabaseClient.uploadMedia(
        context = context,
        uri = uri,
        folder = folder,
        fallbackMimeType = fallbackMimeType,
        extension = extension
    )

    companion object {
        suspend fun uploadStoreAsset(
            context: Context,
            uri: Uri,
            folder: String,
            mimeType: String,
            extension: String
        ): Result<String> = SupabaseClient.uploadStoreAsset(
            context = context,
            uri = uri,
            folder = folder,
            fallbackMimeType = mimeType,
            extension = extension
        )
    }
}
