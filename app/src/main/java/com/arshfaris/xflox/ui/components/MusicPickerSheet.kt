package com.arshfaris.xflox.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.data.OnlineMusicService
import com.arshfaris.xflox.data.OnlineMusicTrack
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonDanger
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import kotlinx.coroutines.launch

private val TrendingMusicTags = listOf(
    "Bollywood Hits",
    "Punjabi Vibes",
    "Lo-Fi Chill",
    "Phonk",
    "Romantic"
)

@Composable
fun MusicPickerDialog(
    currentMusic: MusicAttachment?,
    onSelectMusic: (MusicAttachment?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Online, 1 = Device Gallery
    var searchQuery by remember { mutableStateOf("Bollywood Hits") }
    var tracks by remember { mutableStateOf<List<OnlineMusicTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var localAttachment by remember {
        mutableStateOf(currentMusic?.takeIf { it.isLocalFile })
    }
    var stagedMusic by remember {
        mutableStateOf(currentMusic)
    }

    // Single reusable memory-bounded ExoPlayer for online/local preview audition
    val previewPlayer = remember(context) {
        com.arshfaris.xflox.media.DevicePerformanceOptimizer.buildExoPlayer(context).apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    var previewingKey by remember { mutableStateOf<String?>(null) }

    DisposableEffect(previewPlayer) {
        onDispose {
            runCatching { previewPlayer.stop() }
            runCatching { previewPlayer.release() }
        }
    }

    fun playClippedAudition(attachment: MusicAttachment, forceRestart: Boolean = false) {
        val key = "${attachment.audioUrlOrUri}#${attachment.startMs}+${attachment.clipDurationMs}"
        if (!forceRestart && previewingKey == key) {
            previewPlayer.playWhenReady = false
            previewPlayer.pause()
            previewingKey = null
        } else {
            previewingKey = key
            previewPlayer.setMediaItem(
                OnlineMusicService.buildClippedMediaItem(
                    url = attachment.audioUrlOrUri,
                    startMs = attachment.startMs,
                    clipDurationMs = attachment.clipDurationMs
                )
            )
            previewPlayer.prepare()
            previewPlayer.playWhenReady = true
        }
    }

    fun toggleAudition(urlOrUri: String) {
        if (previewingKey == urlOrUri) {
            previewPlayer.playWhenReady = false
            previewPlayer.pause()
            previewingKey = null
        } else {
            previewingKey = urlOrUri
            previewPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(urlOrUri)))
            previewPlayer.prepare()
            previewPlayer.playWhenReady = true
        }
    }

    fun performSearch(term: String) {
        scope.launch {
            isLoading = true
            errorMessage = null
            OnlineMusicService.searchTracks(term).fold(
                onSuccess = { found ->
                    tracks = found
                    if (found.isEmpty()) {
                        errorMessage = "No matching tracks found. Try another keyword."
                    }
                },
                onFailure = { err ->
                    errorMessage = err.localizedMessage ?: "Unable to fetch online music"
                }
            )
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        performSearch(searchQuery)
    }

    // Zero-permission Android system document/audio picker (Play Policy compliant)
    val deviceAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val resolved = OnlineMusicService.resolveLocalAudioInfo(context, uri)
            localAttachment = resolved
            stagedMusic = resolved
            selectedTab = 1
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler { onDismiss() }

        TypingBubbleOverlayHost {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.84f)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        ambientColor = NeonViolet,
                        spotColor = NeonCyan
                    )
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFA12182D), Color(0xFC090D1A))
                        )
                    )
                    .border(
                        width = 1.25.dp,
                        brush = Brush.horizontalGradient(listOf(NeonCyan, NeonViolet, NeonMagenta)),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    )
                    .clickable(enabled = false) {}
                    .padding(18.dp)
                    .testTag("music_picker_sheet")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(NeonCyan, NeonMagenta))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Add Music",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = "Pick from online tracks or your device audio",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (currentMusic != null) {
                                IconButton(
                                    onClick = {
                                        onSelectMusic(null)
                                        onDismiss()
                                    },
                                    modifier = Modifier.testTag("remove_music_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove attached music",
                                        tint = NeonDanger
                                    )
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close music picker",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }

                    // Mode Toggle Pills: Online Search vs Device Gallery
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isOnline = selectedTab == 0
                        OutlinedButton(
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("music_tab_online"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (isOnline) NeonCyan else GlassBorderLight
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isOnline) NeonCyan.copy(alpha = 0.18f) else GlassSurface.copy(alpha = 0.5f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = if (isOnline) NeonCyan else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Online Music",
                                color = if (isOnline) NeonCyan else TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val isGallery = selectedTab == 1
                        OutlinedButton(
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("music_tab_gallery"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.2.dp,
                                if (isGallery) NeonMagenta else GlassBorderLight
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isGallery) NeonMagenta.copy(alpha = 0.18f) else GlassSurface.copy(alpha = 0.5f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (isGallery) NeonMagenta else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Device Audio",
                                color = if (isGallery) NeonMagenta else TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (selectedTab == 0) {
                        // Online Search Field
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search song, artist, mood...", color = TextSecondary) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = NeonCyan)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { performSearch(searchQuery) },
                                    modifier = Modifier.testTag("music_search_submit")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Search", tint = NeonMint)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { performSearch(searchQuery) }),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .typingLoveBubbleAnchor(searchQuery)
                                .testTag("music_search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = GlassBorderLight,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(TrendingMusicTags) { tag ->
                                val active = searchQuery.equals(tag, ignoreCase = true)
                                Surface(
                                    onClick = {
                                        searchQuery = tag
                                        performSearch(tag)
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) NeonViolet.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) NeonCyan else GlassBorderLight
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (active) Color.White else TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        if (isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = NeonCyan)
                            }
                        } else if (!errorMessage.isNullOrBlank() && tracks.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                items(tracks, key = { it.id }) { track ->
                                    val isPlaying = previewingKey?.startsWith(track.previewUrl) == true
                                    val isSelected = stagedMusic?.audioUrlOrUri == track.previewUrl
                                    Surface(
                                        onClick = {
                                            val attachment = track.toAttachment(
                                                startMs = if (isSelected) stagedMusic?.startMs ?: 0L else 0L,
                                                clipDurationMs = if (isSelected) stagedMusic?.clipDurationMs ?: 30_000L else 30_000L
                                            )
                                            stagedMusic = attachment
                                            playClippedAudition(attachment, forceRestart = true)
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSelected) NeonCyan.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.05f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) NeonCyan else Color.White.copy(alpha = 0.10f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (track.artworkUrl.isNotBlank()) {
                                                AsyncImage(
                                                    model = track.artworkUrl,
                                                    contentDescription = track.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(NeonViolet.copy(alpha = 0.28f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${track.artist} • ${track.durationLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            IconButton(
                                                onClick = { toggleAudition(track.previewUrl) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isPlaying) NeonMagenta.copy(alpha = 0.25f)
                                                        else Color.White.copy(alpha = 0.08f)
                                                    )
                                            ) {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause preview" else "Preview track",
                                                    tint = if (isPlaying) NeonMagenta else NeonCyan
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Device Audio Gallery Picker Tab (Zero-permission OpenDocument)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                onClick = { deviceAudioPicker.launch(arrayOf("audio/*")) },
                                shape = RoundedCornerShape(20.dp),
                                color = NeonMagenta.copy(alpha = 0.14f),
                                border = BorderStroke(
                                    1.3.dp,
                                    Brush.horizontalGradient(listOf(NeonMagenta, NeonCyan))
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 76.dp)
                                    .testTag("pick_device_audio_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(NeonMagenta.copy(alpha = 0.24f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AudioFile,
                                            contentDescription = null,
                                            tint = NeonMagenta
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Choose Audio from Device",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                        Text(
                                            text = "Select MP3, M4A, AAC or WAV from your phone storage",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            val picked = localAttachment
                            if (picked != null) {
                                Text(
                                    text = "Loaded: ${picked.title} (${picked.durationLabel.ifBlank { "audio" }})",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = NeonMint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "Tap above to browse MP3, M4A, AAC or WAV songs stored on your device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // Shared 15–30s Song Trimmer Card for both Online & Local songs
                    val activeTrim = stagedMusic
                    if (activeTrim != null) {
                        val trimKey = "${activeTrim.audioUrlOrUri}#${activeTrim.startMs}+${activeTrim.clipDurationMs}"
                        SongTrimmerCard(
                            track = activeTrim,
                            isPlaying = previewingKey == trimKey,
                            onTogglePreview = { playClippedAudition(activeTrim) },
                            onChangeClipDuration = { newDur ->
                                val (clampedStart, clampedClip) = OnlineMusicService.clampTrimWindow(
                                    startMs = activeTrim.startMs,
                                    clipDurationMs = newDur,
                                    rawDurationMs = activeTrim.rawDurationMs
                                )
                                val updated = activeTrim.copy(startMs = clampedStart, clipDurationMs = clampedClip)
                                stagedMusic = updated
                                if (updated.isLocalFile) localAttachment = updated
                                playClippedAudition(updated, forceRestart = true)
                            },
                            onChangeStartMs = { newStart ->
                                val (clampedStart, clampedClip) = OnlineMusicService.clampTrimWindow(
                                    startMs = newStart,
                                    clipDurationMs = activeTrim.clipDurationMs,
                                    rawDurationMs = activeTrim.rawDurationMs
                                )
                                val updated = activeTrim.copy(startMs = clampedStart, clipDurationMs = clampedClip)
                                stagedMusic = updated
                                if (updated.isLocalFile) localAttachment = updated
                            },
                            onConfirmAttach = {
                                onSelectMusic(activeTrim)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
        }
    }
}
