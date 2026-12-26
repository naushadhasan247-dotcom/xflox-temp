package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshfaris.xflox.ui.components.CyberGlassPillToggle
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel

enum class ActiveSettingsSheet {
    HIDDEN_WORDS,
    FAVORITES,
    MUTED_ACCOUNTS,
    CONTENT_PREFERENCES,
    ARCHIVING_DOWNLOADS,
    ACCESSIBILITY,
    LANGUAGE,
    DATA_USAGE,
    REELS_HANDS_FREE,
    TEEN_SUPERVISION,
    YOUR_DASHBOARD,
    ACCOUNT_TYPE,
    ORDERS_PAYMENTS,
    HELP_SUPPORT,
    PRIVACY_CENTER,
    ACCOUNT_STATUS,
    ABOUT_XFLOX,
    APPEARANCE_THEME,
    CUSTOM_WALLPAPER,
    OWNER_PRIVACY_SHIELD,
    CALCULATOR
}

@Composable
fun SettingsHubDialogHost(
    sheet: ActiveSettingsSheet,
    viewModel: XfloxViewModel,
    onOpenLiveSupport: () -> Unit,
    onOpenXai: () -> Unit = {},
    onDismiss: () -> Unit
) {
    when (sheet) {
        ActiveSettingsSheet.HIDDEN_WORDS -> HiddenWordsDialog(viewModel, onDismiss)
        ActiveSettingsSheet.FAVORITES -> UserFilterListDialog(
            title = "Favorites",
            subtitle = "Prioritized creators",
            isFavorites = true,
            viewModel = viewModel,
            onDismiss = onDismiss
        )
        ActiveSettingsSheet.MUTED_ACCOUNTS -> UserFilterListDialog(
            title = "Muted Accounts",
            subtitle = "Hidden from feeds",
            isFavorites = false,
            viewModel = viewModel,
            onDismiss = onDismiss
        )
        ActiveSettingsSheet.CONTENT_PREFERENCES -> ContentPreferencesDialog(viewModel, onDismiss)
        ActiveSettingsSheet.ARCHIVING_DOWNLOADS -> ArchivingDownloadsDialog(viewModel, onDismiss)
        ActiveSettingsSheet.ACCESSIBILITY -> AccessibilityDialog(viewModel, onDismiss)
        ActiveSettingsSheet.LANGUAGE -> LanguageDialog(viewModel, onDismiss)
        ActiveSettingsSheet.DATA_USAGE -> DataUsageDialog(viewModel, onDismiss)
        ActiveSettingsSheet.REELS_HANDS_FREE -> ReelsHandsFreeDialog(viewModel, onDismiss)
        ActiveSettingsSheet.TEEN_SUPERVISION -> TeenSupervisionDialog(viewModel, onDismiss)
        ActiveSettingsSheet.YOUR_DASHBOARD -> DashboardDialog(viewModel, onDismiss)
        ActiveSettingsSheet.ACCOUNT_TYPE -> AccountTypeDialog(viewModel, onDismiss)
        ActiveSettingsSheet.ORDERS_PAYMENTS -> OrdersPaymentsDialog(viewModel, onDismiss)
        ActiveSettingsSheet.HELP_SUPPORT -> HelpSupportDialog(viewModel, onOpenLiveSupport, onOpenXai, onDismiss)
        ActiveSettingsSheet.PRIVACY_CENTER -> PrivacyCenterDialog(onDismiss)
        ActiveSettingsSheet.ACCOUNT_STATUS -> AccountStatusDialog(viewModel, onDismiss)
        ActiveSettingsSheet.ABOUT_XFLOX -> AboutXfloxDialog(onDismiss)
        ActiveSettingsSheet.APPEARANCE_THEME -> AppThemeDialog(viewModel, onDismiss)
        ActiveSettingsSheet.CUSTOM_WALLPAPER -> CustomWallpaperDialog(viewModel, onDismiss)
        ActiveSettingsSheet.OWNER_PRIVACY_SHIELD -> OwnerPrivacyShieldDialog(viewModel, onDismiss)
        ActiveSettingsSheet.CALCULATOR -> AiVoiceCalculatorDialog(onDismiss = onDismiss)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HiddenWordsDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var wordInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Hidden Words", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Filter captions containing these words.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = wordInput,
                        onValueChange = { wordInput = it },
                        label = { Text("Add filtered word") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = dialogFieldColors()
                    )
                    IconButton(
                        onClick = {
                            if (wordInput.isNotBlank()) {
                                viewModel.addHiddenWord(wordInput)
                                wordInput = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add hidden word", tint = NeonCyan)
                    }
                }
                if (prefs.hiddenWords.isEmpty()) {
                    Text("No hidden words configured yet.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        prefs.hiddenWords.forEach { word ->
                            InputChip(
                                selected = true,
                                onClick = { viewModel.removeHiddenWord(word) },
                                label = { Text(word) },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove $word", modifier = Modifier.size(16.dp))
                                },
                                colors = InputChipDefaults.inputChipColors(
                                    selectedContainerColor = NeonMagenta.copy(alpha = 0.22f),
                                    selectedLabelColor = TextPrimary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) }
        }
    )
}

@Composable
private fun UserFilterListDialog(
    title: String,
    subtitle: String,
    isFavorites: Boolean,
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeSet = if (isFavorites) prefs.favoritesUids else prefs.mutedUids
    val candidates = users.filter { it.uid != viewModel.currentUserId }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                if (candidates.isEmpty()) {
                    Text(
                        text = "No creator accounts loaded yet.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    candidates.forEach { user ->
                        val selected = user.uid in activeSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    if (isFavorites) viewModel.toggleFavoriteUser(user.uid)
                                    else viewModel.toggleMutedUser(user.uid)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAvatar(photoUrl = user.photoUrl, displayName = user.displayName, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(user.handle.ifBlank { user.shortCode }, color = NeonCyan, style = MaterialTheme.typography.labelSmall)
                            }
                            CyberGlassPillToggle(
                                checked = selected,
                                onCheckedChange = {
                                    if (isFavorites) viewModel.toggleFavoriteUser(user.uid)
                                    else viewModel.toggleMutedUser(user.uid)
                                },
                                accentStart = NeonMagenta,
                                accentEnd = NeonCyan
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) }
        }
    )
}

