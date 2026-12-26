package com.arshfaris.xflox.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.arshfaris.xflox.camera.BeatPreset
import com.arshfaris.xflox.camera.BeatSyncVideoMaker
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurfaceElevated
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File

/**
 * Creator studio modal for the Auto Beat-Sync Mini Video Maker.
 * Uses the zero-permission Android Photo Picker (`PickMultipleVisualMedia`) so users
 * can select multiple photos/short clips, pick a BPM tempo and music track, and
 * stitch them into a beat-synced vertical MP4 ready for review and posting.
 */
@Composable
fun BeatSyncDialog(
    selectedMusic: MusicAttachment?,
    isLowRamDevice: Boolean,
    onOpenMusicPicker: () -> Unit,
    onClearMusic: () -> Unit,
    onVideoReady: (File) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedUris = remember { mutableStateListOf<Uri>() }
    var selectedPreset by remember { mutableStateOf(BeatPreset.POP) }
    var isRendering by remember { mutableStateOf(false) }
    var progressLabel by remember { mutableStateOf("") }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris.clear()
            selectedUris.addAll(uris.take(10))
        }
    }

    val estimatedDurationSec = remember(selectedUris.size, selectedPreset) {
        val segs = BeatSyncVideoMaker.computeBeatSegments(
            clipCount = selectedUris.size,
            bpm = selectedPreset.bpm
        )
        if (segs.isEmpty()) 0f else (segs.last().last + 1L) / 1000f
    }

    Dialog(
        onDismissRequest = { if (!isRendering) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .testTag("beat_sync_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = GlassSurfaceElevated,
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(NeonCyan.copy(alpha = 0.7f), NeonMagenta.copy(alpha = 0.6f))))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(NeonCyan, NeonMagenta))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Beat Sync",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Beat Sync Maker",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "Auto-trim & stitch clips to the beat",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isRendering) onDismiss() },
                        modifier = Modifier.testTag("beat_sync_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Beat Sync",
                            tint = TextSecondary
                        )
                    }
                }

                // Multi-Media Gallery Picker
                Surface(
                    onClick = {
                        if (!isRendering) {
                            pickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("beat_sync_pick_media_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Pick photos or clips",
                            tint = NeonCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (selectedUris.isEmpty()) {
                                "Select 2–10 photos or short clips"
                            } else {
                                "${selectedUris.size} selected • ~${"%.1f".format(estimatedDurationSec)}s cut"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedUris.isNotEmpty() && !isRendering) {
                            Text(
                                text = "Change",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = NeonCyan
                            )
                        }
                    }
                }

                // Thumbnail Strip
                if (selectedUris.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(selectedUris) { index, uri ->
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected clip ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Beat Tempo Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "BEAT TEMPO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BeatPreset.entries.forEach { preset ->
                            val isSelected = selectedPreset == preset
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !isRendering) { selectedPreset = preset }
                                    .testTag("beat_sync_bpm_${preset.bpm}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) NeonMagenta.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) NeonMagenta else GlassBorderLight.copy(alpha = 0.35f)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) Color.White else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Music Track Picker
                Surface(
                    onClick = { if (!isRendering) onOpenMusicPicker() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("beat_sync_music_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedMusic != null) NeonCyan.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f),
                    border = BorderStroke(
                        1.dp,
                        if (selectedMusic != null) NeonCyan.copy(alpha = 0.7f) else GlassBorderLight.copy(alpha = 0.35f)
                    )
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
                            contentDescription = "Choose music track",
                            tint = if (selectedMusic != null) NeonCyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (selectedMusic != null) {
                                "${selectedMusic.title} • ${selectedMusic.artist}"
                            } else {
                                "Add music track (optional)"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = if (selectedMusic != null) Color.White else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedMusic != null && !isRendering) {
                            IconButton(
                                onClick = onClearMusic,
                                modifier = Modifier.testTag("beat_sync_clear_music")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove music",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Render Action / Progress
                if (isRendering) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = NeonCyan,
                            strokeWidth = 2.2.dp
                        )
                        Text(
                            text = progressLabel.ifBlank { "Stitching beat-sync video..." },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            if (selectedUris.size < 2) {
                                onError("Select at least 2 photos or clips for Beat Sync.")
                                return@Button
                            }
                            isRendering = true
                            progressLabel = "Starting Beat Sync..."
                            val clipsSnapshot = selectedUris.toList()
                            val musicUrl = selectedMusic?.audioUrlOrUri
                            val outFile = File(context.cacheDir, "beatsync_${System.currentTimeMillis()}.mp4")
                            scope.launch {
                                val ok = BeatSyncVideoMaker.renderBeatSyncVideo(
                                    context = context,
                                    mediaUris = clipsSnapshot,
                                    bpm = selectedPreset.bpm,
                                    musicAudioUrlOrUri = musicUrl,
                                    outputFile = outFile,
                                    isLowRamDevice = isLowRamDevice,
                                    onProgress = { msg -> progressLabel = msg }
                                )
                                isRendering = false
                                if (ok && outFile.exists()) {
                                    onVideoReady(outFile)
                                } else {
                                    onError("Could not render Beat-Sync video. Please try different clips.")
                                }
                            }
                        },
                        enabled = selectedUris.size >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("beat_sync_create_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonMagenta,
                            contentColor = Color.White,
                            disabledContainerColor = Color.White.copy(alpha = 0.12f),
                            disabledContentColor = TextSecondary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Create Beat-Sync Video",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}
