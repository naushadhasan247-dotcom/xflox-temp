package com.arshfaris.xflox.security

import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

/**
 * Bound hardware/install device identity recorded under the owner's Security Shield.
 * Stores only a privacy-safe SHA-256 fingerprint (never raw ANDROID_ID).
 */
data class DeviceFingerprintInfo(
    val deviceId: String = "",
    val deviceName: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val registeredAtMs: Long = 0L,
    val lastActiveAtMs: Long = 0L,
    val isPrimary: Boolean = false
)

enum class AuditEventStatus {
    SUCCESS,
    BLOCKED,
    PENDING,
    APPROVED,
    DENIED,
    PANIC;

    companion object {
        fun fromString(raw: String?): AuditEventStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BLOCKED
    }
}

data class SecurityAuditEntry(
    val id: String = "",
    val eventType: String = "",
    val status: AuditEventStatus = AuditEventStatus.SUCCESS,
    val deviceId: String = "",
    val deviceName: String = "",
    val detail: String = "",
    val timestampMs: Long = 0L
)

enum class LoginApprovalStatus {
    PENDING,
    APPROVED,
    DENIED,
    EXPIRED;

    companion object {
        fun fromString(raw: String?): LoginApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

data class LoginApprovalRequest(
    val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val model: String = "",
    val androidVersion: String = "",
    val status: LoginApprovalStatus = LoginApprovalStatus.PENDING,
    val createdAtMs: Long = 0L,
    val resolvedAtMs: Long = 0L
)

data class BruteForceLockState(
    val failedAttempts: Int = 0,
    val lockedUntilMs: Long = 0L,
    val lastAttemptMs: Long = 0L
)

data class SecurityShieldState(
    val trustedDevices: List<DeviceFingerprintInfo> = emptyList(),
    val pendingApprovals: List<LoginApprovalRequest> = emptyList(),
    val auditLogs: List<SecurityAuditEntry> = emptyList(),
    val isAccountFrozen: Boolean = false,
    val frozenAtMs: Long = 0L,
    val sessionRevokedAfterMs: Long = 0L,
    val failedAttemptCount: Int = 0,
    val lockedUntilMs: Long = 0L
)

sealed interface DeviceLoginCheckResult {
    data class Allowed(val isPrimaryDevice: Boolean, val boundNow: Boolean) : DeviceLoginCheckResult
    data class ApprovalRequired(
        val requestId: String,
        val primaryDeviceName: String,
        val thisDevice: DeviceFingerprintInfo
    ) : DeviceLoginCheckResult
    data class Frozen(val message: String) : DeviceLoginCheckResult
}

/**
 * Pure-Kotlin brute-force protection engine:
 * Locks authentication attempts for 30 minutes after 5 consecutive failures.
 */
object BruteForceEvaluator {
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 30L * 60L * 1_000L

    fun isLocked(state: BruteForceLockState, nowMs: Long): Boolean =
        state.lockedUntilMs > nowMs

    fun remainingLockMs(state: BruteForceLockState, nowMs: Long): Long =
        (state.lockedUntilMs - nowMs).coerceAtLeast(0L)

    fun recordFailure(
        current: BruteForceLockState,
        nowMs: Long
    ): Pair<BruteForceLockState, Boolean> {
        // If previous lockout expired, start a fresh streak from 1
        val baseFailures = if (current.lockedUntilMs in 1..nowMs) 0 else current.failedAttempts
        val nextFailures = baseFailures + 1
        return if (nextFailures >= MAX_FAILED_ATTEMPTS) {
            BruteForceLockState(
                failedAttempts = nextFailures,
                lockedUntilMs = nowMs + LOCKOUT_DURATION_MS,
                lastAttemptMs = nowMs
            ) to true
        } else {
            BruteForceLockState(
                failedAttempts = nextFailures,
                lockedUntilMs = 0L,
                lastAttemptMs = nowMs
            ) to false
        }
    }

    fun mergeStates(local: BruteForceLockState, remote: BruteForceLockState): BruteForceLockState {
        return BruteForceLockState(
            failedAttempts = maxOf(local.failedAttempts, remote.failedAttempts),
            lockedUntilMs = maxOf(local.lockedUntilMs, remote.lockedUntilMs),
            lastAttemptMs = maxOf(local.lastAttemptMs, remote.lastAttemptMs)
        )
    }

    fun formatRemainingTime(remainingMs: Long): String {
        val totalSeconds = ((remainingMs + 999L) / 1_000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Generates stable privacy-safe SHA-256 device fingerprints and identifier hashes.
 */
object DeviceFingerprintGenerator {
    private const val PREFS_NAME = "xflox_security_shield"
    private const val KEY_DEVICE_SALT = "device_install_salt"

    fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { b -> String.format(Locale.US, "%02x", b) }
    }

    fun hashIdentifier(emailOrKey: String): String {
        val normalized = emailOrKey.trim().lowercase(Locale.US)
        return sha256Hex("xflox_lock:$normalized").take(40)
    }

    fun maskEmail(email: String): String {
        val trimmed = email.trim()
        val at = trimmed.indexOf('@')
        if (at <= 1) return "***"
        val prefix = trimmed.take(2)
        val domain = trimmed.substring(at)
        return "$prefix***$domain"
    }

    fun shortFingerprintLabel(deviceId: String): String {
        val clean = deviceId.trim().uppercase(Locale.US)
        return if (clean.length >= 10) "DEV-${clean.take(4)}-${clean.takeLast(4)}" else "DEV-$clean"
    }

    fun currentDeviceInfo(context: Context, nowMs: Long = System.currentTimeMillis()): DeviceFingerprintInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_DEVICE_SALT, null)?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(KEY_DEVICE_SALT, it).apply()
            }
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()

        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim().ifBlank { "Android Device" }
        val board = Build.BOARD.orEmpty().trim()
        val release = Build.VERSION.RELEASE.orEmpty().trim().ifBlank { Build.VERSION.SDK_INT.toString() }

        val rawComposite = "$androidId|$manufacturer|$model|$board|$salt"
        val fingerprint = sha256Hex(rawComposite).take(32)
        val prettyName = if (manufacturer.isNotBlank() && !model.startsWith(manufacturer, ignoreCase = true)) {
            "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
        } else {
            model
        }
        return DeviceFingerprintInfo(
            deviceId = fingerprint,
            deviceName = prettyName,
            model = model,
            androidVersion = "Android $release",
            registeredAtMs = nowMs,
            lastActiveAtMs = nowMs,
            isPrimary = false
        )
    }
}
