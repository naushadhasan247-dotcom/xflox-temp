package com.arshfaris.xflox.security

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraFront
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.LocalXfloxThemePalette
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.sqrt

enum class PeepThreatReason(
    val headline: String,
    val detail: String
) {
    NONE(
        headline = "",
        detail = ""
    ),
    NOT_REGISTERED(
        headline = "Register Owner Face",
        detail = "No owner face saved yet. Register once locally to enable lock-free face protection."
    ),
    VERIFYING_OWNER(
        headline = "Verifying Owner Face…",
        detail = "Hold phone naturally in front of you. Messages reveal automatically when your face matches."
    ),
    UNKNOWN_FACE(
        headline = "Unknown Face Detected",
        detail = "Only the registered owner's face can reveal these messages."
    ),
    MULTIPLE_FACES(
        headline = "Extra Person Detected!",
        detail = "2+ faces visible near your screen. Messages blurred instantly for your privacy."
    ),
    OWNER_AWAY(
        headline = "No Face Detected",
        detail = "Look at the screen to reveal messages automatically."
    ),
    SIDE_TILT(
        headline = "Side-Angle Tilt Detected",
        detail = "Phone tilted sharply sideways. Messages hidden to stop shoulder surfing."
    ),
    MANUAL_HIDE(
        headline = "Messages Hidden",
        detail = "Discreet privacy shield active. Triple-tap the top header to show again."
    )
}

object OwnerTiltThreshold {
    const val SIDE_TILT_THRESHOLD_MS2 = 6.4f
    const val FACE_DOWN_THRESHOLD_MS2 = -3.5f
    const val DEBOUNCE_MILLIS = 350L

    fun isThreateningTilt(x: Float, y: Float, z: Float): Boolean {
        val steepSideRoll = abs(x) >= SIDE_TILT_THRESHOLD_MS2
        val turnedFaceDown = z <= FACE_DOWN_THRESHOLD_MS2 && abs(y) < 6.0f
        return steepSideRoll || turnedFaceDown
    }
}

object DarknessLightThreshold {
    const val DARK_LUX_THRESHOLD = 8.0f
    const val BRIGHT_LUX_EXIT_THRESHOLD = 18.0f

    fun isDarkEnvironment(lux: Float, currentlyDark: Boolean): Boolean {
        return if (currentlyDark) {
            lux < BRIGHT_LUX_EXIT_THRESHOLD
        } else {
            lux < DARK_LUX_THRESHOLD
        }
    }
}

/**
 * Pure Kotlin state evaluator for lock-free single-owner face verification.
 * Requires exactly 1 face matching the saved owner descriptor to return NONE.
 */
class OwnerFaceStateEvaluator(
    private val noFaceChecksToLock: Int = 2,
    private val unknownFaceChecksToLock: Int = 1
) {
    private var consecutiveNoFaceChecks = 0
    private var consecutiveUnknownFaceChecks = 0

    fun evaluateFaceCount(validFaceCount: Int): PeepThreatReason {
        return when {
            validFaceCount >= 2 -> {
                reset()
                PeepThreatReason.MULTIPLE_FACES
            }
            validFaceCount == 0 -> {
                consecutiveUnknownFaceChecks = 0
                consecutiveNoFaceChecks += 1
                if (consecutiveNoFaceChecks >= noFaceChecksToLock) {
                    PeepThreatReason.OWNER_AWAY
                } else {
                    PeepThreatReason.NONE
                }
            }
            else -> {
                reset()
                PeepThreatReason.NONE
            }
        }
    }

    fun evaluateMatchResult(
        faceCount: Int,
        isOwnerMatch: Boolean
    ): PeepThreatReason {
        return when {
            faceCount >= 2 -> {
                reset()
                PeepThreatReason.MULTIPLE_FACES
            }
            faceCount == 0 -> {
                consecutiveUnknownFaceChecks = 0
                consecutiveNoFaceChecks += 1
                if (consecutiveNoFaceChecks >= noFaceChecksToLock) {
                    PeepThreatReason.OWNER_AWAY
                } else {
                    PeepThreatReason.VERIFYING_OWNER
                }
            }
            isOwnerMatch -> {
                reset()
                PeepThreatReason.NONE
            }
            else -> {
                consecutiveNoFaceChecks = 0
                consecutiveUnknownFaceChecks += 1
                if (consecutiveUnknownFaceChecks >= unknownFaceChecksToLock) {
                    PeepThreatReason.UNKNOWN_FACE
                } else {
                    PeepThreatReason.VERIFYING_OWNER
                }
            }
        }
    }

    fun reset() {
        consecutiveNoFaceChecks = 0
        consecutiveUnknownFaceChecks = 0
    }
}

