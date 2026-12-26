package com.arshfaris.xflox.security

import android.content.Context
import android.util.Log
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.data.SupabaseAuthService
import com.arshfaris.xflox.data.SupabaseSession
import com.arshfaris.xflox.data.SupabaseSessionStore
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Bank-grade Anti-Hack Security Shield coordinator backed by Firebase RTDB + encrypted local prefs:
 * 1. Trusted Device Binding & New Device Login Approval
 * 2. Brute-Force Auto-Lockdown (5 consecutive failures -> 30-minute lock)
 * 3. Real-time Security Audit Log & Panic Lock Account (remote logout all devices + freeze)
 */
class AntiHackSecurityManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val localPrefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val database: FirebaseDatabase? by lazy {
        if (isRobolectricTestRuntime()) null
        else runCatching { AppConfig.firebaseDatabase(appContext) }.getOrNull()
    }

    companion object {
        private const val TAG = "AntiHackShield"
        private const val PREFS_NAME = "xflox_anti_hack_shield"
        private const val NODE_LOCKOUTS = "securityLockouts"
        private const val NODE_SHIELD = "securityShield"
        private const val NODE_NOTIFICATIONS = "notifications"
        private const val APPROVAL_TTL_MS = 10L * 60L * 1_000L
        private const val MAX_AUDIT_LOGS = 50
        private const val KEY_SESSION_LOGIN_AT_PREFIX = "session_login_at_"
        const val ACCOUNT_FROZEN_MESSAGE =
            "This account is frozen by Panic Lock. Verify your identity or contact support to restore access."
    }

    fun getCurrentDeviceInfo(): DeviceFingerprintInfo =
        DeviceFingerprintGenerator.currentDeviceInfo(appContext)

    fun recordSessionLoginTimestamp(userId: String, timestampMs: Long = System.currentTimeMillis()) {
        if (userId.isBlank()) return
        localPrefs.edit().putLong(KEY_SESSION_LOGIN_AT_PREFIX + userId, timestampMs).apply()
    }

    fun getSessionLoginTimestamp(userId: String): Long {
        if (userId.isBlank()) return 0L
        return localPrefs.getLong(KEY_SESSION_LOGIN_AT_PREFIX + userId, 0L)
    }

    // -------------------------------------------------------------------------
    // 1. Brute-Force Auto-Lockdown (Password & OTP)
    // -------------------------------------------------------------------------

    private fun readLocalLockState(emailHash: String): BruteForceLockState {
        return BruteForceLockState(
            failedAttempts = localPrefs.getInt("fail_$emailHash", 0),
            lockedUntilMs = localPrefs.getLong("lock_until_$emailHash", 0L),
            lastAttemptMs = localPrefs.getLong("last_fail_$emailHash", 0L)
        )
    }

    private fun writeLocalLockState(emailHash: String, state: BruteForceLockState) {
        localPrefs.edit()
            .putInt("fail_$emailHash", state.failedAttempts)
            .putLong("lock_until_$emailHash", state.lockedUntilMs)
            .putLong("last_fail_$emailHash", state.lastAttemptMs)
            .apply()
    }

    suspend fun getLockState(emailOrKey: String): BruteForceLockState = withContext(Dispatchers.IO) {
        val emailHash = DeviceFingerprintGenerator.hashIdentifier(emailOrKey)
        val local = readLocalLockState(emailHash)
        val remote = runCatching {
            withTimeoutOrNull(2_500L) {
                val snap = database?.getReference(NODE_LOCKOUTS)?.child(emailHash)?.get()?.await()
                if (snap != null && snap.exists()) {
                    BruteForceLockState(
                        failedAttempts = snap.child("failedAttempts").getValue(Int::class.java) ?: 0,
                        lockedUntilMs = snap.child("lockedUntilMs").getValue(Long::class.java) ?: 0L,
                        lastAttemptMs = snap.child("lastAttemptMs").getValue(Long::class.java) ?: 0L
                    )
                } else null
            }
        }.getOrNull()

        val merged = if (remote != null) BruteForceEvaluator.mergeStates(local, remote) else local
        writeLocalLockState(emailHash, merged)
        merged
    }

    suspend fun recordFailedAttempt(
        emailOrKey: String,
        attemptType: String,
        userId: String = ""
    ): Pair<BruteForceLockState, Boolean> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val emailHash = DeviceFingerprintGenerator.hashIdentifier(emailOrKey)
        val current = getLockState(emailOrKey)
        val (next, justLocked) = BruteForceEvaluator.recordFailure(current, now)
        writeLocalLockState(emailHash, next)

        val device = getCurrentDeviceInfo()
        runCatching {
            withTimeoutOrNull(2_500L) {
                database?.getReference(NODE_LOCKOUTS)?.child(emailHash)?.setValue(
                    mapOf(
                        "failedAttempts" to next.failedAttempts,
                        "lockedUntilMs" to next.lockedUntilMs,
                        "lastAttemptMs" to now,
                        "lastDeviceName" to device.deviceName,
                        "lastAttemptType" to attemptType
                    )
                )?.await()
            }
        }.onFailure { err ->
            Log.w(TAG, "Lockout remote sync notice: ${err.message}")
        }

        if (userId.isNotBlank()) {
            logAuditEvent(
                userId = userId,
                eventType = if (justLocked) "Brute-Force Auto-Lockdown (30m)" else "Failed $attemptType",
                status = AuditEventStatus.BLOCKED,
                device = device,
                detail = if (justLocked) {
                    "5 consecutive failed $attemptType attempts. Login locked for 30 minutes."
                } else {
                    "Attempt ${next.failedAttempts}/${BruteForceEvaluator.MAX_FAILED_ATTEMPTS} failed."
                }
            )
            if (justLocked) {
                pushInAppSecurityNotification(
                    userId = userId,
                    title = "Security Alert: Account Locked (30 min)",
                    body = "5 consecutive failed $attemptType attempts from ${device.deviceName}."
                )
            }
        }
        next to justLocked
    }

    suspend fun clearFailedAttempts(emailOrKey: String) = withContext(Dispatchers.IO) {
        val emailHash = DeviceFingerprintGenerator.hashIdentifier(emailOrKey)
        writeLocalLockState(emailHash, BruteForceLockState())
        runCatching {
            withTimeoutOrNull(2_500L) {
                database?.getReference(NODE_LOCKOUTS)?.child(emailHash)?.removeValue()?.await()
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Trusted Device Binding & New Device Login Approval
    // -------------------------------------------------------------------------

    suspend fun evaluateDeviceLogin(
        session: SupabaseSession
    ): DeviceLoginCheckResult = withContext(Dispatchers.IO) {
        val userId = session.userId.trim()
        val device = getCurrentDeviceInfo()
        val now = System.currentTimeMillis()
        if (userId.isBlank()) {
            return@withContext DeviceLoginCheckResult.Allowed(isPrimaryDevice = true, boundNow = false)
        }

        val db = database ?: run {
            recordSessionLoginTimestamp(userId, now)
            return@withContext DeviceLoginCheckResult.Allowed(isPrimaryDevice = true, boundNow = false)
        }

        return@withContext try {
            val shieldRef = db.getReference(NODE_SHIELD).child(userId)
            val snap = shieldRef.get().await()

            val isFrozen = snap.child("isAccountFrozen").getValue(Boolean::class.java) ?: false
            if (isFrozen) {
                logAuditEvent(
                    userId = userId,
                    eventType = "Frozen Account Login Blocked",
                    status = AuditEventStatus.BLOCKED,
                    device = device,
                    detail = "Blocked sign-in attempt while account is in Panic Lock freeze."
                )
                return@withContext DeviceLoginCheckResult.Frozen(ACCOUNT_FROZEN_MESSAGE)
            }

            val trustedDevices = parseTrustedDevices(snap.child("trustedDevices"))
            val matching = trustedDevices.firstOrNull { it.deviceId == device.deviceId }

            if (trustedDevices.isEmpty()) {
                // First login ever: bind this device as the Primary Trusted Device
                val primary = device.copy(
                    registeredAtMs = now,
                    lastActiveAtMs = now,
                    isPrimary = true
                )
                shieldRef.child("trustedDevices").child(primary.deviceId)
                    .setValue(deviceToMap(primary)).await()
                recordSessionLoginTimestamp(userId, now)
                logAuditEvent(
                    userId = userId,
                    eventType = "Primary Trusted Device Bound",
                    status = AuditEventStatus.SUCCESS,
                    device = primary,
                    detail = "Registered as primary owner device (${DeviceFingerprintGenerator.shortFingerprintLabel(primary.deviceId)})."
                )
                DeviceLoginCheckResult.Allowed(isPrimaryDevice = true, boundNow = true)
            } else if (matching != null) {
                shieldRef.child("trustedDevices").child(matching.deviceId)
                    .child("lastActiveAtMs").setValue(now).await()
                recordSessionLoginTimestamp(userId, now)
                logAuditEvent(
                    userId = userId,
                    eventType = "Trusted Device Login",
                    status = AuditEventStatus.SUCCESS,
                    device = device,
                    detail = "Signed in from recognized ${if (matching.isPrimary) "primary" else "trusted"} device."
                )
                DeviceLoginCheckResult.Allowed(isPrimaryDevice = matching.isPrimary, boundNow = false)
            } else {
                // Unrecognized device -> hold session & send immediate approval alert
                val requestId = UUID.randomUUID().toString()
                val primaryDevice = trustedDevices.firstOrNull { it.isPrimary } ?: trustedDevices.first()
                val request = LoginApprovalRequest(
                    id = requestId,
                    userId = userId,
                    deviceId = device.deviceId,
                    deviceName = device.deviceName,
                    model = device.model,
                    androidVersion = device.androidVersion,
                    status = LoginApprovalStatus.PENDING,
                    createdAtMs = now,
                    resolvedAtMs = 0L
                )
                shieldRef.child("pendingApprovals").child(requestId)
                    .setValue(approvalToMap(request)).await()

                logAuditEvent(
                    userId = userId,
                    eventType = "New Device Login Held",
                    status = AuditEventStatus.PENDING,
                    device = device,
                    detail = "Awaiting approval from ${primaryDevice.deviceName} (${DeviceFingerprintGenerator.shortFingerprintLabel(device.deviceId)})."
                )
                pushInAppSecurityNotification(
                    userId = userId,
                    title = "New Device Login Approval Required",
                    body = "${device.deviceName} (${device.androidVersion}) tried to sign in. Open Security Shield to approve or block."
                )
                DeviceLoginCheckResult.ApprovalRequired(
                    requestId = requestId,
                    primaryDeviceName = primaryDevice.deviceName,
                    thisDevice = device
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Device evaluation fallback notice: ${e.message}")
            recordSessionLoginTimestamp(userId, now)
            DeviceLoginCheckResult.Allowed(isPrimaryDevice = true, boundNow = false)
        }
    }

    fun observeApprovalDecision(
        userId: String,
        requestId: String
    ): Flow<LoginApprovalRequest?> = callbackFlow {
        val db = database
        if (db == null || userId.isBlank() || requestId.isBlank()) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val ref = db.getReference(NODE_SHIELD)
            .child(userId)
            .child("pendingApprovals")
            .child(requestId)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(if (snapshot.exists()) parseSingleApproval(snapshot) else null)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(null)
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun cancelApprovalRequest(userId: String, requestId: String) = withContext(Dispatchers.IO) {
        runCatching {
            database?.getReference(NODE_SHIELD)
                ?.child(userId)
                ?.child("pendingApprovals")
                ?.child(requestId)
                ?.child("status")
                ?.setValue(LoginApprovalStatus.DENIED.name)
                ?.await()
        }
    }

    suspend fun approveDeviceLogin(userId: String, request: LoginApprovalRequest): Result<Unit> =
        withContext(Dispatchers.IO) {
            val db = database ?: return@withContext Result.failure(IllegalStateException("Security service unavailable"))
            val now = System.currentTimeMillis()
            try {
                val shieldRef = db.getReference(NODE_SHIELD).child(userId)
                val boundDevice = DeviceFingerprintInfo(
                    deviceId = request.deviceId,
                    deviceName = request.deviceName,
                    model = request.model,
                    androidVersion = request.androidVersion,
                    registeredAtMs = now,
                    lastActiveAtMs = now,
                    isPrimary = false
                )
                shieldRef.child("trustedDevices").child(request.deviceId)
                    .setValue(deviceToMap(boundDevice)).await()
                shieldRef.child("pendingApprovals").child(request.id).updateChildren(
                    mapOf(
                        "status" to LoginApprovalStatus.APPROVED.name,
                        "resolvedAtMs" to now
                    )
                ).await()
                logAuditEvent(
                    userId = userId,
                    eventType = "New Device Approved",
                    status = AuditEventStatus.APPROVED,
                    device = boundDevice,
                    detail = "Owner approved login from ${request.deviceName}."
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun denyDeviceLogin(userId: String, request: LoginApprovalRequest): Result<Unit> =
        withContext(Dispatchers.IO) {
            val db = database ?: return@withContext Result.failure(IllegalStateException("Security service unavailable"))
            val now = System.currentTimeMillis()
            try {
                db.getReference(NODE_SHIELD).child(userId)
                    .child("pendingApprovals").child(request.id).updateChildren(
                        mapOf(
                            "status" to LoginApprovalStatus.DENIED.name,
                            "resolvedAtMs" to now
                        )
                    ).await()
                logAuditEvent(
                    userId = userId,
                    eventType = "New Device Blocked",
                    status = AuditEventStatus.DENIED,
                    device = DeviceFingerprintInfo(deviceId = request.deviceId, deviceName = request.deviceName),
                    detail = "Owner denied unrecognized login from ${request.deviceName}."
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun removeTrustedDevice(userId: String, deviceId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val db = database ?: return@withContext Result.failure(IllegalStateException("Security service unavailable"))
            try {
                val now = System.currentTimeMillis()
                db.getReference(NODE_SHIELD).child(userId)
                    .child("trustedDevices").child(deviceId).removeValue().await()
                logAuditEvent(
                    userId = userId,
                    eventType = "Trusted Device Removed",
                    status = AuditEventStatus.BLOCKED,
                    device = DeviceFingerprintInfo(deviceId = deviceId, deviceName = DeviceFingerprintGenerator.shortFingerprintLabel(deviceId)),
                    detail = "Revoked trusted access at $now."
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // -------------------------------------------------------------------------
    // 3. Real-Time Security Shield Observer & Panic Lock Account
    // -------------------------------------------------------------------------

    fun observeSecurityShield(userId: String): Flow<SecurityShieldState> = callbackFlow {
        val db = database
        if (db == null || userId.isBlank()) {
            trySend(SecurityShieldState())
            awaitClose { }
            return@callbackFlow
        }
        val ref = db.getReference(NODE_SHIELD).child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val now = System.currentTimeMillis()
                val devices = parseTrustedDevices(snapshot.child("trustedDevices"))
                val approvals = parsePendingApprovals(snapshot.child("pendingApprovals"), now)
                val logs = parseAuditLogs(snapshot.child("auditLogs"))
                val isFrozen = snapshot.child("isAccountFrozen").getValue(Boolean::class.java) ?: false
                val frozenAt = snapshot.child("frozenAtMs").getValue(Long::class.java) ?: 0L
                val revokedAfter = snapshot.child("sessionRevokedAfterMs").getValue(Long::class.java) ?: 0L

                trySend(
                    SecurityShieldState(
                        trustedDevices = devices,
                        pendingApprovals = approvals,
                        auditLogs = logs,
                        isAccountFrozen = isFrozen,
                        frozenAtMs = frozenAt,
                        sessionRevokedAfterMs = revokedAfter
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(SecurityShieldState())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun triggerPanicLockdown(
        userId: String,
        accessToken: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val device = getCurrentDeviceInfo()
        try {
            val db = database
            if (db != null && userId.isNotBlank()) {
                val shieldRef = db.getReference(NODE_SHIELD).child(userId)
                shieldRef.updateChildren(
                    mapOf(
                        "isAccountFrozen" to true,
                        "frozenAtMs" to now,
                        "sessionRevokedAfterMs" to now
                    )
                ).await()
                logAuditEvent(
                    userId = userId,
                    eventType = "PANIC LOCKDOWN ACTIVATED",
                    status = AuditEventStatus.PANIC,
                    device = device,
                    detail = "All devices signed out and account frozen immediately."
                )
                pushInAppSecurityNotification(
                    userId = userId,
                    title = "PANIC LOCK: Account Frozen",
                    body = "Emergency lockdown triggered from ${device.deviceName}. All active sessions revoked."
                )
            }
            if (accessToken.isNotBlank()) {
                runCatching { SupabaseAuthService().signOut(accessToken) }
            }
            runCatching { SupabaseSessionStore(appContext).clearSession() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logAuditEvent(
        userId: String,
        eventType: String,
        status: AuditEventStatus,
        device: DeviceFingerprintInfo = getCurrentDeviceInfo(),
        detail: String
    ) = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext
        val now = System.currentTimeMillis()
        val id = "${now}_${UUID.randomUUID().toString().take(8)}"
        runCatching {
            database?.getReference(NODE_SHIELD)?.child(userId)
                ?.child("auditLogs")?.child(id)
                ?.setValue(
                    mapOf(
                        "id" to id,
                        "eventType" to eventType,
                        "status" to status.name,
                        "deviceId" to device.deviceId,
                        "deviceName" to device.deviceName,
                        "detail" to detail,
                        "timestampMs" to now
                    )
                )?.await()
        }.onFailure { err ->
            Log.w(TAG, "Audit log notice: ${err.message}")
        }
    }

    private suspend fun pushInAppSecurityNotification(
        userId: String,
        title: String,
        body: String
    ) {
        runCatching {
            val id = UUID.randomUUID().toString()
            database?.getReference(NODE_NOTIFICATIONS)
                ?.child(userId)
                ?.child(id)
                ?.setValue(
                    mapOf(
                        "id" to id,
                        "type" to "security_alert",
                        "title" to title,
                        "body" to body,
                        "fromUid" to "xflox_security_shield",
                        "timestamp" to System.currentTimeMillis(),
                        "read" to false
                    )
                )?.await()
        }
    }

    private fun deviceToMap(d: DeviceFingerprintInfo): Map<String, Any> = mapOf(
        "deviceId" to d.deviceId,
        "deviceName" to d.deviceName,
        "model" to d.model,
        "androidVersion" to d.androidVersion,
        "registeredAtMs" to d.registeredAtMs,
        "lastActiveAtMs" to d.lastActiveAtMs,
        "isPrimary" to d.isPrimary
    )

    private fun approvalToMap(r: LoginApprovalRequest): Map<String, Any> = mapOf(
        "id" to r.id,
        "userId" to r.userId,
        "deviceId" to r.deviceId,
        "deviceName" to r.deviceName,
        "model" to r.model,
        "androidVersion" to r.androidVersion,
        "status" to r.status.name,
        "createdAtMs" to r.createdAtMs,
        "resolvedAtMs" to r.resolvedAtMs
    )

    private fun parseTrustedDevices(snap: DataSnapshot): List<DeviceFingerprintInfo> {
        return buildList {
            for (child in snap.children) {
                val id = child.child("deviceId").getValue(String::class.java) ?: child.key.orEmpty()
                if (id.isBlank()) continue
                add(
                    DeviceFingerprintInfo(
                        deviceId = id,
                        deviceName = child.child("deviceName").getValue(String::class.java) ?: "Android Device",
                        model = child.child("model").getValue(String::class.java).orEmpty(),
                        androidVersion = child.child("androidVersion").getValue(String::class.java).orEmpty(),
                        registeredAtMs = child.child("registeredAtMs").getValue(Long::class.java) ?: 0L,
                        lastActiveAtMs = child.child("lastActiveAtMs").getValue(Long::class.java) ?: 0L,
                        isPrimary = child.child("isPrimary").getValue(Boolean::class.java) ?: false
                    )
                )
            }
        }.sortedWith(compareByDescending<DeviceFingerprintInfo> { it.isPrimary }.thenByDescending { it.lastActiveAtMs })
    }

    private fun parseSingleApproval(child: DataSnapshot): LoginApprovalRequest? {
        val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
        if (id.isBlank()) return null
        return LoginApprovalRequest(
            id = id,
            userId = child.child("userId").getValue(String::class.java).orEmpty(),
            deviceId = child.child("deviceId").getValue(String::class.java).orEmpty(),
            deviceName = child.child("deviceName").getValue(String::class.java) ?: "Unknown Device",
            model = child.child("model").getValue(String::class.java).orEmpty(),
            androidVersion = child.child("androidVersion").getValue(String::class.java).orEmpty(),
            status = LoginApprovalStatus.fromString(child.child("status").getValue(String::class.java)),
            createdAtMs = child.child("createdAtMs").getValue(Long::class.java) ?: 0L,
            resolvedAtMs = child.child("resolvedAtMs").getValue(Long::class.java) ?: 0L
        )
    }

    private fun parsePendingApprovals(snap: DataSnapshot, nowMs: Long): List<LoginApprovalRequest> {
        return buildList {
            for (child in snap.children) {
                val req = parseSingleApproval(child) ?: continue
                if (req.status == LoginApprovalStatus.PENDING && (nowMs - req.createdAtMs) <= APPROVAL_TTL_MS) {
                    add(req)
                }
            }
        }.sortedByDescending { it.createdAtMs }
    }

    private fun parseAuditLogs(snap: DataSnapshot): List<SecurityAuditEntry> {
        return buildList {
            for (child in snap.children) {
                val id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty()
                if (id.isBlank()) continue
                add(
                    SecurityAuditEntry(
                        id = id,
                        eventType = child.child("eventType").getValue(String::class.java) ?: "Security Event",
                        status = AuditEventStatus.fromString(child.child("status").getValue(String::class.java)),
                        deviceId = child.child("deviceId").getValue(String::class.java).orEmpty(),
                        deviceName = child.child("deviceName").getValue(String::class.java).orEmpty(),
                        detail = child.child("detail").getValue(String::class.java).orEmpty(),
                        timestampMs = child.child("timestampMs").getValue(Long::class.java) ?: 0L
                    )
                )
            }
        }.sortedByDescending { it.timestampMs }.take(MAX_AUDIT_LOGS)
    }
}
