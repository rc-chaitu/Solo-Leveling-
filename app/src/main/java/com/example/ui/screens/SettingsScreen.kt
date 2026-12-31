package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.alarm.QuestAlarmManager
import com.example.data.QuotaDraft
import com.example.ui.components.ChamferedHudFrame
import com.example.ui.layout.LocalResponsiveMetrics
import com.example.ui.layout.responsiveWidth
import com.example.ui.theme.LevelThemes
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.PenaltyCrimsonGlow
import com.example.ui.theme.RewardGold
import com.example.ui.theme.SteelBlue
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.QuestUiState

@Composable
fun SettingsScreen(
    state: QuestUiState,
    onRequestSaveQuota: (QuotaDraft) -> Unit,
    onConfirmDecrease: () -> Unit,
    onConfirmIncrease: () -> Unit,
    onCancelDialogs: () -> Unit,
    onDismissCongrats: () -> Unit,
    onUpdateAlarm: (Boolean, Int, Int) -> Unit,
    onStartFreshDay: () -> Unit,
    onResetProgress: () -> Unit,
    onSignOut: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onManagePassphrase: () -> Unit = {},
) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current
    val context = LocalContext.current
    val profile = state.profile

    var hunterName by remember(profile.hunterName) { mutableStateOf(profile.hunterName) }
    var pushUps by remember(profile.targetPushUps) { mutableStateOf(profile.targetPushUps.toString()) }
    var sitUps by remember(profile.targetSitUps) { mutableStateOf(profile.targetSitUps.toString()) }
    var squats by remember(profile.targetSquats) { mutableStateOf(profile.targetSquats.toString()) }
    var runKm by remember(profile.targetRunMeters) { mutableStateOf((profile.targetRunMeters / 1000.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        onUpdateAlarm(true, profile.alarmHour, profile.alarmMinute)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = palette.border.copy(alpha = 0.45f),
        focusedLabelColor = palette.iceHighlight,
        unfocusedLabelColor = SteelBlue,
        focusedTextColor = palette.iceHighlight,
        unfocusedTextColor = palette.iceHighlight,
        cursorColor = palette.primary,
    )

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
            // Google Account & Encrypted Storage Status
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = "Encryption active", tint = palette.cleared)
                        Text("ACCOUNT & ENCRYPTION", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                    }
                    Text(
                        text = state.accountEmail ?: state.accountDisplayName ?: "Signed in with Google",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.iceHighlight,
                    )
                    Text(
                        text = "${state.encryptionLabel} · Per-account isolated",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.cleared,
                    )
                    val syncTimeLabel = if (state.lastSyncedAtMs > 0L) {
                        val fmt = java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.US)
                        " · Last backup ${fmt.format(java.util.Date(state.lastSyncedAtMs))}"
                    } else ""
                    Text(
                        text = "Cloud Backup: ${state.cloudSyncStatus}$syncTimeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.hasCloudSyncKey) palette.glow else SteelBlue,
                        modifier = Modifier.testTag("cloud_sync_status_text"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !state.isCloudSyncBusy,
                            shape = CutCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("sync_now_button"),
                        ) {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.isCloudSyncBusy) "Syncing…" else "Sync Now", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onManagePassphrase,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("manage_passphrase_button"),
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.hasCloudSyncKey) "Passphrase" else "Set Key", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = CutCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.border.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }

            // Player & Daily Quota Editor
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = palette.primary)
                        Text("PLAYER & DAILY QUOTA", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                    }
                    OutlinedTextField(
                        value = hunterName,
                        onValueChange = { hunterName = it },
                        label = { Text("Player Name") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("settings_name_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pushUps,
                            onValueChange = { pushUps = it.filter(Char::isDigit) },
                            label = { Text("Push-ups") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("settings_pushups_input"),
                        )
                        OutlinedTextField(
                            value = sitUps,
                            onValueChange = { sitUps = it.filter(Char::isDigit) },
                            label = { Text("Sit-ups") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("settings_situps_input"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = squats,
                            onValueChange = { squats = it.filter(Char::isDigit) },
                            label = { Text("Squats") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("settings_squats_input"),
                        )
                        OutlinedTextField(
                            value = runKm,
                            onValueChange = { runKm = it },
                            label = { Text("Run (km)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("settings_runkm_input"),
                        )
                    }
                    Button(
                        onClick = {
                            val meters = ((runKm.toDoubleOrNull() ?: (profile.targetRunMeters / 1000.0)) * 1000.0).toLong()
                            onRequestSaveQuota(
                                QuotaDraft(
                                    hunterName = hunterName,
                                    targetPushUps = pushUps.toLongOrNull() ?: profile.targetPushUps,
                                    targetSitUps = sitUps.toLongOrNull() ?: profile.targetSitUps,
                                    targetSquats = squats.toLongOrNull() ?: profile.targetSquats,
                                    targetRunMeters = meters,
                                )
                            )
                        },
                        shape = CutCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_quota_button"),
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("SAVE WORKOUT PLAN", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Daily Quest Alarm (default 5:00 AM)
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, tint = palette.cleared)
                            Text("DAILY QUEST ALARM", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                        }
                        Switch(
                            checked = profile.alarmEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onUpdateAlarm(enable, profile.alarmHour, profile.alarmMinute)
                                }
                            },
                            modifier = Modifier.testTag("alarm_toggle_switch"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = QuestAlarmManager.formatAlarmTime(profile.alarmHour, profile.alarmMinute),
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (profile.alarmEnabled) palette.iceHighlight else SteelBlue,
                            )
                            Text("Default 5:00 AM daily notification", style = MaterialTheme.typography.labelSmall, color = SteelBlue)
                        }
                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> onUpdateAlarm(true, h, m) },
                                    profile.alarmHour,
                                    profile.alarmMinute,
                                    false,
                                ).show()
                            },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier.height(48.dp).testTag("alarm_pick_time_button"),
                        ) {
                            Text("Change Time")
                        }
                    }
                }
            }

            // Automatic Level-Driven Theme Progression
            ChamferedHudFrame(penaltyMode = false, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(metrics.cardPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = palette.glow)
                        Text("AUTO LEVEL THEMES", style = MaterialTheme.typography.titleLarge, color = palette.iceHighlight)
                    }
                    Text(
                        "Automated by the System — level themes and achievement badges unlock automatically as you clear Daily Quests. At Level 100, you awaken as the Monarch of Strength.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelBlue,
                    )
                    val tiers = listOf(
                        1 to LevelThemes.AwakenedCyan,
                        10 to LevelThemes.VanguardTeal,
                        25 to LevelThemes.StrikerCobalt,
                        50 to LevelThemes.MonarchGold,
                        75 to LevelThemes.ApexCrimson,
                        100 to LevelThemes.ShadowMonarchPurple,
                    )
                    tiers.forEach { (reqLevel, tier) ->
                        val active = palette.tierName == tier.tierName
                        val unlocked = profile.level >= reqLevel
                        Surface(
                            color = if (active) tier.surfaceElevated else VoidBlack.copy(alpha = 0.55f),
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(
                                if (active) 1.5.dp else 1.dp,
                                if (active) tier.primary else if (unlocked) tier.glow.copy(alpha = 0.5f) else tier.border.copy(alpha = 0.25f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(modifier = Modifier.size(12.dp).background(if (unlocked) tier.primary else SteelBlue.copy(alpha = 0.35f), CircleShape))
                                    Text(
                                        text = if (reqLevel == 100) "Monarch of Strength" else tier.tierName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (unlocked) palette.iceHighlight else SteelBlue,
                                    )
                                }
                                Text(
                                    text = when {
                                        active -> "LV.$reqLevel · ACTIVE"
                                        unlocked -> "LV.$reqLevel · UNLOCKED"
                                        else -> "LV.$reqLevel"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (active) tier.glow else if (unlocked) RewardGold else SteelBlue,
                                )
                            }
                        }
                    }

                    if (profile.isMonarchOfStrength) {
                        Surface(
                            color = palette.primary.copy(alpha = 0.16f),
                            shape = CutCornerShape(6.dp),
                            border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "You have become the power of a Monarch of Strength. New quests coming soon for new levels.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.iceHighlight,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onStartFreshDay,
                            shape = CutCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_daily_quest_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open New Daily Quest")
                        }
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(1.dp, PenaltyCrimsonGlow.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_all_progress_button"),
                    ) {
                        Text("Reset Progress to Level 1", color = PenaltyCrimsonGlow)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    // Warning dialog when DECREASING quest targets
    if (state.pendingDecreaseDraft != null) {
        AlertDialog(
            onDismissRequest = onCancelDialogs,
            title = { Text("Lower Daily Quest?", color = PenaltyCrimsonGlow) },
            text = {
                Text("Decreasing your daily workout targets will clear your previous streak (${profile.streak} days). Continue?")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDecrease,
                    colors = ButtonDefaults.buttonColors(containerColor = PenaltyCrimsonGlow, contentColor = VoidBlack),
                    modifier = Modifier.testTag("confirm_decrease_quota_button"),
                ) { Text("Clear Streak & Save") }
            },
            dismissButton = {
                TextButton(onClick = onCancelDialogs) { Text("Cancel") }
            },
        )
    }

    // Confirmation dialog when INCREASING quest targets
    if (state.pendingIncreaseDraft != null) {
        AlertDialog(
            onDismissRequest = onCancelDialogs,
            title = { Text("Are You Sure?", color = RewardGold) },
            text = {
                Text("You are raising your daily quest difficulty! Your streak (${profile.streak} days) will be kept. Are you ready to level up?")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmIncrease,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                    modifier = Modifier.testTag("confirm_increase_quota_button"),
                ) { Text("I'M READY TO LEVEL UP") }
            },
            dismissButton = {
                TextButton(onClick = onCancelDialogs) { Text("Cancel") }
            },
        )
    }

    // Personalized Congratulations note based on previous achievements
    state.levelUpCongratsMessage?.let { note ->
        AlertDialog(
            onDismissRequest = onDismissCongrats,
            title = { Text("CONGRATULATIONS!", color = RewardGold) },
            text = { Text(note) },
            confirmButton = {
                Button(
                    onClick = onDismissCongrats,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = VoidBlack),
                    modifier = Modifier.testTag("dismiss_congrats_button"),
                ) { Text("ARISE!") }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Progress?", color = PenaltyCrimsonGlow) },
            text = {
                Text("This clears your level, streak, attributes, badges, and workout logs back to Level 1.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetProgress()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PenaltyCrimsonGlow, contentColor = VoidBlack),
                    modifier = Modifier.testTag("confirm_reset_progress_button"),
                ) { Text("Reset Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }
}
