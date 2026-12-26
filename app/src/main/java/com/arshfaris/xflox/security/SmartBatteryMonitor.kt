package com.arshfaris.xflox.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

data class DeviceBatteryStatus(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false
) {
    val isBelowLowThreshold: Boolean
        get() = levelPercent in 0 until LOW_BATTERY_THRESHOLD_PERCENT && !isCharging

    companion object {
        const val LOW_BATTERY_THRESHOLD_PERCENT = 20

        fun fromIntent(intent: Intent?): DeviceBatteryStatus {
            if (intent == null) return DeviceBatteryStatus()
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return DeviceBatteryStatus(levelPercent = pct, isCharging = charging)
        }

        fun shouldActivateSmartPowerSave(
            featureEnabled: Boolean,
            levelPercent: Int,
            isCharging: Boolean
        ): Boolean = featureEnabled && levelPercent in 0 until LOW_BATTERY_THRESHOLD_PERCENT && !isCharging
    }
}

val LocalSmartPowerSaveActive = staticCompositionLocalOf { false }
val LocalDeviceBatteryStatus = staticCompositionLocalOf { DeviceBatteryStatus() }

@Composable
fun rememberDeviceBatteryStatus(): DeviceBatteryStatus {
    val context = LocalContext.current
    var batteryStatus by remember(context) {
        val sticky = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        mutableStateOf(DeviceBatteryStatus.fromIntent(sticky))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                batteryStatus = DeviceBatteryStatus.fromIntent(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = runCatching { context.registerReceiver(receiver, filter) }.getOrNull()
        if (sticky != null) {
            batteryStatus = DeviceBatteryStatus.fromIntent(sticky)
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    return batteryStatus
}
