package com.arshfaris.xflox.model

import androidx.compose.ui.graphics.Color

/**
 * Snapchat-style real-time AR face tracking lenses powered by on-device ML Kit Face Detection.
 */
enum class ArFaceFilter(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val accentColor: Color,
    val badgeTop: Color,
    val badgeBottom: Color,
    val requiresBitmapWarp: Boolean = false
) {
    NONE(
        displayName = "No Lens",
        shortLabel = "Off",
        description = "Clean camera without AR face tracking",
        accentColor = Color(0xFF00F2FF),
        badgeTop = Color(0xFF64748B),
        badgeBottom = Color(0xFF1E293B)
    ),
    CUTE_PUPPY(
        displayName = "Puppy Ears",
        shortLabel = "Puppy",
        description = "Animated floppy ears, button nose & playful tongue",
        accentColor = Color(0xFFFFB74D),
        badgeTop = Color(0xFFFFCC80),
        badgeBottom = Color(0xFF8D6E63)
    ),
    CYBER_VISOR(
        displayName = "Cyber Visor",
        shortLabel = "Cyber",
        description = "Neon cyberpunk visor & head-tracked holo crown",
        accentColor = Color(0xFF00F5FF),
        badgeTop = Color(0xFF00F5FF),
        badgeBottom = Color(0xFFFF007F)
    ),
    HEART_CROWN(
        displayName = "Heart Crown",
        shortLabel = "Hearts",
        description = "Floating pink hearts halo & soft rose cheek blush",
        accentColor = Color(0xFFFF4D9D),
        badgeTop = Color(0xFFFF80AB),
        badgeBottom = Color(0xFFAD1457)
    ),
    SPARKLE_GLAM(
        displayName = "Sparkle Glam",
        shortLabel = "Glam",
        description = "Luminous beauty glow & twinkling eye sparkles",
        accentColor = Color(0xFFFFD54F),
        badgeTop = Color(0xFFFFF8E1),
        badgeBottom = Color(0xFFB45309)
    ),
    BIG_EYES(
        displayName = "Big Eyes",
        shortLabel = "Warp",
        description = "Real-time comic big-eye bulge & warp lens",
        accentColor = Color(0xFFC084FC),
        badgeTop = Color(0xFFE9D5FF),
        badgeBottom = Color(0xFF6D28D9),
        requiresBitmapWarp = true
    ),
    BUTTERFLY_CROWN(
        displayName = "Golden Butterfly Crown",
        shortLabel = "Butterfly",
        description = "Flapping golden butterflies in a luminous royal tiara",
        accentColor = Color(0xFFFFD54F),
        badgeTop = Color(0xFFFFF59D),
        badgeBottom = Color(0xFFB45309)
    ),
    ANIME_FACE(
        displayName = "Anime Face",
        shortLabel = "Anime",
        description = "Glossy cel-shaded anime eyes, hatched blush & comic sparkle",
        accentColor = Color(0xFFF472B6),
        badgeTop = Color(0xFFFBCFE8),
        badgeBottom = Color(0xFF7C3AED)
    ),
    DEVIL_HORNS(
        displayName = "Neon Devil Horns",
        shortLabel = "Devil",
        description = "Glowing neon crimson devil horns, embers & fiery glint",
        accentColor = Color(0xFFFF2E63),
        badgeTop = Color(0xFFFF4D6D),
        badgeBottom = Color(0xFF4A0420)
    ),
    FLOWER_CROWN(
        displayName = "3D Flower Crown",
        shortLabel = "Flowers",
        description = "Lush 3D botanical wreath with roses, daisies & drifting petals",
        accentColor = Color(0xFFFB7185),
        badgeTop = Color(0xFFFDA4AF),
        badgeBottom = Color(0xFF0F766E)
    ),
    THUG_LIFE_SHADES(
        displayName = "Pixel Thug Life Shades",
        shortLabel = "Thug",
        description = "Iconic 8-bit pixel sunglasses with animated boss glint",
        accentColor = Color(0xFFE2E8F0),
        badgeTop = Color(0xFF334155),
        badgeBottom = Color(0xFF020617)
    ),
    AVIATOR_SHADES(
        displayName = "Sunglasses",
        shortLabel = "Shades",
        description = "Sleek mirrored aviator sunglasses with animated lens glare",
        accentColor = Color(0xFF38BDF8),
        badgeTop = Color(0xFF0EA5E9),
        badgeBottom = Color(0xFF0F172A)
    ),
    CUTE_CAT(
        displayName = "Cute Cat Ears",
        shortLabel = "Cat",
        description = "Velvet cat ears, twitching whiskers & pink nose",
        accentColor = Color(0xFFF472B6),
        badgeTop = Color(0xFFFBCFE8),
        badgeBottom = Color(0xFF831843)
    ),
    NEON_CROWN(
        displayName = "Neon Crown",
        shortLabel = "Crown",
        description = "Glowing electric royal crown with floating prism gems",
        accentColor = Color(0xFF00F5FF),
        badgeTop = Color(0xFF22D3EE),
        badgeBottom = Color(0xFFA21CAF)
    ),
    PARTY_GLASSES(
        displayName = "Party Glasses",
        shortLabel = "Party",
        description = "Neon retro disco shutter shades & drifting confetti sparkles",
        accentColor = Color(0xFFFACC15),
        badgeTop = Color(0xFFF43F5E),
        badgeBottom = Color(0xFF7C3AED)
    ),
    NEON_MASK(
        displayName = "Masquerade Mask",
        shortLabel = "Mask",
        description = "Sculpted cyber masquerade mask synced to facial expressions",
        accentColor = Color(0xFFC084FC),
        badgeTop = Color(0xFFA855F7),
        badgeBottom = Color(0xFF0F172A)
    )
}
