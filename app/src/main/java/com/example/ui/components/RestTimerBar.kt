package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import java.util.Locale

private val REST_PRESETS_SECONDS = listOf(30, 60, 90, 120)

@Composable
fun RestTimerBar(
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val haptic = LocalHapticFeedback.current

    var selectedDurationSec by remember { mutableIntStateOf(60) }
    var remainingSec by remember { mutableIntStateOf(60) }
    var isRunning by remember { mutableStateOf(false) }
    var justFinished by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, remainingSec) {
        if (!isRunning) return@LaunchedEffect
        if (remainingSec <= 0) {
            isRunning = false
            justFinished = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            return@LaunchedEffect
        }
        delay(1000L)
        remainingSec = (remainingSec - 1).coerceAtLeast(0)
        if (remainingSec in 1..3) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val progress = if (selectedDurationSec > 0) {
        ((selectedDurationSec - remainingSec).toFloat() / selectedDurationSec.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val mm = remainingSec / 60
    val ss = remainingSec % 60
    val clockLabel = String.format(Locale.US, "%02d:%02d", mm, ss)

    Surface(
        color = VoidBlack.copy(alpha = 0.62f),
        shape = CutCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            when {
                justFinished -> RewardGold
                isRunning -> palette.primary
                else -> palette.border.copy(alpha = 0.45f)
            },
        ),
        modifier = modifier.fillMaxWidth().testTag("rest_timer_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = "Rest timer",
                        tint = if (justFinished) RewardGold else palette.glow,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (justFinished) "REST COMPLETE" else "REST TIMER",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (justFinished) RewardGold else palette.iceHighlight,
                    )
                }
                Text(
                    text = clockLabel,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (justFinished) RewardGold else palette.primary,
                    modifier = Modifier.testTag("rest_timer_display"),
                )
            }

            HudProgressBar(
                progress = progress,
                color = if (justFinished) RewardGold else palette.primary,
                height = 6.dp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                REST_PRESETS_SECONDS.forEach { preset ->
                    FilterChip(
                        selected = selectedDurationSec == preset,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedDurationSec = preset
                            remainingSec = preset
                            isRunning = false
                            justFinished = false
                        },
                        label = { Text("${preset}s", maxLines = 1) },
                        modifier = Modifier.height(48.dp).testTag("rest_preset_${preset}s"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (remainingSec <= 0) {
                            remainingSec = selectedDurationSec
                        }
                        justFinished = false
                        isRunning = !isRunning
                    },
                    shape = CutCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) SteelBlue else palette.primary,
                        contentColor = VoidBlack,
                    ),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("rest_timer_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRunning) "Pause Rest" else "Start Rest", fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isRunning = false
                        justFinished = false
                        remainingSec = selectedDurationSec
                    },
                    modifier = Modifier.testTag("rest_timer_reset_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reset rest timer",
                        tint = palette.iceHighlight,
                    )
                }
            }
        }
    }
}
