package com.arshfaris.xflox.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.media.FaceDetector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

data class OwnerFaceTemplate(
    val sampleCount: Int,
    val registeredAt: Long,
    val centroid: FloatArray,
    val samples: List<FloatArray>
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OwnerFaceTemplate) return false
        return sampleCount == other.sampleCount &&
            registeredAt == other.registeredAt &&
            centroid.contentEquals(other.centroid)
    }

    override fun hashCode(): Int {
        var result = sampleCount
        result = 31 * result + registeredAt.hashCode()
        result = 31 * result + centroid.contentHashCode()
        return result
    }
}

/**
 * Fully offline, local-only storage for the owner's normalized facial descriptor.
 * Stored inside app-private filesDir/security/ with .nomedia — never synced or uploaded.
 */
class OwnerFaceTemplateStore(private val context: Context) {

    private val securityDir: File
        get() = File(context.filesDir, "security").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) runCatching { noMedia.createNewFile() }
        }

    private val templateFile: File
        get() = File(securityDir, "owner_face_template.json")

    fun loadTemplate(): OwnerFaceTemplate? {
        return runCatching {
            val file = templateFile
            if (!file.exists()) return null
            val json = JSONObject(file.readText())
            val centroidArr = json.getJSONArray("centroid")
            val centroid = FloatArray(centroidArr.length()) { i ->
                centroidArr.getDouble(i).toFloat()
            }
            if (centroid.isEmpty()) return null

            val samplesJson = json.optJSONArray("samples") ?: JSONArray()
            val samples = buildList {
                for (i in 0 until samplesJson.length()) {
                    val arr = samplesJson.getJSONArray(i)
                    val vec = FloatArray(arr.length()) { j -> arr.getDouble(j).toFloat() }
                    if (vec.size == centroid.size) add(vec)
                }
            }
            OwnerFaceTemplate(
                sampleCount = json.optInt("sampleCount", samples.size.coerceAtLeast(1)),
                registeredAt = json.optLong("registeredAt", 0L),
                centroid = centroid,
                samples = if (samples.isNotEmpty()) samples else listOf(centroid)
            )
        }.getOrNull()
    }

    fun hasRegisteredFace(): Boolean = loadTemplate() != null

    fun saveTemplate(samples: List<FloatArray>): OwnerFaceTemplate {
        require(samples.isNotEmpty()) { "At least one face sample is required" }
        val normalizedSamples = samples.map { OwnerFaceDescriptorExtractor.l2Normalize(it) }
        val centroid = OwnerFaceDescriptorExtractor.averageAndNormalize(normalizedSamples)
        val now = System.currentTimeMillis()
        val template = OwnerFaceTemplate(
            sampleCount = normalizedSamples.size,
            registeredAt = now,
            centroid = centroid,
            samples = normalizedSamples
        )

        val json = JSONObject().apply {
            put("sampleCount", template.sampleCount)
            put("registeredAt", template.registeredAt)
            put("centroid", JSONArray().apply {
                centroid.forEach { put(it.toDouble()) }
            })
            put("samples", JSONArray().apply {
                normalizedSamples.forEach { vec ->
                    put(JSONArray().apply { vec.forEach { put(it.toDouble()) } })
                }
            })
        }
        templateFile.writeText(json.toString())
        context.getSharedPreferences("xflox_privacy_sync", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("owner_face_registered", true)
            .apply()
        bumpRevision()
        return template
    }

    fun deleteTemplate() {
        runCatching {
            val file = templateFile
            if (file.exists()) file.delete()
        }
        context.getSharedPreferences("xflox_privacy_sync", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("owner_face_registered", false)
            .apply()
        bumpRevision()
    }

    companion object {
        private val _revision = MutableStateFlow(0)
        val revision: StateFlow<Int> = _revision.asStateFlow()

        internal fun bumpRevision() {
            _revision.value += 1
        }
    }
}

data class FaceFrameAnalysis(
    val faceCount: Int,
    val primaryDescriptor: FloatArray? = null,
    val averageLuma: Float = 0f,
    val qualityOk: Boolean = false
)

/**
 * Extracts an eye-aligned, illumination-normalized 128-dim facial descriptor
 * using android.media.FaceDetector eye coordinates + luminance/gradient structure.
 * Completely offline and zero extra ML binary bloat.
 */
object OwnerFaceDescriptorExtractor {
    const val MATCH_THRESHOLD = 0.76f
    const val MIN_EYE_DISTANCE_PX = 14f
    const val MIN_CONFIDENCE = 0.42f
    const val LOW_LIGHT_LUMA_THRESHOLD = 46f

    private const val GRID = 8 // 8x8 luminance (64) + 8x8 gradient magnitude (64) = 128 dims

    fun analyzeFrame(uprightBitmap: Bitmap): FaceFrameAnalysis {
        // Ensure even width and RGB_565 as required by android.media.FaceDetector
        val targetWidth = 192
        val aspect = uprightBitmap.height.toFloat() / uprightBitmap.width.coerceAtLeast(1).toFloat()
        val targetHeight = (targetWidth * aspect).toInt().coerceIn(120, 288)

        val rgb565 = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.RGB_565)
        var alignedCrop: Bitmap? = null
        return try {
            val canvas = Canvas(rgb565)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(uprightBitmap, null, Rect(0, 0, targetWidth, targetHeight), paint)

            val avgLuma = computeAverageLuma(rgb565)
            val maxFaces = 3
            val faces = arrayOfNulls<FaceDetector.Face>(maxFaces)
            val found = FaceDetector(targetWidth, targetHeight, maxFaces).findFaces(rgb565, faces)
            val validFaces = buildList {
                for (i in 0 until found) {
                    val f = faces[i] ?: continue
                    if (f.confidence() >= MIN_CONFIDENCE && f.eyesDistance() >= MIN_EYE_DISTANCE_PX) {
                        add(f)
                    }
                }
            }

            if (validFaces.size != 1) {
                return FaceFrameAnalysis(
                    faceCount = validFaces.size,
                    primaryDescriptor = null,
                    averageLuma = avgLuma,
                    qualityOk = false
                )
            }

            val face = validFaces.first()
            val mid = PointF()
            face.getMidPoint(mid)
            val eyeDist = face.eyesDistance()

            // Anchor canonical eye-aligned face patch covering brows -> eyes -> nose -> mouth -> chin
            val cropLeft = (mid.x - eyeDist * 1.32f).toInt().coerceIn(0, targetWidth - 16)
            val cropTop = (mid.y - eyeDist * 1.05f).toInt().coerceIn(0, targetHeight - 16)
            val cropRight = (mid.x + eyeDist * 1.32f).toInt().coerceIn(cropLeft + 16, targetWidth)
            val cropBottom = (mid.y + eyeDist * 1.92f).toInt().coerceIn(cropTop + 16, targetHeight)

            val cropW = cropRight - cropLeft
            val cropH = cropBottom - cropTop
            if (cropW < 24 || cropH < 24) {
                return FaceFrameAnalysis(
                    faceCount = 1,
                    primaryDescriptor = null,
                    averageLuma = avgLuma,
                    qualityOk = false
                )
            }

            // Sample canonical 32x32 grayscale matrix for descriptor computation
            val sampleSize = 32
            val crop = Bitmap.createBitmap(rgb565, cropLeft, cropTop, cropW, cropH)
            alignedCrop = crop
            val scaled = Bitmap.createScaledBitmap(crop, sampleSize, sampleSize, true)
            try {
                val gray = FloatArray(sampleSize * sampleSize)
                for (y in 0 until sampleSize) {
                    for (x in 0 until sampleSize) {
                        val px = scaled.getPixel(x, y)
                        gray[y * sampleSize + x] =
                            0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
                    }
                }
                val descriptor = extractDescriptorFromGrayscale(gray, sampleSize)
                FaceFrameAnalysis(
                    faceCount = 1,
                    primaryDescriptor = descriptor,
                    averageLuma = avgLuma,
                    qualityOk = true
                )
            } finally {
                if (scaled !== crop) scaled.recycle()
            }
        } finally {
            alignedCrop?.recycle()
            rgb565.recycle()
        }
    }

    /**
     * Pure Kotlin 128-dim descriptor (64 z-scored pooled intensities + 64 pooled gradient edges).
     * Highly invariant to brightness shifts and uniform screen-flash illumination.
     */
    fun extractDescriptorFromGrayscale(gray: FloatArray, size: Int): FloatArray {
        val total = size * size
        require(gray.size == total && size >= GRID && size % GRID == 0) {
            "Expected square grayscale matrix divisible by $GRID"
        }

        // Global z-score normalization to remove brightness & exposure differences
        var sum = 0f
        for (v in gray) sum += v
        val mean = sum / total.toFloat()

        var varianceSum = 0f
        for (v in gray) {
            val d = v - mean
            varianceSum += d * d
        }
        val std = sqrt(varianceSum / total.toFloat()).coerceAtLeast(1e-3f)
        val norm = FloatArray(total) { i -> ((gray[i] - mean) / std).coerceIn(-3f, 3f) }

        val block = size / GRID
        val descriptor = FloatArray(GRID * GRID * 2)

        // First 64 dims: pooled normalized facial intensity map
        for (gy in 0 until GRID) {
            for (gx in 0 until GRID) {
                var blockSum = 0f
                for (dy in 0 until block) {
                    val y = gy * block + dy
                    for (dx in 0 until block) {
                        val x = gx * block + dx
                        blockSum += norm[y * size + x]
                    }
                }
                descriptor[gy * GRID + gx] = blockSum / (block * block).toFloat()
            }
        }

        // Next 64 dims: pooled gradient magnitude structure (eyes/brows/nose/lips geometry)
        val offset = GRID * GRID
        for (gy in 0 until GRID) {
            for (gx in 0 until GRID) {
                var gradSum = 0f
                for (dy in 0 until block) {
                    val y = gy * block + dy
                    val yUp = (y - 1).coerceAtLeast(0)
                    val yDn = (y + 1).coerceAtMost(size - 1)
                    for (dx in 0 until block) {
                        val x = gx * block + dx
                        val xLt = (x - 1).coerceAtLeast(0)
                        val xRt = (x + 1).coerceAtMost(size - 1)
                        val gxVal = norm[y * size + xRt] - norm[y * size + xLt]
                        val gyVal = norm[yDn * size + x] - norm[yUp * size + x]
                        gradSum += sqrt(gxVal * gxVal + gyVal * gyVal)
                    }
                }
                descriptor[offset + gy * GRID + gx] = gradSum / (block * block).toFloat()
            }
        }

        return l2Normalize(descriptor)
    }

    fun l2Normalize(vec: FloatArray): FloatArray {
        var sq = 0f
        for (v in vec) sq += v * v
        val mag = sqrt(sq)
        if (mag < 1e-6f) return vec.copyOf()
        return FloatArray(vec.size) { i -> vec[i] / mag }
    }

    fun averageAndNormalize(samples: List<FloatArray>): FloatArray {
        val dim = samples.first().size
        val acc = FloatArray(dim)
        samples.forEach { sample ->
            for (i in 0 until dim) acc[i] += sample[i]
        }
        return l2Normalize(acc)
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || a.size != b.size) return 0f
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom < 1e-6f) 0f else (dot / denom).coerceIn(-1f, 1f)
    }

    fun computeMatchScore(candidate: FloatArray, template: OwnerFaceTemplate): Float {
        val centroidSim = cosineSimilarity(candidate, template.centroid)
        var maxSampleSim = centroidSim
        for (sample in template.samples) {
            val s = cosineSimilarity(candidate, sample)
            if (s > maxSampleSim) maxSampleSim = s
        }
        return (centroidSim * 0.65f) + (maxSampleSim * 0.35f)
    }

    fun matchesOwner(
        candidate: FloatArray,
        template: OwnerFaceTemplate,
        threshold: Float = MATCH_THRESHOLD
    ): Boolean = computeMatchScore(candidate, template) >= threshold

    private fun computeAverageLuma(bitmap: Bitmap): Float {
        val step = 8
        var sum = 0f
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                sum += 0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
                count += 1
                x += step
            }
            y += step
        }
        return if (count == 0) 0f else sum / count.toFloat()
    }
}

/**
 * Pure Kotlin detector for the discreet Secret Header Triple-Tap gesture.
 */
class SecretTripleTapDetector(
    private val windowMillis: Long = 900L
) {
    private val tapTimestamps = ArrayDeque<Long>(4)

    fun registerTap(nowMillis: Long): Boolean {
        while (tapTimestamps.isNotEmpty() && (nowMillis - tapTimestamps.first()) > windowMillis) {
            tapTimestamps.removeFirst()
        }
        tapTimestamps.addLast(nowMillis)
        if (tapTimestamps.size >= 3) {
            tapTimestamps.clear()
            return true
        }
        return false
    }

    fun reset() {
        tapTimestamps.clear()
    }
}
