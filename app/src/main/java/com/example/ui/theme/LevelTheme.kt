package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LevelPalette(
    val tierName: String,
    val primary: Color,
    val glow: Color,
    val border: Color,
    val iceHighlight: Color,
    val abyss: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val cleared: Color,
    val moteColor: Color,
    val isShadowMonarch: Boolean = false,
)

object LevelThemes {
    val AwakenedCyan = LevelPalette(
        tierName = "Awakened Blue",
        primary = Color(0xFF00D2FF),
        glow = Color(0xFF38BDF8),
        border = Color(0xFF0EA5E9),
        iceHighlight = Color(0xFFE0F2FE),
        abyss = Color(0xFF030B1A),
        surface = Color(0xFF061326),
        surfaceElevated = Color(0xFF0A1D38),
        cleared = Color(0xFF2DD4BF),
        moteColor = Color(0xFF38BDF8),
    )

    val VanguardTeal = LevelPalette(
        tierName = "Vanguard Teal",
        primary = Color(0xFF14F1C9),
        glow = Color(0xFF2DD4BF),
        border = Color(0xFF0D9488),
        iceHighlight = Color(0xFFCCFBF1),
        abyss = Color(0xFF021113),
        surface = Color(0xFF052024),
        surfaceElevated = Color(0xFF083238),
        cleared = Color(0xFF38BDF8),
        moteColor = Color(0xFF2DD4BF),
    )

    val StrikerCobalt = LevelPalette(
        tierName = "Striker Cobalt",
        primary = Color(0xFF3B82F6),
        glow = Color(0xFF60A5FA),
        border = Color(0xFF2563EB),
        iceHighlight = Color(0xFFDBEAFE),
        abyss = Color(0xFF04091B),
        surface = Color(0xFF0A1536),
        surfaceElevated = Color(0xFF11214F),
        cleared = Color(0xFF38BDF8),
        moteColor = Color(0xFF60A5FA),
    )

    val MonarchGold = LevelPalette(
        tierName = "Monarch Gold",
        primary = Color(0xFFF59E0B),
        glow = Color(0xFFFACC15),
        border = Color(0xFFD97706),
        iceHighlight = Color(0xFFFEF3C7),
        abyss = Color(0xFF120B02),
        surface = Color(0xFF241705),
        surfaceElevated = Color(0xFF362208),
        cleared = Color(0xFF4ADE80),
        moteColor = Color(0xFFFACC15),
    )

    val ApexCrimson = LevelPalette(
        tierName = "Apex Crimson",
        primary = Color(0xFFF43F5E),
        glow = Color(0xFFFB7185),
        border = Color(0xFFE11D48),
        iceHighlight = Color(0xFFFFE4E6),
        abyss = Color(0xFF14040A),
        surface = Color(0xFF280915),
        surfaceElevated = Color(0xFF3B0E20),
        cleared = Color(0xFF2DD4BF),
        moteColor = Color(0xFFFB7185),
    )

    // Level 100+ Solo Leveling Shadow Monarch Glowing Purple
    val ShadowMonarchPurple = LevelPalette(
        tierName = "Shadow Monarch",
        primary = Color(0xFFA855F7),
        glow = Color(0xFFC084FC),
        border = Color(0xFF9333EA),
        iceHighlight = Color(0xFFF3E8FF),
        abyss = Color(0xFF0B0218),
        surface = Color(0xFF190730),
        surfaceElevated = Color(0xFF290C4C),
        cleared = Color(0xFFD8B4FE),
        moteColor = Color(0xFFC084FC),
        isShadowMonarch = true,
    )

    fun forLevel(level: Int): LevelPalette = when {
        level >= 100 -> ShadowMonarchPurple
        level >= 75 -> ApexCrimson
        level >= 50 -> MonarchGold
        level >= 25 -> StrikerCobalt
        level >= 10 -> VanguardTeal
        else -> AwakenedCyan
    }
}

val LocalLevelPalette = staticCompositionLocalOf { LevelThemes.AwakenedCyan }
