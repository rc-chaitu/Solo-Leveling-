package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val OrbitronFontFamily = FontFamily(
    Font(R.font.orbitron, FontWeight.Normal),
    Font(R.font.orbitron, FontWeight.Medium),
    Font(R.font.orbitron, FontWeight.Bold),
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

fun buildScaledTypography(scaleFactor: Float = 1f): Typography {
    val s = scaleFactor.coerceIn(0.88f, 1.18f)
    return Typography(
        displaySmall = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (26f * s).sp,
            lineHeight = (32f * s).sp,
            letterSpacing = (2.2f * s).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * s).sp,
            lineHeight = (28f * s).sp,
            letterSpacing = (1.8f * s).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (18f * s).sp,
            lineHeight = (24f * s).sp,
            letterSpacing = (1.4f * s).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = OrbitronFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = (1.1f * s).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = 0.2.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = 0.4.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (16f * s).sp,
            lineHeight = (23f * s).sp,
            letterSpacing = 0.15.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = 0.15.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = 0.25.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (14f * s).sp,
            lineHeight = (18f * s).sp,
            letterSpacing = 0.5.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = 0.5.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = 0.4.sp,
        ),
    )
}

val SystemQuestTypography = buildScaledTypography(1f)
