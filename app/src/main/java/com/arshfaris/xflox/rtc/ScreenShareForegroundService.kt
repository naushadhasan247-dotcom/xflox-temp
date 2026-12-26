package com.arshfaris.xflox.rtc

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.arshfaris.xflox.MainActivity
import com.arshfaris.xflox.R

class ScreenShareForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "xflox_screen_share_channel"
        private const val NOTIFICATION_ID = 4401
        private const val ACTION_START = "com.arshfaris.xflox.action.START_SCREEN_SHARE"
        private const val ACTION_STOP = "com.arshfaris.xflox.action.STOP_SCREEN_SHARE"
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_PROJECTION_DATA = "extra_projection_data"

        fun start(context: Context, resultCode: Int, projectionData: Intent) {
            val intent = Intent(context, ScreenShareForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, projectionData)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context, ScreenShareForegroundService::class.java).apply {
                    action = ACTION_STOP
                }
                context.stopService(intent)
            }
        }
    }

    private var fallbackProjection: android.media.projection.MediaProjection? = null
    private val fallbackCallback = object : android.media.projection.MediaProjection.Callback() {
        override fun onStop() {
            fallbackProjection = null
            ServiceCompat.stopForeground(this@ScreenShareForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AgoraCallManager.activeInstance?.stopScreenCapture()
            runCatching {
                fallbackProjection?.unregisterCallback(fallbackCallback)
                fallbackProjection?.stop()
            }
            fallbackProjection = null
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
        } catch (_: Throwable) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val projectionData = intent?.let {
            IntentCompat.getParcelableExtra(it, EXTRA_PROJECTION_DATA, Intent::class.java)
        }

        if (resultCode == Activity.RESULT_OK && projectionData != null) {
            runCatching {
                val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                val projection = mpm?.getMediaProjection(resultCode, projectionData)
                if (projection != null) {
                    val activeCall = AgoraCallManager.activeInstance
                    if (activeCall != null) {
                        activeCall.onMediaProjectionAcquired(projection)
                    } else {
                        projection.registerCallback(fallbackCallback, null)
                        fallbackProjection = projection
                    }
                } else {
                    AgoraCallManager.activeInstance?.stopScreenCapture()
                    stopSelf()
                }
            }.onFailure {
                AgoraCallManager.activeInstance?.stopScreenCapture()
                stopSelf()
            }
        } else {
            AgoraCallManager.activeInstance?.stopScreenCapture()
            stopSelf()
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching {
            fallbackProjection?.unregisterCallback(fallbackCallback)
            fallbackProjection?.stop()
        }
        fallbackProjection = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Screen Sharing",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps your WhatsApp-style call screen share running across all apps"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openCallIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenShareForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Sharing screen in X Flox call")
            .setContentText("Your screen is live across all apps. Tap Stop Share anytime.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Stop Share", stopPending)
            .build()
    }
}
