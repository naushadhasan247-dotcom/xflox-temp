package com.arshfaris.xflox.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Exports any reel with a stylish `'X Flox'` watermark badge baked directly into video frames,
 * automatically splits videos longer than 30 seconds into WhatsApp Status segments, and launches
 * a 1-tap share intent straight to WhatsApp (or system share sheet if WhatsApp isn't installed).
 */
@OptIn(UnstableApi::class)
object WhatsAppStatusExporter {

    const val MAX_STATUS_SEGMENT_MS = 30_000L
    const val WATERMARK_LABEL = "X Flox"
    private const val EXPORT_SUBDIR = "whatsapp_exports"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Pure segment calculator (unit-test friendly).
     * Splits videos longer than 30 seconds into consecutive `[startMs, endMs]` chunks.
     */
    fun computeStatusSegmentRangesMs(
        durationMs: Long,
        maxSegmentMs: Long = MAX_STATUS_SEGMENT_MS
    ): List<LongRange> {
        if (durationMs <= 0L) return listOf(0L..maxSegmentMs)
        if (durationMs <= maxSegmentMs) return listOf(0L..durationMs)
        val ranges = mutableListOf<LongRange>()
        var cursor = 0L
        while (cursor < durationMs) {
            val end = (cursor + maxSegmentMs).coerceAtMost(durationMs)
            // Avoid tiny trailing < 1.5s stub by merging with previous part
            if (ranges.isNotEmpty() && end - cursor < 1_500L) {
                val prev = ranges.removeAt(ranges.lastIndex)
                ranges.add(prev.first..end)
                break
            }
            ranges.add(cursor..end)
            cursor = end
        }
        return ranges
    }

    suspend fun exportAndShareToWhatsApp(
        context: Context,
        reelId: String,
        videoUrl: String,
        caption: String = "",
        onProgress: (String) -> Unit = {}
    ): Result<Int> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val exportDir = File(appCtx.cacheDir, EXPORT_SUBDIR).apply {
            mkdirs()
            // Clean stale exports older than 1 hour so cache stays lean
            listFiles()?.forEach { f ->
                if (System.currentTimeMillis() - f.lastModified() > 3_600_000L) {
                    runCatching { f.delete() }
                }
            }
        }

        val sourceFile = File(exportDir, "src_${reelId.filter { it.isLetterOrDigit() || it == '_' }}.mp4")
        onProgress("Preparing reel for WhatsApp Status...")

        val obtained = ReelsOfflineCacheManager.getLocalCacheFileCopyIfAvailable(appCtx, videoUrl, sourceFile) ||
            downloadToFile(appCtx, videoUrl, sourceFile)

        if (!obtained || !sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Could not load video for WhatsApp share"))
        }

        val durationMs = readVideoDurationMs(sourceFile)
        val segments = computeStatusSegmentRangesMs(durationMs, MAX_STATUS_SEGMENT_MS)
        val watermarkBitmap = createXVlogsWatermarkBitmap()
        val exportedFiles = mutableListOf<File>()

        for ((idx, range) in segments.withIndex()) {
            val label = if (segments.size > 1) {
                "Adding 'X Flox' watermark (${idx + 1}/${segments.size})..."
            } else {
                "Adding 'X Flox' watermark..."
            }
            onProgress(label)
            val outFile = File(
                exportDir,
                "xvlogs_status_${reelId.filter { it.isLetterOrDigit() }}_${idx + 1}_${System.currentTimeMillis()}.mp4"
            )
            val transformed = runCatching {
                transformSegmentWithWatermark(
                    context = appCtx,
                    inputFile = sourceFile,
                    outputFile = outFile,
                    startMs = range.first,
                    endMs = range.last,
                    watermark = watermarkBitmap
                )
            }.getOrDefault(false)

            if (transformed && outFile.exists() && outFile.length() > 0L) {
                exportedFiles.add(outFile)
            } else {
                // Safe hardware fallback: split cleanly with MediaExtractor + MediaMuxer
                runCatching { outFile.delete() }
                val muxed = splitSegmentWithMuxer(sourceFile, outFile, range.first, range.last)
                if (muxed && outFile.exists() && outFile.length() > 0L) {
                    exportedFiles.add(outFile)
                }
            }
        }

        runCatching { watermarkBitmap.recycle() }
        runCatching { sourceFile.delete() }

        if (exportedFiles.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Export failed on this device"))
        }

        onProgress("Opening WhatsApp...")
        val shareText = buildString {
            if (caption.isNotBlank()) append(caption.trim()).append("\n")
            append("Watched on $WATERMARK_LABEL")
        }
        withContext(Dispatchers.Main) {
            launchWhatsAppShare(context, exportedFiles, shareText)
        }
        Result.success(exportedFiles.size)
    }

    private fun downloadToFile(context: Context, videoUrl: String, destFile: File): Boolean {
        return try {
            if (videoUrl.startsWith("content://") || videoUrl.startsWith("file://")) {
                val input = context.contentResolver.openInputStream(Uri.parse(videoUrl)) ?: return false
                input.use { src ->
                    destFile.outputStream().use { dst -> src.copyTo(dst) }
                }
                destFile.length() > 0L
            } else {
                val request = Request.Builder().url(videoUrl).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return false
                    val body = response.body ?: return false
                    body.byteStream().use { src ->
                        destFile.outputStream().use { dst -> src.copyTo(dst) }
                    }
                    destFile.length() > 0L
                }
            }
        } catch (_: Throwable) {
            runCatching { destFile.delete() }
            false
        }
    }

    private fun readVideoDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(1_000L) ?: 15_000L
        } catch (_: Throwable) {
            15_000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun createXVlogsWatermarkBitmap(): Bitmap {
        val width = 260
        val height = 74
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val rect = RectF(4f, 4f, width - 4f, height - 4f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(178, 8, 12, 22)
        }
        canvas.drawRoundRect(rect, 34f, 34f, bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.rgb(0, 245, 160),
                    Color.rgb(0, 217, 245),
                    Color.rgb(255, 77, 141)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, 34f, 34f, borderPaint)

        // Glowing accent dot
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 245, 160)
        }
        canvas.drawCircle(34f, height / 2f, 8f, dotPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(6f, 0f, 2f, Color.argb(160, 0, 0, 0))
        }
        val textY = (height / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(WATERMARK_LABEL, 54f, textY, textPaint)
        return bitmap
    }

    private suspend fun transformSegmentWithWatermark(
        context: Context,
        inputFile: File,
        outputFile: File,
        startMs: Long,
        endMs: Long,
        watermark: Bitmap
    ): Boolean = suspendCancellableCoroutine { cont ->
        Handler(Looper.getMainLooper()).post {
            try {
                val settings = StaticOverlaySettings.Builder()
                    .setAlphaScale(0.92f)
                    .setOverlayFrameAnchor(1f, -1f)
                    .setBackgroundFrameAnchor(0.92f, -0.86f)
                    .setScale(0.56f, 0.56f)
                    .build()
                val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(watermark, settings)
                val videoEffects = listOf<Effect>(OverlayEffect(listOf(bitmapOverlay)))

                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.fromFile(inputFile))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(startMs)
                            .setEndPositionMs(endMs)
                            .build()
                    )
                    .build()

                val editedItem = EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                    .build()

                cont.invokeOnCancellation {
                    Handler(Looper.getMainLooper()).post {
                        runCatching { transformer.cancel() }
                    }
                }
                transformer.start(editedItem, outputFile.absolutePath)
            } catch (_: Throwable) {
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    private fun splitSegmentWithMuxer(
        inputFile: File,
        outputFile: File,
        startMs: Long,
        endMs: Long
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(inputFile.absolutePath)
            val trackCount = extractor.trackCount
            if (trackCount == 0) return false
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val trackIndexMap = mutableMapOf<Int, Int>()
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    trackIndexMap[i] = muxer.addTrack(format)
                }
            }
            if (trackIndexMap.isEmpty()) return false
            muxer.start()

            val startUs = startMs * 1_000L
            val endUs = endMs * 1_000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val buffer = ByteBuffer.allocate(512 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break
                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackIndexMap[srcTrack]
                if (dstTrack != null && sampleTimeUs >= startUs) {
                    bufferInfo.offset = 0
                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = (sampleTimeUs - startUs).coerceAtLeast(0L)
                    bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else {
                        0
                    }
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                extractor.advance()
            }
            true
        } catch (_: Throwable) {
            runCatching { outputFile.delete() }
            false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun launchWhatsAppShare(context: Context, files: List<File>, captionText: String) {
        val uris = ArrayList(files.map { file ->
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_TEXT, captionText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/mp4"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_TEXT, captionText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        try {
            intent.setPackage("com.whatsapp")
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            intent.setPackage(null)
            runCatching {
                context.startActivity(Intent.createChooser(intent, "Share '$WATERMARK_LABEL' Reel"))
            }
        }
    }
}
