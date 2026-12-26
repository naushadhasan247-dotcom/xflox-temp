package com.arshfaris.xflox.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.arshfaris.xflox.data.MusicAttachment
import com.arshfaris.xflox.data.OnlineMusicService
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.TextSecondary
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animated spinning-artwork + pulsing-equalizer song sticker shown on Stories and Reels.
 */
@Composable
fun AnimatedMusicSticker(
    title: String,
    artist: String,
    artworkUrl: String = "",
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "musicStickerAnim")
    val spinDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "discSpin"
    )
    val eqPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xCC080D1B),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta))
        ),
        modifier = modifier.testTag("animated_music_sticker")
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .rotate(if (isPlaying) spinDeg else 0f)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(NeonMagenta, NeonCyan)))
                    .border(1.2.dp, Color.White.copy(alpha = 0.75f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (artworkUrl.isNotBlank()) {
                    AsyncImage(
                        model = artworkUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Music track",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = title.ifBlank { "Soundtrack" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live 3-bar animated equalizer
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(14.dp)
            ) {
                repeat(3) { idx ->
                    val frac = if (isPlaying) {
                        0.30f + 0.70f * abs(sin(eqPhase + idx * 1.15f))
                    } else 0.25f
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height((14f * frac).dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (idx == 1) NeonMagenta else NeonCyan)
                    )
                }
            }
        }
    }
}

/**
 * Clean 15–30 second song trimmer for both Online API tracks and local MP3 files.
 */
@Composable
fun SongTrimmerCard(
    track: MusicAttachment,
    isPlaying: Boolean,
    onTogglePreview: () -> Unit,
    onChangeClipDuration: (Long) -> Unit,
    onChangeStartMs: (Long) -> Unit,
    onConfirmAttach: () -> Unit
) {
    val safeRawMs = track.rawDurationMs.coerceAtLeast(15_000L)
    val (safeStart, safeClip) = OnlineMusicService.clampTrimWindow(
        startMs = track.startMs,
        clipDurationMs = track.clipDurationMs,
        rawDurationMs = safeRawMs
    )
    val maxStartMs = (safeRawMs - safeClip).coerceAtLeast(0L)
    val endMs = (safeStart + safeClip).coerceAtMost(safeRawMs)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xE610182E),
        border = BorderStroke(
            1.2.dp,
            Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.85f), NeonMagenta.copy(alpha = 0.85f)))
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("song_trimmer_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onTogglePreview,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) NeonMagenta.copy(alpha = 0.28f) else NeonCyan.copy(alpha = 0.22f))
                        .testTag("trimmer_preview_toggle")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause trimmed clip" else "Play trimmed clip",
                        tint = if (isPlaying) NeonMagenta else NeonCyan
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} • Clip ${OnlineMusicService.formatPreviewDuration(safeStart)}–${OnlineMusicService.formatPreviewDuration(endMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonMint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Clip duration chips: 15s / 20s / 30s
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15_000L, 20_000L, 30_000L).forEach { durMs ->
                    val available = durMs <= safeRawMs || durMs == 15_000L
                    val selected = safeClip == durMs.coerceAtMost(safeRawMs)
                    FilterChip(
                        selected = selected,
                        enabled = available,
                        onClick = { onChangeClipDuration(durMs) },
                        label = {
                            Text(
                                text = "${durMs / 1000L}s",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GlassSurface,
                            selectedContainerColor = NeonCyan.copy(alpha = 0.25f),
                            labelColor = TextSecondary,
                            selectedLabelColor = NeonCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("trim_duration_${durMs / 1000L}s")
                    )
                }
            }

            if (maxStartMs > 0L) {
                Slider(
                    value = safeStart.toFloat(),
                    onValueChange = { onChangeStartMs(it.toLong()) },
                    valueRange = 0f..maxStartMs.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = NeonCyan,
                        activeTrackColor = NeonMagenta,
                        inactiveTrackColor = GlassBorderLight
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("song_trim_start_slider")
                )
            } else {
                Text(
                    text = "Full ${safeClip / 1000L}s clip selected",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Button(
                onClick = onConfirmAttach,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("confirm_trimmed_song_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(XfloxPrimaryButtonGradient, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Use ${safeClip / 1000L}s Song Clip",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}