@Composable
private fun ContentPreferencesDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val modes = listOf("Balanced", "Strict Sensitive Filter", "Creator Discovery Boost")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Content Preferences", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { viewModel.setContentPreferenceMode(mode) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = prefs.contentPreferenceMode == mode,
                            onClick = { viewModel.setContentPreferenceMode(mode) },
                            colors = RadioButtonDefaults.colors(selectedColor = NeonMagenta)
                        )
                        Text(mode, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Save", color = NeonCyan) } }
    )
}

@Composable
private fun ArchivingDownloadsDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Archiving & Downloading", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Allow saving Stories & Reels locally", color = TextPrimary, modifier = Modifier.weight(1f))
                CyberGlassPillToggle(
                    checked = prefs.allowDownloads,
                    onCheckedChange = { viewModel.setAllowDownloads(it) },
                    accentStart = NeonCyan,
                    accentEnd = NeonMint
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) } }
    )
}

@Composable
private fun AccessibilityDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Accessibility", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("High-contrast Reels & Story captions", color = TextPrimary, modifier = Modifier.weight(1f))
                CyberGlassPillToggle(
                    checked = prefs.highContrastCaptions,
                    onCheckedChange = { viewModel.setHighContrastCaptions(it) },
                    accentStart = NeonMint,
                    accentEnd = NeonCyan
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) } }
    )
}

