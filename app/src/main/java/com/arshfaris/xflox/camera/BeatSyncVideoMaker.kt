package com.arshfaris.xflox.camera

import android.content.Context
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
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class BeatPreset(val label: String, val bpm: Int) {
    CHILL("96 BPM Chill", 96),
    POP("120 BPM Pop", 120),
    HYPE("128 BPM Hype", 128)
}

data class BeatSegment(
    val mediaUri: Uri,
    val startMs: Long,
    val durationMs: Long,
    val isVideo: Boolean
)

/**
 * Auto Beat-Sync Mini Video Maker.
 *
 * Trims and stitches multiple gallery photos or short clips into a crisp vertical MP4
 * with smooth crossfade transitions and subtle zoom pulses locked to the chosen BPM beats.
 * Uses hardware-friendly MediaCodec + Surface Canvas + MediaMuxer with strict resolution/fps
 * scaling on low-RAM budget devices so rendering stays fast and lag-free.
 */
object BeatSyncVideoMaker {

    const val DEFAULT_MAX_DURATION_MS = 15_000L
    const val DEFAULT_BEATS_PER_CLIP = 2
    private const val CROSSFADE_MS = 220L

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Pure unit-testable beat timeline generator.
     * Computes contiguous beat-aligned clip time ranges capped at [maxTotalMs].
     */
    fun computeBeatSegments(
        clipCount: Int,
        bpm: Int,
        beatsPerClip: Int = DEFAULT_BEATS_PER_CLIP,
        maxTotalMs: Long = DEFAULT_MAX_DURATION_MS
    ): List<LongRange> {
        if (clipCount <= 0 || bpm <= 0 || beatsPerClip <= 0 || maxTotalMs <= 0L) return emptyList()
        val beatMs = (60_000L / bpm.coerceIn(60, 200)).coerceAtLeast(250L)
        val clipDurationMs = (beatMs * beatsPerClip.coerceIn(1, 8)).coerceAtLeast(beatMs)
        val result = ArrayList<LongRange>(clipCount)
        var cursorMs = 0L
        for (i in 0 until clipCount) {
            if (cursorMs >= maxTotalMs) break
            val endMs = (cursorMs + clipDurationMs).coerceAtMost(maxTotalMs)
            if (endMs > cursorMs) {
                result.add(cursorMs until endMs)
            }
            cursorMs = endMs
        }
        return result
    }

    /**
     * Computes the subtle beat zoom-pulse scale factor (`1.0f .. 1.07f`) for a given timestamp.
     */
    fun computeBeatPulseScale(timeMs: Long, bpm: Int): Float {
        val beatMs = (60_000f / bpm.coerceIn(60, 200)).coerceAtLeast(250f)
        val phase = ((timeMs % beatMs.toLong()).toFloat() / beatMs).coerceIn(0f, 1f)
        // Sharp punch right at beat onset, settling smoothly back to 1.0f
        val envelope = if (phase < 0.25f) {
            sin((phase / 0.25f) * (PI.toFloat() / 2f))
        } else {
            val tail = ((phase - 0.25f) / 0.75f).coerceIn(0f, 1f)
            1f - tail
        }
        return 1f + 0.065f * envelope * envelope
    }

