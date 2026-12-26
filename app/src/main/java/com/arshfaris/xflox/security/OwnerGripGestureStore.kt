package com.arshfaris.xflox.security

import android.content.Context
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Calibrated natural hand-hold tilt angles & optional wrist-flick preference
 * stored 100% locally on device (never synced or uploaded).
 */
data class OwnerGripProfile(
    val pitchDeg: Float,
    val rollDeg: Float,
    val toleranceDeg: Float = DEFAULT_TOLERANCE_DEG,
    val wristFlickAxisSign: Int = 0, // 0 = either direction, 1 = right flick, -1 = left flick
    val calibratedAtMs: Long = 0L
) {
    companion object {
        const val MIN_TOLERANCE_DEG = 10f
        const val MAX_TOLERANCE_DEG = 32f
        const val DEFAULT_TOLERANCE_DEG = 18f
    }
}

/**
 * Local-only persistence for the owner's calibrated hand-hold grip profile.
 */
class OwnerGripGestureStore(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun loadProfile(): OwnerGripProfile? {
        if (!prefs.getBoolean(KEY_CONFIGURED, false)) return null
        val pitch = prefs.getFloat(KEY_PITCH_DEG, Float.NaN)
        val roll = prefs.getFloat(KEY_ROLL_DEG, Float.NaN)
        if (!pitch.isFinite() || !roll.isFinite()) return null
        val tolerance = prefs.getFloat(KEY_TOLERANCE_DEG, OwnerGripProfile.DEFAULT_TOLERANCE_DEG)
            .coerceIn(OwnerGripProfile.MIN_TOLERANCE_DEG, OwnerGripProfile.MAX_TOLERANCE_DEG)
        val sign = prefs.getInt(KEY_FLICK_SIGN, 0).coerceIn(-1, 1)
        val atMs = prefs.getLong(KEY_CALIBRATED_AT_MS, 0L)
        return OwnerGripProfile(
            pitchDeg = pitch,
            rollDeg = roll,
            toleranceDeg = tolerance,
            wristFlickAxisSign = sign,
            calibratedAtMs = atMs
        )
    }

    fun hasProfile(): Boolean = loadProfile() != null

    fun saveProfile(profile: OwnerGripProfile) {
        val safeTolerance = profile.toleranceDeg
            .coerceIn(OwnerGripProfile.MIN_TOLERANCE_DEG, OwnerGripProfile.MAX_TOLERANCE_DEG)
        prefs.edit()
            .putBoolean(KEY_CONFIGURED, true)
            .putFloat(KEY_PITCH_DEG, profile.pitchDeg.coerceIn(-90f, 90f))
            .putFloat(KEY_ROLL_DEG, profile.rollDeg.coerceIn(-90f, 90f))
            .putFloat(KEY_TOLERANCE_DEG, safeTolerance)
            .putInt(KEY_FLICK_SIGN, profile.wristFlickAxisSign.coerceIn(-1, 1))
            .putLong(
                KEY_CALIBRATED_AT_MS,
                if (profile.calibratedAtMs > 0L) profile.calibratedAtMs else System.currentTimeMillis()
            )
            .apply()
        bumpRevision()
    }

    fun updateTolerance(toleranceDeg: Float) {
        val existing = loadProfile() ?: return
        saveProfile(existing.copy(toleranceDeg = toleranceDeg))
    }

    fun clearProfile() {
        prefs.edit()
            .remove(KEY_CONFIGURED)
            .remove(KEY_PITCH_DEG)
            .remove(KEY_ROLL_DEG)
            .remove(KEY_TOLERANCE_DEG)
            .remove(KEY_FLICK_SIGN)
            .remove(KEY_CALIBRATED_AT_MS)
            .apply()
        bumpRevision()
    }

    companion object {
        private const val PREFS_NAME = "xflox_privacy_sync"
        private const val KEY_CONFIGURED = "owner_grip_configured"
        private const val KEY_PITCH_DEG = "owner_grip_pitch_deg"
        private const val KEY_ROLL_DEG = "owner_grip_roll_deg"
        private const val KEY_TOLERANCE_DEG = "owner_grip_tolerance_deg"
        private const val KEY_FLICK_SIGN = "owner_grip_flick_sign"
        private const val KEY_CALIBRATED_AT_MS = "owner_grip_calibrated_at_ms"

        private val _revision = MutableStateFlow(0)
        val revision: StateFlow<Int> = _revision.asStateFlow()

        internal fun bumpRevision() {
            _revision.value += 1
        }
    }
}

