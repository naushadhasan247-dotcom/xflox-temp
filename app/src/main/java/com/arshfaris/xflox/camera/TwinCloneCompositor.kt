package com.arshfaris.xflox.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.min

enum class TwinSplitLayout(val label: String) {
    SIDE_BY_SIDE("Side by Side"),
    TOP_BOTTOM("Top / Bottom")
}

enum class TwinCloneStage {
    OFF,
    READY_PART_1,
    RECORDING_PART_1,
    READY_PART_2,
    RECORDING_PART_2,
    COMPOSITING
}

/**
 * Pure pixel-rect descriptor (unit-test friendly without needing Robolectric graphics stubs).
 */
data class SplitRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Seamless Twin / Clone double-role camera compositor.
 *
 * - Supports Side-by-Side (`Left | Right`) and Top-Bottom (`Top / Bottom`) split recording.
 * - Extracts a transparent freeze-frame from Part 1 so the user can align their twin pose live.
 * - Stitches both recorded videos (or photos) cleanly into one seamless double-role output.
 */
object TwinCloneCompositor {

    private const val MAX_STITCH_DURATION_MS = 15_000L

    fun computeTwinHalfRects(
        width: Int,
        height: Int,
        layout: TwinSplitLayout
    ): Pair<SplitRect, SplitRect> {
        return when (layout) {
            TwinSplitLayout.SIDE_BY_SIDE -> {
                val midX = width / 2
                SplitRect(0, 0, midX, height) to SplitRect(midX, 0, width, height)
            }
            TwinSplitLayout.TOP_BOTTOM -> {
                val midY = height / 2
                SplitRect(0, 0, width, midY) to SplitRect(0, midY, width, height)
            }
        }
    }

