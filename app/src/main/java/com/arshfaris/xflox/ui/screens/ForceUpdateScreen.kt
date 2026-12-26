package com.arshfaris.xflox.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arshfaris.xflox.BuildConfig
import com.arshfaris.xflox.model.AppUpdateConfig
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.GradientHeaderTitle
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.update.ApkDownloadState
import com.arshfaris.xflox.update.AutoUpdateManager
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val UPDATE_TAG = "XfloxForceUpdate"

object InAppUpdateManagerHelper {

    fun checkAndTriggerImmediatePlayUpdate(
        context: Context,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        onPlayUpdateStatus: (hasPlayUpdate: Boolean, info: AppUpdateInfo?) -> Unit = { _, _ -> }
    ) {
        try {
            val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { appUpdateInfo ->
                    val available = appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                    val inProgress = appUpdateInfo.updateAvailability() ==
                        UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS

                    if (inProgress || available) {
                        onPlayUpdateStatus(true, appUpdateInfo)
                        try {
                            appUpdateManager.startUpdateFlowForResult(
                                appUpdateInfo,
                                launcher,
                                AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                            )
                        } catch (e: Exception) {
                            Log.w(UPDATE_TAG, "Play immediate flow notice: ${e.message}")
                        }
                    } else {
                        onPlayUpdateStatus(false, appUpdateInfo)
                    }
                }
                .addOnFailureListener { err ->
                    Log.d(UPDATE_TAG, "Play update check skipped: ${err.message}")
                    onPlayUpdateStatus(false, null)
                }
        } catch (e: Throwable) {
            Log.d(UPDATE_TAG, "Play update manager unavailable: ${e.message}")
            onPlayUpdateStatus(false, null)
        }
    }

    fun openExternalOrPlayUpdate(context: Context, updateUrl: String) {
        val packageName = context.packageName
        val candidateUrls = buildList {
            val custom = updateUrl.trim()
            if (custom.startsWith("https://", ignoreCase = true) ||
                custom.startsWith("http://", ignoreCase = true) ||
                custom.startsWith("market://", ignoreCase = true)
            ) {
                add(custom)
            }
            add("market://details?id=$packageName")
            add("https://play.google.com/store/apps/details?id=$packageName")
        }
        for (url in candidateUrls) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    if (!url.startsWith("market://", ignoreCase = true)) {
                        addCategory(Intent.CATEGORY_BROWSABLE)
                    }
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }
    }
}

