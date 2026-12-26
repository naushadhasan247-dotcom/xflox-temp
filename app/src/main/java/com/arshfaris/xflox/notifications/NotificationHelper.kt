package com.arshfaris.xflox.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import com.arshfaris.xflox.MainActivity
import com.arshfaris.xflox.R

/**
 * Centralized notification channel & CallStyle/Full-Screen Intent notification builder.
 */
object NotificationHelper {

    const val CHANNEL_INCOMING_CALLS = "xflox_incoming_calls"
    const val CHANNEL_ONGOING_CALLS = "xflox_ongoing_calls"
    const val CHANNEL_MESSAGES = "xflox_messages_v2"
    const val CHANNEL_MISSED_CALLS = "xflox_missed_calls"
    const val CHANNEL_SOCIAL = "xflox_social_alerts"

    const val NOTIFICATION_ID_INCOMING_CALL = 7101
    const val NOTIFICATION_ID_ONGOING_CALL = 7102

    const val EXTRA_CALL_ACTION = "xflox_call_action"
    const val EXTRA_CALL_ID = "xflox_call_id"
    const val EXTRA_CALLER_UID = "xflox_caller_uid"
    const val EXTRA_CALLEE_UID = "xflox_callee_uid"
    const val EXTRA_CALLER_NAME = "xflox_caller_name"
    const val EXTRA_CALLER_PHOTO = "xflox_caller_photo"
    const val EXTRA_IS_VIDEO = "xflox_is_video"
    const val EXTRA_OPEN_CHAT_PEER_UID = "xflox_open_chat_peer_uid"
    const val EXTRA_OPEN_PROFILE_UID = "xflox_open_profile_uid"
    const val EXTRA_FROM_NOTIFICATION = "xflox_from_notification"

    const val ACTION_ANSWER_CALL = "com.arshfaris.xflox.action.ANSWER_CALL"
    const val ACTION_DECLINE_CALL = "com.arshfaris.xflox.action.DECLINE_CALL"
    const val ACTION_SHOW_INCOMING_CALL = "com.arshfaris.xflox.action.SHOW_INCOMING_CALL"

    fun isOwnerNotificationPrivacyActive(context: Context): Boolean {
        val syncPrefs = context.getSharedPreferences(
            com.arshfaris.xflox.data.UserPreferencesStore.PRIVACY_SYNC_PREFS,
            Context.MODE_PRIVATE
        )
        return syncPrefs.getBoolean(
            com.arshfaris.xflox.data.UserPreferencesStore.KEY_OWNER_HIDE_NOTIFICATIONS,
            false
        )
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringtoneAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val messageSoundUri = android.net.Uri.parse("android.resource://${context.packageName}/${R.raw.tiktok_chime}")
        val messageAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val incomingCallChannel = NotificationChannel(
            CHANNEL_INCOMING_CALLS,
            "Incoming Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen ringing alerts for incoming voice and video calls"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 650L, 450L, 650L)
            setSound(ringtoneUri, ringtoneAttr)
            setBypassDnd(true)
        }

        val ongoingCallChannel = NotificationChannel(
            CHANNEL_ONGOING_CALLS,
            "Ongoing Calls",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active X Flox voice and video calls"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }

        val messagesChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant sound alerts for new chat messages"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 80L, 90L, 80L)
            setSound(messageSoundUri, messageAttr)
        }

        val missedCallsChannel = NotificationChannel(
            CHANNEL_MISSED_CALLS,
            "Missed Calls",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Missed voice and video call alerts"
            enableVibration(true)
        }

        val socialChannel = NotificationChannel(
            CHANNEL_SOCIAL,
            "Followers & Activity",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Real-time alerts when someone follows you or follows back"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 90L, 60L, 90L)
            setSound(messageSoundUri, messageAttr)
        }

