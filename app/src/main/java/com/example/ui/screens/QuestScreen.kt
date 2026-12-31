package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomExercise
import com.example.data.DailyQuest
import com.example.data.QuestMath
import com.example.sensors.PedometerController
import com.example.ui.components.AddCustomExerciseDialog
import com.example.ui.components.ChamferedHudFrame
import com.example.ui.components.HorizontalRepScroller
import com.example.ui.components.HudAlertBadge
import com.example.ui.components.HudCheckboxVisual
import com.example.ui.components.HudMetricChip
import com.example.ui.components.HudProgressBar
import com.example.ui.components.HunterCrestEmblem
import com.example.ui.components.RankBadge
import com.example.ui.components.RestTimerBar
import com.example.ui.components.StartDailyQuestPortal
import com.example.ui.components.WeeklyBossCard
import com.example.ui.layout.LocalResponsiveMetrics
import com.example.ui.layout.ResponsiveEqualGrid
import com.example.ui.layout.responsiveWidth
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimson
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.QuestUiState

@Composable
fun QuestScreen(
    state: QuestUiState,
    pedometerController: PedometerController,
    onEnterDailyQuest: () -> Unit,
    onPushUpsChange: (Long) -> Unit,
    onSitUpsChange: (Long) -> Unit,
    onSquatsChange: (Long) -> Unit,
    onAddSteps: (Long) -> Unit,
    onFinishPedometer: () -> Unit,
    onClaimReward: () -> Unit,
    onTriggerPenalty: () -> Unit,
    onTogglePenaltyTask: (String) -> Unit,
    onCompletePenalty: () -> Unit,
    onFailPenalty: () -> Unit,
    onOpenStatus: () -> Unit = {},
    onAddCustomExercise: (String, Long, String, Long) -> Unit = { _, _, _, _ -> },
    onUpdateCustomExerciseReps: (String, Long) -> Unit = { _, _ -> },
    onDeleteCustomExercise: (String) -> Unit = {},
    onClaimBossReward: () -> Unit = {},
) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current
    val haptic = LocalHapticFeedback.current
    val quest = state.quest
    val profile = state.profile
    var showAddExerciseDialog by remember { mutableStateOf(false) }

    val remainingMeters = (quest.targetRunMeters - quest.runMeters).coerceAtLeast(0L)

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) pedometerController.start(remainingGoalMeters = remainingMeters)
    }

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
            if (profile.isMonarchOfStrength) {
                MonarchComingSoonPanel(
                    state = state,
                    onOpenStatus = onOpenStatus,
                )
            } else if (!state.hasEnteredDailyQuest) {
                StartDailyQuestPortal(
                    profile = profile,
                    quest = quest,
                    onStartQuest = onEnterDailyQuest,
                )
            } else if (quest.penaltyActive) {
                PenaltyZonePanel(
                    quest = quest,
                    remainingMs = state.penaltyRemainingMs,
                    onToggleTask = onTogglePenaltyTask,
                    onCompleteSurvival = onCompletePenalty,
                    onFail = onFailPenalty,
                )
            } else {
                // Header status strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.hunterName.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.iceHighlight,
                            maxLines = 1,
                        )
                        Text(
                            text = "Lv.${profile.level} · Streak ${profile.streak}d · ${palette.tierName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.glow,
                            maxLines = 1,
                        )
                    }
                    RankBadge(rank = profile.rank)
                }

                // Main Solo Leveling QUEST INFO chamfered frame
                ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = metrics.cardPadding, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HudAlertBadge(penaltyMode = false, size = 38.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "QUEST INFO",
                                    style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.sp),
                                    color = palette.iceHighlight,
                                )
                                Text(
                                    text = "[Daily Quest: Strength Training has arrived.]",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.glow,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("OVERALL COMPLETION", style = MaterialTheme.typography.labelSmall, color = SteelBlue)
                                Text(
                                    text = "${(quest.overallProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (quest.allObjectivesDone) palette.cleared else palette.primary,
                                )
                            }
                            HudProgressBar(
                                progress = quest.overallProgress,
                                color = if (quest.allObjectivesDone) palette.cleared else palette.primary,
                                height = 10.dp,
                            )
                        }

                        // Side-scrolling calisthenics objectives
                        RepObjectiveRow(
                            title = "Push-ups",
                            current = quest.pushUps,
                            target = quest.targetPushUps,
                            completed = quest.isPushUpsDone,
                            enabled = !quest.isCleared,
                            testTagPrefix = "pushups",
                            onValueChange = onPushUpsChange,
                        )
                        RepObjectiveRow(
                            title = "Sit-ups",
                            current = quest.sitUps,
                            target = quest.targetSitUps,
                            completed = quest.isSitUpsDone,
                            enabled = !quest.isCleared,
                            testTagPrefix = "situps",
                            onValueChange = onSitUpsChange,
                        )
                        RepObjectiveRow(
                            title = "Squats",
                            current = quest.squats,
                            target = quest.targetSquats,
                            completed = quest.isSquatsDone,
                            enabled = !quest.isCleared,
                            testTagPrefix = "squats",
                            onValueChange = onSquatsChange,
                        )

                        // Pedometer Running Objective (progress strictly capped at daily goal)
                        RunningPedometerBlock(
                            state = state,
                            onStartStopRequest = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !pedometerController.hasActivityPermission()) {
                                    activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                                } else {
                                    pedometerController.start(remainingGoalMeters = remainingMeters)
                                }
                            },
                            onPauseResume = {
                                if (state.pedometer.isPaused) pedometerController.resume() else pedometerController.pause()
                            },
                            onFinish = onFinishPedometer,
                            onAddSteps = { delta ->
                                val willComplete = quest.runMeters < quest.targetRunMeters &&
                                    QuestMath.capRunMeters(quest.runMeters, QuestMath.stepsToMeters(delta), quest.targetRunMeters) >= quest.targetRunMeters
                                onAddSteps(delta)
                                if (willComplete) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                } else {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                        )

                        if (quest.isCleared) {
                            Surface(
                                color = palette.cleared.copy(alpha = 0.16f),
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.cleared),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = palette.cleared)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "DAILY QUEST CLEARED · SEE YOU TOMORROW",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.cleared,
                                    )
                                }
                            }
                        } else if (quest.allObjectivesDone) {
                            Button(
                                onClick = onClaimReward,
                                shape = CutCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RewardGold,
                                    contentColor = VoidBlack,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("claim_rewards_button"),
                            ) {
                                Text(
                                    text = "CLAIM REWARDS & LEVEL UP",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        } else {
                            Text(
                                text = "WARNING: Failure to complete the daily quest will result in a 4-hour Penalty Quest.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PenaltyCrimsonGlow,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = onTriggerPenalty,
                                shape = CutCornerShape(8.dp),
                                border = BorderStroke(1.dp, PenaltyCrimson.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("enter_penalty_preview_button"),
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = PenaltyCrimsonGlow, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("OPEN 4-HR PENALTY ZONE", color = PenaltyCrimsonGlow)
                            }
                        }
                    }
                }

                // Built-in Rest Timer with Haptic Cues
                RestTimerBar()

                // Custom Exercises Section
                CustomExercisesCard(
                    exercises = state.customExercises,
                    onAddClick = { showAddExerciseDialog = true },
                    onUpdateReps = onUpdateCustomExerciseReps,
                    onDelete = onDeleteCustomExercise,
                )

                // Auto-scaling Weekly Boss Challenge
                WeeklyBossCard(
                    boss = state.weeklyBoss,
                    onClaimBossReward = onClaimBossReward,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showAddExerciseDialog) {
        AddCustomExerciseDialog(
            onAdd = onAddCustomExercise,
            onDismiss = { showAddExerciseDialog = false },
        )
    }
}

