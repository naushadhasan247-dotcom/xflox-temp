package com.arshfaris.xflox.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.database.FirebaseDatabase

/**
 * Handles Decline action tapped directly from the incoming call notification shade
 * or lock screen without forcing the app UI to open.
 */
class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != NotificationHelper.ACTION_DECLINE_CALL) return

        val callId = intent.getStringExtra(NotificationHelper.EXTRA_CALL_ID).orEmpty()
        val callerUid = intent.getStringExtra(NotificationHelper.EXTRA_CALLER_UID).orEmpty()
        val calleeUid = intent.getStringExtra(NotificationHelper.EXTRA_CALLEE_UID).orEmpty()

        IncomingCallForegroundService.stop(context)

        if (callId.isNotBlank() && callerUid.isNotBlank() && calleeUid.isNotBlank()) {
            try {
                if (Firebase.auth.currentUser != null) {
                    val db = AppConfig.firebaseDatabase(context.applicationContext)
                    db.reference.updateChildren(
                        mapOf(
                            "calls/$callId/status" to "declined",
                            "userCalls/$callerUid/$callId/status" to "declined",
                            "userCalls/$calleeUid/$callId/status" to "declined"
                        )
                    )
                }
            } catch (_: Throwable) {
            }
        }
    }
}