        manager.createNotificationChannels(
            listOf(
                incomingCallChannel,
                ongoingCallChannel,
                messagesChannel,
                missedCallsChannel,
                socialChannel
            )
        )
    }

    fun buildIncomingCallNotification(
        context: Context,
        callId: String,
        callerUid: String,
        calleeUid: String,
        callerName: String,
        callerPhotoUrl: String,
        isVideo: Boolean
    ): Notification {
        ensureChannels(context)
        val safeName = callerName.ifBlank { "X Flox Caller" }

        val fullScreenIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ACTION, ACTION_SHOW_INCOMING_CALL)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_UID, callerUid)
            putExtra(EXTRA_CALLEE_UID, calleeUid)
            putExtra(EXTRA_CALLER_NAME, safeName)
            putExtra(EXTRA_CALLER_PHOTO, callerPhotoUrl)
            putExtra(EXTRA_IS_VIDEO, isVideo)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            callId.hashCode(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ACTION, ACTION_ANSWER_CALL)
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_UID, callerUid)
            putExtra(EXTRA_CALLEE_UID, calleeUid)
            putExtra(EXTRA_CALLER_NAME, safeName)
            putExtra(EXTRA_CALLER_PHOTO, callerPhotoUrl)
            putExtra(EXTRA_IS_VIDEO, isVideo)
        }
        val answerPendingIntent = PendingIntent.getActivity(
            context,
            callId.hashCode() + 1,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = ACTION_DECLINE_CALL
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_UID, callerUid)
            putExtra(EXTRA_CALLEE_UID, calleeUid)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            callId.hashCode() + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(safeName)
            .setImportant(true)
            .build()

        return NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(safeName)
            .setContentText(if (isVideo) "Incoming HD Video Call" else "Incoming Voice Call")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePendingIntent,
                    answerPendingIntent
                ).setIsVideo(isVideo)
            )
            .build()
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerUid: String,
        calleeUid: String,
        callerName: String,
        callerPhotoUrl: String,
        isVideo: Boolean
    ) {
        try {
            val notification = buildIncomingCallNotification(
                context, callId, callerUid, calleeUid, callerName, callerPhotoUrl, isVideo
            )
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_INCOMING_CALL, notification)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    fun cancelCallNotifications(context: Context) {
        try {
            val manager = NotificationManagerCompat.from(context)
            manager.cancel(NOTIFICATION_ID_INCOMING_CALL)
            manager.cancel(NOTIFICATION_ID_ONGOING_CALL)
        } catch (_: Throwable) {
        }
    }

    fun showMessageNotification(
        context: Context,
        peerUid: String,
        senderName: String,
        messageText: String
    ) {
        ensureChannels(context)
        val redactForOwner = isOwnerNotificationPrivacyActive(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_PEER_UID, peerUid)
            putExtra(EXTRA_FROM_NOTIFICATION, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            peerUid.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (redactForOwner) {
            val publicVersion = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("X Flox")
                .setContentText("New private message • Owner verification required")
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .build()
            builder
                .setContentTitle("X Flox")
                .setContentText("New private message • Owner verification required")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
        } else {
            val bodyText = messageText.ifBlank { "Sent a photo" }
            builder
                .setContentTitle(senderName.ifBlank { "New Message" })
                .setContentText(bodyText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
        }

        val notification = builder.build()

        try {
            NotificationManagerCompat.from(context).notify(peerUid.hashCode() and 0x7FFFF, notification)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    fun showMissedCallNotification(
        context: Context,
        callId: String,
        callerUid: String,
        callerName: String,
        isVideo: Boolean
    ) {
        ensureChannels(context)
        val redactForOwner = isOwnerNotificationPrivacyActive(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (callerUid.isNotBlank()) {
                putExtra(EXTRA_OPEN_CHAT_PEER_UID, callerUid)
            }
            putExtra(EXTRA_FROM_NOTIFICATION, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            callId.hashCode() + 7,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val label = if (redactForOwner) {
            "Missed private call • Owner check required"
        } else if (isVideo) {
            "Missed video call"
        } else {
            "Missed voice call"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (redactForOwner) "X Flox" else callerName.ifBlank { "X Flox" })
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(
                if (redactForOwner) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify((callId.hashCode() and 0x7FFFF) + 1000, notification)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }

    fun showFollowNotification(
        context: Context,
        actorUid: String,
        actorName: String,
        actorHandle: String = "",
        isFollowBack: Boolean = false
    ) {
        ensureChannels(context)
        val redactForOwner = isOwnerNotificationPrivacyActive(context)
        val displayName = actorName.trim().ifBlank {
            actorHandle.trim().ifBlank { "Someone" }
        }
        val cleanHandle = actorHandle.trim().removePrefix("@")

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (actorUid.isNotBlank()) {
                putExtra(EXTRA_OPEN_PROFILE_UID, actorUid)
                if (isFollowBack) {
                    putExtra(EXTRA_OPEN_CHAT_PEER_UID, actorUid)
                }
            }
            putExtra(EXTRA_FROM_NOTIFICATION, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (actorUid.hashCode() + 4201),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when {
            redactForOwner -> "X Flox"
            isFollowBack -> "$displayName followed you back!"
            else -> "$displayName started following you"
        }
        val body = when {
            redactForOwner -> "New follower alert • Owner check required"
            isFollowBack && cleanHandle.isNotBlank() -> "$cleanHandle • Mutual follow! Chat & call unlocked"
            isFollowBack -> "Mutual follow! Chat & call unlocked"
            cleanHandle.isNotBlank() -> "$cleanHandle • Tap to view profile & follow back"
            else -> "Tap to view profile & follow back"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_SOCIAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(
                if (redactForOwner) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify((actorUid.hashCode() and 0x7FFFF) + 2000, notification)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }
}
