package com.arshfaris.xflox.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ScreenShare
import androidx.compose.material.icons.automirrored.rounded.StopScreenShare
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshfaris.xflox.model.CameraFilterPreset
import com.arshfaris.xflox.rtc.AgoraVoiceChangerPreset
import com.arshfaris.xflox.ui.components.UserAvatar
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxAppTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun FullScreenCallHud(
    peerName: String,
    peerPhotoUrl: String,
    elapsedSeconds: Long,
    isConnected: Boolean = false,
    statusLabel: String,
    isSpeakerOn: Boolean,
    isMuted: Boolean,
    isVideoOn: Boolean,
    isFrontCamera: Boolean,
    isScreenSharing: Boolean,
    showSwitchCamera: Boolean,
    isDualCameraEnabled: Boolean = false,
    hideTopRightPip: Boolean = false,
    voiceChangerEnabled: Boolean,
    watchTogetherEnabled: Boolean,
    activeVoiceChanger: AgoraVoiceChangerPreset,
    palette: XfloxAppTheme,
    pulseScale: Float,
    sweepAngle: Float,
    glowAlpha: Float,
    wavePhase: Float,
    onCycleVoiceChanger: ((AgoraVoiceChangerPreset) -> Unit)?,
    onToggleSpeaker: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleVideo: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onSwitchCamera: (() -> Unit)?,
    onToggleDualCamera: (() -> Unit)? = null,
    onOpenChat: (() -> Unit)?,
    onEndCall: () -> Unit,
    selectedVirtualBg: com.arshfaris.xflox.camera.GreenScreenMode = com.arshfaris.xflox.camera.GreenScreenMode.OFF,
    onSelectVirtualBg: ((com.arshfaris.xflox.camera.GreenScreenMode, android.net.Uri?) -> Unit)? = null,
    fullBleedVideoBackground: (@Composable BoxScope.() -> Unit)?,
    localVideoPip: (@Composable BoxScope.() -> Unit)?
) {
    val context = LocalContext.current
    val formattedTimer = remember(elapsedSeconds) {
        String.format(Locale.US, "%02d:%02d", elapsedSeconds / 60L, elapsedSeconds % 60L)
    }

    val voiceEffects = remember { AgoraVoiceChangerPreset.entries }
    var localVoiceEffect by remember { mutableStateOf(activeVoiceChanger) }
    val currentVoiceEffect = if (onCycleVoiceChanger != null) activeVoiceChanger else localVoiceEffect
    var showArFiltersBar by remember { mutableStateOf(false) }
    val arFilters = remember { CameraFilterPreset.entries }
    var selectedArFilter by remember { mutableStateOf(CameraFilterPreset.ORIGINAL) }
    val virtualBgOptions = remember {
        listOf(
            com.arshfaris.xflox.camera.GreenScreenMode.OFF,
            com.arshfaris.xflox.camera.GreenScreenMode.BLUR,
            com.arshfaris.xflox.camera.GreenScreenMode.DUBAI_BURJ,
            com.arshfaris.xflox.camera.GreenScreenMode.LUSH_GARDEN,
            com.arshfaris.xflox.camera.GreenScreenMode.TRAVEL_BEACH,
            com.arshfaris.xflox.camera.GreenScreenMode.CUSTOM_PHOTO
        )
    }
    val customBgPhotoLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSelectVirtualBg?.invoke(com.arshfaris.xflox.camera.GreenScreenMode.CUSTOM_PHOTO, uri)
        }
    }

    val hasFullScreenVideo = fullBleedVideoBackground != null
    var controlsVisible by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
                )
            )
            .then(
                if (hasFullScreenVideo) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { controlsVisible = !controlsVisible }
                } else Modifier
            )
    ) {
        // LAYER 0: 100% Full-Screen Video Feed OR Clean Audio-Only Stage
        if (hasFullScreenVideo) {
            Box(modifier = Modifier.fillMaxSize()) {
                fullBleedVideoBackground()
            }

            // Optional AR filter tint over full-screen video
            if (selectedArFilter != CameraFilterPreset.ORIGINAL) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    selectedArFilter.previewSwatchTop.copy(alpha = 0.14f),
                                    selectedArFilter.overlayTint.copy(
                                        alpha = selectedArFilter.overlayAlpha.coerceAtLeast(0.14f).coerceAtMost(0.32f)
                                    ),
                                    selectedArFilter.glowAccent.copy(alpha = 0.18f)
                                )
                            )
                        )
                )
            }

            // Top & bottom translucent scrims for crisp overlay contrast
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF03050C).copy(alpha = 0.68f),
                                Color(0xFF03050C).copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0xFF03050C).copy(alpha = 0.42f),
                                Color(0xFF03050C).copy(alpha = 0.80f)
                            )
                        )
                    )
            )
        } else {
            AudioOnlyCallStage(
                peerName = peerName,
                peerPhotoUrl = peerPhotoUrl,
                formattedTimer = formattedTimer,
                isConnected = isConnected,
                statusLabel = statusLabel,
                isMuted = isMuted,
                palette = palette,
                pulseScale = pulseScale,
                sweepAngle = sweepAngle,
                glowAlpha = glowAlpha,
                wavePhase = wavePhase,
                onEnableVideo = onToggleVideo,
                modifier = Modifier.fillMaxSize()
            )
        }

        // LAYER 1: Floating Frosted Top Status Bar
        AnimatedVisibility(
            visible = !hasFullScreenVideo || controlsVisible,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier.testTag("call_top_collapse_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x8A0A1020))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize or end call",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0x8E0A1020),
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = 1.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    NeonCyan.copy(alpha = 0.56f),
                                    Color.White.copy(alpha = 0.20f)
                                )
                            ),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .testTag("call_connected_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isMuted -> Color(0xFFF59E0B)
                                        isConnected -> Color(0xFF4ADE80)
                                        else -> NeonCyan
                                    }
                                )
                        )
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isConnected) {
                                "${peerName.ifBlank { "Call" }} • $formattedTimer"
                            } else {
                                "${peerName.ifBlank { "Call" }} • $statusLabel"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }

            }
        }



        // LAYER 3: Sleek Floating Picture-in-Picture (PiP) Card in Top-Right Corner (ONLY when a 2nd live video stream exists)
        if (hasFullScreenVideo && !hideTopRightPip && localVideoPip != null) {
            TopRightFloatingPipCard(
                showSwitchCamera = showSwitchCamera,
                onSwitchCamera = onSwitchCamera,
                localVideoPip = localVideoPip,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 14.dp)
            )
        }

        // LAYER 4: Floating Semi-Transparent Frosted Glass Bottom Controls Dock
        AnimatedVisibility(
            visible = !hasFullScreenVideo || controlsVisible,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hudContext = LocalContext.current
                AnimatedVisibility(visible = isScreenSharing, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleScreenShare,
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xBA0C2236),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.1.dp, palette.primaryAccent, RoundedCornerShape(999.dp))
                                .testTag("call_screen_sharing_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryAccent)
                                )
                                Text(
                                    text = "Stop Screen Share",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                (hudContext as? android.app.Activity)?.moveTaskToBack(true)
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xBA092B24),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.1.dp, NeonMint, RoundedCornerShape(999.dp))
                                .testTag("call_screen_share_minimize_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Switch App",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = NeonMint,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Expanded Backgrounds & Filters Drawer
                AnimatedVisibility(
                    visible = showArFiltersBar,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (onSelectVirtualBg != null && isVideoOn) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xC4081122),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.85f), Color(0xFF10B981))),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .testTag("call_virtual_backgrounds_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    virtualBgOptions.forEach { bgMode ->
                                        val active = bgMode == selectedVirtualBg
                                        Surface(
                                            onClick = {
                                                if (bgMode == com.arshfaris.xflox.camera.GreenScreenMode.CUSTOM_PHOTO) {
                                                    customBgPhotoLauncher.launch(
                                                        androidx.activity.result.PickVisualMediaRequest(
                                                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                                        )
                                                    )
                                                } else {
                                                    onSelectVirtualBg.invoke(bgMode, null)
                                                }
                                            },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (active) NeonCyan.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                                            modifier = Modifier
                                                .border(
                                                    1.dp,
                                                    if (active) NeonCyan else Color.White.copy(alpha = 0.18f),
                                                    RoundedCornerShape(999.dp)
                                                )
                                                .testTag("call_bg_${bgMode.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = if (bgMode == com.arshfaris.xflox.camera.GreenScreenMode.OFF) "Real BG" else bgMode.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (active) Color.White else TextSecondary,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xB80A1020),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.8f), NeonMagenta.copy(alpha = 0.8f))),
                                    RoundedCornerShape(999.dp)
                                )
                                .testTag("call_ar_filters_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                arFilters.forEach { filter ->
                                    val active = filter == selectedArFilter
                                    Surface(
                                        onClick = { selectedArFilter = filter },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (active) filter.glowAccent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier.border(
                                            1.dp,
                                            if (active) filter.glowAccent else Color.White.copy(alpha = 0.18f),
                                            RoundedCornerShape(999.dp)
                                        )
                                    ) {
                                        Text(
                                            text = if (filter == CameraFilterPreset.ORIGINAL) "No Filter" else filter.displayName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) Color.White else TextSecondary,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Utility Pills Row: Voice FX • Front/Rear Flip • Backgrounds & Filters
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (voiceChangerEnabled) {
                        FrostedUtilityPill(
                            icon = Icons.Rounded.GraphicEq,
                            label = currentVoiceEffect.displayName,
                            isActive = currentVoiceEffect != AgoraVoiceChangerPreset.NORMAL,
                            accentColor = NeonViolet,
                            onClick = {
                                val nextIdx = (voiceEffects.indexOf(currentVoiceEffect) + 1) % voiceEffects.size
                                val nextPreset = voiceEffects[nextIdx]
                                localVoiceEffect = nextPreset
                                onCycleVoiceChanger?.invoke(nextPreset)
                                Toast.makeText(
                                    context,
                                    "Voice Changer: ${nextPreset.displayName}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            testTag = "call_voice_fx_button"
                        )
                    }
                    if (showSwitchCamera && onSwitchCamera != null) {
                        FrostedUtilityPill(
                            icon = Icons.Rounded.Cameraswitch,
                            label = if (isFrontCamera) "Front" else "Rear",
                            isActive = !isFrontCamera,
                            accentColor = NeonCyan,
                            onClick = onSwitchCamera,
                            testTag = "call_mini_flip_camera_button"
                        )
                    }
                    if (isVideoOn && onToggleDualCamera != null) {
                        FrostedUtilityPill(
                            icon = Icons.Rounded.Cameraswitch,
                            label = if (isDualCameraEnabled) "Dual ON" else "Dual Cam",
                            isActive = isDualCameraEnabled,
                            accentColor = Color(0xFF10B981),
                            onClick = onToggleDualCamera,
                            testTag = "call_dual_camera_button"
                        )
                    }
                    val hasBgOrFilter = selectedArFilter != CameraFilterPreset.ORIGINAL ||
                        selectedVirtualBg != com.arshfaris.xflox.camera.GreenScreenMode.OFF
                    val pillLabel = when {
                        selectedVirtualBg != com.arshfaris.xflox.camera.GreenScreenMode.OFF -> "BG: ${selectedVirtualBg.label}"
                        selectedArFilter != CameraFilterPreset.ORIGINAL -> selectedArFilter.displayName
                        else -> "Backgrounds & Filters"
                    }
                    FrostedUtilityPill(
                        icon = Icons.Rounded.Add,
                        label = pillLabel,
                        isActive = showArFiltersBar || hasBgOrFilter,
                        accentColor = NeonMagenta,
                        onClick = { showArFiltersBar = !showArFiltersBar },
                        testTag = "call_ar_filters_button"
                    )
                }

                // Primary 5-Button Frosted Glass Dock
                Surface(
                    shape = RoundedCornerShape(34.dp),
                    color = Color(0x9E0B1120),
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .shadow(
                            elevation = 24.dp,
                            shape = RoundedCornerShape(34.dp),
                            ambientColor = NeonCyan.copy(alpha = 0.55f),
                            spotColor = NeonMagenta.copy(alpha = 0.55f)
                        )
                        .border(
                            width = 1.6.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    NeonCyan.copy(alpha = 0.85f),
                                    Color.White.copy(alpha = 0.34f),
                                    NeonMagenta.copy(alpha = 0.85f)
                                )
                            ),
                            shape = RoundedCornerShape(34.dp)
                        )
                        .testTag("call_control_capsule_dock")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FrostedDockActionButton(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = "Mute",
                            isActive = isMuted,
                            activeGlowColor = Color(0xFFF43F5E),
                            onClick = onToggleMute,
                            testTag = "call_mute_button"
                        )
                        FrostedDockActionButton(
                            icon = if (isVideoOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            label = "Video",
                            isActive = isVideoOn,
                            activeGlowColor = palette.tertiaryAccent,
                            onClick = onToggleVideo,
                            testTag = "call_camera_button"
                        )
                        FrostedEndCallButton(
                            onClick = onEndCall,
                            testTag = "call_end_button"
                        )
                        FrostedDockActionButton(
                            icon = if (isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp
                            else Icons.AutoMirrored.Rounded.VolumeOff,
                            label = "Speaker",
                            isActive = isSpeakerOn,
                            activeGlowColor = palette.primaryAccent,
                            onClick = onToggleSpeaker,
                            testTag = "call_speaker_button"
                        )
                        FrostedDockActionButton(
                            icon = if (isScreenSharing) Icons.AutoMirrored.Rounded.StopScreenShare
                            else Icons.AutoMirrored.Rounded.ScreenShare,
                            label = if (isScreenSharing) "Stop Share" else "Share",
                            isActive = isScreenSharing,
                            activeGlowColor = palette.secondaryAccent,
                            onClick = onToggleScreenShare,
                            testTag = "call_screen_share_button"
                        )
                    }
                }

                // Bottom Swipe Up to Chat Pill
                Surface(
                    onClick = {
                        if (onOpenChat != null) onOpenChat()
                        else Toast.makeText(context, "Keep call active — use Back to view chat", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0x88080D1C),
                    modifier = Modifier
                        .pointerInput(onOpenChat) {
                            detectVerticalDragGestures { _, dragAmount ->
                                if (dragAmount < -18f && onOpenChat != null) {
                                    onOpenChat()
                                }
                            }
                        }
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        )
                        .testTag("call_swipe_up_chat_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Swipe up to chat",
                            tint = NeonCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Swipe Up to Chat",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopRightFloatingPipCard(
    showSwitchCamera: Boolean,
    onSwitchCamera: (() -> Unit)?,
    localVideoPip: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 108.dp, height = 148.dp)
            .shadow(
                elevation = 18.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = NeonCyan.copy(alpha = 0.45f),
                spotColor = NeonMagenta.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0x9A0A1020))
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                    listOf(
                        NeonCyan.copy(alpha = 0.90f),
                        Color.White.copy(alpha = 0.35f),
                        NeonMagenta.copy(alpha = 0.85f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .testTag("call_local_video_pip")
    ) {
        localVideoPip()

        if (showSwitchCamera && onSwitchCamera != null) {
            IconButton(
                onClick = onSwitchCamera,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("call_frame_switch_camera_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xB8080D1C))
                        .border(1.dp, NeonCyan.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch front or rear camera",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xB0070B18),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
                .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
        ) {
            Text(
                text = "You",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp
                ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun AudioOnlyCallStage(
    peerName: String,
    peerPhotoUrl: String,
    formattedTimer: String,
    isConnected: Boolean,
    statusLabel: String,
    isMuted: Boolean,
    palette: XfloxAppTheme,
    pulseScale: Float,
    sweepAngle: Float,
    glowAlpha: Float,
    wavePhase: Float,
    onEnableVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 84.dp, bottom = 216.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            MiniWaveBars(
                phase = wavePhase,
                color = palette.primaryAccent,
                isMuted = isMuted,
                mirror = false,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            )

            Box(
                modifier = Modifier.size(182.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension * 0.47f * pulseScale
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                palette.primaryAccent.copy(alpha = 0.35f),
                                palette.tertiaryAccent.copy(alpha = 0.30f),
                                palette.secondaryAccent.copy(alpha = 0.30f),
                                palette.primaryAccent.copy(alpha = 0.35f)
                            ),
                            center = center
                        ),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx()),
                        alpha = glowAlpha
                    )
                    val innerRadius = size.minDimension * 0.38f
                    rotate(degrees = sweepAngle, pivot = center) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(NeonCyan, NeonViolet, NeonMagenta, NeonCyan),
                                center = center
                            ),
                            radius = innerRadius,
                            center = center,
                            style = Stroke(width = 3.dp.toPx()),
                            alpha = 0.92f
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF1F2B4D), Color(0xFF0C1226))
                            )
                        )
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(NeonCyan, NeonViolet, NeonMagenta)),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (peerPhotoUrl.isNotBlank()) {
                        UserAvatar(
                            photoUrl = peerPhotoUrl,
                            displayName = peerName,
                            size = 116.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = peerName,
                            tint = NeonCyan,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
            }

            MiniWaveBars(
                phase = wavePhase + 1.0f,
                color = palette.secondaryAccent,
                isMuted = isMuted,
                mirror = true,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = peerName.ifBlank { "Call" },
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (isConnected) "$statusLabel • $formattedTimer" else statusLabel,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = Color(0xFFCBD5E1),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            onClick = onEnableVideo,
            shape = RoundedCornerShape(999.dp),
            color = Color(0xBA0D1528),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .border(
                    1.1.dp,
                    Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.78f), NeonMagenta.copy(alpha = 0.72f))),
                    RoundedCornerShape(999.dp)
                )
                .testTag("call_enable_video_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Turn on camera",
                    tint = NeonCyan,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "Turn On Camera",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun MiniWaveBars(
    phase: Float,
    color: Color,
    isMuted: Boolean,
    mirror: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 10
        val spacing = size.width / barCount
        val centerY = size.height / 2f
        val maxHalfH = size.height * 0.44f
        for (i in 0 until barCount) {
            val idx = if (mirror) (barCount - 1 - i) else i
            val proximity = idx.toFloat() / (barCount - 1).coerceAtLeast(1)
            val amp = if (isMuted) 0.12f
            else (0.20f + 0.80f * abs(sin(phase + idx * 0.68f)) * (0.5f + 0.5f * cos(phase * 0.7f - idx * 0.4f))) *
                (0.32f + 0.68f * proximity)
            val halfH = (maxHalfH * amp).coerceAtLeast(2.dp.toPx())
            val x = i * spacing + spacing / 2f
            drawLine(
                color = color.copy(alpha = (0.30f + 0.60f * proximity).coerceIn(0f, 1f)),
                start = Offset(x, centerY - halfH),
                end = Offset(x, centerY + halfH),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun FrostedUtilityPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (isActive) accentColor.copy(alpha = 0.28f) else Color(0x940A1020),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 1.dp,
                color = if (isActive) accentColor else Color.White.copy(alpha = 0.26f),
                shape = RoundedCornerShape(999.dp)
            )
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) accentColor else Color(0xFFE2E8F0),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.5.sp
                ),
                color = if (isActive) Color.White else Color(0xFFDDE5F4),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FrostedDockActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    activeGlowColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) {
                        Brush.radialGradient(
                            listOf(activeGlowColor.copy(alpha = 0.54f), Color(0xCC121A30))
                        )
                    } else {
                        Brush.verticalGradient(listOf(Color(0x9925304A), Color(0xB3121829)))
                    }
                )
                .border(
                    width = if (isActive) 1.4.dp else 1.dp,
                    color = if (isActive) activeGlowColor else Color.White.copy(alpha = 0.24f),
                    shape = CircleShape
                )
                .clickable(onClick = onClick)
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isActive) activeGlowColor else Color(0xFFD0DAEB),
            maxLines = 1
        )
    }
}

@Composable
private fun FrostedEndCallButton(
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(58.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFFFF2A52),
                    spotColor = Color(0xFFFF2A52)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF6B7E), Color(0xFFE11D48), Color(0xFF9F1239))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.80f), CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CallEnd,
                contentDescription = "End Call",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = "End Call",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color(0xFFFDA4AF),
            maxLines = 1
        )
    }
}