@Composable
private fun LanguageDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val languages = com.arshfaris.xflox.model.AppLocalization.supportedLanguages
    var selectedLang by remember(prefs.languageLabel) { mutableStateOf(prefs.languageLabel) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = {
            Text(
                text = com.arshfaris.xflox.model.AppLocalization.translate("Language & Translations", selectedLang),
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                languages.forEach { lang ->
                    val isSelected = selectedLang == lang
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(
                                color = if (isSelected) NeonCyan.copy(alpha = 0.14f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedLang = lang }
                            .padding(horizontal = 4.dp)
                            .testTag("lang_option_${lang.substringBefore(" ").lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedLang = lang },
                            colors = RadioButtonDefaults.colors(selectedColor = NeonCyan)
                        )
                        Text(
                            text = lang,
                            color = if (isSelected) NeonCyan else TextPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = com.arshfaris.xflox.model.AppLocalization.translate("Cancel", selectedLang),
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    viewModel.setLanguageLabel(selectedLang)
                    viewModel.postStatusMessage(
                        com.arshfaris.xflox.model.AppLocalization.translate("Language updated", selectedLang)
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("lang_apply_button")
            ) {
                Text(
                    text = com.arshfaris.xflox.model.AppLocalization.translate("Apply", selectedLang),
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
private fun DataUsageDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Data Usage & Media Quality", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Optimize video quality for lower data use.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Data Saver Mode", color = TextPrimary)
                    CyberGlassPillToggle(
                        checked = prefs.dataSaverEnabled,
                        onCheckedChange = { viewModel.setDataSaver(it) },
                        accentStart = NeonOrange,
                        accentEnd = NeonMagenta
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) } }
    )
}

@Composable
private fun ReelsHandsFreeDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setReelsVoiceControlEnabled(true)
        } else {
            viewModel.setReelsVoiceControlEnabled(false)
            viewModel.postStatusMessage("Microphone permission is needed for Reels voice commands")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = {
            Text(
                text = "Reels Voice & Hand Gesture",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Hands-free Reels controls.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = NeonCyan
                                )
                                Text(
                                    text = "Voice Commands",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            CyberGlassPillToggle(
                                checked = prefs.reelsVoiceControlEnabled,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        viewModel.setReelsVoiceControlEnabled(false)
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            viewModel.setReelsVoiceControlEnabled(true)
                                        } else {
                                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                accentStart = NeonCyan,
                                accentEnd = NeonMagenta,
                                testTag = "toggle_reels_voice_control"
                            )
                        }
                        Text(
                            text = "Say: \"Next\" / \"Reels upar karo\" / \"Aage\" (Next Reel) • \"Back\" / \"Piche\" / \"Neeche\" (Previous Reel) • \"Pause\" / \"Play\".",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PanTool,
                                    contentDescription = null,
                                    tint = NeonMagenta
                                )
                                Text(
                                    text = "Hand Gesture (Air Wave)",
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            CyberGlassPillToggle(
                                checked = prefs.reelsHandGestureEnabled,
                                onCheckedChange = { viewModel.setReelsHandGestureEnabled(it) },
                                accentStart = NeonMagenta,
                                accentEnd = NeonOrange,
                                testTag = "toggle_reels_hand_gesture"
                            )
                        }
                        Text(
                            text = "Wave your hand near the top front sensor: 1 wave = Next Reel • 2 quick waves = Back Reel.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) } }
    )
}

@Composable
private fun TeenSupervisionDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Supervision for Teen Accounts", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mutual-only messaging & wellness limits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enable Teen Safety Guard", color = TextPrimary, modifier = Modifier.weight(1f))
                    CyberGlassPillToggle(
                        checked = prefs.teenSupervisionEnabled,
                        onCheckedChange = { viewModel.setTeenSupervision(it) },
                        accentStart = NeonMint,
                        accentEnd = NeonCyan
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) } }
    )
}

@Composable
private fun DashboardDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val reels by viewModel.reels.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()

    val myReels = reels.filter { it.authorUid == viewModel.currentUserId }
    val totalLikes = myReels.sumOf { it.likes.size }
    val myStories = stories.count { it.authorUid == viewModel.currentUserId }
    val mutualCount = followers.intersect(following).size

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Your Dashboard", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Account Mode: ${profile.accountType}",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonGold
                )
                val totalFollowers = viewModel.totalFollowersFor(profile, realFollowersOverride = followers.size)
                DashboardStatRow("Followers", com.arshfaris.xflox.model.formatCompactCount(totalFollowers), NeonOrange)
                DashboardStatRow("Following", com.arshfaris.xflox.model.formatCompactCount(following.size), NeonMagenta)
                DashboardStatRow("Mutual Unlocked Chats", mutualCount.toString(), NeonMint)
                DashboardStatRow("Reels Published", myReels.size.toString(), NeonCyan)
                DashboardStatRow("Total Reel Likes", totalLikes.toString(), NeonGold)
                DashboardStatRow("Active 24h Stories", myStories.toString(), NeonCyan)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) } }
    )
}

@Composable
private fun DashboardStatRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GlassSurface, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = accent, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun AccountTypeDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val types = listOf("Personal", "Creator")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Account Type & Tools", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Personal or Creator tools.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                types.forEach { type ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { viewModel.switchAccountType(type) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = prefs.accountType == type,
                            onClick = { viewModel.switchAccountType(type) },
                            colors = RadioButtonDefaults.colors(selectedColor = NeonMagenta)
                        )
                        Text("$type Account", color = TextPrimary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = NeonCyan) } }
    )
}

