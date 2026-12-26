package com.arshfaris.xflox.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonViolet
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class LoveBubbleKind(val glyph: String) {
    RED_HEART("❤️"),
    SPARKLE_HEART("💖"),
    ROSE("🌹"),
    TWO_HEARTS("💕"),
    GROWING_HEART("💗"),
    SPARKLES("✨"),
    TULIP("🌷")
}

data class TypingBubbleParticle(
    val id: Long,
    val kind: LoveBubbleKind,
    val startX: Float,
    val startY: Float,
    val radiusDp: Float,
    val riseSpeedDpPerSec: Float,
    val driftSpeedDpPerSec: Float,
    val wobbleAmpDp: Float,
    val wobblePhase: Float,
    val createdAtMs: Long,
    val lifeMs: Long,
    val rimVariant: Int
)

/**
 * Pure Kotlin math & lifecycle engine for glowing glass love/heart/rose typing bubbles.
 */
object TypingBubbleEngine {
    const val MAX_ACTIVE_PARTICLES = 48
    private var nextId = 1L

    fun spawnBurst(
        anchorX: Float,
        anchorY: Float,
        count: Int = 2,
        nowMs: Long,
        random: Random = Random.Default
    ): List<TypingBubbleParticle> {
        val kinds = LoveBubbleKind.entries
        val safeCount = count.coerceIn(1, 5)
        return List(safeCount) { idx ->
            val kind = kinds[random.nextInt(kinds.size)]
            val xSpread = (random.nextFloat() - 0.5f) * 86f
            TypingBubbleParticle(
                id = nextId++,
                kind = kind,
                startX = anchorX + xSpread,
                startY = anchorY - random.nextFloat() * 14f,
                radiusDp = 13f + random.nextFloat() * 8f,
                riseSpeedDpPerSec = 58f + random.nextFloat() * 44f + (idx * 6f),
                driftSpeedDpPerSec = (random.nextFloat() - 0.5f) * 26f,
                wobbleAmpDp = 6f + random.nextFloat() * 9f,
                wobblePhase = random.nextFloat() * (2f * PI.toFloat()),
                createdAtMs = nowMs,
                lifeMs = 1200L + random.nextLong(480L),
                rimVariant = random.nextInt(3)
            )
        }
    }

    fun progressAt(particle: TypingBubbleParticle, nowMs: Long): Float {
        if (particle.lifeMs <= 0L) return 1f
        return ((nowMs - particle.createdAtMs).toFloat() / particle.lifeMs.toFloat()).coerceIn(0f, 1f)
    }

    fun isAlive(particle: TypingBubbleParticle, nowMs: Long): Boolean {
        return (nowMs - particle.createdAtMs) < particle.lifeMs
    }

    fun alphaAt(progress: Float): Float {
        return when {
            progress < 0.14f -> (progress / 0.14f).coerceIn(0f, 1f)
            progress > 0.65f -> (1f - ((progress - 0.65f) / 0.35f)).coerceIn(0f, 1f)
            else -> 1f
        }
    }

    fun scaleAt(progress: Float): Float {
        return when {
            progress < 0.16f -> 0.55f + (progress / 0.16f) * 0.50f
            progress < 0.35f -> 1.05f - ((progress - 0.16f) / 0.19f) * 0.05f
            else -> 1f + ((progress - 0.35f) * 0.16f)
        }
    }

    fun positionAt(particle: TypingBubbleParticle, nowMs: Long, density: Float): Offset {
        val elapsedSec = ((nowMs - particle.createdAtMs).coerceAtLeast(0L)).toFloat() / 1000f
        val wobblePx = sin((elapsedSec * 4.2f) + particle.wobblePhase) * particle.wobbleAmpDp * density
        val x = particle.startX + (particle.driftSpeedDpPerSec * density * elapsedSec) + wobblePx
        val y = particle.startY - (particle.riseSpeedDpPerSec * density * elapsedSec)
        return Offset(x, y)
    }
}

class TypingBubbleController {
    val particles = mutableStateListOf<TypingBubbleParticle>()
    var hostOriginInRoot by mutableStateOf(Offset.Zero)
    var lastBurstMs by mutableLongStateOf(0L)

    fun burstAt(rootX: Float, rootY: Float, charDelta: Int = 1) {
        val localX = rootX - hostOriginInRoot.x
        val localY = rootY - hostOriginInRoot.y
        val now = System.currentTimeMillis()
        lastBurstMs = now
        val burstCount = if (charDelta > 2) 3 else 2
        val spawned = TypingBubbleEngine.spawnBurst(
            anchorX = localX,
            anchorY = localY,
            count = burstCount,
            nowMs = now
        )
        particles.addAll(spawned)
        if (particles.size > TypingBubbleEngine.MAX_ACTIVE_PARTICLES) {
            val trimCount = particles.size - TypingBubbleEngine.MAX_ACTIVE_PARTICLES
            repeat(trimCount) {
                if (particles.isNotEmpty()) particles.removeAt(0)
            }
        }
    }

    fun pruneExpired(nowMs: Long) {
        var i = particles.lastIndex
        while (i >= 0) {
            if (!TypingBubbleEngine.isAlive(particles[i], nowMs)) {
                particles.removeAt(i)
            }
            i--
        }
    }
}

val LocalTypingBubbleController = compositionLocalOf<TypingBubbleController?> { null }

/**
 * Clean pass-through host (aquatic waves, fish, and bubbles removed for crisp obsidian cyberpunk UI).
 */
@Composable
fun TypingBubbleOverlayHost(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val controller = remember { TypingBubbleController() }
    CompositionLocalProvider(LocalTypingBubbleController provides controller) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    controller.hostOriginInRoot = coords.positionInRoot()
                }
        ) {
            content()
        }
    }
}

/**
 * Preserved modifier hook for text field instrumentation (clean no-op without bubble/aquatic overlays).
 */
fun Modifier.typingLoveBubbleAnchor(
    text: String,
    biasRight: Float = 0.68f
): Modifier = this
