package com.arshfaris.xflox.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Client-side image compression, Base64 data URI encoding for lightweight avatars/media,
 * and scoped-storage media download helpers (Android 10+ MediaStore, zero broad storage permissions).
 */
object ImageCompressionUtils {

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * Compresses the selected image [uri] on the client side (max [maxDimPx] x [maxDimPx],
     * preserving aspect ratio and EXIF orientation) and returns a lightweight Base64 Data URI
     * (`data:image/jpeg;base64,...`) ready to store directly in the user's database record.
     */
    suspend fun compressAvatarToBase64DataUri(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 250,
        targetMaxBytes: Int = 48 * 1024
    ): Result<String> = compressImageToBase64DataUri(
        context = context,
        uri = uri,
        maxDimPx = maxDimPx,
        targetMaxBytes = targetMaxBytes
    )

    /**
     * Lightweight fallback for chat photos when external bucket storage is unavailable,
     * keeping payloads compact enough for Realtime DB / Postgres text columns.
     */
    suspend fun compressChatPhotoToBase64Fallback(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 720,
        targetMaxBytes: Int = 135 * 1024
    ): Result<String> = compressImageToBase64DataUri(
        context = context,
        uri = uri,
        maxDimPx = maxDimPx,
        targetMaxBytes = targetMaxBytes
    )

    /**
     * Compresses an image [uri] into a resized, EXIF-oriented temporary JPEG file in cache
     * so cloud uploads (Cloudinary / Supabase / Firebase) stay fast and reliable on all devices.
     */
    suspend fun compressImageToTempJpegFile(
        context: Context,
        uri: Uri,
        maxDimPx: Int = 1280,
        targetMaxBytes: Int = 850 * 1024
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val bytesRes = compressImageToJpegBytes(
            context = context,
            uri = uri,
            maxDimPx = maxDimPx,
            targetMaxBytes = targetMaxBytes
        )
        val jpegBytes = bytesRes.getOrElse { return@withContext Result.failure(it) }
        try {
            val outFile = File(context.cacheDir, "xflox_chat_upload_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                out.write(jpegBytes)
                out.flush()
            }
            Result.success(Uri.fromFile(outFile))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(IllegalStateException(t.localizedMessage ?: "Failed to save compressed photo"))
        }
    }

    private suspend fun compressImageToBase64DataUri(
        context: Context,
        uri: Uri,
        maxDimPx: Int,
        targetMaxBytes: Int
    ): Result<String> = compressImageToJpegBytes(
        context = context,
        uri = uri,
        maxDimPx = maxDimPx,
        targetMaxBytes = targetMaxBytes
    ).map { jpegBytes ->
        val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        "data:image/jpeg;base64,$base64"
    }

    private suspend fun compressImageToJpegBytes(
        context: Context,
        uri: Uri,
        maxDimPx: Int,
        targetMaxBytes: Int
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver

            // 1. Read bounds only
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            // decodeStream always returns null in bounds-only mode, so check the stream itself.
            val boundsStream = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open selected image"))
            boundsStream.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) {
                return@withContext Result.failure(IllegalStateException("Selected file is not a valid image"))
            }

            // 2. Calculate power-of-two sub-sampling to minimize memory allocation
            var inSample = 1
            while ((rawW / inSample) > maxDimPx * 2 || (rawH / inSample) > maxDimPx * 2) {
                inSample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampled = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext Result.failure(IllegalStateException("Could not decode selected image"))

            // 3. Apply EXIF orientation if present
            val exifRotation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)

            val oriented = if (exifRotation != 0f) {
                val matrix = Matrix().apply { postRotate(exifRotation) }
                Bitmap.createBitmap(sampled, 0, 0, sampled.width, sampled.height, matrix, true).also {
                    if (it !== sampled) sampled.recycle()
                }
            } else {
                sampled
            }