/**
 * Pure Kotlin evaluator deciding when phone pickup or screen touch requires immediate
 * fresh single-owner face verification.
 */
class OwnerPickupTouchEvaluator(
    private val touchGraceMs: Long = 3_000L,
    private val pickupLinearThresholdMs2: Float = 2.2f,
    private val pickupCooldownMs: Long = 1_200L
) {
    private var lastVerifiedOwnerMs: Long = 0L
    private var verificationInvalidated: Boolean = true
    private var lastPickupTriggerMs: Long = 0L

    fun markOwnerVerified(nowMs: Long) {
        lastVerifiedOwnerMs = nowMs
        verificationInvalidated = false
    }

    fun markNeedsVerification() {
        verificationInvalidated = true
    }

    fun isVerificationRequired(): Boolean = verificationInvalidated

    fun onTouchDetected(nowMs: Long): Boolean {
        if (verificationInvalidated) return true
        val elapsedSinceVerify = nowMs - lastVerifiedOwnerMs
        if (elapsedSinceVerify >= touchGraceMs) {
            verificationInvalidated = true
            return true
        }
        return false
    }

    fun onLinearAcceleration(ax: Float, ay: Float, az: Float, nowMs: Long): Boolean {
        val magnitude = sqrt(ax * ax + ay * ay + az * az)
        if (magnitude < pickupLinearThresholdMs2) return false
        if ((nowMs - lastVerifiedOwnerMs) < pickupCooldownMs) return false
        if ((nowMs - lastPickupTriggerMs) < pickupCooldownMs) return false
        lastPickupTriggerMs = nowMs
        verificationInvalidated = true
        return true
    }
}

internal fun isRobolectricTestRuntime(): Boolean =
    Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

internal fun isEmulatorEnvironment(): Boolean {
    val fingerprint = Build.FINGERPRINT.orEmpty().lowercase()
    val model = Build.MODEL.orEmpty().lowercase()
    val product = Build.PRODUCT.orEmpty().lowercase()
    return fingerprint.contains("generic") ||
        fingerprint.contains("emulator") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        product.contains("sdk_gphone") ||
        product.contains("emulator")
}

@Composable
fun OwnerTouchPickupSensorMonitor(
    enabled: Boolean,
    evaluator: OwnerPickupTouchEvaluator,
    onRequireVerification: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnRequire by rememberUpdatedState(onRequireVerification)

    DisposableEffect(context, lifecycleOwner, enabled, evaluator) {
        if (!enabled || isRobolectricTestRuntime()) return@DisposableEffect onDispose {}

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val linearSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val accelSensor = if (linearSensor == null) {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else null
        val sensor = linearSensor ?: accelSensor
        if (sensorManager == null || sensor == null) return@DisposableEffect onDispose {}

        val isLinear = linearSensor != null
        val gravity = FloatArray(3)
        var hasGravitySample = false
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val ax: Float
                val ay: Float
                val az: Float
                if (isLinear) {
                    ax = event.values[0]
                    ay = event.values[1]
                    az = event.values[2]
                } else {
                    val alpha = 0.8f
                    if (!hasGravitySample) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        hasGravitySample = true
                        return
                    }
                    gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                    gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                    gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                    ax = event.values[0] - gravity[0]
                    ay = event.values[1] - gravity[1]
                    az = event.values[2] - gravity[2]
                }
                val now = SystemClock.elapsedRealtime()
                if (evaluator.onLinearAcceleration(ax, ay, az, now)) {
                    latestOnRequire()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) register()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }
}

