package com.arshfaris.xflox.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class DockTab(
    val route: String,
    val label: String,
    val symbol: XfloxVectorSymbol
) {
    HOME("home", "Home", XfloxVectorSymbol.X_PRISM_HOME),
    REELS("reels", "Reels", XfloxVectorSymbol.VORTEX_LENS_REELS),
    CREATE("create", "Create", XfloxVectorSymbol.STAR_CORE_CREATE),
    CHAT("chat_list", "Chat", XfloxVectorSymbol.QUANTUM_WAVE_CHAT),
    PROFILE("profile", "Profile", XfloxVectorSymbol.CYBER_CROWN_PROFILE)
}

/**
 * Armored cyber-neon hexagonal frosted-glass bottom dock matching the reference design:
 * double-beveled chamfered frame, center U-cradle, lower trapezoid chin notch around the
 * gesture bar, slanted glowing LED shoulder chevron bars, lower neon reflection strips,
 * and an animated orbital plasma '+' ring orb tinted by the active Xflox app theme.
 */
@Composable
fun CurvedRotatingDock(
    visible: Boolean,
    selectedTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = DockTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    var splashNonce by remember { mutableIntStateOf(0) }
    var splashTab by remember { mutableStateOf(selectedTab) }
    val splashProgress = remember { Animatable(1f) }
    val density = LocalDensity.current

    LaunchedEffect(splashNonce) {
        if (splashNonce > 0) {
            splashProgress.snapTo(0f)
            splashProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680)
            )
        }
    }

    fun triggerTabSelect(tab: DockTab) {
        splashTab = tab
        splashNonce++
        onSelectTab(tab)
    }

    val palette = com.arshfaris.xflox.ui.theme.LocalXfloxThemePalette.current
    val leftNeon = palette.primaryAccent
    val rightNeon = palette.secondaryAccent
    val midViolet = palette.tertiaryAccent
    val inactiveSlate = Color(0xFFB3BFD4)

    val isSmartPowerSave = com.arshfaris.xflox.security.LocalSmartPowerSaveActive.current
    val orbPulse: Float
    val orbitSpin: Float
    if (isSmartPowerSave) {
        orbPulse = 0.88f
        orbitSpin = 0f
    } else {
        val orbTransition = rememberInfiniteTransition(label = "armoredDockOrb")
        val animatedPulse by orbTransition.animateFloat(
            initialValue = 0.80f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orbPulseAlpha"
        )
        val animatedSpin by orbTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbitSpinDeg"
        )
        orbPulse = animatedPulse
        orbitSpin = animatedSpin
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it }
        ) + fadeIn(),
        exit = slideOutVertically(
            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
            targetOffsetY = { it }
        ) + fadeOut(),
        modifier = modifier
    ) {
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp + navBarBottom)
                .pointerInput(selectedIndex) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulated = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulated += dragAmount
                            val stepThreshold = with(density) { 48.dp.toPx() }
                            if (dragAccumulated > stepThreshold) {
                                dragAccumulated = 0f
                                val prev = (selectedIndex - 1 + tabs.size) % tabs.size
                                triggerTabSelect(tabs[prev])
                            } else if (dragAccumulated < -stepThreshold) {
                                dragAccumulated = 0f
                                val next = (selectedIndex + 1) % tabs.size
                                triggerTabSelect(tabs[next])
                            }
                        }
                    )
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            // 1. Armored Cyber-Hexagonal Double-Beveled Frosted Glass Frame
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midX = w / 2f
                val sideMargin = 5.dp.toPx()
                val shoulderY = 23.dp.toPx()
                val outerChamfer = 14.dp.toPx()
                val cradleEdgeX = 56.dp.toPx()
                val cradleBottomY = 70.dp.toPx()
                val lowerSideY = h - navBarBottom.toPx() - 16.dp.toPx()
                val chinTopY = lowerSideY + 2.dp.toPx()
                val chinBottomY = h - 3.dp.toPx()
                val chinOuterHalf = w * 0.30f
                val chinInnerHalf = w * 0.23f

                fun buildArmorPath(inset: Float): Path {
                    val left = sideMargin + inset
                    val right = w - sideMargin - inset
                    val sY = shoulderY + inset
                    val ch = (outerChamfer - inset * 0.35f).coerceAtLeast(6.dp.toPx())
                    val lSideY = (lowerSideY - inset * 0.7f).coerceAtLeast(sY + 34.dp.toPx())
                    val cBottomY = (chinBottomY - inset * 0.6f).coerceAtLeast(lSideY + 8.dp.toPx())

                    return Path().apply {
                        moveTo(left + ch, sY)
                        lineTo(midX - cradleEdgeX - inset * 0.3f, sY)
                        cubicTo(
                            midX - cradleEdgeX + 18.dp.toPx(), sY,
                            midX - 42.dp.toPx(), cradleBottomY + inset * 0.45f,
                            midX, cradleBottomY + inset * 0.45f
                        )
                        cubicTo(
                            midX + 42.dp.toPx(), cradleBottomY + inset * 0.45f,
                            midX + cradleEdgeX - 18.dp.toPx(), sY,
                            midX + cradleEdgeX + inset * 0.3f, sY
                        )
                        lineTo(right - ch, sY)
                        lineTo(right, sY + ch)
                        lineTo(right, lSideY - ch)
                        lineTo(right - ch, lSideY)
                        lineTo(midX + chinOuterHalf, lSideY)
                        lineTo(midX + chinInnerHalf, cBottomY)
                        lineTo(midX - chinInnerHalf, cBottomY)
                        lineTo(midX - chinOuterHalf, lSideY)
                        lineTo(left + ch, lSideY)
                        lineTo(left, lSideY - ch)
                        lineTo(left, sY + ch)
                        close()
                    }
                }

                // Subtle deep backdrop under the armored plate so content scrolls cleanly behind
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.32f to palette.bgBottom.copy(alpha = 0.72f),
                        1.0f to palette.bgBottom.copy(alpha = 0.96f)
                    ),
                    size = Size(w, h)
                )

                val outerArmor = buildArmorPath(0f)
                val innerArmor = buildArmorPath(3.5.dp.toPx())

                // Ambient bottom cyan & pink LED underglow strips (GPU-accelerated layered glow)
                val leftBarStart = Offset(sideMargin + 36.dp.toPx(), chinTopY)
                val leftBarEnd = Offset(midX - chinOuterHalf + 6.dp.toPx(), chinTopY)
                val rightBarStart = Offset(midX + chinOuterHalf - 6.dp.toPx(), chinTopY)
                val rightBarEnd = Offset(w - sideMargin - 36.dp.toPx(), chinTopY)
                drawLine(
                    color = leftNeon.copy(alpha = 0.22f * orbPulse),
                    start = leftBarStart,
                    end = leftBarEnd,
                    strokeWidth = 14.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = leftNeon.copy(alpha = 0.56f * orbPulse),
                    start = leftBarStart,
                    end = leftBarEnd,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = rightNeon.copy(alpha = 0.22f * orbPulse),
                    start = rightBarStart,
                    end = rightBarEnd,
                    strokeWidth = 14.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = rightNeon.copy(alpha = 0.56f * orbPulse),
                    start = rightBarStart,
                    end = rightBarEnd,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Deep frosted obsidian glass interior
                drawPath(
                    path = outerArmor,
                    brush = Brush.verticalGradient(
                        0.0f to Color(0xD4101728),
                        0.45f to Color(0xE00A0F1D),
                        1.0f to Color(0xEE050811)
                    )
                )

                clipPath(outerArmor) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                leftNeon.copy(alpha = 0.08f * orbPulse),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.22f, shoulderY + 12.dp.toPx()),
                            radius = w * 0.42f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                rightNeon.copy(alpha = 0.08f * orbPulse),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.78f, shoulderY + 12.dp.toPx()),
                            radius = w * 0.42f
                        )
                    )
                }

                // Left-primary / Right-secondary subtle interior glass neon reflection wash
                drawPath(
                    path = outerArmor,
                    brush = Brush.horizontalGradient(
                        0.0f to leftNeon.copy(alpha = 0.14f),
                        0.28f to leftNeon.copy(alpha = 0.04f),
                        0.50f to Color.Transparent,
                        0.72f to rightNeon.copy(alpha = 0.04f),
                        1.0f to rightNeon.copy(alpha = 0.14f)
                    )
                )

                // Outer crisp metallic/neon double-bevel perimeter rim
                drawPath(
                    path = outerArmor,
                    brush = Brush.horizontalGradient(
                        0.0f to leftNeon.copy(alpha = 0.78f),
                        0.28f to Color.White.copy(alpha = 0.44f),
                        0.50f to midViolet.copy(alpha = 0.56f),
                        0.72f to Color.White.copy(alpha = 0.44f),
                        1.0f to rightNeon.copy(alpha = 0.78f)
                    ),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Inner recessed technical bevel outline
                drawPath(
                    path = innerArmor,
                    brush = Brush.horizontalGradient(
                        0.0f to leftNeon.copy(alpha = 0.36f),
                        0.32f to Color.White.copy(alpha = 0.18f),
                        0.50f to Color.White.copy(alpha = 0.10f),
                        0.68f to Color.White.copy(alpha = 0.18f),
                        1.0f to rightNeon.copy(alpha = 0.36f)
                    ),
                    style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Sharp glowing lower LED accent bars hugging the bottom edge
                drawLine(
                    color = Color.White.copy(alpha = 0.90f * orbPulse),
                    start = Offset(sideMargin + 40.dp.toPx(), chinTopY - 0.5.dp.toPx()),
                    end = Offset(midX - chinOuterHalf - 4.dp.toPx(), chinTopY - 0.5.dp.toPx()),
                    strokeWidth = 2.0.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.90f * orbPulse),
                    start = Offset(midX + chinOuterHalf + 4.dp.toPx(), chinTopY - 0.5.dp.toPx()),
                    end = Offset(w - sideMargin - 40.dp.toPx(), chinTopY - 0.5.dp.toPx()),
                    strokeWidth = 2.0.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Top-Left & Top-Right slanted glowing LED chevron vents matching reference
                val barCount = 7
                val barW = 6.dp.toPx()
                val barH = 5.dp.toPx()
                val barGap = 4.dp.toPx()
                val slant = 4.dp.toPx()
                val barTop = shoulderY - 7.5.dp.toPx()

                val leftStart = sideMargin + 38.dp.toPx()
                for (i in 0 until barCount) {
                    val x = leftStart + i * (barW + barGap)
                    val activeBar = i < 5
                    val barAlpha = if (activeBar) (0.95f - i * 0.08f) * orbPulse else 0.28f
                    val barColor = if (activeBar) leftNeon.copy(alpha = barAlpha) else Color(0xFF475569).copy(alpha = 0.55f)
                    val p = Path().apply {
                        moveTo(x, barTop)
                        lineTo(x + barW, barTop)
                        lineTo(x + barW + slant, barTop + barH)
                        lineTo(x + slant, barTop + barH)
                        close()
                    }
                    drawPath(p, color = barColor)
                }

                val rightEnd = w - sideMargin - 38.dp.toPx()
                for (i in 0 until barCount) {
                    val x = rightEnd - (i + 1) * barW - i * barGap
                    val activeBar = i < 5
                    val barAlpha = if (activeBar) (0.95f - i * 0.08f) * orbPulse else 0.28f
                    val barColor = if (activeBar) rightNeon.copy(alpha = barAlpha) else Color(0xFF475569).copy(alpha = 0.55f)
                    val p = Path().apply {
                        moveTo(x + slant, barTop)
                        lineTo(x + barW + slant, barTop)
                        lineTo(x + barW, barTop + barH)
                        lineTo(x, barTop + barH)
                        close()
                    }
                    drawPath(p, color = barColor)
                }
            }

            // 2. Crisp 4-Tab Icon Row (48.dp+ touch targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp + navBarBottom, start = 18.dp, end = 18.dp)
                    .height(50.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MinimalDockNavItem(
                    tab = DockTab.HOME,
                    selected = selectedTab == DockTab.HOME,
                    inactiveColor = inactiveSlate,
                    pulse = orbPulse,
                    onClick = { triggerTabSelect(DockTab.HOME) }
                )
                MinimalDockNavItem(
                    tab = DockTab.REELS,
                    selected = selectedTab == DockTab.REELS,
                    inactiveColor = inactiveSlate,
                    pulse = orbPulse,
                    onClick = { triggerTabSelect(DockTab.REELS) }
                )

                Spacer(modifier = Modifier.width(80.dp))

                MinimalDockNavItem(
                    tab = DockTab.CHAT,
                    selected = selectedTab == DockTab.CHAT,
                    inactiveColor = inactiveSlate,
                    pulse = orbPulse,
                    onClick = { triggerTabSelect(DockTab.CHAT) }
                )
                MinimalDockNavItem(
                    tab = DockTab.PROFILE,
                    selected = selectedTab == DockTab.PROFILE,
                    inactiveColor = inactiveSlate,
                    pulse = orbPulse,
                    onClick = { triggerTabSelect(DockTab.PROFILE) }
                )
            }

            // Crisp cyber neon pulse ring when tapping a dock tab (zero water/bubbles)
            if (splashProgress.value < 0.999f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val xFrac = when (splashTab) {
                        DockTab.HOME -> 0.14f
                        DockTab.REELS -> 0.32f
                        DockTab.CREATE -> 0.50f
                        DockTab.CHAT -> 0.68f
                        DockTab.PROFILE -> 0.86f
                    }
                    val originY = if (splashTab == DockTab.CREATE) {
                        34.dp.toPx()
                    } else {
                        size.height - navBarBottom.toPx() - 38.dp.toPx()
                    }
                    val p = splashProgress.value
                    val fade = (1f - p).coerceIn(0f, 1f)
                    val ringRadius = (10f + p * 34f).dp.toPx()
                    val ringCenter = Offset(size.width * xFrac, originY)
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(leftNeon.copy(alpha = fade * 0.7f), rightNeon.copy(alpha = fade * 0.7f))
                        ),
                        radius = ringRadius,
                        center = ringCenter,
                        style = Stroke(width = (2.4f * fade).dp.toPx().coerceAtLeast(0.5f))
                    )
                }
            }

            // 3. Floating Center Orbital Plasma '+' Ring Orb
            val createSelected = selectedTab == DockTab.CREATE
            val orbScale by animateFloatAsState(
                targetValue = if (createSelected) 1.07f else 1.0f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
                label = "orbCreateScale"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-2).dp)
                    .scale(orbScale)
                    .size(72.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { triggerTabSelect(DockTab.CREATE) }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Create post, reel or story"
                    }
                    .testTag("dock_tab_${DockTab.CREATE.route}"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = center
                    val r = 24.dp.toPx()

                    // Soft dual-tone orbital glow bloom behind the orb
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to leftNeon.copy(alpha = 0.36f * orbPulse),
                            0.55f to midViolet.copy(alpha = 0.16f * orbPulse),
                            1.0f to Color.Transparent,
                            center = Offset(c.x - 6.dp.toPx(), c.y),
                            radius = size.minDimension * 0.56f
                        ),
                        center = Offset(c.x - 6.dp.toPx(), c.y),
                        radius = size.minDimension * 0.56f
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to rightNeon.copy(alpha = 0.38f * orbPulse),
                            0.55f to midViolet.copy(alpha = 0.16f * orbPulse),
                            1.0f to Color.Transparent,
                            center = Offset(c.x + 6.dp.toPx(), c.y),
                            radius = size.minDimension * 0.56f
                        ),
                        center = Offset(c.x + 6.dp.toPx(), c.y),
                        radius = size.minDimension * 0.56f
                    )

                    // Subtle outer HUD ring
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0.0f to rightNeon.copy(alpha = 0.45f),
                            0.35f to Color.Transparent,
                            0.55f to leftNeon.copy(alpha = 0.48f),
                            0.85f to Color.Transparent,
                            1.0f to rightNeon.copy(alpha = 0.45f)
                        ),
                        radius = r + 7.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Tilted glowing plasma orbital energy ring around the orb (GPU-accelerated)
                    rotate(degrees = -30f, pivot = c) {
                        val ovalTopLeft = Offset(c.x - (r + 10.dp.toPx()), c.y - 10.dp.toPx())
                        val ovalSize = Size((r + 10.dp.toPx()) * 2f, 20.dp.toPx())
                        drawOval(
                            brush = Brush.horizontalGradient(
                                0.0f to leftNeon.copy(alpha = 0.28f),
                                0.5f to midViolet.copy(alpha = 0.24f),
                                1.0f to rightNeon.copy(alpha = 0.28f),
                                startX = ovalTopLeft.x,
                                endX = ovalTopLeft.x + ovalSize.width
                            ),
                            topLeft = ovalTopLeft,
                            size = ovalSize,
                            style = Stroke(width = 8.dp.toPx())
                        )
                        drawOval(
                            brush = Brush.horizontalGradient(
                                0.0f to leftNeon.copy(alpha = 0.55f),
                                0.5f to midViolet.copy(alpha = 0.50f),
                                1.0f to rightNeon.copy(alpha = 0.55f),
                                startX = ovalTopLeft.x,
                                endX = ovalTopLeft.x + ovalSize.width
                            ),
                            topLeft = ovalTopLeft,
                            size = ovalSize,
                            style = Stroke(width = 3.8.dp.toPx())
                        )
                        drawOval(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.White,
                                0.25f to leftNeon,
                                0.5f to midViolet,
                                0.75f to rightNeon,
                                1.0f to Color.White,
                                startX = ovalTopLeft.x,
                                endX = ovalTopLeft.x + ovalSize.width
                            ),
                            topLeft = ovalTopLeft,
                            size = ovalSize,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }

                    // Smoked obsidian circular glass core
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0xEB1A2236),
                            0.74f to Color(0xF20F1524),
                            1.0f to Color(0xFA090D18),
                            center = c,
                            radius = r
                        ),
                        radius = r
                    )

                    // Outer soft neon aura around main ring (GPU-accelerated)
                    val haloBrush = Brush.sweepGradient(
                        0.0f to rightNeon.copy(alpha = 0.85f * orbPulse),
                        0.25f to midViolet.copy(alpha = 0.78f * orbPulse),
                        0.52f to leftNeon.copy(alpha = 0.90f * orbPulse),
                        0.76f to Color.White.copy(alpha = 0.70f * orbPulse),
                        1.0f to rightNeon.copy(alpha = 0.85f * orbPulse),
                        center = c
                    )
                    drawCircle(
                        brush = haloBrush,
                        radius = r,
                        style = Stroke(width = 10.dp.toPx()),
                        alpha = 0.22f
                    )
                    drawCircle(
                        brush = haloBrush,
                        radius = r,
                        style = Stroke(width = 5.dp.toPx()),
                        alpha = 0.44f
                    )

                    // Crisp main gradient neon ring
                    drawCircle(
                        brush = Brush.linearGradient(
                            0.0f to leftNeon,
                            0.48f to midViolet,
                            1.0f to rightNeon,
                            start = Offset(c.x - r, c.y - r * 0.4f),
                            end = Offset(c.x + r, c.y + r * 0.4f)
                        ),
                        radius = r,
                        style = Stroke(width = 2.6.dp.toPx())
                    )

                    // Crisp thin orbiting spark arcs on the perimeter
                    drawArc(
                        color = Color.White.copy(alpha = 0.85f),
                        startAngle = orbitSpin,
                        sweepAngle = 42f,
                        useCenter = false,
                        topLeft = Offset(c.x - r - 3.dp.toPx(), c.y - r - 3.dp.toPx()),
                        size = Size((r + 3.dp.toPx()) * 2f, (r + 3.dp.toPx()) * 2f),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = leftNeon.copy(alpha = 0.80f),
                        startAngle = orbitSpin + 180f,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = Offset(c.x - r - 3.dp.toPx(), c.y - r - 3.dp.toPx()),
                        size = Size((r + 3.dp.toPx()) * 2f, (r + 3.dp.toPx()) * 2f),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Crisp rounded gradient '+' cross inside
                    val plusHalf = r * 0.38f
                    val armStroke = 2.6.dp.toPx()
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(leftNeon, Color(0xFFE9D5FF), rightNeon)),
                        start = Offset(c.x - plusHalf, c.y),
                        end = Offset(c.x + plusHalf, c.y),
                        strokeWidth = armStroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.verticalGradient(listOf(leftNeon, Color(0xFFF5D0FE), rightNeon)),
                        start = Offset(c.x, c.y - plusHalf),
                        end = Offset(c.x, c.y + plusHalf),
                        strokeWidth = armStroke,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalDockNavItem(
    tab: DockTab,
    selected: Boolean,
    inactiveColor: Color,
    pulse: Float,
    onClick: () -> Unit
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium),
        label = "minimalDockIconScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "minimalDockGlow"
    )

    val localizedLabel = com.arshfaris.xflox.model.tr(tab.label)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(width = 56.dp, height = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                contentDescription = localizedLabel
            }
            .testTag("dock_tab_${tab.route}"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(34.dp)
                .scale(iconScale)
        ) {
            val c = Offset(size.width / 2f, size.height / 2f)
            if (glowAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f * glowAlpha * pulse),
                            Color(0xFF93C5FD).copy(alpha = 0.14f * glowAlpha * pulse),
                            Color.Transparent
                        ),
                        center = c,
                        radius = size.minDimension * 0.62f
                    ),
                    center = c,
                    radius = size.minDimension * 0.62f
                )
            }

            val strokeColor = if (selected) Color.White else inactiveColor
            when (tab) {
                DockTab.HOME -> drawMinimalHomeIcon(c, size.minDimension * 0.78f, selected, strokeColor)
                DockTab.REELS -> drawMinimalReelsIcon(c, size.minDimension * 0.76f, selected, strokeColor)
                DockTab.CHAT -> drawMinimalChatIcon(c, size.minDimension * 0.78f, selected, strokeColor)
                DockTab.PROFILE -> drawMinimalProfileIcon(c, size.minDimension * 0.76f, selected, strokeColor)
                DockTab.CREATE -> Unit
            }
        }
    }
}

