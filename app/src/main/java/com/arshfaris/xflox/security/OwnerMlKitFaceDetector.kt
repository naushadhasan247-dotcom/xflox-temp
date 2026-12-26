package com.arshfaris.xflox.security

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Silent on-device Google ML Kit Face Detection analyzer for owner verification
 * and shoulder-surfer (2+ face) detection. Falls back cleanly to the platform
 * FaceDetector when ML Kit is unavailable (e.g. JVM unit tests).
 */
object OwnerMlKitFaceDetector {
    private const val TAG = "OwnerMlKitFace"
    private const val SAMPLE_SIZE = 32
    private const val MAX_HEAD_EULER_ABS_DEG = 38f
    private const val MIN_FACE_WIDTH_FRACTION = 0.14f

    @Volatile
    private var detectorRef: FaceDetector? = null

    private fun getDetector(): FaceDetector {
        detectorRef?.let { return it }
        synchronized(this) {
            detectorRef?.let { return it }
            val options = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(MIN_FACE_WIDTH_FRACTION)
                .build()
            return FaceDetection.getClient(options).also { detectorRef = it }
        }
    }

    /**
     * Analyzes an upright front-camera bitmap off the main thread using ML Kit Face Detection.
     * Computes exact face count (for instant 2+ peeker hiding) and extracts a 128-dim local
     * descriptor from the aligned single face crop.
     */
    fun analyzeFrameBlocking(uprightBitmap: Bitmap): FaceFrameAnalysis {
        if (isRobolectricTestRuntime()) {
            return OwnerFaceDescriptorExtractor.analyzeFrame(uprightBitmap)
        }
        return runCatching {
            val avgLuma = computeQuickLuma(uprightBitmap)
            val input = InputImage.fromBitmap(uprightBitmap, 0)
            val faces: List<Face> = Tasks.await(
                getDetector().process(input),
                1200L,
                TimeUnit.MILLISECONDS
            )

            // Keep faces large enough to be real viewers (filters tiny background posters)
            val minPx = (uprightBitmap.width * 0.10f).toInt().coerceAtLeast(20)
            val realFaces = faces.filter { face ->
                face.boundingBox.width() >= minPx && face.boundingBox.height() >= minPx
            }

            if (realFaces.size != 1) {
                return@runCatching FaceFrameAnalysis(
                    faceCount = realFaces.size,
                    primaryDescriptor = null,
                    averageLuma = avgLuma,
                    qualityOk = false
                )
            }

            val face = realFaces.first()
            val yawOk = abs(face.headEulerAngleY) <= MAX_HEAD_EULER_ABS_DEG
            val rollOk = abs(face.headEulerAngleZ) <= MAX_HEAD_EULER_ABS_DEG
            val descriptor = extractCropDescriptor(uprightBitmap, face.boundingBox)
            FaceFrameAnalysis(
                faceCount = 1,
                primaryDescriptor = descriptor,
                averageLuma = avgLuma,
                qualityOk = descriptor != null && yawOk && rollOk
            )
        }.onFailure { err ->
            Log.w(TAG, "ML Kit fallback to platform FaceDetector: ${err.message}")
        }.getOrElse {
            OwnerFaceDescriptorExtractor.analyzeFrame(uprightBitmap)
        }
    }

    private fun extractCropDescriptor(source: Bitmap, rawBox: Rect): FloatArray? {
        val left = rawBox.left.coerceIn(0, source.width - 1)
        val top = rawBox.top.coerceIn(0, source.height - 1)
        val right = rawBox.right.coerceIn(left + 1, source.width)
        val bottom = rawBox.bottom.coerceIn(top + 1, source.height)
        val cropW = right - left
        val cropH = bottom - top
        if (cropW < 24 || cropH < 24) return null

        val crop = Bitmap.createBitmap(source, left, top, cropW, cropH)
        val scaled = Bitmap.createScaledBitmap(crop, SAMPLE_SIZE, SAMPLE_SIZE, true)
        return try {
            val gray = FloatArray(SAMPLE_SIZE * SAMPLE_SIZE)
            for (y in 0 until SAMPLE_SIZE) {
                for (x in 0 until SAMPLE_SIZE) {
                    val px = scaled.getPixel(x, y)
                    gray[y * SAMPLE_SIZE + x] =
                        0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
                }
            }
            OwnerFaceDescriptorExtractor.extractDescriptorFromGrayscale(gray, SAMPLE_SIZE)
        } finally {
            if (scaled !== crop) scaled.recycle()
            crop.recycle()
        }
    }

    private fun computeQuickLuma(bitmap: Bitmap): Float {
        val step = (bitmap.width / 24).coerceAtLeast(4)
        var sum = 0f
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                sum += 0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
                count++
                x += step
            }
            y += step
        }
        return if (count == 0) 0f else sum / count.toFloat()
    }
}
