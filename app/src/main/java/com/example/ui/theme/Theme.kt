package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

val SystemQuestShapes = Shapes(
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
)

@Composable
fun SystemQuestTheme(
    playerLevel: Int = 1,
    scaleFactor: Float = 1f,
    content: @Composable () -> Unit,
) {
    val palette = LevelThemes.forLevel(playerLevel)
    val scaledTypography = androidx.compose.runtime.remember(scaleFactor) {
        buildScaledTypography(scaleFactor)
    }
    val dynamicScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = VoidBlack,
        primaryContainer = palette.surfaceElevated,
        onPrimaryContainer = palette.iceHighlight,
        secondary = palette.glow,
        onSecondary = VoidBlack,
        secondaryContainer = palette.surface,
        onSecondaryContainer = palette.iceHighlight,
        tertiary = palette.cleared,
        onTertiary = VoidBlack,
        tertiaryContainer = ClearedTealDark,
        onTertiaryContainer = palette.cleared,
        background = palette.abyss,
        onBackground = palette.iceHighlight,
        surface = palette.surface,
        onSurface = palette.iceHighlight,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = SteelBlue,
        outline = palette.border,
        outlineVariant = palette.glow.copy(alpha = 0.22f),
        error = PenaltyCrimson,
        onError = PureFrost,
        errorContainer = PenaltySurface,
        onErrorContainer = PenaltyCrimsonGlow,
    )

    CompositionLocalProvider(LocalLevelPalette provides palette) {
        MaterialTheme(
            colorScheme = dynamicScheme,
            typography = scaledTypography,
            shapes = SystemQuestShapes,
            content = content,
        )
    }
}
