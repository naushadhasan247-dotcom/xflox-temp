package com.arshfaris.xflox.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arshfaris.xflox.ads.AdManager
import com.arshfaris.xflox.ai.XaiMediaRequestType
import com.arshfaris.xflox.model.AdNetworkType
import com.arshfaris.xflox.model.XaiModelOption
import com.arshfaris.xflox.ui.components.CosmicBackdrop
import com.arshfaris.xflox.ui.components.FullScreenMediaViewerDialog
import com.arshfaris.xflox.ui.components.MediaViewerPayload
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonGold
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import com.arshfaris.xflox.ui.viewmodel.XfloxViewModel
import java.io.File
import java.util.Locale

@Composable
fun XaiSupportAssistantDialog(
    viewModel: XfloxViewModel,
    onOpenLiveSupport: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findXaiHostActivity() }
    val messages by viewModel.xaiMessages.collectAsStateWithLifecycle()
    val isStreaming by viewModel.xaiStreaming.collectAsStateWithLifecycle()
    val quota by viewModel.xaiQuota.collectAsStateWithLifecycle()
    val pendingAdGateForVideo by viewModel.xaiPendingAdGateForVideo.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedXaiModel.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var pendingMediaUri by remember { mutableStateOf<Uri?>(null) }
    var pendingMediaIsVideo by remember { mutableStateOf(false) }
    var explicitMode by remember { mutableStateOf<XaiMediaRequestType?>(null) }
    var adStatusNote by remember { mutableStateOf<String?>(null) }
    var activeViewer by remember { mutableStateOf<MediaViewerPayload?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            pendingMediaUri = uri
            pendingMediaIsVideo = mime.startsWith("video/")
            if (explicitMode == null) {
                explicitMode = if (pendingMediaIsVideo) {
                    XaiMediaRequestType.VIDEO_GEN_OR_EDIT
                } else {
                    XaiMediaRequestType.PHOTO_GEN_OR_EDIT
                }
            }
        }
    }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                input = if (input.isBlank()) spoken else "${input.trim()} $spoken"
            }
        }
    }

    val quickPrompts = remember {
        listOf(
            "Who created this app?",
            "How do mutual chats unlock?",
            "Generate a neon cyberpunk skyline photo"
        )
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
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonCyan)
                        Column {
                            Text(
                                text = "XAI Assistant",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "Photos: ${quota.freePhotosRemaining}/5 free" +
                                    (if (quota.extraPhotoCredits > 0) " +${quota.extraPhotoCredits}" else "") +
                                    "  •  Videos: ${quota.freeVideosRemaining}/2 free" +
                                    (if (quota.extraVideoCredits > 0) " +${quota.extraVideoCredits}" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("xai_quota_banner")
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("xai_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close XAI Assistant", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Gemini Model Switcher (Gemini Pro (Helium) / Gemini Flash / Gemini Flash-Lite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(XaiModelOption.entries) { modelOption ->
                        val isSelected = selectedModel == modelOption
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectXaiModel(modelOption) },
                            label = {
                                Text(
                                    text = modelOption.displayName,
                                    maxLines = 1,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGold.copy(alpha = 0.24f),
                                selectedLabelColor = NeonGold,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("xai_model_chip_${modelOption.modelId}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Creation mode chips + Quick prompts
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = explicitMode == null,
                            onClick = { explicitMode = null },
                            label = { Text("Smart Chat") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                selectedLabelColor = Color.White,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        val photoLabel = if (quota.freePhotosRemaining > 0) {
                            "AI Photo Creator (${quota.freePhotosRemaining}/5 free)"
                        } else {
                            "AI Photo Creator (Watch Ad)"
                        }
                        FilterChip(
                            selected = explicitMode == XaiMediaRequestType.PHOTO_GEN_OR_EDIT,
                            onClick = {
                                explicitMode = if (explicitMode == XaiMediaRequestType.PHOTO_GEN_OR_EDIT) null
                                else XaiMediaRequestType.PHOTO_GEN_OR_EDIT
                            },
                            leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(photoLabel, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonMagenta.copy(alpha = 0.24f),
                                selectedLabelColor = Color.White,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("xai_photo_creator_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = explicitMode == XaiMediaRequestType.VIDEO_GEN_OR_EDIT,
                            onClick = {
                                explicitMode = if (explicitMode == XaiMediaRequestType.VIDEO_GEN_OR_EDIT) null
                                else XaiMediaRequestType.VIDEO_GEN_OR_EDIT
                            },
                            leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Video AI") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGold.copy(alpha = 0.24f),
                                selectedLabelColor = Color.White,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    items(quickPrompts) { prompt ->
                        AssistChip(
                            onClick = { viewModel.sendXaiPrompt(prompt) },
                            label = { Text(prompt, maxLines = 1) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = GlassSurface,
                                labelColor = NeonCyan
                            ),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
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
                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isFromUser) Arrangement.End else Arrangement.Start
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 310.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        when {
                                            msg.isError -> NeonDanger.copy(alpha = 0.16f)
                                            msg.isFromUser -> NeonMagenta.copy(alpha = 0.24f)
                                            else -> GlassSurface.copy(alpha = 0.85f)
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = when {
                                            msg.isError -> NeonDanger.copy(alpha = 0.5f)
                                            msg.isFromUser -> NeonMagenta.copy(alpha = 0.55f)
                                            else -> NeonCyan.copy(alpha = 0.35f)
                                        },
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (msg.attachmentUri.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.10f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (msg.attachmentIsVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                                                contentDescription = null,
                                                tint = NeonCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (msg.attachmentIsVideo) "Gallery Video Attached" else "Gallery Photo Attached",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }

                                if (msg.generatedImagePath.isNotBlank()) {
                                    val imgFile = File(msg.generatedImagePath)
                                    AsyncImage(
                                        model = imgFile,
                                        contentDescription = "AI generated image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val fileUri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    imgFile
                                                ).toString()
                                                activeViewer = MediaViewerPayload(
                                                    url = fileUri,
                                                    isVideo = false,
                                                    title = "XAI Generated Photo",
                                                    subtitle = msg.text
                                                )
                                            }
                                    )
                                }

                                if (msg.generatedVideoPath.isNotBlank()) {
                                    val vidFile = File(msg.generatedVideoPath)
                                    Surface(
                                        onClick = {
                                            val fileUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                vidFile
                                            ).toString()
                                            activeViewer = MediaViewerPayload(
                                                url = fileUri,
                                                isVideo = true,
                                                title = "XAI Generated Video",
                                                subtitle = msg.text
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = NeonMagenta.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(NeonMagenta),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "Play generated video",
                                                    tint = Color.White
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "AI Video Ready",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White
                                                )
                                                Text(
                                                    text = "Tap to play or save MP4",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NeonCyan
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!msg.isFromUser && msg.text.isBlank() && isStreaming) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = NeonCyan,
                                        strokeWidth = 2.dp
                                    )
                                } else if (msg.text.isNotBlank()) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (msg.isError) NeonDanger else TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Pending Attachment Pill (when user picks a photo or video with '+')
                if (pendingMediaUri != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = NeonCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (pendingMediaIsVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                                contentDescription = null,
                                tint = NeonCyan
                            )
                            Text(
                                text = if (pendingMediaIsVideo) {
                                    "Video attached • Describe how to edit/analyze it"
                                } else {
                                    "Photo attached • Describe how to edit/analyze it"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { pendingMediaUri = null },
                                modifier = Modifier.testTag("xai_clear_attachment_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = TextSecondary)
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenLiveSupport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("escalate_live_support_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .background(XfloxPrimaryButtonGradient, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Chat with X Flox Support Team",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        enabled = !isStreaming,
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NeonMagenta.copy(alpha = 0.18f))
                            .border(1.dp, NeonMagenta.copy(alpha = 0.55f), CircleShape)
                            .testTag("xai_attach_media_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Upload photo or video", tint = NeonMagenta)
                    }

                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = {
                            Text(
                                if (pendingMediaUri != null) "How should XAI edit this?" else "Ask XAI or describe media...",
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("xai_prompt_input"),
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        colors = dialogFieldColors()
                    )

                    IconButton(
                        enabled = !isStreaming,
                        onClick = {
                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your XAI prompt...")
                            }
                            runCatching { voiceInputLauncher.launch(speechIntent) }
                                .onFailure {
                                    Toast.makeText(
                                        context,
                                        "Voice typing unavailable on this device",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NeonGold.copy(alpha = 0.16f))
                            .border(1.dp, NeonGold.copy(alpha = 0.5f), CircleShape)
                            .testTag("xai_voice_input_button")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Voice to text", tint = NeonGold)
                    }

                    IconButton(
                        enabled = (input.isNotBlank() || pendingMediaUri != null) && !isStreaming,
                        onClick = {
                            val prompt = input
                            val uri = pendingMediaUri
                            val isVid = pendingMediaIsVideo
                            val mode = explicitMode
                            input = ""
                            pendingMediaUri = null
                            viewModel.sendXaiPrompt(
                                rawPrompt = prompt,
                                attachmentUri = uri,
                                attachmentIsVideo = isVid,
                                explicitMediaType = mode
                            )
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = 0.2f))
                            .testTag("xai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send to XAI", tint = NeonCyan)
                    }
                }
            }
        }
    }

    // AdMob Rewarded Ad Limit Gate (after 5 free photos or 2 free videos)
    val gateForVideo = pendingAdGateForVideo
    if (gateForVideo != null) {
        AlertDialog(
            onDismissRequest = {
                adStatusNote = null
                viewModel.dismissXaiAdGate()
            },
            containerColor = CosmicBgTop,
            title = {
                Text(
                    text = if (gateForVideo) "Free Video Limit Reached (2/2)" else "Free Photo Limit Reached (5/5)",
                    color = NeonGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (gateForVideo) {
                            "You used your 2 free AI video generations/edits. Watch a short AdMob Rewarded Ad to unlock +1 more AI video!"
                        } else {
                            "You used your 5 free AI photo generations/edits. Watch a short AdMob Rewarded Ad to unlock +1 more AI photo!"
                        },
                        color = TextPrimary
                    )
                    if (!adStatusNote.isNullOrBlank()) {
                        Text(
                            text = adStatusNote.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (activity == null) {
                            adStatusNote = "Unable to launch ad from this screen"
                        } else {
                            AdManager.showFirstConfiguredRewarded(
                                activity = activity,
                                onReward = {
                                    adStatusNote = null
                                    viewModel.grantXaiAdReward(isVideo = gateForVideo)
                                },
                                onStatus = { status ->
                                    adStatusNote = status
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMint),
                    modifier = Modifier.testTag("xai_watch_ad_button")
                ) {
                    Icon(Icons.Rounded.OndemandVideo, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Watch Rewarded Ad (+1)", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        adStatusNote = null
                        viewModel.dismissXaiAdGate()
                    }
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    activeViewer?.let { payload ->
        FullScreenMediaViewerDialog(
            media = payload,
            onDismiss = { activeViewer = null }
        )
    }
}

private tailrec fun Context.findXaiHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findXaiHostActivity()
    else -> null
}
