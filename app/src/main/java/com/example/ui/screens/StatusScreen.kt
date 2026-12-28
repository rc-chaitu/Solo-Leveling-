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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AchievementsCatalog
import com.example.data.StatAttribute
import com.example.ui.components.ChamferedHudFrame
import com.example.ui.components.HudMetricChip
import com.example.ui.components.HudProgressBar
import com.example.ui.components.HunterCrestEmblem
import com.example.ui.components.RankBadge
import com.example.ui.layout.LocalResponsiveMetrics
import com.example.ui.layout.ResponsiveEqualGrid
import com.example.ui.layout.responsiveWidth
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.QuestUiState

@Composable
fun StatusScreen(
    state: QuestUiState,
    onAllocateStat: (StatAttribute) -> Unit,
) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current
    val profile = state.profile
    val unlockedCount = AchievementsCatalog.unlockedFor(profile).size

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
            // Hunter Status Card
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HunterCrestEmblem(
                            level = profile.level,
                            size = 64.dp,
                            modifier = Modifier.testTag("status_hunter_crest"),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.hunterName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.iceHighlight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Title: ${profile.rank.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.glow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            RankBadge(rank = profile.rank)
                        }
                    }

                    if (profile.isMonarchOfStrength) {
                        Surface(
                            color = palette.primary.copy(alpha = 0.18f),
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, palette.glow),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = palette.glow, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "You became the power of a Monarch of Strength. New quests coming soon!",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.iceHighlight,
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = if (profile.isMonarchOfStrength) "LEVEL 100 · MAX" else "LEVEL ${profile.level}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.iceHighlight,
                            )
                            Text(
                                text = if (profile.isMonarchOfStrength) "MONARCH MAX" else "XP ${profile.currentXp} / ${profile.xpForNextLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profile.isMonarchOfStrength) palette.glow else SteelBlue,
                            )
                        }
                        HudProgressBar(
                            progress = profile.xpProgress,
                            color = if (profile.isMonarchOfStrength) palette.glow else palette.primary,
                            height = 9.dp,
                        )
                    }

                    ResponsiveEqualGrid(
                        columns = 3,
                        horizontalSpacing = 8.dp,
                        verticalSpacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HudMetricChip("Streak", "${profile.streak}d", palette.cleared)
                        HudMetricChip("Best", "${profile.bestStreak}d", palette.primary)
                        HudMetricChip("Cleared", profile.totalQuestsCleared.toString(), RewardGold)
                    }
                }
            }

            // Attributes (default strictly 0, allocated via daily stat points)
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("ATTRIBUTES", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                        Surface(
                            color = if (profile.availableStatPoints > 0) RewardGold.copy(alpha = 0.2f) else VoidBlack.copy(alpha = 0.6f),
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (profile.availableStatPoints > 0) RewardGold else palette.border.copy(alpha = 0.4f)),
                        ) {
                            Text(
                                text = "${profile.availableStatPoints} PTS",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (profile.availableStatPoints > 0) RewardGold else SteelBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        "All attributes start at 0. Earn stat points automatically by clearing Daily Quests, leveling up, and surviving Penalties.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelBlue,
                    )
                    StatAttribute.entries.forEach { attr ->
                        val value = profile.stats.get(attr)
                        Surface(
                            color = VoidBlack.copy(alpha = 0.56f),
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, palette.border.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(attr.code, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = palette.primary)
                                    Text(attr.label, style = MaterialTheme.typography.bodyMedium, color = palette.iceHighlight)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = value.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (value > 0) palette.cleared else SteelBlue,
                                    )
                                    IconButton(
                                        onClick = { onAllocateStat(attr) },
                                        enabled = profile.availableStatPoints > 0,
                                        colors = IconButtonDefaults.iconButtonColors(
                                            contentColor = RewardGold,
                                            disabledContentColor = SteelBlue.copy(alpha = 0.25f),
                                        ),
                                        modifier = Modifier.testTag("alloc_stat_${attr.code.lowercase()}"),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase ${attr.label}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Achievements & Badges Showcase (Auto-tracked by System)
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = RewardGold)
                            Text("ACHIEVEMENTS", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                        }
                        Text("$unlockedCount / ${AchievementsCatalog.ALL.size}", style = MaterialTheme.typography.labelLarge, color = RewardGold)
                    }
                    Text(
                        "Automatically unlocked by the System as your level, streak, and workout volume rise.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelBlue,
                    )

                    ResponsiveEqualGrid(
                        columns = if (metrics.useTwoColumnGrid) 3 else 2,
                        horizontalSpacing = 8.dp,
                        verticalSpacing = 8.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AchievementsCatalog.ALL.forEach { badge ->
                            val unlocked = badge.id in profile.unlockedBadgeIds || badge.isUnlocked(profile)
                            val progress = badge.progressFraction(profile)
                            Surface(
                                color = if (unlocked) palette.surfaceElevated.copy(alpha = 0.9f) else VoidBlack.copy(alpha = 0.55f),
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (unlocked) RewardGold.copy(alpha = 0.85f) else palette.border.copy(alpha = 0.25f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                                            contentDescription = if (unlocked) "Unlocked badge" else "Locked badge",
                                            tint = if (unlocked) RewardGold else SteelBlue.copy(alpha = 0.5f),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = badge.requirementText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (unlocked) RewardGold else SteelBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = badge.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (unlocked) palette.iceHighlight else SteelBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = badge.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SteelBlue,
                                    )
                                    HudProgressBar(
                                        progress = if (unlocked) 1f else progress,
                                        color = if (unlocked) RewardGold else palette.primary,
                                        height = 5.dp,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (unlocked) "UNLOCKED" else badge.progressLabel(profile),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (unlocked) palette.cleared else SteelBlue,
                                        )
                                        Text(
                                            text = "+${badge.bonusStatPoints} PTS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (unlocked) RewardGold else SteelBlue.copy(alpha = 0.65f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
