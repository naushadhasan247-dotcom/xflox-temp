package com.arshfaris.xflox.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import android.os.Build
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import com.arshfaris.xflox.model.FollowStatus
import com.arshfaris.xflox.ui.theme.CosmicBgBottom
import com.arshfaris.xflox.ui.theme.CosmicBgMid
import com.arshfaris.xflox.ui.theme.CosmicBgTop
import com.arshfaris.xflox.ui.theme.GlassBorderAccent
import com.arshfaris.xflox.ui.theme.GlassBorderLight
import com.arshfaris.xflox.ui.theme.GlassSurface
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.LocalXfloxThemePalette
import com.arshfaris.xflox.ui.theme.LocalXfloxWallpaperState
import com.arshfaris.xflox.ui.theme.NeonMint
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet
import com.arshfaris.xflox.ui.theme.TextPrimary
import com.arshfaris.xflox.ui.theme.XfloxHeroGradient
import com.arshfaris.xflox.ui.theme.XfloxPrimaryButtonGradient
import java.io.File

@Composable
fun CosmicBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalXfloxThemePalette.current
    val wallpaper = LocalXfloxWallpaperState.current
    val isSmartPowerSave = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
    val wallpaperFile = androidx.compose.runtime.remember(wallpaper.path) {
        wallpaper.path.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom)
                )
            )
            .drawBehind {
                if (!isSmartPowerSave && wallpaperFile == null && palette != com.arshfaris.xflox.ui.theme.XfloxAppTheme.AMOLED_BLACK) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.primaryAccent.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.14f, size.height * 0.16f),
                            radius = size.width * 0.72f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.secondaryAccent.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.28f),
                            radius = size.width * 0.68f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.tertiaryAccent.copy(alpha = 0.11f), Color.Transparent),
                            center = Offset(size.width * 0.50f, size.height * 0.90f),
                            radius = size.width * 0.78f
                        )
                    )
                }
            }
    ) {
        if (wallpaperFile != null) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wallpaper.blurDp > 0.5f) {
                Modifier.blur(wallpaper.blurDp.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = wallpaperFile,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(blurModifier)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = wallpaper.dimAlpha))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.bgTop.copy(alpha = 0.35f),
                                Color.Transparent,
                                palette.bgBottom.copy(alpha = 0.50f)
                            )
                        )
                    )
            )
        }
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    borderBrush: Brush = Brush.linearGradient(
        listOf(
            NeonCyan.copy(alpha = 0.58f),
            NeonViolet.copy(alpha = 0.36f),
            NeonMagenta.copy(alpha = 0.56f)
        )
    ),
    content: @Composable BoxScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = cardShape,
                ambientColor = NeonCyan.copy(alpha = 0.28f),
                spotColor = NeonMagenta.copy(alpha = 0.28f)
            )
            .border(width = 1.15.dp, brush = borderBrush, shape = cardShape),
        shape = cardShape,
        color = Color(0xCC0A0F1D),
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.055f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.16f)
                    )
                )
            ),
            content = content
        )
    }
}

@Composable
fun CyberFloating3DOrbButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 44.dp,
    ringStart: Color = NeonCyan,
    ringEnd: Color = NeonMagenta,
    fillTint: Color = Color(0xEE0D1323),
    isActive: Boolean = false,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .size(maxOf(orbSize, 48.dp)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(orbSize)
                .shadow(
                    elevation = if (isActive) 16.dp else 10.dp,
                    shape = CircleShape,
                    ambientColor = ringStart,
                    spotColor = ringEnd
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (isActive) {
                            listOf(
                                ringStart.copy(alpha = 0.34f),
                                fillTint,
                                ringEnd.copy(alpha = 0.28f)
                            )
                        } else {
                            listOf(
                                Color(0xF01C253D),
                                fillTint,
                                Color(0xF5070B14)
                            )
                        }
                    )
                )
                .border(
                    width = if (isActive) 1.65.dp else 1.3.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(ringStart, Color.White.copy(alpha = 0.65f), ringEnd)
                    ),
                    shape = CircleShape
                )
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                        .size(width = orbSize * 0.56f, height = orbSize * 0.24f)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)
                            )
                        )
                )
                content()
            }
        }
    }
}

@Composable
fun GradientHeaderTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall.copy(
            brush = XfloxHeroGradient
        ),
        modifier = modifier
    )
}

@Composable
fun UserAvatar(
    photoUrl: String,
    displayName: String,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "X"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(NeonCyan, NeonViolet, NeonMagenta))
            )
            .border(1.5.dp, Color.White.copy(alpha = 0.30f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (photoUrl.isNotBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initialStyle = if (size >= 96.dp) {
                MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            } else if (size >= 64.dp) {
                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            }
            Text(
                text = initial,
                style = initialStyle,
                color = Color.White
            )
        }
    }
}

