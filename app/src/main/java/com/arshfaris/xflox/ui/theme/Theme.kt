package com.arshfaris.xflox.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class XfloxAppTheme(
    val id: String,
    val label: String,
    val description: String,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceElevated: Color
) {
    CYBER_NEON(
        id = "cyber_neon",
        label = "Cyberpunk Cyan-Magenta",
        description = "Default electric cyan & neon magenta glow",
        primaryAccent = Color(0xFF00F0FF),
        secondaryAccent = Color(0xFFFF1E86),
        tertiaryAccent = Color(0xFFA855F7),
        bgTop = Color(0xFF04060B),
        bgMid = Color(0xFF0B0E1D),
        bgBottom = Color(0xFF050711),
        surface = Color(0xFF101526),
        surfaceElevated = Color(0xFF192038)
    ),
    AMOLED_BLACK(
        id = "amoled_black",
        label = "Pure AMOLED Pitch Black",
        description = "True #000000 black with crisp ice-cyan accents",
        primaryAccent = Color(0xFF00E5FF),
        secondaryAccent = Color(0xFFE2E8F0),
        tertiaryAccent = Color(0xFF38BDF8),
        bgTop = Color(0xFF000000),
        bgMid = Color(0xFF000000),
        bgBottom = Color(0xFF000000),
        surface = Color(0xFF0A0A0C),
        surfaceElevated = Color(0xFF141418)
    ),
    MATRIX_EMERALD(
        id = "matrix_emerald",
        label = "Matrix Emerald Green",
        description = "Terminal emerald green & digital jade",
        primaryAccent = Color(0xFF00FF7F),
        secondaryAccent = Color(0xFF10B981),
        tertiaryAccent = Color(0xFF06B6D4),
        bgTop = Color(0xFF020906),
        bgMid = Color(0xFF061610),
        bgBottom = Color(0xFF030B08),
        surface = Color(0xFF0B1F17),
        surfaceElevated = Color(0xFF123024)
    ),
    ROYAL_PURPLE_GOLD(
        id = "royal_purple_gold",
        label = "Royal Purple-Gold",
        description = "Deep ultraviolet & liquid sovereign gold",
        primaryAccent = Color(0xFFB366FF),
        secondaryAccent = Color(0xFFFFC83D),
        tertiaryAccent = Color(0xFF7C3AED),
        bgTop = Color(0xFF07040F),
        bgMid = Color(0xFF150A24),
        bgBottom = Color(0xFF090513),
        surface = Color(0xFF18102A),
        surfaceElevated = Color(0xFF24183D)
    ),
    CRIMSON_BLOOD(
        id = "crimson_blood",
        label = "Crimson Blood Neon",
        description = "Laser crimson red & ember rose glow",
        primaryAccent = Color(0xFFFF2442),
        secondaryAccent = Color(0xFFFF6B6B),
        tertiaryAccent = Color(0xFFD946EF),
        bgTop = Color(0xFF0B0305),
        bgMid = Color(0xFF1B070D),
        bgBottom = Color(0xFF090305),
        surface = Color(0xFF200C12),
        surfaceElevated = Color(0xFF2E121B)
    ),
    MIDNIGHT_BLUE(
        id = "midnight_blue",
        label = "Midnight Electric Blue",
        description = "Sapphire midnight & high-voltage azure",
        primaryAccent = Color(0xFF3B82F6),
        secondaryAccent = Color(0xFF00D4FF),
        tertiaryAccent = Color(0xFF6366F1),
        bgTop = Color(0xFF030714),
        bgMid = Color(0xFF08142E),
        bgBottom = Color(0xFF04091A),
        surface = Color(0xFF0C1A36),
        surfaceElevated = Color(0xFF13264D)
    );

    companion object {
        fun fromId(id: String?): XfloxAppTheme = when (id) {
            "aurora_mint" -> MATRIX_EMERALD
            "solar_amber" -> ROYAL_PURPLE_GOLD
            "violet_matrix" -> ROYAL_PURPLE_GOLD
            "stealth_ice" -> MIDNIGHT_BLUE
            else -> entries.firstOrNull { it.id == id } ?: CYBER_NEON
        }
    }
}

data class XfloxWallpaperState(
    val path: String = "",
    val dimAlpha: Float = 0.45f,
    val blurDp: Float = 0f
)

val LocalXfloxThemePalette = staticCompositionLocalOf { XfloxAppTheme.CYBER_NEON }
val LocalXfloxWallpaperState = staticCompositionLocalOf { XfloxWallpaperState() }

private fun XfloxAppTheme.toColorScheme(): ColorScheme = darkColorScheme(
    primary = secondaryAccent,
    onPrimary = Color.White,
    primaryContainer = surfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = primaryAccent,
    onSecondary = bgTop,
    secondaryContainer = surfaceElevated,
    onSecondaryContainer = primaryAccent,
    tertiary = tertiaryAccent,
    onTertiary = bgTop,
    background = bgTop,
    onBackground = TextPrimary,
    surface = surface,
    onSurface = TextPrimary,
    surfaceVariant = surfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorderLight,
    outlineVariant = primaryAccent.copy(alpha = 0.32f),
    error = NeonDanger,
    onError = Color.White
)

private val XfloxShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun XfloxTheme(
    appThemeId: String = XfloxAppTheme.CYBER_NEON.id,
    customWallpaperPath: String = "",
    wallpaperDimAlpha: Float = 0.45f,
    wallpaperBlurDp: Float = 0f,
    content: @Composable () -> Unit
) {
    val palette = XfloxAppTheme.fromId(appThemeId)
    val wallpaperState = XfloxWallpaperState(
        path = customWallpaperPath,
        dimAlpha = wallpaperDimAlpha.coerceIn(0.15f, 0.85f),
        blurDp = wallpaperBlurDp.coerceIn(0f, 24f)
    )
    CompositionLocalProvider(
        LocalXfloxThemePalette provides palette,
        LocalXfloxWallpaperState provides wallpaperState
    ) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = XfloxTypography,
            shapes = XfloxShapes,
            content = content
        )
    }
}