    suspend fun renderBeatSyncVideo(
        context: Context,
        mediaUris: List<Uri>,
        bpm: Int,
        musicAudioUrlOrUri: String?,
        outputFile: File,
        isLowRamDevice: Boolean,
        beatsPerClip: Int = DEFAULT_BEATS_PER_CLIP,
        maxTotalMs: Long = DEFAULT_MAX_DURATION_MS,
        onProgress: (String) -> Unit = {}
    ): Boolean = withContext(Dispatchers.Default) {
        if (mediaUris.isEmpty()) return@withContext false

        val ranges = computeBeatSegments(
            clipCount = mediaUris.size,
            bpm = bpm,
            beatsPerClip = beatsPerClip,
            maxTotalMs = maxTotalMs
        )
        if (ranges.isEmpty()) return@withContext false

        val width = if (isLowRamDevice) 540 else 720
        val height = if (isLowRamDevice) 960 else 1280
        val fps = if (isLowRamDevice) 18 else 24
        val bitrate = if (isLowRamDevice) 1_900_000 else 3_600_000
        val totalDurationMs = ranges.last().last + 1L

        val loadedBitmaps = ArrayList<Bitmap?>(ranges.size)
        var tempAudioFile: File? = null
        var audioExtractor: MediaExtractor? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            onProgress("Preparing ${ranges.size} beat-synced clips...")
            val resolver = context.contentResolver
            for (idx in ranges.indices) {
                val uri = mediaUris[idx]
                val mime = resolver.getType(uri).orEmpty()
                val isVideo = mime.startsWith("video/") ||
                    uri.toString().endsWith(".mp4", ignoreCase = true) ||
                    uri.toString().endsWith(".mov", ignoreCase = true)
                val bmp = if (isVideo) {
                    loadVideoFrame(context, uri, width, height)
                } else {
                    loadScaledPhoto(context, uri, width, height)
                }
                loadedBitmaps.add(bmp)
            }

            if (loadedBitmaps.all { it == null }) return@withContext false

            // Prepare optional audio track (local content/file URI or cached remote URL)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            if (!musicAudioUrlOrUri.isNullOrBlank()) {
                onProgress("Syncing audio track...")
                val localAudio = resolveAudioFile(context, musicAudioUrlOrUri)
                if (localAudio != null && localAudio.exists() && localAudio.length() > 0L) {
                    if (localAudio.parentFile == context.cacheDir && localAudio.name.startsWith("beatsync_audio_")) {
                        tempAudioFile = localAudio
                    }
                    val extractor = MediaExtractor()
                    runCatching {
                        extractor.setDataSource(localAudio.absolutePath)
                        for (i in 0 until extractor.trackCount) {
                            val fmt = extractor.getTrackFormat(i)
                            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                            if (mime.startsWith("audio/")) {
                                extractor.selectTrack(i)
                                audioFormat = fmt
                                audioExtractor = extractor
                                break
                            }
                        }
                        if (audioFormat == null) {
                            extractor.release()
                        }
                    }.onFailure {
                        runCatching { extractor.release() }
                    }
                }
            }

            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainEncoder(endOfStream: Boolean) {
                val activeEncoder = encoder ?: return
                val activeMuxer = muxer ?: return
                if (endOfStream) {
                    activeEncoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = activeEncoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = activeMuxer.addTrack(activeEncoder.outputFormat)
                                if (audioFormat != null) {
                                    audioTrackIndex = runCatching {
                                        activeMuxer.addTrack(audioFormat!!)
                                    }.getOrDefault(-1)
                                }
                                activeMuxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = activeEncoder.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    activeMuxer.writeSampleData(videoTrackIndex, outBuf, bufferInfo)
                                }
                            }
                            activeEncoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            val totalFrames = ((totalDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val dstRect = Rect()
            val frameStepMs = 1000L / fps

            var lastProgressPct = -1
            for (frameIdx in 0 until totalFrames) {
                val timeMs = (frameIdx * frameStepMs).coerceAtMost(totalDurationMs - 1L)
                val segIndex = ranges.indexOfFirst { timeMs in it }.let { if (it >= 0) it else ranges.lastIndex }
                val segRange = ranges[segIndex]
                val currentBmp = loadedBitmaps[segIndex]
                val nextBmp = loadedBitmaps.getOrNull(segIndex + 1)

                val remainingMs = segRange.last - timeMs
                val crossfadeAlpha = if (nextBmp != null && remainingMs < CROSSFADE_MS) {
                    (1f - (remainingMs.toFloat() / CROSSFADE_MS.toFloat())).coerceIn(0f, 1f)
                } else {
                    0f
                }

                val pulse = computeBeatPulseScale(timeMs, bpm)

                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.BLACK)
                    if (currentBmp != null && !currentBmp.isRecycled) {
                        paint.alpha = ((1f - crossfadeAlpha * 0.25f) * 255f).toInt().coerceIn(0, 255)
                        drawCenterCropScaled(canvas, currentBmp, width, height, pulse, paint, dstRect)
                    }
                    if (nextBmp != null && !nextBmp.isRecycled && crossfadeAlpha > 0f) {
                        paint.alpha = (crossfadeAlpha * 255f).toInt().coerceIn(0, 255)
                        val incomingScale = 1.05f - 0.05f * crossfadeAlpha
                        drawCenterCropScaled(canvas, nextBmp, width, height, incomingScale, paint, dstRect)
                    }
                    paint.alpha = 255
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)

                val pct = ((frameIdx + 1) * 100) / totalFrames
                if (pct / 15 != lastProgressPct / 15) {
                    lastProgressPct = pct
                    onProgress("Stitching beat-sync video... $pct%")
                }
            }

