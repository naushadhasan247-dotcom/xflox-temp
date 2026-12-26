package com.arshfaris.xflox.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Validates that a chat or feed media URL is non-blank, not a literal "null",
 * and uses a supported scheme (http, https, data, content, file).
 */
fun isRenderableMediaUrl(raw: String?): Boolean {
    val clean = raw?.trim().orEmpty()
    if (clean.isBlank() || clean.equals("null", ignoreCase = true)) return false
    return clean.startsWith("https://", ignoreCase = true) ||
        clean.startsWith("http://", ignoreCase = true) ||
        clean.startsWith("data:", ignoreCase = true) ||
        clean.startsWith("content://", ignoreCase = true) ||
        clean.startsWith("file://", ignoreCase = true)
}

/**
 * For Cloudinary video URLs, derives a fast CDN JPEG poster frame URL (`/upload/so_0/...jpg`)
 * so chat video bubbles display a crisp thumbnail immediately on all Android devices without
 * downloading the full MP4 first. Returns null for non-Cloudinary URLs.
 */
fun deriveVideoPosterUrl(rawUrl: String): String? {
    val clean = rawUrl.trim()
    if (!clean.contains("res.cloudinary.com", ignoreCase = true)) return null
    if (!clean.contains("/video/upload/", ignoreCase = true)) return null
    val withoutQuery = clean.substringBefore('?')
    val lastDot = withoutQuery.lastIndexOf('.')
    val baseNoExt = if (lastDot > withoutQuery.lastIndexOf('/')) {
        withoutQuery.substring(0, lastDot)
    } else {
        withoutQuery
    }
    return baseNoExt.replaceFirst("/video/upload/", "/video/upload/so_0,w_640,q_auto/") + ".jpg"
}

private object ChatVideoThumbCache {
    private const val MAX_BYTES = 12 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(url: String): Bitmap? = cache.get(url)?.takeIf { !it.isRecycled }

    fun put(url: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(url, bitmap)
        }
    }
}

private suspend fun extractVideoFrameBitmap(
    context: Context,
    videoUrl: String
): Bitmap? = withContext(Dispatchers.IO) {
    val clean = videoUrl.trim()
    if (!isRenderableMediaUrl(clean) || clean.startsWith("data:", ignoreCase = true)) return@withContext null
    ChatVideoThumbCache.get(clean)?.let { return@withContext it }

    val retriever = MediaMetadataRetriever()
    try {
        when {
            clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) -> {
                retriever.setDataSource(clean, emptyMap())
            }
            clean.startsWith("content://", ignoreCase = true) -> {
                retriever.setDataSource(context, Uri.parse(clean))
            }
            clean.startsWith("file://", ignoreCase = true) -> {
                val path = Uri.parse(clean).path ?: return@withContext null
                retriever.setDataSource(path)
            }
            else -> return@withContext null
        }
        val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
        if (frame != null) {
            val maxDim = 640
            val largest = maxOf(frame.width, frame.height).coerceAtLeast(1)
            val scaled = if (largest > maxDim) {
                val ratio = maxDim.toFloat() / largest.toFloat()
                val w = (frame.width * ratio).toInt().coerceAtLeast(1)
                val h = (frame.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(frame, w, h, true).also {
                    if (it !== frame) frame.recycle()
                }
            } else {
                frame
            }
            ChatVideoThumbCache.put(clean, scaled)
            scaled
        } else {
            null
        }
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

/**
 * Renders a reliable preview thumbnail for a chat video bubble:
 * 1) Cloudinary poster JPEG via Coil when available (instant & low bandwidth),
 * 2) Cached MediaMetadataRetriever frame extraction for Supabase / Firebase / local videos,
 * 3) Rich dark gradient backdrop fallback if extraction is unavailable.
 */
@Composable
fun ChatVideoThumbnail(
    videoUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val posterUrl = remember(videoUrl) { deriveVideoPosterUrl(videoUrl) }
    var posterFailed by remember(videoUrl) { mutableStateOf(false) }
    var extractedBitmap by remember(videoUrl) { mutableStateOf(ChatVideoThumbCache.get(videoUrl.trim())) }

    LaunchedEffect(videoUrl, posterUrl, posterFailed) {
        if ((posterUrl == null || posterFailed) && extractedBitmap == null) {
            extractedBitmap = extractVideoFrameBitmap(context, videoUrl)
        }
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(Color(0xFF0E1A30), Color(0xFF1A1033), Color(0xFF091322))
            )
        )
    ) {
        if (posterUrl != null && !posterFailed) {
            coil.compose.AsyncImage(
                model = posterUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { posterFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val bmp = extractedBitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
