package com.arshfaris.xflox.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.arshfaris.xflox.model.ArFaceFilter
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.drawFilterAtmosphereOnCanvas
import com.arshfaris.xflox.model.loadOrientedBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.abs

private const val BAKER_TAG = "XfloxMediaBaker"

/**
 * Bakes Instagram-style color LUT presets (with 0%..100% intensity, soft glow, VHS grain, light leaks)
 * AND Snapchat-style ML Kit AR face tracking overlays / radial eye warp directly into saved photos
 * and recorded/gallery MP4 videos.
 */
object MediaVideoFilterBaker {

    data class TimedFaceSnapshot(
        val timeUs: Long,
        val faces: List<TrackedFaceState>
    )

    suspend fun bakePhotoWithFilterAndAr(
        context: Context,
        sourceUri: Uri,
        preset: CameraFilterPreset,
        intensity: Float,
        arFilter: ArFaceFilter,
        faceArEngine: FaceArEngine,
        fallbackFaces: List<TrackedFaceState> = emptyList()
    ): Uri = withContext(Dispatchers.Default) {
        val alphaScale = intensity.coerceIn(0f, 1f)
        val hasColor = preset != CameraFilterPreset.ORIGINAL && alphaScale > 0.01f
        val hasAr = arFilter != ArFaceFilter.NONE
        if (!hasColor && !hasAr) return@withContext sourceUri

        val decoded = loadOrientedBitmap(context, sourceUri) ?: return@withContext sourceUri
        val maxDim = 1600
        val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)

        var working = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        // 1. Detect faces directly on the upright photo so AR alignment is pixel-exact
        val faces = if (hasAr) {
            val detected = faceArEngine.detectFacesBlocking(working, useAccurate = true)
            if (detected.isNotEmpty()) detected else fallbackFaces
        } else {
            emptyList()
        }

