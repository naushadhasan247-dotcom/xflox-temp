package com.arshfaris.xflox.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import com.arshfaris.xflox.model.isVipActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arshfaris.xflox.R
import com.arshfaris.xflox.ads.MultiNetworkBannerAd
import com.arshfaris.xflox.config.AppConfig
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.model.FeedPost
import com.arshfaris.xflox.model.FollowStatus
import com.arshfaris.xflox.model.StoryItem
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.ui.components.FollowActionButton
import com.arshfaris.xflox.ui.components.FullScreenMediaViewerDialog
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.MediaViewerPayload
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.components.typingLoveBubbleAnchor
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

// High-luminance electric cyber palette matching the XFlox hyper-immersive reference
private val CyberBg = Color(0xFF03060E)
private val CyberCyan = Color(0xFF00F2FF)
private val CyberMagenta = Color(0xFFFF2B9B)
private val CyberViolet = Color(0xFFA855F7)
private val CyberAmber = Color(0xFFFFB74D)
private val CyberIndigo = Color(0xFF6366F1)
private val CyberTeal = Color(0xFF2DD4BF)

@Composable
fun HomeScreen(
    viewModel: XfloxViewModel,
    onOpenChat: (String) -> Unit,
    onOpenChatTab: () -> Unit,
    onOpenReels: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenCreate: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val allUsers by viewModel.users.collectAsStateWithLifecycle()
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val following by viewModel.following.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val missedCalls by viewModel.missedCalls.collectAsStateWithLifecycle()
    val socialNotifications by viewModel.socialNotifications.collectAsStateWithLifecycle()
    val followerCountsMap by viewModel.userFollowerCounts.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedAdNetwork by viewModel.selectedAdNetwork.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val liveRooms by viewModel.liveRooms.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showStoryCreator by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var savingPostTarget by remember { mutableStateOf<FeedPost?>(null) }
    var bannerAdLoaded by remember(selectedAdNetwork) { mutableStateOf(false) }
    var inspectedUserUid by remember { mutableStateOf<String?>(null) }
    var pendingUnfollowUser by remember { mutableStateOf<UserProfile?>(null) }
    var showLiveRoomsSheet by remember { mutableStateOf(false) }
    var activeMediaViewer by remember { mutableStateOf<MediaViewerPayload?>(null) }

    val otherUsers = remember(allUsers, currentUser.uid, searchQuery, prefs.mutedUids, prefs.hiddenWords) {
        allUsers
            .filter { it.uid != currentUser.uid && it.uid !in prefs.mutedUids && !it.isSuspended }
            .filter { user ->
                prefs.hiddenWords.none { w ->
                    user.bio.contains(w, ignoreCase = true) || user.displayName.contains(w, ignoreCase = true)
                }
            }
            .filter {
                searchQuery.isBlank() ||
                    it.displayName.contains(searchQuery, ignoreCase = true) ||
                    it.handle.contains(searchQuery, ignoreCase = true) ||
                    it.shortCode.contains(searchQuery, ignoreCase = true)
            }
    }

    val visibleStories = remember(stories, prefs.mutedUids) {
        stories.filter { it.authorUid !in prefs.mutedUids }
    }

    val visiblePosts = remember(feedPosts, prefs.mutedUids, prefs.hiddenWords, searchQuery) {
        feedPosts
            .filter { it.authorUid !in prefs.mutedUids }
            .filter { post ->
                prefs.hiddenWords.none { w ->
                    post.caption.contains(w, ignoreCase = true) || post.authorName.contains(w, ignoreCase = true)
                }
            }
            .filter { post ->
                searchQuery.isBlank() ||
                    post.caption.contains(searchQuery, ignoreCase = true) ||
                    post.authorName.contains(searchQuery, ignoreCase = true) ||
                    post.authorHandle.contains(searchQuery, ignoreCase = true)
            }
    }

    val waveTransition = rememberInfiniteTransition(label = "xfloxHomeWave")
    val wavePhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val unreadFollowNotifs = remember(socialNotifications) { socialNotifications.count { !it.isRead } }
    val notificationBadgeCount = missedCalls.size + unreadFollowNotifs
    val connectedCount = allUsers.count { !it.isSuspended }.coerceAtLeast(if (currentUser.uid.isNotBlank()) 1 else 0)
    val mutualCount = remember(followers, following) { followers.intersect(following).size }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBg)
    ) {
        // Deep obsidian atmospheric prism radial glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to CyberCyan.copy(alpha = 0.20f),
                    0.46f to CyberViolet.copy(alpha = 0.08f),
                    1.0f to Color.Transparent,
                    center = Offset(w * 0.14f, h * 0.20f),
                    radius = w * 0.72f
                ),
                center = Offset(w * 0.14f, h * 0.20f),
                radius = w * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to CyberMagenta.copy(alpha = 0.22f),
                    0.48f to CyberViolet.copy(alpha = 0.07f),
                    1.0f to Color.Transparent,
                    center = Offset(w * 0.88f, h * 0.26f),
                    radius = w * 0.68f
                ),
                center = Offset(w * 0.88f, h * 0.26f),
                radius = w * 0.68f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to CyberCyan.copy(alpha = 0.18f),
                    0.45f to CyberMagenta.copy(alpha = 0.10f),
                    1.0f to Color.Transparent,
                    center = Offset(w * 0.50f, h * 0.74f),
                    radius = w * 0.82f
                ),
                center = Offset(w * 0.50f, h * 0.74f),
                radius = w * 0.82f
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(top = 6.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. HEADER: Electric Neon "XFlox" Logo | Search, Notifications & Online-Ring Avatar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.padding(start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        XfloxCrystalBrandEmblem(
                            size = 42.dp,
                            enableGlow = true,
                            tiltX = 4f,
                            tiltY = -6f,
                            contentDescription = "X Flox emblem"
                        )
                        Text(
                            text = "X FLOX",
                            style = TextStyle(
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color(0xFFFFFFFF),
                                        Color(0xFFD0E3FA),
                                        Color(0xFF7EA6D6)
                                    )
                                ),
                                fontSize = 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 2.6.sp
                            )
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) searchQuery = ""
                            },
                            modifier = Modifier.testTag("top_search_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                CyberCyan.copy(alpha = if (showSearchBar) 0.34f else 0.14f),
                                                Color(0xCC0E1526)
                                            )
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        CyberCyan.copy(alpha = if (showSearchBar) 0.85f else 0.36f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Discover & search creators",
                                    tint = if (showSearchBar) Color.White else Color(0xFFDDE8FA),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = {
                                    showNotifications = true
                                    if (unreadFollowNotifs > 0) viewModel.markAllNotificationsRead()
                                },
                                modifier = Modifier.testTag("top_notifications_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    CyberViolet.copy(alpha = 0.18f),
                                                    Color(0xCC0E1526)
                                                )
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            CyberViolet.copy(alpha = 0.42f),
                                            RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = "Notifications",
                                        tint = Color(0xFFEAF1FC),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (notificationBadgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-8).dp, y = 8.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(CyberMagenta)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onOpenProfile)
                                .testTag("top_profile_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(modifier = Modifier.size(38.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .shadow(10.dp, CircleShape, ambientColor = CyberCyan, spotColor = CyberMagenta)
                                        .clip(CircleShape)
                                        .border(
                                            width = 1.8.dp,
                                            brush = Brush.linearGradient(listOf(CyberCyan, CyberViolet, CyberMagenta)),
                                            shape = CircleShape
                                        )
                                        .padding(2.5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    UserAvatar(
                                        photoUrl = currentUser.photoUrl,
                                        displayName = currentUser.displayName.ifBlank { "X" },
                                        size = 32.dp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                        .border(1.5.dp, CyberBg, CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            // Expandable Search Field + Local Recent Search History + Matching Users
            item {
                AnimatedVisibility(
                    visible = showSearchBar,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .typingLoveBubbleAnchor(searchQuery)
                                .testTag("discover_search_input"),
                            placeholder = { Text("Search @username, posts, or XF-ID", color = TextSecondary) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = CyberCyan) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("discover_search_clear_input")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                                    }
                                }
                            },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                imeAction = androidx.compose.ui.text.input.ImeAction.Search
                            ),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                onSearch = { viewModel.saveRecentSearch(searchQuery) }
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyberCyan,
                                unfocusedBorderColor = GlassBorderLight,
                                focusedContainerColor = Color(0xC20E1422),
                                unfocusedContainerColor = Color(0x990E1422),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )

                        // Recent Searches (saved locally)
                        if (recentSearches.isNotEmpty() && searchQuery.isBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Recent Searches",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TextSecondary
                                    )
                                    TextButton(
                                        onClick = { viewModel.clearRecentSearches() },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("clear_recent_searches_button")
                                    ) {
                                        Text("Clear", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(recentSearches, key = { it }) { savedQuery ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xCC12192B),
                                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    searchQuery = savedQuery
                                                    viewModel.saveRecentSearch(savedQuery)
                                                }
                                                .testTag("recent_search_chip_$savedQuery")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.History,
                                                    contentDescription = null,
                                                    tint = CyberCyan,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = savedQuery,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = TextPrimary,
                                                    maxLines = 1
                                                )
                                                IconButton(
                                                    onClick = { viewModel.removeRecentSearch(savedQuery) },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove $savedQuery",
                                                        tint = TextSecondary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Live matching users (usernames / XF-IDs)
                        if (searchQuery.isNotBlank() && otherUsers.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                otherUsers.take(6).forEach { match ->
                                    Surface(
                                        onClick = {
                                            val token = match.handle.trim().removePrefix("@").ifBlank { match.shortCode }
                                            viewModel.saveRecentSearch(token.ifBlank { searchQuery })
                                            inspectedUserUid = match.uid
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xD4101627),
                                        border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            UserAvatar(
                                                photoUrl = match.photoUrl,
                                                displayName = match.displayName,
                                                size = 38.dp
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = match.displayName.ifBlank { "X Flox User" },
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (match.isVipActive) {
                                                        com.arshfaris.xflox.ui.components.GlowingVipTickBadge(size = 15.dp)
                                                    }
                                                }
                                                Text(
                                                    text = "${match.handle.trim().removePrefix("@")} • ${match.shortCode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyberCyan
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

            // 2. THE "STREAM FLOW" STORY ORBITS (3D Cyber Carousel with Neon Orbital Ribbons)
            item {
                StreamFlowStoryOrbitsSection(
                    stories = visibleStories,
                    users = otherUsers,
                    connectedCount = connectedCount,
                    wavePhase = wavePhase,
                    onCreateStory = { showStoryCreator = true },
                    onOpenStory = { viewingStory = it },
                    onOpenUserChat = { uid -> inspectedUserUid = uid },
                    onOpenReels = onOpenReels,
                    onOpenChatTab = onOpenChatTab,
                    onOpenCreate = onOpenCreate
                )
            }

            // 3. THE HERO EXPERIENCE: Hyper-Immersive 3D Visual Wave Post Card Deck
            if (visiblePosts.isNotEmpty()) {
                item(key = "hero_visual_wave_deck") {
                    val pagerState = rememberPagerState(pageCount = { visiblePosts.size })
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HorizontalPager(
                            state = pagerState,
                            pageSpacing = 12.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) { index ->
                            val post = visiblePosts[index]
                            val likerProfiles = remember(post.likes, allUsers) {
                                allUsers.filter { it.uid in post.likes }.take(3)
                            }
                            val isSaved = post.id in savedItems
                            val isAuthorVip = remember(allUsers, post.authorUid) {
                                allUsers.firstOrNull { it.uid == post.authorUid }?.isVipActive == true
                            }
                            HyperImmersiveWavePostCard(
                                post = post,
                                isLiked = currentUser.uid in post.likes,
                                isSaved = isSaved,
                                isAuthorVip = isAuthorVip,
                                showLikeCount = prefs.showLikeShareCounts,
                                likerProfiles = likerProfiles,
                                wavePhase = wavePhase,
                                onToggleLike = { viewModel.toggleLikeFeedPost(post) },
                                onSaveClick = { savingPostTarget = post },
                                onComment = {
                                    if (post.authorUid.isNotBlank() && post.authorUid != currentUser.uid) {
                                        onOpenChat(post.authorUid)
                                    } else {
                                        onOpenChatTab()
                                    }
                                },
                                onShare = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            buildString {
                                                append(post.authorHandle.ifBlank { post.authorName })
                                                if (post.caption.isNotBlank()) append(": ${post.caption}")
                                                append("\nShared on X Flox")
                                            }
                                        )
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(shareIntent, "Share post"))
                                    }
                                },
                                onAuthorClick = {
                                    if (post.authorUid.isNotBlank() && post.authorUid != currentUser.uid) {
                                        inspectedUserUid = post.authorUid
                                    } else {
                                        onOpenProfile()
                                    }
                                },
                                onMediaClick = {
                                    if (post.mediaUrl.isNotBlank()) {
                                        activeMediaViewer = MediaViewerPayload(
                                            url = post.mediaUrl,
                                            isVideo = post.isVideo,
                                            title = post.authorName.ifBlank { post.authorHandle },
                                            subtitle = post.caption
                                        )
                                    }
                                }
                            )
                        }

                        if (visiblePosts.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(visiblePosts.size.coerceAtMost(8)) { idx ->
                                    val active = pagerState.currentPage == idx
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .height(4.dp)
                                            .width(if (active) 22.dp else 5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (active) Brush.horizontalGradient(listOf(CyberCyan, CyberMagenta))
                                                else Brush.horizontalGradient(
                                                    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.24f))
                                                )
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "real_feed_empty_state") {
                    RealFeedEmptyStateCard(
                        onCreatePost = onOpenCreate,
                        onOpenReels = onOpenReels
                    )
                }
            }

            // 4. LOWER INNOVATIVE MODULE: LIVE MATRIX Symmetrical Holographic Oscilloscope & Live Rooms
            item {
                LiveMatrixWaveModule(
                    onlineCount = if (liveRooms.isNotEmpty()) {
                        liveRooms.sumOf { it.participants.size.coerceAtLeast(1) }
                    } else {
                        connectedCount
                    },
                    mutualCount = mutualCount,
                    wavePhase = wavePhase,
                    onJoinClick = { showLiveRoomsSheet = true }
                )
            }

            // Real Ad Banner: stays 0dp & completely hidden unless an actual ad loads and fills!
            if (AppConfig.isAdsConfiguredFor(selectedAdNetwork)) {
                item(key = "optional_live_ad") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .then(if (bannerAdLoaded) Modifier else Modifier.height(0.dp))
                        ) {
                            if (bannerAdLoaded) {
                                Text(
                                    text = "SPONSORED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = NeonGold,
                                    modifier = Modifier.padding(bottom = 4.dp, start = 6.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (bannerAdLoaded) Color(0xCC0D1322) else Color.Transparent)
                                    .then(
                                        if (bannerAdLoaded) {
                                            Modifier.border(
                                                0.8.dp,
                                                Color.White.copy(alpha = 0.14f),
                                                RoundedCornerShape(16.dp)
                                            )
                                        } else Modifier
                                    )
                            ) {
                                MultiNetworkBannerAd(
                                    network = selectedAdNetwork,
                                    onAdLoaded = { loaded -> bannerAdLoaded = loaded }
                                )
                            }
                        }
                    }
                }
            }

            // Real Creators Discovery Cards below
            if (otherUsers.isNotEmpty()) {
                item {
                    Text(
                        text = "LIVE MESH CREATORS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp
                        ),
                        color = Color(0xFF9FB0CA),
                        modifier = Modifier.padding(start = 18.dp, top = 6.dp)
                    )
                }
                items(otherUsers, key = { it.uid }) { user ->
                    val status = when {
                        user.uid in following && user.uid in followers -> FollowStatus.MUTUAL
                        user.uid in following -> FollowStatus.FOLLOWING
                        user.uid in followers -> FollowStatus.FOLLOW_BACK
                        else -> FollowStatus.NONE
                    }
                    val totalFollowers = viewModel.totalFollowersFor(
                        user = user,
                        followerCountsMap = followerCountsMap
                    )
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        UserConnectionCard(
                            user = user,
                            totalFollowers = totalFollowers,
                            followStatus = status,
                            onFollowToggle = {
                                if (status == FollowStatus.FOLLOWING || status == FollowStatus.MUTUAL) {
                                    pendingUnfollowUser = user
                                } else {
                                    viewModel.toggleFollow(user.uid)
                                }
                            },
                            onOpenProfile = { inspectedUserUid = user.uid },
                            onOpenChat = { onOpenChat(user.uid) }
                        )
                    }
                }
            }
        }
    }

    if (showStoryCreator) {
        StoryCreatorDialog(
            viewModel = viewModel,
            onDismiss = { showStoryCreator = false },
            onOpenArCamera = onOpenCreate
        )
    }

    val activeStory = viewingStory
    if (activeStory != null) {
        StoryViewerDialog(
            story = activeStory,
            currentUserId = currentUser.uid.ifBlank { viewModel.currentUserId },
            allUsers = allUsers,
            onViewed = { viewModel.recordStoryView(it) },
            onDismiss = { viewingStory = null }
        )
    }

    val saveTarget = savingPostTarget
    if (saveTarget != null) {
        val existingCollections = remember(savedItems) {
            (listOf("Favorites", "Inspo", "Travel") + savedItems.values.map { it.collectionName })
                .filter { it.isNotBlank() }
                .distinct()
        }
        val currentSaved = savedItems[saveTarget.id]
        SaveToCollectionDialog(
            currentCollection = currentSaved?.collectionName,
            collections = existingCollections,
            onSelectCollection = { chosenName ->
                viewModel.saveItemToCollection(saveTarget.id, isReel = false, collectionName = chosenName)
                savingPostTarget = null
            },
            onRemoveSaved = {
                viewModel.removeSavedItem(saveTarget.id)
                savingPostTarget = null
            },
            onDismiss = { savingPostTarget = null }
        )
    }

    if (showLiveRoomsSheet) {
        LiveRoomsModalSheet(
            viewModel = viewModel,
            onDismiss = { showLiveRoomsSheet = false }
        )
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            containerColor = GlassSurfaceElevated,
            title = { Text("Notifications", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (missedCalls.isEmpty() && socialNotifications.isEmpty() && followers.isEmpty()) {
                        Text(
                            text = "No new alerts",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        // Real-time Follow & Follow-Back notifications from Supabase
                        socialNotifications.take(8).forEach { notif ->
                            val isFollowingActor = notif.actorUid in following
                            val isMutual = isFollowingActor && notif.actorUid in followers
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (!notif.isRead) CyberCyan.copy(alpha = 0.12f)
                                        else Color.White.copy(alpha = 0.06f)
                                    )
                                    .clickable {
                                        showNotifications = false
                                        if (notif.actorUid.isNotBlank()) inspectedUserUid = notif.actorUid
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserAvatar(
                                    photoUrl = notif.actorPhotoUrl,
                                    displayName = notif.actorName.ifBlank { "User" },
                                    size = 36.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = notif.title.ifBlank { "${notif.actorName} followed you" },
                                        color = TextPrimary,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 2
                                    )
                                    if (notif.body.isNotBlank()) {
                                        Text(
                                            text = notif.body,
                                            color = if (notif.type == "follow_back") CyberCyan else TextSecondary,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (notif.actorUid.isNotBlank() && notif.actorUid != currentUser.uid) {
                                    TextButton(
                                        onClick = {
                                            if (isMutual) {
                                                showNotifications = false
                                                onOpenChat(notif.actorUid)
                                            } else {
                                                viewModel.toggleFollow(notif.actorUid)
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = when {
                                                isMutual -> "Chat"
                                                isFollowingActor -> "Following"
                                                else -> "Follow Back"
                                            },
                                            color = if (isFollowingActor) TextSecondary else CyberCyan,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        // Fallback list of recent followers if notifications table hasn't synced yet
                        if (socialNotifications.isEmpty() && followers.isNotEmpty()) {
                            followers.take(5).forEach { fUid ->
                                val fUser = allUsers.firstOrNull { it.uid == fUid } ?: return@forEach
                                val isMutual = fUid in following
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .clickable {
                                            showNotifications = false
                                            inspectedUserUid = fUid
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    UserAvatar(
                                        photoUrl = fUser.photoUrl,
                                        displayName = fUser.displayName,
                                        size = 34.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = fUser.displayName.ifBlank { fUser.handle },
                                            color = TextPrimary,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = if (isMutual) "Mutual friend" else "Follows you",
                                            color = if (isMutual) CyberCyan else TextSecondary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            if (isMutual) {
                                                showNotifications = false
                                                onOpenChat(fUid)
                                            } else {
                                                viewModel.toggleFollow(fUid)
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (isMutual) "Chat" else "Follow Back",
                                            color = CyberCyan,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        missedCalls.take(5).forEach { call ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .clickable {
                                        showNotifications = false
                                        onOpenChat(call.callerUid)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UserAvatar(
                                    photoUrl = call.callerPhotoUrl,
                                    displayName = call.callerName,
                                    size = 34.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = call.callerName.ifBlank { "X Flox Caller" },
                                        color = TextPrimary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = if (call.videoCall) "Missed video call" else "Missed voice call",
                                        color = CyberMagenta,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        val myTotalFollowers = viewModel.totalFollowersFor(
                            user = currentUser,
                            realFollowersOverride = followers.size,
                            followerCountsMap = followerCountsMap
                        )
                        if (myTotalFollowers > 0L || followers.isNotEmpty()) {
                            Text(
                                text = "${com.arshfaris.xflox.model.formatCompactCount(myTotalFollowers)} total follower${if (myTotalFollowers > 1L) "s" else ""} • ${following.size} following • $mutualCount mutual",
                                color = CyberCyan,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) {
                    Text("Close", color = CyberCyan)
                }
            }
        )
    }

    val unfollowTarget = pendingUnfollowUser
    if (unfollowTarget != null) {
        UnfollowConfirmDialog(
            user = unfollowTarget,
            onConfirm = {
                viewModel.toggleFollow(unfollowTarget.uid)
                pendingUnfollowUser = null
            },
            onDismiss = { pendingUnfollowUser = null }
        )
    }

    val targetProfileUid = inspectedUserUid
    if (targetProfileUid != null) {
        OtherUserProfileDialog(
            targetUid = targetProfileUid,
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
private fun XfloxInfinityRibbonMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h / 2f

        val waveLeft = Path().apply {
            moveTo(0f, cy + h * 0.24f)
            cubicTo(w * 0.14f, -h * 0.10f, w * 0.34f, h * 1.05f, w * 0.56f, cy)
            cubicTo(w * 0.72f, -h * 0.08f, w * 0.88f, h * 0.78f, w, cy - h * 0.16f)
        }
        val haloArc = Path().apply {
            moveTo(w * 0.02f, cy - h * 0.18f)
            cubicTo(w * 0.24f, h * 0.96f, w * 0.52f, -h * 0.14f, w * 0.94f, cy + h * 0.22f)
        }

        drawPath(
            path = waveLeft,
            color = CyberMagenta.copy(alpha = 0.18f),
            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = waveLeft,
            color = CyberMagenta.copy(alpha = 0.34f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = haloArc,
            color = CyberCyan.copy(alpha = 0.18f),
            style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = haloArc,
            color = CyberCyan.copy(alpha = 0.34f),
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
        )

        drawPath(
            path = waveLeft,
            brush = Brush.horizontalGradient(listOf(CyberMagenta.copy(alpha = 0.55f), CyberViolet.copy(alpha = 0.45f), CyberCyan.copy(alpha = 0.65f))),
            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = haloArc,
            brush = Brush.horizontalGradient(listOf(CyberCyan.copy(alpha = 0.5f), Color.Transparent, CyberMagenta.copy(alpha = 0.5f))),
            style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private data class PortalOrbit(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val ringColors: List<Color>,
    val showAudioWave: Boolean,
    val isLiveBadge: Boolean,
    val onClick: () -> Unit
)

@Composable
private fun StreamFlowStoryOrbitsSection(
    stories: List<StoryItem>,
    users: List<UserProfile>,
    connectedCount: Int,
    wavePhase: Float,
    onCreateStory: () -> Unit,
    onOpenStory: (StoryItem) -> Unit,
    onOpenUserChat: (String) -> Unit,
    onOpenReels: () -> Unit,
    onOpenChatTab: () -> Unit,
    onOpenCreate: () -> Unit
) {
    val storyAuthorUids = remember(stories) { stories.map { it.authorUid }.toSet() }
    val extraUsers = remember(users, storyAuthorUids) {
        users.filter { it.uid !in storyAuthorUids }.take(8)
    }

    val orbPalette = remember {
        listOf(
            listOf(CyberIndigo, CyberCyan),
            listOf(CyberMagenta, Color(0xFFFF6BA9)),
            listOf(CyberAmber, Color(0xFFF59E0B)),
            listOf(CyberViolet, Color(0xFFC084FC)),
            listOf(CyberTeal, CyberCyan)
        )
    }

    val realCount = stories.size + extraUsers.size
    val portalOrbs = remember(realCount) {
        val allPortals = listOf(
            PortalOrbit(
                key = "portal_live",
                label = "Reels",
                icon = Icons.Rounded.Movie,
                ringColors = listOf(CyberMagenta, Color(0xFFFF6BA9)),
                showAudioWave = false,
                isLiveBadge = true,
                onClick = onOpenReels
            ),
            PortalOrbit(
                key = "portal_chat",
                label = "Chats",
                icon = Icons.Outlined.ChatBubbleOutline,
                ringColors = listOf(CyberAmber, Color(0xFFF59E0B)),
                showAudioWave = false,
                isLiveBadge = false,
                onClick = onOpenChatTab
            ),
            PortalOrbit(
                key = "portal_create",
                label = "Create",
                icon = Icons.Rounded.Videocam,
                ringColors = listOf(CyberViolet, Color(0xFFC084FC)),
                showAudioWave = false,
                isLiveBadge = false,
                onClick = onOpenCreate
            )
        )
        val needed = (3 - realCount).coerceAtLeast(0)
        allPortals.take(needed)
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // First Story Heart: Glowing Cyan "+ You"
        item(key = "orbit_you") {
            Column(
                modifier = Modifier
                    .width(66.dp)
                    .clickable(onClick = onCreateStory)
                    .testTag("your_story_add_button"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CrystalGlassOrbFrame(
                    ringColors = listOf(CyberCyan, Color(0xFF38BDF8)),
                    sizeDp = 64
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add story",
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                }
                Text(
                    text = "You",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFFEAF2FF),
                    maxLines = 1
                )
            }
        }

        // Real 24h Stories
        itemsIndexed(stories, key = { _, s -> "orbit_story_${s.id}" }) { idx, story ->
            val palette = if (story.audience == "CLOSE_FRIENDS") {
                listOf(Color(0xFF10B981), CyberCyan)
            } else {
                orbPalette[idx % orbPalette.size]
            }
            GlassStoryOrbitOrb(
                photoUrl = story.authorPhotoUrl,
                label = story.authorName.ifBlank { story.authorHandle }.substringBefore(" "),
                ringColors = palette,
                isLiveBadge = idx == 0 || story.isVideo,
                showAudioWave = false,
                wavePhase = wavePhase,
                onClick = { onOpenStory(story) },
                testTag = "story_item_${story.id}"
            )
        }

        // Real connected creators
        itemsIndexed(extraUsers, key = { _, u -> "orbit_user_${u.uid}" }) { idx, user ->
            val shiftedIdx = idx + stories.size
            val palette = orbPalette[shiftedIdx % orbPalette.size]
            GlassStoryOrbitOrb(
                photoUrl = user.photoUrl,
                label = user.displayName.substringBefore(" ").ifBlank { user.handle },
                ringColors = palette,
                isLiveBadge = stories.isEmpty() && idx == 0,
                showAudioWave = false,
                wavePhase = wavePhase,
                onClick = { onOpenUserChat(user.uid) },
                testTag = "story_creator_${user.uid}"
            )
        }

        // Clean real portal shortcuts if feed is brand new
        itemsIndexed(portalOrbs, key = { _, p -> p.key }) { _, portal ->
            Column(
                modifier = Modifier
                    .width(66.dp)
                    .clickable(onClick = portal.onClick)
                    .testTag(portal.key),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.size(width = 66.dp, height = 62.dp), contentAlignment = Alignment.Center) {
                    CrystalGlassOrbFrame(
                        ringColors = portal.ringColors,
                        sizeDp = 64
                    ) {
                        Icon(
                            imageVector = portal.icon,
                            contentDescription = portal.label,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (portal.isLiveBadge) {
                        LiveMiniBadge(modifier = Modifier.align(Alignment.BottomCenter).offset(y = 3.dp))
                    }
                }
                Text(
                    text = portal.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFFDCE6F7),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CrystalGlassOrbFrame(
    ringColors: List<Color>,
    sizeDp: Int,
    content: @Composable () -> Unit
) {
    val first = ringColors.firstOrNull() ?: CyberCyan
    val last = ringColors.lastOrNull() ?: CyberMagenta
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                ambientColor = first.copy(alpha = 0.72f),
                spotColor = last.copy(alpha = 0.72f)
            )
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(first.copy(alpha = 0.24f), Color(0xF0070B16))
                )
            )
            .border(
                width = 2.4.dp,
                brush = Brush.sweepGradient(
                    listOf(first, last, Color.White.copy(alpha = 0.8f), first)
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
                .background(Color(0xFF0A101E)),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
private fun OrbAudioWaveBars(wavePhase: Float, tint: Color) {
    Canvas(modifier = Modifier.size(32.dp)) {
        val barCount = 7
        val spacing = size.width / (barCount + 1)
        for (i in 0 until barCount) {
            val amp = (0.24f + 0.62f * abs(sin(wavePhase + i * 0.88f))) * size.height * 0.68f
            val x = spacing * (i + 1f)
            drawLine(
                color = if (i % 2 == 0) tint else Color(0xFFC084FC),
                start = Offset(x, size.height / 2f - amp / 2f),
                end = Offset(x, size.height / 2f + amp / 2f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun LiveMiniBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(999.dp), ambientColor = CyberMagenta, spotColor = CyberMagenta)
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.horizontalGradient(listOf(CyberMagenta, Color(0xFFFF2E63))))
            .border(0.8.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) {
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            ),
            color = Color.White
        )
    }
}

@Composable
private fun GlassStoryOrbitOrb(
    photoUrl: String,
    label: String,
    ringColors: List<Color>,
    isLiveBadge: Boolean,
    showAudioWave: Boolean,
    wavePhase: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = modifier
            .width(66.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
            CrystalGlassOrbFrame(ringColors = ringColors, sizeDp = 64) {
                UserAvatar(photoUrl = photoUrl, displayName = label, size = 56.dp)
                if (showAudioWave) {
                    OrbAudioWaveBars(wavePhase = wavePhase, tint = CyberCyan)
                }
            }
            if (isLiveBadge) {
                LiveMiniBadge(modifier = Modifier.align(Alignment.BottomCenter).offset(y = 3.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color(0xFFEAF2FF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroEdgeSwirlsCanvas(
    wavePhase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shift = sin(wavePhase) * 10.dp.toPx()

        val leftOuter = Path().apply {
            moveTo(22.dp.toPx(), h * 0.16f)
            cubicTo(
                -18.dp.toPx() + shift, h * 0.38f,
                -12.dp.toPx() - shift, h * 0.68f,
                32.dp.toPx(), h * 0.86f
            )
        }
        val leftInner = Path().apply {
            moveTo(18.dp.toPx(), h * 0.28f)
            cubicTo(
                -8.dp.toPx() - shift * 0.6f, h * 0.50f,
                -2.dp.toPx() + shift * 0.6f, h * 0.72f,
                24.dp.toPx(), h * 0.82f
            )
        }
        val rightOuter = Path().apply {
            moveTo(w - 22.dp.toPx(), h * 0.14f)
            cubicTo(
                w + 18.dp.toPx() - shift, h * 0.38f,
                w + 12.dp.toPx() + shift, h * 0.68f,
                w - 32.dp.toPx(), h * 0.86f
            )
        }
        val rightInner = Path().apply {
            moveTo(w - 18.dp.toPx(), h * 0.28f)
            cubicTo(
                w + 8.dp.toPx() + shift * 0.6f, h * 0.50f,
                w + 2.dp.toPx() - shift * 0.6f, h * 0.72f,
                w - 24.dp.toPx(), h * 0.82f
            )
        }

        drawPath(
            path = leftOuter,
            color = CyberMagenta.copy(alpha = 0.22f),
            style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = leftOuter,
            color = CyberMagenta.copy(alpha = 0.42f),
            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = rightOuter,
            color = CyberCyan.copy(alpha = 0.22f),
            style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = rightOuter,
            color = CyberCyan.copy(alpha = 0.42f),
            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
        )

        drawPath(
            path = leftOuter,
            brush = Brush.verticalGradient(listOf(Color.Transparent, CyberMagenta, Color.White, CyberCyan, Color.Transparent)),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = leftInner,
            brush = Brush.verticalGradient(listOf(Color.Transparent, CyberCyan.copy(alpha = 0.85f), CyberMagenta.copy(alpha = 0.7f), Color.Transparent)),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = rightOuter,
            brush = Brush.verticalGradient(listOf(Color.Transparent, CyberCyan, Color.White, CyberMagenta, Color.Transparent)),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = rightInner,
            brush = Brush.verticalGradient(listOf(Color.Transparent, CyberMagenta.copy(alpha = 0.85f), CyberCyan.copy(alpha = 0.7f), Color.Transparent)),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun RealFeedEmptyStateCard(
    onCreatePost: () -> Unit,
    onOpenReels: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = CyberCyan.copy(alpha = 0.24f),
                spotColor = CyberMagenta.copy(alpha = 0.24f)
            )
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xDE13192C), Color(0xEE0B101E), Color(0xF5080C18))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(CyberCyan.copy(alpha = 0.5f), CyberMagenta.copy(alpha = 0.5f))
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 20.dp, vertical = 26.dp)
            .testTag("real_feed_empty_state_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = "Real-time feed ready",
            tint = CyberCyan,
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = "No Posts Yet",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Posts uploaded by real users appear here live in real time. Share the first photo or video!",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFA9B7D0),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(CyberMagenta, Color(0xFFFF3B6B))))
                    .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onCreatePost)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("hero_create_post_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create post", tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Create Post",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(CyberCyan.copy(alpha = 0.24f), CyberIndigo.copy(alpha = 0.24f))))
                    .border(1.dp, CyberCyan.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenReels)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("hero_watch_reels_button")
            ) {
                Icon(Icons.Rounded.PlayCircleOutline, contentDescription = "Watch reels", tint = CyberCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Reels",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = CyberCyan
                )
            }
        }
    }
}

@Composable
private fun HyperImmersiveWavePostCard(
    post: FeedPost,
    isLiked: Boolean,
    isSaved: Boolean,
    isAuthorVip: Boolean = false,
    showLikeCount: Boolean,
    likerProfiles: List<UserProfile>,
    wavePhase: Float,
    onToggleLike: () -> Unit,
    onSaveClick: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
    onAuthorClick: () -> Unit,
    onMediaClick: () -> Unit
) {
    val preset = CameraFilterPreset.fromName(post.filterName)
    val handleText = post.authorHandle.trim().removePrefix("@").ifBlank {
        post.authorName.ifBlank { "user" }
    }
    val timeAgo = remember(post.createdAt) { formatRelativeTime(post.createdAt) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_post_${post.id}")
    ) {
        HeroEdgeSwirlsCanvas(
            wavePhase = wavePhase,
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp)
                .align(Alignment.Center)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .shadow(
                    elevation = 22.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = CyberCyan.copy(alpha = 0.32f),
                    spotColor = CyberMagenta.copy(alpha = 0.32f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xDE13192C), Color(0xEE0B101E), Color(0xF5080C18))
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            CyberCyan.copy(alpha = 0.65f),
                            Color.White.copy(alpha = 0.28f),
                            CyberViolet.copy(alpha = 0.52f),
                            CyberMagenta.copy(alpha = 0.65f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
        ) {
            // Top Header Inside Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAuthorClick)
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.6.dp, Brush.linearGradient(listOf(CyberCyan, CyberMagenta)), CircleShape)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(photoUrl = post.authorPhotoUrl, displayName = post.authorName.ifBlank { handleText }, size = 34.dp)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = handleText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isAuthorVip) {
                            com.arshfaris.xflox.ui.components.GlowingVipTickBadge(size = 16.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Text(
                        text = timeAgo,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = Color(0xFF9EB0CC)
                    )
                }

                IconButton(onClick = onSaveClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = "Post options",
                        tint = Color(0xFFDCE6F7),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Full-Bleed Rounded Media Frame Inside Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(292.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0A0F1A))
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable(onClick = onMediaClick)
            ) {
                AsyncImage(
                    model = post.mediaUrl,
                    contentDescription = post.caption.ifBlank { "Post by $handleText" },
                    contentScale = ContentScale.Crop,
                    colorFilter = if (post.isVideo) preset.toComposeColorFilter() else null,
                    modifier = Modifier.fillMaxSize()
                )
                if (post.isVideo && preset.overlayAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(preset.overlayTint.copy(alpha = preset.overlayAlpha))
                    )
                }
                if (post.isVideo) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = "Video post",
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier
                            .size(50.dp)
                            .align(Alignment.Center)
                    )
                }

                if (post.caption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xB8060A14), Color(0xEB04070F))
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = formatCaptionWithHashtags(post.caption, CyberCyan),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, lineHeight = 19.sp),
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Colorful 3D Glass Action Boxes & Liked-By Summary Inside Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Like Icon Box
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    if (isLiked) listOf(Color(0xFFE11D48).copy(alpha = 0.48f), CyberMagenta.copy(alpha = 0.35f))
                                    else listOf(Color(0xFFFF3366).copy(alpha = 0.16f), Color(0xCC11172A))
                                )
                            )
                            .border(
                                1.dp,
                                if (isLiked) Color(0xFFFF4D7D) else Color(0xFFFF4D7D).copy(alpha = 0.46f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(onClick = onToggleLike)
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                            .testTag("feed_like_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like post",
                            tint = if (isLiked) Color(0xFFFF3B6B) else Color(0xFFFF6B93),
                            modifier = Modifier.size(18.dp)
                        )
                        if (showLikeCount) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = formatCompactCount(post.likes.size),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    // Comment / Message Author Icon Box
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(listOf(CyberCyan.copy(alpha = 0.20f), Color(0xCC11172A)))
                            )
                            .border(1.dp, CyberCyan.copy(alpha = 0.52f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onComment)
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Message author",
                            tint = CyberCyan,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    // Share Icon Box
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(listOf(CyberViolet.copy(alpha = 0.22f), Color(0xCC11172A)))
                            )
                            .border(1.dp, CyberViolet.copy(alpha = 0.50f), RoundedCornerShape(14.dp))
                            .clickable(onClick = onShare)
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Share post",
                            tint = Color(0xFFEAF1FC),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Save to Collection Bookmark Icon Box
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    if (isSaved) listOf(CyberCyan.copy(alpha = 0.34f), CyberIndigo.copy(alpha = 0.32f))
                                    else listOf(Color.White.copy(alpha = 0.10f), Color(0xCC11172A))
                                )
                            )
                            .border(
                                1.dp,
                                if (isSaved) CyberCyan else Color.White.copy(alpha = 0.28f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(onClick = onSaveClick)
                            .padding(horizontal = 11.dp, vertical = 8.dp)
                            .testTag("feed_save_${post.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isSaved) "Saved to collection" else "Save post",
                            tint = if (isSaved) CyberCyan else Color(0xFFEAF1FC),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (post.likes.isNotEmpty() && showLikeCount) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 2.dp)
                    ) {
                        if (likerProfiles.isNotEmpty()) {
                            Box(modifier = Modifier.width((20 + (likerProfiles.size - 1) * 12).dp).height(20.dp)) {
                                likerProfiles.forEachIndexed { idx, liker ->
                                    Box(
                                        modifier = Modifier
                                            .offset(x = (idx * 12).dp)
                                            .zIndex((3 - idx).toFloat())
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .border(1.2.dp, Color(0xFF0E1422), CircleShape)
                                    ) {
                                        UserAvatar(photoUrl = liker.photoUrl, displayName = liker.displayName, size = 20.dp)
                                    }
                                }
                            }
                        }
                        val firstLiker = likerProfiles.firstOrNull()?.handle?.removePrefix("@")
                            ?: likerProfiles.firstOrNull()?.displayName
                            ?: "X Flox"
                        Text(
                            text = buildAnnotatedString {
                                append("Liked by ")
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) { append(firstLiker) }
                                if (post.likes.size > 1) {
                                    append(" and ")
                                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                        append("${post.likes.size - 1} other${if (post.likes.size - 1 > 1) "s" else ""}")
                                    }
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9EB0CC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveMatrixWaveModule(
    onlineCount: Int,
    mutualCount: Int,
    wavePhase: Float,
    onJoinClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = "LIVE MATRIX",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp,
                fontSize = 10.sp
            ),
            color = Color(0xFFB3C3DC),
            modifier = Modifier.padding(start = 4.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(22.dp), ambientColor = CyberMagenta.copy(alpha = 0.28f), spotColor = CyberCyan.copy(alpha = 0.28f))
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xDC13182A), Color(0xEE080C18)))
                )
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(CyberMagenta.copy(alpha = 0.58f), Color.White.copy(alpha = 0.16f), CyberCyan.copy(alpha = 0.58f))
                    ),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .shadow(6.dp, CircleShape, ambientColor = CyberMagenta, spotColor = CyberMagenta)
                                .clip(CircleShape)
                                .background(CyberMagenta)
                        )
                        Text(
                            text = if (mutualCount > 0) "LIVE ROOM • $mutualCount MUTUAL" else "LIVE ROOM • X FLOX MESH",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                            color = Color.White
                        )
                    }
                    Text(
                        text = "$onlineCount LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyberCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Symmetrical Filled + Stroked Holographic Oscilloscope Waveform
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val midY = h / 2f
                        val steps = 80

                        fun buildSymmetricFill(freq: Float, ampRatio: Float, phaseShift: Float): Path {
                            return Path().apply {
                                moveTo(0f, midY)
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps
                                    val x = t * w
                                    val envelope = sin(t * PI).toFloat().pow(1.4f)
                                    val pulse = (0.40f + 0.60f * abs(sin(t * freq * PI + wavePhase + phaseShift)).toFloat())
                                    val y = midY - pulse * midY * ampRatio * envelope
                                    lineTo(x, y)
                                }
                                for (i in steps downTo 0) {
                                    val t = i.toFloat() / steps
                                    val x = t * w
                                    val envelope = sin(t * PI).toFloat().pow(1.4f)
                                    val pulse = (0.40f + 0.60f * abs(sin(t * freq * PI + wavePhase + phaseShift)).toFloat())
                                    val y = midY + pulse * midY * ampRatio * envelope
                                    lineTo(x, y)
                                }
                                close()
                            }
                        }

                        fun buildStrand(freq: Float, ampRatio: Float, phaseShift: Float): Path {
                            return Path().apply {
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps
                                    val x = t * w
                                    val envelope = sin(t * PI).toFloat().pow(1.2f)
                                    val y = midY + sin(t * freq * PI * 2.0 + wavePhase + phaseShift).toFloat() * (midY * ampRatio) * envelope
                                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                                }
                            }
                        }

                        val bodyWave = buildSymmetricFill(4.8f, 0.90f, 0f)
                        val innerBody = buildSymmetricFill(6.2f, 0.64f, 1.3f)
                        val strandA = buildStrand(3.6f, 0.88f, 0f)
                        val strandB = buildStrand(4.4f, 0.72f, 1.9f)
                        val spineWave = buildStrand(5.5f, 0.34f, 0.8f)

                        // Soft glowing neon mist behind center peak (GPU-accelerated)
                        drawPath(
                            path = bodyWave,
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.25f to CyberCyan.copy(alpha = 0.28f),
                                0.5f to CyberMagenta.copy(alpha = 0.42f),
                                0.75f to CyberCyan.copy(alpha = 0.30f),
                                1.0f to Color.Transparent
                            )
                        )

                        // Translucent filled holographic wave lobes
                        drawPath(
                            path = bodyWave,
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.20f to CyberCyan.copy(alpha = 0.28f),
                                0.48f to CyberMagenta.copy(alpha = 0.48f),
                                0.78f to CyberCyan.copy(alpha = 0.32f),
                                1.0f to Color.Transparent
                            )
                        )
                        drawPath(
                            path = innerBody,
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.30f to CyberViolet.copy(alpha = 0.34f),
                                0.52f to Color.White.copy(alpha = 0.26f),
                                0.75f to CyberCyan.copy(alpha = 0.30f),
                                1.0f to Color.Transparent
                            )
                        )

                        // Crisp midline axis
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, CyberCyan.copy(alpha = 0.55f), Color.White.copy(alpha = 0.72f), CyberMagenta.copy(alpha = 0.55f), Color.Transparent)
                            ),
                            start = Offset(0f, midY),
                            end = Offset(w, midY),
                            strokeWidth = 0.9.dp.toPx()
                        )

                        // Glowing outer wave filaments
                        drawPath(
                            path = strandA,
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, CyberCyan, CyberMagenta, CyberCyan, Color.Transparent)),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = strandB,
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, CyberMagenta.copy(alpha = 0.85f), CyberViolet, CyberCyan.copy(alpha = 0.85f), Color.Transparent)),
                            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = spineWave,
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.78f), Color.Transparent)),
                            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Glossy 3D Magenta-to-Violet JOIN Pill CTA
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .shadow(16.dp, RoundedCornerShape(999.dp), ambientColor = CyberMagenta, spotColor = CyberViolet)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFFFF59B6), Color(0xFFD926A9), Color(0xFF8B2FC9))
                                )
                            )
                            .border(
                                width = 1.1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.78f), CyberMagenta.copy(alpha = 0.4f))
                                ),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .clickable(onClick = onJoinClick)
                            .padding(horizontal = 22.dp, vertical = 10.dp)
                            .testTag("live_matrix_join_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JOIN",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserConnectionCard(
    user: UserProfile,
    totalFollowers: Long,
    followStatus: FollowStatus,
    onFollowToggle: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenChat: () -> Unit
) {
    val isMutual = followStatus == FollowStatus.MUTUAL
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable { onOpenProfile() }
            .testTag("user_card_${user.uid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(photoUrl = user.photoUrl, displayName = user.displayName, size = 48.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${user.handle.trim().removePrefix("@").ifBlank { user.shortCode }} • ${com.arshfaris.xflox.model.formatCompactCount(totalFollowers)} followers",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (followStatus == FollowStatus.FOLLOW_BACK) {
                    Text(text = "Follows you", style = MaterialTheme.typography.labelSmall, color = NeonOrange)
                }
            }
            IconButton(
                onClick = onOpenChat,
                modifier = Modifier.testTag("chat_shortcut_${user.uid}")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isMutual) NeonMint.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMutual) Icons.Rounded.ChatBubble else Icons.Rounded.Lock,
                        contentDescription = if (isMutual) "Open chat" else "Locked chat",
                        tint = if (isMutual) NeonMint else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            FollowActionButton(
                status = followStatus,
                onClick = onFollowToggle,
                testTag = "follow_button_${user.uid}"
            )
        }
    }
}

