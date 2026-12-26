package com.arshfaris.xflox.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.net.Uri
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Available real-time AI Magic Green Screen background modes powered by
 * on-device Google ML Kit Selfie Segmentation (no physical green screen required).
 */
enum class GreenScreenMode(
    val label: String,
    val isBuiltIn: Boolean = false
) {
    OFF("Off"),
    BLUR("Blur"),
    DUBAI_BURJ("Dubai", isBuiltIn = true),
    LUSH_GARDEN("Garden", isBuiltIn = true),
    TRAVEL_BEACH("Beach", isBuiltIn = true),
    STUDIO_NEON("Neon Studio", isBuiltIn = true),
    STUDIO_SUNSET("Sunset", isBuiltIn = true),
    TRAVEL_CITY("City Night", isBuiltIn = true),
    CUSTOM_PHOTO("Gallery")
}

/**
 * Real-time, memory-bounded ML Kit Selfie Segmentation processor that composites the live
 * foreground person over background blur, built-in studio/travel scenes, or a custom gallery photo.
 *
 * Designed for smooth frame rates across all devices (including low-RAM budget phones):
 * - Single-threaded background executor + `STRATEGY_KEEP_ONLY_LATEST` drops stale frames.
 * - Reusable output pixel buffers avoid per-frame GC thrashing.
 */
