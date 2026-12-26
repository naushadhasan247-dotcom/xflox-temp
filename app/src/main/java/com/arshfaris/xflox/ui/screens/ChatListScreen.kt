package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.projection.MediaProjectionManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshfaris.xflox.model.FollowStatus
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.security.observeTouchesNonConsuming
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.CyberFloating3DOrbButton
import com.arshfaris.xflox.ui.components.FollowActionButton
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.GradientHeaderTitle
import com.arshfaris.xflox.ui.components.TopProfileCrownButton
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.components.typingLoveBubbleAnchor
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

private val ChatCyberCyan = Color(0xFF00F0FF)
private val ChatCyberMagenta = Color(0xFFFF1E86)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatListScreen(
    viewModel: XfloxViewModel,
    onOpenChat: (String) -> Unit,
    onBackHome: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    val users by viewModel.chatPeers.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val isDecoyVaultMode by viewModel.isDecoyVaultMode.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val liveRooms by viewModel.liveRooms.collectAsStateWithLifecycle()
    val ownerReverifyNonce by viewModel.ownerReverifyNonce.collectAsStateWithLifecycle()

    var showMutualOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showVaultGate by remember { mutableStateOf(false) }
    var showVaultSettings by remember { mutableStateOf(false) }
    var showOwnerShieldDialog by remember { mutableStateOf(false) }
    var showLiveRoomsSheet by remember { mutableStateOf(false) }
    var activeDecoyThread by remember { mutableStateOf<DecoyVaultChatThread?>(null) }
    var pendingUnfollowPeer by remember { mutableStateOf<UserProfile?>(null) }
    var inspectedProfileUid by remember { mutableStateOf<String?>(null) }
    val selfUid = currentUser.uid.ifBlank { viewModel.currentUserId }
    val anyVaultOpen = isVaultUnlocked || isDecoyVaultMode

    val listFaceStore = remember(context) { com.arshfaris.xflox.security.OwnerFaceTemplateStore(context) }
    val listFaceRevision by com.arshfaris.xflox.security.OwnerFaceTemplateStore.revision.collectAsStateWithLifecycle()
    val listSavedTemplate = remember(listFaceStore, listFaceRevision) { listFaceStore.loadTemplate() }
    val listGripStore = remember(context) { com.arshfaris.xflox.security.OwnerGripGestureStore(context) }
    val listGripRevision by com.arshfaris.xflox.security.OwnerGripGestureStore.revision.collectAsStateWithLifecycle()
    val listSavedGripProfile = remember(listGripStore, listGripRevision) { listGripStore.loadProfile() }
    val listLifecycleOwner = LocalLifecycleOwner.current
    val listTouchPickupEvaluator = remember { com.arshfaris.xflox.security.OwnerPickupTouchEvaluator() }

    val listAutoGuardEnabled = prefs.ownerChatShieldEnabled &&
        prefs.ownerAutoLockOnTouchAndNotification &&
        listSavedTemplate != null

    val isStealthPrivateModeArmed = com.arshfaris.xflox.security.OwnerStealthVisibilityEvaluator.isStealthArmed(
        stealthEnabled = prefs.stealthPrivateChatsEnabled,
        hasFaceTemplate = listSavedTemplate != null,
        hasGripProfile = listSavedGripProfile != null
    )

    var listShieldReason by remember(listAutoGuardEnabled, isStealthPrivateModeArmed, listSavedTemplate) {
        mutableStateOf(
            if (listAutoGuardEnabled || (isStealthPrivateModeArmed && listSavedTemplate != null)) {
                com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER
            } else {
                com.arshfaris.xflox.security.PeepThreatReason.NONE
            }
        )
    }

    var motionSnapshot by remember { mutableStateOf(com.arshfaris.xflox.security.OwnerMotionSnapshot()) }
    var wristFlickUnlocked by remember { mutableStateOf(false) }
    var isScreenPaused by remember { mutableStateOf(false) }

    LaunchedEffect(ownerReverifyNonce) {
        if (ownerReverifyNonce > 0 && (listAutoGuardEnabled || isStealthPrivateModeArmed)) {
            listTouchPickupEvaluator.markNeedsVerification()
            wristFlickUnlocked = false
            listShieldReason = com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER
        }
    }

    DisposableEffect(listLifecycleOwner, listAutoGuardEnabled, isStealthPrivateModeArmed, prefs.antiPeepAutoHideOnPause) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isScreenPaused = false
                    if (isStealthPrivateModeArmed) {
                        wristFlickUnlocked = false
                        if (listSavedTemplate != null) {
                            listShieldReason = com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isScreenPaused = true
                    wristFlickUnlocked = false
                    if ((listAutoGuardEnabled && prefs.antiPeepAutoHideOnPause) || isStealthPrivateModeArmed) {
                        listTouchPickupEvaluator.markNeedsVerification()
                        listShieldReason = com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER
                    }
                }
                else -> Unit
            }
        }
        listLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { listLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isSmartPowerSave = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
    val silentFaceCheckActive = (listAutoGuardEnabled || (isStealthPrivateModeArmed && listSavedTemplate != null)) && !isSmartPowerSave
    com.arshfaris.xflox.security.OwnerFaceMatcherGuard(
        enabled = silentFaceCheckActive,
        template = listSavedTemplate,
        isCallActive = activeCall != null,
        onMatchStateChanged = { reason ->
            if (reason == com.arshfaris.xflox.security.PeepThreatReason.NONE) {
                listTouchPickupEvaluator.markOwnerVerified(android.os.SystemClock.elapsedRealtime())
            } else if (
                reason == com.arshfaris.xflox.security.PeepThreatReason.UNKNOWN_FACE ||
                reason == com.arshfaris.xflox.security.PeepThreatReason.MULTIPLE_FACES ||
                reason == com.arshfaris.xflox.security.PeepThreatReason.SIDE_TILT
            ) {
                wristFlickUnlocked = false
            }
            listShieldReason = reason
        }
    )

    com.arshfaris.xflox.security.OwnerGripMotionMonitor(
        enabled = isStealthPrivateModeArmed && !isSmartPowerSave,
        profile = listSavedGripProfile,
        wristFlickEnabled = prefs.wristFlickPrivateRevealEnabled,
        onMotionChanged = { snapshot ->
            motionSnapshot = snapshot
            if ((prefs.flatTableAutoHideEnabled && snapshot.isFlatOnTable) || snapshot.isUnauthorizedTilt) {
                wristFlickUnlocked = false
            }
        },
        onWristFlick = {
            if (!motionSnapshot.isFlatOnTable && !motionSnapshot.isUnauthorizedTilt) {
                wristFlickUnlocked = true
            }
        }
    )

    com.arshfaris.xflox.security.OwnerTiltGuard(
        enabled = listAutoGuardEnabled &&
            prefs.antiPeepTiltEnabled &&
            listShieldReason == com.arshfaris.xflox.security.PeepThreatReason.NONE,
        onThreat = { reason ->
            listTouchPickupEvaluator.markNeedsVerification()
            wristFlickUnlocked = false
            listShieldReason = reason
        }
    )

    com.arshfaris.xflox.security.OwnerTouchPickupSensorMonitor(
        enabled = listAutoGuardEnabled &&
            listShieldReason == com.arshfaris.xflox.security.PeepThreatReason.NONE &&
            activeCall == null,
        evaluator = listTouchPickupEvaluator,
        onRequireVerification = {
            listShieldReason = com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER
        }
    )

    val isPrivateChatsStealthRevealed = isStealthPrivateModeArmed &&
        com.arshfaris.xflox.security.OwnerStealthVisibilityEvaluator.shouldRevealPrivateChats(
            com.arshfaris.xflox.security.OwnerStealthSignals(
                stealthEnabled = prefs.stealthPrivateChatsEnabled,
                hasFaceTemplate = listSavedTemplate != null,
                hasGripProfile = listSavedGripProfile != null,
                flatTableAutoHideEnabled = prefs.flatTableAutoHideEnabled,
                isFlatOnTable = motionSnapshot.isFlatOnTable,
                gripMatched = motionSnapshot.gripMatched,
                isUnauthorizedTilt = motionSnapshot.isUnauthorizedTilt,
                faceReason = listShieldReason,
                wristFlickUnlocked = wristFlickUnlocked,
                isPausedOrBackgrounded = isScreenPaused
            )
        )

    LaunchedEffect(isStealthPrivateModeArmed, isPrivateChatsStealthRevealed) {
        if (isStealthPrivateModeArmed && !isPrivateChatsStealthRevealed && isVaultUnlocked) {
            viewModel.lockVaultSession()
        }
    }

    val isChatListShieldHidden = listAutoGuardEnabled &&
        listShieldReason != com.arshfaris.xflox.security.PeepThreatReason.NONE

    var pendingCallTarget by remember { mutableStateOf<Pair<UserProfile, Boolean>?>(null) }
    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val target = pendingCallTarget
        pendingCallTarget = null
        if (target != null) {
            val (peer, isVideo) = target
            val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true
            val camOk = !isVideo || grants[Manifest.permission.CAMERA] == true
            if (audioOk && camOk) {
                viewModel.startCall(peer, isVideo)
            } else {
                viewModel.postStatusMessage("Microphone/Camera permission required for live calls")
            }
        }
    }

    fun startRealCall(peer: UserProfile, isVideo: Boolean) {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (isVideo) needed.add(Manifest.permission.CAMERA)
        val granted = needed.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (granted) {
            viewModel.startCall(peer, isVideo)
        } else {
            pendingCallTarget = peer to isVideo
            callPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    LaunchedEffect(searchQuery) {
        viewModel.refreshUserSearch(searchQuery)
    }

    val basePeers = remember(users, followers, following, showMutualOnly, searchQuery, viewModel.currentUserId) {
        users
            .filter { it.uid != viewModel.currentUserId && !it.isSuspended }
            .filter { user ->
                searchQuery.isBlank() ||
                    user.displayName.contains(searchQuery, ignoreCase = true) ||
                    user.handle.contains(searchQuery, ignoreCase = true) ||
                    user.shortCode.contains(searchQuery, ignoreCase = true)
            }
            .filter { user ->
                if (!showMutualOnly) true
                else (user.uid in following && user.uid in followers)
            }
            .sortedByDescending { (it.uid in following && it.uid in followers) }
    }

    val lockedPeers = remember(users, vaultState.lockedPeerUids, viewModel.currentUserId) {
        users.filter {
            it.uid != viewModel.currentUserId && !it.isSuspended && it.uid in vaultState.lockedPeerUids
        }
    }

    val peers = remember(basePeers, vaultState.lockedPeerUids) {
        basePeers.filter { it.uid !in vaultState.lockedPeerUids }
    }

    CosmicBackdrop(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .observeTouchesNonConsuming(
                enabled = listAutoGuardEnabled &&
                    listShieldReason == com.arshfaris.xflox.security.PeepThreatReason.NONE &&
                    activeCall == null
            ) {
                if (listTouchPickupEvaluator.onTouchDetected(android.os.SystemClock.elapsedRealtime())) {
                    listShieldReason = com.arshfaris.xflox.security.PeepThreatReason.VERIFYING_OWNER
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sleek Frosted Cyber Messages Header with 3D Neon Orbs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CyberFloating3DOrbButton(
                        onClick = onBackHome,
                        orbSize = 40.dp,
                        ringStart = ChatCyberCyan,
                        ringEnd = NeonViolet,
                        testTag = "chat_list_back_button"
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUser.handle.trim().removePrefix("@").ifBlank { "Messages" },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Direct Messages",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChatCyberCyan
                        )
                    }
                    CyberFloating3DOrbButton(
                        onClick = { showOwnerShieldDialog = true },
                        orbSize = 40.dp,
                        ringStart = if (prefs.ownerChatShieldEnabled) NeonMint else ChatCyberCyan,
                        ringEnd = if (prefs.ownerChatShieldEnabled) ChatCyberCyan else ChatCyberMagenta,
                        isActive = prefs.ownerChatShieldEnabled,
                        testTag = "chat_list_owner_shield_button"
                    ) {
                        Icon(
                            imageVector = if (prefs.ownerChatShieldEnabled) Icons.Rounded.Security else Icons.Rounded.Shield,
                            contentDescription = if (prefs.ownerChatShieldEnabled) "Owner-Only Shield Active" else "Enable Owner-Only Shield",
                            tint = if (prefs.ownerChatShieldEnabled) NeonMint else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    TopProfileCrownButton(
                        onClick = onOpenProfile,
                        testTag = "top_profile_button"
                    )
                }
            }

            // Sleek Frosted Dark-Glass Search Bar with Neon Cyan-Magenta Border
            item(key = "always_visible_chat_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Search friend name, username, or XF-ID...",
                            color = Color(0xFF94A8C7),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = ChatCyberCyan)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(20.dp),
                            ambientColor = ChatCyberCyan.copy(alpha = 0.28f),
                            spotColor = ChatCyberMagenta.copy(alpha = 0.25f)
                        )
                        .typingLoveBubbleAnchor(searchQuery)
                        .testTag("chat_search_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChatCyberCyan,
                        unfocusedBorderColor = ChatCyberCyan.copy(alpha = 0.52f),
                        focusedContainerColor = Color(0xDE080D1B),
                        unfocusedContainerColor = Color(0xCC070B17),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }

            // Filter Chips + Live Rooms Launcher
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = !showMutualOnly,
                        onClick = { showMutualOnly = false },
                        label = {
                            val visibleCount = if (isStealthPrivateModeArmed && !isPrivateChatsStealthRevealed) {
                                peers.size
                            } else {
                                basePeers.size
                            }
                            Text("All People ($visibleCount)")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChatCyberMagenta.copy(alpha = 0.24f),
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("filter_all_chats")
                    )
                    FilterChip(
                        selected = showMutualOnly,
                        onClick = { showMutualOnly = true },
                        label = { Text("Mutual Unlocked") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonMint.copy(alpha = 0.20f),
                            selectedLabelColor = ChatCyberCyan
                        ),
                        modifier = Modifier.testTag("filter_mutual_chats")
                    )
                    FilterChip(
                        selected = showLiveRoomsSheet,
                        onClick = { showLiveRoomsSheet = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Live Rooms (${liveRooms.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ChatCyberCyan.copy(alpha = 0.14f),
                            labelColor = ChatCyberCyan,
                            iconColor = ChatCyberCyan,
                            selectedContainerColor = ChatCyberCyan.copy(alpha = 0.28f),
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("chat_list_live_rooms_button")
                    )
                }
            }

            // Messages Label + Clean Pinned Personal Chat (User's own real profile — opens full ChatScreen immediately)
            if (searchQuery.isBlank() && selfUid.isNotBlank()) {
                item(key = "messages_section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Messages",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "${peers.size} friends",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChatCyberCyan
                        )
                    }
                }

                item(key = "personal_self_chat_row") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onOpenChat(selfUid) }
                            .testTag("chat_list_self_chat"),
                        borderBrush = Brush.horizontalGradient(
                            listOf(ChatCyberCyan.copy(alpha = 0.72f), NeonViolet.copy(alpha = 0.50f), ChatCyberMagenta.copy(alpha = 0.72f))
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .border(
                                        2.dp,
                                        Brush.sweepGradient(listOf(ChatCyberCyan, ChatCyberMagenta, NeonViolet, ChatCyberCyan)),
                                        CircleShape
                                    )
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatar(
                                    photoUrl = currentUser.photoUrl,
                                    displayName = currentUser.displayName,
                                    size = 46.dp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${currentUser.displayName.ifBlank { "You" }} (You)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (prefs.ownerChatShieldEnabled) {
                                        "Lock-Free Face Shield ON • Local only"
                                    } else {
                                        "Tap to open chat • Voice notes & calls inside"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (prefs.ownerChatShieldEnabled) NeonMint else Color(0xFF9EB0CC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CyberFloating3DOrbButton(
                                onClick = { onOpenChat(selfUid) },
                                orbSize = 40.dp,
                                ringStart = ChatCyberMagenta,
                                ringEnd = ChatCyberCyan,
                                isActive = true
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = "Open chat",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            val showPrivateVaultSection = when {
                isStealthPrivateModeArmed -> lockedPeers.isNotEmpty() && isPrivateChatsStealthRevealed
                else -> lockedPeers.isNotEmpty() || isDecoyVaultMode
            }
            if (isStealthPrivateModeArmed) {
                item(key = "stealth_private_chats_section") {
                    AnimatedVisibility(
                        visible = showPrivateVaultSection,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .testTag("stealth_private_chats_card"),
                            borderBrush = Brush.horizontalGradient(
                                listOf(NeonMint.copy(alpha = 0.85f), ChatCyberCyan.copy(alpha = 0.80f), NeonViolet.copy(alpha = 0.65f))
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(NeonMint.copy(alpha = 0.20f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LockOpen,
                                            contentDescription = "Private Chats Revealed",
                                            tint = NeonMint
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Private Chats (${lockedPeers.size})",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Owner recognized • Auto-hides when away",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NeonMint
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            wristFlickUnlocked = false
                                            listShieldReason = com.arshfaris.xflox.security.PeepThreatReason.OWNER_AWAY
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ChatCyberCyan.copy(alpha = 0.6f)),
                                        modifier = Modifier.testTag("stealth_private_chats_hide_button")
                                    ) {
                                        Text("Hide", color = ChatCyberCyan)
                                    }
                                }
                                lockedPeers.forEach { lockedPeer ->
                                    LockedPeerRow(
                                        peer = lockedPeer,
                                        onOpen = {
                                            viewModel.unlockVaultFromStealthOwnerCheck()
                                            onOpenChat(lockedPeer.uid)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (showPrivateVaultSection) {
                val displayedVaultCount = if (isDecoyVaultMode) DefaultDecoyThreads.size else lockedPeers.size
                item(key = "locked_chats_vault_section") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                if (!anyVaultOpen) {
                                    if (vaultState.isConfigured && vaultState.pinHash.isNotBlank()) {
                                        showVaultGate = true
                                    } else {
                                        showVaultSettings = true
                                    }
                                }
                            }
                            .testTag("locked_chats_vault_card"),
                        borderBrush = Brush.horizontalGradient(
                            listOf(ChatCyberCyan.copy(alpha = 0.65f), ChatCyberMagenta.copy(alpha = 0.65f), NeonViolet.copy(alpha = 0.65f))
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(NeonViolet.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (anyVaultOpen) Icons.Rounded.LockOpen else Icons.Rounded.Security,
                                        contentDescription = "Locked Chats Vault",
                                        tint = if (anyVaultOpen) NeonMint else ChatCyberCyan
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Locked Chats ($displayedVaultCount)",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (anyVaultOpen) {
                                            "Vault unlocked • Tap a chat to enter"
                                        } else {
                                            "Tap to unlock with Fingerprint, Voice or PIN"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (anyVaultOpen) NeonMint else ChatCyberCyan
                                    )
                                }
                                if (anyVaultOpen) {
                                    OutlinedButton(
                                        onClick = { viewModel.lockVaultSession() },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ChatCyberMagenta.copy(alpha = 0.6f))
                                    ) {
                                        Text("Lock", color = ChatCyberMagenta)
                                    }
                                }
                            }

                            if (isDecoyVaultMode) {
                                DefaultDecoyThreads.forEach { thread ->
                                    DecoyThreadRow(
                                        thread = thread,
                                        onOpen = { activeDecoyThread = thread }
                                    )
                                }
                            } else if (isVaultUnlocked) {
                                lockedPeers.forEach { lockedPeer ->
                                    LockedPeerRow(
                                        peer = lockedPeer,
                                        onOpen = { onOpenChat(lockedPeer.uid) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (peers.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No user found for \"$searchQuery\""
                                showMutualOnly -> "No mutual friends yet"
                                else -> "Search friends by name, username, or XF-ID above"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(peers, key = { it.uid }) { peer ->
                    val status = when {
                        peer.uid in following && peer.uid in followers -> FollowStatus.MUTUAL
                        peer.uid in following -> FollowStatus.FOLLOWING
                        peer.uid in followers -> FollowStatus.FOLLOW_BACK
                        else -> FollowStatus.NONE
                    }
                    val isBlocked = peer.uid in blockedUsers
                    val isMutual = status == FollowStatus.MUTUAL && !isBlocked

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onOpenChat(peer.uid) }
                            .testTag("chat_list_item_${peer.uid}"),
                        borderBrush = Brush.linearGradient(
                            if (isMutual) {
                                listOf(ChatCyberCyan.copy(alpha = 0.78f), NeonViolet.copy(alpha = 0.45f), ChatCyberMagenta.copy(alpha = 0.78f))
                            } else {
                                listOf(ChatCyberCyan.copy(alpha = 0.44f), ChatCyberMagenta.copy(alpha = 0.40f))
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isMutual) 1.8.dp else 1.2.dp,
                                            brush = Brush.sweepGradient(
                                                listOf(ChatCyberCyan, NeonViolet, ChatCyberMagenta, ChatCyberCyan)
                                            ),
                                            shape = CircleShape
                                        )
                                        .padding(2.5.dp)
                                        .clickable { inspectedProfileUid = peer.uid }
                                        .testTag("chat_peer_avatar_${peer.uid}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    UserAvatar(
                                        photoUrl = peer.photoUrl,
                                        displayName = peer.displayName,
                                        size = 48.dp
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peer.displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isMutual) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (isMutual) NeonMint else NeonOrange,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = when {
                                                isBlocked -> "Blocked"
                                                prefs.ownerChatShieldEnabled -> "Protected • Owner only"
                                                isMutual -> "Unlocked • Chat & HD Calls ready"
                                                status == FollowStatus.FOLLOW_BACK -> "Follow back to unlock calls"
                                                status == FollowStatus.FOLLOWING -> "Waiting for follow back"
                                                else -> "${peer.handle.trim().removePrefix("@").ifBlank { peer.shortCode }} • Follow each other"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                prefs.ownerChatShieldEnabled && !isBlocked -> NeonMint
                                                isMutual -> ChatCyberCyan
                                                else -> TextSecondary
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // Floating 3D Neon Frosted-Glass Voice & Video Call Orbs right on the row
                                CyberFloating3DOrbButton(
                                    onClick = {
                                        if (isMutual) startRealCall(peer, isVideo = false)
                                        else viewModel.postStatusMessage("Follow each other first to unlock Voice Call")
                                    },
                                    orbSize = 40.dp,
                                    ringStart = if (isMutual) ChatCyberCyan else Color(0xFF475569),
                                    ringEnd = if (isMutual) NeonViolet else Color(0xFF334155),
                                    isActive = isMutual,
                                    testTag = "chat_row_audio_${peer.uid}"
                                ) {
                                    Icon(
                                        imageVector = if (isBlocked) Icons.Rounded.PhoneDisabled else Icons.Rounded.Call,
                                        contentDescription = "Voice call ${peer.displayName}",
                                        tint = if (isMutual) ChatCyberCyan else TextSecondary.copy(alpha = 0.65f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                CyberFloating3DOrbButton(
                                    onClick = {
                                        if (isMutual) startRealCall(peer, isVideo = true)
                                        else viewModel.postStatusMessage("Follow each other first to unlock Video Call")
                                    },
                                    orbSize = 40.dp,
                                    ringStart = if (isMutual) ChatCyberMagenta else Color(0xFF475569),
                                    ringEnd = if (isMutual) ChatCyberCyan else Color(0xFF334155),
                                    isActive = isMutual,
                                    testTag = "chat_row_video_${peer.uid}"
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Video call ${peer.displayName}",
                                        tint = if (isMutual) ChatCyberMagenta else TextSecondary.copy(alpha = 0.65f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isMutual && !isBlocked) {
                                    FollowActionButton(
                                        status = status,
                                        onClick = {
                                            if (status == FollowStatus.FOLLOWING) {
                                                pendingUnfollowPeer = peer
                                            } else {
                                                viewModel.toggleFollow(peer.uid)
                                            }
                                        },
                                        testTag = "chat_list_follow_${peer.uid}"
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (isBlocked) NeonOrange.copy(alpha = 0.14f)
                                                else Color(0xCC0A1322)
                                            )
                                            .border(
                                                width = 1.dp,
                                                brush = Brush.horizontalGradient(
                                                    if (isBlocked) listOf(NeonOrange, NeonDanger)
                                                    else listOf(ChatCyberCyan.copy(alpha = 0.78f), ChatCyberMagenta.copy(alpha = 0.75f))
                                                ),
                                                shape = RoundedCornerShape(999.dp)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (isBlocked) "Blocked" else "Open Chat",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isBlocked) NeonOrange else ChatCyberCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showVaultGate && !anyVaultOpen) {
            BackHandler { showVaultGate = false }
            ChatVaultLockScreen(
                title = "Locked Chats Vault",
                subtitle = "${lockedPeers.size} protected conversations",
                targetPeerUid = lockedPeers.firstOrNull()?.uid.orEmpty(),
                viewModel = viewModel,
                onUnlocked = { showVaultGate = false },
                onBack = { showVaultGate = false }
            )
        }

        val currentDecoy = activeDecoyThread
        if (currentDecoy != null) {
            DecoyThreadDialog(
                thread = currentDecoy,
                onDismiss = { activeDecoyThread = null }
            )
        }

        if (showVaultSettings) {
            ChatLockVaultSettingsDialog(
                viewModel = viewModel,
                onDismiss = { showVaultSettings = false }
            )
        }

        if (showOwnerShieldDialog) {
            OwnerPrivacyShieldDialog(
                viewModel = viewModel,
                onDismiss = { showOwnerShieldDialog = false }
            )
        }

        val unfollowPeer = pendingUnfollowPeer
        if (unfollowPeer != null) {
            UnfollowConfirmDialog(
                user = unfollowPeer,
                onConfirm = {
                    viewModel.toggleFollow(unfollowPeer.uid)
                    pendingUnfollowPeer = null
                },
                onDismiss = { pendingUnfollowPeer = null }
            )
        }

        val profileUid = inspectedProfileUid
        if (profileUid != null) {
            OtherUserProfileDialog(
                targetUid = profileUid,
                viewModel = viewModel,
                onOpenChat = { peerUid ->
                    inspectedProfileUid = null
                    onOpenChat(peerUid)
                },
                onDismiss = { inspectedProfileUid = null }
            )
        }
        if (showLiveRoomsSheet) {
            LiveRoomsModalSheet(
                viewModel = viewModel,
                onDismiss = { showLiveRoomsSheet = false }
            )
        }
        if (isChatListShieldHidden) {
            com.arshfaris.xflox.security.OwnerPrivacyShieldOverlay(
                reason = listShieldReason,
                tripleTapEnabled = false,
                onRegisterFace = { showOwnerShieldDialog = true },
                onBack = onBackHome
            )
        }
    }
    }
}

@Composable
internal fun LocalCallPreviewOverlay(
    userName: String,
    userPhotoUrl: String,
    isVideo: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var micMuted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(true) }
    var videoEnabled by remember { mutableStateOf(isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var isDualCamera by remember { mutableStateOf(false) }
    var isScreenSharing by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    DisposableEffect(Unit) {
        onDispose {
            com.arshfaris.xflox.rtc.ScreenShareForegroundService.stop(context)
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val projectionData = result.data
        if (result.resultCode == Activity.RESULT_OK && projectionData != null) {
            com.arshfaris.xflox.rtc.ScreenShareForegroundService.start(
                context = context,
                resultCode = result.resultCode,
                projectionData = projectionData
            )
            isScreenSharing = true
            Toast.makeText(
                context,
                "Screen sharing live — switch to any app to share",
                Toast.LENGTH_LONG
            ).show()
        } else {
            com.arshfaris.xflox.rtc.ScreenShareForegroundService.stop(context)
            isScreenSharing = false
            Toast.makeText(context, "Screen share cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(videoEnabled) {
        val missing = buildList {
            if (videoEnabled && !hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!hasAudioPermission) add(Manifest.permission.RECORD_AUDIO)
        }
        if (missing.isNotEmpty()) {
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    val showSwitch = videoEnabled

    FrostedNeonCallStage(
        peerName = userName,
        peerPhotoUrl = userPhotoUrl,
        elapsedSeconds = 0L,
        isConnected = false,
        statusLabel = when {
            isScreenSharing -> "Sharing Screen"
            videoEnabled && !hasCameraPermission -> "Camera Permission Needed"
            else -> "Calling"
        },
        isSpeakerOn = speakerOn,
        isMuted = micMuted,
        isVideoOn = videoEnabled,
        isFrontCamera = useFrontCamera,
        isScreenSharing = isScreenSharing,
        showSwitchCamera = showSwitch,
        isDualCameraEnabled = isDualCamera,
        hideTopRightPip = videoEnabled && isDualCamera && hasCameraPermission,
        onToggleSpeaker = {
            speakerOn = !speakerOn
            runCatching {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                @Suppress("DEPRECATION")
                am?.isSpeakerphoneOn = speakerOn
            }
        },
        onToggleMute = {
            if (!hasAudioPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            } else {
                micMuted = !micMuted
            }
        },
        onToggleVideo = {
            val next = !videoEnabled
            videoEnabled = next
            if (!next) isDualCamera = false
            if (next && !hasCameraPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            }
        },
        onToggleScreenShare = {
            if (isScreenSharing) {
                com.arshfaris.xflox.rtc.ScreenShareForegroundService.stop(context)
                isScreenSharing = false
                Toast.makeText(context, "Screen sharing stopped", Toast.LENGTH_SHORT).show()
            } else {
                val mpm = runCatching {
                    context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                }.getOrNull()
                if (mpm != null) {
                    runCatching {
                        screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                    }.onFailure {
                        Toast.makeText(context, "Could not start screen sharing", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Screen sharing unavailable on this device", Toast.LENGTH_SHORT).show()
                }
            }
        },
        onSwitchCamera = {
            if (!hasCameraPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            } else {
                useFrontCamera = !useFrontCamera
            }
        },
        onToggleDualCamera = {
            if (!hasCameraPermission) {
                callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            } else {
                isDualCamera = !isDualCamera
            }
        },
        onOpenChat = onDismiss,
        onEndCall = onDismiss,
        fullBleedVideoBackground = when {
            videoEnabled && isDualCamera -> {
                {
                    DualCallCameraSurface(
                        primaryIsFront = useFrontCamera,
                        hasCameraPermission = hasCameraPermission,
                        onSwapPrimary = { useFrontCamera = !useFrontCamera },
                        onRequestCameraPermission = {
                            callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            videoEnabled -> {
                {
                    LiveCallCameraPreviewSurface(
                        isFrontCamera = useFrontCamera,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = {
                            callPermissionsLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> null
        },
        localVideoPip = null
    )
}

@Composable
private fun LockedPeerRow(
    peer: UserProfile,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurface.copy(alpha = 0.72f))
            .clickable(onClick = onOpen)
            .padding(10.dp)
            .testTag("locked_vault_peer_${peer.uid}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        UserAvatar(
            photoUrl = peer.photoUrl,
            displayName = peer.displayName,
            size = 40.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = peer.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = peer.handle.trim().removePrefix("@").ifBlank { peer.shortCode },
                style = MaterialTheme.typography.labelSmall,
                color = ChatCyberCyan
            )
        }
        Icon(
            imageVector = Icons.Rounded.LockOpen,
            contentDescription = "Open unlocked chat",
            tint = NeonMint,
            modifier = Modifier.size(18.dp)
        )
    }
}

private data class DecoyVaultChatThread(
    val id: String,
    val title: String,
    val handle: String,
    val messages: List<Pair<Boolean, String>>
)

private val DefaultDecoyThreads = listOf(
    DecoyVaultChatThread(
        id = "decoy_orders",
        title = "Order Updates",
        handle = "delivery_desk",
        messages = listOf(
            false to "Package #XF-4821 has shipped and arrives tomorrow afternoon.",
            true to "Thanks, please leave it at the front reception.",
            false to "Noted! Tracking alert is active."
        )
    ),
    DecoyVaultChatThread(
        id = "decoy_study",
        title = "Study Notes",
        handle = "study_archive",
        messages = listOf(
            false to "Uploaded Chapter 6 summary slides and practice quiz.",
            true to "Got it, reviewing the formulas tonight."
        )
    ),
    DecoyVaultChatThread(
        id = "decoy_gym",
        title = "Gym Tracker",
        handle = "fitness_log",
        messages = listOf(
            false to "Leg day checklist: squats 4x8, RDL 3x10, 20m incline walk.",
            true to "Completed 4 sets, logging recovery shake."
        )
    )
)

@Composable
private fun DecoyThreadRow(
    thread: DecoyVaultChatThread,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GlassSurface.copy(alpha = 0.72f))
            .clickable(onClick = onOpen)
            .padding(10.dp)
            .testTag("decoy_vault_peer_${thread.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        UserAvatar(
            photoUrl = "",
            displayName = thread.title,
            size = 40.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = thread.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = thread.messages.lastOrNull()?.second ?: thread.handle,
                style = MaterialTheme.typography.labelSmall,
                color = ChatCyberCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.LockOpen,
            contentDescription = "Open chat",
            tint = NeonMint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DecoyThreadDialog(
    thread: DecoyVaultChatThread,
    onDismiss: () -> Unit
) {
    var localMessages by remember(thread.id) { mutableStateOf(thread.messages) }
    var draft by remember(thread.id) { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.arshfaris.xflox.ui.theme.GlassSurfaceElevated,
        title = {
            Column {
                Text(thread.title, color = TextPrimary, fontWeight = FontWeight.Bold)
                Text(thread.handle, style = MaterialTheme.typography.labelSmall, color = ChatCyberCyan)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                localMessages.forEach { (fromMe, text) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (fromMe) ChatCyberMagenta.copy(alpha = 0.22f)
                                    else GlassSurface
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(text = text, color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Reply...", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    val clean = draft.trim()
                    if (clean.isNotBlank()) {
                        localMessages = localMessages + (true to clean)
                        draft = ""
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(if (draft.isNotBlank()) "Send" else "Close", color = ChatCyberCyan)
            }
        }
    )
}