    fun extractFreezePreviewFrame(videoFile: File): Bitmap? {
        if (!videoFile.exists() || videoFile.length() == 0L) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoFile.absolutePath)
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 500L
            val targetUs = (durMs / 2L).coerceAtLeast(100L) * 1_000L
            retriever.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun compositeTwinPhotos(
        part1File: File,
        part2File: File,
        outputFile: File,
        layout: TwinSplitLayout
    ): Boolean = withContext(Dispatchers.IO) {
        val bmp1 = runCatching { BitmapFactory.decodeFile(part1File.absolutePath) }.getOrNull()
        val bmp2 = runCatching { BitmapFactory.decodeFile(part2File.absolutePath) }.getOrNull()
        if (bmp1 == null || bmp2 == null) {
            runCatching { bmp1?.recycle() }
            runCatching { bmp2?.recycle() }
            return@withContext false
        }
        val outW = 1080
        val outH = 1440
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        return@withContext try {
            val canvas = Canvas(out)
            canvas.drawColor(Color.BLACK)
            val (firstRect, secondRect) = computeTwinHalfRects(outW, outH, layout)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            drawBitmapCenterCrop(canvas, bmp1, firstRect, paint)
            drawBitmapCenterCrop(canvas, bmp2, secondRect, paint)
            FileOutputStream(outputFile).use { fos ->
                out.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            outputFile.length() > 0L
        } catch (_: Throwable) {
            runCatching { outputFile.delete() }
            false
        } finally {
            runCatching { bmp1.recycle() }
            runCatching { bmp2.recycle() }
            runCatching { out.recycle() }
        }
    }

    suspend fun compositeTwinVideos(
        part1File: File,
        part2File: File,
        outputFile: File,
        layout: TwinSplitLayout,
        isLowRamDevice: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (!part1File.exists() || !part2File.exists()) return@withContext false

        val outW = if (isLowRamDevice) 540 else 720
        val outH = if (isLowRamDevice) 960 else 1280
        val fps = if (isLowRamDevice) 16 else 20
        val bitRate = if (isLowRamDevice) 2_200_000 else 3_800_000
        val frameIntervalUs = 1_000_000L / fps

        val ret1 = MediaMetadataRetriever()
        val ret2 = MediaMetadataRetriever()
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        return@withContext try {
            ret1.setDataSource(part1File.absolutePath)
            ret2.setDataSource(part2File.absolutePath)

            val dur1 = ret1.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3_000L
            val dur2 = ret2.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3_000L
            val totalDurationMs = min(maxOf(dur1, dur2), MAX_STITCH_DURATION_MS).coerceAtLeast(1_000L)
            val totalFrames = ((totalDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            val audioExtractor = prepareAudioExtractor(part1File) ?: prepareAudioExtractor(part2File)
            val audioFormat = audioExtractor?.let { ext ->
                ext.getTrackFormat(ext.sampleTrackIndex)
            }

            val bufferInfo = MediaCodec.BufferInfo()
            val (firstRect, secondRect) = computeTwinHalfRects(outW, outH, layout)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            var lastBmp1: Bitmap? = null
            var lastBmp2: Bitmap? = null

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                while (true) {
                    val outIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                                if (audioFormat != null) {
                                    audioTrackIndex = runCatching { muxer.addTrack(audioFormat) }.getOrDefault(-1)
                                }
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIndex >= 0 -> {
                            val encodedData = encoder.getOutputBuffer(outIndex)
                            if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                }
                            }
                            encoder.releaseOutputBuffer(outIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                val timeUs = frameIdx * frameIntervalUs
                val t1Us = timeUs.coerceAtMost(dur1 * 1_000L)
                val t2Us = timeUs.coerceAtMost(dur2 * 1_000L)

                val f1 = ret1.getFrameAtTime(t1Us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (f1 != null) {
                    lastBmp1?.takeIf { !it.isRecycled && it != f1 }?.recycle()
                    lastBmp1 = f1
                }
                val f2 = ret2.getFrameAtTime(t2Us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (f2 != null) {
                    lastBmp2?.takeIf { !it.isRecycled && it != f2 }?.recycle()
                    lastBmp2 = f2
                }

                val canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.BLACK)
                    lastBmp1?.let { drawBitmapCenterCrop(canvas, it, firstRect, paint) }
                    lastBmp2?.let { drawBitmapCenterCrop(canvas, it, secondRect, paint) }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(endOfStream = false)
            }

            drainEncoder(endOfStream = true)

            // Copy audio track cleanly into stitched MP4 if available
            if (muxerStarted && audioTrackIndex >= 0 && audioExtractor != null) {
                val audioBuf = ByteBuffer.allocate(128 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                val maxAudioUs = totalDurationMs * 1_000L
                while (true) {
                    val sampleSize = audioExtractor.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break
                    val sampleTime = audioExtractor.sampleTime
                    if (sampleTime > maxAudioUs) break
                    audioInfo.offset = 0
                    audioInfo.size = sampleSize
                    audioInfo.presentationTimeUs = sampleTime.coerceAtLeast(0L)
                    audioInfo.flags = if ((audioExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    runCatching { muxer.writeSampleData(audioTrackIndex, audioBuf, audioInfo) }
                    audioExtractor.advance()
                }
            }
            runCatching { audioExtractor?.release() }
            runCatching { lastBmp1?.recycle() }
            runCatching { lastBmp2?.recycle() }
            outputFile.exists() && outputFile.length() > 0L
        } catch (_: Throwable) {
            runCatching { outputFile.delete() }
            false
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { ret1.release() }
            runCatching { ret2.release() }
        }
    }

    private fun prepareAudioExtractor(file: File): MediaExtractor? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    return extractor
                }
            }
            extractor.release()
            null
        } catch (_: Throwable) {
            runCatching { extractor.release() }
            null
        }
    }

    private fun drawBitmapCenterCrop(
        canvas: Canvas,
        bitmap: Bitmap,
        dst: SplitRect,
        paint: Paint
    ) {
        val srcW = bitmap.width
        val srcH = bitmap.height
        if (srcW <= 0 || srcH <= 0 || dst.width <= 0 || dst.height <= 0) return

        val srcAspect = srcW.toFloat() / srcH.toFloat()
        val dstAspect = dst.width.toFloat() / dst.height.toFloat()
        val srcRect = if (srcAspect > dstAspect) {
            val cropW = (srcH * dstAspect).toInt()
            val left = ((srcW - cropW) / 2).coerceAtLeast(0)
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / dstAspect).toInt()
            val top = ((srcH - cropH) / 2).coerceAtLeast(0)
            Rect(0, top, srcW, top + cropH)
        }
        canvas.drawBitmap(bitmap, srcRect, Rect(dst.left, dst.top, dst.right, dst.bottom), paint)
    }
}