fun Modifier.observeTouchesNonConsuming(
    enabled: Boolean,
    onTouch: () -> Unit
): Modifier = composed {
    val latestOnTouch by rememberUpdatedState(onTouch)
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.pressed && !it.previousPressed }) {
                    latestOnTouch()
                }
            }
        }
    }
}

/**
 * Zero-permission gravity/accelerometer watcher for sharp side-angle tilting.
 */
@Composable
fun OwnerTiltGuard(
    enabled: Boolean,
    onThreat: (PeepThreatReason) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnThreat by rememberUpdatedState(onThreat)

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) return@DisposableEffect onDispose {}

        var threatStartMs = 0L
        var fired = false
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values
                if (values.size < 3) return
                val now = SystemClock.elapsedRealtime()
                if (OwnerTiltThreshold.isThreateningTilt(values[0], values[1], values[2])) {
                    if (threatStartMs == 0L) {
                        threatStartMs = now
                    } else if (!fired && (now - threatStartMs) >= OwnerTiltThreshold.DEBOUNCE_MILLIS) {
                        fired = true
                        latestOnThreat(PeepThreatReason.SIDE_TILT)
                    }
                } else {
                    threatStartMs = 0L
                    fired = false
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
                threatStartMs = 0L
                fired = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) register()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }
}

/**
 * Ambient light sensor watcher for Complete Darkness Mode:
 * flashes bright white screen glow at max brightness for 1 second when darkness is detected,
 * then keeps subtle white illumination active while dark so onlookers remain detectable.
 * Always restores original window brightness immediately on exit.
 */
@Composable
fun OwnerAmbientLightGuard(
    enabled: Boolean,
    activity: Activity?,
    isCurrentlyHidden: Boolean,
    onIlluminationStateChanged: (isFlashActive: Boolean, isSubtleGlowActive: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnChange by rememberUpdatedState(onIlluminationStateChanged)
    var isDark by remember { mutableStateOf(false) }
    var flashTriggerCount by remember { mutableIntStateOf(0) }
    var isFlashActive by remember { mutableStateOf(false) }

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabled) {
            isDark = false
            isFlashActive = false
            latestOnChange(false, false)
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (sensorManager == null || lightSensor == null) {
            return@DisposableEffect onDispose {}
        }

        var registered = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val lux = event.values.firstOrNull() ?: return
                val nextDark = DarknessLightThreshold.isDarkEnvironment(lux, isDark)
                if (nextDark && !isDark) {
                    isDark = true
                    flashTriggerCount += 1
                } else if (!nextDark && isDark) {
                    isDark = false
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    unregister()
                    isFlashActive = false
                    latestOnChange(false, false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) register()

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
            latestOnChange(false, false)
        }
    }

    // Trigger 1-second max-brightness white flash when entering darkness or retrying verification in darkness
    LaunchedEffect(enabled, isDark, flashTriggerCount, isCurrentlyHidden) {
        if (!enabled || !isDark) {
            isFlashActive = false
            latestOnChange(false, false)
            return@LaunchedEffect
        }
        isFlashActive = true
        latestOnChange(true, true)
        delay(1000L)
        isFlashActive = false
        latestOnChange(false, true)
    }

    // Temporarily boost window brightness to max during the 1-second flash, subtle during dark glow
    DisposableEffect(activity, enabled, isFlashActive, isDark) {
        val window = activity?.window
        if (window == null || !enabled || !isDark) {
            return@DisposableEffect onDispose {}
        }
        val originalBrightness = window.attributes.screenBrightness
        val lp = window.attributes
        lp.screenBrightness = if (isFlashActive) {
            1.0f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE.takeIf { originalBrightness < 0f }
                ?: originalBrightness.coerceAtLeast(0.45f)
        }
        window.attributes = lp

        onDispose {
            val restore = window.attributes
            restore.screenBrightness = originalBrightness
            window.attributes = restore
        }
    }
}

