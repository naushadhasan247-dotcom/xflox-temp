package com.arshfaris.xflox.ui.components

import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshfaris.xflox.security.LocalSmartPowerSaveActive
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta

enum class EdgeLightingMode {
    REELS_CONTINUOUS,
    INCOMING_CALL,
    NEW_MESSAGE_PULSE
}

/**
 * Sleek, smooth neon cyan & magenta front-screen edge lighting perimeter border.
 * Rotates only the gradient shader matrix (never the rectangle itself), keeping
 * the border cleanly hugged around rounded screen corners with zero jagged lightning.
 * Strictly non-interactive so all taps and swipe gestures pass through freely.
 */
@Composable
fun SmartEdgeLightingOverlay(
    active: Boolean,
    mode: EdgeLightingMode = EdgeLightingMode.REELS_CONTINUOUS,
    borderWidth: Dp = when (mode) {
        EdgeLightingMode.REELS_CONTINUOUS -> 3.0.dp
        EdgeLightingMode.INCOMING_CALL -> 4.2.dp
        EdgeLightingMode.NEW_MESSAGE_PULSE -> 3.6.dp
    },
    cornerRadius: Dp = 28.dp,
    colors: List<Color>? = null,
    beatReactive: Boolean = false,
    beatEnergy: Float = 0f,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = active,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(280)),
        modifier = modifier.fillMaxSize()
    ) {
        val isSmartPowerSave = LocalSmartPowerSaveActive.current
        val sweepDurationMs = when (mode) {
            EdgeLightingMode.REELS_CONTINUOUS -> 4400
            EdgeLightingMode.INCOMING_CALL -> 2100
            EdgeLightingMode.NEW_MESSAGE_PULSE -> 1600
        }
        val pulseDurationMs = when (mode) {
            EdgeLightingMode.REELS_CONTINUOUS -> 1800
            EdgeLightingMode.INCOMING_CALL -> 680
            EdgeLightingMode.NEW_MESSAGE_PULSE -> 560
        }

        val angle: Float
        val glowPulse: Float
        if (isSmartPowerSave) {
            angle = 35f
            glowPulse = 0.72f
        } else {
            val transition = rememberInfiniteTransition(label = "smartEdgeGlow")
            val animAngle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = sweepDurationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "smartEdgeSweepAngle"
            )
            val animPulse by transition.animateFloat(
                initialValue = if (mode == EdgeLightingMode.REELS_CONTINUOUS) 0.74f else 0.58f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = pulseDurationMs),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "smartEdgePulse"
            )
            angle = animAngle
            glowPulse = if (beatReactive) {
                (animPulse * 0.65f + beatEnergy.coerceIn(0f, 1f) * 0.55f).coerceIn(0.35f, 1.35f)
            } else {
                animPulse
            }
        }

        val effectiveBorderWidth = if (beatReactive && !isSmartPowerSave) {
            borderWidth + (beatEnergy.coerceIn(0f, 1f) * 2.8f).dp
        } else {
            borderWidth
        }

        val defaultColors = remember {
            listOf(
                NeonCyan,
                NeonCyan.copy(alpha = 0.92f),
                NeonMagenta,
                NeonMagenta.copy(alpha = 0.92f),
                NeonCyan
            )
        }

        NeonPerimeterBorderCanvas(
            colors = colors ?: defaultColors,
            angle = angle,
            glowPulse = glowPulse,
            borderWidth = effectiveBorderWidth,
            cornerRadius = cornerRadius,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Reusable perimeter-hugging neon sweep border driven by a rotated SweepGradient Matrix.
 */
@Composable
fun NeonPerimeterBorderCanvas(
    colors: List<Color>,
    angle: Float,
    glowPulse: Float,
    borderWidth: Dp = 3.5.dp,
    cornerRadius: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val intColors = remember(colors) { colors.map { it.toArgb() }.toIntArray() }
    val matrix = remember { Matrix() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || intColors.size < 2) return@Canvas

        val cx = w * 0.5f
        val cy = h * 0.5f
        val corePx = borderWidth.toPx()
        val midPx = corePx * 2.5f
        val outerPx = corePx * 5.2f
        val cornerPx = cornerRadius.toPx()

        val shader = SweepGradient(cx, cy, intColors, null)
        matrix.reset()
        matrix.setRotate(angle, cx, cy)
        shader.setLocalMatrix(matrix)
        val brush = ShaderBrush(shader)

        val inset = corePx * 0.5f
        val rectTopLeft = Offset(inset, inset)
        val rectSize = Size((w - corePx).coerceAtLeast(0f), (h - corePx).coerceAtLeast(0f))
        val corner = CornerRadius(cornerPx, cornerPx)

        // Wide soft ambient halo
        drawRoundRect(
            brush = brush,
            topLeft = rectTopLeft,
            size = rectSize,
            cornerRadius = corner,
            style = Stroke(width = outerPx),
            alpha = 0.16f * glowPulse
        )
        // Smooth mid neon bloom
        drawRoundRect(
            brush = brush,
            topLeft = rectTopLeft,
            size = rectSize,
            cornerRadius = corner,
            style = Stroke(width = midPx),
            alpha = 0.36f * glowPulse
        )
        // Crisp cyan/magenta perimeter edge
        drawRoundRect(
            brush = brush,
            topLeft = rectTopLeft,
            size = rectSize,
            cornerRadius = corner,
            style = Stroke(width = corePx),
            alpha = 0.92f
        )
    }
}
