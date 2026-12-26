package com.arshfaris.xflox.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

enum class CaptureDestination(val label: String) {
    FEED("Feed"),
    REELS("Reels"),
    STORY("Story")
}

enum class FilterCategory(val label: String) {
    ALL("All"),
    AESTHETIC("Aesthetic"),
    VIBRANT("Vibrant"),
    CINEMA_RETRO("Cinema & Film")
}

/**
 * Curated Instagram-style aesthetic color LUT presets with real-time intensity (0%..100%),
 * soft skin-glow bloom, light leaks, film grain, and monochrome contrast curves.
 */
enum class CameraFilterPreset(
    val displayName: String,
    val category: FilterCategory,
    val matrixValues: FloatArray,
    val overlayTint: Color,
    val overlayAlpha: Float,
    val glowAccent: Color,
    val vignetteAlpha: Float = 0f,
    val leakColor: Color = Color.Transparent,
    val leakAlpha: Float = 0f,
    val bloomColor: Color = Color.Transparent,
    val bloomAlpha: Float = 0f,
    val isSoftSkin: Boolean = false,
    val hasFilmGrain: Boolean = false,
    val previewSwatchTop: Color = Color(0xFFFFFFFF),
    val previewSwatchBottom: Color = Color(0xFF0F172A)
) {
    ORIGINAL(
        displayName = "Original",
        category = FilterCategory.ALL,
        matrixValues = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color.Transparent,
        overlayAlpha = 0f,
        glowAccent = Color(0xFF00F2FF),
        previewSwatchTop = Color(0xFF94A3B8),
        previewSwatchBottom = Color(0xFF1E293B)
    ),

    PARIS(
        displayName = "Paris",
        category = FilterCategory.AESTHETIC,
        // Warm pastel cream-rose tones, gentle brightening, silky smooth skin lift
        matrixValues = floatArrayOf(
            1.14f, 0.06f, 0.03f, 0f, 18f,
            0.03f, 1.11f, 0.04f, 0f, 16f,
            0.04f, 0.05f, 1.16f, 0f, 22f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFFFFE4EF),
        overlayAlpha = 0.09f,
        glowAccent = Color(0xFFF9A8D4),
        vignetteAlpha = 0.05f,
        bloomColor = Color(0xFFFFF1F6),
        bloomAlpha = 0.24f,
        isSoftSkin = true,
        previewSwatchTop = Color(0xFFFFF1F6),
        previewSwatchBottom = Color(0xFFF472B6)
    ),

    LOS_ANGELES(
        displayName = "Los Angeles",
        category = FilterCategory.AESTHETIC,
        // Golden hour rich sunlight, vibrant oranges, soft lifted contrast
        matrixValues = floatArrayOf(
            1.22f, 0.10f, 0.00f, 0f, 16f,
            0.05f, 1.10f, 0.02f, 0f, 10f,
            0.00f, 0.02f, 0.80f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFFFF9800),
        overlayAlpha = 0.08f,
        glowAccent = Color(0xFFFFB74D),
        vignetteAlpha = 0.12f,
        leakColor = Color(0xFFFFA726),
        leakAlpha = 0.20f,
        bloomColor = Color(0xFFFFF3E0),
        bloomAlpha = 0.14f,
        previewSwatchTop = Color(0xFFFDE047),
        previewSwatchBottom = Color(0xFFEA580C)
    ),

    TOKYO(
        displayName = "Tokyo",
        category = FilterCategory.CINEMA_RETRO,
        // Moody cyberpunk: deep midnight blues, neon pink/cyan highlights, cinematic contrast
        matrixValues = floatArrayOf(
            1.08f, -0.06f, 0.18f, 0f, -8f,
            -0.04f, 1.06f, 0.18f, 0f, 2f,
            0.16f, 0.12f, 1.34f, 0f, 18f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFF00E5FF),
        overlayAlpha = 0.06f,
        glowAccent = Color(0xFF00F5FF),
        vignetteAlpha = 0.24f,
        leakColor = Color(0xFFFF007F),
        leakAlpha = 0.18f,
        previewSwatchTop = Color(0xFF00F5FF),
        previewSwatchBottom = Color(0xFF831843)
    ),

    OSLO(
        displayName = "Oslo",
        category = FilterCategory.AESTHETIC,
        // Clean minimal: crisp bright whites, subtly desaturated greens, airy Nordic light
        matrixValues = floatArrayOf(
            1.14f, 0.06f, 0.03f, 0f, 16f,
            0.05f, 1.02f, 0.08f, 0f, 16f,
            0.04f, 0.10f, 1.18f, 0f, 22f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFFF0FDFA),
        overlayAlpha = 0.06f,
        glowAccent = Color(0xFF7DD3FC),
        vignetteAlpha = 0.02f,
        bloomColor = Color(0xFFF8FAFC),
        bloomAlpha = 0.18f,
        previewSwatchTop = Color(0xFFF8FAFC),
        previewSwatchBottom = Color(0xFF38BDF8)
    ),

    CLARENDON(
        displayName = "Clarendon",
        category = FilterCategory.VIBRANT,
        // High-contrast punchy cool cyan highlights & crisp vibrant depth
        matrixValues = floatArrayOf(
            1.24f, -0.08f, -0.04f, 0f, -6f,
            -0.06f, 1.26f, -0.02f, 0f, -2f,
            -0.04f, 0.04f, 1.36f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFF38BDF8),
        overlayAlpha = 0.05f,
        glowAccent = Color(0xFF38BDF8),
        vignetteAlpha = 0.14f,
        previewSwatchTop = Color(0xFF67E8F9),
        previewSwatchBottom = Color(0xFF1D4ED8)
    ),

    JUNO(
        displayName = "Juno",
        category = FilterCategory.VIBRANT,
        // Warm vibrant reds & yellows + deep punchy shadows for standout travel/portrait pops
        matrixValues = floatArrayOf(
            1.30f, 0.04f, -0.08f, 0f, -4f,
            0.02f, 1.20f, -0.06f, 0f, -4f,
            -0.08f, -0.02f, 1.18f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFFFB7185),
        overlayAlpha = 0.05f,
        glowAccent = Color(0xFFFF5E7E),
        vignetteAlpha = 0.15f,
        leakColor = Color(0xFFF59E0B),
        leakAlpha = 0.10f,
        previewSwatchTop = Color(0xFFFF8A65),
        previewSwatchBottom = Color(0xFFBE185D)
    ),

    VINTAGE_1998(
        displayName = "Vintage 1998",
        category = FilterCategory.CINEMA_RETRO,
        // Retro VHS: warm creamy highlights, lifted faded shadows, organic film grain & light leaks
        matrixValues = floatArrayOf(
            1.04f, 0.10f, 0.04f, 0f, 20f,
            0.05f, 0.98f, 0.06f, 0f, 16f,
            0.02f, 0.08f, 0.80f, 0f, 18f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFFF59E0B),
        overlayAlpha = 0.07f,
        glowAccent = Color(0xFFFBBF24),
        vignetteAlpha = 0.28f,
        leakColor = Color(0xFFFF6D00),
        leakAlpha = 0.22f,
        hasFilmGrain = true,
        previewSwatchTop = Color(0xFFFDE68A),
        previewSwatchBottom = Color(0xFF78350F)
    ),

    NOIR_PRO(
        displayName = "Noir Pro",
        category = FilterCategory.CINEMA_RETRO,
        // High-contrast dramatic monochrome black & white
        matrixValues = floatArrayOf(
            0.38f, 0.70f, 0.18f, 0f, -18f,
            0.38f, 0.70f, 0.18f, 0f, -18f,
            0.38f, 0.70f, 0.18f, 0f, -18f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color.Transparent,
        overlayAlpha = 0f,
        glowAccent = Color(0xFFE2E8F0),
        vignetteAlpha = 0.34f,
        previewSwatchTop = Color(0xFFF1F5F9),
        previewSwatchBottom = Color(0xFF090D16)
    ),

    CLASSIC_BW(
        displayName = "Classic B&W",
        category = FilterCategory.CINEMA_RETRO,
        // Timeless silver-gelatin monochrome with rich midtones and subtle film grain
        matrixValues = floatArrayOf(
            0.33f, 0.59f, 0.11f, 0f, -4f,
            0.33f, 0.59f, 0.11f, 0f, -4f,
            0.33f, 0.59f, 0.11f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFF1F2937),
        overlayAlpha = 0.04f,
        glowAccent = Color(0xFFCBD5E1),
        vignetteAlpha = 0.22f,
        hasFilmGrain = true,
        previewSwatchTop = Color(0xFFE2E8F0),
        previewSwatchBottom = Color(0xFF1E293B)
    ),

    GOLDEN_HOUR(
        displayName = "Golden Hour",
        category = FilterCategory.AESTHETIC,
        // Warm amber sunset radiance with glowing skin lift and honey highlights
        matrixValues = floatArrayOf(
            1.26f, 0.12f, 0.02f, 0f, 20f,
            0.06f, 1.12f, 0.02f, 0f, 12f,
            -0.02f, 0.02f, 0.76f, 0f, -10f,
            0f, 0f, 0f, 1f, 0f
        ),
        overlayTint = Color(0xFFFFB300),
        overlayAlpha = 0.10f,
        glowAccent = Color(0xFFFFC107),
        vignetteAlpha = 0.14f,
        leakColor = Color(0xFFFF8F00),
        leakAlpha = 0.26f,
        bloomColor = Color(0xFFFFECB3),
        bloomAlpha = 0.22f,
        isSoftSkin = true,
        previewSwatchTop = Color(0xFFFEF08A),
        previewSwatchBottom = Color(0xFFD97706)
    );

    fun scaledMatrixValues(intensity: Float = 1f): FloatArray {
        val alpha = intensity.coerceIn(0f, 1f)
        if (alpha <= 0.001f) {
            return floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        }
        if (alpha >= 0.999f) return matrixValues
        val identity = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        return FloatArray(20) { i ->
            identity[i] + (matrixValues[i] - identity[i]) * alpha
        }
    }

    /**
     * Converts the 4x5 Android ColorMatrix (with 0..255 offsets) into a column-major
     * 4x4 OpenGL homogeneous matrix compatible with Media3 `RgbMatrix`.
     */
    fun toOpenGl4x4Matrix(intensity: Float = 1f): FloatArray {
        val m = scaledMatrixValues(intensity)
        return floatArrayOf(
            m[0], m[5], m[10], 0f,
            m[1], m[6], m[11], 0f,
            m[2], m[7], m[12], 0f,
            m[4] / 255f, m[9] / 255f, m[14] / 255f, 1f
        )
    }

    fun toComposeColorFilter(intensity: Float = 1f): ColorFilter? {
        if (this == ORIGINAL || intensity <= 0.01f) return null
        return ColorFilter.colorMatrix(ComposeColorMatrix(scaledMatrixValues(intensity)))
    }

    companion object {
        const val BAKED_PREFIX = "Baked: "

        fun fromName(raw: String?): CameraFilterPreset {
            val clean = raw?.trim().orEmpty()
            if (clean.isEmpty() || clean.startsWith(BAKED_PREFIX, ignoreCase = true)) {
                return ORIGINAL
            }
            return entries.firstOrNull {
                it.displayName.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: ORIGINAL
        }

        fun badgeLabel(raw: String?): String {
            val clean = raw?.trim().orEmpty()
            return if (clean.startsWith(BAKED_PREFIX, ignoreCase = true)) {
                clean.removePrefix(BAKED_PREFIX).trim()
            } else {
                clean
            }
        }
    }
}

/**
 * Draws atmospheric filter finishes (tint, Paris/Glam soft bloom, Golden Hour / Tokyo / VHS light leak,
 * vignette, and organic 1998 VHS film grain) onto any [Canvas] for photo/video baking.
 */
fun drawFilterAtmosphereOnCanvas(
    canvas: Canvas,
    width: Int,
    height: Int,
    preset: CameraFilterPreset,
    intensity: Float,
    seed: Int = 1998
) {
    val alphaScale = intensity.coerceIn(0f, 1f)
    if (preset == CameraFilterPreset.ORIGINAL || alphaScale <= 0.01f) return

    val wf = width.toFloat()
    val hf = height.toFloat()

    if (preset.overlayAlpha > 0f && preset.overlayTint != Color.Transparent) {
        val tintPaint = Paint().apply {
            val c = preset.overlayTint
            color = android.graphics.Color.argb(
                (preset.overlayAlpha * alphaScale * 255).toInt().coerceIn(0, 255),
                (c.red * 255).toInt().coerceIn(0, 255),
                (c.green * 255).toInt().coerceIn(0, 255),
                (c.blue * 255).toInt().coerceIn(0, 255)
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, tintPaint)
    }

    if (preset.bloomAlpha > 0f && preset.bloomColor != Color.Transparent) {
        val c = preset.bloomColor
        val centerAlpha = (preset.bloomAlpha * alphaScale * 255).toInt().coerceIn(0, 145)
        val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf * 0.5f,
                hf * 0.40f,
                maxOf(wf, hf) * 0.72f,
                intArrayOf(
                    android.graphics.Color.argb(
                        centerAlpha,
                        (c.red * 255).toInt().coerceIn(0, 255),
                        (c.green * 255).toInt().coerceIn(0, 255),
                        (c.blue * 255).toInt().coerceIn(0, 255)
                    ),
                    android.graphics.Color.TRANSPARENT
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, bloomPaint)
    }

    if (preset.leakAlpha > 0f && preset.leakColor != Color.Transparent) {
        val lc = preset.leakColor
        val ga = preset.glowAccent
        val la = (preset.leakAlpha * alphaScale * 255).toInt().coerceIn(0, 165)
        val leakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
                intArrayOf(
                    android.graphics.Color.argb(
                        la,
                        (lc.red * 255).toInt().coerceIn(0, 255),
                        (lc.green * 255).toInt().coerceIn(0, 255),
                        (lc.blue * 255).toInt().coerceIn(0, 255)
                    ),
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.argb(
                        (la * 0.65f).toInt().coerceIn(0, 140),
                        (ga.red * 255).toInt().coerceIn(0, 255),
                        (ga.green * 255).toInt().coerceIn(0, 255),
                        (ga.blue * 255).toInt().coerceIn(0, 255)
                    )
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, leakPaint)
    }

    if (preset.hasFilmGrain) {
        val rng = Random(seed)
        val speckCount = ((width * height) / 480).coerceIn(220, 2800)
        val speckPaint = Paint().apply { strokeWidth = maxOf(1f, minOf(wf, hf) / 480f) }
        val maxAlpha = (36 * alphaScale).toInt().coerceIn(6, 48)
        for (i in 0 until speckCount) {
            val gx = rng.nextFloat() * wf
            val gy = rng.nextFloat() * hf
            val bright = rng.nextBoolean()
            val a = rng.nextInt(maxAlpha / 2, maxAlpha + 1)
            speckPaint.color = if (bright) {
                android.graphics.Color.argb(a, 255, 244, 224)
            } else {
                android.graphics.Color.argb(a, 26, 18, 12)
            }
            canvas.drawPoint(gx, gy, speckPaint)
        }
    }

    if (preset.vignetteAlpha > 0f) {
        val edgeAlpha = (preset.vignetteAlpha * alphaScale * 255).toInt().coerceIn(0, 195)
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wf / 2f,
                hf / 2f,
                maxOf(wf, hf) * 0.76f,
                intArrayOf(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.argb(edgeAlpha, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.54f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, wf, hf, vignettePaint)
    }
}

suspend fun bakeColorFilterToJpeg(
    context: Context,
    sourceUri: Uri,
    preset: CameraFilterPreset,
    intensity: Float = 1f
): Uri = withContext(Dispatchers.IO) {
    if (preset == CameraFilterPreset.ORIGINAL || intensity <= 0.01f) return@withContext sourceUri

    val alphaScale = intensity.coerceIn(0f, 1f)
    val decoded = loadOrientedBitmap(context, sourceUri) ?: return@withContext sourceUri
    val maxDim = 1600
    val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1))
    val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
    val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)

    val scaledBitmap = if (scale < 0.99f) {
        Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
            if (it !== decoded) decoded.recycle()
        }
    } else {
        decoded
    }

    val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(preset.scaledMatrixValues(alphaScale))
    }
    canvas.drawBitmap(scaledBitmap, 0f, 0f, paint)

    // Soft-focus dreamy glow pass for Paris skin-smoothing look
    if (preset.isSoftSkin) {
        val blurW = (targetW / 12).coerceAtLeast(16)
        val blurH = (targetH / 12).coerceAtLeast(16)
        val glowThumb = Bitmap.createScaledBitmap(output, blurW, blurH, true)
        val glowUp = Bitmap.createScaledBitmap(glowThumb, targetW, targetH, true)
        if (glowThumb !== glowUp) glowThumb.recycle()
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (48 * alphaScale).toInt().coerceIn(8, 56)
        }
        canvas.drawBitmap(glowUp, 0f, 0f, glowPaint)
        glowUp.recycle()
    }

    if (scaledBitmap !== output) {
        scaledBitmap.recycle()
    }

    drawFilterAtmosphereOnCanvas(
        canvas = canvas,
        width = targetW,
        height = targetH,
        preset = preset,
        intensity = alphaScale
    )

    val outFile = File(context.cacheDir, "xflox_filtered_${System.currentTimeMillis()}.jpg")
    FileOutputStream(outFile).use { stream ->
        output.compress(Bitmap.CompressFormat.JPEG, 92, stream)
    }
    output.recycle()
    Uri.fromFile(outFile)
}

fun loadOrientedBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
            }
        } else {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: return null
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            }
            if (!matrix.isIdentity) {
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                    if (it !== raw) raw.recycle()
                }
            } else {
                raw
            }
        }
    } catch (_: Exception) {
        null
    }
}