        // 2. Apply real radial Big Eyes / Warp pixel distortion when active
        if (arFilter.requiresBitmapWarp && faces.isNotEmpty()) {
            val warped = ArFaceCanvasRenderer.applyBigEyesWarpToBitmap(working, faces)
            if (warped !== working) {
                working.recycle()
                working = warped
            }
        }

        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (hasColor) {
                colorFilter = ColorMatrixColorFilter(preset.scaledMatrixValues(alphaScale))
            }
        }
        canvas.drawBitmap(working, 0f, 0f, basePaint)

        // Subtle skin softening / bloom pass for Paris, Sparkle Glam, Butterfly Crown & Anime Face
        val softSkinStrength = when {
            hasColor && preset.isSoftSkin -> alphaScale * 0.20f
            arFilter == ArFaceFilter.SPARKLE_GLAM -> 0.16f
            arFilter == ArFaceFilter.BUTTERFLY_CROWN -> 0.12f
            arFilter == ArFaceFilter.ANIME_FACE -> 0.14f
            else -> 0f
        }
        if (softSkinStrength > 0.02f) {
            val bw = (targetW / 12).coerceAtLeast(16)
            val bh = (targetH / 12).coerceAtLeast(16)
            val small = Bitmap.createScaledBitmap(output, bw, bh, true)
            val up = Bitmap.createScaledBitmap(small, targetW, targetH, true)
            if (small !== up) small.recycle()
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = (softSkinStrength * 255).toInt().coerceIn(8, 64)
            }
            canvas.drawBitmap(up, 0f, 0f, glowPaint)
            up.recycle()
        }

        if (working !== output) {
            working.recycle()
        }

        // 3. Draw AR overlays (all live Snapchat-style AR lenses including Butterfly Crown, Anime, Devil Horns, Flower Crown, Thug Life)
        if (hasAr && faces.isNotEmpty()) {
            ArFaceCanvasRenderer.drawArEffectsOnCanvas(
                canvas = canvas,
                canvasW = targetW.toFloat(),
                canvasH = targetH.toFloat(),
                faces = faces,
                filter = arFilter,
                animPhase = 0.25f,
                centerCropMatch = false
            )
        }

        // 4. Draw atmospheric grading finish (bloom, light leaks, VHS grain, vignette)
        if (hasColor) {
            drawFilterAtmosphereOnCanvas(
                canvas = canvas,
                width = targetW,
                height = targetH,
                preset = preset,
                intensity = alphaScale
            )
        }

        val outFile = File(context.cacheDir, "xflox_baked_photo_${System.currentTimeMillis()}.jpg")
        withContext(Dispatchers.IO) {
            FileOutputStream(outFile).use { stream ->
                output.compress(Bitmap.CompressFormat.JPEG, 92, stream)
            }
        }
        output.recycle()
        Uri.fromFile(outFile)
    }

    /**
     * Exports a video clip using Media3 Transformer (`RgbMatrix` GPU shader + dynamic per-frame
     * `BitmapOverlay`) so the chosen LUT preset, intensity, film grain, light leaks, and live AR
     * face masks are permanently baked into the output MP4.
     *
     * Returns `Pair(outputUri, wasBakedSuccessfully)`.
     */
    @OptIn(androidx.media3.common.util.UnstableApi::class)
    suspend fun bakeVideoWithFilterAndAr(
        context: Context,
        sourceUri: Uri,
        preset: CameraFilterPreset,
        intensity: Float,
        arFilter: ArFaceFilter,
        faceArEngine: FaceArEngine,
        fallbackFaces: List<TrackedFaceState> = emptyList()
    ): Pair<Uri, Boolean> {
        val alphaScale = intensity.coerceIn(0f, 1f)
        val hasColor = preset != CameraFilterPreset.ORIGINAL && alphaScale > 0.01f
        val hasAr = arFilter != ArFaceFilter.NONE
        if (!hasColor && !hasAr) return sourceUri to false

        val timelineData = withContext(Dispatchers.Default) {
            probeVideoDimensionsAndFaces(
                context = context,
                sourceUri = sourceUri,
                needFaces = hasAr,
                faceArEngine = faceArEngine
            )
        }

        val videoW = timelineData.width.coerceIn(360, 1080)
        val videoH = timelineData.height.coerceIn(360, 1920)
        val faceTrack = timelineData.snapshots

        val effects = buildList<Effect> {
            if (hasColor) {
                val glMatrix = preset.toOpenGl4x4Matrix(alphaScale)
                add(RgbMatrix { _, _ -> glMatrix })
            }
            val needsOverlay = hasAr || (hasColor && (
                preset.overlayAlpha > 0f ||
                    preset.bloomAlpha > 0f ||
                    preset.leakAlpha > 0f ||
                    preset.vignetteAlpha > 0f ||
                    preset.hasFilmGrain
                ))
            if (needsOverlay) {
                val overlayW = minOf(videoW, 720)
                val overlayH = ((overlayW.toFloat() / videoW.toFloat()) * videoH.toFloat())
                    .toInt().coerceIn(360, 1280)
                val dynamicOverlay = DynamicFilterAndArBitmapOverlay(
                    width = overlayW,
                    height = overlayH,
                    preset = preset,
                    intensity = alphaScale,
                    hasColor = hasColor,
                    arFilter = arFilter,
                    faceSnapshots = faceTrack,
                    fallbackFaces = fallbackFaces
                )
                add(OverlayEffect(listOf(dynamicOverlay)))
            }
        }

        if (effects.isEmpty()) return sourceUri to false

        val outFile = File(context.cacheDir, "xflox_baked_vid_${System.currentTimeMillis()}.mp4")
        val ok = runTransformerExport(
            context = context,
            sourceUri = sourceUri,
            outputFile = outFile,
            videoEffects = effects
        )
        return if (ok && outFile.exists() && outFile.length() > 4096L) {
            Uri.fromFile(outFile) to true
        } else {
            runCatching { outFile.delete() }
            sourceUri to false
        }
    }

    private data class ProbedVideoData(
        val width: Int,
        val height: Int,
        val snapshots: List<TimedFaceSnapshot>
    )

    private fun probeVideoDimensionsAndFaces(
        context: Context,
        sourceUri: Uri,
        needFaces: Boolean,
        faceArEngine: FaceArEngine
    ): ProbedVideoData {
        val retriever = MediaMetadataRetriever()
        val snapshots = mutableListOf<TimedFaceSnapshot>()
        var width = 720
        var height = 1280
        try {
            retriever.setDataSource(context, sourceUri)
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 720
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1280
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }

            if (needFaces) {
                val durationMs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L)
                    .coerceIn(500L, 60_000L)
                val sampleCount = (durationMs / 450L).toInt().coerceIn(3, 16)
                for (i in 0 until sampleCount) {
                    val timeUs = ((durationMs * 1000L) * i) / sampleCount.coerceAtLeast(1)
                    val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val faces = faceArEngine.detectFacesBlocking(frame, useAccurate = false)
                        snapshots.add(TimedFaceSnapshot(timeUs = timeUs, faces = faces))
                        frame.recycle()
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(BAKER_TAG, "Video probe partial failure", t)
        } finally {
            runCatching { retriever.release() }
        }
        return ProbedVideoData(width = width, height = height, snapshots = snapshots)
    }

    @UnstableApi
    private suspend fun runTransformerExport(
        context: Context,
        sourceUri: Uri,
        outputFile: File,
        videoEffects: List<Effect>
    ): Boolean = suspendCancellableCoroutine { cont ->
        Handler(Looper.getMainLooper()).post {
            try {
                val mediaItem = MediaItem.fromUri(sourceUri)
                val edited = EditedMediaItem.Builder(mediaItem)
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
                            Log.w(BAKER_TAG, "Transformer video bake failed", exportException)
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                    .build()

                cont.invokeOnCancellation {
                    Handler(Looper.getMainLooper()).post {
                        runCatching { transformer.cancel() }
                    }
                }
                transformer.start(edited, outputFile.absolutePath)
            } catch (t: Throwable) {
                Log.w(BAKER_TAG, "Transformer setup failed", t)
                if (cont.isActive) cont.resume(false)
            }
        }
    }

    @UnstableApi
    private class DynamicFilterAndArBitmapOverlay(
        private val width: Int,
        private val height: Int,
        private val preset: CameraFilterPreset,
        private val intensity: Float,
        private val hasColor: Boolean,
        private val arFilter: ArFaceFilter,
        private val faceSnapshots: List<TimedFaceSnapshot>,
        private val fallbackFaces: List<TrackedFaceState>
    ) : BitmapOverlay() {

        private val overlayBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        private val overlayCanvas: Canvas = Canvas(overlayBitmap)
        private val staticSettings: OverlaySettings = StaticOverlaySettings.Builder().build()

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = staticSettings

        override fun getTextureSize(presentationTimeUs: Long): Size = Size(width, height)

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            overlayCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

            val animPhase = ((presentationTimeUs / 1_600_000.0) % 1.0).toFloat()
            if (arFilter != ArFaceFilter.NONE) {
                val activeFaces = resolveFacesAtTime(presentationTimeUs)
                if (activeFaces.isNotEmpty()) {
                    ArFaceCanvasRenderer.drawArEffectsOnCanvas(
                        canvas = overlayCanvas,
                        canvasW = width.toFloat(),
                        canvasH = height.toFloat(),
                        faces = activeFaces,
                        filter = arFilter,
                        animPhase = animPhase,
                        centerCropMatch = false
                    )
                }
            }

            if (hasColor) {
                drawFilterAtmosphereOnCanvas(
                    canvas = overlayCanvas,
                    width = width,
                    height = height,
                    preset = preset,
                    intensity = intensity,
                    seed = ((presentationTimeUs / 33_333L) and 0xFFFFL).toInt()
                )
            }
            return overlayBitmap
        }

        override fun release() {
            super.release()
            if (!overlayBitmap.isRecycled) {
                runCatching { overlayBitmap.recycle() }
            }
        }

        private fun resolveFacesAtTime(timeUs: Long): List<TrackedFaceState> {
            val nonEmpty = faceSnapshots.filter { it.faces.isNotEmpty() }
            if (nonEmpty.isEmpty()) return fallbackFaces
            val nearest = nonEmpty.minByOrNull { abs(it.timeUs - timeUs) }
            return nearest?.faces ?: fallbackFaces
        }
    }
}
