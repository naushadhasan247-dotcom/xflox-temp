package com.arshfaris.xflox.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arshfaris.xflox.ui.components.CyberGlassPillToggle
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.abs

private fun readDisplayRotation(context: Context): Int =
    context.getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY)
        ?.rotation ?: Surface.ROTATION_0

/**
 * Lifecycle-aware gravity/accelerometer + gyroscope monitor that evaluates whether
 * the phone is lying flat, held in the owner's natural calibrated grip, sharply tilted,
 * or flicked with a quick wrist twist.
 */
@Composable
fun OwnerGripMotionMonitor(
    enabled: Boolean,
    profile: OwnerGripProfile?,
    wristFlickEnabled: Boolean,
    onMotionChanged: (OwnerMotionSnapshot) -> Unit,
    onWristFlick: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestProfile by rememberUpdatedState(profile)
    val latestFlickEnabled by rememberUpdatedState(wristFlickEnabled)
    val latestOnMotion by rememberUpdatedState(onMotionChanged)
    val latestOnFlick by rememberUpdatedState(onWristFlick)

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabled || isRobolectricTestRuntime()) {
            latestOnMotion(OwnerMotionSnapshot())
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (sensorManager == null || gravitySensor == null) {
            return@DisposableEffect onDispose {}
        }

        val flickDetector = WristFlickDetector()
        var registered = false
        var lastEmitMs = 0L
        var lastMatched = false
        var matchCandidateStartMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val now = SystemClock.elapsedRealtime()
                when (event.sensor.type) {
                    Sensor.TYPE_GYROSCOPE -> {
                        if (latestFlickEnabled) {
                            val sign = latestProfile?.wristFlickAxisSign ?: 0
                            if (flickDetector.onGyroscope(event.values[0], event.values[1], event.values[2], now, sign)) {
                                latestOnFlick()
                            }
                        }
                    }
                    else -> {
                        val rotation = readDisplayRotation(context)
                        val (rx, ry) = OwnerGripMath.remapForDisplayRotation(
                            event.values[0],
                            event.values[1],
                            rotation
                        )
                        val rz = event.values[2]

                        if (gyroSensor == null && latestFlickEnabled) {
                            if (flickDetector.onAccelFallback(rx, ry, rz, now)) {
                                latestOnFlick()
                            }
                        }

                        val isFlat = OwnerGripMath.isDeviceFlatOnTable(rx, ry, rz)
                        val (pitch, roll) = OwnerGripMath.computePitchRollDeg(rx, ry, rz)
                        val activeProfile = latestProfile
                        val unauthorized = OwnerGripMath.isUnauthorizedTilt(pitch, roll, rz, activeProfile)
                        val rawMatch = if (activeProfile != null && !isFlat && !unauthorized) {
                            OwnerGripMath.matchesOwnerGrip(pitch, roll, activeProfile, lastMatched)
                        } else {
                            false
                        }

                        // Debounce positive reveal (220ms steady grip), hide instantly when lost/flat
                        val effectiveMatch = if (rawMatch) {
                            if (lastMatched) {
                                true
                            } else {
                                if (matchCandidateStartMs == 0L) matchCandidateStartMs = now
                                (now - matchCandidateStartMs) >= 220L
                            }
                        } else {
                            matchCandidateStartMs = 0L
                            false
                        }

                        val stateChanged = effectiveMatch != lastMatched
                        lastMatched = effectiveMatch
                        if (stateChanged || (now - lastEmitMs) >= 140L) {
                            lastEmitMs = now
                            latestOnMotion(
                                OwnerMotionSnapshot(
                                    pitchDeg = pitch,
                                    rollDeg = roll,
                                    isFlatOnTable = isFlat,
                                    gripMatched = effectiveMatch,
                                    isUnauthorizedTilt = unauthorized,
                                    hasSensorReading = true
                                )
                            )
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                flickDetector.reset()
                registered = sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_UI)
                if (gyroSensor != null) {
                    sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
                }
            }
        }

        fun unregister() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
                lastMatched = false
                matchCandidateStartMs = 0L
                flickDetector.reset()
                latestOnMotion(OwnerMotionSnapshot(isFlatOnTable = true, gripMatched = false))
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
 * Interactive one-time Owner Face + Natural Hand-Hold Grip setup block shown inside
 * Vault Lock Settings. Saves everything strictly on-device.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerStealthVaultSetupSection(
    hasRegisteredFace: Boolean,
    faceSampleCount: Int,
    savedGrip: OwnerGripProfile?,
    stealthEnabled: Boolean,
    flatTableAutoHideEnabled: Boolean,
    wristFlickEnabled: Boolean,
    onRegisterFaceClick: () -> Unit,
    onDeleteFaceClick: () -> Unit,
    onSaveGrip: (OwnerGripProfile) -> Unit,
    onUpdateGripTolerance: (Float) -> Unit,
    onClearGrip: () -> Unit,
    onToggleStealth: (Boolean) -> Unit,
    onToggleFlatTableHide: (Boolean) -> Unit,
    onToggleWristFlick: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var livePitch by remember { mutableFloatStateOf(savedGrip?.pitchDeg ?: 48f) }
    var liveRoll by remember { mutableFloatStateOf(savedGrip?.rollDeg ?: 0f) }
    var liveIsFlat by remember { mutableStateOf(false) }
    var isCalibrating by remember { mutableStateOf(false) }
    var calibrationStep by remember { mutableIntStateOf(0) }
    val sampledPitch = remember { mutableStateListOf<Float>() }
    val sampledRoll = remember { mutableStateListOf<Float>() }
    var selectedTolerance by remember(savedGrip?.toleranceDeg) {
        mutableFloatStateOf(savedGrip?.toleranceDeg ?: OwnerGripProfile.DEFAULT_TOLERANCE_DEG)
    }

    // Live sensor preview for grip calibration (only while dialog is visible & resumed)
    DisposableEffect(context, lifecycleOwner) {
        if (isRobolectricTestRuntime()) return@DisposableEffect onDispose {}
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravity = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || gravity == null) return@DisposableEffect onDispose {}

        var registered = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val (rx, ry) = OwnerGripMath.remapForDisplayRotation(
                    event.values[0],
                    event.values[1],
                    readDisplayRotation(context)
                )
                val (pitch, roll) = OwnerGripMath.computePitchRollDeg(rx, ry, event.values[2])
                livePitch = pitch
                liveRoll = roll
                liveIsFlat = OwnerGripMath.isDeviceFlatOnTable(rx, ry, event.values[2])
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        fun reg() {
            if (!registered) {
                registered = sensorManager.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_UI)
            }
        }
        fun unreg() {
            if (registered) {
                sensorManager.unregisterListener(listener)
                registered = false
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> reg()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> unreg()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) reg()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unreg()
        }
    }

    LaunchedEffect(isCalibrating) {
        if (!isCalibrating) return@LaunchedEffect
        sampledPitch.clear()
        sampledRoll.clear()
        calibrationStep = 0
        repeat(10) { idx ->
            delay(160L)
            sampledPitch.add(livePitch)
            sampledRoll.add(liveRoll)
            calibrationStep = idx + 1
        }
        val avgPitch = if (sampledPitch.isNotEmpty()) sampledPitch.average().toFloat() else livePitch
        val avgRoll = if (sampledRoll.isNotEmpty()) sampledRoll.average().toFloat() else liveRoll
        onSaveGrip(
            OwnerGripProfile(
                pitchDeg = avgPitch,
                rollDeg = avgRoll,
                toleranceDeg = selectedTolerance,
                wristFlickAxisSign = 0,
                calibratedAtMs = System.currentTimeMillis()
            )
        )
        isCalibrating = false
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stealth_owner_setup_card"),
        cornerRadius = 16.dp,
        borderBrush = Brush.horizontalGradient(
            if (hasRegisteredFace && savedGrip != null) listOf(NeonMint.copy(alpha = 0.8f), NeonCyan.copy(alpha = 0.6f))
            else listOf(NeonCyan.copy(alpha = 0.6f), NeonMagenta.copy(alpha = 0.55f))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Stealth Private Chats (Face + Grip)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    Text(
                        text = "100% invisible until you hold & look naturally",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // Step 1: Silent ML Kit Owner Face Registration
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0A1224),
                border = BorderStroke(
                    1.dp,
                    if (hasRegisteredFace) NeonMint.copy(alpha = 0.45f) else NeonOrange.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (hasRegisteredFace) Icons.Rounded.CheckCircle else Icons.Rounded.FaceRetouchingNatural,
                            contentDescription = null,
                            tint = if (hasRegisteredFace) NeonMint else NeonOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (hasRegisteredFace) {
                                "Owner Face Saved ($faceSampleCount angles • on-device)"
                            } else {
                                "1. Register Owner Face (silent ML Kit check)"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (hasRegisteredFace) NeonMint else TextPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRegisterFaceClick,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_register_owner_face_button")
                        ) {
                            Text(
                                text = if (hasRegisteredFace) "Re-scan Face" else "Scan My Face",
                                color = Color(0xFF040711),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (hasRegisteredFace) {
                            OutlinedButton(
                                onClick = onDeleteFaceClick,
                                border = BorderStroke(1.dp, NeonOrange.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_delete_owner_face_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete saved owner face",
                                    tint = NeonOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Natural Hand-Hold Grip & Tilt Calibration
            val gripAccent by animateColorAsState(
                targetValue = when {
                    isCalibrating -> NeonGold
                    savedGrip != null -> NeonMint
                    else -> NeonCyan
                },
                label = "grip_accent"
            )
            val progressAnim by animateFloatAsState(
                targetValue = if (isCalibrating) calibrationStep / 10f else if (savedGrip != null) 1f else 0f,
                label = "grip_progress"
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0A1224),
                border = BorderStroke(1.dp, gripAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenRotation,
                            contentDescription = null,
                            tint = gripAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (savedGrip != null) {
                                    "Natural Grip Saved (${OwnerGripMath.formatTiltLabel(savedGrip.pitchDeg, savedGrip.rollDeg)})"
                                } else {
                                    "2. Save Your Natural Hand-Hold Grip"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (savedGrip != null) NeonMint else TextPrimary
                            )
                            Text(
                                text = when {
                                    isCalibrating -> "Hold phone naturally & steady (${calibrationStep * 10}%)…"
                                    liveIsFlat -> "Phone looks flat on table — lift it naturally to save"
                                    else -> "Live: ${OwnerGripMath.formatTiltLabel(livePitch, liveRoll)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (liveIsFlat) NeonOrange else TextSecondary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progressAnim },
                        color = gripAccent,
                        trackColor = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            12f to "Tight (12°)",
                            18f to "Balanced (18°)",
                            26f to "Relaxed (26°)"
                        ).forEach { (deg, label) ->
                            val selected = abs(selectedTolerance - deg) < 1f
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedTolerance = deg
                                    if (savedGrip != null) onUpdateGripTolerance(deg)
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.24f),
                                    selectedLabelColor = NeonCyan
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("grip_tolerance_${deg.toInt()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { isCalibrating = true },
                            enabled = !isCalibrating,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("vault_save_natural_grip_button")
                        ) {
                            Text(
                                text = when {
                                    isCalibrating -> "Sampling Grip…"
                                    savedGrip != null -> "Recalibrate Grip"
                                    else -> "Save My Natural Grip"
                                },
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (savedGrip != null) {
                            OutlinedButton(
                                onClick = onClearGrip,
                                border = BorderStroke(1.dp, NeonOrange.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("vault_clear_natural_grip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Clear saved grip",
                                    tint = NeonOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Stealth Mode Toggles
            StealthSettingRow(
                title = "Auto-Hide Private Chats (Stealth)",
                subtitle = "Zero hint on open, resume, or when someone else holds phone",
                checked = stealthEnabled,
                accentStart = NeonMint,
                accentEnd = NeonCyan,
                testTag = "vault_toggle_stealth_private_chats",
                onCheckedChange = onToggleStealth
            )
            StealthSettingRow(
                title = "Hide When Lying Flat on Table",
                subtitle = "Instantly hide whenever phone rests flat",
                checked = flatTableAutoHideEnabled,
                accentStart = NeonCyan,
                accentEnd = NeonMagenta,
                testTag = "vault_toggle_flat_table_hide",
                onCheckedChange = onToggleFlatTableHide
            )
            StealthSettingRow(
                title = "Wrist-Flick Quick Reveal",
                subtitle = "Subtle wrist twist reveals when owner face matches",
                checked = wristFlickEnabled,
                accentStart = NeonGold,
                accentEnd = NeonMagenta,
                testTag = "vault_toggle_wrist_flick_reveal",
                onCheckedChange = onToggleWristFlick
            )
        }
    }
}

@Composable
private fun StealthSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentStart: Color,
    accentEnd: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(modifier = Modifier.width(4.dp))
        CyberGlassPillToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentStart = accentStart,
            accentEnd = accentEnd,
            testTag = testTag
        )
    }
}
