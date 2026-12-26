package com.arshfaris.xflox.ui.screens

import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arshfaris.xflox.BuildConfig
import com.arshfaris.xflox.model.MyAppListing
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.FullScreenMediaViewerDialog
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.MediaViewerPayload
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import com.arshfaris.xflox.update.ApkDownloadState
import com.arshfaris.xflox.update.AutoUpdateManager
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request

@Composable
fun MyAppsStoreDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apps by viewModel.myApps.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshingMyApps.collectAsStateWithLifecycle()
    val downloadStates = remember { mutableStateMapOf<String, ApkDownloadState>() }
    var screenshotPreview by remember { mutableStateOf<MediaViewerPayload?>(null) }
    val isStrictStoreAdmin = remember(viewModel) { viewModel.isStrictStoreAdmin() }
    var showPublishDialog by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CosmicBackdrop(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .widthIn(max = 640.dp)
                    .align(Alignment.Center)
            ) {
                // Play Store Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(NeonCyan, NeonMagenta)))
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = "My Apps Store",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Apps • App Store",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Official Creator Releases • Instant Live Sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isStrictStoreAdmin) {
                        Button(
                            onClick = { showPublishDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("my_apps_add_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add App",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = com.arshfaris.xflox.model.tr("Add App"),
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    IconButton(
                        onClick = { viewModel.refreshMyApps() },
                        modifier = Modifier.testTag("my_apps_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh app store",
                                tint = NeonCyan
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("my_apps_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close My Apps Store",
                            tint = TextPrimary
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (apps.isEmpty()) {
                        item(key = "my_apps_empty") {
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("my_apps_empty_card"),
                                cornerRadius = 22.dp,
                                borderBrush = Brush.linearGradient(
                                    listOf(NeonCyan.copy(alpha = 0.55f), NeonMagenta.copy(alpha = 0.55f))
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 30.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = "No creator apps listed yet",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "No Apps Published Yet",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Creator apps added in Supabase (my_apps) or Firebase (app_config/my_apps) appear here immediately without updating X Flox.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (isStrictStoreAdmin) {
                                        Button(
                                            onClick = { showPublishDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("my_apps_empty_add_button")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(com.arshfaris.xflox.model.tr("+ Add App"), color = Color.Black, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.refreshMyApps() },
                                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = NeonCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Refresh Store", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(apps, key = { it.id.ifBlank { it.packageName.ifBlank { it.name } } }) { app ->
                            val key = app.id.ifBlank { app.packageName.ifBlank { app.name } }
                            val downloadState = downloadStates[key] ?: ApkDownloadState.Idle
                            val launchIntent = remember(app.packageName) {
                                if (app.packageName.isNotBlank()) {
                                    runCatching {
                                        context.packageManager.getLaunchIntentForPackage(app.packageName)
                                    }.getOrNull()
                                } else null
                            }
                            MyAppStoreListingCard(
                                app = app,
                                isInstalled = launchIntent != null,
                                downloadState = downloadState,
                                canDelete = isStrictStoreAdmin,
                                onDeleteApp = if (isStrictStoreAdmin) {
                                    { viewModel.deleteMyApp(app.id) }
                                } else null,
                                onScreenshotClick = { shotUrl ->
                                    screenshotPreview = MediaViewerPayload(
                                        url = shotUrl,
                                        isVideo = false,
                                        title = app.name,
                                        subtitle = app.tagline.ifBlank { app.category }
                                    )
                                },
                                onOpenInstalled = {
                                    if (launchIntent != null) {
                                        runCatching { context.startActivity(launchIntent) }
                                            .onFailure {
                                                Toast.makeText(context, "Unable to launch ${app.name}", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                                onInstallOrDownload = {
                                    when (val cur = downloadStates[key]) {
                                        is ApkDownloadState.NeedsInstallPermission -> {
                                            if (AutoUpdateManager.canInstallPackages(context)) {
                                                AutoUpdateManager.launchApkInstaller(context, cur.apkFile)
                                            } else {
                                                AutoUpdateManager.openInstallUnknownAppsSettings(context)
                                                Toast.makeText(
                                                    context,
                                                    "Allow 'Install unknown apps' for X Flox, then tap Install",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                        is ApkDownloadState.ReadyToInstall -> {
                                            if (!AutoUpdateManager.launchApkInstaller(context, cur.apkFile)) {
                                                downloadStates[key] = ApkDownloadState.NeedsInstallPermission(cur.apkFile)
                                            }
                                        }
                                        is ApkDownloadState.Downloading -> Unit
                                        else -> {
                                            if (!AutoUpdateManager.isSafeHttpsUrl(app.apkUrl)) {
                                                downloadStates[key] = ApkDownloadState.Error("Download link is missing or insecure.")
                                                return@MyAppStoreListingCard
                                            }
                                            scope.launch {
                                                downloadAppApkWithProgress(
                                                    context = context,
                                                    appKey = key,
                                                    downloadUrl = app.apkUrl
                                                ).collect { nextState ->
                                                    downloadStates[key] = nextState
                                                    if (nextState is ApkDownloadState.ReadyToInstall) {
                                                        AutoUpdateManager.launchApkInstaller(context, nextState.apkFile)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    screenshotPreview?.let { payload ->
        FullScreenMediaViewerDialog(
            media = payload,
            onDismiss = { screenshotPreview = null }
        )
    }

    if (showPublishDialog && isStrictStoreAdmin) {
        AdminPublishAppDialog(
            viewModel = viewModel,
            onDismiss = { showPublishDialog = false }
        )
    }
}

@Composable
private fun MyAppStoreListingCard(
    app: MyAppListing,
    isInstalled: Boolean,
    downloadState: ApkDownloadState,
    canDelete: Boolean = false,
    onDeleteApp: (() -> Unit)? = null,
    onScreenshotClick: (String) -> Unit,
    onOpenInstalled: () -> Unit,
    onInstallOrDownload: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("my_app_card_${app.id}"),
        cornerRadius = 22.dp,
        borderBrush = Brush.linearGradient(
            listOf(NeonCyan.copy(alpha = 0.52f), NeonMagenta.copy(alpha = 0.42f))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // App Icon + Title + Developer + Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(NeonCyan.copy(alpha = 0.22f), NeonMagenta.copy(alpha = 0.22f))
                            )
                        )
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (app.iconUrl.isNotBlank()) {
                        AsyncImage(
                            model = app.iconUrl,
                            contentDescription = "${app.name} icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.name,
                            tint = NeonCyan,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.tagline.isNotBlank()) {
                        Text(
                            text = app.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified creator",
                            tint = NeonMint,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Fazil Arsh Faris • ${app.category.ifBlank { "App" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (canDelete && onDeleteApp != null) {
                    IconButton(
                        onClick = onDeleteApp,
                        modifier = Modifier.testTag("my_app_delete_${app.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete ${app.name}",
                            tint = Color(0xFFFF5C7A)
                        )
                    }
                }
            }

            // Metadata Strip (Rating, Size, Version)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(0.7.dp, GlassBorderLight.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = NeonGold,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = app.ratingLabel.ifBlank { "5.0" },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
                Text(
                    text = app.fileSizeLabel.ifBlank { "APK" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextSecondary
                )
                Text(
                    text = "v${app.versionName.ifBlank { "1.0" }}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = NeonCyan
                )
            }

            // Screenshots Carousel
            if (app.screenshotUrls.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(app.screenshotUrls) { shotUrl ->
                        Box(
                            modifier = Modifier
                                .size(width = 126.dp, height = 210.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassSurface)
                                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .clickable { onScreenshotClick(shotUrl) }
                        ) {
                            AsyncImage(
                                model = shotUrl,
                                contentDescription = "${app.name} screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // App Description
            if (app.description.isNotBlank()) {
                Text(
                    text = app.description,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = TextSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Download / Install / Open Action Bar
            when (downloadState) {
                is ApkDownloadState.Downloading -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { downloadState.progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = NeonCyan,
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                        val pct = (downloadState.progress * 100f).toInt().coerceIn(0, 100)
                        val mb = String.format(Locale.US, "%.1f MB", downloadState.downloadedBytes / (1024f * 1024f))
                        Text(
                            text = if (downloadState.totalBytes > 0L) "Downloading APK... $pct% ($mb)" else "Downloading APK... $mb",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
                is ApkDownloadState.Error -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonDanger
                    )
                }
                is ApkDownloadState.NeedsInstallPermission -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = NeonOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Grant 'Install unknown apps' to install ${app.name}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonOrange
                        )
                    }
                }
                is ApkDownloadState.ReadyToInstall -> {
                    Text(
                        text = "APK downloaded & verified. Ready to install.",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonMint
                    )
                }
                ApkDownloadState.Idle -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isInstalled) {
                    OutlinedButton(
                        onClick = onOpenInstalled,
                        border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("my_app_open_${app.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open ${app.name}",
                            tint = NeonMint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open", color = NeonMint, fontWeight = FontWeight.Bold)
                    }
                }

                if (app.apkUrl.isNotBlank()) {
                    val isBusy = downloadState is ApkDownloadState.Downloading
                    val actionLabel = when (downloadState) {
                        is ApkDownloadState.Downloading -> "Downloading..."
                        is ApkDownloadState.NeedsInstallPermission -> "Allow & Install"
                        is ApkDownloadState.ReadyToInstall -> "Install APK"
                        else -> if (isInstalled) "Update / Reinstall" else "Download & Install"
                    }
                    Button(
                        onClick = onInstallOrDownload,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            disabledContainerColor = Color.White.copy(alpha = 0.08f)
                        ),
                        contentPadding = PaddingValues(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (isBusy) listOf(Color(0xFF1F2937), Color(0xFF111827))
                                    else listOf(NeonCyan, NeonMagenta)
                                )
                            )
                            .testTag("my_app_download_${app.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (downloadState is ApkDownloadState.ReadyToInstall || downloadState is ApkDownloadState.NeedsInstallPermission) {
                                    Icons.Rounded.InstallMobile
                                } else {
                                    Icons.Rounded.CloudDownload
                                },
                                contentDescription = actionLabel,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = actionLabel,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private val storeDownloadClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

private fun downloadAppApkWithProgress(
    context: Context,
    appKey: String,
    downloadUrl: String
): Flow<ApkDownloadState> = flow {
    val cleanUrl = downloadUrl.trim()
    if (!AutoUpdateManager.isSafeHttpsUrl(cleanUrl)) {
        emit(ApkDownloadState.Error("Invalid APK URL. Must be HTTPS."))
        return@flow
    }

    val safeSlug = appKey.lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "_").ifBlank { "app" }
    val storeDir = File(context.cacheDir, "my_apps").apply { if (!exists()) mkdirs() }
    val tempFile = File(storeDir, "$safeSlug.apk.tmp")
    val finalFile = File(storeDir, "$safeSlug.apk")

    try {
        if (tempFile.exists()) tempFile.delete()
        emit(ApkDownloadState.Downloading(progress = 0f, downloadedBytes = 0L, totalBytes = -1L))

        val request = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "Xflox-MyApps-Store/${BuildConfig.VERSION_NAME}")
            .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            .build()

        storeDownloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                emit(ApkDownloadState.Error("Download failed (HTTP ${response.code})"))
                return@flow
            }
            val body = response.body ?: run {
                emit(ApkDownloadState.Error("Empty APK download response"))
                return@flow
            }
            val totalBytes = body.contentLength()
            var downloaded = 0L
            var lastEmitMs = 0L
            body.byteStream().use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmitMs = now
                            val pct = if (totalBytes > 0L) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                            emit(ApkDownloadState.Downloading(pct, downloaded, totalBytes))
                        }
                    }
                }
            }
        }

        val validZip = tempFile.exists() && tempFile.length() >= 10_240L && runCatching {
            tempFile.inputStream().use { inp ->
                val hdr = ByteArray(2)
                inp.read(hdr) == 2 && hdr[0] == 0x50.toByte() && hdr[1] == 0x4B.toByte()
            }
        }.getOrDefault(false)

        if (!validZip) {
            runCatching { tempFile.delete() }
            emit(ApkDownloadState.Error("Downloaded file is not a valid Android APK."))
            return@flow
        }

        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }

        if (AutoUpdateManager.canInstallPackages(context)) {
            emit(ApkDownloadState.ReadyToInstall(finalFile))
        } else {
            emit(ApkDownloadState.NeedsInstallPermission(finalFile))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        runCatching { tempFile.delete() }
        emit(ApkDownloadState.Error(t.localizedMessage ?: "Failed to download APK"))
    }
}.flowOn(Dispatchers.IO)