/**
 * Real-time orientation & grip snapshot emitted by [OwnerGripMotionMonitor].
 */
data class OwnerMotionSnapshot(
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val isFlatOnTable: Boolean = true,
    val gripMatched: Boolean = false,
    val isUnauthorizedTilt: Boolean = false,
    val hasSensorReading: Boolean = false
)

/**
 * Pure Kotlin math helpers for display-rotation-aware tilt, flat-table detection,
 * and natural owner grip matching.
 */
object OwnerGripMath {
    const val FLAT_Z_MIN_MS2 = 8.2f
    const val FLAT_LATERAL_MAX_MS2 = 2.6f
    const val UNAUTHORIZED_ROLL_ABS_DEG = 46f
    const val HIDE_HYSTERESIS_DEG = 8f

    /**
     * Remaps raw accelerometer/gravity X & Y axes into the current display orientation
     * obtained via DisplayManager (works across API 24-37+).
     */
    fun remapForDisplayRotation(rawX: Float, rawY: Float, rotation: Int): Pair<Float, Float> {
        return when (rotation) {
            Surface.ROTATION_90 -> -rawY to rawX
            Surface.ROTATION_180 -> -rawX to -rawY
            Surface.ROTATION_270 -> rawY to -rawX
            else -> rawX to rawY
        }
    }

    /**
     * Returns true when the phone is resting flat (face-up or face-down) on a table/desk.
     */
    fun isDeviceFlatOnTable(ax: Float, ay: Float, az: Float): Boolean {
        val lateral = hypot(ax.toDouble(), ay.toDouble()).toFloat()
        return abs(az) >= FLAT_Z_MIN_MS2 && lateral <= FLAT_LATERAL_MAX_MS2
    }

    /**
     * Computes upright hand-hold pitch (forward/backward tilt) and lateral roll in degrees.
     * Holding vertically in portrait yields pitch ~ +90°, lying flat yields pitch ~ 0°, roll ~ 0°.
     */
    fun computePitchRollDeg(ax: Float, ay: Float, az: Float): Pair<Float, Float> {
        val mag = sqrt(ax * ax + ay * ay + az * az)
        if (mag < 0.5f) return 0f to 0f
        val pitchRad = atan2(ay.toDouble(), hypot(ax.toDouble(), az.toDouble()))
        val rollRad = atan2(ax.toDouble(), hypot(ay.toDouble(), az.toDouble()))
        val pitchDeg = Math.toDegrees(pitchRad).toFloat().coerceIn(-90f, 90f)
        val rollDeg = Math.toDegrees(rollRad).toFloat().coerceIn(-90f, 90f)
        return pitchDeg to rollDeg
    }

    /**
     * Checks whether the current hand-hold pitch & roll match the owner's calibrated grip profile.
     * When [currentlyMatched] is true, adds a small hysteresis margin so micro hand tremor
     * does not cause visual flicker.
     */
    fun matchesOwnerGrip(
        pitchDeg: Float,
        rollDeg: Float,
        profile: OwnerGripProfile,
        currentlyMatched: Boolean = false
    ): Boolean {
        val margin = if (currentlyMatched) {
            (profile.toleranceDeg + HIDE_HYSTERESIS_DEG).coerceAtMost(OwnerGripProfile.MAX_TOLERANCE_DEG + 8f)
        } else {
            profile.toleranceDeg
        }
        val pitchDiff = abs(pitchDeg - profile.pitchDeg)
        val rollDiff = abs(rollDeg - profile.rollDeg)
        return pitchDiff <= margin && rollDiff <= margin
    }

    /**
     * Flags sharp sideways/upside-down tilt angles typical of someone else snatching or peeking.
     */
    fun isUnauthorizedTilt(
        pitchDeg: Float,
        rollDeg: Float,
        az: Float,
        profile: OwnerGripProfile?
    ): Boolean {
        val faceDown = az <= -5.5f && abs(pitchDeg) < 42f
        if (faceDown) return true
        val rollLimit = if (profile != null) {
            (abs(profile.rollDeg) + profile.toleranceDeg + 18f).coerceIn(38f, 65f)
        } else {
            UNAUTHORIZED_ROLL_ABS_DEG
        }
        return abs(rollDeg) >= rollLimit
    }