            drainEncoder(endOfStream = true)

            // Mux trimmed audio aligned to video duration
            val activeExtractor = audioExtractor
            if (muxerStarted && activeExtractor != null && audioTrackIndex >= 0) {
                val sampleBuf = ByteBuffer.allocate(256 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                val maxAudioUs = totalDurationMs * 1000L
                while (true) {
                    val sampleSize = activeExtractor.readSampleData(sampleBuf, 0)
                    if (sampleSize < 0) break
                    val ptsUs = activeExtractor.sampleTime
                    if (ptsUs > maxAudioUs) break
                    audioInfo.offset = 0
                    audioInfo.size = sampleSize
                    audioInfo.presentationTimeUs = ptsUs.coerceAtLeast(0L)
                    audioInfo.flags = activeExtractor.sampleFlags
                    runCatching {
                        muxer.writeSampleData(audioTrackIndex, sampleBuf, audioInfo)
                    }
                    if (!activeExtractor.advance()) break
                }
            }

            onProgress("Beat-Sync ready!")
            outputFile.exists() && outputFile.length() > 1024L
        } catch (_: Throwable) {
            runCatching { if (outputFile.exists()) outputFile.delete() }
            false
        } finally {
            loadedBitmaps.forEach { bmp ->
                if (bmp != null && !bmp.isRecycled) runCatching { bmp.recycle() }
            }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { audioExtractor?.release() }
            runCatching { tempAudioFile?.delete() }
        }
    }

    private fun drawCenterCropScaled(
        canvas: Canvas,
        bitmap: Bitmap,
        targetW: Int,
        targetH: Int,
        zoomScale: Float,
        paint: Paint,
        outRect: Rect
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val baseScale = max(targetW / bw, targetH / bh) * zoomScale
        val drawW = bw * baseScale
        val drawH = bh * baseScale
        val left = ((targetW - drawW) / 2f).toInt()
        val top = ((targetH - drawH) / 2f).toInt()
        outRect.set(left, top, (left + drawW).toInt(), (top + drawH).toInt())
        canvas.drawBitmap(bitmap, null, outRect, paint)
    }

    private fun loadScaledPhoto(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > reqW * 2 && bounds.outHeight / sampleSize > reqH * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    private fun loadVideoFrame(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(300_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            if (raw != null && (raw.width > reqW * 2 || raw.height > reqH * 2)) {
                val scale = min(reqW.toFloat() / raw.width, reqH.toFloat() / raw.height)
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).toInt().coerceAtLeast(1),
                    (raw.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled != raw) raw.recycle()
                scaled
            } else {
                raw
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun resolveAudioFile(context: Context, audioUrlOrUri: String): File? {
        return runCatching {
            val trimmed = audioUrlOrUri.trim()
            if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                val cacheFile = File(context.cacheDir, "beatsync_audio_${System.currentTimeMillis()}.mp3")
                val req = Request.Builder().url(trimmed).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body ?: return@runCatching null
                    FileOutputStream(cacheFile).use { out ->
                        body.byteStream().copyTo(out)
                    }
                }
                cacheFile
            } else if (trimmed.startsWith("file://", true)) {
                Uri.parse(trimmed).path?.let(::File)
            } else if (trimmed.startsWith("content://", true)) {
                val cacheFile = File(context.cacheDir, "beatsync_audio_${System.currentTimeMillis()}.m4a")
                context.contentResolver.openInputStream(Uri.parse(trimmed))?.use { input ->
                    FileOutputStream(cacheFile).use { out -> input.copyTo(out) }
                }
                cacheFile
            } else {
                File(trimmed).takeIf { it.exists() }
            }
        }.getOrNull()
    }
}
