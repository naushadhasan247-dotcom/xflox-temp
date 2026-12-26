package com.arshfaris.xflox.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.PointF
import android.util.Size
import androidx.camera.core.ImageProxy
import com.arshfaris.xflox.model.ArFaceFilter
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Normalized (0f..1f in upright, front-mirrored frame space) face landmarks & pose
 * computed from ML Kit Face Detection for smooth real-time AR masks and capture baking.
 */
data class TrackedFaceState(
    val trackingId: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val leftEye: PointF,
    val rightEye: PointF,
    val noseTip: PointF,
    val mouthCenter: PointF,
    val mouthBottom: PointF,
    val leftCheek: PointF,
    val rightCheek: PointF,
    val foreheadCenter: PointF,
    val crownCenter: PointF,
    val leftTemple: PointF,
    val rightTemple: PointF,
    val faceCenter: PointF,
    val faceWidthNorm: Float,
    val faceHeightNorm: Float,
    val eyeDistanceNorm: Float,
    val rollDeg: Float,
    val yawDeg: Float,
    val mouthOpenRatio: Float,
    val smilingProb: Float = 0f,
    val eyesOpenProb: Float = 1f
)

/**
 * Real-time on-device ML Kit Face Detection + smoothing engine.
 * Works seamlessly both on live CameraX `ImageAnalysis` frames and on still/video bitmaps.
 */
