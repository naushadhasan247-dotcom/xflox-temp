package com.arshfaris.xflox.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshfaris.xflox.security.AntiHackSecurityManager
import com.arshfaris.xflox.security.AuditEventStatus
import com.arshfaris.xflox.security.BruteForceEvaluator
import com.arshfaris.xflox.security.DeviceFingerprintGenerator
import com.arshfaris.xflox.security.DeviceFingerprintInfo
import com.arshfaris.xflox.security.LoginApprovalRequest
import com.arshfaris.xflox.security.ProtectScreenFromCapture
import com.arshfaris.xflox.security.SecurityAuditEntry
import com.arshfaris.xflox.security.SecurityShieldState
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatAuditTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Just now"
    return SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault()).format(Date(timestampMs))
}

/**
 * Full-screen Bank-Grade Security Shield Dashboard opened from Settings > Security Shield.
 * Protected with FLAG_SECURE against unauthorized screenshots and screen recordings.
 */
@Composable
fun SecurityShieldDashboardDialog(
    userId: String,
    accessToken: String,
    onPanicLocked: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { AntiHackSecurityManager(context) }
    val currentDevice = remember(manager) { manager.getCurrentDeviceInfo() }
    val shieldState by remember(manager, userId) {
        manager.observeSecurityShield(userId)
    }.collectAsStateWithLifecycle(initialValue = SecurityShieldState())

    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showPanicConfirm by remember { mutableStateOf(false) }
    var isPanicWorking by remember { mutableStateOf(false) }
    var pendingRemoveDevice by remember { mutableStateOf<DeviceFingerprintInfo?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProtectScreenFromCapture(enabled = true)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF040711), Color(0xFF091024), Color(0xFF040711))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("security_shield_dashboard")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("security_shield_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Close Security Shield",
                                tint = TextPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Security Shield",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = TextPrimary
                            )
                            Text(
                                text = "Bank-Grade Protection • Screen capture blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonMint
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Security Shield Active",
                            tint = if (shieldState.isAccountFrozen) NeonDanger else NeonMint,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Status Hero Card
                item {
                    val accent = if (shieldState.isAccountFrozen) NeonDanger else NeonMint
                    GlassCard(
                        cornerRadius = 20.dp,
                        borderBrush = Brush.horizontalGradient(
                            if (shieldState.isAccountFrozen) listOf(NeonDanger, NeonOrange)
                            else listOf(NeonMint.copy(alpha = 0.85f), NeonCyan.copy(alpha = 0.7f))
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (shieldState.isAccountFrozen) Icons.Rounded.GppBad else Icons.Rounded.GppGood,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (shieldState.isAccountFrozen) "ACCOUNT FROZEN (PANIC LOCK)" else "ANTI-HACK SHIELD ACTIVE",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = accent
                                    )
                                    Text(
                                        text = "This device: ${currentDevice.deviceName} (${DeviceFingerprintGenerator.shortFingerprintLabel(currentDevice.deviceId)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ShieldBadgePill(label = "FLAG_SECURE ON", color = NeonCyan)
                                ShieldBadgePill(label = "${shieldState.trustedDevices.size} Trusted", color = NeonMint)
                                if (shieldState.pendingApprovals.isNotEmpty()) {
                                    ShieldBadgePill(label = "${shieldState.pendingApprovals.size} Pending", color = NeonOrange)
                                }
                            }
                        }
                    }
                }

                if (!statusNotice.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NeonCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonCyan,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Pending New Device Login Approvals
                if (shieldState.pendingApprovals.isNotEmpty()) {
                    item {
                        Text(
                            text = "PENDING LOGIN APPROVALS (${shieldState.pendingApprovals.size})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = NeonOrange,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(shieldState.pendingApprovals, key = { it.id }) { req ->
                        PendingApprovalCard(
                            request = req,
                            onApprove = {
                                scope.launch {
                                    manager.approveDeviceLogin(userId, req).onSuccess {
                                        statusNotice = "Approved ${req.deviceName}."
                                    }.onFailure {
                                        statusNotice = it.localizedMessage ?: "Failed to approve device."
                                    }
                                }
                            },
                            onDeny = {
                                scope.launch {
                                    manager.denyDeviceLogin(userId, req).onSuccess {
                                        statusNotice = "Blocked login from ${req.deviceName}."
                                    }.onFailure {
                                        statusNotice = it.localizedMessage ?: "Failed to block device."
                                    }
                                }
                            }
                        )
                    }
                }

                // Brute-Force Auto-Lockdown Summary Card
                item {
                    GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = NeonGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Brute-Force Auto-Lockdown",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Auto-locks login & OTP for 30 minutes after ${BruteForceEvaluator.MAX_FAILED_ATTEMPTS} consecutive failed attempts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Trusted Devices Section
                item {
                    Text(
                        text = "TRUSTED DEVICES (${shieldState.trustedDevices.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = NeonCyan,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (shieldState.trustedDevices.isEmpty()) {
                    item {
                        Text(
                            text = "Your current device will bind automatically on sign-in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                } else {
                    items(shieldState.trustedDevices, key = { it.deviceId }) { dev ->
                        val isThisDevice = dev.deviceId == currentDevice.deviceId
                        GlassCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (dev.isPrimary) Icons.Rounded.PhoneAndroid else Icons.Rounded.DevicesOther,
                                    contentDescription = null,
                                    tint = if (dev.isPrimary) NeonMint else NeonCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = buildString {
                                            append(dev.deviceName)
                                            if (isThisDevice) append(" (This Phone)")
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${dev.androidVersion} • ${DeviceFingerprintGenerator.shortFingerprintLabel(dev.deviceId)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "${if (dev.isPrimary) "Primary Trusted • " else ""}Last active ${formatAuditTime(dev.lastActiveAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dev.isPrimary) NeonMint else NeonCyan
                                    )
                                }
                                if (!dev.isPrimary) {
                                    IconButton(
                                        onClick = { pendingRemoveDevice = dev },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("remove_trusted_device_${dev.deviceId.take(6)}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Remove trusted device",
                                            tint = NeonOrange
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Panic Lock Account Emergency Section
                item {
                    GlassCard(
                        cornerRadius = 20.dp,
                        borderBrush = Brush.horizontalGradient(listOf(NeonDanger, NeonMagenta)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = NeonDanger
                                )
                                Text(
                                    text = "Emergency Panic Lock",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = NeonDanger
                                )
                            }
                            Text(
                                text = "Suspicious login or stolen phone? Immediately sign out EVERY device and freeze your account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Button(
                                onClick = { showPanicConfirm = true },
                                enabled = !isPanicWorking,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonDanger),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("panic_lock_account_button")
                            ) {
                                Icon(Icons.Rounded.GppBad, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isPanicWorking) "Locking All Devices..." else "Panic Lock Account",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                // Recent Login & Security Audit Log
                item {
                    Text(
                        text = "RECENT LOGIN & SECURITY AUDIT (${shieldState.auditLogs.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = NeonCyan,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                if (shieldState.auditLogs.isEmpty()) {
                    item {
                        Text(
                            text = "No security events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 28.dp)
                        )
                    }
                } else {
                    items(shieldState.auditLogs, key = { it.id }) { entry ->
                        AuditLogRow(entry = entry)
                    }
                    item { Spacer(modifier = Modifier.height(28.dp)) }
                }
            }
        }
    }

    if (showPanicConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isPanicWorking) showPanicConfirm = false },
            containerColor = GlassSurfaceElevated,
            title = {
                Text("Freeze Account & Log Out All Devices?", color = NeonDanger, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    "Every signed-in device will be logged out immediately and new logins will be blocked until restored.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    enabled = !isPanicWorking,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonDanger),
                    onClick = {
                        isPanicWorking = true
                        scope.launch {
                            manager.triggerPanicLockdown(userId, accessToken).fold(
                                onSuccess = {
                                    isPanicWorking = false
                                    showPanicConfirm = false
                                    onPanicLocked("Panic Lock activated: all devices logged out and account frozen.")
                                },
                                onFailure = { err ->
                                    isPanicWorking = false
                                    showPanicConfirm = false
                                    statusNotice = err.localizedMessage ?: "Panic Lock encountered an error."
                                }
                            )
                        }
                    },
                    modifier = Modifier.testTag("confirm_panic_lock_button")
                ) {
                    Text("Freeze Now", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !isPanicWorking, onClick = { showPanicConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    val removeTarget = pendingRemoveDevice
    if (removeTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingRemoveDevice = null },
            containerColor = GlassSurfaceElevated,
            title = { Text("Remove Trusted Device?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "${removeTarget.deviceName} will need your approval again before signing in.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            manager.removeTrustedDevice(userId, removeTarget.deviceId)
                            statusNotice = "Removed ${removeTarget.deviceName} from trusted devices."
                            pendingRemoveDevice = null
                        }
                    }
                ) {
                    Text("Remove", color = NeonOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveDevice = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun NewDeviceApprovalPendingDialog(
    primaryDeviceName: String,
    thisDevice: DeviceFingerprintInfo,
    userId: String,
    requestId: String,
    onApproved: () -> Unit,
    onDenied: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val manager = remember(context) { AntiHackSecurityManager(context) }
    val decision by remember(manager, userId, requestId) {
        manager.observeApprovalDecision(userId, requestId)
    }.collectAsStateWithLifecycle(initialValue = null)

    val pulse = rememberInfiniteTransition(label = "approval_pulse")
    val scale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    LaunchedEffect(decision?.status) {
        when (decision?.status) {
            com.arshfaris.xflox.security.LoginApprovalStatus.APPROVED -> onApproved()
            com.arshfaris.xflox.security.LoginApprovalStatus.DENIED -> onDenied("Login denied by owner's primary device ($primaryDeviceName).")
            else -> Unit
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        ProtectScreenFromCapture(enabled = true)
        GlassCard(
            cornerRadius = 24.dp,
            borderBrush = Brush.linearGradient(listOf(NeonOrange, NeonMagenta, NeonCyan)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("new_device_approval_pending_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(NeonOrange.copy(alpha = 0.16f))
                        .border(2.dp, NeonOrange.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = "Awaiting primary device approval",
                        tint = NeonOrange,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "New Device Login Approval",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Session held for your safety. An immediate alert was sent to your primary device ($primaryDeviceName).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0A1224),
                    border = BorderStroke(1.dp, GlassBorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(thisDevice.deviceName, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "${thisDevice.androidVersion} • ${DeviceFingerprintGenerator.shortFingerprintLabel(thisDevice.deviceId)}",
                            color = NeonCyan,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeonCyan)
                    Text("Waiting for approval…", color = NeonCyan, style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onCancel,
                    border = BorderStroke(1.dp, GlassBorderLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("cancel_approval_wait_button")
                ) {
                    Text("Cancel Sign-In", color = TextSecondary)
                }
            }
        }
    }
}

/**
 * In-app approval alert dialog shown automatically on the owner's primary trusted device
 * when an unrecognized device tries to sign in.
 */
@Composable
fun IncomingDeviceApprovalAlertDialog(
    request: LoginApprovalRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NeonOrange)
                Text("New Device Login Alert", color = TextPrimary, fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            ProtectScreenFromCapture(enabled = true)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Someone is trying to sign in to your X Flox account from an unrecognized device:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0A1224),
                    border = BorderStroke(1.dp, NeonOrange.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(request.deviceName, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "${request.androidVersion} • ${DeviceFingerprintGenerator.shortFingerprintLabel(request.deviceId)}",
                            color = NeonCyan,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            "Requested ${formatAuditTime(request.createdAtMs)}",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onApprove,
                colors = ButtonDefaults.buttonColors(containerColor = NeonMint),
                modifier = Modifier.testTag("alert_approve_new_device_button")
            ) {
                Text("Yes, Approve", color = Color(0xFF040711), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDeny,
                modifier = Modifier.testTag("alert_deny_new_device_button")
            ) {
                Text("Block Device", color = NeonDanger, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun PendingApprovalCard(
    request: LoginApprovalRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    GlassCard(
        cornerRadius = 16.dp,
        borderBrush = Brush.horizontalGradient(listOf(NeonOrange, NeonDanger)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(request.deviceName, color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(
                "${request.androidVersion} • ${DeviceFingerprintGenerator.shortFingerprintLabel(request.deviceId)} • ${formatAuditTime(request.createdAtMs)}",
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMint),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("approve_device_button_${request.id.take(6)}")
                ) {
                    Text("Approve", color = Color(0xFF040711), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDeny,
                    border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("deny_device_button_${request.id.take(6)}")
                ) {
                    Text("Block", color = NeonDanger, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AuditLogRow(entry: SecurityAuditEntry) {
    val (icon, tint) = when (entry.status) {
        AuditEventStatus.SUCCESS, AuditEventStatus.APPROVED -> Icons.Rounded.CheckCircle to NeonMint
        AuditEventStatus.PENDING -> Icons.Rounded.WarningAmber to NeonOrange
        AuditEventStatus.PANIC -> Icons.Rounded.GppBad to NeonDanger
        AuditEventStatus.BLOCKED, AuditEventStatus.DENIED -> Icons.Rounded.Block to NeonDanger
    }
    GlassCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(imageVector = icon, contentDescription = entry.status.name, tint = tint, modifier = Modifier.size(18.dp))
                Text(entry.eventType, color = TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(
                    text = entry.status.name,
                    color = tint,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
            if (entry.detail.isNotBlank()) {
                Text(entry.detail, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(color = GlassBorderLight.copy(alpha = 0.4f))
            Text(
                text = "${entry.deviceName.ifBlank { "Device" }} • ${formatAuditTime(entry.timestampMs)}",
                color = NeonCyan.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun ShieldBadgePill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