class AiGreenScreenEngine(
    private val isLowRamDevice: Boolean = false,
    private val onCompositedFrame: (Bitmap) -> Unit
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val isProcessing = AtomicBoolean(false)

    @Volatile
    private var currentMode: GreenScreenMode = GreenScreenMode.OFF

    @Volatile
    private var customBgBitmap: Bitmap? = null

    @Volatile
    private var lastComposited: Bitmap? = null

    @Volatile
    private var appContext: Context? = null

    private val builtInCache = mutableMapOf<GreenScreenMode, Bitmap>()
    private var segmenter: Segmenter? = null

    // Reusable compositing buffers (allocated lazily once per resolution)
    private var outPixels: IntArray = IntArray(0)
    private var fgPixels: IntArray = IntArray(0)
    private var bgPixels: IntArray = IntArray(0)
    private var blurredPixels: IntArray = IntArray(0)
    private var cachedWidth = 0
    private var cachedHeight = 0

    fun attachContext(context: Context) {
        appContext = context.applicationContext
    }

    fun analysisTargetSize(): Size = if (isLowRamDevice) Size(480, 640) else Size(720, 960)

    fun setMode(mode: GreenScreenMode) {
        currentMode = mode
        if (mode == GreenScreenMode.OFF) {
            lastComposited = null
        }
    }

    fun setCustomBackground(bitmap: Bitmap?) {
        customBgBitmap = bitmap
    }

    fun loadCustomBackgroundFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return false
            val decoded = stream.use { BitmapFactory.decodeStream(it) } ?: return false
            val maxDim = if (isLowRamDevice) 640 else 960
            val scale = (maxDim.toFloat() / maxOf(decoded.width, decoded.height)).coerceAtMost(1f)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true
                ).also { if (it != decoded) decoded.recycle() }
            } else {
                decoded
            }
            customBgBitmap = scaled
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun latestFrameSnapshot(): Bitmap? = lastComposited?.let { src ->
        runCatching { src.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
    }

    fun saveLatestFrameToJpeg(context: Context, outFile: File): Boolean {
        val snap = latestFrameSnapshot() ?: return false
        return try {
            FileOutputStream(outFile).use { fos ->
                snap.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            outFile.length() > 0L
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { snap.recycle() }
        }
    }

    private fun getOrCreateSegmenter(): Segmenter {
        segmenter?.let { return it }
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .enableRawSizeMask()
            .build()
        return Segmentation.getClient(options).also { segmenter = it }
    }

    fun createAnalyzer(isFrontCameraProvider: () -> Boolean): ImageAnalysis.Analyzer {
        return ImageAnalysis.Analyzer { imageProxy ->
            processFrame(imageProxy, isFrontCameraProvider())
        }
    }

    fun getExecutor() = executor

    @OptIn(ExperimentalGetImage::class)
    private fun processFrame(imageProxy: ImageProxy, mirrorHorizontal: Boolean) {
        val mode = currentMode
        if (mode == GreenScreenMode.OFF || isProcessing.getAndSet(true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        val rotation = imageProxy.imageInfo.rotationDegrees
        val fgBitmap = runCatching {
            val raw = imageProxy.toBitmap()
            rotateAndMirror(raw, rotation, mirrorHorizontal)
        }.getOrNull()

        if (fgBitmap == null) {
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromBitmap(fgBitmap, 0)
        runCatching {
            getOrCreateSegmenter().process(inputImage)
                .addOnSuccessListener(executor) { mask ->
                    try {
                        val composited = compositeFrame(
                            fg = fgBitmap,
                            maskBuffer = mask.buffer,
                            maskWidth = mask.width,
                            maskHeight = mask.height,
                            mode = mode
                        )
                        lastComposited = composited
                        onCompositedFrame(composited)
                    } catch (_: Throwable) {
                    } finally {
                        if (!fgBitmap.isRecycled) fgBitmap.recycle()
                        isProcessing.set(false)
                        imageProxy.close()
                    }
                }
                .addOnFailureListener(executor) {
                    if (!fgBitmap.isRecycled) fgBitmap.recycle()
                    isProcessing.set(false)
                    imageProxy.close()
                }
        }.onFailure {
            if (!fgBitmap.isRecycled) fgBitmap.recycle()
            isProcessing.set(false)
            imageProxy.close()
        }
    }

    private fun rotateAndMirror(source: Bitmap, rotationDeg: Int, mirror: Boolean): Bitmap {
        if (rotationDeg == 0 && !mirror) return source
        val matrix = Matrix().apply {
            if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
            if (mirror) postScale(-1f, 1f)
        }
        val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (transformed != source) source.recycle()
        return transformed
    }

    private fun compositeFrame(
        fg: Bitmap,
        maskBuffer: ByteBuffer,
        maskWidth: Int,
        maskHeight: Int,
        mode: GreenScreenMode
    ): Bitmap {
        val w = fg.width
        val h = fg.height
        if (w != cachedWidth || h != cachedHeight) {
            val total = w * h
            outPixels = IntArray(total)
            fgPixels = IntArray(total)
            bgPixels = IntArray(total)
            blurredPixels = IntArray(total)
            cachedWidth = w
            cachedHeight = h
        }

        fg.getPixels(fgPixels, 0, w, 0, 0, w, h)

        val bgSource = when (mode) {
            GreenScreenMode.BLUR -> {
                fastBoxBlur(fgPixels, blurredPixels, w, h, radius = if (isLowRamDevice) 6 else 10)
                null
            }
            GreenScreenMode.CUSTOM_PHOTO -> {
                customBgBitmap ?: getOrCreateBuiltInBackground(GreenScreenMode.STUDIO_NEON, w, h)
            }
            else -> getOrCreateBuiltInBackground(mode, w, h)
        }

        val activeBg = if (bgSource != null) {
            val scaledBg = if (bgSource.width == w && bgSource.height == h) {
                bgSource
            } else {
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { dst ->
                    val c = Canvas(dst)
                    val srcRect = computeCenterCropRect(bgSource.width, bgSource.height, w, h)
                    c.drawBitmap(bgSource, srcRect, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
            scaledBg.getPixels(bgPixels, 0, w, 0, 0, w, h)
            if (scaledBg != bgSource) scaledBg.recycle()
            bgPixels
        } else {
            blurredPixels
        }

        maskBuffer.rewind()
        val maskFloats = maskBuffer.asFloatBuffer()
        val scaleX = maskWidth.toFloat() / w.toFloat()
        val scaleY = maskHeight.toFloat() / h.toFloat()

        for (y in 0 until h) {
            val my = (y * scaleY).toInt().coerceIn(0, maskHeight - 1)
            val maskRow = my * maskWidth
            val rowOffset = y * w
            for (x in 0 until w) {
                val mx = (x * scaleX).toInt().coerceIn(0, maskWidth - 1)
                val confidence = maskFloats.get(maskRow + mx)
                val idx = rowOffset + x
                outPixels[idx] = blendForegroundBackground(fgPixels[idx], activeBg[idx], confidence)
            }
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun getOrCreateBuiltInBackground(mode: GreenScreenMode, w: Int, h: Int): Bitmap {
        val existing = builtInCache[mode]
        if (existing != null && !existing.isRecycled && existing.width == w && existing.height == h) {
            return existing
        }
        val drawableRes = when (mode) {
            GreenScreenMode.DUBAI_BURJ -> com.arshfaris.xflox.R.drawable.bg_virtual_dubai_burj_1798229950329
            GreenScreenMode.LUSH_GARDEN -> com.arshfaris.xflox.R.drawable.bg_virtual_lush_garden_1798229952592
            GreenScreenMode.TRAVEL_BEACH -> com.arshfaris.xflox.R.drawable.bg_virtual_tropical_beach_1798229951832
            else -> 0
        }
        val decodedFromDrawable = if (drawableRes != 0 && appContext != null) {
            runCatching {
                val raw = BitmapFactory.decodeResource(appContext!!.resources, drawableRes) ?: return@runCatching null
                val out = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                val srcRect = computeCenterCropRect(raw.width, raw.height, w, h)
                c.drawBitmap(raw, srcRect, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                raw.recycle()
                out
            }.getOrNull()
        } else {
            null
        }
        val bmp = decodedFromDrawable ?: generateBuiltInBackgroundBitmap(mode, w, h)
        builtInCache[mode] = bmp
        return bmp
    }

    fun close() {
        currentMode = GreenScreenMode.OFF
        runCatching { segmenter?.close() }
        segmenter = null
        builtInCache.values.forEach { if (!it.isRecycled) runCatching { it.recycle() } }
        builtInCache.clear()
        customBgBitmap?.let { if (!it.isRecycled) runCatching { it.recycle() } }
        customBgBitmap = null
        lastComposited = null
        runCatching { executor.shutdown() }
    }

    companion object {
        /**
         * Pure pixel alpha-blending with soft edge feathering (unit-test friendly).
         */
        fun blendForegroundBackground(fgColor: Int, bgColor: Int, confidence: Float): Int {
            // Smoothstep feathering around person edge for natural hair/face/shoulder preservation
            val alpha = when {
                confidence <= 0.22f -> 0f
                confidence >= 0.72f -> 1f
                else -> (confidence - 0.22f) / 0.50f
            }
            if (alpha <= 0.001f) return bgColor
            if (alpha >= 0.999f) return fgColor
            val inv = 1f - alpha
            val r = (Color.red(fgColor) * alpha + Color.red(bgColor) * inv).toInt().coerceIn(0, 255)
            val g = (Color.green(fgColor) * alpha + Color.green(bgColor) * inv).toInt().coerceIn(0, 255)
            val b = (Color.blue(fgColor) * alpha + Color.blue(bgColor) * inv).toInt().coerceIn(0, 255)
            return Color.argb(255, r, g, b)
        }

        private fun computeCenterCropRect(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
            val srcAspect = srcW.toFloat() / srcH.coerceAtLeast(1)
            val dstAspect = dstW.toFloat() / dstH.coerceAtLeast(1)
            return if (srcAspect > dstAspect) {
                val cropW = (srcH * dstAspect).toInt()
                val left = ((srcW - cropW) / 2).coerceAtLeast(0)
                Rect(left, 0, left + cropW, srcH)
            } else {
                val cropH = (srcW / dstAspect).toInt()
                val top = ((srcH - cropH) / 2).coerceAtLeast(0)
                Rect(0, top, srcW, top + cropH)
            }
        }

        /**
         * Lightweight fast downsampled box blur for smooth real-time portrait background bokeh.
         */
        private fun fastBoxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
            val step = 4
            val smallW = (w / step).coerceAtLeast(1)
            val smallH = (h / step).coerceAtLeast(1)
            val small = IntArray(smallW * smallH)
            for (sy in 0 until smallH) {
                val y = (sy * step).coerceAtMost(h - 1)
                for (sx in 0 until smallW) {
                    val x = (sx * step).coerceAtMost(w - 1)
                    small[sy * smallW + sx] = src[y * w + x]
                }
            }
            val rBlur = (radius / 2).coerceIn(1, 4)
            val blurredSmall = IntArray(smallW * smallH)
            for (y in 0 until smallH) {
                for (x in 0 until smallW) {
                    var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                    val y0 = (y - rBlur).coerceAtLeast(0)
                    val y1 = (y + rBlur).coerceAtMost(smallH - 1)
                    val x0 = (x - rBlur).coerceAtLeast(0)
                    val x1 = (x + rBlur).coerceAtMost(smallW - 1)
                    for (yy in y0..y1) {
                        val row = yy * smallW
                        for (xx in x0..x1) {
                            val c = small[row + xx]
                            sr += Color.red(c)
                            sg += Color.green(c)
                            sb += Color.blue(c)
                            cnt++
                        }
                    }
                    blurredSmall[y * smallW + x] = Color.rgb(sr / cnt, sg / cnt, sb / cnt)
                }
            }
            for (y in 0 until h) {
                val sy = (y / step).coerceAtMost(smallH - 1)
                val sRow = sy * smallW
                val dRow = y * w
                for (x in 0 until w) {
                    val sx = (x / step).coerceAtMost(smallW - 1)
                    dst[dRow + x] = blurredSmall[sRow + sx]
                }
            }
        }

        /**
         * Generates stylish studio and travel scenes on-device with zero network downloads.
         */
        fun generateBuiltInBackgroundBitmap(mode: GreenScreenMode, w: Int, h: Int): Bitmap {
            val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val wf = w.toFloat()
            val hf = h.toFloat()

            when (mode) {
                GreenScreenMode.STUDIO_NEON -> {
                    paint.shader = LinearGradient(
                        0f, 0f, wf, hf,
                        intArrayOf(Color.rgb(12, 8, 36), Color.rgb(34, 10, 74), Color.rgb(6, 56, 88)),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, wf, hf, paint)
                    // Soft neon studio ring & bokeh orbs
                    paint.shader = RadialGradient(wf * 0.25f, hf * 0.28f, wf * 0.48f, Color.argb(150, 255, 45, 149), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(wf * 0.25f, hf * 0.28f, wf * 0.48f, paint)
                    paint.shader = RadialGradient(wf * 0.80f, hf * 0.64f, wf * 0.52f, Color.argb(150, 0, 232, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(wf * 0.80f, hf * 0.64f, wf * 0.52f, paint)
                }
                GreenScreenMode.STUDIO_SUNSET -> {
                    paint.shader = LinearGradient(
                        0f, 0f, 0f, hf,
                        intArrayOf(Color.rgb(52, 16, 78), Color.rgb(186, 58, 92), Color.rgb(255, 152, 68), Color.rgb(255, 224, 130)),
                        floatArrayOf(0f, 0.36f, 0.72f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, wf, hf, paint)
                    paint.shader = RadialGradient(wf * 0.5f, hf * 0.58f, wf * 0.42f, Color.argb(220, 255, 245, 180), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(wf * 0.5f, hf * 0.58f, wf * 0.42f, paint)
                }
                GreenScreenMode.TRAVEL_BEACH -> {
                    // Sky
                    paint.shader = LinearGradient(
                        0f, 0f, 0f, hf * 0.58f,
                        intArrayOf(Color.rgb(20, 128, 224), Color.rgb(108, 212, 250), Color.rgb(255, 240, 200)),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, wf, hf * 0.58f, paint)
                    // Ocean
                    paint.shader = LinearGradient(
                        0f, hf * 0.58f, 0f, hf * 0.80f,
                        intArrayOf(Color.rgb(0, 138, 178), Color.rgb(0, 212, 185)),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, hf * 0.58f, wf, hf * 0.80f, paint)
                    // Sand
                    paint.shader = LinearGradient(
                        0f, hf * 0.80f, 0f, hf,
                        intArrayOf(Color.rgb(244, 216, 152), Color.rgb(214, 168, 98)),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, hf * 0.80f, wf, hf, paint)
                    // Sun glow
                    paint.shader = RadialGradient(wf * 0.72f, hf * 0.24f, wf * 0.30f, Color.argb(245, 255, 250, 200), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(wf * 0.72f, hf * 0.24f, wf * 0.30f, paint)
                }
                GreenScreenMode.DUBAI_BURJ -> {
                    paint.shader = LinearGradient(
                        0f, 0f, 0f, hf,
                        intArrayOf(Color.rgb(12, 34, 68), Color.rgb(66, 98, 134), Color.rgb(225, 166, 108)),
                        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, wf, hf, paint)
                    paint.shader = null
                    val towerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(210, 232, 252) }
                    canvas.drawRect(wf * 0.485f, hf * 0.10f, wf * 0.515f, hf * 0.85f, towerPaint)
                    canvas.drawRect(wf * 0.46f, hf * 0.42f, wf * 0.54f, hf * 0.85f, towerPaint)
                }
                GreenScreenMode.LUSH_GARDEN -> {
                    paint.shader = LinearGradient(
                        0f, 0f, wf, hf,
                        intArrayOf(Color.rgb(26, 96, 48), Color.rgb(42, 138, 66), Color.rgb(16, 62, 32)),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, wf, hf, paint)
                    paint.shader = RadialGradient(wf * 0.35f, hf * 0.25f, wf * 0.45f, Color.argb(120, 250, 240, 150), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(wf * 0.35f, hf * 0.25f, wf * 0.45f, paint)
                }
                else -> {
                    // TRAVEL_CITY Night Skyline
                    paint.shader = LinearGradient(
                        0f, 0f, 0f, hf,
                        intArrayOf(Color.rgb(5, 10, 28), Color.rgb(18, 24, 62), Color.rgb(10, 14, 34)),
                        null, Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, wf, hf, paint)
                    paint.shader = null
                    // Soft city skyline silhouettes + glowing windows
                    val buildingPaint = Paint().apply { color = Color.rgb(14, 18, 36) }
                    val windowPaint = Paint().apply { color = Color.argb(180, 255, 216, 118) }
                    val bars = listOf(
                        0.00f to 0.62f, 0.14f to 0.48f, 0.28f to 0.55f,
                        0.44f to 0.40f, 0.58f to 0.52f, 0.74f to 0.44f, 0.88f to 0.58f
                    )
                    for ((i, pair) in bars.withIndex()) {
                        val bx = pair.first * wf
                        val bw = 0.15f * wf
                        val by = pair.second * hf
                        canvas.drawRect(bx, by, bx + bw, hf, buildingPaint)
                        var wy = by + hf * 0.03f
                        while (wy < hf * 0.92f) {
                            var wx = bx + wf * 0.02f
                            while (wx < bx + bw - wf * 0.02f) {
                                if (((wx.toInt() + wy.toInt() + i * 7) % 3) != 0) {
                                    canvas.drawRect(wx, wy, wx + wf * 0.018f, wy + hf * 0.014f, windowPaint)
                                }
                                wx += wf * 0.034f
                            }
                            wy += hf * 0.036f
                        }
                    }
                    // Neon sky reflection
                    paint.shader = RadialGradient(wf * 0.5f, hf * 0.85f, wf * 0.60f, Color.argb(120, 0, 212, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    canvas.drawCircle(wf * 0.5f, hf * 0.85f, wf * 0.60f, paint)
                }
            }
            return bmp
        }
    }
}