private fun formatMegabytes(bytes: Long): String {
    val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

@Composable
fun ForceUpdateGateScreen(
    config: AppUpdateConfig,
    isCheckingPlayUpdate: Boolean,
    isAdminUser: Boolean = false,
    onCheckPlayAndInstall: () -> Unit,
    onRecheckRemoteConfig: () -> Unit,
    onOpenAdminPanel: (() -> Unit)? = null,
    renderBackdrop: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var statusText by remember { mutableStateOf<String?>(null) }
    var downloadState by remember { mutableStateOf<ApkDownloadState>(ApkDownloadState.Idle) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var pendingApkFile by remember { mutableStateOf<File?>(null) }
    var awaitingPermissionReturn by remember { mutableStateOf(false) }

    val resolvedUrl = config.resolvedDownloadUrl
    val isDirectApk = remember(resolvedUrl) { AutoUpdateManager.isDirectApkUrl(resolvedUrl) }

    // Block back navigation completely while an update is mandatory
    BackHandler(enabled = true) {
        statusText = "New Update Available! Tap Update Now to download latest X FLOX version."
    }

    // Resume straight into Package Installer once user grants "Install unknown apps"
    DisposableEffect(lifecycleOwner, pendingApkFile, awaitingPermissionReturn) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingPermissionReturn) {
                val apk = pendingApkFile
                if (apk != null && apk.exists() && AutoUpdateManager.canInstallPackages(context)) {
                    awaitingPermissionReturn = false
                    downloadState = ApkDownloadState.ReadyToInstall(apk)
                    statusText = "Opening Android installer..."
                    AutoUpdateManager.launchApkInstaller(context, apk)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
    }

    fun openDirectApkDownloadLink() {
        if (resolvedUrl.isNotBlank()) {
            statusText = "Opening latest X FLOX APK download link..."
            InAppUpdateManagerHelper.openExternalOrPlayUpdate(context, resolvedUrl)
        } else {
            statusText = "Checking for in-app update..."
            onCheckPlayAndInstall()
        }
    }

    fun startApkDownloadOrInstall() {
        val readyFile = when (val s = downloadState) {
            is ApkDownloadState.ReadyToInstall -> s.apkFile
            is ApkDownloadState.NeedsInstallPermission -> s.apkFile
            else -> pendingApkFile?.takeIf { it.exists() }
        }
        if (readyFile != null && readyFile.exists()) {
            if (!AutoUpdateManager.canInstallPackages(context)) {
                awaitingPermissionReturn = true
                downloadState = ApkDownloadState.NeedsInstallPermission(readyFile)
                statusText = "Please allow 'Install unknown apps' for X Flox, then return to finish installing."
                AutoUpdateManager.openInstallUnknownAppsSettings(context)
            } else {
                statusText = "Launching Android installer..."
                val launched = AutoUpdateManager.launchApkInstaller(context, readyFile)
                if (!launched) {
                    statusText = "Could not launch installer. Tap Update Now to open the download link."
                }
            }
            return
        }

        if (isDirectApk) {
            downloadJob?.cancel()
            statusText = "Downloading X FLOX v${config.latestVersionName}..."
            downloadJob = scope.launch {
                AutoUpdateManager.downloadApkWithProgress(context, resolvedUrl).collect { state ->
                    downloadState = state
                    when (state) {
                        is ApkDownloadState.Downloading -> {
                            statusText = if (state.totalBytes > 0L) {
                                val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
                                "Downloading update... $pct% (${formatMegabytes(state.downloadedBytes)} / ${formatMegabytes(state.totalBytes)})"
                            } else {
                                "Downloading update... ${formatMegabytes(state.downloadedBytes)}"
                            }
                        }
                        is ApkDownloadState.NeedsInstallPermission -> {
                            pendingApkFile = state.apkFile
                            awaitingPermissionReturn = true
                            statusText = "Download complete! Enable 'Install unknown apps' to install X FLOX."
                            AutoUpdateManager.openInstallUnknownAppsSettings(context)
                        }
                        is ApkDownloadState.ReadyToInstall -> {
                            pendingApkFile = state.apkFile
                            statusText = "Download complete! Opening Android installer..."
                            val launched = AutoUpdateManager.launchApkInstaller(context, state.apkFile)
                            if (!launched) {
                                statusText = "Tap 'Install Downloaded APK' to finish updating."
                            }
                        }
                        is ApkDownloadState.Error -> {
                            statusText = state.message
                        }
                        ApkDownloadState.Idle -> Unit
                    }
                }
            }
        } else {
            openDirectApkDownloadLink()
        }
    }

    val dialogContent: @Composable () -> Unit = {
        Dialog(
            onDismissRequest = {
                // Strictly non-dismissible
            },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {
            // Also block back press inside the dialog window itself
            BackHandler(enabled = true) {
                statusText = "New Update Available! Tap Update Now to download latest X FLOX version."
            }

            val cyberBorderBrush = remember {
                Brush.linearGradient(
                    colors = listOf(
                        NeonCyan,
                        Color(0xFFA855F7),
                        NeonMagenta,
                        NeonCyan
                    )
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .testTag("force_update_gate_card"),
                    cornerRadius = 26.dp,
                    borderBrush = cyberBorderBrush
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A0F1F).copy(alpha = 0.94f),
                                        Color(0xFF100B1D).copy(alpha = 0.96f),
                                        Color(0xFF070B14).copy(alpha = 0.98f)
                                    )
                                )
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Cyberpunk release badge pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = NeonCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = "Update source",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "X FLOX • ${config.sourceDisplayLabel.uppercase(Locale.US)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = NeonCyan
                                )
                            }
                        }

                        // Glowing cyberpunk orb
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            NeonMagenta.copy(alpha = 0.42f),
                                            NeonCyan.copy(alpha = 0.22f),
                                            Color.Transparent
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0C1528),
                                border = BorderStroke(1.5.dp, cyberBorderBrush),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (downloadState is ApkDownloadState.ReadyToInstall) {
                                            Icons.Rounded.InstallMobile
                                        } else {
                                            Icons.Rounded.SystemUpdate
                                        },
                                        contentDescription = "New Update Available",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        GradientHeaderTitle(text = "New Update Available!")

                        Text(
                            text = "Download latest X FLOX version",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        // Version comparison pill
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = NeonMagenta.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Installed v${BuildConfig.VERSION_NAME}  →  Latest v${config.latestVersionName}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = NeonMagenta,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }

                        // Release notes terminal card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.24f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 140.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "WHAT'S NEW",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = NeonMint
                                )
                                Text(
                                    text = config.releaseNotes.ifBlank {
                                        "Download latest X FLOX version (v${config.latestVersionName}) and install directly over your current app without deleting your chats or profile."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        // Live APK download progress bar (when using optional in-app installer)
                        val activeDownload = downloadState
                        AnimatedVisibility(visible = activeDownload is ApkDownloadState.Downloading) {
                            if (activeDownload is ApkDownloadState.Downloading) {
                                val pct = if (activeDownload.totalBytes > 0L) {
                                    (activeDownload.progress * 100f).toInt().coerceIn(0, 100)
                                } else {
                                    null
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (activeDownload.totalBytes > 0L) {
                                        LinearProgressIndicator(
                                            progress = { activeDownload.progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .testTag("force_update_progress_bar"),
                                            color = NeonCyan,
                                            trackColor = Color.White.copy(alpha = 0.12f)
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .testTag("force_update_progress_bar"),
                                            color = NeonCyan,
                                            trackColor = Color.White.copy(alpha = 0.12f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = pct?.let { "$it%" } ?: "Downloading...",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = NeonCyan
                                        )
                                        Text(
                                            text = if (activeDownload.totalBytes > 0L) {
                                                "${formatMegabytes(activeDownload.downloadedBytes)} / ${formatMegabytes(activeDownload.totalBytes)}"
                                            } else {
                                                formatMegabytes(activeDownload.downloadedBytes)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        statusText?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (downloadState is ApkDownloadState.Error) NeonMagenta else NeonGold,
                                textAlign = TextAlign.Center
                            )
                        }

                        val isDownloading = downloadState is ApkDownloadState.Downloading

                        // Primary CTA: Opens the direct GitHub APK download link immediately
                        Button(
                            enabled = !isCheckingPlayUpdate,
                            onClick = { openDirectApkDownloadLink() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("force_update_now_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .background(XfloxPrimaryButtonGradient, RoundedCornerShape(16.dp)),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isCheckingPlayUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isCheckingPlayUpdate) "Checking..." else "Update Now",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        // Optional 1-tap in-app downloader & installer when direct APK asset is present
                        if (isDirectApk) {
                            val inAppLabel = when (downloadState) {
                                is ApkDownloadState.Downloading -> "Downloading APK..."
                                is ApkDownloadState.NeedsInstallPermission -> "Allow & Install APK"
                                is ApkDownloadState.ReadyToInstall -> "Install Downloaded APK"
                                is ApkDownloadState.Error -> "Retry In-App Install"
                                ApkDownloadState.Idle -> "Install Directly In-App"
                            }
                            OutlinedButton(
                                enabled = !isDownloading,
                                onClick = { startApkDownloadOrInstall() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("force_update_in_app_install_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f))
                            ) {
                                Icon(
                                    imageVector = if (downloadState is ApkDownloadState.ReadyToInstall ||
                                        downloadState is ApkDownloadState.NeedsInstallPermission
                                    ) {
                                        Icons.Rounded.InstallMobile
                                    } else {
                                        Icons.AutoMirrored.Rounded.OpenInNew
                                    },
                                    contentDescription = null,
                                    tint = NeonCyan
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(inAppLabel, color = NeonCyan, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        OutlinedButton(
                            enabled = !isDownloading,
                            onClick = {
                                pendingApkFile = null
                                downloadState = ApkDownloadState.Idle
                                statusText = "Checking GitHub Releases for latest X FLOX version..."
                                onRecheckRemoteConfig()
                                onCheckPlayAndInstall()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("force_update_recheck_button"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, GlassBorderLight)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Check Again", color = TextPrimary)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = NeonMint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Installs over your existing X FLOX app — no uninstall needed.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (isAdminUser && onOpenAdminPanel != null) {
                            TextButton(
                                onClick = onOpenAdminPanel,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = NeonGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Admin: Manage Update Policy", color = NeonGold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (renderBackdrop) {
        CosmicBackdrop {
            dialogContent()
        }
    } else {
        dialogContent()
    }
}
