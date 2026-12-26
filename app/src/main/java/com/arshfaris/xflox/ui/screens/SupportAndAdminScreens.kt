package com.arshfaris.xflox.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Verified
import com.arshfaris.xflox.model.UserProfile
import com.arshfaris.xflox.model.isVipActive
import com.arshfaris.xflox.model.formatCompactCount
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.CyberGlassPillToggle
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.GradientHeaderTitle
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel


@Composable
fun LiveSupportChatDialog(
    viewModel: XfloxViewModel,
    threadUid: String,
    titleOverride: String? = null,
    onDismiss: () -> Unit
) {
    LaunchedEffect(threadUid) {
        viewModel.openSupportThread(threadUid)
    }

    val messages by viewModel.supportChatMessages.collectAsStateWithLifecycle()
    val profile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdminUser.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendSupportChatMessage(
                threadUid = threadUid,
                text = text.ifBlank { "Appeal screenshot attached" },
                attachmentUri = uri
            )
            text = ""
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CosmicBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = NeonMint)
                        Column {
                            Text(
                                text = titleOverride ?: "X Flox Admin Support",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "UID: ${threadUid.take(12)} • ${profile.handle.ifBlank { profile.shortCode }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("support_chat_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Support Chat", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Send your message or appeal screenshot here. Every message syncs directly to X Flox Admin Support.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = if (isAdmin && threadUid != viewModel.currentUserId) {
                                msg.isAdmin
                            } else {
                                !msg.isAdmin && msg.senderUid == viewModel.currentUserId
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 300.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            if (msg.isAdmin) NeonCyan.copy(alpha = 0.2f)
                                            else NeonMagenta.copy(alpha = 0.22f)
                                        )
                                        .border(
                                            1.dp,
                                            if (msg.isAdmin) NeonCyan.copy(alpha = 0.55f)
                                            else GlassBorderLight,
                                            RoundedCornerShape(18.dp)
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (msg.isAdmin) "X Flox Admin" else msg.senderName.ifBlank { msg.senderHandle },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (msg.isAdmin) NeonCyan else NeonGold
                                    )
                                    if (msg.attachmentUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = msg.attachmentUrl,
                                            contentDescription = "Support attachment",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(160.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    if (msg.text.isNotBlank()) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            attachmentPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("support_chat_attach_button")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = "Attach screenshot", tint = NeonCyan)
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("Write to X Flox Support...", color = TextSecondary) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("support_chat_input"),
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        colors = dialogFieldColors()
                    )
                    IconButton(
                        enabled = text.isNotBlank(),
                        onClick = {
                            val draft = text
                            text = ""
                            viewModel.sendSupportChatMessage(threadUid = threadUid, text = draft)
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NeonMint.copy(alpha = 0.2f))
                            .testTag("support_chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send support message", tint = NeonMint)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminControlCenterDialog(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    val isStrictAdmin = remember(viewModel) { viewModel.isStrictStoreAdmin() }
    if (!isStrictAdmin) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAdminDashboard()
    }

    val allUsers by viewModel.users.collectAsStateWithLifecycle()
    val adminSnapshot by viewModel.adminSnapshot.collectAsStateWithLifecycle()
    val banUpdatingUids by viewModel.banUpdatingUids.collectAsStateWithLifecycle()
    val followerCountUpdatingUids by viewModel.followerCountUpdatingUids.collectAsStateWithLifecycle()
    val isRealtimeConnected by viewModel.isSupabaseRealtimeConnected.collectAsStateWithLifecycle()
    val threads by viewModel.allSupportThreads.collectAsStateWithLifecycle()
    val tickets by viewModel.allAdminTickets.collectAsStateWithLifecycle()
    val updatePolicy by viewModel.appUpdateConfig.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf(0) } // 0 = Users & Bans, 1 = Activity & Blocks, 2 = Support, 3 = Force Update
    var userStatusFilter by remember { mutableStateOf(0) } // 0 = All, 1 = Active, 2 = Banned
    var search by remember { mutableStateOf("") }
    var activeReplyThreadUid by remember { mutableStateOf<String?>(null) }
    var activeReplyTitle by remember { mutableStateOf<String?>(null) }
    var editingFollowersUser by remember { mutableStateOf<UserProfile?>(null) }
    var showPublishAppDialog by remember { mutableStateOf(false) }
    val isStrictStoreAdmin = remember(viewModel) { viewModel.isStrictStoreAdmin() }

    val userByUid = remember(allUsers) { allUsers.associateBy { it.uid } }

    val totalUsersCount = if (adminSnapshot.totalUsers > 0) adminSnapshot.totalUsers else allUsers.size
    val bannedUsersCount = if (adminSnapshot.totalUsers > 0) adminSnapshot.bannedUsers else allUsers.count { it.isSuspended }
    val activeUsersCount = (totalUsersCount - bannedUsersCount).coerceAtLeast(0)

    val filteredUsers = remember(allUsers, search, userStatusFilter) {
        allUsers.filter { u ->
            val matchesStatus = when (userStatusFilter) {
                1 -> !u.isSuspended
                2 -> u.isSuspended
                else -> true
            }
            val matchesSearch = search.isBlank() ||
                u.displayName.contains(search, ignoreCase = true) ||
                u.handle.contains(search, ignoreCase = true) ||
                u.shortCode.contains(search, ignoreCase = true) ||
                u.uid.contains(search, ignoreCase = true)
            matchesStatus && matchesSearch
        }
    }

    val rankedActivityUsers = remember(allUsers, adminSnapshot.userActivity) {
        allUsers.sortedByDescending { u ->
            val act = adminSnapshot.userActivity[u.uid]
            (act?.sentMessagesCount ?: 0) * 2 + (act?.followersCount ?: 0) + (act?.blockedUsersCount ?: 0)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CosmicBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonGold.copy(alpha = 0.16f))
                                .border(1.dp, NeonGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = NeonGold)
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Admin Dashboard",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isRealtimeConnected) NeonMint.copy(alpha = 0.16f)
                                            else NeonGold.copy(alpha = 0.16f)
                                        )
                                        .border(
                                            1.dp,
                                            if (isRealtimeConnected) NeonMint.copy(alpha = 0.6f) else NeonGold.copy(alpha = 0.5f),
                                            RoundedCornerShape(50)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isRealtimeConnected) "LIVE" else "SYNC",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isRealtimeConnected) NeonMint else NeonGold
                                    )
                                }
                            }
                            Text(
                                text = "Admin Role • Live Cloud Control",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isStrictStoreAdmin) {
                            OutlinedButton(
                                onClick = { showPublishAppDialog = true },
                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.75f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_add_app_button")
                            ) {
                                Text(
                                    text = com.arshfaris.xflox.model.tr("+ Add App"),
                                    color = NeonCyan,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.refreshAdminDashboard() },
                            modifier = Modifier.testTag("admin_refresh_button")
                        ) {
                            if (adminSnapshot.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NeonCyan
                                )
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Admin Stats", tint = NeonCyan)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("admin_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Admin Dashboard", tint = TextPrimary)
                        }
                    }
                }

                // Real-time KPI Grid (Total, Active, Banned, Messages, Follows, Blocks)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminKpiCard(
                            label = "Total Users",
                            value = totalUsersCount.toString(),
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Active Users",
                            value = activeUsersCount.toString(),
                            accent = NeonMint,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Banned",
                            value = bannedUsersCount.toString(),
                            accent = NeonDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminKpiCard(
                            label = "Messages",
                            value = adminSnapshot.totalMessages.toString(),
                            accent = NeonMagenta,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Follows",
                            value = adminSnapshot.totalFollows.toString(),
                            accent = NeonGold,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Blocks",
                            value = adminSnapshot.totalBlocks.toString(),
                            accent = NeonOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminKpiCard(
                            label = "VIP Ads Today",
                            value = adminSnapshot.vipAdsToday.toString(),
                            accent = Color(0xFFFFD60A),
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Active VIP",
                            value = adminSnapshot.activeVipUsers.toString(),
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiCard(
                            label = "Reports",
                            value = adminSnapshot.reports.size.toString(),
                            accent = NeonDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!adminSnapshot.error.isNullOrBlank()) {
                    Text(
                        text = adminSnapshot.error.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonDanger
                    )
                }

                // Tabs
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            label = { Text("Users & Bans ($totalUsersCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonMagenta.copy(alpha = 0.25f),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_tab_users")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            label = { Text("Activity & Blocks") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.25f),
                                selectedLabelColor = NeonCyan
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_tab_activity")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 2,
                            onClick = { activeTab = 2 },
                            label = { Text("Support (${threads.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonMint.copy(alpha = 0.22f),
                                selectedLabelColor = NeonMint
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_tab_support")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 3,
                            onClick = { activeTab = 3 },
                            label = { Text("Force Update") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGold.copy(alpha = 0.25f),
                                selectedLabelColor = NeonGold
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_tab_update")
                        )
                    }
                    item {
                        FilterChip(
                            selected = activeTab == 4,
                            onClick = { activeTab = 4 },
                            label = { Text("Reports (${adminSnapshot.reports.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonDanger.copy(alpha = 0.25f),
                                selectedLabelColor = NeonDanger
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_tab_reports")
                        )
                    }
                }

                if (activeTab == 0) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search name, username, or User ID", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_user_search_input"),
                        shape = RoundedCornerShape(16.dp),
                        colors = dialogFieldColors()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = userStatusFilter == 0,
                                onClick = { userStatusFilter = 0 },
                                label = { Text("All ($totalUsersCount)") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        item {
                            FilterChip(
                                selected = userStatusFilter == 1,
                                onClick = { userStatusFilter = 1 },
                                label = { Text("Active ($activeUsersCount)") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        item {
                            FilterChip(
                                selected = userStatusFilter == 2,
                                onClick = { userStatusFilter = 2 },
                                label = { Text("Banned ($bannedUsersCount)") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredUsers.isEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "No matching users found in Supabase.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(filteredUsers, key = { it.uid }) { user ->
                                val activity = adminSnapshot.userActivity[user.uid]
                                val isOwnerAdmin = user.uid == viewModel.currentUserId
                                val isUpdatingBan = user.uid in banUpdatingUids

                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            UserAvatar(photoUrl = user.photoUrl, displayName = user.displayName, size = 46.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = user.displayName.ifBlank { user.handle },
                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (user.isVipActive) {
                                                        com.arshfaris.xflox.ui.components.GlowingVipTickBadge(size = 16.dp)
                                                    }
                                                }
                                                Text(
                                                    text = "${user.handle.trim().removePrefix("@").ifBlank { "user" }} • ID: ${user.shortCode.ifBlank { "XF-${user.uid.take(5).uppercase()}" }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NeonCyan,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        when {
                                                            isOwnerAdmin -> NeonGold.copy(alpha = 0.16f)
                                                            user.isSuspended -> NeonDanger.copy(alpha = 0.18f)
                                                            else -> NeonMint.copy(alpha = 0.16f)
                                                        }
                                                    )
                                                    .border(
                                                        1.dp,
                                                        when {
                                                            isOwnerAdmin -> NeonGold.copy(alpha = 0.6f)
                                                            user.isSuspended -> NeonDanger.copy(alpha = 0.7f)
                                                            else -> NeonMint.copy(alpha = 0.55f)
                                                        },
                                                        RoundedCornerShape(50)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = when {
                                                        isOwnerAdmin -> "ADMIN"
                                                        user.isSuspended -> "BANNED"
                                                        else -> "ACTIVE"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = when {
                                                        isOwnerAdmin -> NeonGold
                                                        user.isSuspended -> NeonDanger
                                                        else -> NeonMint
                                                    }
                                                )
                                            }
                                        }

                                        val realFollowers = activity?.followersCount ?: 0
                                        val totalFollowers = (user.followersCount + realFollowers).coerceAtLeast(0L)
                                        // Per-user real-time activity summary
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AdminMiniStatPill(
                                                label = "Msgs",
                                                value = (activity?.sentMessagesCount ?: 0).toString(),
                                                accent = NeonMagenta,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AdminMiniStatPill(
                                                label = "Followers",
                                                value = formatCompactCount(totalFollowers),
                                                accent = NeonCyan,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AdminMiniStatPill(
                                                label = "Following",
                                                value = (activity?.followingCount ?: 0).toString(),
                                                accent = NeonGold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AdminMiniStatPill(
                                                label = "Blocked",
                                                value = (activity?.blockedUsersCount ?: 0).toString(),
                                                accent = NeonOrange,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        if (user.followersCount > 0L) {
                                            Text(
                                                text = "Base boost: ${formatCompactCount(user.followersCount)} + $realFollowers real = ${formatCompactCount(totalFollowers)} shown",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonGold
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (isOwnerAdmin) {
                                                OutlinedButton(
                                                    enabled = false,
                                                    onClick = {},
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp),
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.5f))
                                                ) {
                                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = NeonGold)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Admin", color = NeonGold)
                                                }
                                            } else {
                                                OutlinedButton(
                                                    enabled = !isUpdatingBan,
                                                    onClick = {
                                                        viewModel.toggleUserSuspended(user.uid, !user.isSuspended)
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("admin_ban_button_${user.uid}"),
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (user.isSuspended) NeonMint else NeonDanger
                                                    )
                                                ) {
                                                    if (isUpdatingBan) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(16.dp),
                                                            strokeWidth = 2.dp,
                                                            color = if (user.isSuspended) NeonMint else NeonDanger
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "Updating...",
                                                            color = if (user.isSuspended) NeonMint else NeonDanger
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = if (user.isSuspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                                            contentDescription = null,
                                                            tint = if (user.isSuspended) NeonMint else NeonDanger
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = if (user.isSuspended) "Unban" else "Ban",
                                                            color = if (user.isSuspended) NeonMint else NeonDanger,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedButton(
                                                onClick = { editingFollowersUser = user },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_edit_followers_${user.uid}"),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.7f))
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = null, tint = NeonGold, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Followers", color = NeonGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    activeReplyThreadUid = user.uid
                                                    activeReplyTitle = "Support • ${user.handle.ifBlank { user.displayName }}"
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                                            ) {
                                                Icon(Icons.Rounded.SupportAgent, contentDescription = "Support chat with ${user.displayName}", tint = NeonCyan)
                                            }
                                        }

                                        // VIP Tick Management Row (Grant 24h VIP / Revoke VIP)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { viewModel.adminGrantVip24h(user.uid) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_grant_vip_${user.uid}"),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, Color(0xFFFFD60A).copy(alpha = 0.85f))
                                            ) {
                                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFFFFD60A), modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Grant 24h VIP", color = Color(0xFFFFD60A), fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            if (user.isVipActive) {
                                                OutlinedButton(
                                                    onClick = { viewModel.adminRevokeVip(user.uid) },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("admin_revoke_vip_${user.uid}"),
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.7f))
                                                ) {
                                                    Text("Revoke VIP", color = NeonDanger, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (activeTab == 1) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Forum, contentDescription = null, tint = NeonMagenta)
                                Text(
                                    text = "USER ACTIVITY & ENGAGEMENT",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = NeonMagenta
                                )
                            }
                        }

                        items(rankedActivityUsers, key = { "activity_${it.uid}" }) { user ->
                            val act = adminSnapshot.userActivity[user.uid]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        UserAvatar(photoUrl = user.photoUrl, displayName = user.displayName, size = 38.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = user.displayName.ifBlank { user.handle },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${user.handle.trim().removePrefix("@").ifBlank { "user" }} • ID: ${user.shortCode.ifBlank { user.uid.take(8) }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (user.isSuspended) {
                                            Text(
                                                text = "BANNED",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = NeonDanger
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AdminMiniStatPill(
                                            label = "Sent",
                                            value = (act?.sentMessagesCount ?: 0).toString(),
                                            accent = NeonMagenta,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AdminMiniStatPill(
                                            label = "Recv",
                                            value = (act?.receivedMessagesCount ?: 0).toString(),
                                            accent = NeonCyan,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AdminMiniStatPill(
                                            label = "Followers",
                                            value = formatCompactCount((user.followersCount + (act?.followersCount ?: 0)).coerceAtLeast(0L)),
                                            accent = NeonMint,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AdminMiniStatPill(
                                            label = "Following",
                                            value = (act?.followingCount ?: 0).toString(),
                                            accent = NeonGold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if ((act?.blockedUsersCount ?: 0) > 0 || (act?.blockedByCount ?: 0) > 0) {
                                        Text(
                                            text = "Blocked ${act?.blockedUsersCount ?: 0} users • Blocked by ${act?.blockedByCount ?: 0} users",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonOrange
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, tint = NeonOrange)
                                Text(
                                    text = "WHO BLOCKED WHOM (${adminSnapshot.blockPairs.size})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = NeonOrange
                                )
                            }
                        }

                        if (adminSnapshot.blockPairs.isEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "No block records found in Supabase.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                adminSnapshot.blockPairs,
                                key = { "blk_${it.blockerUid}_${it.blockedUid}" }
                            ) { pair ->
                                val blocker = userByUid[pair.blockerUid]
                                val blocked = userByUid[pair.blockedUid]
                                val blockerLabel = blocker?.let {
                                    "${it.displayName} (${it.handle.ifBlank { it.shortCode }})"
                                } ?: pair.blockerUid.take(12)
                                val blockedLabel = blocked?.let {
                                    "${it.displayName} (${it.handle.ifBlank { it.shortCode }})"
                                } ?: pair.blockedUid.take(12)

                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Block, contentDescription = null, tint = NeonDanger)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = blockerLabel,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = NeonCyan,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                    contentDescription = "blocked",
                                                    tint = NeonDanger,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = blockedLabel,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = NeonDanger,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                            }
                                            if (pair.createdAt > 0L) {
                                                Text(
                                                    text = "Blocked at ${
                                                        android.text.format.DateFormat.format("dd MMM, hh:mm a", pair.createdAt)
                                                    }",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (activeTab == 2) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(threads, key = { it.userUid }) { thread ->
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        activeReplyThreadUid = thread.userUid
                                        activeReplyTitle = "Chat • ${thread.handle.ifBlank { thread.displayName }}"
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${thread.displayName} (${thread.handle})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        if (thread.isSuspended) {
                                            Text("SUSPENDED", color = NeonDanger, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Text(
                                        text = thread.handle.ifBlank { "ID: ${thread.userUid.take(8)}" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan
                                    )
                                    Text(
                                        text = thread.lastMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (tickets.isNotEmpty()) {
                            item {
                                Text(
                                    text = "RECENT SUPPORT TICKETS",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonOrange,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            items(tickets, key = { it.id }) { ticket ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "[${ticket.category}] ${ticket.subject}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "${ticket.displayName} • ID: ${ticket.uid.take(8)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonCyan
                                        )
                                        Text(
                                            text = ticket.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (activeTab == 4) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (adminSnapshot.reports.isEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("No User Reports", color = NeonMint, fontWeight = FontWeight.Bold)
                                        Text(
                                            "User complaints from chats will appear here in real time from Supabase user_reports.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            items(adminSnapshot.reports, key = { it.id }) { report ->
                                val reportedUser = userByUid[report.reportedUid]
                                val reporterUser = userByUid[report.reporterUid]
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Flag, contentDescription = null, tint = NeonDanger, modifier = Modifier.size(18.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Reported: ${reportedUser?.displayName ?: report.reportedUid.take(10)}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = TextPrimary
                                                )
                                                Text(
                                                    text = "By: ${reporterUser?.displayName ?: report.reporterUid.take(10)} • ${report.reason}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NeonOrange
                                                )
                                            }
                                            TextButton(
                                                onClick = { viewModel.adminDismissReport(report.id) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Dismiss", color = TextSecondary)
                                            }
                                        }
                                        if (report.details.isNotBlank()) {
                                            Text(
                                                text = report.details,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { viewModel.adminDeleteAllDirtyChats(report.reportedUid) },
                                                colors = ButtonDefaults.buttonColors(containerColor = NeonDanger),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_delete_dirty_chats_${report.reportedUid}")
                                            ) {
                                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Delete All Dirty Chats", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            val isBanned = reportedUser?.isSuspended == true
                                            OutlinedButton(
                                                onClick = { viewModel.toggleUserSuspended(report.reportedUid, !isBanned) },
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, if (isBanned) NeonMint else NeonOrange),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_report_block_${report.reportedUid}")
                                            ) {
                                                Text(
                                                    text = if (isBanned) "Unblock" else "Block User",
                                                    color = if (isBanned) NeonMint else NeonOrange,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    var minVersionText by remember(updatePolicy.minRequiredVersionCode) {
                        mutableStateOf(updatePolicy.minRequiredVersionCode.toString())
                    }
                    var latestVersionCodeText by remember(updatePolicy.latestVersionCode) {
                        mutableStateOf(updatePolicy.latestVersionCode.toString())
                    }
                    var latestVersionName by remember(updatePolicy.latestVersionName) {
                        mutableStateOf(updatePolicy.latestVersionName)
                    }
                    var updateTitle by remember(updatePolicy.updateTitle) {
                        mutableStateOf(updatePolicy.updateTitle)
                    }
                    var releaseNotes by remember(updatePolicy.releaseNotes) {
                        mutableStateOf(updatePolicy.releaseNotes)
                    }
                    var updateUrl by remember(updatePolicy.updateUrl, updatePolicy.apkDownloadUrl) {
                        mutableStateOf(updatePolicy.apkDownloadUrl.ifBlank { updatePolicy.updateUrl })
                    }
                    var githubRepo by remember(updatePolicy.githubRepo) {
                        mutableStateOf(updatePolicy.githubRepo)
                    }
                    var forceEnabled by remember(updatePolicy.forceUpdate) {
                        mutableStateOf(updatePolicy.forceUpdate)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = NeonCyan)
                                    Column {
                                        Text(
                                            text = "Remote Force Update Manager",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "Installed build: v${com.arshfaris.xflox.BuildConfig.VERSION_NAME} (code ${com.arshfaris.xflox.BuildConfig.VERSION_CODE})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonGold
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Force Update Gate", color = TextPrimary, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "Block older versions",
                                            color = TextSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    CyberGlassPillToggle(
                                        checked = forceEnabled,
                                        onCheckedChange = { forceEnabled = it },
                                        testTag = "admin_force_update_toggle"
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = minVersionText,
                                        onValueChange = { minVersionText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Min Version Code") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = dialogFieldColors()
                                    )
                                    OutlinedTextField(
                                        value = latestVersionCodeText,
                                        onValueChange = { latestVersionCodeText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Latest Code") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = dialogFieldColors()
                                    )
                                }

                                OutlinedTextField(
                                    value = latestVersionName,
                                    onValueChange = { latestVersionName = it },
                                    label = { Text("Latest Version Name (e.g. 1.1.0)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = dialogFieldColors()
                                )

                                OutlinedTextField(
                                    value = updateTitle,
                                    onValueChange = { updateTitle = it },
                                    label = { Text("Update Headline") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = dialogFieldColors()
                                )

                                OutlinedTextField(
                                    value = releaseNotes,
                                    onValueChange = { releaseNotes = it },
                                    label = { Text("What's New / Release Notes") },
                                    minLines = 2,
                                    maxLines = 4,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = dialogFieldColors()
                                )

                                OutlinedTextField(
                                    value = updateUrl,
                                    onValueChange = { updateUrl = it },
                                    label = { Text("Direct APK / Release URL") },
                                    placeholder = { Text("https://github.com/owner/repo/releases/download/.../XFlox.apk", color = TextSecondary) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = dialogFieldColors()
                                )

                                OutlinedTextField(
                                    value = githubRepo,
                                    onValueChange = { githubRepo = it },
                                    label = { Text("GitHub Repo (owner/repo, Optional)") },
                                    placeholder = { Text("e.g. arshfaris/xflox", color = TextSecondary) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = dialogFieldColors()
                                )

                                Button(
                                    onClick = {
                                        val minCode = minVersionText.toIntOrNull() ?: 1
                                        val latestCode = latestVersionCodeText.toIntOrNull() ?: minCode
                                        viewModel.publishAppUpdateConfig(
                                            minRequiredVersionCode = minCode,
                                            latestVersionCode = latestCode,
                                            latestVersionName = latestVersionName,
                                            forceUpdate = forceEnabled,
                                            updateTitle = updateTitle,
                                            releaseNotes = releaseNotes,
                                            updateUrl = updateUrl,
                                            apkDownloadUrl = updateUrl,
                                            githubRepo = githubRepo
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("admin_push_force_update_button"),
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
                                        Text("Push Live Force Update", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val replyTarget = activeReplyThreadUid
    if (replyTarget != null) {
        LiveSupportChatDialog(
            viewModel = viewModel,
            threadUid = replyTarget,
            titleOverride = activeReplyTitle,
            onDismiss = { activeReplyThreadUid = null }
        )
    }

    if (showPublishAppDialog && isStrictStoreAdmin) {
        AdminPublishAppDialog(
            viewModel = viewModel,
            onDismiss = { showPublishAppDialog = false }
        )
    }

    val editTarget = editingFollowersUser
    if (editTarget != null) {
        val realFollows = adminSnapshot.userActivity[editTarget.uid]?.followersCount ?: 0
        val isSavingCount = editTarget.uid in followerCountUpdatingUids
        var countInput by remember(editTarget.uid, editTarget.followersCount) {
            mutableStateOf(editTarget.followersCount.toString())
        }
        val parsedCount = countInput.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val combinedTotal = (parsedCount + realFollows).coerceAtLeast(0L)

        AlertDialog(
            onDismissRequest = { if (!isSavingCount) editingFollowersUser = null },
            containerColor = GlassSurfaceElevated,
            title = {
                Text(
                    text = "Edit Followers Count",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${editTarget.displayName} (${editTarget.handle.ifBlank { editTarget.shortCode }})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = NeonCyan
                    )
                    Text(
                        text = "Supabase profiles.followers_count + $realFollows real follows = ${formatCompactCount(combinedTotal)} displayed",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonGold
                    )
                    OutlinedTextField(
                        value = countInput,
                        onValueChange = { raw ->
                            countInput = raw.filter { it.isDigit() }.take(12)
                        },
                        label = { Text("Base followers_count") },
                        singleLine = true,
                        enabled = !isSavingCount,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_followers_count_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = dialogFieldColors()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val presets = listOf(
                            0L to "0",
                            10_000L to "10K",
                            100_000L to "100K",
                            500_000L to "500K",
                            1_000_000L to "1M"
                        )
                        items(presets, key = { it.first }) { (presetVal, presetLabel) ->
                            AssistChip(
                                onClick = { if (!isSavingCount) countInput = presetVal.toString() },
                                label = { Text(presetLabel, fontWeight = FontWeight.Bold) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = GlassSurface,
                                    labelColor = NeonCyan
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSavingCount,
                    onClick = {
                        viewModel.adminUpdateFollowersCount(editTarget.uid, parsedCount)
                        editingFollowersUser = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_save_followers_count_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold)
                ) {
                    Text(
                        text = if (isSavingCount) "Saving..." else "Save (${formatCompactCount(combinedTotal)})",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingCount,
                    onClick = { editingFollowersUser = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
fun SuspendedAccountScreen(
    viewModel: XfloxViewModel,
    onSignOut: () -> Unit
) {
    var showSupportChat by remember { mutableStateOf(false) }
    var showXaiDialog by remember { mutableStateOf(false) }
    var showAppealTicketDialog by remember { mutableStateOf(false) }

    CosmicBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(modifier = Modifier.widthIn(max = 460.dp)) {
                Column(
                    modifier = Modifier.padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(NeonDanger.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = "Account Suspended",
                            tint = NeonDanger,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    GradientHeaderTitle(text = "Suspended")
                    Text(
                        text = com.arshfaris.xflox.data.SupabaseAuthService.ACCOUNT_SUSPENDED_MESSAGE,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = NeonDanger,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Access to Reels, Discover, and social chats is currently locked. You can still message X Flox Admin Support, send an appeal ticket, or ask XAI below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = { showSupportChat = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("suspended_contact_support_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .background(XfloxPrimaryButtonGradient, RoundedCornerShape(16.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Chat with Admin Support", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { showAppealTicketDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("suspended_submit_ticket_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f))
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Appeal / Report to Admin", color = NeonCyan, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { showXaiDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("suspended_ask_xai_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonMint)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ask XAI Assistant", color = NeonMint, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("suspended_sign_out_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GlassBorderLight)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = TextSecondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out", color = TextSecondary)
                    }
                }
            }
        }
    }

    if (showSupportChat) {
        LiveSupportChatDialog(
            viewModel = viewModel,
            threadUid = viewModel.currentUserId,
            titleOverride = "Account Suspension Appeal",
            onDismiss = { showSupportChat = false }
        )
    }

    if (showXaiDialog) {
        XaiSupportAssistantDialog(
            viewModel = viewModel,
            onOpenLiveSupport = {
                showXaiDialog = false
                showSupportChat = true
            },
            onDismiss = { showXaiDialog = false }
        )
    }

    if (showAppealTicketDialog) {
        var subject by remember { mutableStateOf("Account Review Request") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAppealTicketDialog = false },
            containerColor = GlassSurfaceElevated,
            title = { Text("Send Info to Admin", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your report goes straight to X Flox Admin even while your account is suspended.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("suspended_ticket_subject_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = dialogFieldColors()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Describe your issue or appeal") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("suspended_ticket_message_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = dialogFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = subject.isNotBlank() && details.isNotBlank(),
                    onClick = {
                        viewModel.submitSupportTicket(
                            category = "Suspension Appeal",
                            subject = subject,
                            message = details,
                            onComplete = { showAppealTicketDialog = false }
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("suspended_ticket_submit_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Send to Admin", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAppealTicketDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(GlassSurface.copy(alpha = 0.72f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminMiniStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.1f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