@Composable
fun FollowActionButton(
    status: FollowStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "follow_action_button"
) {
    when (status) {
        FollowStatus.NONE, FollowStatus.FOLLOW_BACK -> {
            val label = if (status == FollowStatus.FOLLOW_BACK) "Follow Back" else "Follow"
            Button(
                onClick = onClick,
                modifier = modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp)
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .background(XfloxPrimaryButtonGradient, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        FollowStatus.FOLLOWING -> {
            Button(
                onClick = onClick,
                modifier = modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.08f),
                    contentColor = TextPrimary
                ),
                border = BorderStroke(1.dp, GlassBorderLight),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(text = "Following", style = MaterialTheme.typography.labelLarge)
            }
        }

        FollowStatus.MUTUAL -> {
            Button(
                onClick = onClick,
                modifier = modifier
                    .heightIn(min = 48.dp)
                    .testTag(testTag),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonMint.copy(alpha = 0.14f),
                    contentColor = NeonCyan
                ),
                border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(text = "Mutual", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun CyberGlassPillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    accentStart: Color = Color(0xFF00F0FF),
    accentEnd: Color = Color(0xFFFFD60A),
    testTag: String? = null
) {
    val haptics = LocalHapticFeedback.current
    val thumbProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cyberToggleThumb"
    )
    val clampedProgress = thumbProgress.coerceIn(0f, 1f)

    // Sleek dark metallic track when OFF -> glowing cyan/gold gradient track when ON
    val offTrackLeft = Color(0xFF1E2433)
    val offTrackMid = Color(0xFF161B27)
    val offTrackRight = Color(0xFF0F131E)
    val onTrackMid = lerp(accentStart, accentEnd, 0.52f)

    val trackBrush = Brush.horizontalGradient(
        colors = listOf(
            lerp(offTrackLeft, accentStart, clampedProgress),
            lerp(offTrackMid, onTrackMid, clampedProgress),
            lerp(offTrackRight, accentEnd, clampedProgress)
        )
    )

    val borderColor = lerp(
        Color(0xFF64748B).copy(alpha = 0.55f),
        accentEnd.copy(alpha = 0.80f),
        clampedProgress
    )

    val thumbTopColor = lerp(Color(0xFFEFF3F8), Color(0xFFFFFFFF), clampedProgress)
    val thumbBottomColor = lerp(Color(0xFFB3C0D1), Color(0xFFFFF8DC), clampedProgress)
    val thumbRimColor = lerp(
        Color.White.copy(alpha = 0.55f),
        accentEnd.copy(alpha = 0.90f),
        clampedProgress
    )

    val density = LocalDensity.current
    // Track 56.dp wide, 3.dp horizontal padding each side, 26.dp thumb -> 24.dp exact travel
    val thumbTravelPx = with(density) { 24.dp.toPx() }
    val pillShape = RoundedCornerShape(999.dp)

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { next ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(next)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 32.dp)
                .then(
                    if (clampedProgress > 0.05f) {
                        Modifier.shadow(
                            elevation = (10f * clampedProgress).dp,
                            shape = pillShape,
                            ambientColor = accentStart.copy(alpha = 0.55f * clampedProgress),
                            spotColor = accentEnd.copy(alpha = 0.55f * clampedProgress)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(pillShape)
                .background(trackBrush)
                .border(
                    width = 1.dp,
                    color = borderColor,
                    shape = pillShape
                )
                .drawBehind {
                    // Subtle top specular sheen for authentic glass-pill depth
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.55f
                        )
                    )
                }
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (clampedProgress * thumbTravelPx).roundToInt(),
                            y = 0
                        )
                    }
                    .size(26.dp)
                    .shadow(
                        elevation = if (checked) 5.dp else 3.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(thumbTopColor, thumbBottomColor)
                        )
                    )
                    .border(
                        width = 0.8.dp,
                        color = thumbRimColor,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
fun GlowingVipTickBadge(
    modifier: Modifier = Modifier,
    size: Dp = 17.dp
) {
    val infinite = rememberInfiniteTransition(label = "vipTickGlow")
    val pulse by infinite.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vipPulse"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vipAlpha"
    )
    Box(
        modifier = modifier
            .size(size + 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(pulse)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFE66D).copy(alpha = glowAlpha),
                            Color(0xFFFFB703).copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )
        Icon(
            imageVector = Icons.Rounded.Verified,
            contentDescription = "VIP Yellow Tick",
            tint = Color(0xFFFFD60A),
            modifier = Modifier.size(size)
        )
    }
}