@Composable
private fun CustomExercisesCard(
    exercises: List<CustomExercise>,
    onAddClick: () -> Unit,
    onUpdateReps: (String, Long) -> Unit,
    onDelete: (String) -> Unit,
) {
    val palette = LocalLevelPalette.current
    val haptic = LocalHapticFeedback.current
    ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                    Text("CUSTOM EXERCISES", style = MaterialTheme.typography.titleMedium, color = palette.iceHighlight)
                }
                OutlinedButton(
                    onClick = onAddClick,
                    shape = CutCornerShape(6.dp),
                    modifier = Modifier.height(48.dp).testTag("add_custom_exercise_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add custom exercise", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
            if (exercises.isEmpty()) {
                Text(
                    text = "Add pull-ups, planks, jumping jacks, or any extra exercise to track alongside the default four.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SteelBlue,
                )
            } else {
                exercises.forEach { ex ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.iceHighlight,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "[${ex.currentReps}/${ex.targetReps} ${ex.unit}]",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (ex.isCompleted) palette.cleared else palette.primary,
                            )
                            IconButton(
                                onClick = { onDelete(ex.id) },
                                modifier = Modifier.testTag("delete_custom_${ex.id}"),
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove ${ex.name}", tint = PenaltyCrimsonGlow, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalRepScroller(
                            value = ex.currentReps,
                            maxTarget = ex.targetReps,
                            step = ex.step,
                            completed = ex.isCompleted,
                            penaltyMode = false,
                            testTagPrefix = "custom_${ex.id}",
                            onValueChange = { next ->
                                if (next >= ex.targetReps && !ex.isCompleted) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                onUpdateReps(ex.id, next)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepObjectiveRow(
    title: String,
    current: Long,
    target: Long,
    completed: Boolean,
    enabled: Boolean,
    testTagPrefix: String,
    onValueChange: (Long) -> Unit,
) {
    val palette = LocalLevelPalette.current
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.iceHighlight)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "[$current/$target]",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (completed) palette.cleared else palette.primary,
                )
                HudCheckboxVisual(checked = completed, penaltyMode = false)
            }
        }
        HorizontalRepScroller(
            value = current,
            maxTarget = target,
            step = if (target <= 30) 2L else 5L,
            completed = completed,
            penaltyMode = false,
            testTagPrefix = testTagPrefix,
            onValueChange = { next ->
                if (enabled) {
                    if (next >= target && !completed) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onValueChange(next)
                }
            },
        )
    }
}