    fun formatTiltLabel(pitchDeg: Float, rollDeg: Float): String {
        val p = pitchDeg.toInt()
        val r = rollDeg.toInt()
        val side = when {
            r > 3 -> "R ${r}°"
            r < -3 -> "L ${abs(r)}°"
            else -> "0°"
        }
        return "Tilt ${p}° • Roll $side"
    }
}

/**
 * Detects a deliberate quick wrist-twist / lateral wrist-flick gesture via gyroscope
 * (or accelerometer lateral snap fallback).
 */
class WristFlickDetector(
    private val gyroPeakRadPerSec: Float = 3.1f,
    private val accelSnapMs2: Float = 5.4f,
    private val cooldownMs: Long = 1_100L
) {
    private var lastTriggerMs: Long = Long.MIN_VALUE / 2
    private var prevLateralAccel: Float = 0f
    private var hasPrevAccel: Boolean = false

    fun onGyroscope(
        gx: Float,
        gy: Float,
        gz: Float,
        nowMs: Long,
        requiredSign: Int = 0
    ): Boolean {
        if ((nowMs - lastTriggerMs) < cooldownMs) return false
        val dominant = if (abs(gy) >= abs(gz)) gy else gz
        if (abs(dominant) < gyroPeakRadPerSec) return false
        if (requiredSign != 0 && ((dominant > 0f && requiredSign < 0) || (dominant < 0f && requiredSign > 0))) {
            return false
        }
        lastTriggerMs = nowMs
        return true
    }

    fun onAccelFallback(ax: Float, ay: Float, az: Float, nowMs: Long): Boolean {
        if ((nowMs - lastTriggerMs) < cooldownMs) {
            prevLateralAccel = ax
            hasPrevAccel = true
            return false
        }
        if (!hasPrevAccel) {
            prevLateralAccel = ax
            hasPrevAccel = true
            return false
        }
        val delta = ax - prevLateralAccel
        prevLateralAccel = ax
        if (abs(delta) >= accelSnapMs2 && !OwnerGripMath.isDeviceFlatOnTable(ax, ay, az)) {
            lastTriggerMs = nowMs
            return true
        }
        return false
    }

    fun reset() {
        prevLateralAccel = 0f
        hasPrevAccel = false
    }
}

/**
 * All live signals evaluated to determine whether Private Chats should be stealth-revealed.
 */
data class OwnerStealthSignals(
    val stealthEnabled: Boolean,
    val hasFaceTemplate: Boolean,
    val hasGripProfile: Boolean,
    val flatTableAutoHideEnabled: Boolean,
    val isFlatOnTable: Boolean,
    val gripMatched: Boolean,
    val isUnauthorizedTilt: Boolean,
    val faceReason: PeepThreatReason,
    val wristFlickUnlocked: Boolean,
    val isPausedOrBackgrounded: Boolean
)

/**
 * Pure Kotlin decision matrix for snooper-proof stealth Private Chats.
 * Guarantees 100% invisibility on open/resume, flat on a table, unauthorized tilt,
 * unrecognized face, or shoulder-surfer (2+ faces).
 */
object OwnerStealthVisibilityEvaluator {

    fun isStealthArmed(
        stealthEnabled: Boolean,
        hasFaceTemplate: Boolean,
        hasGripProfile: Boolean
    ): Boolean = stealthEnabled && (hasFaceTemplate || hasGripProfile)

    fun shouldRevealPrivateChats(signals: OwnerStealthSignals): Boolean {
        if (!isStealthArmed(signals.stealthEnabled, signals.hasFaceTemplate, signals.hasGripProfile)) {
            return false
        }
        if (signals.isPausedOrBackgrounded) return false
        if (signals.flatTableAutoHideEnabled && signals.isFlatOnTable) return false
        if (signals.isUnauthorizedTilt) return false

        // Immediate auto-hide whenever a stranger, shoulder surfer, or sharp tilt is detected
        if (
            signals.faceReason == PeepThreatReason.MULTIPLE_FACES ||
            signals.faceReason == PeepThreatReason.UNKNOWN_FACE ||
            signals.faceReason == PeepThreatReason.SIDE_TILT
        ) {
            return false
        }

        val faceOk = !signals.hasFaceTemplate || signals.faceReason == PeepThreatReason.NONE
        val motionOk = !signals.hasGripProfile || signals.gripMatched || signals.wristFlickUnlocked

        return faceOk && motionOk
    }
}
