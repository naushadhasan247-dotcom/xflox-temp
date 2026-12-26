package com.arshfaris.xflox.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshfaris.xflox.camera.GreenScreenMode
import com.arshfaris.xflox.camera.TwinCloneStage
import com.arshfaris.xflox.camera.TwinSplitLayout
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta

/**
 * Compact Twin Clone & AI Magic Green Screen controls displayed cleanly on the
 * right edge inside the CreateScreen viewfinder without affecting any other screen.
 */
@Composable
fun CameraProFxRail(
    twinActive: Boolean,
    greenScreenActive: Boolean,
    onToggleTwin: () -> Unit,
    onToggleGreenScreen: () -> Unit,
    onOpenBeatSync: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onToggleTwin,
            modifier = Modifier
                .size(48.dp)
                .testTag("camera_twin_clone_toggle"),
            shape = CircleShape,
            color = if (twinActive) NeonMagenta.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.58f),
            border = BorderStroke(
                1.dp,
                if (twinActive) Color.White else NeonCyan.copy(alpha = 0.65f)
            )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewWeek,
                    contentDescription = "Twin Clone Split Mode",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Twin",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onToggleGreenScreen,
            modifier = Modifier
                .size(48.dp)
                .testTag("camera_green_screen_toggle"),
            shape = CircleShape,
            color = if (greenScreenActive) Color(0xFF00C853).copy(alpha = 0.88f) else Color.Black.copy(alpha = 0.58f),
            border = BorderStroke(
                1.dp,
                if (greenScreenActive) Color.White else Color(0xFF00F5A0).copy(alpha = 0.7f)
            )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = "AI Magic Green Screen",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "AI BG",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onOpenBeatSync,
            modifier = Modifier
                .size(48.dp)
                .testTag("camera_beat_sync_toggle"),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.58f),
            border = BorderStroke(
                1.dp,
                NeonMagenta.copy(alpha = 0.72f)
            )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = "Auto Beat-Sync Mini Video Maker",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Beat",
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Renders the live Twin / Clone split divider guide and transparent freeze-frame
 * preview of Part 1 so the user can align their double-role pose seamlessly.
 */
