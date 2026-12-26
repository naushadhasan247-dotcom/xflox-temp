package com.arshfaris.xflox.security

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max

/**
 * High-level air gestures recognized from front-camera luminance motion patterns.
 * Pure Kotlin + Bitmap-only so detection logic is 100% JVM unit-testable and crash-safe.
 */
enum class AirGestureEvent {
    PALM_WAVE_NEXT_CHAT,
    CLOSED_FIST_HOLD_START,
    HAND_OPEN_SEND_VOICE_NOTE,
    THUMBS_UP_LIKE
}

data class AirGestureConfig(
    val masterEnabled: Boolean = false,
    val palmWaveEnabled: Boolean = true,
    val closedFistEnabled: Boolean = true,
    val thumbsUpEnabled: Boolean = true
)

/**
 * Lightweight, stateful motion & region-density detector for touchless air gestures.
 * Uses coarse 8x8 frame luminance deltas + skin/bright hand silhouette balance so it runs in
 * <1ms per frame on the shared CameraX ImageAnalysis thread alongside Anti-Peeping Shield.
 */
class AirGestureFrameAnalyzer(
    private val cooldownMillis: Long = 1600L
) {
    private var prevLuma: FloatArray? = null
    private var lastWaveMs = 0L
    private var lastLikeMs = 0L
    private var fistActive = false
    private var fistFrames = 0
    private var openHandAfterFistFrames = 0
    private var waveLeftMs = 0L
    private var waveRightMs = 0L
    private var thumbsUpFrames = 0

    fun reset() {
        prevLuma = null
        fistActive = false
        fistFrames = 0
        openHandAfterFistFrames = 0
        waveLeftMs = 0L
        waveRightMs = 0L
        thumbsUpFrames = 0
    }

    /**
     * Evaluates a 64-element (8x8) normalized luminance grid in [0f..1f].
     */
    fun processGrid(
        grid: FloatArray,
        config: AirGestureConfig,
        nowMs: Long
    ): AirGestureEvent? {
        if (!config.masterEnabled || grid.size != 64) {
            reset()
            return null
        }

        val previous = prevLuma
        prevLuma = grid.copyOf()
        if (previous == null) return null

        var leftMotion = 0f
        var rightMotion = 0f
        var leftSigned = 0f
        var rightSigned = 0f
        var upperCenterMotion = 0f
        var lowerCenterMotion = 0f
        var centerMotion = 0f
        var activeCells = 0

        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val idx = y * 8 + x
                val signed = grid[idx] - previous[idx]
                val diff = abs(signed)
                if (diff > 0.08f) activeCells++
                if (x <= 2) {
                    leftMotion += diff
                    leftSigned += signed
                }
                if (x >= 5) {
                    rightMotion += diff
                    rightSigned += signed
                }
                if (x in 2..5 && y in 0..3) upperCenterMotion += diff
                if (x in 2..5 && y in 4..7) lowerCenterMotion += diff
                if (x in 2..5 && y in 2..5) centerMotion += diff
            }
        }

        val normLeft = leftMotion / 24f
        val normRight = rightMotion / 24f
        val normLeftSigned = leftSigned / 24f
        val normRightSigned = rightSigned / 24f
        val normUpper = upperCenterMotion / 16f
        val normLower = lowerCenterMotion / 16f
        val normCenter = centerMotion / 16f

        // 1. Open Palm Wave: lateral sweep across left -> right (or right -> left), both slow and fast
        if (config.palmWaveEnabled && nowMs - lastWaveMs >= cooldownMillis) {
            if (normLeft > 0.14f && normLeft > normRight * 1.45f) {
                waveLeftMs = nowMs
            } else if (normRight > 0.14f && normRight > normLeft * 1.45f) {
                waveRightMs = nowMs
            }
            val fastSignedSweep = (normLeftSigned < -0.18f && normRightSigned > 0.18f) ||
                (normRightSigned < -0.18f && normLeftSigned > 0.18f)
            if (fastSignedSweep && (waveLeftMs > 0L || waveRightMs > 0L)) {
                waveLeftMs = 0L
                waveRightMs = 0L
                lastWaveMs = nowMs
                return AirGestureEvent.PALM_WAVE_NEXT_CHAT
            }
            if (waveLeftMs > 0L && waveRightMs > 0L && abs(waveRightMs - waveLeftMs) in 80L..900L) {
                waveLeftMs = 0L
                waveRightMs = 0L
                lastWaveMs = nowMs
                return AirGestureEvent.PALM_WAVE_NEXT_CHAT
            }
        }

        // 2. Closed Fist Hold -> Open Hand Release (Neon Voice Note record/send)
        if (config.closedFistEnabled) {
            val isCompactCenterCluster = normCenter > 0.13f &&
                normLeft < 0.08f &&
                normRight < 0.08f &&
                activeCells in 6..24
            val isWideOpenHand = activeCells >= 30 || (normLeft > 0.12f && normRight > 0.12f)

            if (!fistActive) {
                if (isCompactCenterCluster) {
                    fistFrames++
                    if (fistFrames >= 3) {
                        fistActive = true
                        fistFrames = 0
                        openHandAfterFistFrames = 0
                        return AirGestureEvent.CLOSED_FIST_HOLD_START
                    }
                } else {
                    fistFrames = max(0, fistFrames - 1)
                }
            } else {
                if (isWideOpenHand) {
                    openHandAfterFistFrames++
                    if (openHandAfterFistFrames >= 2) {
                        fistActive = false
                        openHandAfterFistFrames = 0
                        return AirGestureEvent.HAND_OPEN_SEND_VOICE_NOTE
                    }
                } else {
                    openHandAfterFistFrames = 0
                }
            }
        } else if (fistActive) {
            fistActive = false
            fistFrames = 0
            openHandAfterFistFrames = 0
        }

        // 3. Thumbs Up: compact upper-center gesture burst
        if (config.thumbsUpEnabled && !fistActive && nowMs - lastLikeMs >= cooldownMillis) {
            if (normUpper > 0.14f && normUpper > normLower * 1.6f && activeCells in 6..22) {
                thumbsUpFrames++
                if (thumbsUpFrames >= 2) {
                    thumbsUpFrames = 0
                    lastLikeMs = nowMs
                    return AirGestureEvent.THUMBS_UP_LIKE
                }
            } else {
                thumbsUpFrames = max(0, thumbsUpFrames - 1)
            }
        }

        return null
    }

    fun analyzeBitmap(
        bitmap: Bitmap,
        config: AirGestureConfig,
        nowMs: Long
    ): AirGestureEvent? {
        if (!config.masterEnabled || bitmap.width < 8 || bitmap.height < 8) return null
        val grid = FloatArray(64)
        for (gy in 0 until 8) {
            val py = ((gy + 0.5f) / 8f * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
            for (gx in 0 until 8) {
                val px = ((gx + 0.5f) / 8f * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                val c = bitmap.getPixel(px, py)
                val luma = (0.299f * AndroidColor.red(c) +
                    0.587f * AndroidColor.green(c) +
                    0.114f * AndroidColor.blue(c)) / 255f
                grid[gy * 8 + gx] = luma
            }
        }
        return processGrid(grid, config, nowMs)
    }
}

private fun isAirGestureEmulator(): Boolean =
    Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.startsWith("unknown") ||
        Build.MODEL.contains("Emulator") ||
        Build.MODEL.contains("Android SDK built for x86")

/**
 * Standalone CameraX front-camera binding used ONLY when Touchless Air Gestures are ON
 * and the Anti-Peeping Shield camera is OFF. When Anti-Peeping Shield is active, both
 * features share the single CameraX session inside OwnerFaceMatcherGuard so the camera
 * never double-binds or crashes.
 */
@Composable
fun TouchlessAirGestureCameraGuard(
    config: AirGestureConfig,
    shareWithPeepShield: Boolean,
    isCallActive: Boolean,
    onGestureDetected: (AirGestureEvent) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestConfig by rememberUpdatedState(config)
    val latestOnGesture by rememberUpdatedState(onGestureDetected)
    val analyzer = remember { AirGestureFrameAnalyzer() }

    val hasCameraPermission = remember(context, config.masterEnabled, shareWithPeepShield) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    val shouldBindOwnCamera = config.masterEnabled && !shareWithPeepShield && !isCallActive && hasCameraPermission

    DisposableEffect(context, lifecycleOwner, shouldBindOwnCamera) {
        if (!shouldBindOwnCamera || isAirGestureEmulator()) {
            analyzer.reset()
            return@DisposableEffect onDispose {}
        }

        val executor = Executors.newSingleThreadExecutor()
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var providerRef: ProcessCameraProvider? = null
        var activeAnalysis: ImageAnalysis? = null
        var lastAnalyzedMs = 0L
        var disposed = false

        fun unbindNow() {
            runCatching {
                activeAnalysis?.clearAnalyzer()
                activeAnalysis?.let { providerRef?.unbind(it) }
            }
            activeAnalysis = null
        }

        fun bindNow() {
            if (disposed || activeAnalysis != null) return
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (disposed) return@addListener
                runCatching {
                    val provider = future.get()
                    if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) return@runCatching
                    providerRef = provider
                    val res = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(160, 120),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()
                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(res)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build()

                    analysis.setAnalyzer(executor) { proxy ->
                        try {
                            if (disposed) return@setAnalyzer
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastAnalyzedMs < 180L) return@setAnalyzer
                            lastAnalyzedMs = now

                            val bitmap = proxy.toBitmap()
                            val event = try {
                                analyzer.analyzeBitmap(bitmap, latestConfig, now)
                            } finally {
                                bitmap.recycle()
                            }
                            if (event != null && !disposed) {
                                mainExecutor.execute {
                                    if (!disposed) latestOnGesture(event)
                                }
                            }
                        } catch (t: Throwable) {
                            Log.w("AirGestureGuard", "Frame skipped: ${t.message}")
                        } finally {
                            proxy.close()
                        }
                    }
                    activeAnalysis = analysis
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
                }.onFailure { err ->
                    Log.w("AirGestureGuard", "Shared camera bind skipped: ${err.message}")
                }
            }, mainExecutor)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> bindNow()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    unbindNow()
                    analyzer.reset()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        bindNow()

        onDispose {
            disposed = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            unbindNow()
            analyzer.reset()
            executor.shutdown()
        }
    }
}
