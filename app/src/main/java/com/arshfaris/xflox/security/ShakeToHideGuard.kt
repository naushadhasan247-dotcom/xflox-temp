package com.arshfaris.xflox.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-Kotlin detector that fires when two distinct acceleration spikes occur
 * within [maxWindowMs] while ignoring gravity and single-bump jitter.
 */
class DoubleShakeDetector(
    private val accelerationThreshold: Float = 13.8f,
    private val minSpikeGapMs: Long = 120L,
    private val maxWindowMs: Long = 950L,
    private val cooldownMs: Long = 1200L,
    private val earthGravity: Float = 9.80665f
) {
    private var firstSpikeTimestampMs: Long? = null
    private var lastTriggerTimestampMs: Long = Long.MIN_VALUE / 2

    fun onAcceleration(x: Float, y: Float, z: Float, timestampMs: Long): Boolean {
        if (timestampMs - lastTriggerTimestampMs < cooldownMs) {
            return false
        }
        val magnitude = sqrt(x * x + y * y + z * z)
        val linearAccel = abs(magnitude - earthGravity)
        if (linearAccel < accelerationThreshold) {
            val first = firstSpikeTimestampMs
            if (first != null && timestampMs - first > maxWindowMs) {
                firstSpikeTimestampMs = null
            }
            return false
        }

        val first = firstSpikeTimestampMs
        if (first == null || timestampMs - first > maxWindowMs) {
            firstSpikeTimestampMs = timestampMs
            return false
        }

        if (timestampMs - first < minSpikeGapMs) {
            return false
        }

        firstSpikeTimestampMs = null
        lastTriggerTimestampMs = timestampMs
        return true
    }

    fun reset() {
        firstSpikeTimestampMs = null
    }
}

/**
 * Registers the device accelerometer only while [enabled] and the host lifecycle
 * is resumed so there is zero background battery drain.
 */
@Composable
fun EmergencyShakeSensorGuard(
    enabled: Boolean,
    onDoubleShake: () -> Unit
) {
    if (!enabled) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnDoubleShake by rememberUpdatedState(onDoubleShake)
    val detector = remember { DoubleShakeDetector() }

    DisposableEffect(context, lifecycleOwner, enabled) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accelerometer == null) {
            return@DisposableEffect onDispose { }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val nowMs = System.currentTimeMillis()
                if (detector.onAcceleration(event.values[0], event.values[1], event.values[2], nowMs)) {
                    currentOnDoubleShake()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        var isRegistered = false
        fun registerIfNeeded() {
            if (!isRegistered) {
                detector.reset()
                isRegistered = sensorManager.registerListener(
                    listener,
                    accelerometer,
                    SensorManager.SENSOR_DELAY_UI
                )
            }
        }

        fun unregisterIfNeeded() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
                isRegistered = false
                detector.reset()
            }
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerIfNeeded()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerIfNeeded()
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> unregisterIfNeeded()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterIfNeeded()
        }
    }
}

private data class ScratchpadTask(
    val id: Int,
    val label: String,
    val checked: Boolean
)

/**
 * Calm, neutral Study Notes / Scratchpad overlay shown when the emergency
 * double-shake panic gesture triggers inside a chat screen.
 */
@Composable
fun StudyNotesScratchpadOverlay(
    onReturn: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onReturn() }

    val paperBg = Color(0xFFF6F4EE)
    val cardBg = Color(0xFFFFFFFF)
    val inkPrimary = Color(0xFF1F2429)
    val inkSecondary = Color(0xFF68707A)
    val hairline = Color(0xFFE3DFD5)
    val accentBlue = Color(0xFF3E648F)

    var noteTitle by remember { mutableStateOf("Lecture Notes — Chapter 4") }
    var scratchpadBody by remember {
        mutableStateOf(
            "Key concepts to review before Friday:\n\n" +
                "• Energy conservation applies across closed systems.\n" +
                "• Compare linear momentum vs. angular momentum formulas.\n" +
                "• Summarize lab observations in two short paragraphs.\n" +
                "• Re-check practice questions #12 through #18.\n\n" +
                "Quick reminders:\n" +
                "Library returns due next Tuesday afternoon. Bring notebook and graph sheets to morning study session."
        )
    }
    val tasks = remember {
        mutableStateListOf(
            ScratchpadTask(1, "Review Chapter 4 summary", true),
            ScratchpadTask(2, "Finish math problem set", false),
            ScratchpadTask(3, "Organize lecture slides", false),
            ScratchpadTask(4, "Prepare lab outline", false)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(paperBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("panic_study_notes_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .padding(bottom = 80.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentBlue.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "Study Notes",
                            tint = accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Study Notes",
                            color = inkPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp
                            )
                        )
                        Text(
                            text = "Personal Scratchpad • Saved locally",
                            color = inkSecondary,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
                        )
                    }
                }
                Text(
                    text = "Draft",
                    color = accentBlue,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentBlue.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, hairline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    BasicTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = inkPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panic_notes_title_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = hairline, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    BasicTextField(
                        value = scratchpadBody,
                        onValueChange = { scratchpadBody = it },
                        textStyle = TextStyle(
                            color = inkPrimary.copy(alpha = 0.90f),
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .testTag("panic_notes_body_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, hairline, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = "Checklist",
                        color = inkSecondary,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    tasks.forEachIndexed { index, task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Checkbox) {
                                    tasks[index] = task.copy(checked = !task.checked)
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (task.checked) {
                                    Icons.Rounded.CheckBox
                                } else {
                                    Icons.Rounded.CheckBoxOutlineBlank
                                },
                                contentDescription = if (task.checked) "Completed" else "Pending",
                                tint = if (task.checked) accentBlue else inkSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = task.label,
                                color = if (task.checked) inkSecondary else inkPrimary,
                                textDecoration = if (task.checked) TextDecoration.LineThrough else TextDecoration.None,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
                            )
                        }
                    }
                }
            }
        }

        // Subtle discreet corner return button with accessible 48.dp touch target
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Return",
                    onClick = onReturn
                )
                .testTag("panic_notes_return_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(inkSecondary.copy(alpha = 0.08f))
                    .border(1.dp, hairline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreHoriz,
                    contentDescription = "Return",
                    tint = inkSecondary.copy(alpha = 0.55f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
