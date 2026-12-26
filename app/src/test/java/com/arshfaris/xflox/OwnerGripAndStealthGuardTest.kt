package com.arshfaris.xflox

import android.content.Context
import android.view.Surface
import androidx.test.core.app.ApplicationProvider
import com.arshfaris.xflox.security.OwnerGripGestureStore
import com.arshfaris.xflox.security.OwnerGripMath
import com.arshfaris.xflox.security.OwnerGripProfile
import com.arshfaris.xflox.security.OwnerStealthSignals
import com.arshfaris.xflox.security.OwnerStealthVisibilityEvaluator
import com.arshfaris.xflox.security.PeepThreatReason
import com.arshfaris.xflox.security.WristFlickDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerGripAndStealthGuardTest {

    @Test
    fun flatTableDetection_distinguishesFlatFromHandHeld() {
        // Lying face-up on table
        assertTrue(OwnerGripMath.isDeviceFlatOnTable(ax = 0.2f, ay = 0.3f, az = 9.7f))
        // Lying face-down on table
        assertTrue(OwnerGripMath.isDeviceFlatOnTable(ax = -0.1f, ay = 0.2f, az = -9.6f))
        // Naturally held upright in hand (~45° pitch)
        assertFalse(OwnerGripMath.isDeviceFlatOnTable(ax = 0.4f, ay = 6.9f, az = 6.9f))
    }

    @Test
    fun computePitchRollDeg_andDisplayRotationRemapping_areAccurate() {
        val (uprightPitch, uprightRoll) = OwnerGripMath.computePitchRollDeg(0f, 9.8f, 0f)
        assertTrue(uprightPitch > 85f)
        assertTrue(kotlin.math.abs(uprightRoll) < 2f)

        val (flatPitch, flatRoll) = OwnerGripMath.computePitchRollDeg(0f, 0f, 9.8f)
        assertTrue(kotlin.math.abs(flatPitch) < 2f)
        assertTrue(kotlin.math.abs(flatRoll) < 2f)

        val (rot90x, rot90y) = OwnerGripMath.remapForDisplayRotation(3f, 7f, Surface.ROTATION_90)
        assertEquals(-7f, rot90x, 0.001f)
        assertEquals(3f, rot90y, 0.001f)

        val (rot270x, rot270y) = OwnerGripMath.remapForDisplayRotation(3f, 7f, Surface.ROTATION_270)
        assertEquals(7f, rot270x, 0.001f)
        assertEquals(-3f, rot270y, 0.001f)
    }

    @Test
    fun matchesOwnerGrip_enforcesToleranceAndHysteresis() {
        val profile = OwnerGripProfile(pitchDeg = 52f, rollDeg = -6f, toleranceDeg = 16f)
        assertTrue(OwnerGripMath.matchesOwnerGrip(58f, -2f, profile))
        assertFalse(OwnerGripMath.matchesOwnerGrip(75f, -2f, profile))
        // Hysteresis keeps matched grip stable against minor hand jitter
        assertTrue(OwnerGripMath.matchesOwnerGrip(72f, -2f, profile, currentlyMatched = true))
        assertFalse(OwnerGripMath.matchesOwnerGrip(82f, -2f, profile, currentlyMatched = true))
    }

    @Test
    fun wristFlickDetector_respectsThresholdSignAndCooldown() {
        val detector = WristFlickDetector(gyroPeakRadPerSec = 3.0f, cooldownMs = 1000L)
        assertFalse(detector.onGyroscope(0.2f, 1.4f, 0.1f, nowMs = 100L))
        assertFalse(detector.onGyroscope(0.2f, -3.5f, 0.1f, nowMs = 200L, requiredSign = 1))
        assertTrue(detector.onGyroscope(0.2f, 3.6f, 0.1f, nowMs = 300L, requiredSign = 1))
        // Cooldown prevents double firing
        assertFalse(detector.onGyroscope(0.2f, 3.9f, 0.1f, nowMs = 800L, requiredSign = 1))
        assertTrue(detector.onGyroscope(0.2f, 3.9f, 0.1f, nowMs = 1400L, requiredSign = 1))
    }

    @Test
    fun stealthVisibilityMatrix_hidesOnFlatStrangerPeekOrPause_revealsForOwner() {
        val baseOwnerSignals = OwnerStealthSignals(
            stealthEnabled = true,
            hasFaceTemplate = true,
            hasGripProfile = true,
            flatTableAutoHideEnabled = true,
            isFlatOnTable = false,
            gripMatched = true,
            isUnauthorizedTilt = false,
            faceReason = PeepThreatReason.NONE,
            wristFlickUnlocked = false,
            isPausedOrBackgrounded = false
        )

        // Real owner holding phone naturally & verified -> REVEALED
        assertTrue(OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(baseOwnerSignals))

        // Real owner with wrist flick while face verified -> REVEALED
        assertTrue(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(gripMatched = false, wristFlickUnlocked = true)
            )
        )

        // Default verifying on app open/resume -> HIDDEN
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(faceReason = PeepThreatReason.VERIFYING_OWNER)
            )
        )

        // Phone flat on table -> HIDDEN even if face matched
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(isFlatOnTable = true)
            )
        )

        // Someone else holding phone (unknown face) -> HIDDEN
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(faceReason = PeepThreatReason.UNKNOWN_FACE)
            )
        )

        // Shoulder surfer (2+ faces) -> HIDDEN immediately
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(faceReason = PeepThreatReason.MULTIPLE_FACES, wristFlickUnlocked = true)
            )
        )

        // Unauthorized tilt -> HIDDEN immediately
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(isUnauthorizedTilt = true, wristFlickUnlocked = true)
            )
        )

        // App paused / backgrounded -> HIDDEN immediately
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(isPausedOrBackgrounded = true)
            )
        )

        // Grip lost without wrist flick -> HIDDEN
        assertFalse(
            OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
                baseOwnerSignals.copy(gripMatched = false, wristFlickUnlocked = false)
            )
        )
    }

    @Test
    fun ownerGripGestureStore_persistsUpdatesAndClearsLocally() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = OwnerGripGestureStore(context)
        store.clearProfile()
        assertNull(store.loadProfile())

        store.saveProfile(OwnerGripProfile(pitchDeg = 48.5f, rollDeg = -4.2f, toleranceDeg = 18f))
        val loaded = store.loadProfile()
        assertNotNull(loaded)
        assertEquals(48.5f, loaded!!.pitchDeg, 0.01f)
        assertEquals(-4.2f, loaded.rollDeg, 0.01f)
        assertEquals(18f, loaded.toleranceDeg, 0.01f)

        store.updateTolerance(26f)
        assertEquals(26f, store.loadProfile()!!.toleranceDeg, 0.01f)

        store.clearProfile()
        assertFalse(store.hasProfile())
    }
}
