package com.arshfaris.xflox.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.arshfaris.xflox.ui.theme.NeonMagenta
import com.arshfaris.xflox.ui.theme.NeonOrange
import com.arshfaris.xflox.ui.theme.NeonViolet

/**
 * Symmetrical cubic-Bezier heart path with generous lobe proportions
 * and safe edge margin so neon stroke and glow never clip.
 */
fun buildHeartPath(width: Float, height: Float): Path {
    return Path().apply {
        val topNotchY = height * 0.25f
        val bottomTipY = height * 0.93f
        moveTo(width * 0.50f, topNotchY)
        cubicTo(
            width * 0.45f, height * 0.08f,
            width * 0.14f, height * 0.05f,
            width * 0.08f, height * 0.30f
        )
        cubicTo(
            width * 0.03f, height * 0.51f,
            width * 0.24f, height * 0.72f,
            width * 0.50f, bottomTipY
        )
        cubicTo(
            width * 0.76f, height * 0.72f,
            width * 0.97f, height * 0.51f,
            width * 0.92f, height * 0.30f
        )
        cubicTo(
            width * 0.86f, height * 0.05f,
            width * 0.55f, height * 0.08f,
            width * 0.50f, topNotchY
        )
        close()
    }
}

val XfloxHeartShape: Shape = GenericShape { size, _ ->
    addPath(buildHeartPath(size.width, size.height))
}

/**
 * Glowing frosted-glass neon heart ("dil") story frame with outer bloom,
 * obsidian cosmic interior, and glossy gradient heart rim.
 */
@Composable
fun NeonHeartStoryFrame(
    ringColors: List<Color>,
    widthDp: Dp = 66.dp,
    heightDp: Dp = 60.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val first = ringColors.firstOrNull() ?: NeonMagenta
    val last = ringColors.lastOrNull() ?: Color(0xFF00F2FF)

    Box(
        modifier = modifier.size(width = widthDp, height = heightDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val heartPath = buildHeartPath(size.width, size.height)

            // Soft outer neon aura following heart silhouette (GPU-accelerated)
            val auraBrush = Brush.linearGradient(
                0.0f to first,
                1.0f to last,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
            drawPath(
                path = heartPath,
                brush = auraBrush,
                style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                alpha = 0.22f
            )
            drawPath(
                path = heartPath,
                brush = auraBrush,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                alpha = 0.42f
            )

            // Deep cosmic frosted glass heart interior
            drawPath(
                path = heartPath,
                brush = Brush.radialGradient(
                    0.0f to first.copy(alpha = 0.28f),
                    0.55f to last.copy(alpha = 0.14f),
                    0.86f to Color(0xDC0A1124),
                    1.0f to Color(0xF5050A14),
                    center = Offset(size.width * 0.36f, size.height * 0.34f),
                    radius = size.maxDimension * 0.95f
                )
            )

            // Specular highlight arc across upper-left heart lobe
            val lobeHighlight = Path().apply {
                moveTo(size.width * 0.16f, size.height * 0.33f)
                cubicTo(
                    size.width * 0.16f, size.height * 0.18f,
                    size.width * 0.30f, size.height * 0.13f,
                    size.width * 0.39f, size.height * 0.18f
                )
            }
            drawPath(
                path = lobeHighlight,
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.55f), Color.Transparent)
                ),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Crisp luminous multi-stop heart rim
            drawPath(
                path = heartPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.85f), first, last),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                style = Stroke(
                    width = 2.25.dp.toPx(),
                    join = StrokeJoin.Round,
                    cap = StrokeCap.Round
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .clip(XfloxHeartShape),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Heart-clipped user avatar for story cards (no inner circle ring clashing with heart frame).
 */
@Composable
fun HeartUserAvatar(
    photoUrl: String,
    displayName: String,
    modifier: Modifier = Modifier
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "X"
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(XfloxHeartShape)
            .background(
                Brush.linearGradient(listOf(NeonOrange, NeonMagenta, NeonViolet))
            ),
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
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}
