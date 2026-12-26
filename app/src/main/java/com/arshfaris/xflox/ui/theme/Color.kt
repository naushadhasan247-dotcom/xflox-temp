package com.arshfaris.xflox.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val CosmicBgTop = Color(0xFF04060D)
val CosmicBgMid = Color(0xFF080D1A)
val CosmicBgBottom = Color(0xFF03050B)

val GlassSurface = Color(0xFF0B101E)
val GlassSurfaceElevated = Color(0xFF131B2F)
val GlassBorderLight = Color(0x2EFFFFFF)
val GlassBorderAccent = Color(0x6600F0FF)

val NeonOrange = Color(0xFFFF9654)
val NeonMagenta = Color(0xFFFF1E86)
val NeonViolet = Color(0xFF8B5CF6)
val NeonCyan = Color(0xFF00F0FF)
val NeonMint = Color(0xFF34D399)
val NeonGold = Color(0xFFFCD34D)
val NeonRose = Color(0xFFF472B6)
val NeonDanger = Color(0xFFFB7185)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

val XfloxHeroGradient = Brush.horizontalGradient(
    colors = listOf(NeonCyan, NeonViolet, NeonMagenta)
)

val XfloxPrimaryButtonGradient = Brush.horizontalGradient(
    colors = listOf(NeonMagenta, Color(0xFFD946EF), NeonCyan)
)

val XfloxNeonRingGradient = Brush.linearGradient(
    colors = listOf(NeonCyan, NeonViolet, NeonMagenta, NeonCyan)
)