/**
 * Pure GPU-accelerated screen flash & subtle white illumination overlay for darkness verification.
 */
@Composable
fun DarknessIlluminationOverlay(
    isFlashActive: Boolean,
    isSubtleGlowActive: Boolean
) {
    if (!isFlashActive && !isSubtleGlowActive) return

    if (isFlashActive) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.88f))
                .testTag("darkness_screen_flash_overlay"),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xCC0A0E1A),
                modifier = Modifier.padding(top = 84.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlashOn,
                        contentDescription = "Screen flash verifying face",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Illuminating face to verify owner…",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    } else {
        // Subtle bright edge illumination while staying in a dark room to keep onlookers detectable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 18.dp,
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    ),
                    shape = RoundedCornerShape(0.dp)
                )
                .background(Color.White.copy(alpha = 0.06f))
                .testTag("darkness_subtle_glow_overlay")
        )
    }
}

/**
 * Silent, lock-free front-camera owner face matcher.
 * Turns ON ONLY while ChatScreen is open & resumed, turns OFF immediately on leaving chat,
 * pause, or active voice/video call. Frames stay strictly in RAM and are recycled immediately.
 */
@Composable
fun OwnerFaceMatcherGuard(
    enabled: Boolean,
    template: OwnerFaceTemplate?,
    isCallActive: Boolean,
    onMatchStateChanged: (PeepThreatReason) -> Unit,
    onStatusChanged: (String) -> Unit = {},
    onSharedCameraFrame: ((Bitmap) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnMatch by rememberUpdatedState(onMatchStateChanged)
    val latestOnStatus by rememberUpdatedState(onStatusChanged)
    val latestOnSharedFrame by rememberUpdatedState(onSharedCameraFrame)

    val hasCameraPermission = remember(context, enabled) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    DisposableEffect(context, lifecycleOwner, enabled, template, isCallActive, hasCameraPermission) {
        if (!enabled) {
            latestOnStatus("")
            return@DisposableEffect onDispose {}
        }
        if (template == null) {
            latestOnStatus("Face not registered")
            latestOnMatch(PeepThreatReason.NOT_REGISTERED)
            return@DisposableEffect onDispose {}
        }
        if (isCallActive) {
            latestOnStatus("Camera paused for call")
            return@DisposableEffect onDispose {}
        }
        if (!hasCameraPermission) {
            latestOnStatus("Camera permission required")
            return@DisposableEffect onDispose {}
        }
        if (isRobolectricTestRuntime()) {
            latestOnStatus("Face camera paused in test runtime")
            return@DisposableEffect onDispose {}
        }

        val analysisExecutor = Executors.newSingleThreadExecutor()
        val evaluator = OwnerFaceStateEvaluator(noFaceChecksToLock = 2, unknownFaceChecksToLock = 1)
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
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                if (disposed) return@addListener
                runCatching {
                    val provider = cameraProviderFuture.get()
                    if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        latestOnStatus("No front camera")
                        return@runCatching
                    }
                    providerRef = provider

                    val selector = CameraSelector.DEFAULT_FRONT_CAMERA
                    val resolutionSelector = ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(320, 240),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()

                    val analysis = ImageAnalysis.Builder()
                        .setResolutionSelector(resolutionSelector)
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build()

                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        try {
                            if (disposed) return@setAnalyzer
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastAnalyzedMs < 480L) return@setAnalyzer
                            lastAnalyzedMs = now

                            val upright = imageProxyToUprightBitmap(imageProxy) ?: return@setAnalyzer
                            val result = try {
                                latestOnSharedFrame?.invoke(upright)
                                OwnerMlKitFaceDetector.analyzeFrameBlocking(upright)
                            } finally {
                                upright.recycle()
                            }

                            val matched = result.faceCount == 1 &&
                                result.qualityOk &&
                                result.primaryDescriptor != null &&
                                OwnerFaceDescriptorExtractor.matchesOwner(
                                    result.primaryDescriptor,
                                    template
                                )

                            val state = evaluator.evaluateMatchResult(
                                faceCount = result.faceCount,
                                isOwnerMatch = matched
                            )
                            val label = when (state) {
                                PeepThreatReason.NONE -> "Owner Matched • Live"
                                PeepThreatReason.MULTIPLE_FACES -> "2+ Faces Detected"
                                PeepThreatReason.UNKNOWN_FACE -> "Unknown Face"
                                PeepThreatReason.OWNER_AWAY -> "No Face Visible"
                                else -> "Scanning face…"
                            }

                            if (!disposed) {
                                mainExecutor.execute {
                                    if (!disposed) {
                                        latestOnStatus(label)
                                        latestOnMatch(state)
                                    }
                                }
                            }
                        } catch (t: Throwable) {
                            Log.w("OwnerFaceMatcher", "Frame skipped: ${t.message}")
                        } finally {
                            imageProxy.close()
                        }
                    }

                    activeAnalysis = analysis
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, analysis)
                    latestOnStatus("Face Match Live")
                }.onFailure { err ->
                    Log.w("OwnerFaceMatcher", "Camera bind skipped: ${err.message}")
                    latestOnStatus("Camera paused")
                }
            }, mainExecutor)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> bindNow()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    unbindNow()
                    latestOnMatch(PeepThreatReason.VERIFYING_OWNER)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            bindNow()
        }

        onDispose {
            disposed = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            unbindNow()
            analysisExecutor.shutdown()
        }
    }
}

