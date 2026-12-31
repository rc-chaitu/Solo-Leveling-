package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutFromGoogle
import com.example.ui.components.HudBackground
import com.example.ui.components.MonarchAscensionDialog
import com.example.ui.components.PassphraseGateDialog
import com.example.ui.components.QuestClearedDialog
import com.example.ui.layout.LocalResponsiveMetrics
import com.example.ui.layout.ResponsiveMetrics
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.QuestScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatusScreen
import com.example.ui.theme.HudNavBar
import com.example.ui.theme.LocalLevelPalette
import com.example.ui.theme.SystemQuestTheme
import com.example.viewmodel.QuestUiState
import com.example.viewmodel.QuestViewModel
import com.example.viewmodel.SystemTab
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = applicationContext as Application
            var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }

            DisposableEffect(Unit) {
                val auth = runCatching { Firebase.auth }.getOrNull()
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth?.addAuthStateListener(listener)
                onDispose { auth?.removeAuthStateListener(listener) }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val metrics = ResponsiveMetrics.fromConstraints(maxWidth, maxHeight)

                CompositionLocalProvider(LocalResponsiveMetrics provides metrics) {
                    val user = currentUser
                    if (user == null) {
                        SystemQuestTheme(playerLevel = 1, scaleFactor = metrics.scaleFactor) {
                            HudBackground(penaltyMode = false, modifier = Modifier.fillMaxSize()) {
                                AuthScreen(
                                    onAuthSuccess = {
                                        currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                                    }
                                )
                            }
                        }
                    } else {
                        val uid = user.uid
                        key(uid) {
                            val factory = remember(uid) {
                                viewModelFactory {
                                    initializer {
                                        QuestViewModel(
                                            application = app,
                                            userId = uid,
                                            accountDisplayName = user.displayName,
                                            accountEmail = user.email,
                                        )
                                    }
                                }
                            }
                            val vm: QuestViewModel = viewModel(key = uid, factory = factory)
                            val state by vm.uiState.collectAsStateWithLifecycle()
                            val context = LocalContext.current
                            val scope = rememberCoroutineScope()
                            val credentialManager = remember(context) { CredentialManager.create(context) }

                            SystemQuestTheme(
                                playerLevel = state.profile.level,
                                scaleFactor = metrics.scaleFactor,
                            ) {
                                HudBackground(
                                    penaltyMode = state.quest.penaltyActive,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    SystemQuestShell(
                                        state = state,
                                        viewModel = vm,
                                        onSignOut = {
                                            signOutFromGoogle(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onComplete = { currentUser = null },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemQuestShell(
    state: QuestUiState,
    viewModel: QuestViewModel,
    onSignOut: () -> Unit,
) {
    val palette = LocalLevelPalette.current
    val metrics = LocalResponsiveMetrics.current

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!metrics.useNavigationRail) {
                SystemBottomNav(state.selectedTab, viewModel::selectTab)
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (metrics.useNavigationRail) {
                SystemSideRail(state.selectedTab, viewModel::selectTab)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                state.statusBanner?.let { msg ->
                    Surface(
                        color = palette.surfaceElevated.copy(alpha = 0.92f),
                        shape = CutCornerShape(6.dp),
                        border = BorderStroke(1.dp, palette.glow.copy(alpha = 0.7f)),
                        onClick = viewModel::clearBanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = metrics.horizontalPadding, vertical = 6.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.iceHighlight,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (state.selectedTab) {
                        SystemTab.QUESTS -> QuestScreen(
                            state = state,
                            pedometerController = viewModel.pedometerController,
                            onEnterDailyQuest = viewModel::enterDailyQuest,
                            onPushUpsChange = viewModel::setPushUps,
                            onSitUpsChange = viewModel::setSitUps,
                            onSquatsChange = viewModel::setSquats,
                            onAddSteps = viewModel::addSteps,
                            onFinishPedometer = viewModel::finishPedometerSession,
                            onClaimReward = viewModel::claimDailyQuestReward,
                            onTriggerPenalty = viewModel::triggerPenaltyQuest,
                            onTogglePenaltyTask = viewModel::togglePenaltyTask,
                            onCompletePenalty = viewModel::completePenaltySurvival,
                            onFailPenalty = viewModel::failPenaltyZone,
                            onOpenStatus = { viewModel.selectTab(SystemTab.STATUS) },
                            onAddCustomExercise = viewModel::addCustomExercise,
                            onUpdateCustomExerciseReps = viewModel::updateCustomExerciseReps,
                            onDeleteCustomExercise = viewModel::deleteCustomExercise,
                            onClaimBossReward = viewModel::claimWeeklyBossReward,
                        )
                        SystemTab.STATUS -> StatusScreen(
                            state = state,
                            onAllocateStat = viewModel::allocateStatPoint,
                        )
                        SystemTab.LOG -> HistoryScreen(state = state)
                        SystemTab.SYSTEM -> SettingsScreen(
                            state = state,
                            onRequestSaveQuota = viewModel::requestSaveQuota,
                            onConfirmDecrease = viewModel::confirmQuotaDecrease,
                            onConfirmIncrease = viewModel::confirmQuotaIncrease,
                            onCancelDialogs = viewModel::cancelPendingQuotaDialogs,
                            onDismissCongrats = viewModel::dismissCongratsDialog,
                            onUpdateAlarm = viewModel::updateAlarm,
                            onStartFreshDay = viewModel::startFreshDayForTesting,
                            onResetProgress = viewModel::resetAllProgress,
                            onSignOut = onSignOut,
                            onSyncNow = viewModel::syncNow,
                            onManagePassphrase = viewModel::openPassphraseDialog,
                        )
                    }
                }
            }
        }
    }

    state.rewardSummary?.let { summary ->
        QuestClearedDialog(
            summary = summary,
            onDismiss = viewModel::dismissRewardDialog,
        )
    }

    if (state.showMonarchAscensionDialog) {
        MonarchAscensionDialog(
            hunterName = state.profile.hunterName,
            onAccept = viewModel::dismissMonarchAscension,
        )
    }

    PassphraseGateDialog(
        mode = state.passphraseMode,
        isBusy = state.isCloudSyncBusy,
        errorMessage = state.passphraseError,
        onSubmitPassphrase = viewModel::submitPassphrase,
        onDismiss = viewModel::dismissPassphraseDialog,
    )
}

@Composable
private fun SystemBottomNav(
    selectedTab: SystemTab,
    onSelect: (SystemTab) -> Unit,
) {
    NavigationBar(containerColor = HudNavBar) {
        NavigationBarItem(
            selected = selectedTab == SystemTab.QUESTS,
            onClick = { onSelect(SystemTab.QUESTS) },
            icon = { Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = "Quests") },
            label = { Text("Quests") },
            modifier = Modifier.testTag("nav_quests"),
        )
        NavigationBarItem(
            selected = selectedTab == SystemTab.STATUS,
            onClick = { onSelect(SystemTab.STATUS) },
            icon = { Icon(Icons.Filled.Person, contentDescription = "Status") },
            label = { Text("Status") },
            modifier = Modifier.testTag("nav_status"),
        )
        NavigationBarItem(
            selected = selectedTab == SystemTab.LOG,
            onClick = { onSelect(SystemTab.LOG) },
            icon = { Icon(Icons.Filled.History, contentDescription = "Log") },
            label = { Text("Log") },
            modifier = Modifier.testTag("nav_log"),
        )
        NavigationBarItem(
            selected = selectedTab == SystemTab.SYSTEM,
            onClick = { onSelect(SystemTab.SYSTEM) },
            icon = { Icon(Icons.Filled.Settings, contentDescription = "System") },
            label = { Text("System") },
            modifier = Modifier.testTag("nav_system"),
        )
    }
}

@Composable
private fun SystemSideRail(
    selectedTab: SystemTab,
    onSelect: (SystemTab) -> Unit,
) {
    NavigationRail(containerColor = HudNavBar) {
        Spacer(modifier = Modifier.height(12.dp))
        NavigationRailItem(
            selected = selectedTab == SystemTab.QUESTS,
            onClick = { onSelect(SystemTab.QUESTS) },
            icon = { Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = "Quests") },
            label = { Text("Quests") },
        )
        NavigationRailItem(
            selected = selectedTab == SystemTab.STATUS,
            onClick = { onSelect(SystemTab.STATUS) },
            icon = { Icon(Icons.Filled.Person, contentDescription = "Status") },
            label = { Text("Status") },
        )
        NavigationRailItem(
            selected = selectedTab == SystemTab.LOG,
            onClick = { onSelect(SystemTab.LOG) },
            icon = { Icon(Icons.Filled.History, contentDescription = "Log") },
            label = { Text("Log") },
        )
        NavigationRailItem(
            selected = selectedTab == SystemTab.SYSTEM,
            onClick = { onSelect(SystemTab.SYSTEM) },
            icon = { Icon(Icons.Filled.Settings, contentDescription = "System") },
            label = { Text("System") },
        )
    }
}
