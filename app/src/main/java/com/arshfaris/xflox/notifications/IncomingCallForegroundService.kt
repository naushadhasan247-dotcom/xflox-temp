package com.arshfaris.xflox.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground service (phoneCall type) that keeps incoming call ringtone, vibration,
 * partial WakeLock, and Full-Screen Intent notification alive when the device screen
 * is locked or the app is in the background.
 */
class IncomingCallForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var timeoutJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var currentCallId: String? = null
    private var currentCallerUid: String = ""
    private var currentCalleeUid: String = ""
    private var currentCallerName: String = ""
    private var currentIsVideo: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RINGING -> {
                stopCallAlert()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_INCOMING -> {
                val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
                if (callId.isBlank()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val callerUid = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_UID).orEmpty()
                val calleeUid = intent.getStringExtra(NotificationHelper.EXTRA_CALLEE_UID).orEmpty()
                val callerName = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_NAME).orEmpty()
                    .ifBlank { "X Flox Caller" }
                val callerPhoto = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_PHOTO).orEmpty()
                val isVideo = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_VIDEO, false)

                currentCallId = callId
                currentCallerUid = callerUid
                currentCalleeUid = calleeUid
                currentCallerName = callerName
                currentIsVideo = isVideo

                val notification = NotificationHelper.buildIncomingCallNotification(
                    context = this,
                    callId = callId,
                    callerUid = callerUid,
                    calleeUid = calleeUid,
                    callerName = callerName,
                    callerPhotoUrl = callerPhoto,
                    isVideo = isVideo
                )

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        startForeground(
                            NotificationHelper.NOTIFICATION_ID_INCOMING_CALL,
                            notification,
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                        )
                    } else {
                        startForeground(NotificationHelper.NOTIFICATION_ID_INCOMING_CALL, notification)
                    }
                } catch (_: Throwable) {
                    // Android 14+ may reject background FGS start; still show high-priority notification
                    NotificationHelper.showIncomingCallNotification(
                        this, callId, callerUid, calleeUid, callerName, callerPhoto, isVideo
                    )
                }

                acquireWakeLock()
                CallRingtoneManager.startRinging(this, callId, callerUid = callerUid)
                FlashAlertManager.startIncomingCallFlash(this)
                scheduleMissedTimeout(callId, callerUid, calleeUid, callerName, isVideo)
                return START_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun acquireWakeLock() {
        releaseWakeLock()
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            @Suppress("DEPRECATION")
            val flags = PowerManager.PARTIAL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP
            wakeLock = pm.newWakeLock(flags, "xflox:incoming_call_wake").apply {
                setReferenceCounted(false)
                acquire(CALL_RING_TIMEOUT_MS + 3_000L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        } catch (_: Throwable) {
        } finally {
            wakeLock = null
        }
    }

    private fun scheduleMissedTimeout(
        callId: String,
        callerUid: String,
        calleeUid: String,
        callerName: String,
        isVideo: Boolean
    ) {
        timeoutJob?.cancel()
        timeoutJob = serviceScope.launch {
            delay(CALL_RING_TIMEOUT_MS)
            if (currentCallId == callId) {
                markCallMissedIfStillRinging(callId, callerUid, calleeUid)
                NotificationHelper.showMissedCallNotification(
                    context = applicationContext,
                    callId = callId,
                    callerUid = callerUid,
                    callerName = callerName,
                    isVideo = isVideo
                )
                stopCallAlert()
                stopSelf()
            }
        }
    }

    private fun markCallMissedIfStillRinging(callId: String, callerUid: String, calleeUid: String) {
        try {
            if (Firebase.auth.currentUser == null || callerUid.isBlank() || calleeUid.isBlank()) return
            val db = AppConfig.firebaseDatabase(applicationContext)
            val updates = mapOf(
                "calls/$callId/status" to "missed",
                "userCalls/$callerUid/$callId/status" to "missed",
                "userCalls/$calleeUid/$callId/status" to "missed"
            )
            db.reference.updateChildren(updates)
        } catch (_: Throwable) {
        }
    }

    private fun stopCallAlert() {
        timeoutJob?.cancel()
        timeoutJob = null
        currentCallId = null
        CallRingtoneManager.stopRinging(this)
        FlashAlertManager.stopIncomingCallFlash(this)
        NotificationHelper.cancelCallNotifications(this)
        releaseWakeLock()
    }

    override fun onDestroy() {
        stopCallAlert()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_INCOMING = "com.arshfaris.xflox.service.START_INCOMING_CALL"
        const val ACTION_STOP_RINGING = "com.arshfaris.xflox.service.STOP_RINGING"
        private const val CALL_RING_TIMEOUT_MS = 45_000L

        fun startIncoming(
            context: Context,
            callId: String,
            callerUid: String,
            calleeUid: String,
            callerName: String,
            callerPhotoUrl: String,
            isVideo: Boolean
        ) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, IncomingCallForegroundService::class.java).apply {
                action = ACTION_START_INCOMING
                putExtra(NotificationHelper.EXTRA_CALL_ID, callId)
                putExtra(NotificationHelper.EXTRA_CALLER_UID, callerUid)
                putExtra(NotificationHelper.EXTRA_CALLEE_UID, calleeUid)
                putExtra(NotificationHelper.EXTRA_CALLER_NAME, callerName)
                putExtra(NotificationHelper.EXTRA_CALLER_PHOTO, callerPhotoUrl)
                putExtra(NotificationHelper.EXTRA_IS_VIDEO, isVideo)
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (_: Throwable) {
                // Fallback when Android restricts FGS launch from background
                CallRingtoneManager.startRinging(appCtx, callId, callerUid = callerUid)
                FlashAlertManager.startIncomingCallFlash(appCtx)
                NotificationHelper.showIncomingCallNotification(
                    appCtx, callId, callerUid, calleeUid, callerName, callerPhotoUrl, isVideo
                )
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            CallRingtoneManager.stopRinging(appCtx)
            FlashAlertManager.stopIncomingCallFlash(appCtx)
            NotificationHelper.cancelCallNotifications(appCtx)
            try {
                appCtx.stopService(Intent(appCtx, IncomingCallForegroundService::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