private fun formatCaptionWithHashtags(caption: String, hashtagColor: Color) = buildAnnotatedString {
    val parts = caption.split(" ")
    parts.forEachIndexed { idx, word ->
        if (idx > 0) append(" ")
        if (word.startsWith("#") && word.length > 1) {
            withStyle(SpanStyle(color = hashtagColor, fontWeight = FontWeight.SemiBold)) { append(word) }
        } else {
            append(word)
        }
    }
}

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
    count >= 1_000 -> String.format("%.1fK", count / 1_000f)
    else -> count.toString()
}

private fun formatRelativeTime(createdAtMs: Long): String {
    if (createdAtMs <= 0L) return "Just now"
    val diffMs = (System.currentTimeMillis() - createdAtMs).coerceAtLeast(0L)
    val mins = diffMs / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        hours < 24L -> "${hours}h ago"
        days < 7L -> "${days}d ago"
        else -> "${days / 7L}w ago"
    }
}

@Composable
private fun SaveToCollectionDialog(
    currentCollection: String?,
    collections: List<String>,
    onSelectCollection: (String) -> Unit,
    onRemoveSaved: () -> Unit,
    onDismiss: () -> Unit
) {
    var customName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassSurfaceElevated,
        title = { Text("Save to Collection", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (currentCollection != null) {
                        "Currently saved in \"$currentCollection\". Pick another collection or create a new one:"
                    } else {
                        "Organize saved posts across all your devices:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(collections, key = { it }) { col ->
                        val selected = col.equals(currentCollection, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCollection(col) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(col) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.08f),
                                selectedContainerColor = CyberCyan.copy(alpha = 0.25f),
                                labelColor = TextPrimary,
                                selectedLabelColor = CyberCyan
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it.take(28) },
                    label = { Text("Or new collection name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_collection_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyberCyan,
                        unfocusedBorderColor = GlassBorderLight,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (customName.isNotBlank()) {
                    Button(
                        onClick = { onSelectCollection(customName.trim()) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan)
                    ) {
                        Text("Save to \"${customName.trim()}\"", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = CyberCyan)
            }
        },
        dismissButton = {
            if (currentCollection != null) {
                TextButton(onClick = onRemoveSaved) {
                    Text("Unsave", color = CyberMagenta)
                }
            }
        }
    )
}