@Composable
private fun OrdersPaymentsDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Orders & Payments", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Account Standing: ${profile.accountType}",
                    style = MaterialTheme.typography.titleSmall,
                    color = NeonGold
                )
                Text(
                    text = "No active orders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) } }
    )
}

@Composable
private fun HelpSupportDialog(
    viewModel: XfloxViewModel,
    onOpenLiveSupport: () -> Unit,
    onOpenXai: () -> Unit,
    onDismiss: () -> Unit
) {
    val tickets by viewModel.supportTickets.collectAsStateWithLifecycle()
    var category by remember { mutableStateOf("Account") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Help & Support", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenXai()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("help_open_xai_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonCyan)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Ask XAI Support Assistant", color = NeonCyan)
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenLiveSupport()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("help_open_live_chat_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = NeonMint)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Live Chat with Xflox Support Team", color = NeonMint)
                }

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (Account / Calls / Reels)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_ticket_subject_input"),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Describe your issue") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_ticket_message_input"),
                    colors = dialogFieldColors()
                )

                Button(
                    onClick = {
                        viewModel.submitSupportTicket(category, subject, message) {
                            subject = ""
                            message = ""
                        }
                    },
                    enabled = subject.isNotBlank() && message.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("submit_support_ticket_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
                ) {
                    Text("Submit Ticket", color = Color.White, fontWeight = FontWeight.Bold)
                }

                if (tickets.isNotEmpty()) {
                    Text("Your Tickets (${tickets.size})", color = NeonCyan, style = MaterialTheme.typography.labelLarge)
                    tickets.take(3).forEach { ticket ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(ticket.subject, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text("${ticket.category} • ${ticket.status}", color = NeonMint, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) } }
    )
}

@Composable
private fun PrivacyCenterDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Xflox Privacy Center", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrivacyBullet("Mutual Follow-Back Rule: Messages and HD calls stay locked until both accounts follow back.")
                PrivacyBullet("Anti-Screenshot Shield: FLAG_SECURE blocks screenshots and screen recordings inside protected chats.")
                PrivacyBullet("Self-Destruct Timers: Configure 10s, 1m, or 24h auto-deletion per conversation.")
                PrivacyBullet("Call Locks & Instant Block: Mute incoming calls while keeping text chat active, or block instantly.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got It", color = NeonCyan) } }
    )
}

@Composable
private fun PrivacyBullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
        Text(text, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AccountStatusDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Account Status", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonMint, modifier = Modifier.size(28.dp))
                Column {
                    Text(
                        text = if (profile.isSuspended) "Restricted" else "In Good Standing",
                        color = NeonMint,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Account in good standing.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) } }
    )
}

@Composable
private fun AboutXfloxDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("About Xflox", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Xflox Social • Version 1.0", color = NeonCyan, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Version 1.0",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) } }
    )
}

