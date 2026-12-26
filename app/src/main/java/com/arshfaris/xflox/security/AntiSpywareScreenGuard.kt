package com.arshfaris.xflox.security

import android.app.Activity
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.arshfaris.xflox.data.findActivity
import java.util.WeakHashMap

/**
 * Thread-safe reference-counted manager for WindowManager.LayoutParams.FLAG_SECURE.
 * Prevents overlapping protected screens (e.g., Auth + OTP dialog, Vault + Security Shield)
 * from accidentally clearing FLAG_SECURE while another sensitive screen is still visible.
 */
object ScreenSecurityLock {
    private val lockCounts = WeakHashMap<Window, Int>()

    @Synchronized
    fun acquire(window: Window?) {
        if (window == null) return
        val next = (lockCounts[window] ?: 0) + 1
        lockCounts[window] = next
        if (next == 1) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    @Synchronized
    fun release(window: Window?) {
        if (window == null) return
        val current = lockCounts[window] ?: return
        if (current <= 1) {
            lockCounts.remove(window)
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            lockCounts[window] = current - 1
        }
    }

    @Synchronized
    fun activeHoldCount(window: Window?): Int {
        if (window == null) return 0
        return lockCounts[window] ?: 0
    }
}

/**
 * Enables FLAG_SECURE on both the host Activity window and any enclosing Compose Dialog window
 * to block unauthorized screenshots, screen recording, and recents previews.
 */
@Composable
fun ProtectScreenFromCapture(enabled: Boolean = true) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity: Activity? = context.findActivity()
    val dialogWindow: Window? = (view.parent as? DialogWindowProvider)?.window

    DisposableEffect(activity, dialogWindow, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val activityWindow = activity?.window
        ScreenSecurityLock.acquire(activityWindow)
        if (dialogWindow != null && dialogWindow !== activityWindow) {
            ScreenSecurityLock.acquire(dialogWindow)
        }
        onDispose {
            if (dialogWindow != null && dialogWindow !== activityWindow) {
                ScreenSecurityLock.release(dialogWindow)
            }
            ScreenSecurityLock.release(activityWindow)
        }
    }
}