@Composable
private fun RunningPedometerBlock(
    state: QuestUiState,
    onStartStopRequest: () -> Unit,
    onPauseResume: () -> Unit,
    onFinish: () -> Unit,
    onAddSteps: (Long) -> Unit,
) {
    val palette = LocalLevelPalette.current
    val quest = state.quest
    val ped = state.pedometer
    val goalReached = quest.isRunningDone
    val progress = (quest.runMeters.toFloat() / quest.targetRunMeters.coerceAtLeast(1L)).coerceIn(0f, 1f)

    Surface(
        color = VoidBlack.copy(alpha = 0.56f),
        shape = CutCornerShape(8.dp),
        border = BorderStroke(1.dp, if (goalReached) palette.cleared.copy(alpha = 0.7f) else palette.border.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, tint = if (goalReached) palette.cleared else palette.primary)
                    Text("Running (Pedometer)", style = MaterialTheme.typography.titleSmall, color = palette.iceHighlight)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "[${QuestMath.formatMetersAsKm(quest.runMeters)}/${QuestMath.formatMetersAsKm(quest.targetRunMeters)}]",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (goalReached) palette.cleared else palette.primary,
                    )
                    HudCheckboxVisual(checked = goalReached, penaltyMode = false)
                }
            }
            HudProgressBar(progress = progress, color = if (goalReached) palette.cleared else palette.primary, height = 8.dp)

            Text(
                text = if (goalReached) {
                    "Daily running goal reached — progress locked for today."
                } else {
                    "${quest.stepsCount} / ${quest.targetStepsEstimate} steps" +
                        if (ped.isTracking) " · Live: ${ped.sessionSteps} steps" else ""
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (goalReached) palette.cleared else SteelBlue,
            )

            ped.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.labelSmall, color = PenaltyCrimsonGlow)
            }

            if (!goalReached && !quest.isCleared) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!ped.isTracking) {
                        Button(
                            onClick = onStartStopRequest,
                            shape = CutCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("pedometer_start_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start Steps", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onPauseResume,
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(if (ped.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (ped.isPaused) "Resume" else "Pause", maxLines = 1)
                        }
                        Button(
                            onClick = onFinish,
                            shape = CutCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.cleared, contentColor = VoidBlack),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { onAddSteps(1000L) },
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier.height(48.dp).testTag("add_steps_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("1k", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun PenaltyZonePanel(
    quest: DailyQuest,
    remainingMs: Long,
    onToggleTask: (String) -> Unit,
    onCompleteSurvival: () -> Unit,
    onFail: () -> Unit,
) {
    val palette = LocalLevelPalette.current
    ChamferedHudFrame(penaltyMode = true, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HudAlertBadge(penaltyMode = true, size = 48.dp)
            Text(
                text = "PENALTY ZONE",
                style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 2.sp),
                color = PenaltyCrimsonGlow,
            )
            Text(
                text = "Complete every calisthenics task before the 4-hour timer ends to earn a Survival Strike and protect your streak.",
                style = MaterialTheme.typography.bodySmall,
                color = SteelBlue,
                textAlign = TextAlign.Center,
            )
            HudMetricChip("SURVIVAL TIMER", QuestMath.formatCountdown(remainingMs), PenaltyCrimson, modifier = Modifier.fillMaxWidth(0.75f))

            quest.penaltyTasks.forEach { task ->
                Surface(
                    color = VoidBlack.copy(alpha = 0.72f),
                    shape = CutCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (task.completed) palette.cleared else PenaltyCrimson.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleTask(task.id) }
                        .testTag("penalty_task_${task.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.titleSmall, color = palette.iceHighlight)
                            Text(task.description, style = MaterialTheme.typography.bodySmall, color = SteelBlue)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        HudCheckboxVisual(checked = task.completed, penaltyMode = true)
                    }
                }
            }

            Button(
                onClick = onCompleteSurvival,
                enabled = quest.allPenaltyTasksDone,
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.cleared, contentColor = VoidBlack),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("complete_penalty_button"),
            ) {
                Text("CLAIM SURVIVAL STRIKE", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onFail,
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.dp, PenaltyCrimson),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Forfeit (Break Streak)", color = PenaltyCrimsonGlow)
            }
        }
    }
}

