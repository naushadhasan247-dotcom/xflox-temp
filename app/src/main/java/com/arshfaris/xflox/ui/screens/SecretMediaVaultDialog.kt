package com.arshfaris.xflox.ui.screens

import android.net.Uri
import android.view.ViewGroup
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.arshfaris.xflox.model.SecretVaultMediaItem
import com.arshfaris.xflox.security.ProtectScreenFromCapture
import com.arshfaris.xflox.ui.components.CyberGlassPillToggle
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.theme.CosmicBgBottom
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecretMediaVaultDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.secretMediaVaultState.collectAsStateWithLifecycle()
    var unlocked by remember { mutableStateOf(!state.hasPassword) }
    var passwordAttempt by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var lockError by remember { mutableStateOf<String?>(null) }

    var showPasswordEditor by remember { mutableStateOf(false) }
    var filterTab by remember { mutableIntStateOf(0) } // 0 = All, 1 = Photos, 2 = Videos
    var selectedMedia by remember { mutableStateOf<SecretVaultMediaItem?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProtectScreenFromCapture(enabled = true)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(CosmicBgTop, CosmicBgBottom)))
                .padding(16.dp)
        ) {
            if (state.hasPassword && !unlocked) {
                // Password Gate
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Vault", tint = TextPrimary)
                        }
                    }

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        cornerRadius = 24.dp,
                        borderBrush = Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta))
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(NeonMagenta.copy(alpha = 0.2f))
                                    .border(1.5.dp, NeonMagenta, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "Secret Media Vault Locked",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Enter your vault password to view private saved chat photos & videos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            OutlinedTextField(
                                value = passwordAttempt,
                                onValueChange = {
                                    passwordAttempt = it
                                    lockError = null
                                },
                                label = { Text("Vault Password") },
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle password visibility",
                                            tint = TextSecondary
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("secret_vault_password_input"),
                                colors = dialogFieldColors()
                            )
                            lockError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonDanger
                                )
                            }
                            Button(
                                onClick = {
                                    if (viewModel.verifySecretMediaVaultPassword(passwordAttempt)) {
                                        unlocked = true
                                        passwordAttempt = ""
                                        lockError = null
                                    } else {
                                        lockError = "Incorrect password. Try again."
                                    }
                                },
                                enabled = passwordAttempt.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("secret_vault_unlock_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .background(XfloxPrimaryButtonGradient, RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color.White)
                                        Text("Unlock Vault", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            } else {
                // Unlocked Secret Gallery UI
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Secret Media Vault",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = TextPrimary
                            )
                            Text(
                                text = "${state.items.size} private files • Hidden from Phone Gallery",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                        OutlinedButton(
                            onClick = { showPasswordEditor = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("secret_vault_password_settings_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (state.hasPassword) NeonMint else NeonMagenta)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (state.hasPassword) NeonMint else NeonMagenta,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (state.hasPassword) "Password" else "Set Lock",
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Vault", tint = TextPrimary)
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Auto-Save Chat Photos & Videos",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Stays saved in-app even if sender unsends, clears chat, or timer deletes it.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            CyberGlassPillToggle(
                                checked = state.autoSaveEnabled,
                                onCheckedChange = { viewModel.setSecretMediaVaultAutoSave(it) },
                                accentStart = NeonCyan,
                                accentEnd = NeonMagenta,
                                testTag = "secret_vault_autosave_toggle"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All (${state.items.size})", "Photos", "Videos").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = filterTab == idx,
                                onClick = { filterTab = idx },
                                label = { Text(label) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GlassSurface,
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                    labelColor = TextSecondary,
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }

                    val visibleItems = remember(state.items, filterTab) {
                        when (filterTab) {
                            1 -> state.items.filter { !it.isVideo }
                            2 -> state.items.filter { it.isVideo }
                            else -> state.items
                        }
                    }

                    if (visibleItems.isEmpty()) {
                        GlassCard(modifier = Modifier.fillMaxWidth().weight(1f), cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No Saved Chat Media Yet",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Every photo & video shared in your chats is archived here privately — never in your phone Gallery — and survives deletions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(visibleItems, key = { it.id }) { item ->
                                val modelSource: Any = remember(item.localFilePath, item.remoteUrl) {
                                    val file = item.localFilePath.takeIf { it.isNotBlank() }?.let(::File)
                                    if (file != null && file.exists()) file else item.remoteUrl
                                }
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(0.85f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(GlassSurface)
                                        .border(1.dp, GlassBorderLight.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .clickable { selectedMedia = item }
                                        .testTag("secret_vault_item_${item.id}")
                                ) {
                                    AsyncImage(
                                        model = modelSource,
                                        contentDescription = if (item.isVideo) "Private chat video" else "Private chat photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (item.isVideo) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Video",
                                                tint = NeonCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .background(Color.Black.copy(alpha = 0.6f))
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = item.senderName.ifBlank { "Chat" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasswordEditor) {
        VaultPasswordConfigDialog(
            hasExistingPassword = state.hasPassword,
            onSavePassword = { pwd ->
                viewModel.setSecretMediaVaultPassword(pwd)
                showPasswordEditor = false
            },
            onRemovePassword = {
                viewModel.clearSecretMediaVaultPassword()
                unlocked = true
                showPasswordEditor = false
            },
            onDismiss = { showPasswordEditor = false }
        )
    }

    val previewItem = selectedMedia
    if (previewItem != null) {
        SecretMediaFullscreenViewer(
            item = previewItem,
            onDelete = {
                viewModel.deleteSecretVaultMediaItem(previewItem.id)
                selectedMedia = null
            },
            onDismiss = { selectedMedia = null }
        )
    }
}

@Composable
private fun VaultPasswordConfigDialog(
    hasExistingPassword: Boolean,
    onSavePassword: (String) -> Unit,
    onRemovePassword: () -> Unit,
    onDismiss: () -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = {
            Text(
                text = if (hasExistingPassword) "Change Vault Password" else "Set Vault Password",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Protect your private chat photos & videos with a password (min 4 characters).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = pwd,
                    onValueChange = {
                        pwd = it
                        errorMsg = null
                    },
                    label = { Text("New Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = confirmPwd,
                    onValueChange = {
                        confirmPwd = it
                        errorMsg = null
                    },
                    label = { Text("Confirm Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                errorMsg?.let {
                    Text(it, color = NeonDanger, style = MaterialTheme.typography.labelSmall)
                }
                if (hasExistingPassword) {
                    TextButton(
                        onClick = onRemovePassword,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Remove Password Lock", color = NeonDanger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = pwd.trim()
                    when {
                        clean.length < 4 -> errorMsg = "Password must be at least 4 characters"
                        clean != confirmPwd.trim() -> errorMsg = "Passwords do not match"
                        else -> onSavePassword(clean)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
            ) {
                Text("Save Password", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NeonCyan)
            }
        }
    )
}

@Composable
private fun SecretMediaFullscreenViewer(
    item: SecretVaultMediaItem,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val mediaUri = remember(item.localFilePath, item.remoteUrl) {
        val f = item.localFilePath.takeIf { it.isNotBlank() }?.let(::File)
        if (f != null && f.exists()) Uri.fromFile(f) else Uri.parse(item.remoteUrl)
    }
    val dateLabel = remember(item.savedAt) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(item.savedAt))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (item.isVideo) {
                val player = remember(mediaUri) {
                    com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
                        repeatMode = Player.REPEAT_MODE_ONE
                        setMediaItem(MediaItem.fromUri(mediaUri))
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(player) {
                    onDispose {
                        runCatching { player.stop() }
                        runCatching { player.release() }
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = true
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = mediaUri,
                    contentDescription = "Vault photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "From: ${item.senderName}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete from Vault",
                        tint = NeonDanger
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close preview",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
