package com.arshfaris.xflox.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshfaris.xflox.model.LiveRoom
import com.arshfaris.xflox.model.LiveRoomParticipant
import com.arshfaris.xflox.ui.components.GlassCard
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveRoomsModalSheet(
    viewModel: XfloxViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val liveRooms by viewModel.liveRooms.collectAsStateWithLifecycle()

    var roomTitle by remember { mutableStateOf("") }
    var isVideoRoom by remember { mutableStateOf(false) }
    var pendingCreateAction by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var pendingJoinAction by remember { mutableStateOf<LiveRoom?>(null) }

    val roomPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioOk = grants[Manifest.permission.RECORD_AUDIO] == true
        val createArgs = pendingCreateAction
        val joinRoom = pendingJoinAction
        pendingCreateAction = null
        pendingJoinAction = null
        if (!audioOk) {
            viewModel.postStatusMessage("Microphone permission is required for Live Rooms")
            return@rememberLauncherForActivityResult
        }
        if (createArgs != null) {
            val (title, wantVideo) = createArgs
            val camOk = !wantVideo || grants[Manifest.permission.CAMERA] == true
            viewModel.createAndJoinLiveRoom(title, wantVideo && camOk)
            onDismiss()
        } else if (joinRoom != null) {
            val camOk = !joinRoom.videoRoom || grants[Manifest.permission.CAMERA] == true
            viewModel.joinLiveRoom(joinRoom, withVideo = joinRoom.videoRoom && camOk)
            onDismiss()
        }
    }

    fun launchWithPermissions(needVideo: Boolean, onCreate: (() -> Unit)? = null, joinTarget: LiveRoom? = null) {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (needVideo) needed.add(Manifest.permission.CAMERA)
        val allGranted = needed.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            onCreate?.invoke()
            if (joinTarget != null) {
                viewModel.joinLiveRoom(joinTarget, withVideo = joinTarget.videoRoom)
            }
            onDismiss()
        } else {
            if (joinTarget != null) {
                pendingJoinAction = joinTarget
            } else {
                pendingCreateAction = (roomTitle.trim().ifBlank { "X Flox Hangout" }) to needVideo
            }
            roomPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD8040712))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = GlassSurfaceElevated,
                border = BorderStroke(
                    1.2.dp,
                    Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.7f), NeonMagenta.copy(alpha = 0.7f)))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .heightIn(max = 680.dp)
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.25f), NeonMagenta.copy(alpha = 0.25f))))
                                    .border(1.dp, NeonCyan.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, tint = NeonCyan)
                            }
                            Column {
                                Text(
                                    text = "Live Rooms",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Group audio & video hangout rooms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("live_rooms_close_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Live Rooms", tint = TextSecondary)
                        }
                    }

                    // Start New Room Glass Card
                    GlassCard(
                        cornerRadius = 20.dp,
                        borderBrush = Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.6f), NeonMagenta.copy(alpha = 0.6f)))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "START NEW ROOM",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = NeonCyan
                            )
                            OutlinedTextField(
                                value = roomTitle,
                                onValueChange = { roomTitle = it },
                                placeholder = { Text("Late Night Squad Vibe...", color = TextSecondary) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("live_room_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = NeonCyan,
                                    unfocusedBorderColor = GlassBorderLight,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !isVideoRoom,
                                    onClick = { isVideoRoom = false },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Audio Room") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                        selectedLabelColor = NeonCyan,
                                        selectedLeadingIconColor = NeonCyan
                                    ),
                                    modifier = Modifier.testTag("live_room_type_audio")
                                )
                                FilterChip(
                                    selected = isVideoRoom,
                                    onClick = { isVideoRoom = true },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Videocam,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Video Room") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonMagenta.copy(alpha = 0.22f),
                                        selectedLabelColor = NeonMagenta,
                                        selectedLeadingIconColor = NeonMagenta
                                    ),
                                    modifier = Modifier.testTag("live_room_type_video")
                                )
                            }
                            Button(
                                onClick = {
                                    val cleanTitle = roomTitle.trim().ifBlank { "X Flox Hangout" }
                                    launchWithPermissions(
                                        needVideo = isVideoRoom,
                                        onCreate = { viewModel.createAndJoinLiveRoom(cleanTitle, isVideoRoom) }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonMagenta,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("live_room_create_button")
                            ) {
                                Text("Go Live", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text(
                        text = "ACTIVE ROOMS (${liveRooms.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = TextSecondary
                    )

                    if (liveRooms.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No live rooms right now. Start one above for your squad!",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(liveRooms, key = { it.id }) { room ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xCC0D1324),
                                    border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        UserAvatar(
                                            photoUrl = room.hostPhotoUrl,
                                            displayName = room.hostName,
                                            size = 44.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = room.title.ifBlank { "Live Room" },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = if (room.videoRoom) NeonMagenta.copy(alpha = 0.22f) else NeonCyan.copy(alpha = 0.22f)
                                                ) {
                                                    Text(
                                                        text = if (room.videoRoom) "VIDEO" else "AUDIO",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                                        color = if (room.videoRoom) NeonMagenta else NeonCyan,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "${room.participants.size.coerceAtLeast(1)} live • ${room.hostName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                launchWithPermissions(
                                                    needVideo = room.videoRoom,
                                                    joinTarget = room
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = NeonCyan,
                                                contentColor = Color(0xFF031018)
                                            ),
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("live_room_join_${room.id}")
                                        ) {
                                            Text("Join", fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveRoomStageOverlay(
    room: LiveRoom,
    viewModel: XfloxViewModel,
    modifier: Modifier = Modifier
) {
    BackHandler { viewModel.leaveActiveLiveRoom() }

    val context = LocalContext.current
    val rtcState by viewModel.agoraCallManager.state.collectAsStateWithLifecycle()
    val me by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val camPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val participants = remember(room.participants) {
        room.participants.values.sortedBy { it.joinedAt }
    }
    val showLocalVideo = room.videoRoom && !rtcState.isCameraOff

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070A16), CosmicBgTop, Color(0xFF04060E))
                )
            )
    ) {
        // Optional full-screen live video stage for Video Rooms
        if (showLocalVideo) {
            if (rtcState.isDualCameraEnabled) {
                DualCallCameraSurface(
                    primaryIsFront = rtcState.isFrontCamera,
                    hasCameraPermission = hasCameraPermission,
                    onSwapPrimary = { viewModel.agoraCallManager.switchCamera() },
                    onRequestCameraPermission = { camPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LiveCallCameraPreviewSurface(
                    isFrontCamera = rtcState.isFrontCamera,
                    hasCameraPermission = hasCameraPermission,
                    onRequestCameraPermission = { camPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88040712))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = NeonDanger.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, NeonDanger.copy(alpha = 0.8f))
                        ) {
                            Text(
                                text = "LIVE • ${participants.size.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (room.videoRoom) NeonMagenta.copy(alpha = 0.22f) else NeonCyan.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (room.videoRoom) "VIDEO ROOM" else "AUDIO ROOM",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (room.videoRoom) NeonMagenta else NeonCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = room.title.ifBlank { "Live Room" },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Hosted by ${room.hostName.ifBlank { "X Flox Creator" }} • ${rtcState.statusNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Button(
                    onClick = { viewModel.leaveActiveLiveRoom() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonDanger,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("live_room_leave_button")
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (room.hostUid == me.uid) "End" else "Leave",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Remote Agora video strip if another participant joined with video
            if (room.videoRoom && rtcState.isEngineReady && rtcState.remoteUid != null) {
                val rUid = rtcState.remoteUid!!
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xBB0A0F1E),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceView(ctx).also { sv ->
                                viewModel.agoraCallManager.attachRemoteView(sv, rUid)
                            }
                        },
                        update = { sv ->
                            viewModel.agoraCallManager.attachRemoteView(sv, rUid)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Participants Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(participants, key = { it.uid }) { member ->
                    LiveRoomParticipantTile(
                        participant = member,
                        isHost = member.uid == room.hostUid
                    )
                }
            }

            // Reaction Pill + Quick Emoji Bar + Controls Dock
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedVisibility(
                    visible = room.lastReaction.isNotBlank(),
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC11182E),
                        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "Squad Vibe ${room.lastReaction}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                // Reaction Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("🔥", "❤️", "🙌", "🎵").forEach { emoji ->
                        Surface(
                            onClick = { viewModel.sendLiveRoomReaction(emoji) },
                            shape = CircleShape,
                            color = Color(0xB80E1426),
                            border = BorderStroke(1.dp, GlassBorderLight.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("live_room_react_$emoji")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }

                // Bottom Controls Dock
                GlassCard(
                    cornerRadius = 26.dp,
                    borderBrush = Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.6f), NeonViolet.copy(alpha = 0.6f)))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.toggleLiveRoomMute() },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(if (rtcState.isMuted) NeonDanger.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f))
                                .testTag("live_room_mute_button")
                        ) {
                            Icon(
                                imageVector = if (rtcState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (rtcState.isMuted) "Unmute microphone" else "Mute microphone",
                                tint = if (rtcState.isMuted) NeonDanger else NeonCyan
                            )
                        }

                        if (room.videoRoom) {
                            IconButton(
                                onClick = { viewModel.toggleLiveRoomVideo() },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(if (rtcState.isCameraOff) NeonDanger.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f))
                                    .testTag("live_room_video_button")
                            ) {
                                Icon(
                                    imageVector = if (rtcState.isCameraOff) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                                    contentDescription = if (rtcState.isCameraOff) "Turn camera on" else "Turn camera off",
                                    tint = if (rtcState.isCameraOff) NeonDanger else NeonMagenta
                                )
                            }

                            IconButton(
                                onClick = { viewModel.agoraCallManager.switchCamera() },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .testTag("live_room_flip_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cameraswitch,
                                    contentDescription = "Flip camera",
                                    tint = TextPrimary
                                )
                            }

                            Surface(
                                onClick = { viewModel.agoraCallManager.toggleDualCamera() },
                                shape = RoundedCornerShape(999.dp),
                                color = if (rtcState.isDualCameraEnabled) NeonMint.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.1f),
                                border = BorderStroke(
                                    1.dp,
                                    if (rtcState.isDualCameraEnabled) NeonMint else GlassBorderLight
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("live_room_dual_cam_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "Dual Cam",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (rtcState.isDualCameraEnabled) NeonMint else TextPrimary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { viewModel.leaveActiveLiveRoom() },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(NeonDanger)
                                .testTag("live_room_end_dock_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = "Leave Live Room",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRoomParticipantTile(
    participant: LiveRoomParticipant,
    isHost: Boolean
) {
    val ringColor = when {
        participant.isMuted -> TextSecondary.copy(alpha = 0.45f)
        isHost -> NeonMagenta
        else -> NeonCyan
    }
    GlassCard(
        cornerRadius = 20.dp,
        borderBrush = Brush.linearGradient(listOf(ringColor.copy(alpha = 0.7f), ringColor.copy(alpha = 0.25f)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .border(2.dp, ringColor, CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                UserAvatar(
                    photoUrl = participant.photoUrl,
                    displayName = participant.displayName,
                    size = 50.dp
                )
            }
            Text(
                text = participant.displayName.ifBlank { "Guest" },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (participant.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (participant.isMuted) "Muted" else "Speaking",
                    tint = if (participant.isMuted) NeonDanger else NeonMint,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isHost) "Host" else if (participant.isMuted) "Muted" else "Live",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isHost) NeonMagenta else TextSecondary
                )
            }
        }
    }
}
