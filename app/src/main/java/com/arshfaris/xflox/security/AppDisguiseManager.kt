package com.arshfaris.xflox.security

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppDisguiseMode(
    val id: String,
    val label: String,
    val homeLabel: String,
    val aliasClassName: String,
    val description: String
) {
    DEFAULT(
        id = "default",
        label = "Xflox (Default)",
        homeLabel = "Xflox",
        aliasClassName = "com.arshfaris.xflox.MainActivityAliasDefault",
        description = "Original Xflox icon and home screen label"
    ),
    CALCULATOR(
        id = "calculator",
        label = "Calculator",
        homeLabel = "Calculator",
        aliasClassName = "com.arshfaris.xflox.MainActivityAliasCalculator",
        description = "Disguises app icon and label as Calculator"
    ),
    SYSTEM_NOTES(
        id = "notes",
        label = "System Notes",
        homeLabel = "System Notes",
        aliasClassName = "com.arshfaris.xflox.MainActivityAliasNotes",
        description = "Disguises app icon and label as System Notes"
    );

    companion object {
        fun fromId(id: String?): AppDisguiseMode =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

object AppDisguiseManager {

    fun applyDisguise(context: Context, mode: AppDisguiseMode): Result<AppDisguiseMode> = runCatching {
        val pm = context.packageManager
        val pkgName = context.packageName
        // Enable the target alias first so there is always at least one active launcher entry
        val targetComponent = ComponentName(pkgName, mode.aliasClassName)
        pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        AppDisguiseMode.entries
            .filter { it != mode }
            .forEach { other ->
                val comp = ComponentName(pkgName, other.aliasClassName)
                pm.setComponentEnabledSetting(
                    comp,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        mode
    }
}
