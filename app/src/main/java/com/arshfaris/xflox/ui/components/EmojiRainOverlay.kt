package com.arshfaris.xflox.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class EmojiRainBurst(
    val id: Long,
    val emojis: List<String> = DEFAULT_REACTION_EMOJIS
)

val DEFAULT_REACTION_EMOJIS = listOf("🔥", "❤️", "😂")
val REACTION_PICKER_EMOJIS = listOf("🔥", "❤️", "😂", "😍", "👏")

private data class EmojiRainParticle(
    val emoji: String,
    val startXFraction: Float,
    val driftAmplitudePx: Float,
    val driftFrequency: Float,
    val phaseOffset: Float,
    val delayFraction: Float,
    val durationFraction: Float,
    val baseRotationDeg: Float,
    val rotationSpeedDeg: Float,
    val fontSizeSp: Float
)

object EmojiRainConfig {
    const val LOW_RAM_PARTICLE_COUNT = 18
    const val STANDARD_PARTICLE_COUNT = 28

    fun particleCount(isLowRamDevice: Boolean): Int {
        return if (isLowRamDevice) LOW_RAM_PARTICLE_COUNT else STANDARD_PARTICLE_COUNT
    }
}

/**
 * Lightweight, zero-per-frame-allocation Emoji Rain animation triggered on long-pressing Like.
 * Pre-generates particle parameters once per [burst.id] and drives positions strictly inside
 * `graphicsLayer` so playback stays locked at 60fps even on low-RAM Android phones.
 */
@Composable
fun EmojiRainOverlay(
    burst: EmojiRainBurst?,
    isLowRamDevice: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (burst == null) return

    val progress = remember(burst.id) { Animatable(0f) }
    val count = EmojiRainConfig.particleCount(isLowRamDevice)
    val emojis = burst.emojis.ifEmpty { DEFAULT_REACTION_EMOJIS }

    val particles = remember(burst.id, count) {
        val rng = Random(burst.id)
        List(count) { idx ->
            EmojiRainParticle(
                emoji = emojis[idx % emojis.size],
                startXFraction = 0.08f + rng.nextFloat() * 0.84f,
                driftAmplitudePx = (18f + rng.nextFloat() * 34f) * if (rng.nextBoolean()) 1f else -1f,
                driftFrequency = 1.4f + rng.nextFloat() * 1.4f,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
                delayFraction = rng.nextFloat() * 0.34f,
                durationFraction = 0.56f + rng.nextFloat() * 0.22f,
                baseRotationDeg = (rng.nextFloat() - 0.5f) * 24f,
                rotationSpeedDeg = (rng.nextFloat() - 0.5f) * 48f,
                fontSizeSp = 24f + rng.nextFloat() * 14f
            )
        }
    }

    LaunchedEffect(burst.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2100, easing = LinearOutSlowInEasing)
        )
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("emoji_rain_overlay")
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        particles.forEach { p ->
            Box(
                modifier = Modifier.graphicsLayer {
                    val raw = (progress.value - p.delayFraction) / p.durationFraction
                    if (raw <= 0f || raw >= 1f) {
                        alpha = 0f
                    } else {
                        val y = heightPx * (0.94f - raw * 1.04f)
                        val x = widthPx * p.startXFraction +
                            sin(raw * p.driftFrequency * (2f * PI.toFloat()) + p.phaseOffset) * p.driftAmplitudePx
                        translationX = x
                        translationY = y
                        rotationZ = p.baseRotationDeg + raw * p.rotationSpeedDeg
                        val popScale = if (raw < 0.14f) 0.5f + (raw / 0.14f) * 0.65f else 1.15f - raw * 0.28f
                        scaleX = popScale
                        scaleY = popScale
                        alpha = when {
                            raw < 0.10f -> raw / 0.10f
                            raw > 0.72f -> (1f - raw) / 0.28f
                            else -> 1f
                        }.coerceIn(0f, 1f)
                    }
                }
            ) {
                Text(
                    text = p.emoji,
                    fontSize = p.fontSizeSp.sp
                )
            }
        }
    }
}

/**
 * Compact frosted obsidian reaction pill shown alongside the Like button after a long-press,
 * letting viewers fire a fresh burst of any reaction emoji.
 */
@Composable
fun ReactionPickerStrip(
    onPickEmoji: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("reel_reaction_picker_strip"),
        shape = RoundedCornerShape(999.dp),
        color = Color.Black.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            REACTION_PICKER_EMOJIS.forEach { emoji ->
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Send $emoji reaction" }
                        .clickable { onPickEmoji(emoji) }
                        .testTag("reaction_pick_$emoji"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.08f)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}
