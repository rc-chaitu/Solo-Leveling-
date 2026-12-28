package com.example.ui.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import kotlin.math.roundToInt

enum class WindowSizeBucket {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

@Immutable
data class ResponsiveMetrics(
    val windowWidth: Dp = 390.dp,
    val windowHeight: Dp = 844.dp,
    val sizeBucket: WindowSizeBucket = WindowSizeBucket.COMPACT,
    val isLandscape: Boolean = false,
    val isNarrowSplit: Boolean = false,
    val isShortHeight: Boolean = false,
    val scaleFactor: Float = 1f,
    val contentWidthFraction: Float = 0.94f,
    val horizontalPadding: Dp = 14.dp,
    val verticalPadding: Dp = 10.dp,
    val sectionSpacing: Dp = 14.dp,
    val cardPadding: Dp = 16.dp,
    val useNavigationRail: Boolean = false,
    val useTwoPane: Boolean = false,
    val useTwoColumnGrid: Boolean = false,
) {
    /** Smoothly scales a base dp value relative to window size without exceeding comfortable bounds. */
    fun scaledDp(base: Float): Dp = (base * scaleFactor).dp

    /** Smoothly scales a base sp value while still honoring system font scale. */
    fun scaledSp(base: Float): TextUnit = (base * scaleFactor.coerceIn(0.88f, 1.18f)).sp

    companion object {
        fun fromConstraints(maxWidth: Dp, maxHeight: Dp): ResponsiveMetrics {
            val widthVal = maxWidth.value.coerceAtLeast(240f)
            val heightVal = maxHeight.value.coerceAtLeast(320f)
            val bucket = when {
                maxWidth >= 840.dp -> WindowSizeBucket.EXPANDED
                maxWidth >= 600.dp -> WindowSizeBucket.MEDIUM
                else -> WindowSizeBucket.COMPACT
            }
            val isLandscape = widthVal > heightVal
            val isNarrowSplit = maxWidth < 340.dp
            val isShortHeight = maxHeight < 520.dp

            // Dynamic scale anchored at a typical 390dp phone width, clamped smoothly for split-screen & tablets
            val rawScale = when (bucket) {
                WindowSizeBucket.COMPACT -> widthVal / 390f
                WindowSizeBucket.MEDIUM -> 1.04f + ((widthVal - 600f) / 240f) * 0.08f
                WindowSizeBucket.EXPANDED -> 1.12f + ((widthVal - 840f) / 480f) * 0.12f
            }
            val scale = rawScale.coerceIn(0.84f, 1.24f)

            // Percentage width tuned per window class so content flows naturally without hard pixel caps
            val widthFraction = when {
                bucket == WindowSizeBucket.EXPANDED -> 0.94f
                bucket == WindowSizeBucket.MEDIUM -> 0.86f
                isNarrowSplit -> 0.96f
                else -> 0.94f
            }

            val hPad = (widthVal * when {
                isNarrowSplit -> 0.025f
                bucket == WindowSizeBucket.COMPACT -> 0.032f
                bucket == WindowSizeBucket.MEDIUM -> 0.028f
                else -> 0.022f
            }).coerceIn(8f, 32f).dp

            val vPad = if (isShortHeight) 8.dp else (12f * scale.coerceAtMost(1.15f)).dp
            val spacing = if (isShortHeight) 10.dp else (13f * scale.coerceAtMost(1.15f)).dp
            val cardPad = if (isNarrowSplit) 12.dp else (16f * scale.coerceAtMost(1.18f)).dp

            return ResponsiveMetrics(
                windowWidth = maxWidth,
                windowHeight = maxHeight,
                sizeBucket = bucket,
                isLandscape = isLandscape,
                isNarrowSplit = isNarrowSplit,
                isShortHeight = isShortHeight,
                scaleFactor = scale,
                contentWidthFraction = widthFraction,
                horizontalPadding = hPad,
                verticalPadding = vPad,
                sectionSpacing = spacing,
                cardPadding = cardPad,
                useNavigationRail = maxWidth >= 600.dp,
                useTwoPane = maxWidth >= 840.dp || (isLandscape && maxWidth >= 700.dp),
                useTwoColumnGrid = maxWidth >= 600.dp,
            )
        }
    }
}

val LocalResponsiveMetrics = staticCompositionLocalOf { ResponsiveMetrics() }

/**
 * Convenience modifier applying a fluid percentage width based on the live window container.
 */
@Composable
fun Modifier.responsiveWidth(fraction: Float? = null): Modifier {
    val metrics = LocalResponsiveMetrics.current
    val resolved = (fraction ?: metrics.contentWidthFraction).coerceIn(0.4f, 1f)
    return this.fillMaxWidth(resolved)
}

/**
 * Simple balanced two-column row layout for responsive grids inside scrollable Column containers.
 */
@Composable
fun ResponsiveEqualGrid(
    columns: Int,
    horizontalSpacing: Dp,
    verticalSpacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(0, 0) {}
        }
        val cols = columns.coerceAtLeast(1)
        val hGapPx = horizontalSpacing.roundToPx()
        val vGapPx = verticalSpacing.roundToPx()
        val totalGap = hGapPx * (cols - 1)
        val boundedWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 1080
        val itemWidth = ((boundedWidth - totalGap).coerceAtLeast(0)) / cols
        val itemConstraints = constraints.copy(
            minWidth = itemWidth,
            maxWidth = itemWidth,
            minHeight = 0,
        )
        val placeables = measurables.map { it.measure(itemConstraints) }

        val rows = (placeables.size + cols - 1) / cols
        val rowHeights = IntArray(rows) { row ->
            var maxH = 0
            for (c in 0 until cols) {
                val idx = row * cols + c
                if (idx < placeables.size) {
                    maxH = maxOf(maxH, placeables[idx].height)
                }
            }
            maxH
        }
        val totalHeight = rowHeights.sum() + vGapPx * (rows - 1).coerceAtLeast(0)

        layout(boundedWidth, totalHeight) {
            var y = 0
            for (row in 0 until rows) {
                var x = 0
                for (c in 0 until cols) {
                    val idx = row * cols + c
                    if (idx < placeables.size) {
                        placeables[idx].placeRelative(x, y)
                        x += itemWidth + hGapPx
                    }
                }
                y += rowHeights[row] + vGapPx
            }
        }
    }
}