@Composable
fun TwinCloneViewfinderOverlay(
    stage: TwinCloneStage,
    layout: TwinSplitLayout,
    part1FreezeBitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    if (stage == TwinCloneStage.OFF) return

    Box(modifier = modifier.fillMaxSize()) {
        when (layout) {
            TwinSplitLayout.SIDE_BY_SIDE -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Half 1: frozen preview (when Part 1 is recorded) or active recording border
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (stage == TwinCloneStage.READY_PART_1 || stage == TwinCloneStage.RECORDING_PART_1) {
                                    Modifier.border(2.dp, NeonCyan.copy(alpha = 0.85f))
                                } else Modifier
                            )
                    ) {
                        if (part1FreezeBitmap != null && !part1FreezeBitmap.isRecycled) {
                            Image(
                                bitmap = part1FreezeBitmap.asImageBitmap(),
                                contentDescription = "Frozen first twin preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.68f)
                            )
                        }
                    }
                    // Glowing split line
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .background(Color.White.copy(alpha = 0.85f))
                            .size(width = 2.dp, height = 0.dp)
                    )
                    // Half 2: live second-role recording border
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (stage == TwinCloneStage.READY_PART_2 || stage == TwinCloneStage.RECORDING_PART_2) {
                                    Modifier.border(2.dp, NeonMagenta.copy(alpha = 0.90f))
                                } else {
                                    Modifier.background(Color.Black.copy(alpha = 0.30f))
                                }
                            )
                    )
                }
            }
            TwinSplitLayout.TOP_BOTTOM -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(
                                if (stage == TwinCloneStage.READY_PART_1 || stage == TwinCloneStage.RECORDING_PART_1) {
                                    Modifier.border(2.dp, NeonCyan.copy(alpha = 0.85f))
                                } else Modifier
                            )
                    ) {
                        if (part1FreezeBitmap != null && !part1FreezeBitmap.isRecycled) {
                            Image(
                                bitmap = part1FreezeBitmap.asImageBitmap(),
                                contentDescription = "Frozen first twin preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.68f)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.85f))
                            .size(width = 0.dp, height = 2.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(
                                if (stage == TwinCloneStage.READY_PART_2 || stage == TwinCloneStage.RECORDING_PART_2) {
                                    Modifier.border(2.dp, NeonMagenta.copy(alpha = 0.90f))
                                } else {
                                    Modifier.background(Color.Black.copy(alpha = 0.30f))
                                }
                            )
                    )
                }
            }
        }

        if (stage == TwinCloneStage.COMPOSITING) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = NeonCyan,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Stitching Twin Clone...",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun TwinCloneControlsBar(
    stage: TwinCloneStage,
    layout: TwinSplitLayout,
    onSelectLayout: (TwinSplitLayout) -> Unit,
    onResetPart1: () -> Unit,
    onCloseTwin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("twin_clone_controls_bar"),
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val stepText = when (stage) {
                TwinCloneStage.READY_PART_1 -> "1/2 Ready"
                TwinCloneStage.RECORDING_PART_1 -> "1/2 REC"
                TwinCloneStage.READY_PART_2 -> "2/2 Ready"
                TwinCloneStage.RECORDING_PART_2 -> "2/2 REC"
                TwinCloneStage.COMPOSITING -> "Merging..."
                else -> "Twin"
            }
            Text(
                text = stepText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (stage == TwinCloneStage.READY_PART_2 || stage == TwinCloneStage.RECORDING_PART_2) NeonMagenta else NeonCyan,
                modifier = Modifier.padding(start = 6.dp)
            )

            Surface(
                onClick = {
                    val next = if (layout == TwinSplitLayout.SIDE_BY_SIDE) TwinSplitLayout.TOP_BOTTOM else TwinSplitLayout.SIDE_BY_SIDE
                    onSelectLayout(next)
                },
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.heightIn(min = 32.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (layout == TwinSplitLayout.SIDE_BY_SIDE) Icons.Rounded.ViewWeek else Icons.Rounded.ViewStream,
                        contentDescription = "Switch split layout",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (layout == TwinSplitLayout.SIDE_BY_SIDE) "L | R" else "T / B",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }

            if (stage == TwinCloneStage.READY_PART_2) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retake Part 1",
                    tint = Color.White,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onResetPart1() }
                        .padding(4.dp)
                )
            }

            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Exit Twin Clone",
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onCloseTwin() }
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun GreenScreenPickerRow(
    selectedMode: GreenScreenMode,
    onSelectMode: (GreenScreenMode) -> Unit,
    onPickCustomPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("green_screen_picker_row"),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(GreenScreenMode.entries) { mode ->
            val selected = selectedMode == mode
            val accent = when (mode) {
                GreenScreenMode.OFF -> Color.White.copy(alpha = 0.55f)
                GreenScreenMode.BLUR -> NeonCyan
                GreenScreenMode.DUBAI_BURJ -> Color(0xFFF59E0B)
                GreenScreenMode.LUSH_GARDEN -> Color(0xFF22C55E)
                GreenScreenMode.STUDIO_NEON -> NeonMagenta
                GreenScreenMode.STUDIO_SUNSET -> Color(0xFFFF9844)
                GreenScreenMode.TRAVEL_BEACH -> Color(0xFF00D4B9)
                GreenScreenMode.TRAVEL_CITY -> Color(0xFF7B88FF)
                GreenScreenMode.CUSTOM_PHOTO -> Color(0xFF00F5A0)
            }
            Surface(
                onClick = {
                    if (mode == GreenScreenMode.CUSTOM_PHOTO) {
                        onPickCustomPhoto()
                    } else {
                        onSelectMode(mode)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("greenscreen_mode_${mode.name.lowercase()}"),
                shape = RoundedCornerShape(999.dp),
                color = if (selected) accent.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.62f),
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) accent else Color.White.copy(alpha = 0.28f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (mode == GreenScreenMode.BLUR) {
                        Icon(Icons.Rounded.BlurOn, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    } else if (mode == GreenScreenMode.CUSTOM_PHOTO) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
