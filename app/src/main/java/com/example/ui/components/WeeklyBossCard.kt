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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.QuestMath
import com.example.data.WeeklyBossChallenge
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack

@Composable
fun WeeklyBossCard(
    boss: WeeklyBossChallenge,
    onClaimBossReward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLevelPalette.current
    val haptic = LocalHapticFeedback.current
    val hpFraction = boss.bossHpRemainingFraction
    val daysLeft = QuestMath.daysUntilNextMonday()

    ChamferedHudFrame(penaltyMode = !boss.defeated && boss.allTargetsComplete, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (boss.defeated) Icons.Filled.EmojiEvents else Icons.Filled.Shield,
                        contentDescription = "Weekly Boss",
                        tint = if (boss.defeated) RewardGold else PenaltyCrimsonGlow,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "WEEKLY BOSS · RANK ${boss.rankCode}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                            ),
                            color = if (boss.defeated) RewardGold else PenaltyCrimsonGlow,
                        )
                        Text(
                            text = boss.bossName.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.iceHighlight,
                        )
                    }
                }
                Surface(
                    color = VoidBlack.copy(alpha = 0.65f),
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.border.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = if (boss.defeated) "DEFEATED" else "${daysLeft}d left",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (boss.defeated) palette.cleared else SteelBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("BOSS HP", style = MaterialTheme.typography.labelSmall, color = SteelBlue)
                    Text(
                        text = "${(hpFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (boss.defeated) palette.cleared else PenaltyCrimsonGlow,
                    )
                }
                HudProgressBar(
                    progress = hpFraction,
                    color = if (boss.defeated) palette.cleared else PenaltyCrimson,
                    height = 10.dp,
                )
            }

            BossStatRow("Push-ups", boss.progressPushUps, boss.targetPushUps)
            BossStatRow("Sit-ups", boss.progressSitUps, boss.targetSitUps)
            BossStatRow("Squats", boss.progressSquats, boss.targetSquats)
            BossStatRow(
                label = "Running",
                currentLabel = QuestMath.formatMetersAsKm(boss.progressRunMeters),
                targetLabel = QuestMath.formatMetersAsKm(boss.targetRunMeters),
                done = boss.progressRunMeters >= boss.targetRunMeters,
            )

            Text(
                text = "Reward: +${boss.bonusXp} XP · +${boss.bonusStatPoints} Stat PTS (resets every Monday)",
                style = MaterialTheme.typography.labelSmall,
                color = RewardGold,
            )

            if (boss.defeated) {
                Surface(
                    color = palette.cleared.copy(alpha = 0.14f),
                    shape = CutCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.cleared.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "BOSS CLEARED · NEXT RAID OPENS MONDAY (${boss.weekKey})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.cleared,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            } else if (boss.allTargetsComplete) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClaimBossReward()
                    },
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RewardGold, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("claim_boss_reward_button"),
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CLAIM BOSS REWARD", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BossStatRow(
    label: String,
    current: Long,
    target: Long,
) {
    BossStatRow(
        label = label,
        currentLabel = current.coerceAtMost(target).toString(),
        targetLabel = target.toString(),
        done = current >= target,
    )
}

@Composable
private fun BossStatRow(
    label: String,
    currentLabel: String,
    targetLabel: String,
    done: Boolean,
) {
    val palette = LocalLevelPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SteelBlue)
        Text(
            text = "[$currentLabel / $targetLabel]",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (done) palette.cleared else palette.iceHighlight,
        )
    }
}
