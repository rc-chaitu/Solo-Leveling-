package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.DailyQuest
import com.example.data.HunterRank
import com.example.data.QuestMath
import com.example.data.RewardSummary
import com.example.data.UserProfile
import com.example.ui.layout.LocalResponsiveMetrics
import com.example.ui.layout.ResponsiveEqualGrid
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.PenaltySurface
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack
import kotlin.math.PI
import kotlin.math.roundToLong
import kotlin.math.sin

private data class ManaParticle(
    val xFraction: Float,
    val phaseOffset: Float,
    val speed: Float,
    val radiusDp: Float,
    val alphaBase: Float,
)

/**
 * Pure live animated Solo Leveling system backdrop driven automatically by LocalLevelPalette
 * and dynamically sized from DrawScope dimensions so resizing never clips or distorts.
 */
@Composable
fun HudBackground(
    penaltyMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalLevelPalette.current
    val transition = rememberInfiniteTransition(label = "liveSystemBg")

    val flowPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flowPhase",
    )
    val particleClock by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particleClock",
    )
    val scanProgress by transition.animateFloat(
        initialValue = -0.15f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scanProgress",
    )
    val corePulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "corePulse",
    )

    val primaryGlow by animateColorAsState(
        targetValue = if (penaltyMode) PenaltyCrimson else palette.primary,
        animationSpec = tween(600),
        label = "bgPrimaryGlow",
    )
    val secondaryGlow by animateColorAsState(
        targetValue = if (penaltyMode) PenaltyCrimsonGlow else palette.glow,
        animationSpec = tween(600),
        label = "bgSecondaryGlow",
    )
    val abyssColor by animateColorAsState(
        targetValue = if (penaltyMode) Color(0xFF140307) else palette.abyss,
        animationSpec = tween(600),
        label = "bgAbyss",
    )

    val particles = remember {
        val count = 28
        List(count) { i ->
            val seed = (i * 37 + 13) % 100
            ManaParticle(
                xFraction = ((i * 29 + 7) % 94 + 3) / 100f,
                phaseOffset = (seed / 100f),
                speed = 0.65f + (i % 5) * 0.16f,
                radiusDp = 1.2f + (i % 4) * 0.85f,
                alphaBase = 0.25f + (i % 3) * 0.18f,
            )
        }
    }

    Box(modifier = modifier.fillMaxSize().background(VoidBlack)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        VoidBlack,
                        abyssColor,
                        abyssColor.copy(alpha = 0.92f),
                        VoidBlack,
                    )
                )
            )

            val auraAlpha = if (palette.isShadowMonarch && !penaltyMode) 0.24f else 0.15f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = auraAlpha * corePulse),
                        secondaryGlow.copy(alpha = auraAlpha * 0.35f * corePulse),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = maxOf(w, h) * 0.7f,
                ),
                center = Offset(w * 0.5f, h * 0.42f),
                radius = maxOf(w, h) * 0.7f,
            )

            // Responsive grid spacing scaled to container width
            val gridSpacing = (w / 10f).coerceIn(32.dp.toPx(), 64.dp.toPx())
            val yScroll = (particleClock * gridSpacing * 2f) % gridSpacing
            val gridColor = primaryGlow.copy(alpha = if (palette.isShadowMonarch) 0.08f else 0.055f)
            var x = 0f
            while (x <= w) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.7.dp.toPx())
                x += gridSpacing
            }
            var y = -gridSpacing + yScroll
            while (y <= h + gridSpacing) {
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.7.dp.toPx())
                y += gridSpacing
            }

            // Flowing side plasma ribbons scaled proportionally to window width
            val steps = 28
            val waveAmp = (w * 0.045f).coerceIn(10.dp.toPx(), 36.dp.toPx())
            val leftPath = Path()
            val rightPath = Path()
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val py = t * h
                val waveL = sin(t * 5.2f + flowPhase) * waveAmp +
                    sin(t * 10.5f - flowPhase * 1.4f) * (waveAmp * 0.38f)
                val waveR = sin(t * 4.8f - flowPhase + 1.2f) * waveAmp +
                    sin(t * 9.5f + flowPhase * 1.3f) * (waveAmp * 0.38f)
                val lx = 4.dp.toPx() + waveL.coerceAtLeast(-2.dp.toPx())
                val rx = w - 4.dp.toPx() - waveR.coerceAtLeast(-2.dp.toPx())
                if (i == 0) {
                    leftPath.moveTo(lx, py)
                    rightPath.moveTo(rx, py)
                } else {
                    leftPath.lineTo(lx, py)
                    rightPath.lineTo(rx, py)
                }
            }
            val waveAlpha = if (palette.isShadowMonarch && !penaltyMode) 0.28f else 0.20f
            drawPath(leftPath, color = primaryGlow.copy(alpha = waveAlpha * corePulse), style = Stroke(width = 14.dp.toPx()))
            drawPath(leftPath, color = secondaryGlow.copy(alpha = waveAlpha * 1.4f), style = Stroke(width = 2.4.dp.toPx()))
            drawPath(rightPath, color = primaryGlow.copy(alpha = waveAlpha * corePulse), style = Stroke(width = 14.dp.toPx()))
            drawPath(rightPath, color = secondaryGlow.copy(alpha = waveAlpha * 1.4f), style = Stroke(width = 2.4.dp.toPx()))

            // Sweeping horizontal hologram scanline
            val scanY = scanProgress * h
            val scanHalf = (h * 0.06f).coerceIn(28.dp.toPx(), 64.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        secondaryGlow.copy(alpha = 0.08f),
                        primaryGlow.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    startY = scanY - scanHalf,
                    endY = scanY + scanHalf,
                ),
                topLeft = Offset(0f, scanY - scanHalf),
                size = Size(w, scanHalf * 2f),
            )

            particles.forEach { p ->
                val rawProgress = (particleClock * p.speed + p.phaseOffset) % 1f
                val py = h * (1f - rawProgress)
                val drift = sin(flowPhase + p.phaseOffset * 12f) * (w * 0.025f).coerceAtMost(14.dp.toPx())
                val px = p.xFraction * w + drift
                val edgeFade = sin(rawProgress * PI).toFloat().coerceIn(0f, 1f)
                val r = p.radiusDp.dp.toPx()
                val c = if (palette.isShadowMonarch && !penaltyMode) palette.moteColor else secondaryGlow
                drawCircle(
                    color = primaryGlow.copy(alpha = p.alphaBase * 0.4f * edgeFade),
                    radius = r * 2.8f,
                    center = Offset(px, py),
                )
                drawCircle(
                    color = c.copy(alpha = p.alphaBase * edgeFade),
                    radius = r,
                    center = Offset(px, py),
                )
            }
        }
        content()
    }
}

