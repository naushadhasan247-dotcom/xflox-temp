package com.arshfaris.xflox.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PermDeviceInformation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.Alignment
import com.arshfaris.xflox.model.formatCompactCount
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arshfaris.xflox.ads.AdManager
import com.arshfaris.xflox.model.isVipActive
import com.arshfaris.xflox.ui.components.Cyber3DNeonBadge
import com.arshfaris.xflox.ui.components.CyberGlassPillToggle
import com.arshfaris.xflox.ui.components.FullScreenMediaViewerDialog
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.GlowingVipTickBadge
import com.arshfaris.xflox.ui.components.GradientHeaderTitle
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.MediaViewerPayload
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.components.typingLoveBubbleAnchor
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel

@Composable
fun ProfileSettingsScreen(
    viewModel: XfloxViewModel,
    onSignOut: () -> Unit,
    onOpenChat: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val reels by viewModel.reels.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val closeFriends by viewModel.closeFriends.collectAsStateWithLifecycle()
    val allUsers by viewModel.users.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val secretMediaVaultState by viewModel.secretMediaVaultState.collectAsStateWithLifecycle()
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val myApps by viewModel.myApps.collectAsStateWithLifecycle()

    val myPosts = remember(feedPosts, profile.uid) {
        feedPosts.filter { it.authorUid == profile.uid }
    }
    val myReels = remember(reels, profile.uid) {
        reels.filter { it.authorUid == profile.uid }
    }

    var showAllSettings by remember { mutableStateOf(false) }
    var selectedProfileTab by remember { mutableStateOf(0) } // 0 = Posts, 1 = Reels, 2 = Saved
    var selectedCollectionFilter by remember { mutableStateOf("All") }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEditDialog by remember { mutableStateOf(false) }
    var showStoryCreator by remember { mutableStateOf(false) }
    var activeMediaViewer by remember { mutableStateOf<MediaViewerPayload?>(null) }
    var showCloseFriendsDialog by remember { mutableStateOf(false) }
    var showVipAlertsSheet by remember { mutableStateOf(false) }
    var vipPickerTarget by remember { mutableStateOf<com.arshfaris.xflox.model.UserProfile?>(null) }
    var showVaultSettings by remember { mutableStateOf(false) }
    var showSecurityShield by remember { mutableStateOf(false) }
    var showSecretMediaVault by remember { mutableStateOf(false) }
    val securityManager = remember(context) { com.arshfaris.xflox.security.AntiHackSecurityManager(context) }
    val securitySessionStore = remember(context) { com.arshfaris.xflox.data.SupabaseSessionStore(context) }
    var currentAccessToken by remember { mutableStateOf("") }
    LaunchedEffect(showSecurityShield) {
        if (showSecurityShield) {
            currentAccessToken = securitySessionStore.loadSession()?.accessToken.orEmpty()
        }
    }
    val securityShieldState by remember(securityManager, viewModel.currentUserId) {
        securityManager.observeSecurityShield(viewModel.currentUserId)
    }.collectAsStateWithLifecycle(initialValue = com.arshfaris.xflox.security.SecurityShieldState())
    var showAppDisguiseDialog by remember { mutableStateOf(false) }
    var showBackupPassphraseDialog by remember { mutableStateOf(false) }
    var isExportBackupFlow by remember { mutableStateOf(true) }
    var isBackupWorking by remember { mutableStateOf(false) }
    var backupDialogError by remember { mutableStateOf<String?>(null) }
    var pendingBackupPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var backupStatusNote by remember { mutableStateOf<String?>(null) }
    val settingsScope = rememberCoroutineScope()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { targetUri ->
        val passphrase = pendingBackupPassphrase
        pendingBackupPassphrase = null
        if (targetUri == null || passphrase.isNullOrBlank()) {
            showBackupPassphraseDialog = false
            return@rememberLauncherForActivityResult
        }
        settingsScope.launch {
            isBackupWorking = true
            backupDialogError = null
            val res = viewModel.exportEncryptedChatBackup(passphrase)
            res.fold(
                onSuccess = { (bytes, count) ->
                    val writeOk = runCatching {
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                                out.write(bytes)
                                out.flush()
                            } ?: error("Unable to open destination file")
                        }
                    }
                    writeOk.onSuccess {
                        backupStatusNote = "Encrypted backup saved ($count messages)"
                        showBackupPassphraseDialog = false
                    }.onFailure { err ->
                        backupDialogError = err.localizedMessage ?: "Failed to write backup file"
                    }
                },
                onFailure = { err ->
                    backupDialogError = err.localizedMessage ?: "Failed to encrypt backup"
                }
            )
            isBackupWorking = false
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri == null) return@rememberLauncherForActivityResult
        settingsScope.launch {
            val readRes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                        ?: error("Unable to read backup file")
                }
            }
            readRes.onSuccess { bytes ->
                pendingRestoreBytes = bytes
                isExportBackupFlow = false
                backupDialogError = null
                showBackupPassphraseDialog = true
            }.onFailure { err ->
                backupStatusNote = err.localizedMessage ?: "Could not open backup file"
            }
        }
    }
    var showXaiAssistant by remember { mutableStateOf(false) }
    var showLiveSupportChat by remember { mutableStateOf(false) }
    var showMyAppsStore by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<ActiveSettingsSheet?>(null) }
    var connectionsSheetMode by remember { mutableStateOf<ConnectionsSheetMode?>(null) }
    var inspectedUserUid by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = showAllSettings) {
        showAllSettings = false
        showSearchBar = false
        searchQuery = ""
    }

    fun matchesQuery(title: String, subtitle: String = ""): Boolean {
        if (searchQuery.isBlank()) return true
        return title.contains(searchQuery, ignoreCase = true) ||
            subtitle.contains(searchQuery, ignoreCase = true)
    }

    fun shareProfileInvite() {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join me on X Flox (${profile.handle.ifBlank { profile.shortCode }}) for mutual-follow encrypted chats, 24h Stories & HD calls!"
            )
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share X Flox Profile"))
    }

    CosmicBackdrop(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!showAllSettings) {
            // Instagram-inspired Clean Profile View with Explicit Settings Gear & Arrow
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Profile Top Bar: [+] | username ⌄ | [Settings Gear]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { showStoryCreator = true },
                        modifier = Modifier.testTag("profile_top_add_story")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, GlassBorderLight, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add story",
                                tint = TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showEditDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = profile.handle.trim().removePrefix("@").ifBlank { profile.displayName.ifBlank { profile.shortCode } },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Edit profile",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Prominent glowing Settings Icon Button to reveal ALL settings
                    IconButton(
                        onClick = { showAllSettings = true },
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    ambientColor = NeonCyan,
                                    spotColor = NeonMagenta
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(NeonCyan.copy(alpha = 0.25f), NeonMagenta.copy(alpha = 0.28f))
                                    )
                                )
                                .border(
                                    1.2.dp,
                                    Brush.linearGradient(listOf(NeonCyan, NeonMagenta)),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Open all settings",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Avatar + Stats Row (Instagram layout)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clickable { showStoryCreator = true }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 2.5.dp,
                                    brush = Brush.sweepGradient(listOf(NeonCyan, NeonMagenta, NeonOrange, NeonViolet, NeonCyan)),
                                    shape = CircleShape
                                )
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatar(
                                photoUrl = profile.photoUrl,
                                displayName = profile.displayName,
                                size = 78.dp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(NeonCyan, NeonMagenta)))
                                .border(2.dp, CosmicBgTop, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add story",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = profile.displayName.ifBlank { "X Flox User" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (profile.isVipActive) {
                                GlowingVipTickBadge(size = 18.dp)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val totalFollowersText = formatCompactCount(
                                viewModel.totalFollowersFor(
                                    user = profile,
                                    realFollowersOverride = followers.size
                                )
                            )
                            ProfileStatColumn(
                                countText = formatCompactCount(myPosts.size + myReels.size),
                                label = "posts",
                                testTag = "profile_posts_stat",
                                onClick = {
                                    selectedProfileTab = 0
                                }
                            )
                            ProfileStatColumn(
                                countText = totalFollowersText,
                                label = "followers",
                                testTag = "profile_followers_button",
                                onClick = { connectionsSheetMode = ConnectionsSheetMode.FOLLOWERS }
                            )
                            ProfileStatColumn(
                                countText = formatCompactCount(following.size),
                                label = "following",
                                testTag = "profile_following_button",
                                onClick = { connectionsSheetMode = ConnectionsSheetMode.FOLLOWING }
                            )
                        }
                    }
                }

                // Bio + Copyable X Flox ID Chip
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (profile.bio.isNotBlank()) {
                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(profile.shortCode))
                                viewModel.postStatusMessage("Copied ${profile.shortCode}")
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .testTag("copy_id_button")
                        ) {
                            Text(
                                text = "ID: ${profile.shortCode}  •  ${com.arshfaris.xflox.model.tr("Copy")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Text(
                            text = prefs.accountType.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonOrange
                        )
                    }
                }

                // Action Buttons Row: Edit Profile | Share Profile | Settings ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("edit_profile_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorderLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.08f)
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(com.arshfaris.xflox.model.tr("Edit profile"), color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { shareProfileInvite() },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_profile_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorderLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.08f)
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(com.arshfaris.xflox.model.tr("Share profile"), color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { showAllSettings = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_settings_arrow_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = NeonCyan.copy(alpha = 0.14f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "All Settings",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Rewarded-Ad-Powered Glowing Yellow VIP Tick Card
                VipYellowTickCard(
                    vipUntilMs = profile.vipUntil,
                    viewModel = viewModel,
                    testTag = "profile_get_vip_card"
                )

                // Quick Shortcut Banner to Full Settings
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAllSettings = true }
                        .testTag("settings_shortcut_card"),
                    cornerRadius = 16.dp,
                    borderBrush = Brush.horizontalGradient(
                        listOf(NeonCyan.copy(alpha = 0.4f), NeonMagenta.copy(alpha = 0.4f))
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Cyber3DNeonBadge(
                            icon = Icons.Rounded.Shield,
                            accent = NeonCyan
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All Settings & Privacy",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "Vault Lock, XAI, Data Saver, Help & Log Out",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open settings",
                            tint = NeonCyan
                        )
                    }
                }

                // Close Friends Quick Manager Card
                val closeFriendAccent = Color(0xFF10B981)
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCloseFriendsDialog = true }
                        .testTag("manage_close_friends_button"),
                    cornerRadius = 16.dp,
                    borderBrush = Brush.horizontalGradient(
                        listOf(closeFriendAccent.copy(alpha = 0.55f), NeonCyan.copy(alpha = 0.4f))
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Cyber3DNeonBadge(
                            icon = Icons.Rounded.Star,
                            accent = closeFriendAccent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Close Friends List",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "${closeFriends.size} close friend${if (closeFriends.size == 1) "" else "s"} • Private green story ring",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Manage Close Friends",
                            tint = closeFriendAccent
                        )
                    }
                }

                // My Apps • App Store Quick Card
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showMyAppsStore = true }
                        .testTag("profile_my_apps_button"),
                    cornerRadius = 16.dp,
                    borderBrush = Brush.horizontalGradient(
                        listOf(NeonCyan.copy(alpha = 0.6f), NeonMagenta.copy(alpha = 0.55f))
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Cyber3DNeonBadge(
                            icon = Icons.Rounded.Storefront,
                            accent = NeonCyan
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My Apps • App Store",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = if (myApps.isEmpty()) {
                                    "Creator apps & instant APK installer"
                                } else {
                                    "${myApps.size} app${if (myApps.size == 1) "" else "s"} available • Tap to browse"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open My Apps Store",
                            tint = NeonCyan
                        )
                    }
                }

                // Posts / Reels / Saved Switcher Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    ProfileMediaTab(
                        icon = Icons.Rounded.GridOn,
                        label = "Posts",
                        selected = selectedProfileTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedProfileTab = 0 }
                    )
                    ProfileMediaTab(
                        icon = Icons.Rounded.Movie,
                        label = "Reels",
                        selected = selectedProfileTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedProfileTab = 1 }
                    )
                    ProfileMediaTab(
                        icon = Icons.Rounded.Bookmark,
                        label = "Saved",
                        selected = selectedProfileTab == 2,
                        modifier = Modifier.weight(1f).testTag("profile_tab_saved"),
                        onClick = { selectedProfileTab = 2 }
                    )
                }

                val collectionNames = remember(savedItems) {
                    listOf("All") + savedItems.values.map { it.collectionName }.filter { it.isNotBlank() }.distinct().sorted()
                }
                if (selectedProfileTab == 2 && savedItems.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(collectionNames, key = { it }) { col ->
                            val selected = col == selectedCollectionFilter
                            FilterChip(
                                selected = selected,
                                onClick = { selectedCollectionFilter = col },
                                label = { Text(col) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GlassSurface,
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                    labelColor = TextSecondary,
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }
                }

                // 3-Column Media Grid (Real user posts, reels & saved collections)
                val postLookup = remember(feedPosts) { feedPosts.associateBy { it.id } }
                val reelLookup = remember(reels) { reels.associateBy { it.id } }
                val gridItems = when (selectedProfileTab) {
                    0 -> myPosts.map { Triple(it.id, it.mediaUrl, it.isVideo) }
                    1 -> myReels.map { Triple(it.id, it.videoUrl, true) }
                    else -> {
                        val filteredSaved = savedItems.values
                            .filter { selectedCollectionFilter == "All" || it.collectionName == selectedCollectionFilter }
                            .sortedByDescending { it.savedAt }
                        filteredSaved.mapNotNull { item ->
                            if (item.isReel) {
                                reelLookup[item.id]?.let { Triple(it.id, it.videoUrl, true) }
                            } else {
                                postLookup[item.id]?.let { Triple(it.id, it.mediaUrl, it.isVideo) }
                            }
                        }
                    }
                }

                if (gridItems.isEmpty()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when (selectedProfileTab) {
                                    0 -> Icons.Rounded.GridOn
                                    1 -> Icons.Rounded.Movie
                                    else -> Icons.Rounded.Bookmark
                                },
                                contentDescription = null,
                                tint = NeonMagenta.copy(alpha = 0.8f),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = when (selectedProfileTab) {
                                    0 -> "No posts yet"
                                    1 -> "No reels yet"
                                    else -> "No saved items yet"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = if (selectedProfileTab == 2) {
                                    "Tap the bookmark icon on any post or reel to organize your Collections."
                                } else {
                                    "Use the + orb below to capture and share your first moment."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        gridItems.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowItems.forEach { (_, mediaUrl, isVideo) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.06f))
                                            .border(0.5.dp, GlassBorderLight.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                            .clickable(enabled = mediaUrl.isNotBlank()) {
                                                activeMediaViewer = MediaViewerPayload(
                                                    url = mediaUrl,
                                                    isVideo = isVideo,
                                                    title = profile.displayName.ifBlank { profile.handle }
                                                )
                                            }
                                    ) {
                                        AsyncImage(
                                            model = mediaUrl,
                                            contentDescription = if (isVideo) "User video post" else "User photo post",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (isVideo) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.Black.copy(alpha = 0.55f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Full Settings Screen (Opened via top-right Settings Icon or Arrow Button)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 188.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header with Back Arrow & glowing Search Icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            showAllSettings = false
                            showSearchBar = false
                            searchQuery = ""
                        },
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(CircleShape)
                            .background(GlassSurface.copy(alpha = 0.50f))
                            .border(1.dp, GlassBorderLight, CircleShape)
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to profile",
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        GradientHeaderTitle(text = "Settings")
                        Text(
                            text = "Privacy, Stories, Insights & XAI",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassSurface.copy(alpha = 0.50f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.5f), CircleShape)
                            .testTag("settings_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search settings",
                            tint = NeonCyan
                        )
                    }
                }

                AnimatedVisibility(visible = showSearchBar) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search settings, XAI, data saver...", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .typingLoveBubbleAnchor(searchQuery)
                            .testTag("settings_search_input"),
                        colors = dialogFieldColors()
                    )
                }

                // Compact Identity Card inside Settings
                if (searchQuery.isBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        borderBrush = Brush.linearGradient(
                            listOf(NeonCyan.copy(alpha = 0.55f), NeonGold.copy(alpha = 0.35f), NeonMagenta.copy(alpha = 0.40f))
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xD90E1628), Color(0xCC141B31), Color(0xD90B1020))
                                    )
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            UserAvatar(
                                photoUrl = profile.photoUrl,
                                displayName = profile.displayName,
                                size = 52.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = profile.displayName.ifBlank { "X Flox User" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (profile.isVipActive) {
                                        GlowingVipTickBadge(size = 17.dp)
                                    }
                                }
                                Text(
                                    text = "${profile.handle.trim().removePrefix("@").ifBlank { profile.displayName }} • ${profile.shortCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = NeonGold.copy(alpha = 0.08f)
                                )
                            ) {
                                Text("Edit", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Get VIP Yellow Tick Luxury Card
                    VipYellowTickCard(
                        vipUntilMs = profile.vipUntil,
                        viewModel = viewModel,
                        testTag = "settings_get_vip_card"
                    )
                }

            // Admin Dashboard (strictly visible ONLY for arshfaris23@gmail.com)
            if (isAdminUser && matchesQuery("Admin Dashboard Control Center", "Ban unban users activity blocks support vip reports")) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { showAdminPanel = true }
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                            .testTag("admin_control_center_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Cyber3DNeonBadge(
                            icon = Icons.Rounded.AdminPanelSettings,
                            accent = NeonGold
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Admin Dashboard",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = NeonGold
                            )
                            Text(
                                text = "Live users, messages, followers, blocks & Ban / Unban",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = NeonGold)
                    }
                }
            }

            // PRIVACY & SECURITY -> OWNER-ONLY ANTI-PEEPING SHIELD + CHAT LOCK & VAULT SECURITY + SECRET MEDIA VAULT
            val showOwnerShieldRow = matchesQuery(
                "Owner-Only Anti-Peeping Shield",
                "Owner privacy hide chat peek camera face register flash darkness triple tap screenshot"
            )
            val showChatVaultRow = matchesQuery(
                "Chat Lock & Vault Security",
                "Biometric Fingerprint Voice Passphrase PIN Intruder Selfie Security Questions"
            )
            val showSecretMediaRow = matchesQuery(
                "Secret Media Vault",
                "Private chat photos videos hidden gallery deleted unsend password lock"
            )
            val showShakeToHideRow = matchesQuery(
                "Emergency Shake-to-Hide (Panic Gesture)",
                "shake phone twice panic hide chat study notes scratchpad accelerometer emergency"
            )
            val showAppDisguiseRow = matchesQuery(
                "App Icon & Name Disguise",
                "calculator system notes hide app icon launcher alias stealth disguise"
            )
            if (showOwnerShieldRow || showChatVaultRow || showSecretMediaRow || showShakeToHideRow || showAppDisguiseRow) {
                SettingsSectionCard(title = "PRIVACY & SECURITY", accent = NeonCyan) {
                    SettingsActionRow(
                        icon = Icons.Rounded.Security,
                        title = "Security Shield (Anti-Hack)",
                        subtitle = buildString {
                            if (securityShieldState.isAccountFrozen) {
                                append("ACCOUNT FROZEN")
                            } else {
                                append("${securityShieldState.trustedDevices.size} trusted devices")
                                if (securityShieldState.pendingApprovals.isNotEmpty()) {
                                    append(" • ${securityShieldState.pendingApprovals.size} approval pending")
                                } else {
                                    append(" • Audit log & Panic Lock")
                                }
                            }
                        },
                        accent = when {
                            securityShieldState.isAccountFrozen -> NeonDanger
                            securityShieldState.pendingApprovals.isNotEmpty() -> NeonOrange
                            else -> NeonMint
                        },
                        testTag = "settings_security_shield",
                        onClick = { showSecurityShield = true }
                    )
                    SettingsRowDivider()
                    if (showOwnerShieldRow) {
                        val activeGuards = buildList {
                            add("Face Match")
                            if (prefs.darknessScreenFlashEnabled) add("Darkness Flash")
                            if (prefs.secretHeaderTripleTapEnabled) add("Triple-Tap")
                        }
                        SettingsActionRow(
                            icon = Icons.Rounded.Security,
                            title = "Owner-Only Anti-Peeping Shield",
                            subtitle = if (prefs.ownerChatShieldEnabled) {
                                "ON (Lock-Free) • ${activeGuards.joinToString(" • ")}"
                            } else {
                                "Lock-free face match • Darkness flash • Triple-tap backup"
                            },
                            accent = if (prefs.ownerChatShieldEnabled) NeonMint else NeonCyan,
                            testTag = "settings_owner_shield",
                            onClick = { activeSheet = ActiveSettingsSheet.OWNER_PRIVACY_SHIELD }
                        )
                    }
                    if (showOwnerShieldRow && (showChatVaultRow || showSecretMediaRow || showShakeToHideRow || showAppDisguiseRow)) SettingsRowDivider()
                    if (showChatVaultRow) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Shield,
                            title = "Chat Lock & Vault Security",
                            subtitle = if (vaultState.isConfigured && vaultState.pinHash.isNotBlank()) {
                                "Active • ${vaultState.lockedPeerUids.size} locked chats • ${vaultState.securityQuestions.size} recovery questions"
                            } else {
                                "Set up Fingerprint, Voice Passphrase, PIN, Intruder Selfie & Recovery"
                            },
                            accent = NeonCyan,
                            testTag = "settings_chat_lock_vault",
                            onClick = { showVaultSettings = true }
                        )
                    }
                    if (showChatVaultRow && (showSecretMediaRow || showShakeToHideRow || showAppDisguiseRow)) SettingsRowDivider()
                    if (showSecretMediaRow) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Lock,
                            title = "Secret Media Vault",
                            subtitle = buildString {
                                append(if (secretMediaVaultState.hasPassword) "Password Locked" else "Tap to set password")
                                append(" • ${secretMediaVaultState.items.size} saved chat photos/videos")
                            },
                            accent = NeonMagenta,
                            testTag = "settings_secret_media_vault",
                            onClick = { showSecretMediaVault = true }
                        )
                    }
                    if (showSecretMediaRow && (showShakeToHideRow || showAppDisguiseRow)) SettingsRowDivider()
                    if (showShakeToHideRow) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Emergency Shake-to-Hide (Panic Gesture)",
                            subtitle = "Double-shake to hide chat",
                            checked = prefs.emergencyShakeToHideEnabled,
                            accent = if (prefs.emergencyShakeToHideEnabled) NeonMint else NeonOrange,
                            testTag = "settings_emergency_shake_to_hide",
                            onCheckedChange = { viewModel.setEmergencyShakeToHideEnabled(it) }
                        )
                    }
                    if (showShakeToHideRow && showAppDisguiseRow) SettingsRowDivider()
                    if (showAppDisguiseRow) {
                        val disguiseMode = com.arshfaris.xflox.security.AppDisguiseMode.fromId(prefs.appDisguiseModeId)
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "App Icon & Name Disguise",
                            subtitle = disguiseMode.label,
                            accent = if (disguiseMode == com.arshfaris.xflox.security.AppDisguiseMode.DEFAULT) NeonCyan else NeonOrange,
                            testTag = "settings_app_disguise",
                            onClick = { showAppDisguiseDialog = true }
                        )
                    }
                }
            }

            // SMART LIGHTING & FLASH ALERTS (Front Edge Glow + Rear LED Flash)
            val showReelsEdgeGlowRow = matchesQuery(
                "Reels Edge Glow",
                "neon cyan magenta front screen edge lighting border reels calls messages glow"
            )
            val showCallFlashRow = matchesQuery(
                "Call Flash Alert",
                "rear camera flashlight led blink incoming call alert"
            )
            val showMessageFlashRow = matchesQuery(
                "Message Flash Alert",
                "rear camera flashlight led 3 blink burst new message notification"
            )
            val showBeatReactiveRow = matchesQuery(
                "Beat-Reactive Edge Glow",
                "music beat audio visualizer edge lighting pulse reels"
            )
            val showVipFriendsRow = matchesQuery(
                "VIP Friend Light & Vibe",
                "custom friend edge color vibration alert call message"
            )
            if (showReelsEdgeGlowRow || showBeatReactiveRow || showCallFlashRow || showMessageFlashRow || showVipFriendsRow) {
                SettingsSectionCard(title = "SMART LIGHTING & FLASH ALERTS", accent = NeonCyan) {
                    if (showReelsEdgeGlowRow) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Reels Edge Glow",
                            subtitle = "Sleek neon cyan & magenta border on Reels, calls & messages",
                            checked = prefs.reelsEdgeGlowEnabled,
                            accent = if (prefs.reelsEdgeGlowEnabled) NeonCyan else TextSecondary,
                            testTag = "settings_reels_edge_glow",
                            onCheckedChange = { viewModel.setReelsEdgeGlowEnabled(it) }
                        )
                    }
                    if (showReelsEdgeGlowRow && (showBeatReactiveRow || showCallFlashRow || showMessageFlashRow || showVipFriendsRow)) SettingsRowDivider()
                    if (showBeatReactiveRow) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Beat-Reactive Edge Glow",
                            subtitle = "Sync neon screen border pulse to Reels & music audio beats",
                            checked = prefs.beatReactiveEdgeGlowEnabled,
                            accent = if (prefs.beatReactiveEdgeGlowEnabled) NeonViolet else TextSecondary,
                            testTag = "settings_beat_reactive_edge_glow",
                            onCheckedChange = { viewModel.setBeatReactiveEdgeGlowEnabled(it) }
                        )
                    }
                    if (showBeatReactiveRow && (showCallFlashRow || showMessageFlashRow || showVipFriendsRow)) SettingsRowDivider()
                    if (showCallFlashRow) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.FlashOn,
                            title = "Call Flash Alert",
                            subtitle = "Rapidly blink rear LED flash during incoming calls until answered",
                            checked = prefs.callFlashAlertEnabled,
                            accent = if (prefs.callFlashAlertEnabled) NeonMagenta else TextSecondary,
                            testTag = "settings_call_flash_alert",
                            onCheckedChange = { viewModel.setCallFlashAlertEnabled(it) }
                        )
                    }
                    if (showCallFlashRow && (showMessageFlashRow || showVipFriendsRow)) SettingsRowDivider()
                    if (showMessageFlashRow) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Message Flash Alert",
                            subtitle = "Quick 3-flash rear LED burst on new messages (never on Reels)",
                            checked = prefs.messageFlashAlertEnabled,
                            accent = if (prefs.messageFlashAlertEnabled) NeonMint else TextSecondary,
                            testTag = "settings_message_flash_alert",
                            onCheckedChange = { viewModel.setMessageFlashAlertEnabled(it) }
                        )
                    }
                    if (showMessageFlashRow && showVipFriendsRow) SettingsRowDivider()
                    if (showVipFriendsRow) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Vibration,
                            title = "VIP Friend Light & Vibe",
                            subtitle = "${prefs.contactAlertStyles.size} custom friend alerts configured",
                            accent = NeonMagenta,
                            testTag = "settings_vip_friend_alerts",
                            onClick = { showVipAlertsSheet = true }
                        )
                    }
                }
            }

            // APPEARANCE & CUSTOM THEMES
            val showThemeRow = matchesQuery(
                "Dark Neon Themes",
                "Cyberpunk Cyan-Magenta Pure AMOLED Pitch Black Matrix Emerald Green Royal Purple-Gold Crimson Blood Neon Midnight Electric Blue appearance color"
            )
            val showWallpaperRow = matchesQuery(
                "Set Custom Chat/App Wallpaper",
                "background photo gallery blur dimness reset appearance"
            )
            if (showThemeRow || showWallpaperRow) {
                val activeTheme = com.arshfaris.xflox.ui.theme.XfloxAppTheme.fromId(prefs.appThemeId)
                SettingsSectionCard(title = "APPEARANCE & CUSTOM THEMES", accent = activeTheme.primaryAccent) {
                    if (showThemeRow) {
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Dark Neon Themes (6 Modes)",
                            subtitle = "${activeTheme.label} • ${activeTheme.description}",
                            accent = activeTheme.primaryAccent,
                            testTag = "settings_app_theme",
                            onClick = { activeSheet = ActiveSettingsSheet.APPEARANCE_THEME }
                        )
                        // Quick horizontal neon swatch selector directly in Settings
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.arshfaris.xflox.ui.theme.XfloxAppTheme.entries.forEach { mode ->
                                val isSelected = activeTheme == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.setAppTheme(mode.id) }
                                        .testTag("settings_quick_theme_${mode.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(mode.bgTop)
                                            .border(
                                                width = if (isSelected) 2.4.dp else 1.dp,
                                                brush = Brush.linearGradient(
                                                    if (isSelected) listOf(mode.primaryAccent, mode.secondaryAccent)
                                                    else listOf(GlassBorderLight, GlassBorderLight)
                                                ),
                                                shape = CircleShape
                                            )
                                            .padding(4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(mode.primaryAccent, mode.secondaryAccent)
                                                    )
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (showThemeRow && showWallpaperRow) SettingsRowDivider()
                    if (showWallpaperRow) {
                        SettingsActionRow(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = "Set Custom Chat/App Wallpaper",
                            subtitle = if (prefs.customWallpaperPath.isNotBlank()) {
                                "Photo active • ${prefs.wallpaperBlurDp.toInt()}dp blur • ${(prefs.wallpaperDimAlpha * 100).toInt()}% dim"
                            } else {
                                "Pick gallery photo, adjust blur/dimness or reset"
                            },
                            accent = activeTheme.secondaryAccent,
                            testTag = "settings_custom_wallpaper",
                            onClick = { activeSheet = ActiveSettingsSheet.CUSTOM_WALLPAPER }
                        )
                    }
                }
            }

            // TOUCHLESS AIR GESTURES (shared single CameraX session with Anti-Peeping Shield)
            val showAirGesturesMaster = matchesQuery(
                "Touchless Air Gestures",
                "hand wave fist thumbs up camera voice note reaction"
            )
            if (showAirGesturesMaster) {
                SettingsSectionCard(title = "TOUCHLESS AIR GESTURES", accent = NeonCyan) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Master Air Gestures",
                        subtitle = if (prefs.touchlessAirGesturesEnabled) {
                            "Active • Safely shares CameraX with Privacy Shield"
                        } else {
                            "Control chats hands-free using the front camera"
                        },
                        checked = prefs.touchlessAirGesturesEnabled,
                        accent = NeonCyan,
                        testTag = "settings_air_gestures_master",
                        onCheckedChange = { viewModel.setTouchlessAirGesturesEnabled(it) }
                    )
                    if (prefs.touchlessAirGesturesEnabled) {
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.SwipeRight,
                            title = "Open Palm Wave",
                            subtitle = "Wave to switch chat",
                            checked = prefs.airGesturePalmWaveEnabled,
                            accent = NeonCyan,
                            testTag = "settings_air_gesture_palm_wave",
                            onCheckedChange = { viewModel.setAirGesturePalmWaveEnabled(it) }
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Mic,
                            title = "Closed Fist Voice Note",
                            subtitle = "Hold to record • Open to send",
                            checked = prefs.airGestureClosedFistEnabled,
                            accent = NeonMagenta,
                            testTag = "settings_air_gesture_closed_fist",
                            onCheckedChange = { viewModel.setAirGestureClosedFistEnabled(it) }
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.ThumbUp,
                            title = "Thumbs Up Like",
                            subtitle = "Send Like reaction",
                            checked = prefs.airGestureThumbsUpEnabled,
                            accent = NeonMint,
                            testTag = "settings_air_gesture_thumbs_up",
                            onCheckedChange = { viewModel.setAirGestureThumbsUpEnabled(it) }
                        )
                    }
                }
            }

            // CALL EFFECTS & WATCH PARTY
            val showVoiceChanger = matchesQuery(
                "In-Call Voice Changer",
                "Normal Deep Bass Cyber Robot Chipmunk voice audio effects"
            )
            val showWatchTogether = matchesQuery(
                "Watch Together / Screen Share",
                "screen share watch party call overlay"
            )
            if (showVoiceChanger || showWatchTogether) {
                SettingsSectionCard(title = "CALL EFFECTS & WATCH PARTY", accent = NeonMagenta) {
                    if (showVoiceChanger) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "In-Call Voice Changer",
                            subtitle = "Normal • Bass • Robot • Chipmunk",
                            checked = prefs.callVoiceChangerEnabled,
                            accent = NeonViolet,
                            testTag = "settings_call_voice_changer",
                            onCheckedChange = { viewModel.setCallVoiceChangerEnabled(it) }
                        )
                    }
                    if (showVoiceChanger && showWatchTogether) SettingsRowDivider()
                    if (showWatchTogether) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Videocam,
                            title = "Watch Together / Screen Share",
                            subtitle = "In-call screen share",
                            checked = prefs.callWatchTogetherEnabled,
                            accent = NeonCyan,
                            testTag = "settings_call_watch_together",
                            onCheckedChange = { viewModel.setCallWatchTogetherEnabled(it) }
                        )
                    }
                }
            }

            // PERFORMANCE -> SMART BATTERY & DATA SAVER MODE
            val showSmartBatteryRow = matchesQuery(
                "Smart Battery & Data Saver Mode",
                "performance battery 20% low power glow bitrate camera sensors data saver"
            )
            if (showSmartBatteryRow) {
                val batteryStatus = com.arshfaris.xflox.security.LocalDeviceBatteryStatus.current
                val powerSaveNow = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
                SettingsSectionCard(title = "PERFORMANCE", accent = NeonMint) {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.BatterySaver,
                        title = "Smart Battery & Data Saver Mode",
                        subtitle = if (powerSaveNow) {
                            "ACTIVE NOW (${batteryStatus.levelPercent}%) • Glows reduced, bitrate lowered & cameras paused"
                        } else {
                            "Battery: ${batteryStatus.levelPercent}% • Auto-triggers below 20% (reduces glows, lowers bitrate & pauses cameras)"
                        },
                        checked = prefs.smartBatterySaverEnabled,
                        accent = if (powerSaveNow) NeonOrange else NeonMint,
                        testTag = "settings_smart_battery_saver",
                        onCheckedChange = { viewModel.setSmartBatterySaverEnabled(it) }
                    )
                }
            }

            // CHATS & STORAGE -> ENCRYPTED LOCAL CHAT BACKUP
            val showEncryptedBackupRow = matchesQuery(
                "Encrypted Local Chat Backup",
                "chats storage export restore backup history AES-256 local file"
            )
            if (showEncryptedBackupRow) {
                val lastBackupSummary = remember(prefs.lastBackupTimestampMs, prefs.lastBackupMessageCount, backupStatusNote) {
                    backupStatusNote ?: if (prefs.lastBackupTimestampMs > 0L) {
                        val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                        "Last backup: ${fmt.format(Date(prefs.lastBackupTimestampMs))} • ${prefs.lastBackupMessageCount} messages"
                    } else {
                        "AES-256-GCM encrypted local backup (.xfloxbak) • No cloud upload"
                    }
                }
                SettingsSectionCard(title = "CHATS & STORAGE", accent = NeonCyan) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(NeonCyan.copy(alpha = 0.16f))
                                    .border(1.dp, NeonCyan.copy(alpha = 0.50f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Backup,
                                    contentDescription = "Encrypted Local Chat Backup",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Encrypted Local Chat Backup",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = lastBackupSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (backupStatusNote != null) NeonMint else TextSecondary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = {
                                    isExportBackupFlow = true
                                    backupDialogError = null
                                    showBackupPassphraseDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = NeonCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_export_backup_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Backup,
                                        contentDescription = "Export Backup",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Export Backup",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    openBackupLauncher.launch(arrayOf("*/*"))
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = NeonMint.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.60f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_restore_backup_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDownload,
                                        contentDescription = "Restore Backup",
                                        tint = NeonMint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Restore Backup",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // INTERACTIONS
            val showHiddenWords = matchesQuery("Hidden Words", "filtered words")
            val showInviteFriends = matchesQuery("Follow & Invite Friends", "share xflox")
            if (showHiddenWords || showInviteFriends) {
                SettingsSectionCard(title = "INTERACTIONS", accent = NeonCyan) {
                    if (showHiddenWords) {
                        SettingsActionRow(
                            icon = Icons.Rounded.FilterList,
                            title = "Hidden Words",
                            subtitle = "${prefs.hiddenWords.size} filtered terms active",
                            accent = NeonCyan,
                            testTag = "settings_hidden_words",
                            onClick = { activeSheet = ActiveSettingsSheet.HIDDEN_WORDS }
                        )
                    }
                    if (showHiddenWords && showInviteFriends) SettingsRowDivider()
                    if (showInviteFriends) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Share,
                            title = "Follow & Invite Friends",
                            subtitle = "Share X Flox invite via native share sheet",
                            accent = NeonMagenta,
                            testTag = "settings_invite_friends",
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join me on X Flox (${profile.handle.ifBlank { profile.shortCode }}) for mutual-follow encrypted chats, 24h Stories & HD calls!"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Invite Friends to X Flox"))
                            }
                        )
                    }
                }
            }

            // WHAT YOU SEE & APP MEDIA
            val mediaItemsVisible = listOf(
                matchesQuery("Favorites"),
                matchesQuery("Muted Accounts"),
                matchesQuery("Content Preferences"),
                matchesQuery("Like & Share Counts"),
                matchesQuery("Device Permissions"),
                matchesQuery("Archiving & Downloading"),
                matchesQuery("Accessibility"),
                matchesQuery("Language & Translations"),
                matchesQuery("Data Usage & Media Quality", "Data Saver ExoPlayer"),
                matchesQuery("Reels Voice & Hand Gesture", "voice command hand gesture scroll next back upar"),
                matchesQuery("Supervision for Teen Accounts")
            ).any { it }

            if (mediaItemsVisible) {
                SettingsSectionCard(title = "WHAT YOU SEE & APP MEDIA", accent = NeonMagenta) {
                    if (matchesQuery("Favorites")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.StarBorder,
                            title = "Favorites",
                            subtitle = "${prefs.favoritesUids.size} creators prioritized",
                            accent = NeonGold,
                            onClick = { activeSheet = ActiveSettingsSheet.FAVORITES }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Muted Accounts")) {
                        SettingsActionRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeOff,
                            title = "Muted Accounts",
                            subtitle = "${prefs.mutedUids.size} muted profiles",
                            accent = NeonOrange,
                            onClick = { activeSheet = ActiveSettingsSheet.MUTED_ACCOUNTS }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Content Preferences")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Tune,
                            title = "Content Preferences",
                            subtitle = prefs.contentPreferenceMode,
                            accent = NeonCyan,
                            onClick = { activeSheet = ActiveSettingsSheet.CONTENT_PREFERENCES }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Like & Share Counts")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.FavoriteBorder,
                            title = "Like & Share Counts",
                            subtitle = "Show like counts on Reels",
                            checked = prefs.showLikeShareCounts,
                            accent = NeonMagenta,
                            testTag = "toggle_like_counts",
                            onCheckedChange = { viewModel.setShowLikeShareCounts(it) }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Device Permissions")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.PermDeviceInformation,
                            title = "Device Permissions",
                            subtitle = "Open Android system app permissions",
                            accent = NeonMint,
                            testTag = "settings_device_permissions",
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Archiving & Downloading")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Archive,
                            title = "Archiving & Downloading",
                            subtitle = if (prefs.allowDownloads) "Downloads enabled" else "Downloads off",
                            accent = NeonCyan,
                            onClick = { activeSheet = ActiveSettingsSheet.ARCHIVING_DOWNLOADS }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Accessibility")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility",
                            subtitle = if (prefs.highContrastCaptions) "High-contrast captions on" else "Standard captions",
                            accent = NeonMint,
                            onClick = { activeSheet = ActiveSettingsSheet.ACCESSIBILITY }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Language & Translations")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Language,
                            title = "Language & Translations",
                            subtitle = prefs.languageLabel,
                            accent = NeonCyan,
                            onClick = { activeSheet = ActiveSettingsSheet.LANGUAGE }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Data Usage & Media Quality", "Data Saver ExoPlayer")) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.DataUsage,
                            title = "Data Usage & Media Quality",
                            subtitle = if (prefs.dataSaverEnabled) "Data Saver ON" else "Full HD Reels streaming",
                            checked = prefs.dataSaverEnabled,
                            accent = NeonOrange,
                            testTag = "toggle_data_saver",
                            onCheckedChange = { viewModel.setDataSaver(it) }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Reels Voice & Hand Gesture", "voice command hand gesture scroll next back upar")) {
                        val voiceLabel = if (prefs.reelsVoiceControlEnabled) "Voice ON" else "Voice OFF"
                        val gestureLabel = if (prefs.reelsHandGestureEnabled) "Gesture ON" else "Gesture OFF"
                        SettingsActionRow(
                            icon = Icons.Rounded.RecordVoiceOver,
                            title = "Reels Voice & Hand Gesture",
                            subtitle = "$voiceLabel • $gestureLabel",
                            accent = NeonCyan,
                            testTag = "settings_reels_hands_free",
                            onClick = { activeSheet = ActiveSettingsSheet.REELS_HANDS_FREE }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Supervision for Teen Accounts")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.FamilyRestroom,
                            title = "Supervision for Teen Accounts",
                            subtitle = if (prefs.teenSupervisionEnabled) "Teen Safety Guard active" else "Configure family safety",
                            accent = NeonMint,
                            onClick = { activeSheet = ActiveSettingsSheet.TEEN_SUPERVISION }
                        )
                    }
                }
            }

            // INSIGHTS, SUPPORT & XAI
            val insightsVisible = listOf(
                matchesQuery("Your Dashboard"),
                matchesQuery("Account Type & Tools"),
                matchesQuery("Orders & Payments"),
                matchesQuery("Help & Support"),
                matchesQuery("XAI Support Assistant", "Gemini AI"),
                matchesQuery("AI Voice Calculator", "calculator hisaab mic voice math gemini"),
                matchesQuery("My Apps • App Store", "Creator Apps Download APK"),
                matchesQuery("Privacy Center"),
                matchesQuery("Account Status"),
                matchesQuery("About X Flox"),
                matchesQuery("Add Account")
            ).any { it }

            if (insightsVisible) {
                SettingsSectionCard(title = "INSIGHTS, SUPPORT & XAI", accent = NeonGold) {
                    if (matchesQuery("Your Dashboard")) {
                        val dashFollowersText = formatCompactCount(
                            viewModel.totalFollowersFor(profile, realFollowersOverride = followers.size)
                        )
                        SettingsActionRow(
                            icon = Icons.Rounded.Analytics,
                            title = "Your Dashboard",
                            subtitle = "$dashFollowersText followers • ${formatCompactCount(following.size)} following",
                            accent = NeonOrange,
                            onClick = { activeSheet = ActiveSettingsSheet.YOUR_DASHBOARD }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Account Type & Tools")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Badge,
                            title = "Account Type & Tools",
                            subtitle = "${prefs.accountType} Account",
                            accent = NeonMagenta,
                            onClick = { activeSheet = ActiveSettingsSheet.ACCOUNT_TYPE }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Orders & Payments")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Payment,
                            title = "Orders & Payments",
                            subtitle = "Creator payouts & billing status",
                            accent = NeonGold,
                            onClick = { activeSheet = ActiveSettingsSheet.ORDERS_PAYMENTS }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Help & Support")) {
                        SettingsActionRow(
                            icon = Icons.AutoMirrored.Rounded.HelpOutline,
                            title = "Help & Support",
                            subtitle = "Tickets & Chat",
                            accent = NeonMint,
                            testTag = "settings_help_support",
                            onClick = { activeSheet = ActiveSettingsSheet.HELP_SUPPORT }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("XAI Support Assistant", "Gemini AI")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "XAI Support Assistant",
                            subtitle = "AI Assistant",
                            accent = NeonCyan,
                            testTag = "xai_assistant_button",
                            onClick = { showXaiAssistant = true }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("AI Voice Calculator", "calculator hisaab mic voice math gemini")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Calculate,
                            title = "AI Voice Calculator",
                            subtitle = "Speak or type math • Writes steps & speaks answer",
                            accent = NeonMint,
                            testTag = "settings_ai_calculator",
                            onClick = { activeSheet = ActiveSettingsSheet.CALCULATOR }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("My Apps • App Store", "Creator Apps Download APK")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Storefront,
                            title = "My Apps • App Store",
                            subtitle = if (myApps.isEmpty()) "Browse & install creator apps" else "${myApps.size} creator app${if (myApps.size == 1) "" else "s"} ready",
                            accent = NeonMagenta,
                            testTag = "settings_my_apps_button",
                            onClick = { showMyAppsStore = true }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Privacy Center")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.PrivacyTip,
                            title = "Privacy Center",
                            subtitle = "Encryption & timers",
                            accent = NeonCyan,
                            onClick = { activeSheet = ActiveSettingsSheet.PRIVACY_CENTER }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Account Status")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.VerifiedUser,
                            title = "Account Status",
                            subtitle = if (profile.isSuspended) "Suspended" else "In good standing",
                            accent = NeonMint,
                            onClick = { activeSheet = ActiveSettingsSheet.ACCOUNT_STATUS }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("About X Flox")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.Info,
                            title = "About X Flox",
                            subtitle = "Version 1.0",
                            accent = NeonViolet,
                            onClick = { activeSheet = ActiveSettingsSheet.ABOUT_XFLOX }
                        )
                        SettingsRowDivider()
                    }
                    if (matchesQuery("Add Account")) {
                        SettingsActionRow(
                            icon = Icons.Rounded.PersonAdd,
                            title = "Add Account",
                            subtitle = "Switch account",
                            accent = NeonCyan,
                            testTag = "settings_add_account",
                            onClick = onSignOut
                        )
                    }
                }
            }

                // Log Out
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("sign_out_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = NeonDanger)
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = com.arshfaris.xflox.model.tr("Log Out"),
                        color = NeonDanger,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(viewModel = viewModel, onDismiss = { showEditDialog = false })
    }
    if (showStoryCreator) {
        StoryCreatorDialog(viewModel = viewModel, onDismiss = { showStoryCreator = false })
    }
    if (showSecurityShield) {
        SecurityShieldDashboardDialog(
            userId = viewModel.currentUserId,
            accessToken = currentAccessToken,
            onPanicLocked = { notice ->
                showSecurityShield = false
                viewModel.postStatusMessage(notice)
                onSignOut()
            },
            onDismiss = { showSecurityShield = false }
        )
    }
    if (showVaultSettings) {
        ChatLockVaultSettingsDialog(
            viewModel = viewModel,
            onDismiss = { showVaultSettings = false }
        )
    }
    if (showSecretMediaVault) {
        SecretMediaVaultDialog(
            viewModel = viewModel,
            onDismiss = { showSecretMediaVault = false }
        )
    }
    if (showAppDisguiseDialog) {
        AppDisguiseDialog(
            currentModeId = prefs.appDisguiseModeId,
            onSelectMode = { mode -> viewModel.setAppDisguiseMode(mode) },
            onDismiss = { showAppDisguiseDialog = false }
        )
    }
    if (showBackupPassphraseDialog) {
        BackupPassphraseDialog(
            isExport = isExportBackupFlow,
            isWorking = isBackupWorking,
            errorText = backupDialogError,
            onSubmit = { passphrase ->
                if (isExportBackupFlow) {
                    pendingBackupPassphrase = passphrase
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    exportBackupLauncher.launch("xflox_backup_$stamp.xfloxbak")
                } else {
                    val bytes = pendingRestoreBytes
                    if (bytes == null) {
                        backupDialogError = "No backup file selected"
                        return@BackupPassphraseDialog
                    }
                    settingsScope.launch {
                        isBackupWorking = true
                        backupDialogError = null
                        val res = viewModel.restoreEncryptedChatBackup(bytes, passphrase)
                        res.fold(
                            onSuccess = { restoredCount ->
                                backupStatusNote = "Restored $restoredCount messages from backup"
                                pendingRestoreBytes = null
                                showBackupPassphraseDialog = false
                            },
                            onFailure = { err ->
                                backupDialogError = err.localizedMessage ?: "Restore failed"
                            }
                        )
                        isBackupWorking = false
                    }
                }
            },
            onDismiss = {
                pendingBackupPassphrase = null
                pendingRestoreBytes = null
                backupDialogError = null
                showBackupPassphraseDialog = false
            }
        )
    }
    if (showXaiAssistant) {
        XaiSupportAssistantDialog(
            viewModel = viewModel,
            onOpenLiveSupport = {
                showXaiAssistant = false
                showLiveSupportChat = true
            },
            onDismiss = { showXaiAssistant = false }
        )
    }
    if (showLiveSupportChat) {
        LiveSupportChatDialog(
            viewModel = viewModel,
            threadUid = viewModel.currentUserId,
            onDismiss = { showLiveSupportChat = false }
        )
    }
    if (showMyAppsStore) {
        MyAppsStoreDialog(
            viewModel = viewModel,
            onDismiss = { showMyAppsStore = false }
        )
    }
    if (showAdminPanel && isAdminUser) {
        AdminControlCenterDialog(
            viewModel = viewModel,
            onDismiss = { showAdminPanel = false }
        )
    }
    if (showCloseFriendsDialog) {
        val candidateUsers = remember(allUsers, profile.uid) {
            allUsers.filter { it.uid != profile.uid && !it.isSuspended }
        }
        AlertDialog(
            onDismissRequest = { showCloseFriendsDialog = false },
            containerColor = com.arshfaris.xflox.ui.theme.GlassSurfaceElevated,
            title = { Text("Close Friends", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (candidateUsers.isEmpty()) {
                        Text(
                            text = "No users found",
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan
                        )
                    } else {
                        candidateUsers.forEach { user ->
                            val isSelected = user.uid in closeFriends
                            Surface(
                                onClick = { viewModel.toggleCloseFriend(user.uid) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) Color(0xFF10B981).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF10B981) else GlassBorderLight.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatar(photoUrl = user.photoUrl, displayName = user.displayName, size = 36.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName.ifBlank { "X Flox User" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = user.handle.ifBlank { user.shortCode },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Star,
                                        contentDescription = if (isSelected) "In Close Friends" else "Add to Close Friends",
                                        tint = if (isSelected) Color(0xFF10B981) else TextSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCloseFriendsDialog = false }) {
                    Text("Done", color = NeonCyan)
                }
            }
        )
    }
    if (showVipAlertsSheet) {
        val candidateUsers = remember(allUsers, profile.uid) {
            allUsers.filter { it.uid != profile.uid && !it.isSuspended }
        }
        AlertDialog(
            onDismissRequest = { showVipAlertsSheet = false },
            containerColor = com.arshfaris.xflox.ui.theme.GlassSurfaceElevated,
            title = {
                Column {
                    Text("VIP Friend Light & Vibe", color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Set custom edge light colors & vibrations per friend",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (candidateUsers.isEmpty()) {
                        Text(
                            text = "No friends available yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        candidateUsers.forEach { friend ->
                            val style = prefs.contactAlertStyles[friend.uid]
                            val edgePreset = style?.let { com.arshfaris.xflox.model.ContactEdgeColorPreset.fromId(it.edgeColorId) }
                            val vibPreset = style?.let { com.arshfaris.xflox.model.ContactVibrationPreset.fromId(it.vibrationId) }
                            val borderTint = edgePreset?.let { Color(it.primaryArgb.toInt()) } ?: GlassBorderLight.copy(alpha = 0.35f)
                            Surface(
                                onClick = { vipPickerTarget = friend },
                                shape = RoundedCornerShape(14.dp),
                                color = if (style != null) borderTint.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(1.dp, borderTint),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatar(photoUrl = friend.photoUrl, displayName = friend.displayName, size = 36.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = friend.displayName.ifBlank { "X Flox User" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (edgePreset != null && vibPreset != null) {
                                                "${edgePreset.label} • ${vibPreset.label}"
                                            } else {
                                                "Standard alert • Tap to customize"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (edgePreset != null) borderTint else TextSecondary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Customize alert",
                                        tint = if (edgePreset != null) borderTint else TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVipAlertsSheet = false }) {
                    Text("Done", color = NeonCyan)
                }
            }
        )
    }
    val vipTarget = vipPickerTarget
    if (vipTarget != null) {
        ContactAlertStyleDialog(
            peerName = vipTarget.displayName.ifBlank { "Friend" },
            currentStyle = prefs.contactAlertStyles[vipTarget.uid],
            onSave = { edgeColorId, vibrationId ->
                viewModel.setContactAlertStyle(vipTarget.uid, edgeColorId, vibrationId)
                vipPickerTarget = null
            },
            onReset = {
                viewModel.clearContactAlertStyle(vipTarget.uid)
                vipPickerTarget = null
            },
            onDismiss = { vipPickerTarget = null }
        )
    }
    val sheet = activeSheet
    if (sheet != null) {
        SettingsHubDialogHost(
            sheet = sheet,
            viewModel = viewModel,
            onOpenLiveSupport = { showLiveSupportChat = true },
            onOpenXai = { showXaiAssistant = true },
            onDismiss = { activeSheet = null }
        )
    }
    val openConnectionsMode = connectionsSheetMode
    if (openConnectionsMode != null) {
        FollowersFollowingSheet(
            targetUid = profile.uid,
            initialMode = openConnectionsMode,
            viewModel = viewModel,
            onSelectUserProfile = { clickedUid ->
                connectionsSheetMode = null
                inspectedUserUid = clickedUid
            },
            onDismiss = { connectionsSheetMode = null }
        )
    }
    val targetOtherUid = inspectedUserUid
    if (targetOtherUid != null) {
        OtherUserProfileDialog(
            targetUid = targetOtherUid,
            viewModel = viewModel,
            onOpenChat = { peerUid ->
                inspectedUserUid = null
                onOpenChat(peerUid)
            },
            onDismiss = { inspectedUserUid = null }
        )
    }

    val viewingMedia = activeMediaViewer
    if (viewingMedia != null) {
        FullScreenMediaViewerDialog(
            media = viewingMedia,
            onDismiss = { activeMediaViewer = null }
        )
    }
}

@Composable
private fun VipYellowTickCard(
    vipUntilMs: Long,
    viewModel: XfloxViewModel,
    testTag: String
) {
    val context = LocalContext.current
    val activity = remember(context) {
        var c: android.content.Context? = context
        while (c is android.content.ContextWrapper) {
            if (c is android.app.Activity) break
            c = c.baseContext
        }
        c as? android.app.Activity
    }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var adStatus by remember { mutableStateOf<String?>(null) }
    var isClaiming by remember { mutableStateOf(false) }

    LaunchedEffect(vipUntilMs) {
        while (true) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1_000L)
        }
    }

    val remainingMs = (vipUntilMs - nowMs).coerceAtLeast(0L)
    val isActive = remainingMs > 0L
    val remainingLabel = remember(remainingMs) {
        val totalSec = remainingMs / 1000L
        val days = totalSec / 86400L
        val hrs = (totalSec % 86400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        if (days > 0) "${days}d %02dh %02dm %02ds".format(hrs, mins, secs)
        else "%02dh %02dm %02ds".format(hrs, mins, secs)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.25.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color(0xFFFFD60A).copy(alpha = if (isActive) 0.90f else 0.55f),
                    NeonCyan.copy(alpha = 0.55f),
                    Color(0xFFFF9F1C).copy(alpha = 0.70f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xF2171204),
                            Color(0xED131826),
                            Color(0xF20B1020)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0x55FFD60A), Color(0x18FFD60A))
                            )
                        )
                        .border(1.dp, Color(0x88FFD60A), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    GlowingVipTickBadge(size = 24.dp)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isActive) "VIP Yellow Tick Active" else "Get VIP Yellow Tick",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color(0xFFFFD60A)
                    )
                    Text(
                        text = if (isActive) {
                            "Remaining: $remainingLabel • Watch ad to extend"
                        } else {
                            "1st ad: 24h • 2nd ad: 48h • 3rd+: +24h each"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) NeonMint else TextSecondary
                    )
                }
            }
            if (!adStatus.isNullOrBlank()) {
                Text(
                    text = adStatus.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
            androidx.compose.material3.Button(
                enabled = !isClaiming,
                onClick = {
                    val host = activity
                    if (host == null) {
                        adStatus = "Unable to open ad from this view"
                        return@Button
                    }
                    isClaiming = true
                    adStatus = "Loading rewarded video ad..."
                    AdManager.showFirstConfiguredRewarded(
                        activity = host,
                        onReward = {
                            adStatus = "Activating VIP Yellow Tick..."
                            viewModel.claimVipTickReward { res ->
                                isClaiming = false
                                adStatus = if (res.isSuccess) "VIP Yellow Tick unlocked!" else res.exceptionOrNull()?.localizedMessage
                            }
                        },
                        onStatus = { status ->
                            adStatus = status
                            if (!status.startsWith("Loading", ignoreCase = true)) {
                                isClaiming = false
                            }
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("${testTag}_watch_ad_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFFFFD60A), Color(0xFFFF9F1C))),
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            isClaiming -> "Loading Reward..."
                            isActive -> "Watch Ad to Extend VIP"
                            else -> "Watch Ad • Unlock Yellow Tick"
                        },
                        color = Color(0xFF1A1200),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = accent.copy(alpha = 0.14f),
                spotColor = accent.copy(alpha = 0.18f)
            ),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xD90D1221),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    accent.copy(alpha = 0.52f),
                    Color.White.copy(alpha = 0.12f),
                    Color(0xFFFFD60A).copy(alpha = 0.18f)
                )
            )
        )
    ) {
        Column(modifier = Modifier.padding(vertical = 14.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 3.5.dp, height = 13.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                )
                Text(
                    text = com.arshfaris.xflox.model.tr(title),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.1.sp
                    ),
                    color = accent
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cyber3DNeonBadge(icon = icon, accent = accent)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = com.arshfaris.xflox.model.tr(title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Text(
                text = com.arshfaris.xflox.model.tr(subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary.copy(alpha = 0.88f)
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = accent.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Cyber3DNeonBadge(icon = icon, accent = if (checked) accent else TextSecondary)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = com.arshfaris.xflox.model.tr(title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Text(
                text = com.arshfaris.xflox.model.tr(subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary.copy(alpha = 0.88f)
            )
        }
        CyberGlassPillToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentStart = accent,
            accentEnd = NeonGold,
            testTag = testTag
        )
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.07f),
        thickness = 0.75.dp,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
private fun ProfileStatColumn(
    countText: String,
    label: String,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onClick != null) {
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onClick)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                } else {
                    Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = countText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = TextPrimary
        )
        Text(
            text = com.arshfaris.xflox.model.tr(label),
            style = MaterialTheme.typography.labelSmall,
            color = if (onClick != null) NeonCyan else TextSecondary
        )
    }
}

@Composable
private fun ProfileMediaTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = com.arshfaris.xflox.model.tr(label),
                tint = if (selected) NeonCyan else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = com.arshfaris.xflox.model.tr(label),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) TextPrimary else TextSecondary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    if (selected) Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta))
                    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                )
        )
    }
}