private fun imageProxyToUprightBitmap(imageProxy: ImageProxy): Bitmap? {
    val raw = runCatching { imageProxy.toBitmap() }.getOrNull() ?: return null
    val rotation = imageProxy.imageInfo.rotationDegrees
    if (rotation == 0) return raw
    return try {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    } finally {
        raw.recycle()
    }
}

/**
 * Interactive front-camera Owner Face Registration dialog.
 * Captures 5 eye-aligned descriptors locally inside filesDir/security/ with zero network upload.
 */
@Composable
fun OwnerFaceRegistrationDialog(
    onRegistered: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalXfloxThemePalette.current
    val store = remember(context) { OwnerFaceTemplateStore(context) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var samplesCaptured by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("Align only your face inside the oval guide") }
    var scanGlowBoost by remember { mutableStateOf(false) }
    var scanComplete by remember { mutableStateOf(false) }
    val targetSamples = 5

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionDenied = !granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (scanGlowBoost) Color(0xFFF1F5F9) else Color(0xFF050814))
                .padding(20.dp)
                .testTag("owner_face_registration_dialog"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(GlassSurfaceElevated)
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(listOf(palette.primaryAccent, palette.secondaryAccent)),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Register Owner Face",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                }

                Text(
                    text = "Saved 100% locally on this device. No cloud upload, no photos stored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .size(250.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B1120))
                        .border(
                            width = 3.dp,
                            brush = Brush.sweepGradient(
                                listOf(
                                    if (scanComplete) NeonMint else palette.primaryAccent,
                                    palette.secondaryAccent,
                                    if (scanComplete) NeonMint else palette.primaryAccent
                                )
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (scanComplete) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Face registered successfully",
                                tint = NeonMint,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = "Owner Face Saved!",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = NeonMint
                            )
                        }
                    } else if (hasCameraPermission && !isRobolectricTestRuntime()) {
                        val previewView = remember(context) {
                            PreviewView(context).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                        }

                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )

                        DisposableEffect(lifecycleOwner, hasCameraPermission) {
                            val executor = Executors.newSingleThreadExecutor()
                            val mainExecutor = ContextCompat.getMainExecutor(context)
                            val captured = mutableListOf<FloatArray>()
                            var providerRef: ProcessCameraProvider? = null
                            var analysisRef: ImageAnalysis? = null
                            var lastSampleMs = 0L
                            var disposed = false

                            val future = ProcessCameraProvider.getInstance(context)
                            future.addListener({
                                if (disposed) return@addListener
                                runCatching {
                                    val provider = future.get()
                                    providerRef = provider
                                    if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                                        statusText = "No front camera detected on this device"
                                        return@runCatching
                                    }
                                    val preview = Preview.Builder().build().apply {
                                        surfaceProvider = previewView.surfaceProvider
                                    }
                                    val resolutionSelector = ResolutionSelector.Builder()
                                        .setResolutionStrategy(
                                            ResolutionStrategy(
                                                Size(320, 240),
                                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                            )
                                        )
                                        .build()
                                    val analysis = ImageAnalysis.Builder()
                                        .setResolutionSelector(resolutionSelector)
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                                        .build()

                                    analysis.setAnalyzer(executor) { imageProxy ->
                                        try {
                                            if (disposed || captured.size >= targetSamples) return@setAnalyzer
                                            val now = SystemClock.elapsedRealtime()
                                            if (now - lastSampleMs < 550L) return@setAnalyzer
                                            lastSampleMs = now

                                            val upright = imageProxyToUprightBitmap(imageProxy) ?: return@setAnalyzer
                                            val result = try {
                                                OwnerMlKitFaceDetector.analyzeFrameBlocking(upright)
                                            } finally {
                                                upright.recycle()
                                            }

                                            mainExecutor.execute {
                                                if (disposed) return@execute
                                                if (result.averageLuma < OwnerFaceDescriptorExtractor.LOW_LIGHT_LUMA_THRESHOLD) {
                                                    scanGlowBoost = true
                                                }
                                                when {
                                                    result.faceCount == 0 -> {
                                                        statusText = "Move closer & center your face"
                                                    }
                                                    result.faceCount >= 2 -> {
                                                        statusText = "Only 1 face allowed during scan!"
                                                    }
                                                    result.qualityOk && result.primaryDescriptor != null -> {
                                                        captured.add(result.primaryDescriptor)
                                                        samplesCaptured = captured.size
                                                        statusText = when (captured.size) {
                                                            1 -> "Great! Hold steady (1/$targetSamples)"
                                                            2 -> "Slightly turn head left (2/$targetSamples)"
                                                            3 -> "Slightly turn head right (3/$targetSamples)"
                                                            4 -> "Almost done, look straight (4/$targetSamples)"
                                                            else -> "Saving local face template…"
                                                        }
                                                        if (captured.size >= targetSamples) {
                                                            store.saveTemplate(captured)
                                                            scanComplete = true
                                                            onRegistered()
                                                        }
                                                    }
                                                    else -> {
                                                        statusText = "Hold steady in good light"
                                                    }
                                                }
                                            }
                                        } catch (t: Throwable) {
                                            Log.w("OwnerFaceReg", "Scan frame skipped: ${t.message}")
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }

                                    analysisRef = analysis
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_FRONT_CAMERA,
                                        preview,
                                        analysis
                                    )
                                }.onFailure { err ->
                                    statusText = "Could not open front camera: ${err.message}"
                                }
                            }, mainExecutor)

                            onDispose {
                                disposed = true
                                runCatching {
                                    analysisRef?.clearAnalyzer()
                                    providerRef?.unbindAll()
                                }
                                executor.shutdown()
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraFront,
                                contentDescription = null,
                                tint = NeonOrange,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (permissionDenied) "Camera permission denied"
                                else "Allow camera permission to scan your face",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { samplesCaptured.toFloat() / targetSamples.toFloat() },
                    color = if (scanComplete) NeonMint else palette.primaryAccent,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (scanComplete) NeonMint else TextPrimary,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!scanComplete) {
                        OutlinedButton(
                            onClick = { scanGlowBoost = !scanGlowBoost },
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("owner_face_scan_glow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashOn,
                                contentDescription = "Toggle screen illumination",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (scanGlowBoost) "Glow ON" else "Glow", color = TextPrimary)
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (scanComplete) NeonMint else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("owner_face_scan_close_button")
                    ) {
                        Text(
                            text = if (scanComplete) "Done" else "Cancel",
                            color = if (scanComplete) Color(0xFF040711) else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * 100% LOCK-FREE full-screen privacy blur cover (zero PIN, zero password, zero BiometricPrompt,
 * zero fingerprint checks). Renders blurred placeholder bars with zero leaked chat text.
 */
@Composable
fun OwnerPrivacyShieldOverlay(
    reason: PeepThreatReason,
    tripleTapEnabled: Boolean,
    onRegisterFace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalXfloxThemePalette.current
    val pulseTransition = rememberInfiniteTransition(label = "owner_shield_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shield_scale"
    )

    val reasonIcon = when (reason) {
        PeepThreatReason.MULTIPLE_FACES, PeepThreatReason.UNKNOWN_FACE -> Icons.Rounded.WarningAmber
        PeepThreatReason.SIDE_TILT -> Icons.Rounded.ScreenRotation
        PeepThreatReason.MANUAL_HIDE -> Icons.Rounded.VisibilityOff
        PeepThreatReason.NOT_REGISTERED, PeepThreatReason.VERIFYING_OWNER -> Icons.Rounded.FaceRetouchingNatural
        else -> Icons.Rounded.Shield
    }

    val accentColor = when (reason) {
        PeepThreatReason.MULTIPLE_FACES, PeepThreatReason.UNKNOWN_FACE -> Color(0xFFF43F5E)
        PeepThreatReason.SIDE_TILT -> Color(0xFFF59E0B)
        PeepThreatReason.VERIFYING_OWNER -> palette.secondaryAccent
        else -> palette.primaryAccent
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5040711), Color(0xF7090F22), Color(0xF5040711))
                )
            )
            .pointerInput(Unit) { detectTapGestures { /* Consume taps so nothing leaks underneath */ } }
            .testTag("owner_privacy_shield_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Pure GPU-accelerated frosted placeholder bars simulating blurred hidden messages (zero real text!)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 104.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            listOf(0.55f to Alignment.Start, 0.72f to Alignment.End, 0.42f to Alignment.Start, 0.66f to Alignment.End)
                .forEach { (widthFraction, align) ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(if (align == Alignment.End) Alignment.CenterEnd else Alignment.CenterStart)
                                .fillMaxWidth(widthFraction)
                                .height(38.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                        )
                    }
                }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                accentColor.copy(alpha = 0.30f),
                                accentColor.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0E1528))
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(accentColor, palette.secondaryAccent)),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = reasonIcon,
                        contentDescription = "Lock-free face shield active",
                        tint = accentColor,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "LOCK-FREE FACE SHIELD ACTIVE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    ),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Text(
                text = reason.headline.ifBlank { "Scanning Owner Face…" },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = reason.detail.ifBlank { "Show only the registered owner face to reveal chat messages." },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            if (tripleTapEnabled) {
                Text(
                    text = "Pitch-dark backup: Triple-tap the top header bar",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF7DD3FC),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (reason == PeepThreatReason.NOT_REGISTERED) {
                Button(
                    onClick = onRegisterFace,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("owner_shield_register_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                        contentDescription = null,
                        tint = Color(0xFF040711),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Register Owner Face",
                        color = Color(0xFF040711),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }

            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("owner_shield_back_button")
            ) {
                Text(
                    text = "Back to Chats",
                    color = TextPrimary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