/**
 * Custom Canvas holographic chamfered window with percentage-derived chamfers and dynamic glow.
 */
@Composable
fun ChamferedHudFrame(
    penaltyMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalLevelPalette.current
    val transition = rememberInfiniteTransition(label = "hudPulse")
    val pulse by transition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowAlpha",
    )

    val primaryGlow by animateColorAsState(
        targetValue = if (penaltyMode) PenaltyCrimson else palette.primary,
        animationSpec = tween(450),
        label = "primaryGlow",
    )
    val accentGlow by animateColorAsState(
        targetValue = if (penaltyMode) PenaltyCrimsonGlow else palette.glow,
        animationSpec = tween(450),
        label = "accentGlow",
    )
    val fillTint by animateColorAsState(
        targetValue = if (penaltyMode) PenaltySurface.copy(alpha = 0.88f) else palette.surface.copy(alpha = 0.86f),
        animationSpec = tween(450),
        label = "fillTint",
    )

    Box(
        modifier = modifier
            .drawBehind {
                val w = size.width
                val h = size.height
                val chamfer = (w * 0.055f).coerceIn(12.dp.toPx(), 24.dp.toPx()).coerceAtMost(h * 0.2f)
                val railInset = 5.dp.toPx()

                val outerPath = Path().apply {
                    moveTo(railInset + chamfer, 10.dp.toPx())
                    lineTo(w - railInset - chamfer, 10.dp.toPx())
                    lineTo(w - railInset, 10.dp.toPx() + chamfer)
                    lineTo(w - railInset, h - 10.dp.toPx() - chamfer)
                    lineTo(w - railInset - chamfer, h - 10.dp.toPx())
                    lineTo(railInset + chamfer, h - 10.dp.toPx())
                    lineTo(railInset, h - 10.dp.toPx() - chamfer)
                    lineTo(railInset, 10.dp.toPx() + chamfer)
                    close()
                }

                drawPath(path = outerPath, color = fillTint)

                val extraAura = if (palette.isShadowMonarch && !penaltyMode) 1.35f else 1f
                drawPath(
                    path = outerPath,
                    color = primaryGlow.copy(alpha = (0.16f * pulse * extraAura).coerceAtMost(0.32f)),
                    style = Stroke(width = 11.dp.toPx()),
                )
                drawPath(
                    path = outerPath,
                    color = primaryGlow.copy(alpha = (0.40f * pulse * extraAura).coerceAtMost(0.65f)),
                    style = Stroke(width = 4.5.dp.toPx()),
                )
                drawPath(
                    path = outerPath,
                    color = accentGlow.copy(alpha = 0.94f),
                    style = Stroke(width = 1.8.dp.toPx()),
                )

                val pad = (w * 0.028f).coerceIn(8.dp.toPx(), 13.dp.toPx())
                val innerChamfer = (chamfer * 0.65f).coerceAtMost(h * 0.14f)
                val innerPath = Path().apply {
                    moveTo(pad + innerChamfer, 19.dp.toPx())
                    lineTo(w - pad - innerChamfer, 19.dp.toPx())
                    lineTo(w - pad, 19.dp.toPx() + innerChamfer)
                    lineTo(w - pad, h - 19.dp.toPx() - innerChamfer)
                    lineTo(w - pad - innerChamfer, h - 19.dp.toPx())
                    lineTo(pad + innerChamfer, h - 19.dp.toPx())
                    lineTo(pad, h - 19.dp.toPx() - innerChamfer)
                    lineTo(pad, 19.dp.toPx() + innerChamfer)
                    close()
                }
                drawPath(
                    path = innerPath,
                    color = accentGlow.copy(alpha = 0.36f),
                    style = Stroke(width = 1.dp.toPx()),
                )

                val railTop = h * 0.2f
                val railBottom = h * 0.8f
                drawLine(
                    color = primaryGlow.copy(alpha = 0.88f * pulse),
                    start = Offset(2.dp.toPx(), railTop),
                    end = Offset(2.dp.toPx(), railBottom),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = primaryGlow.copy(alpha = 0.88f * pulse),
                    start = Offset(w - 2.dp.toPx(), railTop),
                    end = Offset(w - 2.dp.toPx(), railBottom),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                val cx = w / 2f
                val crestPath = Path().apply {
                    moveTo(cx, 0f)
                    lineTo(cx + 8.dp.toPx(), 10.dp.toPx())
                    lineTo(cx, 17.dp.toPx())
                    lineTo(cx - 8.dp.toPx(), 10.dp.toPx())
                    close()
                }
                drawPath(path = crestPath, color = VoidBlack)
                drawPath(
                    path = crestPath,
                    color = accentGlow.copy(alpha = 0.96f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                drawLine(
                    color = primaryGlow.copy(alpha = 0.75f * pulse),
                    start = Offset(cx - 18.dp.toPx(), 5.dp.toPx()),
                    end = Offset(cx - 11.dp.toPx(), 14.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = primaryGlow.copy(alpha = 0.75f * pulse),
                    start = Offset(cx + 18.dp.toPx(), 5.dp.toPx()),
                    end = Offset(cx + 11.dp.toPx(), 14.dp.toPx()),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            .padding(top = 12.dp, bottom = 12.dp, start = 4.dp, end = 4.dp),
        content = content,
    )
}

@Composable
fun HudAlertBadge(
    penaltyMode: Boolean,
    size: Dp = 40.dp,
) {
    val palette = LocalLevelPalette.current
    val accent = if (penaltyMode) PenaltyCrimson else palette.iceHighlight
    val glow = if (penaltyMode) PenaltyCrimson else palette.primary

    Box(
        modifier = Modifier
            .size(size)
            .border(1.dp, glow.copy(alpha = 0.65f), CutCornerShape(2.dp))
            .background(VoidBlack.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.72f)
                .border(2.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "!",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.42f).sp,
                ),
                color = accent,
            )
        }
    }
}

@Composable
fun HudCheckboxVisual(
    checked: Boolean,
    penaltyMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val borderColor by animateColorAsState(
        targetValue = when {
            checked -> palette.cleared
            penaltyMode -> PenaltyCrimsonGlow
            else -> palette.iceHighlight.copy(alpha = 0.85f)
        },
        animationSpec = tween(220),
        label = "checkboxBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (checked) palette.cleared.copy(alpha = 0.24f) else Color.Transparent,
        animationSpec = tween(220),
        label = "checkboxBg",
    )

    Box(
        modifier = modifier
            .size(20.dp)
            .background(bgColor, CutCornerShape(3.dp))
            .border(1.6.dp, borderColor, CutCornerShape(3.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Objective complete",
                tint = palette.cleared,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
fun HudProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color? = null,
    trackColor: Color = Color(0x331E3A5F),
    height: Dp = 8.dp,
) {
    val palette = LocalLevelPalette.current
    val barColor = color ?: palette.primary
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
        label = "hudProgress",
    )
    val shimmerTransition = rememberInfiniteTransition(label = "barShimmer")
    val shimmerPos by shimmerTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerPos",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val radius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        drawRoundRect(color = trackColor, cornerRadius = radius)
        if (animated > 0.005f) {
            val fillWidth = (size.width * animated).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(barColor.copy(alpha = 0.74f), barColor, palette.iceHighlight.copy(alpha = 0.92f))
                ),
                size = Size(fillWidth, size.height),
                cornerRadius = radius,
            )
            val gleamCenter = fillWidth * shimmerPos
            val gleamHalf = (fillWidth * 0.22f).coerceAtLeast(14.dp.toPx())
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                    startX = (gleamCenter - gleamHalf).coerceIn(0f, fillWidth),
                    endX = (gleamCenter + gleamHalf).coerceIn(0f, fillWidth),
                ),
                size = Size(fillWidth, size.height),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
fun HorizontalRepScroller(
    value: Long,
    maxTarget: Long,
    step: Long = 5L,
    completed: Boolean,
    penaltyMode: Boolean,
    testTagPrefix: String,
    onValueChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val safeMax = maxTarget.coerceAtLeast(1L)
    val clamped = value.coerceIn(0L, safeMax)
    val fraction = clamped.toFloat() / safeMax.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
        label = "scrollerFraction",
    )
    val accent = when {
        completed -> palette.cleared
        penaltyMode -> PenaltyCrimsonGlow
        else -> palette.primary
    }

    val currentOnChange by rememberUpdatedState(onValueChange)

    fun mapOffsetToValue(xPx: Float, widthPx: Float): Long {
        if (widthPx <= 0f) return clamped
        val ratio = (xPx / widthPx).coerceIn(0f, 1f)
        return (ratio * safeMax).roundToLong().coerceIn(0L, safeMax)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IconButton(
            onClick = { currentOnChange((clamped - step).coerceIn(0L, safeMax)) },
            enabled = clamped > 0L,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = SteelBlue,
                disabledContentColor = SteelBlue.copy(alpha = 0.25f),
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("${testTagPrefix}_minus"),
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = "Decrease reps by $step",
                modifier = Modifier.size(20.dp),
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .pointerInput(safeMax) {
                    detectTapGestures { offset ->
                        currentOnChange(mapOffsetToValue(offset.x, size.width.toFloat()))
                    }
                }
                .pointerInput(safeMax) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        currentOnChange(mapOffsetToValue(change.position.x, size.width.toFloat()))
                    }
                }
                .testTag("${testTagPrefix}_scroller"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h * 0.56f
                val trackH = 6.dp.toPx()

                drawRoundRect(
                    color = palette.border.copy(alpha = 0.24f),
                    topLeft = Offset(0f, midY - trackH / 2f),
                    size = Size(w, trackH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )

                val tickCount = (w / 14.dp.toPx()).toInt().coerceIn(10, 28)
                for (i in 0..tickCount) {
                    val tx = (i / tickCount.toFloat()) * w
                    val isMajor = i % 5 == 0
                    val tickH = if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                    val tickActive = tx <= w * animatedFraction
                    drawLine(
                        color = if (tickActive) accent.copy(alpha = 0.9f) else SteelBlue.copy(alpha = 0.32f),
                        start = Offset(tx, midY - tickH - 5.dp.toPx()),
                        end = Offset(tx, midY - 5.dp.toPx()),
                        strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                val fillW = (w * animatedFraction).coerceAtLeast(0f)
                if (fillW > 1f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(accent.copy(alpha = 0.65f), accent, palette.iceHighlight)
                        ),
                        topLeft = Offset(0f, midY - trackH / 2f),
                        size = Size(fillW, trackH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                }

                val thumbX = fillW.coerceIn(7.dp.toPx(), (w - 7.dp.toPx()).coerceAtLeast(7.dp.toPx()))
                drawCircle(
                    color = accent.copy(alpha = 0.32f),
                    radius = 12.dp.toPx(),
                    center = Offset(thumbX, midY),
                )
                drawCircle(
                    color = VoidBlack,
                    radius = 7.dp.toPx(),
                    center = Offset(thumbX, midY),
                )
                drawCircle(
                    color = palette.iceHighlight,
                    radius = 7.dp.toPx(),
                    center = Offset(thumbX, midY),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        IconButton(
            onClick = { currentOnChange((clamped + step).coerceIn(0L, safeMax)) },
            enabled = clamped < safeMax,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = accent,
                disabledContentColor = SteelBlue.copy(alpha = 0.25f),
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("${testTagPrefix}_plus"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Increase reps by $step",
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Solo Leveling "Start Daily Quest" arrival portal shown before entering the daily quest screen.
 */
@Composable
fun StartDailyQuestPortal(
    profile: UserProfile,
    quest: DailyQuest,
    onStartQuest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current
    val pulseTransition = rememberInfiniteTransition(label = "portalPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ringScale",
    )

    val ringSize = if (metrics.isShortHeight) 82.dp else metrics.scaledDp(108f).coerceIn(82.dp, 132.dp)
    val badgeSize = (ringSize * 0.48f).coerceIn(42.dp, 64.dp)
    val quotaColumns = if (metrics.windowWidth >= 600.dp) 4 else 2

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChamferedHudFrame(
            penaltyMode = quest.penaltyActive,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = metrics.cardPadding * 1.2f, vertical = if (metrics.isShortHeight) 20.dp else 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = palette.primary.copy(alpha = 0.14f),
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = "LV.${profile.level}  ·  ${palette.tierName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                        ),
                        color = palette.iceHighlight,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                Spacer(modifier = Modifier.height(if (metrics.isShortHeight) 14.dp else 22.dp))

                Box(
                    modifier = Modifier.size(ringSize),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val r = (size.minDimension / 2f) * 0.9f * ringScale
                        drawCircle(color = palette.primary.copy(alpha = 0.16f), radius = r)
                        drawCircle(color = palette.glow.copy(alpha = 0.72f), radius = r, style = Stroke(width = 2.dp.toPx()))
                        drawCircle(color = palette.primary.copy(alpha = 0.45f), radius = r * 0.74f, style = Stroke(width = 1.2.dp.toPx()))
                    }
                    HudAlertBadge(penaltyMode = quest.penaltyActive, size = badgeSize)
                }

                Spacer(modifier = Modifier.height(if (metrics.isShortHeight) 12.dp else 20.dp))

                Text(
                    text = if (quest.penaltyActive) "PENALTY WARNING" else "NOTIFICATION",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (quest.penaltyActive) PenaltyCrimsonGlow else palette.primary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (quest.penaltyActive) "PENALTY ZONE ACTIVE" else "DAILY QUEST ARRIVED",
                    style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 1.2.sp),
                    color = palette.iceHighlight,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "[Daily Quest: Strength Training has arrived.]\nWill you accept today's mission?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SteelBlue,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                )

                Spacer(modifier = Modifier.height(if (metrics.isShortHeight) 14.dp else 20.dp))

                ResponsiveEqualGrid(
                    columns = quotaColumns,
                    horizontalSpacing = 8.dp,
                    verticalSpacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    HudMetricChip("Push-ups", quest.targetPushUps.toString(), palette.primary)
                    HudMetricChip("Sit-ups", quest.targetSitUps.toString(), palette.primary)
                    HudMetricChip("Squats", quest.targetSquats.toString(), palette.primary)
                    HudMetricChip("Run / Steps", QuestMath.formatMetersAsKm(quest.targetRunMeters), palette.cleared)
                }

                Spacer(modifier = Modifier.height(if (metrics.isShortHeight) 16.dp else 24.dp))

                Button(
                    onClick = onStartQuest,
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (quest.penaltyActive) PenaltyCrimson else palette.primary,
                        contentColor = VoidBlack,
                    ),
                    modifier = Modifier
                        .fillMaxWidth(if (metrics.useTwoPane) 0.72f else 1f)
                        .height(52.dp)
                        .testTag("start_daily_quest_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (quest.penaltyActive) "ENTER PENALTY ZONE" else "ACCEPT & START QUEST",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun RankBadge(
    rank: HunterRank,
    modifier: Modifier = Modifier,
) {
    val accent = when (rank) {
        HunterRank.E -> SteelBlue
        HunterRank.D -> Color(0xFF38BDF8)
        HunterRank.C -> Color(0xFF2DD4BF)
        HunterRank.B -> Color(0xFF3B82F6)
        HunterRank.A -> Color(0xFFF59E0B)
        HunterRank.S -> Color(0xFFF43F5E)
        HunterRank.SM -> Color(0xFFC084FC)
    }
    Surface(
        color = if (rank == HunterRank.SM) Color(0xFF2E1065).copy(alpha = 0.88f) else VoidBlack.copy(alpha = 0.82f),
        shape = CutCornerShape(8.dp),
        border = BorderStroke(if (rank == HunterRank.SM) 2.dp else 1.5.dp, accent),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (rank == HunterRank.SM) "MONARCH" else "${rank.code}-RANK",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun QuestClearedDialog(
    summary: RewardSummary,
    onDismiss: () -> Unit,
) {
    val palette = LocalLevelPalette.current
    val reachedMonarch = summary.isMonarchAscension || (summary.previousLevel < 100 && summary.newLevel >= 100)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ChamferedHudFrame(
            penaltyMode = false,
            modifier = Modifier.fillMaxWidth(0.9f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = when {
                        reachedMonarch -> "MONARCH OF STRENGTH"
                        summary.leveledUp -> "LEVEL UP!"
                        else -> "QUEST CLEARED"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = when {
                        reachedMonarch -> Color(0xFFC084FC)
                        summary.leveledUp -> RewardGold
                        else -> palette.cleared
                    },
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (reachedMonarch) {
                        "You have become the power of a Monarch of Strength. New quests coming soon for the new levels."
                    } else {
                        "[Daily Quest: Strength Training completed.]"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.glow,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    color = VoidBlack.copy(alpha = 0.72f),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RewardRow("XP Awarded", "+${summary.xpGained} XP", palette.primary)
                        RewardRow("Stat Points", "+${summary.statPointsGained} PTS", RewardGold)
                        RewardRow("Daily Streak", "${summary.streakAfter} Days", palette.cleared)
                        if (summary.leveledUp) {
                            RewardRow("Level", "Lv.${summary.previousLevel} → Lv.${summary.newLevel}", palette.iceHighlight)
                            RewardRow("Hunter Rank", "${summary.newRank.code} (${summary.newRank.title})", palette.glow)
                        }
                        if (summary.unlockedBadges.isNotEmpty()) {
                            RewardRow("New Badges", summary.unlockedBadges.joinToString { it.title }, RewardGold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = VoidBlack,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reward_done_button"),
                ) {
                    Text(
                        text = "ACKNOWLEDGE",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = SteelBlue)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
        )
    }
}

@Composable
fun HudMetricChip(
    label: String,
    value: String,
    accent: Color? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val chipAccent = accent ?: palette.border
    Surface(
        color = VoidBlack.copy(alpha = 0.60f),
        shape = CutCornerShape(6.dp),
        border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.52f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = SteelBlue,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = palette.iceHighlight,
                maxLines = 1,
            )
        }
    }
}

/**
 * Pure Canvas animated Hunter crest emblem — replaces empty bitmap decoding so StatusScreen
 * never crashes and automatically transforms into a glowing purple Monarch crown crest at Lv.100.
 */
@Composable
fun HunterCrestEmblem(
    level: Int,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val isMonarch = level >= QuestMath.MAX_LEVEL
    val transition = rememberInfiniteTransition(label = "crestGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "crestPulse",
    )

    Box(
        modifier = modifier
            .size(size)
            .background(palette.surfaceElevated.copy(alpha = 0.92f), CutCornerShape(10.dp))
            .border(
                width = if (isMonarch) 2.dp else 1.5.dp,
                color = palette.glow.copy(alpha = 0.75f + 0.25f * pulse),
                shape = CutCornerShape(10.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            // Ambient radial glow behind crest
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = (if (isMonarch) 0.48f else 0.28f) * pulse),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.56f,
                ),
                radius = w * 0.56f,
                center = Offset(cx, cy),
            )

            // Outer sharp diamond shield
            val outer = Path().apply {
                moveTo(cx, h * 0.08f)
                lineTo(w * 0.90f, cy)
                lineTo(cx, h * 0.92f)
                lineTo(w * 0.10f, cy)
                close()
            }
            drawPath(outer, color = VoidBlack.copy(alpha = 0.85f))
            drawPath(outer, color = palette.primary.copy(alpha = 0.95f), style = Stroke(width = 2.dp.toPx()))

            // Inner diamond facet
            val inner = Path().apply {
                moveTo(cx, h * 0.22f)
                lineTo(w * 0.76f, cy)
                lineTo(cx, h * 0.78f)
                lineTo(w * 0.24f, cy)
                close()
            }
            drawPath(inner, color = palette.glow.copy(alpha = 0.72f), style = Stroke(width = 1.2.dp.toPx()))

            if (isMonarch) {
                // Monarch crown silhouette inside the crest
                val crown = Path().apply {
                    moveTo(w * 0.28f, h * 0.62f)
                    lineTo(w * 0.26f, h * 0.40f)
                    lineTo(w * 0.40f, h * 0.50f)
                    lineTo(cx, h * 0.30f)
                    lineTo(w * 0.60f, h * 0.50f)
                    lineTo(w * 0.74f, h * 0.40f)
                    lineTo(w * 0.72f, h * 0.62f)
                    close()
                }
                drawPath(crown, color = palette.glow.copy(alpha = 0.95f))
            } else {
                // Sharp vertical rune blade
                val blade = Path().apply {
                    moveTo(cx, h * 0.30f)
                    lineTo(w * 0.58f, cy)
                    lineTo(cx, h * 0.70f)
                    lineTo(w * 0.42f, cy)
                    close()
                }
                drawPath(blade, color = palette.iceHighlight.copy(alpha = 0.92f))
            }
        }
    }
}

/**
 * Dramatic Level 100 System ascension popup triggered automatically when the user hits Level 100.
 */
@Composable
fun MonarchAscensionDialog(
    hunterName: String,
    onAccept: () -> Unit,
) {
    val palette = LocalLevelPalette.current
    Dialog(
        onDismissRequest = onAccept,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        ChamferedHudFrame(
            penaltyMode = false,
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    color = palette.primary.copy(alpha = 0.22f),
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.glow),
                ) {
                    Text(
                        text = "[SYSTEM NOTIFICATION · LEVEL 100]",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                        ),
                        color = palette.iceHighlight,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                HunterCrestEmblem(level = 100, size = 88.dp)

                Text(
                    text = "MONARCH OF STRENGTH",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.8.sp,
                    ),
                    color = palette.glow,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = "$hunterName, you have become the power of a Monarch of Strength.",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.iceHighlight,
                    textAlign = TextAlign.Center,
                )

                Surface(
                    color = VoidBlack.copy(alpha = 0.72f),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "NEW QUESTS COMING SOON",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = RewardGold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "New quests and challenges for the next levels are being forged by the System.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelBlue,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Button(
                    onClick = onAccept,
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = VoidBlack,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("accept_monarch_power_button"),
                ) {
                    Text(
                        text = "ACCEPT MONARCH POWER",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

