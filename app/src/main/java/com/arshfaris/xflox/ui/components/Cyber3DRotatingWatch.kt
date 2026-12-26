package com.arshfaris.xflox.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshfaris.xflox.security.LocalSmartPowerSaveActive
import com.arshfaris.xflox.ui.theme.JetBrainsMonoFamily
import com.arshfaris.xflox.ui.theme.NeonCyan
import com.arshfaris.xflox.ui.theme.NeonMagenta
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Luxury 3D rotating chronograph watch with real-time system clock hands,
 * rotating skeleton tourbillon gear ring, metallic sapphire bezel, diamond
 * indices, glass specular sweep, and compact live digital readout.
 */
@Composable
fun Cyber3DRotatingWatch(
    modifier: Modifier = Modifier,
    diameter: Dp = 74.dp,
    showDigitalTime: Boolean = true
) {
    val isSmartPowerSave = LocalSmartPowerSaveActive.current
    val density = LocalDensity.current.density

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val delayToNextSec = (1_000L - (nowMillis % 1_000L)).coerceIn(200L, 1_000L)
            delay(delayToNextSec)
        }
    }

    val calendar = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
    val hour12 = calendar.get(Calendar.HOUR)
    val minute = calendar.get(Calendar.MINUTE)
    val second = calendar.get(Calendar.SECOND)
    val digitalLabel = remember(hour24, minute, second) {
        String.format(Locale.US, "%02d:%02d:%02d", hour24, minute, second)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "cyber_3d_watch")
    val spinDegRaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "watchSpinY"
    )
    val tiltXRaw by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "watchTiltX"
    )
    val gearSpinRaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "watchGearSpin"
    )
    val sheenRaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "watchSheen"
    )

    val spinDeg = if (isSmartPowerSave) 0f else spinDegRaw
    val tiltX = if (isSmartPowerSave) 0f else tiltXRaw
    val gearSpin = if (isSmartPowerSave) 0f else gearSpinRaw
    val sheen = if (isSmartPowerSave) 0.35f else sheenRaw

    // Edge-on thickness hint when rotating past 90° / 270°
    val cosYaw = cos(spinDeg * PI / 180.0).toFloat()
    val edgeVisibility = (1f - abs(cosYaw)).coerceIn(0f, 1f)
    val isBackFace = cosYaw < 0f

    val hourAngle = (hour12 + minute / 60f) * 30f
    val minuteAngle = (minute + second / 60f) * 6f
    val secondAngle = second * 6f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(diameter)
        ) {
            // Soft outer neon sapphire ambient halo (stays facing viewer)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * 0.56f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to NeonCyan.copy(alpha = 0.24f),
                        0.55f to Color(0xFF6B4BFF).copy(alpha = 0.14f),
                        1.0f to Color.Transparent,
                        radius = r
                    ),
                    radius = r
                )
            }

            // 3D case side-edge rim extrusion visible during rotation
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        cameraDistance = 12f * density
                        rotationX = tiltX
                    }
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = size.minDimension * 0.42f
                val rimThickness = (6.dp.toPx() * edgeVisibility).coerceAtLeast(1.dp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF9EB4CE),
                            Color(0xFFEAF4FF),
                            NeonCyan.copy(alpha = 0.85f),
                            Color(0xFF28344D),
                            Color(0xFF8AA4C4)
                        )
                    ),
                    topLeft = Offset(cx - rimThickness / 2f, cy - radius),
                    size = Size(rimThickness, radius * 2f),
                    cornerRadius = CornerRadius(rimThickness / 2f, rimThickness / 2f)
                )
            }

            // Rotating 3D Watch Dial Body
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        cameraDistance = 12f * density
                        rotationY = spinDeg
                        rotationX = tiltX
                    }
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val center = Offset(cx, cy)
                val outerR = size.minDimension * 0.42f
                val dialR = outerR * 0.82f

                // Top & Bottom metallic strap lugs for authentic luxury watch silhouette
                val lugW = outerR * 0.19f
                val lugH = outerR * 0.28f
                val lugBrush = Brush.verticalGradient(
                    listOf(Color(0xFFD8E6F8), Color(0xFF475B7C), Color(0xFF1A253A))
                )
                for (dx in listOf(-outerR * 0.50f, outerR * 0.50f - lugW)) {
                    drawRoundRect(
                        brush = lugBrush,
                        topLeft = Offset(cx + dx, cy - outerR - lugH * 0.58f),
                        size = Size(lugW, lugH),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    drawRoundRect(
                        brush = lugBrush,
                        topLeft = Offset(cx + dx, cy + outerR - lugH * 0.42f),
                        size = Size(lugW, lugH),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }

                // Right-side 3D metallic winding crown
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFFFFF), NeonCyan, Color(0xFF3E4F70))
                    ),
                    topLeft = Offset(cx + outerR - 1.dp.toPx(), cy - 4.5.dp.toPx()),
                    size = Size(6.dp.toPx(), 9.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )

                // Outer brushed-chrome & sapphire bezel ring
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFFEAF4FF),
                            Color(0xFF38507A),
                            NeonCyan,
                            Color(0xFF7B4BFF),
                            Color(0xFFFFFFFF),
                            Color(0xFF283A5A),
                            Color(0xFFEAF4FF)
                        ),
                        center = center
                    ),
                    radius = outerR,
                    center = center
                )

                // Inner bezel chamfer ring
                drawCircle(
                    color = Color(0xFF060B16),
                    radius = outerR * 0.87f,
                    center = center
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF9AC5FF), Color(0xFF1F2D4A), NeonMagenta.copy(alpha = 0.65f))
                    ),
                    radius = outerR * 0.87f,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx())
                )

                // Obsidian crystal watch dial face
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF0E1B36),
                            Color(0xFF050A15),
                            Color(0xFF010205)
                        ),
                        center = center,
                        radius = dialR
                    ),
                    radius = dialR,
                    center = center
                )

                // Rotating skeleton tourbillon ring inside the dial
                rotate(degrees = if (isBackFace) -gearSpin else gearSpin, pivot = center) {
                    val gearR = dialR * 0.50f
                    drawCircle(
                        color = NeonCyan.copy(alpha = 0.30f),
                        radius = gearR,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    for (i in 0 until 8) {
                        val ang = i * 45.0 * PI / 180.0
                        val sx = cx + cos(ang).toFloat() * (gearR * 0.62f)
                        val sy = cy + sin(ang).toFloat() * (gearR * 0.62f)
                        val ex = cx + cos(ang).toFloat() * (gearR * 1.15f)
                        val ey = cy + sin(ang).toFloat() * (gearR * 1.15f)
                        drawLine(
                            color = if (i % 2 == 0) NeonCyan.copy(alpha = 0.52f) else NeonMagenta.copy(alpha = 0.42f),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = 1.1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // 12 luminous hour markers (cardinals glow cyan/white)
                for (i in 0 until 12) {
                    val ang = (i * 30.0 - 90.0) * PI / 180.0
                    val isCardinal = i % 3 == 0
                    val rStart = dialR * if (isCardinal) 0.72f else 0.80f
                    val rEnd = dialR * 0.94f
                    drawLine(
                        color = if (isCardinal) Color(0xFFF6FAFF) else NeonCyan.copy(alpha = 0.68f),
                        start = Offset(cx + cos(ang).toFloat() * rStart, cy + sin(ang).toFloat() * rStart),
                        end = Offset(cx + cos(ang).toFloat() * rEnd, cy + sin(ang).toFloat() * rEnd),
                        strokeWidth = if (isCardinal) 2.dp.toPx() else 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                if (!isBackFace) {
                    // Front face: Live Hour, Minute, and Neon Second hands
                    rotate(degrees = hourAngle, pivot = center) {
                        drawLine(
                            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFBBD4F5))),
                            start = Offset(cx, cy + dialR * 0.12f),
                            end = Offset(cx, cy - dialR * 0.48f),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    rotate(degrees = minuteAngle, pivot = center) {
                        drawLine(
                            brush = Brush.verticalGradient(listOf(Color.White, NeonCyan)),
                            start = Offset(cx, cy + dialR * 0.14f),
                            end = Offset(cx, cy - dialR * 0.70f),
                            strokeWidth = 1.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    rotate(degrees = secondAngle, pivot = center) {
                        drawLine(
                            color = NeonMagenta,
                            start = Offset(cx, cy + dialR * 0.20f),
                            end = Offset(cx, cy - dialR * 0.78f),
                            strokeWidth = 1.15.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    // Exhibition sapphire caseback with diamond X rotor
                    rotate(degrees = -gearSpin * 1.4f, pivot = center) {
                        val rotorR = dialR * 0.62f
                        drawLine(
                            color = Color(0xFFEAF4FF).copy(alpha = 0.85f),
                            start = Offset(cx - rotorR * 0.6f, cy - rotorR * 0.6f),
                            end = Offset(cx + rotorR * 0.6f, cy + rotorR * 0.6f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = NeonCyan.copy(alpha = 0.85f),
                            start = Offset(cx + rotorR * 0.6f, cy - rotorR * 0.6f),
                            end = Offset(cx - rotorR * 0.6f, cy + rotorR * 0.6f),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Center sapphire jewel pin
                drawCircle(color = Color.White, radius = 2.8.dp.toPx(), center = center)
                drawCircle(color = NeonCyan, radius = 1.4.dp.toPx(), center = center)

                // Diagonal curved sapphire glass specular sheen
                val sheenOffset = (-0.8f + sheen * 1.6f) * dialR
                val glintPath = Path().apply {
                    moveTo(cx + sheenOffset - dialR * 0.35f, cy - dialR * 0.82f)
                    lineTo(cx + sheenOffset - dialR * 0.08f, cy - dialR * 0.82f)
                    lineTo(cx + sheenOffset - dialR * 0.56f, cy + dialR * 0.82f)
                    lineTo(cx + sheenOffset - dialR * 0.82f, cy + dialR * 0.82f)
                    close()
                }
                drawPath(
                    path = glintPath,
                    color = Color.White.copy(alpha = 0.14f)
                )
            }
        }

        if (showDigitalTime) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xBB081020),
                border = androidx.compose.foundation.BorderStroke(
                    width = 0.8.dp,
                    brush = Brush.horizontalGradient(
                        listOf(NeonCyan.copy(alpha = 0.65f), NeonMagenta.copy(alpha = 0.55f))
                    )
                )
            ) {
                Text(
                    text = digitalLabel,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    letterSpacing = 0.9.sp,
                    color = Color(0xFFEAF6FF),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}