            // 4. Exact scale to fit within maxDimPx x maxDimPx
            val maxSide = max(oriented.width, oriented.height)
            val finalBitmap = if (maxSide > maxDimPx) {
                val scale = maxDimPx.toFloat() / maxSide.toFloat()
                val targetW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
                val targetH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
                    if (it !== oriented) oriented.recycle()
                }
            } else {
                oriented
            }

            // 5. Compress to JPEG iteratively until within targetMaxBytes
            val jpegBytes = try {
                var quality = 82
                var bytes = ByteArray(0)
                while (quality >= 38) {
                    val out = ByteArrayOutputStream()
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                    if (bytes.size <= targetMaxBytes) break
                    quality -= 12
                }
                bytes
            } finally {
                finalBitmap.recycle()
            }

            if (jpegBytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Image compression produced empty data"))
            }

            Result.success(jpegBytes)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(t.localizedMessage ?: "Failed to compress image")
            )
        }
    }

    /**
     * Decodes raw bytes from a `data:...;base64,...` URI string. Returns null if invalid.
     */
    fun decodeBase64DataUri(dataUri: String): Pair<String, ByteArray>? {
        if (!dataUri.startsWith("data:", ignoreCase = true)) return null
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx <= 5) return null
        val header = dataUri.substring(5, commaIdx)
        if (!header.contains(";base64", ignoreCase = true)) return null
        val mime = header.substringBefore(';').ifBlank { "image/jpeg" }
        val payload = dataUri.substring(commaIdx + 1)
        val decoded = runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull() ?: return null
        return mime to decoded
    }

    /**
     * Downloads or decodes [sourceUrl] (supports `data:image/...;base64,...`, `https://`, `content://`, `file://`)
     * and saves it into the device Pictures/XFlox or Movies/XFlox gallery via scoped MediaStore.
     */
    suspend fun saveMediaToDownloads(
        context: Context,
        sourceUrl: String,
        isVideo: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val clean = sourceUrl.trim()
            if (clean.isBlank()) {
                return@withContext Result.failure(IllegalStateException("No media source to save"))
            }

            var resolvedMime = if (isVideo) "video/mp4" else "image/jpeg"
            val bytes: ByteArray = when {
                clean.startsWith("data:", ignoreCase = true) -> {
                    val decoded = decodeBase64DataUri(clean)
                        ?: return@withContext Result.failure(IllegalStateException("Invalid encoded image"))
                    resolvedMime = decoded.first
                    decoded.second
                }
                clean.startsWith("content://", ignoreCase = true) -> {
                    val uri = Uri.parse(clean)
                    resolvedMime = context.contentResolver.getType(uri) ?: resolvedMime
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@withContext Result.failure(IllegalStateException("Cannot read local media"))
                }
                clean.startsWith("file://", ignoreCase = true) -> {
                    val path = Uri.parse(clean).path.orEmpty()
                    val f = File(path)
                    if (!f.exists()) return@withContext Result.failure(IllegalStateException("File not found"))
                    f.readBytes()
                }
                else -> {
                    val req = Request.Builder().url(clean).build()
                    downloadClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            return@withContext Result.failure(
                                IllegalStateException("Download failed (${resp.code})")
                            )
                        }
                        val ct = resp.header("Content-Type")?.substringBefore(';')?.trim()
                        if (!ct.isNullOrBlank() && (ct.startsWith("image/") || ct.startsWith("video/"))) {
                            resolvedMime = ct
                        }
                        resp.body?.bytes()
                            ?: return@withContext Result.failure(IllegalStateException("Empty download response"))
                    }
                }
            }

            val ext = when {
                resolvedMime.contains("png", ignoreCase = true) -> "png"
                resolvedMime.contains("webp", ignoreCase = true) -> "webp"
                resolvedMime.contains("mp4", ignoreCase = true) || isVideo -> "mp4"
                else -> "jpg"
            }
            val fileName = "XFlox_${System.currentTimeMillis()}.$ext"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isVideo) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val relDir = if (isVideo) {
                    "${Environment.DIRECTORY_MOVIES}/XFlox"
                } else {
                    "${Environment.DIRECTORY_PICTURES}/XFlox"
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, resolvedMime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val itemUri = context.contentResolver.insert(collection, values)
                    ?: return@withContext Result.failure(IllegalStateException("Failed to create gallery entry"))
                try {
                    context.contentResolver.openOutputStream(itemUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Cannot write media output")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    context.contentResolver.update(itemUri, values, null, null)
                    Result.success("Saved to $relDir")
                } catch (t: Throwable) {
                    runCatching { context.contentResolver.delete(itemUri, null, null) }
                    Result.failure(t)
                }
            } else {
                val baseDir = context.getExternalFilesDir(
                    if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                ) ?: context.filesDir
                val targetDir = File(baseDir, "XFlox").apply { mkdirs() }
                val outFile = File(targetDir, fileName)
                FileOutputStream(outFile).use { it.write(bytes) }
                runCatching {
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(outFile.absolutePath),
                        arrayOf(resolvedMime),
                        null
                    )
                }
                Result.success("Saved to XFlox/$fileName")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(t.localizedMessage ?: "Failed to save media")
            )
        }
    }
}
