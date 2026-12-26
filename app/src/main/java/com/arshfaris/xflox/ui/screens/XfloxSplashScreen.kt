package com.arshfaris.xflox.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshfaris.xflox.R
import com.arshfaris.xflox.security.LocalSmartPowerSaveActive
import com.arshfaris.xflox.ui.theme.SpaceGroteskFamily
import kotlinx.coroutines.delay

private val SplashObsidian = Color(0xFF000000)
private val SplashSapphireCore = Color(0xFF2F6BFF)
private val SplashSapphireGlow = Color(0xFF5FA8FF)
private val SplashVioletAccent = Color(0xFF6B4BFF)

/**
 * Displays the official uploaded XFLOX 3D crystal slab emblem with subtle
 * 3D tilt, soft royal-sapphire ambient glow, and seamless obsidian edge fade.
 */
@Composable
fun XfloxCrystalBrandEmblem(
    size: Dp,
    modifier: Modifier = Modifier,
    enableGlow: Boolean = true,
    tiltX: Float = 0f,
    tiltY: Float = 0f,
    contentDescription: String? = "Xflox 3D crystal emblem"
) {
    val isSmartPowerSave = LocalSmartPowerSaveActive.current
    val density = LocalDensity.current.density
    val drawGlow = enableGlow && !isSmartPowerSave

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .drawBehind {
                if (drawGlow) {
                    val r = this.size.minDimension * 0.68f
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to SplashSapphireCore.copy(alpha = 0.34f),
                            0.46f to SplashVioletAccent.copy(alpha = 0.16f),
                            1.0f to Color.Transparent,
                            center = Offset(this.size.width * 0.5f, this.size.height * 0.56f),
                            radius = r
                        ),
                        center = Offset(this.size.width * 0.5f, this.size.height * 0.56f),
                        radius = r
                    )
                }
            }
            .graphicsLayer {
                cameraDistance = 12f * density
                rotationX = tiltX
                rotationY = tiltY
            }
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_xflox_crystal_emblem),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        // Soft radial obsidian fade keeps the crystal base seamless on #000000 / dark headers
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.66f to Color.Transparent,
                        1.0f to SplashObsidian.copy(alpha = 0.92f)
                    )
                )
        )
    }
}

/**
 * Full-screen obsidian launch splash featuring the exact uploaded XFLOX 3D crystal
 * emblem with real-time tilt parallax (accelerometer + drag) and royal-sapphire glow.
 */
@Composable
fun XfloxSplashScreen(
    onFinished: () -> Unit,
    durationMs: Long = 1400L
) {
    val context = LocalContext.current
    val isSmartPowerSave = LocalSmartPowerSaveActive.current

    var sensorTiltX by remember { mutableFloatStateOf(0f) }
    var sensorTiltY by remember { mutableFloatStateOf(0f) }
    var dragTiltX by remember { mutableFloatStateOf(0f) }
    var dragTiltY by remember { mutableFloatStateOf(0f) }

    // Respect Smart Battery Saver: pause accelerometer tilt sensor when saving battery
    DisposableEffect(context, isSmartPowerSave) {
        if (isSmartPowerSave) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val displayManager = context.getSystemService(DisplayManager::class.java)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                        ?: Surface.ROTATION_0
                    val rawX = event.values[0]
                    val rawY = event.values[1]
                    val (remappedX, remappedY) = when (rotation) {
                        Surface.ROTATION_90 -> -rawY to rawX
                        Surface.ROTATION_180 -> -rawX to -rawY
                        Surface.ROTATION_270 -> rawY to -rawX
                        else -> rawX to rawY
                    }
                    sensorTiltY = (-remappedX * 1.15f).coerceIn(-10f, 10f)
                    sensorTiltX = ((remappedY - 4.5f) * 0.9f).coerceIn(-9f, 9f)
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (accel != null) {
                sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    LaunchedEffect(durationMs) {
        delay(durationMs)
        onFinished()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "xfloxSplashMotion")
    val entryAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "splashEntryAlpha"
    )
    val floatY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splashFloatY"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splashGlowPulse"
    )
    val loaderProgress by infiniteTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splashLoaderProgress"
    )

    val smoothTiltX by animateFloatAsState(
        targetValue = (sensorTiltX + dragTiltX).coerceIn(-12f, 12f),
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.72f),
        label = "splashTiltX"
    )
    val smoothTiltY by animateFloatAsState(
        targetValue = (sensorTiltY + dragTiltY).coerceIn(-12f, 12f),
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.72f),
        label = "splashTiltY"
    )

    val activeFloatY = if (isSmartPowerSave) 0f else floatY
    val activeGlow = if (isSmartPowerSave) 0.8f else glowPulse

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(SplashObsidian)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        dragTiltX = 0f
                        dragTiltY = 0f
                    },
                    onDragCancel = {
                        dragTiltX = 0f
                        dragTiltY = 0f
                    },
                    onDrag = { _, dragAmount ->
                        dragTiltY = (dragTiltY + dragAmount.x * 0.08f).coerceIn(-10f, 10f)
                        dragTiltX = (dragTiltX - dragAmount.y * 0.08f).coerceIn(-10f, 10f)
                    }
                )
            }
            .drawBehind {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to SplashSapphireCore.copy(alpha = 0.28f * activeGlow),
                        0.45f to SplashVioletAccent.copy(alpha = 0.14f * activeGlow),
                        1.0f to Color.Transparent,
                        center = Offset(w * 0.5f, h * 0.46f),
                        radius = w * 0.62f
                    ),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = w * 0.62f
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("xflox_splash_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .alpha(entryAlpha)
        ) {
            XfloxCrystalBrandEmblem(
                size = 248.dp,
                tiltX = smoothTiltX,
                tiltY = smoothTiltY,
                enableGlow = true,
                modifier = Modifier.offset(y = activeFloatY.dp),
                contentDescription = "Xflox official 3D crystal icon"
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "XFLOX",
                style = TextStyle(
                    fontFamily = SpaceGroteskFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 7.sp,
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xFFFFFFFF),
                        0.38f to Color(0xFFD6E0EE),
                        0.66f to Color(0xFF6B778A),
                        1.0f to Color(0xFFC4D3E8)
                    )
                ),
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Minimal sapphire-platinum progress bar
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1A2233))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = if (isSmartPowerSave) 0.7f else loaderProgress)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    SplashVioletAccent,
                                    SplashSapphireCore,
                                    SplashSapphireGlow
                                )
                            )
                        )
                )
            }
        }
    }
}
