package com.arshfaris.xflox.notifications

import com.arshfaris.xflox.config.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles high-priority FCM data payloads for incoming calls, instant messages,
 * and missed call alerts even when the app is backgrounded or swiped away.
 */
class XfloxFirebaseMessagingService : FirebaseMessagingService() {

    @Deprecated("Overrides legacy FCM registration token callback for backend fcmToken compatibility")
    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        try {
            applicationContext.getSharedPreferences("xflox_fcm_sync", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("pending_fcm_token", token)
                .apply()
        } catch (_: Throwable) {
        }
        try {
            val uid = Firebase.auth.currentUser?.uid
            if (!uid.isNullOrBlank()) {
                val db = AppConfig.firebaseDatabase(applicationContext)
                db.getReference("users").child(uid).updateChildren(
                    mapOf(
                        "fcmToken" to token,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
            }
        } catch (_: Throwable) {
        }
        try {
            val session = kotlinx.coroutines.runBlocking {
                com.arshfaris.xflox.data.SupabaseSessionStore(applicationContext).loadSession()
            }
            if (session != null && AppConfig.isSupabaseConfigured() && session.userId.isNotBlank()) {
                val baseUrl = AppConfig.SUPABASE_URL.trimEnd('/')
                val encUid = java.net.URLEncoder.encode(session.userId, "UTF-8")
                val url = "$baseUrl/rest/v1/profiles?id=eq.$encUid"
                val json = org.json.JSONObject()
                    .put("fcm_token", token)
                    .put("updated_at", System.currentTimeMillis())
                    .toString()
                val mediaType = okhttp3.MediaType.Companion.run { "application/json".toMediaType() }
                val body = okhttp3.RequestBody.Companion.run { json.toRequestBody(mediaType) }
                val req = okhttp3.Request.Builder()
                    .url(url)
                    .addHeader("apikey", AppConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer ${session.accessToken.ifBlank { AppConfig.SUPABASE_ANON_KEY }}")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "return=minimal")
                    .patch(body)
                    .build()
                okhttp3.OkHttpClient().newCall(req).execute().close()
            }
        } catch (_: Throwable) {
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        when (data["type"]?.lowercase()) {
            "call" -> {
                val callId = data["callId"].orEmpty()
                if (callId.isBlank()) return
                val callerUid = data["callerUid"].orEmpty()
                val calleeUid = data["calleeUid"].orEmpty()
                val callerName = data["callerName"].orEmpty().ifBlank { "X Flox Caller" }
                val callerPhoto = data["callerPhotoUrl"].orEmpty()
                val isVideo = data["isVideo"]?.equals("true", ignoreCase = true) == true
                IncomingCallForegroundService.startIncoming(
                    context = applicationContext,
                    callId = callId,
                    callerUid = callerUid,
                    calleeUid = calleeUid,
                    callerName = callerName,
                    callerPhotoUrl = callerPhoto,
                    isVideo = isVideo
                )
            }
            "message" -> {
                val peerUid = data["senderUid"].orEmpty()
                val senderName = data["senderName"].orEmpty()
                    .ifBlank { message.notification?.title.orEmpty() }
                    .ifBlank { "X Flox" }
                val text = data["text"].orEmpty()
                    .ifBlank { message.notification?.body.orEmpty() }
                NotificationHelper.showMessageNotification(
                    context = applicationContext,
                    peerUid = peerUid,
                    senderName = senderName,
                    messageText = text
                )
                CallRingtoneManager.playMessageChime(applicationContext)
                FlashAlertManager.triggerMessageFlashBurst(applicationContext)
            }
            "missed_call" -> {
                val callId = data["callId"].orEmpty().ifBlank { System.currentTimeMillis().toString() }
                val callerUid = data["callerUid"].orEmpty()
                val callerName = data["callerName"].orEmpty().ifBlank { "X Flox" }
                val isVideo = data["isVideo"]?.equals("true", ignoreCase = true) == true
                IncomingCallForegroundService.stop(applicationContext)
                NotificationHelper.showMissedCallNotification(
                    context = applicationContext,
                    callId = callId,
                    callerUid = callerUid,
                    callerName = callerName,
                    isVideo = isVideo
                )
            }
            else -> {
                val title = message.notification?.title ?: data["title"] ?: return
                val body = message.notification?.body ?: data["body"].orEmpty()
                NotificationHelper.showMessageNotification(
                    context = applicationContext,
                    peerUid = data["senderUid"].orEmpty(),
                    senderName = title,
                    messageText = body
                )
                CallRingtoneManager.playMessageChime(applicationContext)
                FlashAlertManager.triggerMessageFlashBurst(applicationContext)
            }
        }
    }
}