@Composable
private fun AppThemeDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activePalette = com.arshfaris.xflox.ui.theme.XfloxAppTheme.fromId(prefs.appThemeId)
    val themes = com.arshfaris.xflox.ui.theme.XfloxAppTheme.entries

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = activePalette.surfaceElevated,
        title = {
            Text(
                text = "Dark Neon Themes",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Choose a dark neon theme.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                themes.forEachIndexed { index, theme ->
                    val selected = activePalette == theme
                    GlassCard(
                        cornerRadius = 16.dp,
                        borderBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                            if (selected) {
                                listOf(theme.primaryAccent, theme.secondaryAccent, theme.tertiaryAccent)
                            } else {
                                listOf(GlassBorderLight, GlassBorderLight)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setAppTheme(theme.id) }
                            .testTag("theme_option_${theme.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) theme.bgMid.copy(alpha = 0.72f)
                                    else theme.bgTop.copy(alpha = 0.45f)
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(
                                        color = theme.bgTop,
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                                    .padding(3.dp)
                                    .background(
                                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                            listOf(theme.primaryAccent, theme.secondaryAccent, theme.tertiaryAccent)
                                        ),
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${theme.label}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) theme.primaryAccent else TextPrimary
                                )
                                Text(
                                    text = theme.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected theme",
                                    tint = theme.primaryAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = activePalette.primaryAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun CustomWallpaperDialog(viewModel: XfloxViewModel, onDismiss: () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val palette = com.arshfaris.xflox.ui.theme.LocalXfloxThemePalette.current
    val wallpaperFile = remember(prefs.customWallpaperPath) {
        prefs.customWallpaperPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
    }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomWallpaper(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = {
            Text(
                text = "Set Custom Chat/App Wallpaper",
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pick a photo background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .background(
                            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
                            ),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .testTag("custom_wallpaper_preview"),
                    contentAlignment = Alignment.Center
                ) {
                    if (wallpaperFile != null) {
                        val previewBlurModifier = if (
                            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                            prefs.wallpaperBlurDp > 0.5f
                        ) {
                            Modifier.blur(prefs.wallpaperBlurDp.dp)
                        } else {
                            Modifier
                        }
                        androidx.compose.material3.Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(152.dp)) {
                                coil.compose.AsyncImage(
                                    model = wallpaperFile,
                                    contentDescription = "Selected custom wallpaper",
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(152.dp)
                                        .then(previewBlurModifier)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(152.dp)
                                        .background(Color.Black.copy(alpha = prefs.wallpaperDimAlpha))
                                )
                            }
                        }
                    }
                    Text(
                        text = if (wallpaperFile != null) {
                            "${prefs.wallpaperBlurDp.toInt()}dp Blur"
                        } else {
                            palette.label
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Background Blur",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = if (prefs.wallpaperBlurDp <= 0.5f) "Off" else "${prefs.wallpaperBlurDp.toInt()} dp",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.primaryAccent
                        )
                    }
                    androidx.compose.material3.Slider(
                        value = prefs.wallpaperBlurDp,
                        onValueChange = { viewModel.setWallpaperBlurDp(it) },
                        valueRange = 0f..24f,
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = palette.primaryAccent,
                            activeTrackColor = palette.primaryAccent,
                            inactiveTrackColor = GlassBorderLight
                        ),
                        modifier = Modifier.testTag("wallpaper_blur_slider")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Background Dimness",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "${(prefs.wallpaperDimAlpha * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.secondaryAccent
                        )
                    }
                    androidx.compose.material3.Slider(
                        value = prefs.wallpaperDimAlpha,
                        onValueChange = { viewModel.setWallpaperDimAlpha(it) },
                        valueRange = 0.15f..0.85f,
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = palette.secondaryAccent,
                            activeTrackColor = palette.secondaryAccent,
                            inactiveTrackColor = GlassBorderLight
                        ),
                        modifier = Modifier.testTag("wallpaper_dim_slider")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            photoPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pick_custom_wallpaper_button")
                    ) {
                        Text("Pick Photo", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.clearCustomWallpaper()
                            viewModel.setWallpaperBlurDp(0f)
                            viewModel.setWallpaperDimAlpha(0.45f)
                        },
                        enabled = wallpaperFile != null || prefs.wallpaperBlurDp > 0.5f || kotlin.math.abs(prefs.wallpaperDimAlpha - 0.45f) > 0.02f,
                        border = BorderStroke(1.dp, GlassBorderLight),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reset_custom_wallpaper_button")
                    ) {
                        Text("Reset Background", color = TextPrimary, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = palette.primaryAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun OwnerPrivacyShieldDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val palette = com.arshfaris.xflox.ui.theme.LocalXfloxThemePalette.current
    val faceStore = remember(context) { com.arshfaris.xflox.security.OwnerFaceTemplateStore(context) }
    val faceRevision by com.arshfaris.xflox.security.OwnerFaceTemplateStore.revision.collectAsStateWithLifecycle()
    val savedTemplate = remember(faceStore, faceRevision) { faceStore.loadTemplate() }
    var showFaceScanner by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showFaceScanner = true
        } else {
            viewModel.postStatusMessage("Camera permission is needed to register your face")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Owner-Only Anti-Peeping Shield",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Lock-free single-face chat protection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // 1. Owner Face Registration Card
                GlassCard(
                    cornerRadius = 16.dp,
                    borderBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        if (savedTemplate != null) listOf(NeonMint.copy(alpha = 0.78f), palette.primaryAccent.copy(alpha = 0.45f))
                        else listOf(NeonOrange.copy(alpha = 0.65f), palette.secondaryAccent.copy(alpha = 0.40f))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Owner Face Data",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (savedTemplate != null) NeonMint else TextPrimary
                            )
                            Text(
                                text = if (savedTemplate != null) {
                                    "Registered locally (${savedTemplate.sampleCount} angles saved • never uploaded)"
                                } else {
                                    "No owner face saved yet. Register once to enable silent face matching."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        showFaceScanner = true
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("owner_shield_register_face_button")
                            ) {
                                Text(
                                    text = if (savedTemplate != null) "Re-scan Owner Face" else "Register Owner Face",
                                    color = Color(0xFF040711),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (savedTemplate != null) {
                                OutlinedButton(
                                    onClick = {
                                        faceStore.deleteTemplate()
                                        viewModel.postStatusMessage("Owner face data deleted from device")
                                    },
                                    border = BorderStroke(1.dp, NeonOrange.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("owner_shield_delete_face_button")
                                ) {
                                    Text("Delete Face Data", color = NeonOrange, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // 2. Master Lock-Free Face Shield Toggle
                OwnerShieldToggleRow(
                    title = "Enable Lock-Free Face Shield",
                    subtitle = "Front camera inside chats • FLAG_SECURE ON",
                    checked = prefs.ownerChatShieldEnabled,
                    accent = palette.primaryAccent,
                    testTag = "owner_shield_master_toggle",
                    onToggle = { enabled ->
                        viewModel.setOwnerChatShieldEnabled(enabled)
                        viewModel.setAntiPeepCameraEnabled(enabled)
                    }
                )

                OwnerShieldToggleRow(
                    title = "Auto-Hide on Touch & Notification",
                    subtitle = "Verify owner on pickup/tap & hide lockscreen previews",
                    checked = prefs.ownerAutoLockOnTouchAndNotification,
                    accent = NeonMint,
                    testTag = "owner_shield_touch_notif_toggle",
                    onToggle = { viewModel.setOwnerAutoLockOnTouchAndNotification(it) }
                )

                // 3. Complete Darkness Mode (Auto Screen-Flash Toggle)
                OwnerShieldToggleRow(
                    title = "Darkness Screen-Flash",
                    subtitle = "1s white flash in darkness",
                    checked = prefs.darknessScreenFlashEnabled,
                    accent = NeonCyan,
                    testTag = "owner_shield_darkness_flash_toggle",
                    onToggle = { viewModel.setDarknessScreenFlashEnabled(it) }
                )

                // 4. Secret Gesture Backup Toggle
                OwnerShieldToggleRow(
                    title = "Secret Header Triple-Tap",
                    subtitle = "Tap chat header 3x to toggle",
                    checked = prefs.secretHeaderTripleTapEnabled,
                    accent = NeonMagenta,
                    testTag = "owner_shield_triple_tap_toggle",
                    onToggle = { viewModel.setSecretHeaderTripleTapEnabled(it) }
                )

                // 5. Extra Anti-Peep Guards
                OwnerShieldToggleRow(
                    title = "Side-Tilt Shoulder-Surf Hide",
                    subtitle = "Hide when tilted sideways",
                    checked = prefs.antiPeepTiltEnabled,
                    accent = NeonGold,
                    testTag = "owner_shield_tilt_toggle",
                    onToggle = { viewModel.setAntiPeepTiltEnabled(it) }
                )

                OwnerShieldToggleRow(
                    title = "Hide on App Switch / Pause",
                    subtitle = "Blur on app switch",
                    checked = prefs.antiPeepAutoHideOnPause,
                    accent = NeonMint,
                    testTag = "owner_shield_pause_toggle",
                    onToggle = { viewModel.setAntiPeepAutoHideOnPause(it) }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("owner_shield_dialog_done")
            ) {
                Text("Done", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        }
    )

    if (showFaceScanner) {
        com.arshfaris.xflox.security.OwnerFaceRegistrationDialog(
            onRegistered = {
                viewModel.setOwnerChatShieldEnabled(true)
                viewModel.setOwnerAutoLockOnTouchAndNotification(true)
                viewModel.setAntiPeepCameraEnabled(true)
                viewModel.postStatusMessage("Owner face registered locally")
            },
            onDismiss = { showFaceScanner = false }
        )
    }
}

@Composable
private fun OwnerShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onToggle: (Boolean) -> Unit
) {
    GlassCard(
        cornerRadius = 16.dp,
        borderBrush = androidx.compose.ui.graphics.Brush.horizontalGradient(
            if (checked) listOf(accent.copy(alpha = 0.72f), accent.copy(alpha = 0.35f))
            else listOf(GlassBorderLight, GlassBorderLight)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (checked) accent else TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            CyberGlassPillToggle(
                checked = checked,
                onCheckedChange = onToggle
            )
        }
    }
}


