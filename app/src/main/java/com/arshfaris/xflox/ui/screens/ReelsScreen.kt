package com.arshfaris.xflox.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.arshfaris.xflox.ads.AdManager
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.data.findActivity
import com.arshfaris.xflox.media.DevicePerformanceOptimizer
import com.arshfaris.xflox.media.DevicePerformanceProfile
import com.arshfaris.xflox.media.ReelsOfflineCacheManager
import com.arshfaris.xflox.media.ReelsPlayerPool
import com.arshfaris.xflox.media.WhatsAppStatusExporter
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.FollowStatus
import com.arshfaris.xflox.model.ReelComment
import com.arshfaris.xflox.model.ReelItem
import com.arshfaris.xflox.model.isVipActive
import com.arshfaris.xflox.model.formatCompactCount
import com.arshfaris.xflox.notifications.BeatAudioReactiveEngine
import com.arshfaris.xflox.sync.NetworkGenerationTier
import com.arshfaris.xflox.sync.StreamingProfile
import com.arshfaris.xflox.ui.components.AnimatedMusicSticker
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.CyberFloating3DOrbButton
import com.arshfaris.xflox.ui.components.DEFAULT_REACTION_EMOJIS
import com.arshfaris.xflox.ui.components.EmojiRainBurst
import com.arshfaris.xflox.ui.components.EmojiRainOverlay
import com.arshfaris.xflox.ui.components.FilteredVideoPlayerView
import com.arshfaris.xflox.ui.components.FollowActionButton
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.MusicPickerDialog
import com.arshfaris.xflox.ui.components.MxGestureHudPill
import com.arshfaris.xflox.ui.components.PocketBlackoutOverlay
import com.arshfaris.xflox.ui.components.ReactionPickerStrip
import com.arshfaris.xflox.ui.components.ReelsHandsFreeController
import com.arshfaris.xflox.ui.components.Speed2xHudBadge
import com.arshfaris.xflox.ui.components.TopProfileCrownButton
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.components.WhatsAppExportProgressPill
import com.arshfaris.xflox.ui.components.ZenModeExitPill
import com.arshfaris.xflox.ui.components.applyWindowBrightness
import com.arshfaris.xflox.ui.components.resetWindowBrightness
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReelsScreen(
    viewModel: XfloxViewModel,
    onBackHome: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenChat: (String) -> Unit = {},
    isInPipMode: Boolean = false,
    onImmersiveChromeHiddenChanged: (Boolean) -> Unit = {}
) {
    val allReels by viewModel.reels.collectAsStateWithLifecycle()
    val allUsers by viewModel.users.collectAsStateWithLifecycle()
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val selectedAdNetwork by viewModel.selectedAdNetwork.collectAsStateWithLifecycle()
    val streamingProfile by viewModel.streamingProfile.collectAsStateWithLifecycle()
    val cachedReelCount by ReelsOfflineCacheManager.cachedReelCount.collectAsStateWithLifecycle()
    val isUploadingReel by viewModel.isBusy.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val deviceProfile = remember(context) { DevicePerformanceOptimizer.profile(context) }
    val preloadAhead = DevicePerformanceOptimizer.maxPreloadReels(deviceProfile.tier, streamingProfile.tier)
    val savedIds = savedItems.keys
    val coroutineScope = rememberCoroutineScope()

    var viewedReelCount by remember { mutableIntStateOf(0) }
    var lastTrackedPage by remember { mutableIntStateOf(-1) }
    var inspectedUserUid by remember { mutableStateOf<String?>(null) }
    var pendingUnfollowReel by remember { mutableStateOf<ReelItem?>(null) }
    var commentsTargetReel by remember { mutableStateOf<ReelItem?>(null) }
    var shareTargetReel by remember { mutableStateOf<ReelItem?>(null) }
    var showUploadChoiceDialog by remember { mutableStateOf(false) }
    var pendingGalleryVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingGalleryCaption by remember { mutableStateOf("") }
    var pendingGalleryFilter by remember { mutableStateOf(CameraFilterPreset.ORIGINAL) }
    var pendingGalleryMusic by remember { mutableStateOf<MusicAttachment?>(null) }
    var pendingGalleryAsStory by remember { mutableStateOf(false) }
    var showGalleryMusicPicker by remember { mutableStateOf(false) }

    val galleryReelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            pendingGalleryCaption = ""
            pendingGalleryFilter = CameraFilterPreset.ORIGINAL
            pendingGalleryMusic = null
            pendingGalleryAsStory = false
            pendingGalleryVideoUri = pickedUri
        }
    }

    // Pro Controls & Multitasking Modes
    var autoScrollEnabled by remember { mutableStateOf(false) }
    var zenModeEnabled by remember { mutableStateOf(false) }
    var pocketModeEnabled by remember { mutableStateOf(false) }
    var whatsappExportStatus by remember { mutableStateOf<String?>(null) }

    // MX Gesture HUD state
    var brightnessLevel by remember { mutableFloatStateOf(0.65f) }
    var volumeLevel by remember { mutableFloatStateOf(0.65f) }
    var showBrightnessHud by remember { mutableStateOf(false) }
    var showVolumeHud by remember { mutableStateOf(false) }
    var hudHideTick by remember { mutableIntStateOf(0) }

    val hideChrome = isInPipMode || zenModeEnabled || pocketModeEnabled

    BackHandler {
        when {
            pocketModeEnabled -> pocketModeEnabled = false
            zenModeEnabled -> zenModeEnabled = false
            else -> onBackHome()
        }
    }

    // Sync dock visibility in MainActivity for Zen/Pocket/PiP
    LaunchedEffect(hideChrome) {
        onImmersiveChromeHiddenChanged(hideChrome)
    }

    // Apply OLED dimming only during Pocket Mode and always restore on exit
    LaunchedEffect(pocketModeEnabled, activity) {
        if (pocketModeEnabled) {
            applyWindowBrightness(activity, 0.01f)
        } else {
            resetWindowBrightness(activity)
        }
    }

    // Auto-hide brightness/volume HUD pills after 1.1s idle
    LaunchedEffect(hudHideTick) {
        if (hudHideTick > 0) {
            delay(1100L)
            showBrightnessHud = false
            showVolumeHud = false
        }
    }

    // Free every recycled decoder and restore brightness when leaving Reels
    DisposableEffect(Unit) {
        ReelsOfflineCacheManager.refreshCount(context)
        onDispose {
            BeatAudioReactiveEngine.release()
            ReelsPlayerPool.releaseAll()
            resetWindowBrightness(activity)
            onImmersiveChromeHiddenChanged(false)
        }
    }

    val reels = remember(allReels, prefs.mutedUids, prefs.hiddenWords) {
        allReels
            .filter { it.authorUid !in prefs.mutedUids }
            .filter { reel ->
                prefs.hiddenWords.none { w ->
                    reel.caption.contains(w, ignoreCase = true) || reel.authorName.contains(w, ignoreCase = true)
                }
            }
    }

    // Trigger silent 100-Reels offline cache strictly on 5G or Wi-Fi (pauses automatically on 4G)
    LaunchedEffect(reels, streamingProfile.tier) {
        ReelsOfflineCacheManager.syncPrefetchQueue(context, reels, streamingProfile.tier)
    }

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var activeReelForPocket by remember { mutableStateOf<ReelItem?>(null) }
    var emojiRainBurst by remember { mutableStateOf<EmojiRainBurst?>(null) }
    var reactionBurstNonce by remember { mutableStateOf(0L) }
    var showReactionPicker by remember { mutableStateOf(false) }

    // Auto-dismiss reaction picker strip after 4.5s idle
    LaunchedEffect(showReactionPicker, reactionBurstNonce) {
        if (showReactionPicker) {
            delay(4500L)
            showReactionPicker = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicBgTop)
            .pointerInput(isInPipMode) {
                if (isInPipMode) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var cumulativeZoom = 1f
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size >= 2) {
                            val zoomChange = event.calculateZoom()
                            cumulativeZoom *= zoomChange
                            if (cumulativeZoom > 1.20f && !zenModeEnabled) {
                                zenModeEnabled = true
                                cumulativeZoom = 1f
                            } else if (cumulativeZoom < 0.84f && zenModeEnabled) {
                                zenModeEnabled = false
                                cumulativeZoom = 1f
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        if (reels.isEmpty()) {
            CosmicBackdrop(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderBrush = Brush.linearGradient(listOf(NeonCyan, NeonViolet, NeonMagenta))
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .shadow(16.dp, CircleShape, ambientColor = NeonCyan, spotColor = NeonMagenta)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF17223B), Color(0xFF0A0F1D))
                                        )
                                    )
                                    .border(
                                        width = 1.6.dp,
                                        brush = Brush.linearGradient(listOf(NeonCyan, NeonMagenta)),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Text(
                                text = "No Reels Published Yet",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        Text(
                            text = "No reels yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = {
                                galleryReelPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reels_upload_cta"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(XfloxPrimaryButtonGradient, RoundedCornerShape(16.dp))
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Upload Video from Gallery", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenCreate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reels_camera_studio_cta"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, tint = NeonCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Record in Camera Studio", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            }
        } else {
            val pagerState = rememberPagerState(pageCount = { reels.size })
            var externalPaused by remember { mutableStateOf(false) }

            LaunchedEffect(pagerState.settledPage, reels) {
                externalPaused = false
                activeReelForPocket = reels.getOrNull(pagerState.settledPage)
            }

            ReelsHandsFreeController(
                voiceEnabled = prefs.reelsVoiceControlEnabled && !pocketModeEnabled,
                gestureEnabled = prefs.reelsHandGestureEnabled && !pocketModeEnabled,
                onNextReel = {
                    val nextPage = (pagerState.currentPage + 1).coerceAtMost(reels.lastIndex)
                    if (nextPage != pagerState.currentPage) {
                        coroutineScope.launch { pagerState.animateScrollToPage(nextPage) }
                    }
                },
                onPrevReel = {
                    val prevPage = (pagerState.currentPage - 1).coerceAtLeast(0)
                    if (prevPage != pagerState.currentPage) {
                        coroutineScope.launch { pagerState.animateScrollToPage(prevPage) }
                    }
                },
                onSetPaused = { paused -> externalPaused = paused }
            )

            // Track distinct reel views & interstitial ad cadence
            LaunchedEffect(pagerState.settledPage, reels.size) {
                val settled = pagerState.settledPage
                if (settled != lastTrackedPage) {
                    lastTrackedPage = settled
                    viewedReelCount += 1
                    if (viewedReelCount > 0 && viewedReelCount % 20 == 0 && !isInPipMode) {
                        activity?.let { act ->
                            AdManager.showInterstitial(act, selectedAdNetwork) { status ->
                                if (status.isNotBlank() && status != "Loading..." && !status.contains("not configured")) {
                                    viewModel.postStatusMessage(status)
                                }
                            }
                        }
                    }
                }
            }

            VerticalPager(
                state = pagerState,
                beyondViewportPageCount = preloadAhead,
                userScrollEnabled = !pocketModeEnabled && !isInPipMode,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val reel = reels[page]
                val isCurrentPage = pagerState.currentPage == page
                val shouldAllocatePlayer = page in (pagerState.currentPage - 1)..(pagerState.currentPage + preloadAhead)
                val followStatus = when {
                    reel.authorUid in following && reel.authorUid in followers -> FollowStatus.MUTUAL
                    reel.authorUid in following -> FollowStatus.FOLLOWING
                    reel.authorUid in followers -> FollowStatus.FOLLOW_BACK
                    else -> FollowStatus.NONE
                }
                val isSaved = reel.id in savedIds
                val reelComments by remember(reel.id) {
                    viewModel.observeReelComments(reel.id)
                }.collectAsStateWithLifecycle(initialValue = emptyList())
                val isAuthorVip = remember(allUsers, reel.authorUid) {
                    allUsers.firstOrNull { it.uid == reel.authorUid }?.isVipActive == true
                }
                ReelVideoPage(
                    reel = reel,
                    isActive = isCurrentPage,
                    shouldAllocatePlayer = shouldAllocatePlayer,
                    externalPaused = isCurrentPage && externalPaused,
                    hideUiChrome = hideChrome,
                    autoScrollEnabled = autoScrollEnabled,
                    zenModeEnabled = zenModeEnabled,
                    pocketModeEnabled = pocketModeEnabled,
                    isOwnReel = reel.authorUid == viewModel.currentUserId,
                    isAuthorVip = isAuthorVip,
                    isLiked = viewModel.currentUserId in reel.likes,
                    isSaved = isSaved,
                    commentCount = reelComments.size,
                    showLikeCount = prefs.showLikeShareCounts,
                    dataSaverEnabled = prefs.dataSaverEnabled,
                    streamingProfile = streamingProfile,
                    deviceProfile = deviceProfile,
                    followStatus = followStatus,
                    onVideoEnded = {
                        if (autoScrollEnabled && isCurrentPage && page < reels.lastIndex) {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(page + 1)
                            }
                        }
                    },
                    onToggleAutoScroll = { autoScrollEnabled = !autoScrollEnabled },
                    onToggleZenMode = { zenModeEnabled = !zenModeEnabled },
                    onTogglePocketMode = {
                        activeReelForPocket = reel
                        pocketModeEnabled = !pocketModeEnabled
                    },
                    onOpenComments = { commentsTargetReel = reel },
                    onOpenShareOptions = { shareTargetReel = reel },
                    onToggleLike = { viewModel.toggleLikeReel(reel) },
                    onLongPressLike = {
                        reactionBurstNonce += 1L
                        emojiRainBurst = EmojiRainBurst(
                            id = System.nanoTime() + reactionBurstNonce,
                            emojis = DEFAULT_REACTION_EMOJIS
                        )
                        showReactionPicker = true
                    },
                    onToggleSave = {
                        if (isSaved) viewModel.removeSavedItem(reel.id)
                        else viewModel.saveItemToCollection(reel.id, isReel = true, collectionName = "Reels")
                    },
                    onToggleFollow = {
                        if (followStatus == FollowStatus.FOLLOWING || followStatus == FollowStatus.MUTUAL) {
                            pendingUnfollowReel = reel
                        } else {
                            viewModel.toggleFollow(reel.authorUid)
                        }
                    },
                    onOpenAuthorProfile = {
                        if (reel.authorUid == viewModel.currentUserId) onOpenProfile()
                        else inspectedUserUid = reel.authorUid
                    }
                )
            }

            // MX-Style vertical edge strips: Left = Brightness, Right = Volume (keeps center 100% free for reel swiping)
            if (!hideChrome) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight(0.56f)
                        .width(46.dp)
                        .pointerInput(activity) {
                            detectVerticalDragGestures(
                                onDragEnd = { hudHideTick += 1 },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = -dragAmount / 480f
                                    brightnessLevel = (brightnessLevel + delta).coerceIn(0.05f, 1.0f)
                                    applyWindowBrightness(activity, brightnessLevel)
                                    showBrightnessHud = true
                                    showVolumeHud = false
                                    hudHideTick += 1
                                }
                            )
                        }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(0.46f)
                        .width(42.dp)
                        .pointerInput(audioManager) {
                            detectVerticalDragGestures(
                                onDragEnd = { hudHideTick += 1 },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val am = audioManager ?: return@detectVerticalDragGestures
                                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val currentNorm = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()
                                    val base = if (showVolumeHud) volumeLevel else currentNorm
                                    volumeLevel = (base - dragAmount / 480f).coerceIn(0f, 1f)
                                    val newStep = (volumeLevel * maxVol).toInt().coerceIn(0, maxVol)
                                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, newStep, 0) }
                                    showVolumeHud = true
                                    showBrightnessHud = false
                                    hudHideTick += 1
                                }
                            )
                        }
                )
            }
        }

        // Top Bar (hidden in PiP, Zen & Pocket modes)
        if (!hideChrome) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBackHome,
                    modifier = Modifier
                        .shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = NeonCyan, spotColor = NeonMagenta)
                        .testTag("reels_back_button"),
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC090E1B),
                    border = BorderStroke(
                        width = 1.2.dp,
                        brush = Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.85f), NeonMagenta.copy(alpha = 0.85f)))
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "X Flox",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CyberFloating3DOrbButton(
                        onClick = { showUploadChoiceDialog = true },
                        orbSize = 42.dp,
                        ringStart = NeonCyan,
                        ringEnd = NeonMagenta,
                        testTag = "reels_create_shortcut"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Upload Reel",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    TopProfileCrownButton(
                        onClick = onOpenProfile,
                        testTag = "top_profile_button"
                    )
                }
            }
        }

        // Subtle Zen Mode exit button (only visible when Clean Screen is active)
        if (zenModeEnabled && !isInPipMode && !pocketModeEnabled) {
            ZenModeExitPill(
                onExitZen = { zenModeEnabled = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            )
        }

        // Floating MX Brightness / Volume HUDs
        if (showBrightnessHud && !hideChrome) {
            MxGestureHudPill(
                isBrightness = true,
                fraction = brightnessLevel,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp)
            )
        }
        if (showVolumeHud && !hideChrome) {
            MxGestureHudPill(
                isBrightness = false,
                fraction = volumeLevel,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp)
            )
        }

        // Clean deep obsidian Reels viewport without aquatic/drip overlays

        // WhatsApp Status export progress indicator
        whatsappExportStatus?.let { status ->
            WhatsAppExportProgressPill(
                statusText = status,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )
        }

        // Interactive Emoji Rain burst (Fire, Heart, Laughing floating smoothly on long-press Like)
        if (!isInPipMode && !pocketModeEnabled) {
            EmojiRainOverlay(
                burst = emojiRainBurst,
                isLowRamDevice = deviceProfile.isLowRamDevice || deviceProfile.tier == com.arshfaris.xflox.media.DevicePerformanceTier.LOW_BUDGET,
                onFinished = { emojiRainBurst = null },
                modifier = Modifier.fillMaxSize()
            )
            if (showReactionPicker && !hideChrome) {
                ReactionPickerStrip(
                    onPickEmoji = { picked ->
                        reactionBurstNonce += 1L
                        emojiRainBurst = EmojiRainBurst(
                            id = System.nanoTime() + reactionBurstNonce,
                            emojis = listOf(picked, picked, "🔥", "❤️", "😂")
                        )
                        showReactionPicker = false
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 68.dp, bottom = 278.dp)
                )
            }
        }

        // True OLED Blackout Pocket Mode (audio keeps playing smoothly underneath)
        if (pocketModeEnabled && !isInPipMode) {
            PocketBlackoutOverlay(
                authorName = activeReelForPocket?.authorName.orEmpty(),
                caption = activeReelForPocket?.caption.orEmpty(),
                onExitPocket = { pocketModeEnabled = false }
            )
        }
    }

    val unfollowTarget = pendingUnfollowReel
    if (unfollowTarget != null && !isInPipMode) {
        UnfollowConfirmDialog(
            user = viewModel.resolvePeerProfile(unfollowTarget.authorUid),
            onConfirm = {
                viewModel.toggleFollow(unfollowTarget.authorUid)
                pendingUnfollowReel = null
            },
            onDismiss = { pendingUnfollowReel = null }
        )
    }

    val profileUid = inspectedUserUid
    if (profileUid != null && !isInPipMode) {
        OtherUserProfileDialog(
            targetUid = profileUid,
            viewModel = viewModel,
            onOpenChat = { peerUid ->
                inspectedUserUid = null
                onOpenChat(peerUid)
            },
            onDismiss = { inspectedUserUid = null }
        )
    }

    val activeCommentsReel = commentsTargetReel
    if (activeCommentsReel != null && !isInPipMode) {
        ReelCommentsBottomSheet(
            reel = activeCommentsReel,
            viewModel = viewModel,
            onOpenAuthorProfile = { uid ->
                commentsTargetReel = null
                if (uid == viewModel.currentUserId) onOpenProfile()
                else inspectedUserUid = uid
            },
            onDismiss = { commentsTargetReel = null }
        )
    }

    val activeShareReel = shareTargetReel
    if (activeShareReel != null && !isInPipMode) {
        AlertDialog(
            onDismissRequest = { shareTargetReel = null },
            containerColor = GlassSurfaceElevated,
            title = { Text("Share Reel", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            shareTargetReel = null
                            val shareText = buildString {
                                append("Watch ${activeShareReel.authorName}'s Reel on X Flox")
                                if (activeShareReel.caption.isNotBlank()) append(": \"${activeShareReel.caption}\"")
                                append("\n${activeShareReel.videoUrl}")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Reel via"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reel_share_external"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan.copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share via Apps / Link", color = NeonCyan, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val target = activeShareReel
                            shareTargetReel = null
                            if (whatsappExportStatus == null) {
                                coroutineScope.launch {
                                    val res = WhatsAppStatusExporter.exportAndShareToWhatsApp(
                                        context = context,
                                        reelId = target.id,
                                        videoUrl = target.videoUrl,
                                        caption = target.caption,
                                        onProgress = { msg -> whatsappExportStatus = msg }
                                    )
                                    whatsappExportStatus = null
                                    res.onSuccess { parts ->
                                        if (parts > 1) {
                                            viewModel.postStatusMessage("Split into $parts clips (30s each) with X Flox watermark")
                                        }
                                    }.onFailure { err ->
                                        viewModel.postStatusMessage(err.localizedMessage ?: "WhatsApp export failed")
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reel_share_whatsapp_option"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF25D366))
                    ) {
                        Text("Share to WhatsApp Status (Watermark)", color = Color(0xFF4ADE80), fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { shareTargetReel = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close", color = TextSecondary)
                }
            }
        )
    }

    if (showUploadChoiceDialog && !isInPipMode) {
        AlertDialog(
            onDismissRequest = { showUploadChoiceDialog = false },
            containerColor = GlassSurfaceElevated,
            title = { Text("Upload New Reel", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Videos are saved directly to Firebase Storage and stream instantly in the Reels feed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = {
                            showUploadChoiceDialog = false
                            galleryReelPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reels_pick_gallery_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta.copy(alpha = 0.24f))
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = NeonMagenta)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Video from Gallery", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showUploadChoiceDialog = false
                            onOpenCreate()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("reels_open_studio_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Record in Camera Studio", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showUploadChoiceDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    val pickedGalleryUri = pendingGalleryVideoUri
    if (pickedGalleryUri != null && !isInPipMode) {
        AlertDialog(
            onDismissRequest = { if (!isUploadingReel) pendingGalleryVideoUri = null },
            containerColor = GlassSurfaceElevated,
            title = {
                Text(
                    text = if (pendingGalleryAsStory) "Post Gallery Video as Story" else "Publish Reel",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Unified Destination Switch: Reel vs 24h Story
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !pendingGalleryAsStory,
                            onClick = { pendingGalleryAsStory = false },
                            label = { Text("Reel") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GlassSurface,
                                selectedContainerColor = NeonCyan.copy(alpha = 0.24f),
                                labelColor = TextSecondary,
                                selectedLabelColor = NeonCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gallery_dest_reel")
                        )
                        FilterChip(
                            selected = pendingGalleryAsStory,
                            onClick = { pendingGalleryAsStory = true },
                            label = { Text("24h Story") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GlassSurface,
                                selectedContainerColor = NeonMagenta.copy(alpha = 0.24f),
                                labelColor = TextSecondary,
                                selectedLabelColor = NeonMagenta
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gallery_dest_story")
                        )
                    }

                    // Filter Selector Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CameraFilterPreset.entries, key = { it.name }) { preset ->
                            FilterChip(
                                selected = pendingGalleryFilter == preset,
                                onClick = { pendingGalleryFilter = preset },
                                label = { Text(preset.displayName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GlassSurface,
                                    selectedContainerColor = preset.glowAccent.copy(alpha = 0.25f),
                                    labelColor = TextSecondary,
                                    selectedLabelColor = preset.glowAccent
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    // Add Music Button (Online API + Device MP3 + 15–30s Trimmer)
                    Surface(
                        onClick = { showGalleryMusicPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = if (pendingGalleryMusic != null) NeonMagenta.copy(alpha = 0.18f) else GlassSurface,
                        border = BorderStroke(
                            1.dp,
                            if (pendingGalleryMusic != null) NeonCyan else GlassBorderLight
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("gallery_reel_add_music_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "Add Music",
                                tint = if (pendingGalleryMusic != null) NeonCyan else NeonMagenta,
                                modifier = Modifier.size(18.dp)
                            )
                            val musicLabel = pendingGalleryMusic?.let {
                                "${it.title} • ${it.artist} (${it.clipDurationMs / 1000L}s)"
                            }
                            Text(
                                text = musicLabel ?: "Add Music (Online / Device)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (musicLabel != null) Color.White else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (pendingGalleryMusic != null) {
                                IconButton(
                                    onClick = { pendingGalleryMusic = null },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove music", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = pendingGalleryCaption,
                        onValueChange = { pendingGalleryCaption = it.take(220) },
                        label = { Text("Caption & #hashtags") },
                        enabled = !isUploadingReel,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gallery_reel_caption_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorderLight,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = NeonCyan,
                            unfocusedLabelColor = TextSecondary
                        )
                    )
                    if (isUploadingReel) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = NeonCyan
                            )
                            Text(
                                text = if (pendingGalleryAsStory) "Uploading Story..." else "Uploading Reel...",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonMint
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isUploadingReel,
                    onClick = {
                        if (pendingGalleryAsStory) {
                            viewModel.publishStory(
                                mediaUri = pickedGalleryUri,
                                isVideo = true,
                                caption = pendingGalleryCaption,
                                filterName = pendingGalleryFilter.displayName,
                                music = pendingGalleryMusic
                            ) {
                                pendingGalleryVideoUri = null
                                pendingGalleryCaption = ""
                                pendingGalleryMusic = null
                            }
                        } else {
                            viewModel.uploadAndPublishReel(
                                videoUri = pickedGalleryUri,
                                caption = pendingGalleryCaption,
                                filterName = pendingGalleryFilter.displayName,
                                music = pendingGalleryMusic
                            ) {
                                pendingGalleryVideoUri = null
                                pendingGalleryCaption = ""
                                pendingGalleryMusic = null
                            }
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("gallery_reel_publish_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text(
                        text = when {
                            isUploadingReel -> "Uploading..."
                            pendingGalleryAsStory -> "Publish Story"
                            else -> "Publish Reel"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isUploadingReel,
                    onClick = { pendingGalleryVideoUri = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showGalleryMusicPicker) {
        MusicPickerDialog(
            currentMusic = pendingGalleryMusic,
            onSelectMusic = { pendingGalleryMusic = it },
            onDismiss = { showGalleryMusicPicker = false }
        )
    }
}

@Composable
private fun NetworkQualityBadge(
    profile: StreamingProfile,
    manualDataSaver: Boolean,
    cachedOfflineCount: Int
) {
    val isOffline = profile.tier == NetworkGenerationTier.OFFLINE
    val saverOn = profile.isDataSaverActive || manualDataSaver
    val label = when {
        isOffline -> ReelsOfflineCacheManager.offlineBadgeLabel(cachedOfflineCount)
        manualDataSaver && !profile.isDataSaverActive -> "${profile.tier.name.replace('_', ' ')} • SAVER"
        else -> profile.badgeLabel
    }
    val accentColor = when {
        isOffline -> Color(0xFFFF6B6B)
        saverOn -> Color(0xFFFFC857)
        profile.tier == NetworkGenerationTier.FIVE_G -> Color(0xFF00F5A0)
        else -> NeonCyan
    }
    val icon = when {
        isOffline -> Icons.Rounded.SignalWifiOff
        saverOn -> Icons.Rounded.DataSaverOn
        profile.tier == NetworkGenerationTier.WIFI -> Icons.Rounded.Wifi
        profile.tier == NetworkGenerationTier.FIVE_G -> Icons.Rounded.SignalCellularAlt
        else -> Icons.Rounded.SignalCellular4Bar
    }

    Surface(
        modifier = Modifier.testTag("reels_network_quality_badge"),
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.72f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

@kotlin.OptIn(ExperimentalFoundationApi::class)
@OptIn(UnstableApi::class)
@Composable
private fun ReelVideoPage(
    reel: ReelItem,
    isActive: Boolean,
    shouldAllocatePlayer: Boolean,
    externalPaused: Boolean,
    hideUiChrome: Boolean,
    autoScrollEnabled: Boolean,
    zenModeEnabled: Boolean,
    pocketModeEnabled: Boolean,
    isOwnReel: Boolean,
    isAuthorVip: Boolean = false,
    isLiked: Boolean,
    isSaved: Boolean,
    commentCount: Int,
    showLikeCount: Boolean,
    dataSaverEnabled: Boolean,
    streamingProfile: StreamingProfile,
    deviceProfile: DevicePerformanceProfile,
    followStatus: FollowStatus,
    onVideoEnded: () -> Unit,
    onToggleAutoScroll: () -> Unit,
    onToggleZenMode: () -> Unit,
    onTogglePocketMode: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenShareOptions: () -> Unit,
    onToggleLike: () -> Unit,
    onLongPressLike: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenAuthorProfile: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var isPausedByTap by remember(reel.id) { mutableStateOf(false) }
    var isFastForward2x by remember(reel.id) { mutableStateOf(false) }
    val effectivePaused = isPausedByTap || externalPaused
    val hasMusic = reel.musicUrl.isNotBlank()
    val reelFilter = CameraFilterPreset.fromName(reel.filterName)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicBgTop)
            .pointerInput(reel.id, pocketModeEnabled) {
                if (pocketModeEnabled) return@pointerInput
                detectTapGestures(
                    onTap = { isPausedByTap = !isPausedByTap },
                    onLongPress = { isFastForward2x = true },
                    onPress = {
                        tryAwaitRelease()
                        isFastForward2x = false
                    }
                )
            }
    ) {
        if (shouldAllocatePlayer) {
            val initialStreamUrl = remember(reel.id, reel.videoUrl) {
                streamingProfile.optimizeStreamUrl(reel.videoUrl)
            }
            val pooledVideo = remember(reel.id, deviceProfile.tier) {
                ReelsPlayerPool.acquireVideoPlayer(
                    context = context,
                    reelKey = reel.id,
                    deviceTier = deviceProfile.tier,
                    networkTier = streamingProfile.tier
                )
            }
            val pooledAudio = if (hasMusic) {
                remember(reel.id, reel.musicUrl, deviceProfile.tier) {
                    ReelsPlayerPool.acquireAudioPlayer(
                        context = context,
                        reelKey = reel.id,
                        deviceTier = deviceProfile.tier,
                        networkTier = streamingProfile.tier
                    )
                }
            } else null

            LaunchedEffect(pooledVideo, streamingProfile, dataSaverEnabled) {
                pooledVideo.applyStreamingProfile(
                    profile = streamingProfile,
                    manualDataSaver = dataSaverEnabled
                )
            }

            LaunchedEffect(pooledVideo, initialStreamUrl, hasMusic) {
                pooledVideo.prepareMedia(
                    url = initialStreamUrl,
                    volume = if (hasMusic) 0.22f else 1f
                )
            }

            LaunchedEffect(pooledAudio, reel.musicUrl, reel.musicStartMs, reel.musicDurationMs) {
                pooledAudio?.prepareMedia(
                    url = reel.musicUrl,
                    volume = 1f,
                    startMs = reel.musicStartMs,
                    clipDurationMs = reel.musicDurationMs
                )
            }

            // Long-press 2x speed control
            LaunchedEffect(pooledVideo, pooledAudio, isFastForward2x) {
                val speed = if (isFastForward2x) 2.0f else 1.0f
                pooledVideo.player.playbackParameters = PlaybackParameters(speed)
                pooledAudio?.player?.playbackParameters = PlaybackParameters(speed)
            }

            // Auto-scroll mode switches player between loop and advance-on-end
            LaunchedEffect(pooledVideo, autoScrollEnabled) {
                pooledVideo.player.repeatMode = if (autoScrollEnabled) {
                    Player.REPEAT_MODE_OFF
                } else {
                    Player.REPEAT_MODE_ONE
                }
            }

            DisposableEffect(pooledVideo, autoScrollEnabled, onVideoEnded) {
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (autoScrollEnabled && playbackState == Player.STATE_ENDED) {
                            onVideoEnded()
                        }
                    }
                }
                pooledVideo.player.addListener(listener)
                onDispose {
                    pooledVideo.player.removeListener(listener)
                }
            }

            LaunchedEffect(pooledVideo, pooledAudio, isActive, effectivePaused) {
                pooledVideo.player.playWhenReady = isActive && !effectivePaused
                pooledAudio?.player?.playWhenReady = isActive && !effectivePaused
            }

            LaunchedEffect(isActive, effectivePaused, pooledVideo, pooledAudio) {
                if (isActive) {
                    val sessionId = pooledAudio?.player?.audioSessionId?.takeIf { it > 0 }
                        ?: pooledVideo.player.audioSessionId
                    BeatAudioReactiveEngine.updatePlaybackState(
                        context = context,
                        audioSessionId = sessionId,
                        isPlaying = !effectivePaused
                    )
                }
            }

            DisposableEffect(pooledVideo, pooledAudio) {
                onDispose {
                    ReelsPlayerPool.recycle(pooledVideo)
                    ReelsPlayerPool.recycle(pooledAudio)
                }
            }

            FilteredVideoPlayerView(
                exoPlayer = pooledVideo.player,
                filter = reelFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF060913), Color(0xFF02040A))
                        )
                    )
            )
        }

        if (reelFilter.overlayAlpha > 0f && !pocketModeEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(reelFilter.overlayTint.copy(alpha = reelFilter.overlayAlpha))
            )
        }

        if (isFastForward2x && !pocketModeEnabled) {
            Speed2xHudBadge(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp)
            )
        }

        if (effectivePaused && !hideUiChrome) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        if (!hideUiChrome) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 16.dp, top = 22.dp, bottom = 98.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Sleek Frosted Dark-Glass Card for Author, Filter, Caption & Music
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        cornerRadius = 20.dp,
                        borderBrush = Brush.linearGradient(
                            listOf(
                                NeonCyan.copy(alpha = 0.72f),
                                NeonViolet.copy(alpha = 0.45f),
                                NeonMagenta.copy(alpha = 0.72f)
                            )
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onOpenAuthorProfile)
                                        .padding(end = 4.dp, top = 2.dp, bottom = 2.dp)
                                        .testTag("reel_author_${reel.authorUid}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.8.dp,
                                                brush = Brush.sweepGradient(listOf(NeonCyan, NeonViolet, NeonMagenta, NeonCyan)),
                                                shape = CircleShape
                                            )
                                            .padding(2.5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        UserAvatar(
                                            photoUrl = reel.authorPhotoUrl,
                                            displayName = reel.authorName,
                                            size = 38.dp
                                        )
                                    }
                                    Text(
                                        text = reel.authorName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isAuthorVip) {
                                        com.arshfaris.xflox.ui.components.GlowingVipTickBadge(size = 16.dp)
                                    }
                                }
                                if (!isOwnReel) {
                                    FollowActionButton(
                                        status = followStatus,
                                        onClick = onToggleFollow,
                                        testTag = "reel_follow_${reel.authorUid}"
                                    )
                                }
                            }

                            val reelBadge = CameraFilterPreset.badgeLabel(reel.filterName)
                            if (reelBadge.isNotBlank() && !reelBadge.equals(CameraFilterPreset.ORIGINAL.displayName, ignoreCase = true)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xCC0A101F))
                                        .border(1.dp, (if (reelFilter != CameraFilterPreset.ORIGINAL) reelFilter.glowAccent else NeonCyan).copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = reelBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (reelFilter != CameraFilterPreset.ORIGINAL) reelFilter.glowAccent else NeonCyan
                                    )
                                }
                            }

                            if (reel.caption.isNotBlank()) {
                                Text(
                                    text = reel.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (hasMusic) {
                                AnimatedMusicSticker(
                                    title = reel.musicTitle.ifBlank { "Original Music" },
                                    artist = reel.musicArtist,
                                    artworkUrl = reel.musicArtworkUrl,
                                    isPlaying = isActive && !effectivePaused
                                )
                            }
                        }
                    }

                    // Right Action Rail: Instagram-style Creator Follow, Like, Comment, Share + Pro Modes
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Creator Avatar + Right-Rail Follow Button
                        Box(
                            modifier = Modifier
                                .padding(bottom = 6.dp)
                                .size(52.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 1.8.dp,
                                        brush = Brush.sweepGradient(listOf(NeonCyan, NeonMagenta, NeonCyan)),
                                        shape = CircleShape
                                    )
                                    .clickable(onClick = onOpenAuthorProfile)
                                    .padding(2.dp)
                                    .testTag("reel_rail_avatar_${reel.authorUid}"),
                                contentAlignment = Alignment.Center
                            ) {
                                UserAvatar(
                                    photoUrl = reel.authorPhotoUrl,
                                    displayName = reel.authorName,
                                    size = 40.dp
                                )
                            }
                            if (!isOwnReel) {
                                val isFollowingAuthor = followStatus == FollowStatus.FOLLOWING ||
                                    followStatus == FollowStatus.MUTUAL
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .offset(y = 6.dp)
                                        .minimumInteractiveComponentSize()
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (isFollowingAuthor) NeonMint else NeonMagenta)
                                        .border(1.5.dp, Color.Black, CircleShape)
                                        .clickable(onClick = onToggleFollow)
                                        .testTag("reel_rail_follow_${reel.authorUid}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isFollowingAuthor) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = if (isFollowingAuthor) "Following creator" else "Follow creator",
                                        tint = if (isFollowingAuthor) Color.Black else Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // Like Button + Count
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(
                                    elevation = if (isLiked) 16.dp else 10.dp,
                                    shape = CircleShape,
                                    ambientColor = NeonMagenta,
                                    spotColor = NeonCyan
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = if (isLiked) {
                                            listOf(NeonMagenta.copy(alpha = 0.42f), Color(0xEC160C24), NeonCyan.copy(alpha = 0.20f))
                                        } else {
                                            listOf(Color(0xF01C253D), Color(0xEE0C1222), Color(0xF5070B14))
                                        }
                                    )
                                )
                                .border(
                                    width = if (isLiked) 1.65.dp else 1.3.dp,
                                    brush = Brush.linearGradient(
                                        listOf(NeonMagenta, Color.White.copy(alpha = 0.65f), NeonCyan)
                                    ),
                                    shape = CircleShape
                                )
                                .semantics { contentDescription = "Like reel, long press for Emoji Rain reactions" }
                                .combinedClickable(
                                    role = Role.Button,
                                    onClick = onToggleLike,
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressLike()
                                    }
                                )
                                .testTag("reel_like_${reel.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 2.dp)
                                    .size(width = 26.dp, height = 10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent))
                                    )
                            )
                            Icon(
                                imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Like reel",
                                tint = if (isLiked) NeonMagenta else Color.White,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                        if (showLikeCount) {
                            Text(
                                text = formatCompactCount(reel.likes.size),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }

                        // Comment Button + Count
                        CyberFloating3DOrbButton(
                            onClick = onOpenComments,
                            orbSize = 46.dp,
                            ringStart = NeonCyan,
                            ringEnd = NeonMagenta,
                            isActive = commentCount > 0,
                            testTag = "reel_comment_${reel.id}"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = formatCompactCount(commentCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )

                        // Share Button (Apps / Link + WhatsApp Status)
                        CyberFloating3DOrbButton(
                            onClick = onOpenShareOptions,
                            orbSize = 46.dp,
                            ringStart = Color(0xFF25D366),
                            ringEnd = NeonCyan,
                            isActive = true,
                            testTag = "reel_share_${reel.id}"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Reel",
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = "Share",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.9f)
                        )

                        CyberFloating3DOrbButton(
                            onClick = onToggleSave,
                            orbSize = 42.dp,
                            ringStart = NeonCyan,
                            ringEnd = NeonViolet,
                            isActive = isSaved,
                            testTag = "reel_save_${reel.id}"
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove saved reel" else "Save reel",
                                tint = if (isSaved) NeonCyan else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Auto-Scroll Mode toggle
                        CyberFloating3DOrbButton(
                            onClick = onToggleAutoScroll,
                            orbSize = 42.dp,
                            ringStart = Color(0xFF00F5A0),
                            ringEnd = NeonCyan,
                            isActive = autoScrollEnabled,
                            testTag = "reel_autoscroll_toggle"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwipeUp,
                                contentDescription = if (autoScrollEnabled) "Disable Auto-Scroll" else "Enable Auto-Scroll",
                                tint = if (autoScrollEnabled) Color(0xFF00F5A0) else Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Screen-Off Audio (Pocket) Mode toggle
                        CyberFloating3DOrbButton(
                            onClick = onTogglePocketMode,
                            orbSize = 42.dp,
                            ringStart = NeonCyan,
                            ringEnd = NeonMagenta,
                            isActive = pocketModeEnabled,
                            testTag = "reel_pocket_mode_toggle"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = "Pocket audio-only mode",
                                tint = if (pocketModeEnabled) NeonCyan else Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Clean Screen (Zen Mode) toggle
                        CyberFloating3DOrbButton(
                            onClick = onToggleZenMode,
                            orbSize = 42.dp,
                            ringStart = NeonViolet,
                            ringEnd = NeonMagenta,
                            isActive = zenModeEnabled,
                            testTag = "reel_zen_mode_toggle"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = if (zenModeEnabled) "Exit Zen mode" else "Clean Screen Zen mode",
                                tint = if (zenModeEnabled) NeonMagenta else Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReelCommentsBottomSheet(
    reel: ReelItem,
    viewModel: XfloxViewModel,
    onOpenAuthorProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val comments by remember(reel.id) {
        viewModel.observeReelComments(reel.id)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var commentDraft by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlassSurfaceElevated,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 560.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comments (${formatCompactCount(comments.size)})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("reel_comments_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close comments", tint = TextSecondary)
                }
            }

            if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No comments yet. Be the first to comment!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(comments, key = { it.id }) { comment ->
                        ReelCommentRow(
                            comment = comment,
                            onClickAuthor = { onOpenAuthorProfile(comment.authorUid) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it.take(500) },
                    placeholder = { Text("Add a comment...", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reel_comment_input"),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorderLight,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                IconButton(
                    enabled = commentDraft.isNotBlank(),
                    onClick = {
                        val draft = commentDraft
                        commentDraft = ""
                        viewModel.addReelComment(reel.id, draft)
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (commentDraft.isNotBlank()) NeonCyan else GlassSurface)
                        .testTag("reel_comment_send")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Post comment",
                        tint = if (commentDraft.isNotBlank()) Color.Black else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ReelCommentRow(
    comment: ReelComment,
    onClickAuthor: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GlassSurface.copy(alpha = 0.72f))
            .clickable(onClick = onClickAuthor)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        UserAvatar(
            photoUrl = comment.authorPhotoUrl,
            displayName = comment.authorName,
            size = 34.dp
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = comment.authorName.ifBlank { "X Flox Creator" },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = NeonCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
    }
}
