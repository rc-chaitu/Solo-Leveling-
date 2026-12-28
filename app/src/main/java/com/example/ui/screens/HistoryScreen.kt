package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.QuestMath
import com.example.ui.components.ChamferedHudFrame
import com.example.ui.components.HudMetricChip
import com.example.ui.layout.LocalResponsiveMetrics
import com.example.ui.layout.ResponsiveEqualGrid
import com.example.ui.layout.responsiveWidth
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.QuestUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatLogTime(ms: Long): String =
    SimpleDateFormat("MMM d · HH:mm", Locale.US).format(Date(ms))

@Composable
fun HistoryScreen(state: QuestUiState) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current
    val profile = state.profile

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = metrics.horizontalPadding, vertical = metrics.verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.responsiveWidth(),
            verticalArrangement = Arrangement.spacedBy(metrics.sectionSpacing),
        ) {
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("LIFETIME RECORD", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                    ResponsiveEqualGrid(
                        columns = 2,
                        horizontalSpacing = 8.dp,
                        verticalSpacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HudMetricChip("Push-ups", profile.totalPushUpsAllTime.toString(), palette.primary)
                        HudMetricChip("Sit-ups", profile.totalSitUpsAllTime.toString(), palette.primary)
                        HudMetricChip("Squats", profile.totalSquatsAllTime.toString(), palette.glow)
                        HudMetricChip("Run Distance", QuestMath.formatMetersAsKm(profile.totalRunMetersAllTime), palette.cleared)
                    }
                }
            }

            if (state.logs.isEmpty()) {
                Surface(
                    color = VoidBlack.copy(alpha = 0.62f),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No completed quests yet. Clear your Daily Quest to begin building your System record.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelBlue,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                state.logs.forEach { entry ->
                    val accent = when (entry.type) {
                        "STREAK_BROKEN" -> PenaltyCrimsonGlow
                        "PENALTY_SURVIVED", "ACHIEVEMENT_UNLOCKED" -> RewardGold
                        "LEVEL_UP" -> palette.glow
                        else -> palette.cleared
                    }
                    Surface(
                        color = palette.surface.copy(alpha = 0.86f),
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(entry.dateKey, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = accent)
                                Text(formatLogTime(entry.timestampMs), style = MaterialTheme.typography.labelSmall, color = SteelBlue)
                            }
                            Text(entry.summary, style = MaterialTheme.typography.bodyMedium, color = palette.iceHighlight)
                            if (entry.xpEarned > 0L) {
                                Text(
                                    "Push ${entry.pushUps} · Sit ${entry.sitUps} · Squat ${entry.squats} · ${QuestMath.formatMetersAsKm(entry.runMeters)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SteelBlue,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