class FaceArEngine(
    private val isLowRamDevice: Boolean = false,
    private val onFacesUpdated: (List<TrackedFaceState>) -> Unit = {},
    private val onWarpedPreviewFrame: (Bitmap?) -> Unit = {}
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val isBusy = AtomicBoolean(false)

    @Volatile
    private var activeFilter: ArFaceFilter = ArFaceFilter.NONE

    @Volatile
    private var previousFaces: List<TrackedFaceState> = emptyList()

    @Volatile
    private var warpSource: Bitmap? = null

    private var streamDetector: FaceDetector? = null
    private var accurateDetector: FaceDetector? = null

    fun analysisTargetSize(): Size = if (isLowRamDevice) Size(360, 480) else Size(480, 640)

    fun getExecutor() = executor

    fun setActiveFilter(filter: ArFaceFilter) {
        activeFilter = filter
        if (filter == ArFaceFilter.NONE) {
            previousFaces = emptyList()
            onFacesUpdated(emptyList())
            onWarpedPreviewFrame(null)
        } else if (!filter.requiresBitmapWarp) {
            onWarpedPreviewFrame(null)
        }
    }

    private fun getStreamDetector(): FaceDetector {
        streamDetector?.let { return it }
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.14f)
            .enableTracking()
            .build()
        return FaceDetection.getClient(options).also { streamDetector = it }
    }

    private fun getAccurateDetector(): FaceDetector {
        accurateDetector?.let { return it }
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setMinFaceSize(0.10f)
            .build()
        return FaceDetection.getClient(options).also { accurateDetector = it }
    }

    /**
     * Synchronous detection helper for still photo baking and video frame tracking.
     */
    fun detectFacesBlocking(bitmap: Bitmap, useAccurate: Boolean = true): List<TrackedFaceState> {
        return try {
            val detector = if (useAccurate) getAccurateDetector() else getStreamDetector()
            val input = InputImage.fromBitmap(bitmap, 0)
            val faces = Tasks.await(detector.process(input), 1800L, TimeUnit.MILLISECONDS)
            faces.map { face ->
                buildTrackedFaceState(face, bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1))
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Processes a pre-converted upright bitmap (shared cleanly with other CameraX analyzers).
     */
    fun analyzeUprightBitmap(
        uprightBitmap: Bitmap,
        releaseBitmapWhenDone: Boolean
    ) {
        val filter = activeFilter
        if (filter == ArFaceFilter.NONE || isBusy.getAndSet(true)) {
            if (releaseBitmapWhenDone && !uprightBitmap.isRecycled) uprightBitmap.recycle()
            return
        }

        val w = uprightBitmap.width.coerceAtLeast(1)
        val h = uprightBitmap.height.coerceAtLeast(1)
        val input = InputImage.fromBitmap(uprightBitmap, 0)
        runCatching {
            getStreamDetector().process(input)
                .addOnSuccessListener(executor) { detected ->
                    try {
                        val rawStates = detected.map { buildTrackedFaceState(it, w, h) }
                        val smoothed = smoothFaceList(previousFaces, rawStates)
                        previousFaces = smoothed
                        onFacesUpdated(smoothed)

                        if (filter.requiresBitmapWarp && activeFilter.requiresBitmapWarp) {
                            val warped = if (smoothed.isNotEmpty()) {
                                ArFaceCanvasRenderer.applyBigEyesWarpToBitmap(uprightBitmap, smoothed)
                            } else {
                                uprightBitmap.copy(Bitmap.Config.ARGB_8888, false)
                            }
                            warpSource = warped
                            onWarpedPreviewFrame(warped)
                        }
                    } catch (_: Throwable) {
                    } finally {
                        if (releaseBitmapWhenDone && !uprightBitmap.isRecycled) uprightBitmap.recycle()
                        isBusy.set(false)
                    }
                }
                .addOnFailureListener(executor) {
                    if (releaseBitmapWhenDone && !uprightBitmap.isRecycled) uprightBitmap.recycle()
                    isBusy.set(false)
                }
        }.onFailure {
            if (releaseBitmapWhenDone && !uprightBitmap.isRecycled) uprightBitmap.recycle()
            isBusy.set(false)
        }
    }

    /**
     * Standalone CameraX ImageAnalysis handler when AI Green Screen is off.
     */
    fun analyzeImageProxy(imageProxy: ImageProxy, mirrorHorizontal: Boolean) {
        val filter = activeFilter
        if (filter == ArFaceFilter.NONE || isBusy.getAndSet(true)) {
            imageProxy.close()
            return
        }
        val rotation = imageProxy.imageInfo.rotationDegrees
        val upright = runCatching {
            val raw = imageProxy.toBitmap()
            rotateAndMirror(raw, rotation, mirrorHorizontal)
        }.getOrNull()
        imageProxy.close()

        if (upright == null) {
            isBusy.set(false)
            return
        }
        val w = upright.width.coerceAtLeast(1)
        val h = upright.height.coerceAtLeast(1)
        val input = InputImage.fromBitmap(upright, 0)
        runCatching {
            getStreamDetector().process(input)
                .addOnSuccessListener(executor) { detected ->
                    try {
                        val rawStates = detected.map { buildTrackedFaceState(it, w, h) }
                        val smoothed = smoothFaceList(previousFaces, rawStates)
                        previousFaces = smoothed
                        onFacesUpdated(smoothed)

                        if (filter.requiresBitmapWarp && activeFilter.requiresBitmapWarp) {
                            val warped = if (smoothed.isNotEmpty()) {
                                ArFaceCanvasRenderer.applyBigEyesWarpToBitmap(upright, smoothed)
                            } else {
                                upright.copy(Bitmap.Config.ARGB_8888, false)
                            }
                            warpSource = warped
                            onWarpedPreviewFrame(warped)
                        }
                    } catch (_: Throwable) {
                    } finally {
                        if (!upright.isRecycled) upright.recycle()
                        isBusy.set(false)
                    }
                }
                .addOnFailureListener(executor) {
                    if (!upright.isRecycled) upright.recycle()
                    isBusy.set(false)
                }
        }.onFailure {
            if (!upright.isRecycled) upright.recycle()
            isBusy.set(false)
        }
    }

    fun latestWarpedSnapshot(): Bitmap? = warpSource?.let { bmp ->
        runCatching {
            if (!bmp.isRecycled) bmp.copy(Bitmap.Config.ARGB_8888, false) else null
        }.getOrNull()
    }

    fun close() {
        activeFilter = ArFaceFilter.NONE
        previousFaces = emptyList()
        warpSource = null
        runCatching { streamDetector?.close() }
        runCatching { accurateDetector?.close() }
        streamDetector = null
        accurateDetector = null
        runCatching { executor.shutdown() }
    }

    companion object {
        fun rotateAndMirror(source: Bitmap, rotationDeg: Int, mirror: Boolean): Bitmap {
            if (rotationDeg == 0 && !mirror) return source
            val matrix = Matrix().apply {
                if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
                if (mirror) postScale(-1f, 1f)
            }
            val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            if (transformed !== source) source.recycle()
            return transformed
        }

        private fun buildTrackedFaceState(face: Face, w: Int, h: Int): TrackedFaceState {
            val wf = w.toFloat().coerceAtLeast(1f)
            val hf = h.toFloat().coerceAtLeast(1f)
            val box = face.boundingBox

            fun norm(px: Float, py: Float): PointF = PointF(px / wf, py / hf)

            // Obtain viewer-consistent left & right eye points (smaller X = viewer's left)
            val rawLeftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position
            val rawRightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
            val fallbackEyeL = PointF(box.left + box.width() * 0.34f, box.top + box.height() * 0.37f)
            val fallbackEyeR = PointF(box.left + box.width() * 0.66f, box.top + box.height() * 0.37f)

            val candidateA = rawLeftEye ?: fallbackEyeL
            val candidateB = rawRightEye ?: fallbackEyeR
            val viewerLeftEyePx = if (candidateA.x <= candidateB.x) candidateA else candidateB
            val viewerRightEyePx = if (candidateA.x <= candidateB.x) candidateB else candidateA

            val eyeMidX = (viewerLeftEyePx.x + viewerRightEyePx.x) * 0.5f
            val eyeMidY = (viewerLeftEyePx.y + viewerRightEyePx.y) * 0.5f
            val dxEye = viewerRightEyePx.x - viewerLeftEyePx.x
            val dyEye = viewerRightEyePx.y - viewerLeftEyePx.y
            val rollRad = atan2(dyEye, dxEye.coerceAtLeast(1f))
            val rollDeg = (rollRad * 180f / PI.toFloat())
            val eyeDistPx = hypot(dxEye, dyEye).coerceAtLeast(box.width() * 0.28f)

            // Up-vector perpendicular to eye line pointing toward forehead (-sin, -cos) -> wait:
            // Screen Y increases downward! Wait: vector along eyes = (cos, sin). Upward normal = (sin, -cos)!
            val upX = sin(rollRad)
            val upY = -cos(rollRad)

            val nosePx = face.getLandmark(FaceLandmark.NOSE_BASE)?.position
                ?: PointF(eyeMidX - upX * eyeDistPx * 0.52f, eyeMidY - upY * eyeDistPx * 0.52f)

            val mouthLeftPx = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position
            val mouthRightPx = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position
            val mouthBottomLandmark = face.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position

            val mouthCenterPx = if (mouthLeftPx != null && mouthRightPx != null) {
                PointF((mouthLeftPx.x + mouthRightPx.x) * 0.5f, (mouthLeftPx.y + mouthRightPx.y) * 0.5f)
            } else {
                PointF(eyeMidX - upX * eyeDistPx * 1.05f, eyeMidY - upY * eyeDistPx * 1.05f)
            }
            val mouthBottomPx = mouthBottomLandmark ?: PointF(
                mouthCenterPx.x - upX * eyeDistPx * 0.22f,
                mouthCenterPx.y - upY * eyeDistPx * 0.22f
            )

            // Estimate mouth open ratio using contours if present
            val upperLip = face.getContour(FaceContour.UPPER_LIP_BOTTOM)?.points
            val lowerLip = face.getContour(FaceContour.LOWER_LIP_TOP)?.points
            val mouthOpenRatio = if (!upperLip.isNullOrEmpty() && !lowerLip.isNullOrEmpty()) {
                val uY = upperLip[upperLip.size / 2].y
                val lY = lowerLip[lowerLip.size / 2].y
                ((lY - uY) / eyeDistPx).coerceIn(0f, 0.7f)
            } else {
                0.08f
            }

            // Cheek positions
            val rawCheekL = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
            val rawCheekR = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position
            val fallbackCheekL = PointF(
                viewerLeftEyePx.x - upX * eyeDistPx * 0.56f,
                viewerLeftEyePx.y - upY * eyeDistPx * 0.56f
            )
            val fallbackCheekR = PointF(
                viewerRightEyePx.x - upX * eyeDistPx * 0.56f,
                viewerRightEyePx.y - upY * eyeDistPx * 0.56f
            )
            val cheekA = rawCheekL ?: fallbackCheekL
            val cheekB = rawCheekR ?: fallbackCheekR
            val viewerLeftCheekPx = if (cheekA.x <= cheekB.x) cheekA else cheekB
            val viewerRightCheekPx = if (cheekA.x <= cheekB.x) cheekB else cheekA

            val foreheadPx = PointF(eyeMidX + upX * eyeDistPx * 0.92f, eyeMidY + upY * eyeDistPx * 0.92f)
            val crownPx = PointF(eyeMidX + upX * eyeDistPx * 1.48f, eyeMidY + upY * eyeDistPx * 1.48f)
            val leftTemplePx = PointF(
                viewerLeftEyePx.x + upX * eyeDistPx * 1.15f - cos(rollRad) * eyeDistPx * 0.45f,
                viewerLeftEyePx.y + upY * eyeDistPx * 1.15f - sin(rollRad) * eyeDistPx * 0.45f
            )
            val rightTemplePx = PointF(
                viewerRightEyePx.x + upX * eyeDistPx * 1.15f + cos(rollRad) * eyeDistPx * 0.45f,
                viewerRightEyePx.y + upY * eyeDistPx * 1.15f + sin(rollRad) * eyeDistPx * 0.45f
            )

            return TrackedFaceState(
                trackingId = face.trackingId ?: -1,
                frameWidth = w,
                frameHeight = h,
                leftEye = norm(viewerLeftEyePx.x, viewerLeftEyePx.y),
                rightEye = norm(viewerRightEyePx.x, viewerRightEyePx.y),
                noseTip = norm(nosePx.x, nosePx.y),
                mouthCenter = norm(mouthCenterPx.x, mouthCenterPx.y),
                mouthBottom = norm(mouthBottomPx.x, mouthBottomPx.y),
                leftCheek = norm(viewerLeftCheekPx.x, viewerLeftCheekPx.y),
                rightCheek = norm(viewerRightCheekPx.x, viewerRightCheekPx.y),
                foreheadCenter = norm(foreheadPx.x, foreheadPx.y),
                crownCenter = norm(crownPx.x, crownPx.y),
                leftTemple = norm(leftTemplePx.x, leftTemplePx.y),
                rightTemple = norm(rightTemplePx.x, rightTemplePx.y),
                faceCenter = norm(box.exactCenterX(), box.exactCenterY()),
                faceWidthNorm = (box.width() / wf).coerceIn(0.05f, 1.2f),
                faceHeightNorm = (box.height() / hf).coerceIn(0.05f, 1.2f),
                eyeDistanceNorm = (eyeDistPx / wf).coerceIn(0.04f, 0.8f),
                rollDeg = rollDeg,
                yawDeg = face.headEulerAngleY,
                mouthOpenRatio = mouthOpenRatio,
                smilingProb = (face.smilingProbability ?: 0f).coerceIn(0f, 1f),
                eyesOpenProb = listOfNotNull(face.leftEyeOpenProbability, face.rightEyeOpenProbability)
                    .takeIf { it.isNotEmpty() }
                    ?.average()
                    ?.toFloat()
                    ?.coerceIn(0f, 1f) ?: 1f
            )
        }

        private fun smoothFaceList(
            prevList: List<TrackedFaceState>,
            nextList: List<TrackedFaceState>
        ): List<TrackedFaceState> {
            if (prevList.isEmpty() || nextList.isEmpty()) return nextList
            val alpha = 0.56f
            fun lerp(a: Float, b: Float) = a + (b - a) * alpha
            fun lerpPt(a: PointF, b: PointF) = PointF(lerp(a.x, b.x), lerp(a.y, b.y))

            return nextList.map { cur ->
                val match = prevList.firstOrNull {
                    it.trackingId != -1 && it.trackingId == cur.trackingId
                } ?: prevList.minByOrNull {
                    hypot(it.faceCenter.x - cur.faceCenter.x, it.faceCenter.y - cur.faceCenter.y)
                }?.takeIf {
                    hypot(it.faceCenter.x - cur.faceCenter.x, it.faceCenter.y - cur.faceCenter.y) < 0.16f
                }

                if (match == null) {
                    cur
                } else {
                    cur.copy(
                        leftEye = lerpPt(match.leftEye, cur.leftEye),
                        rightEye = lerpPt(match.rightEye, cur.rightEye),
                        noseTip = lerpPt(match.noseTip, cur.noseTip),
                        mouthCenter = lerpPt(match.mouthCenter, cur.mouthCenter),
                        mouthBottom = lerpPt(match.mouthBottom, cur.mouthBottom),
                        leftCheek = lerpPt(match.leftCheek, cur.leftCheek),
                        rightCheek = lerpPt(match.rightCheek, cur.rightCheek),
                        foreheadCenter = lerpPt(match.foreheadCenter, cur.foreheadCenter),
                        crownCenter = lerpPt(match.crownCenter, cur.crownCenter),
                        leftTemple = lerpPt(match.leftTemple, cur.leftTemple),
                        rightTemple = lerpPt(match.rightTemple, cur.rightTemple),
                        faceCenter = lerpPt(match.faceCenter, cur.faceCenter),
                        faceWidthNorm = lerp(match.faceWidthNorm, cur.faceWidthNorm),
                        faceHeightNorm = lerp(match.faceHeightNorm, cur.faceHeightNorm),
                        eyeDistanceNorm = lerp(match.eyeDistanceNorm, cur.eyeDistanceNorm),
                        rollDeg = lerp(match.rollDeg, cur.rollDeg),
                        yawDeg = lerp(match.yawDeg, cur.yawDeg),
                        mouthOpenRatio = lerp(match.mouthOpenRatio, cur.mouthOpenRatio),
                        smilingProb = lerp(match.smilingProb, cur.smilingProb),
                        eyesOpenProb = lerp(match.eyesOpenProb, cur.eyesOpenProb)
                    )
                }
            }
        }
    }
}
