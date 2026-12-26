package com.arshfaris.xflox

import android.app.Activity
import android.content.Context
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.arshfaris.xflox.security.AntiHackSecurityManager
import com.arshfaris.xflox.security.BruteForceEvaluator
import com.arshfaris.xflox.security.BruteForceLockState
import com.arshfaris.xflox.security.DeviceFingerprintGenerator
import com.arshfaris.xflox.security.ScreenSecurityLock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AntiHackSecurityShieldTest {

    @Test
    fun bruteForceEvaluator_locksAfterFiveFailuresForThirtyMinutes_andResetsAfterExpiry() {
        var state = BruteForceLockState()
        val t0 = 1_000_000L

        repeat(4) { attempt ->
            val (next, lockedNow) = BruteForceEvaluator.recordFailure(state, t0 + attempt * 1000L)
            state = next
            assertFalse("Attempt ${attempt + 1} should not lock yet", lockedNow)
            assertFalse(BruteForceEvaluator.isLocked(state, t0 + attempt * 1000L))
        }

        val (lockedState, lockedOnFifth) = BruteForceEvaluator.recordFailure(state, t0 + 5_000L)
        assertTrue(lockedOnFifth)
        assertTrue(BruteForceEvaluator.isLocked(lockedState, t0 + 6_000L))
        assertEquals(
            BruteForceEvaluator.LOCKOUT_DURATION_MS - 1_000L,
            BruteForceEvaluator.remainingLockMs(lockedState, t0 + 6_000L)
        )
        assertEquals("30:00", BruteForceEvaluator.formatRemainingTime(BruteForceEvaluator.LOCKOUT_DURATION_MS))
        assertEquals("05:09", BruteForceEvaluator.formatRemainingTime((5 * 60 + 9) * 1_000L))

        // After 30 minutes elapse, lock expires and a new failure restarts streak at 1
        val afterExpiry = t0 + 5_000L + BruteForceEvaluator.LOCKOUT_DURATION_MS + 100L
        assertFalse(BruteForceEvaluator.isLocked(lockedState, afterExpiry))
        val (fresh, lockedAgain) = BruteForceEvaluator.recordFailure(lockedState, afterExpiry)
        assertFalse(lockedAgain)
        assertEquals(1, fresh.failedAttempts)
    }

    @Test
    fun deviceFingerprintAndEmailHash_areStableAndHideRawValues() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = DeviceFingerprintGenerator.currentDeviceInfo(context)
        val second = DeviceFingerprintGenerator.currentDeviceInfo(context)
        assertEquals(first.deviceId, second.deviceId)
        assertEquals(32, first.deviceId.length)
        assertTrue(DeviceFingerprintGenerator.shortFingerprintLabel(first.deviceId).startsWith("DEV-"))

        val email = "Noushad@Example.com"
        val hashA = DeviceFingerprintGenerator.hashIdentifier(email)
        val hashB = DeviceFingerprintGenerator.hashIdentifier("  noushad@example.com ")
        assertEquals(hashA, hashB)
        assertNotEquals(email.lowercase(), hashA)
        assertEquals("No***@Example.com", DeviceFingerprintGenerator.maskEmail(email))
    }

    @Test
    fun antiHackSecurityManager_persistsBruteForceLockoutLocallyAndClearsOnSuccess() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AntiHackSecurityManager(context)
        val key = "shield.test@example.com"
        manager.clearFailedAttempts(key)

        repeat(4) {
            val (_, locked) = manager.recordFailedAttempt(key, "Password")
            assertFalse(locked)
        }
        val (finalState, justLocked) = manager.recordFailedAttempt(key, "Password")
        assertTrue(justLocked)
        assertTrue(BruteForceEvaluator.isLocked(finalState, System.currentTimeMillis()))

        val reloaded = manager.getLockState(key)
        assertEquals(5, reloaded.failedAttempts)
        assertTrue(BruteForceEvaluator.isLocked(reloaded, System.currentTimeMillis()))

        manager.clearFailedAttempts(key)
        val cleared = manager.getLockState(key)
        assertEquals(0, cleared.failedAttempts)
        assertFalse(BruteForceEvaluator.isLocked(cleared, System.currentTimeMillis()))
    }

    @Test
    fun screenSecurityLock_referenceCountsFlagSecureAcrossOverlappingScreens() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val window = activity.window
        val flag = WindowManager.LayoutParams.FLAG_SECURE

        assertEquals(0, window.attributes.flags and flag)
        ScreenSecurityLock.acquire(window)
        assertEquals(1, ScreenSecurityLock.activeHoldCount(window))
        assertEquals(flag, window.attributes.flags and flag)

        // Second overlapping sensitive dialog acquires FLAG_SECURE
        ScreenSecurityLock.acquire(window)
        assertEquals(2, ScreenSecurityLock.activeHoldCount(window))

        // First screen disposes -> FLAG_SECURE MUST remain active
        ScreenSecurityLock.release(window)
        assertEquals(1, ScreenSecurityLock.activeHoldCount(window))
        assertEquals(flag, window.attributes.flags and flag)

        // Last screen disposes -> FLAG_SECURE cleanly released
        ScreenSecurityLock.release(window)
        assertEquals(0, ScreenSecurityLock.activeHoldCount(window))
        assertEquals(0, window.attributes.flags and flag)
    }
}