@Composable
private fun MonarchComingSoonPanel(
    state: QuestUiState,
    onOpenStatus: () -> Unit,
) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current
    val profile = state.profile

    ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = metrics.cardPadding * 1.15f, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = palette.primary.copy(alpha = 0.22f),
                shape = CutCornerShape(6.dp),
                border = BorderStroke(1.dp, palette.glow),
            ) {
                Text(
                    text = "LEVEL 100 · MAX",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                    ),
                    color = palette.iceHighlight,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            HunterCrestEmblem(level = 100, size = 96.dp)

            Text(
                text = "MONARCH OF STRENGTH",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                ),
                color = palette.glow,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "You have become the power of a Monarch of Strength.",
                style = MaterialTheme.typography.titleSmall,
                color = palette.iceHighlight,
                textAlign = TextAlign.Center,
            )

            Surface(
                color = VoidBlack.copy(alpha = 0.72f),
                shape = CutCornerShape(8.dp),
                border = BorderStroke(1.5.dp, RewardGold.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "NEW QUEST COMING SOON",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        ),
                        color = RewardGold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "New quests for the next levels are being prepared by the System. Your Monarch achievements and stats remain permanently recorded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelBlue,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            ResponsiveEqualGrid(
                columns = 2,
                horizontalSpacing = 8.dp,
                verticalSpacing = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                HudMetricChip("Cleared", profile.totalQuestsCleared.toString(), RewardGold)
                HudMetricChip("Best Streak", "${profile.bestStreak}d", palette.cleared)
                HudMetricChip("Push-ups", profile.totalPushUpsAllTime.toString(), palette.primary)
                HudMetricChip("Run Total", QuestMath.formatMetersAsKm(profile.totalRunMetersAllTime), palette.glow)
            }

            Button(
                onClick = onOpenStatus,
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = VoidBlack,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("monarch_view_status_button"),
            ) {
                Text("VIEW MONARCH STATUS", fontWeight = FontWeight.Bold)
            }
        }
    }
}