private fun DrawScope.drawMinimalHomeIcon(
    center: Offset,
    iconSize: Float,
    selected: Boolean,
    color: Color
) {
    val halfW = iconSize * 0.44f
    val roofY = center.y - iconSize * 0.44f
    val eaveY = center.y - iconSize * 0.04f
    val bottomY = center.y + iconSize * 0.42f
    val wallX = halfW * 0.90f

    val house = Path().apply {
        moveTo(center.x, roofY)
        lineTo(center.x + halfW, eaveY)
        lineTo(center.x + wallX, eaveY + iconSize * 0.03f)
        lineTo(center.x + wallX, bottomY - iconSize * 0.10f)
        quadraticTo(center.x + wallX, bottomY, center.x + wallX - iconSize * 0.10f, bottomY)
        lineTo(center.x - wallX + iconSize * 0.10f, bottomY)
        quadraticTo(center.x - wallX, bottomY, center.x - wallX, bottomY - iconSize * 0.10f)
        lineTo(center.x - wallX, eaveY + iconSize * 0.03f)
        lineTo(center.x - halfW, eaveY)
        close()
    }

    if (selected) {
        drawPath(path = house, color = Color.White)
        // Clean dark rounded doorway cutout matching reference active Home icon
        val doorW = iconSize * 0.22f
        val doorH = iconSize * 0.28f
        drawRoundRect(
            color = Color(0xFF151E30),
            topLeft = Offset(center.x - doorW / 2f, bottomY - doorH - iconSize * 0.04f),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(doorW * 0.28f, doorW * 0.28f)
        )
    } else {
        drawPath(
            path = house,
            color = color,
            style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val doorW = iconSize * 0.22f
        val doorH = iconSize * 0.24f
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x - doorW / 2f, bottomY - doorH),
            size = Size(doorW, doorH),
            cornerRadius = CornerRadius(doorW * 0.22f, doorW * 0.22f),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

private fun DrawScope.drawMinimalReelsIcon(
    center: Offset,
    iconSize: Float,
    selected: Boolean,
    color: Color
) {
    val w = iconSize * 0.88f
    val h = iconSize * 0.82f
    val left = center.x - w / 2f
    val top = center.y - h / 2f
    val corner = iconSize * 0.22f
    val strokeW = 1.9.dp.toPx()
    val headerY = top + h * 0.30f

    if (selected) {
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner)
        )
        // Dark clapper divider line and angled slats
        val cutColor = Color(0xFF151E30)
        drawLine(
            color = cutColor,
            start = Offset(left + 1.dp.toPx(), headerY),
            end = Offset(left + w - 1.dp.toPx(), headerY),
            strokeWidth = 1.7.dp.toPx()
        )
        drawLine(
            color = cutColor,
            start = Offset(left + w * 0.36f, top + 0.5.dp.toPx()),
            end = Offset(left + w * 0.24f, headerY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = cutColor,
            start = Offset(left + w * 0.68f, top + 0.5.dp.toPx()),
            end = Offset(left + w * 0.56f, headerY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        val play = Path().apply {
            val px = center.x + iconSize * 0.02f
            val py = headerY + (h * 0.70f) / 2f
            val pr = iconSize * 0.14f
            moveTo(px - pr * 0.7f, py - pr)
            lineTo(px + pr, py)
            lineTo(px - pr * 0.7f, py + pr)
            close()
        }
        drawPath(play, color = cutColor)
    } else {
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = strokeW)
        )
        drawLine(
            color = color,
            start = Offset(left, headerY),
            end = Offset(left + w, headerY),
            strokeWidth = 1.7.dp.toPx()
        )
        drawLine(
            color = color,
            start = Offset(left + w * 0.36f, top),
            end = Offset(left + w * 0.24f, headerY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(left + w * 0.68f, top),
            end = Offset(left + w * 0.56f, headerY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        val play = Path().apply {
            val px = center.x + iconSize * 0.02f
            val py = headerY + (h * 0.70f) / 2f
            val pr = iconSize * 0.13f
            moveTo(px - pr * 0.65f, py - pr)
            lineTo(px + pr, py)
            lineTo(px - pr * 0.65f, py + pr)
            close()
        }
        drawPath(play, color = color)
    }
}

private fun DrawScope.drawMinimalChatIcon(
    center: Offset,
    iconSize: Float,
    selected: Boolean,
    color: Color
) {
    val rX = iconSize * 0.44f
    val rY = iconSize * 0.37f
    val bubbleCenterY = center.y - iconSize * 0.04f
    val ovalRect = Rect(
        left = center.x - rX,
        top = bubbleCenterY - rY,
        right = center.x + rX,
        bottom = bubbleCenterY + rY
    )

    val bubble = Path().apply {
        addArc(ovalRect, 152f, 344f)
        lineTo(center.x - rX * 0.90f, bubbleCenterY + rY * 1.04f)
        close()
    }

    val dotRadius = iconSize * 0.055f
    val dotSpacing = iconSize * 0.20f

    if (selected) {
        drawPath(bubble, color = Color.White)
        val dotColor = Color(0xFF151E30)
        for (i in -1..1) {
            drawCircle(
                color = dotColor,
                radius = dotRadius,
                center = Offset(center.x + i * dotSpacing, bubbleCenterY)
            )
        }
    } else {
        drawPath(
            path = bubble,
            color = color,
            style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        for (i in -1..1) {
            drawCircle(
                color = color,
                radius = dotRadius,
                center = Offset(center.x + i * dotSpacing, bubbleCenterY)
            )
        }
    }
}

private fun DrawScope.drawMinimalProfileIcon(
    center: Offset,
    iconSize: Float,
    selected: Boolean,
    color: Color
) {
    val headR = iconSize * 0.19f
    val headCenter = Offset(center.x, center.y - iconSize * 0.19f)
    val shoulderTop = center.y + iconSize * 0.08f
    val shoulderBottom = center.y + iconSize * 0.42f
    val shoulderHalfW = iconSize * 0.36f

    val shoulders = Path().apply {
        moveTo(center.x - shoulderHalfW, shoulderBottom)
        quadraticTo(center.x - shoulderHalfW, shoulderTop, center.x, shoulderTop)
        quadraticTo(center.x + shoulderHalfW, shoulderTop, center.x + shoulderHalfW, shoulderBottom)
        close()
    }

    if (selected) {
        drawCircle(color = Color.White, radius = headR, center = headCenter)
        drawPath(shoulders, color = Color.White)
    } else {
        drawCircle(
            color = color,
            radius = headR,
            center = headCenter,
            style = Stroke(width = 1.9.dp.toPx())
        )
        drawPath(
            path = shoulders,
            color = color,
            style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
