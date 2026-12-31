package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.QuestAlarmManager
import com.example.data.AchievementsCatalog
import com.example.data.BackupCheckResult
import com.example.data.CustomExercise
import com.example.data.DailyQuest
import com.example.data.EncryptedCloudBackupRepository
import com.example.data.LocalQuestStore
import com.example.data.QuestLogEntry
import com.example.data.QuestMath
import com.example.data.QuotaChangeType
import com.example.data.QuotaDraft
import com.example.data.RemoteEncryptedBackup
import com.example.data.RewardSummary
import com.example.data.StatAttribute
import com.example.data.UserProfile
import com.example.data.WeeklyBossChallenge
import com.example.security.CloudKeyDerivation
import com.example.security.CloudSyncKeyMaterial
import com.example.security.CloudSyncKeyStore
import com.example.sensors.PedometerController
import com.example.sensors.PedometerSessionState
import com.example.ui.components.PassphraseMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class SystemTab { QUESTS, STATUS, LOG, SYSTEM }

data class QuestUiState(
    val selectedTab: SystemTab = SystemTab.QUESTS,
    val hasEnteredDailyQuest: Boolean = false,
    val profile: UserProfile = UserProfile(),
    val quest: DailyQuest = DailyQuest(),
    val logs: List<QuestLogEntry> = emptyList(),
    val pedometer: PedometerSessionState = PedometerSessionState(),
    val penaltyRemainingMs: Long = 0L,
    val rewardSummary: RewardSummary? = null,
    val showMonarchAscensionDialog: Boolean = false,
    // Settings quota confirmation / congratulations dialogs
    val pendingDecreaseDraft: QuotaDraft? = null,
    val pendingIncreaseDraft: QuotaDraft? = null,
    val levelUpCongratsMessage: String? = null,
    val statusBanner: String? = null,
    // Google account & encryption status
    val accountEmail: String? = null,
    val accountDisplayName: String? = null,
    val encryptionLabel: String = "AES-256-GCM · Android Keystore",
    // Cloud sync & passphrase E2EE
    val cloudSyncStatus: String = "Local only",
    val lastSyncedAtMs: Long = 0L,
    val isCloudSyncBusy: Boolean = false,
    val hasCloudSyncKey: Boolean = false,
    val passphraseMode: PassphraseMode = PassphraseMode.NONE,
    val passphraseError: String? = null,
    // Custom exercises & weekly boss challenges
    val customExercises: List<CustomExercise> = emptyList(),
    val weeklyBoss: WeeklyBossChallenge = QuestMath.generateWeeklyBoss(1),
)

class QuestViewModel @JvmOverloads constructor(
    application: Application,
    val userId: String = "default_local",
    val accountDisplayName: String? = null,
    val accountEmail: String? = null,
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = LocalQuestStore(appContext, userId = userId)
    private val syncKeyStore = CloudSyncKeyStore(appContext, userId = userId)
    private val cloudRepo = EncryptedCloudBackupRepository(appContext)
    val pedometerController = PedometerController(appContext, viewModelScope)

    private val _uiState = MutableStateFlow(QuestUiState())
    val uiState: StateFlow<QuestUiState> = _uiState.asStateFlow()

    private var penaltyTimerJob: Job? = null
    private var autoSyncJob: Job? = null
    private var activeSyncKey: CloudSyncKeyMaterial? = null
    private var pendingRemoteBackup: RemoteEncryptedBackup? = null

    init {
        val defaultName = accountDisplayName?.takeIf { it.isNotBlank() } ?: "Shadow Candidate"
        val rawProfile = store.loadProfile(defaultHunterName = defaultName)
        val rawLogs = store.loadLogs()
        val (reconciledProfile, autoUnlocked) = AchievementsCatalog.reconcile(rawProfile)
        val loadedLogs = if (autoUnlocked.isNotEmpty()) {
            val unlockLogs = autoUnlocked.map { badge ->
                QuestLogEntry(
                    id = UUID.randomUUID().toString(),
                    dateKey = QuestMath.todayKey(),
                    timestampMs = System.currentTimeMillis(),
                    type = "ACHIEVEMENT_UNLOCKED",
                    summary = "Achievement unlocked automatically: ${badge.title} (+${badge.bonusStatPoints} PTS)",
                )
            }
            store.saveProfile(reconciledProfile)
            (unlockLogs + rawLogs).also { store.saveLogs(it) }
        } else {
            rawLogs
        }
        val loadedQuest = store.loadQuest(reconciledProfile)
        val loadedCustomExercises = store.loadCustomExercises()
        val loadedBoss = store.loadWeeklyBoss(reconciledProfile)
        val shouldShowMonarch = reconciledProfile.isMonarchOfStrength && !reconciledProfile.monarchAscensionShown
        val savedKey = syncKeyStore.loadKeyMaterial()
        activeSyncKey = savedKey
        val lastSync = syncKeyStore.getLastSyncedAtMs()

        _uiState.value = QuestUiState(
            profile = reconciledProfile,
            quest = loadedQuest,
            logs = loadedLogs,
            showMonarchAscensionDialog = shouldShowMonarch,
            accountEmail = accountEmail,
            accountDisplayName = accountDisplayName,
            encryptionLabel = store.encryptionLabel,
            cloudSyncStatus = if (savedKey != null) "E2EE Ready" else "Setup passphrase",
            lastSyncedAtMs = lastSync,
            hasCloudSyncKey = savedKey != null,
            customExercises = loadedCustomExercises,
            weeklyBoss = loadedBoss,
        )
        runCatching {
            QuestAlarmManager.scheduleDailyAlarm(
                appContext,
                reconciledProfile.alarmEnabled,
                reconciledProfile.alarmHour,
                reconciledProfile.alarmMinute,
            )
        }
        viewModelScope.launch {
            pedometerController.state.collect { ped ->
                _uiState.update { it.copy(pedometer = ped) }
            }
        }
        if (loadedQuest.penaltyActive) {
            startPenaltyTicker()
        }
        if (userId != "default_local") {
            initializeCloudSyncState()
        }
    }

    fun selectTab(tab: SystemTab) {
        _uiState.update { it.copy(selectedTab = tab, statusBanner = null) }
    }

    fun enterDailyQuest() {
        _uiState.update { it.copy(hasEnteredDailyQuest = true) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun dismissRewardDialog() {
        _uiState.update { current ->
            val triggerMonarch = current.profile.isMonarchOfStrength && !current.profile.monarchAscensionShown
            current.copy(
                rewardSummary = null,
                showMonarchAscensionDialog = triggerMonarch,
            )
        }
    }

    fun dismissMonarchAscension() {
        _uiState.update { current ->
            val updated = current.profile.copy(monarchAscensionShown = true)
            store.saveProfile(updated)
            current.copy(
                profile = updated,
                showMonarchAscensionDialog = false,
                statusBanner = "You have become the power of a Monarch of Strength. New quests coming soon!",
            )
        }
    }

    fun dismissCongratsDialog() {
        _uiState.update { it.copy(levelUpCongratsMessage = null) }
    }

    fun cancelPendingQuotaDialogs() {
        _uiState.update { it.copy(pendingDecreaseDraft = null, pendingIncreaseDraft = null) }
    }

    // region === DAILY QUEST TRACKING ===

    fun setPushUps(value: Long) = updateQuestReps { q ->
        q.copy(pushUps = value.coerceIn(0L, q.targetPushUps))
    }

    fun setSitUps(value: Long) = updateQuestReps { q ->
        q.copy(sitUps = value.coerceIn(0L, q.targetSitUps))
    }

    fun setSquats(value: Long) = updateQuestReps { q ->
        q.copy(squats = value.coerceIn(0L, q.targetSquats))
    }

    /** Strictly caps running/step progress at today's daily goal. */
    fun addSteps(deltaSteps: Long) = updateQuestReps { q ->
        if (q.isRunningDone) return@updateQuestReps q
        val (newSteps, newMeters) = QuestMath.capSteps(q.runMeters, deltaSteps, q.targetRunMeters)
        q.copy(stepsCount = newSteps, runMeters = newMeters)
    }

    fun finishPedometerSession() {
        val (_, meters) = pedometerController.finishAndConsume()
        if (meters <= 0L) return
        updateQuestReps { q ->
            if (q.isRunningDone) return@updateQuestReps q
            val newMeters = QuestMath.capRunMeters(q.runMeters, meters, q.targetRunMeters)
            val newSteps = QuestMath.metersToSteps(newMeters).coerceAtMost(q.targetStepsEstimate)
            q.copy(runMeters = newMeters, stepsCount = newSteps)
        }
        _uiState.update { it.copy(statusBanner = "Pedometer session synced (capped at daily goal).") }
    }

    private fun updateQuestReps(transform: (DailyQuest) -> DailyQuest) {
        _uiState.update { current ->
            if (current.quest.isCleared || current.quest.penaltyActive) return@update current
            val updated = transform(current.quest)
            store.saveQuest(updated)
            current.copy(quest = updated)
        }
    }

    fun claimDailyQuestReward() {
        val current = _uiState.value
        val q = current.quest
        val p = current.profile
        if (q.isCleared || q.penaltyActive || !q.allObjectivesDone || p.isMonarchOfStrength) return

        val prevLevel = p.level
        val xpGain = QuestMath.BASE_QUEST_XP + (p.streak.coerceAtMost(10) * 15L)
        val (newLevel, newXp) = QuestMath.applyXp(p.level, p.currentXp, xpGain)
        val statGain = QuestMath.BASE_STAT_POINTS + (if (newLevel > prevLevel) (newLevel - prevLevel) * 2 else 0)
        val newStreak = p.streak + 1
        val reachedMonarch = prevLevel < QuestMath.MAX_LEVEL && newLevel >= QuestMath.MAX_LEVEL

        val progressedProfile = p.copy(
            level = newLevel,
            currentXp = newXp,
            streak = newStreak,
            bestStreak = maxOf(p.bestStreak, newStreak),
            totalQuestsCleared = p.totalQuestsCleared + 1,
            totalPushUpsAllTime = p.totalPushUpsAllTime + q.pushUps,
            totalSitUpsAllTime = p.totalSitUpsAllTime + q.sitUps,
            totalSquatsAllTime = p.totalSquatsAllTime + q.squats,
            totalRunMetersAllTime = p.totalRunMetersAllTime + q.runMeters,
            availableStatPoints = p.availableStatPoints + statGain,
        )
        val (updatedProfile, newlyUnlocked) = AchievementsCatalog.reconcile(progressedProfile)
        val totalBonusFromBadges = newlyUnlocked.sumOf { it.bonusStatPoints }

        val clearedQuest = q.copy(isCleared = true)
        val nowMs = System.currentTimeMillis()
        val generatedLogs = mutableListOf(
            QuestLogEntry(
                id = UUID.randomUUID().toString(),
                dateKey = q.dateKey,
                timestampMs = nowMs,
                type = "QUEST_CLEARED",
                summary = "Daily Quest cleared · +$xpGain XP · Streak $newStreak",
                pushUps = q.pushUps,
                sitUps = q.sitUps,
                squats = q.squats,
                runMeters = q.runMeters,
                xpEarned = xpGain,
            )
        )
        if (newLevel > prevLevel) {
            generatedLogs.add(
                0,
                QuestLogEntry(
                    id = UUID.randomUUID().toString(),
                    dateKey = q.dateKey,
                    timestampMs = nowMs + 1,
                    type = "LEVEL_UP",
                    summary = if (reachedMonarch) {
                        "LEVEL 100 REACHED! You became the power of a Monarch of Strength."
                    } else {
                        "Level Up! Lv.$prevLevel → Lv.$newLevel · Theme auto-updated to ${com.example.ui.theme.LevelThemes.forLevel(newLevel).tierName}"
                    },
                )
            )
        }
        newlyUnlocked.forEachIndexed { idx, badge ->
            generatedLogs.add(
                0,
                QuestLogEntry(
                    id = UUID.randomUUID().toString(),
                    dateKey = q.dateKey,
                    timestampMs = nowMs + 2 + idx,
                    type = "ACHIEVEMENT_UNLOCKED",
                    summary = "Achievement unlocked: ${badge.title} (+${badge.bonusStatPoints} PTS)",
                )
            )
        }
        val boss = current.weeklyBoss
        val updatedBoss = if (!boss.defeated) {
            boss.copy(
                progressPushUps = (boss.progressPushUps + q.pushUps).coerceAtMost(boss.targetPushUps),
                progressSitUps = (boss.progressSitUps + q.sitUps).coerceAtMost(boss.targetSitUps),
                progressSquats = (boss.progressSquats + q.squats).coerceAtMost(boss.targetSquats),
                progressRunMeters = (boss.progressRunMeters + q.runMeters).coerceAtMost(boss.targetRunMeters),
            )
        } else {
            boss
        }

        val newLogs = generatedLogs + current.logs
        store.saveProfile(updatedProfile)
        store.saveQuest(clearedQuest)
        store.saveLogs(newLogs)
        store.saveWeeklyBoss(updatedBoss)
        scheduleCloudSync()

        _uiState.update {
            it.copy(
                profile = updatedProfile,
                quest = clearedQuest,
                logs = newLogs,
                weeklyBoss = updatedBoss,
                rewardSummary = RewardSummary(
                    xpGained = xpGain,
                    statPointsGained = statGain + totalBonusFromBadges,
                    streakAfter = newStreak,
                    previousLevel = prevLevel,
                    newLevel = newLevel,
                    leveledUp = newLevel > prevLevel,
                    newRank = updatedProfile.rank,
                    unlockedBadges = newlyUnlocked,
                    isMonarchAscension = reachedMonarch,
                ),
            )
        }
    }

    // endregion

    // region === WEEKLY BOSS & CUSTOM EXERCISES ===

    fun claimWeeklyBossReward() {
        val current = _uiState.value
        val boss = current.weeklyBoss
        if (boss.defeated || !boss.allTargetsComplete) return
        val p = current.profile
        val prevLevel = p.level
        val (newLevel, newXp) = QuestMath.applyXp(p.level, p.currentXp, boss.bonusXp)
        val progressed = p.copy(
            level = newLevel,
            currentXp = newXp,
            availableStatPoints = p.availableStatPoints + boss.bonusStatPoints,
            bossesDefeatedCount = p.bossesDefeatedCount + 1,
        )
        val (updatedProfile, newlyUnlocked) = AchievementsCatalog.reconcile(progressed)
        val defeatedBoss = boss.copy(defeated = true)
        val nowMs = System.currentTimeMillis()
        val bossLog = QuestLogEntry(
            id = UUID.randomUUID().toString(),
            dateKey = QuestMath.todayKey(),
            timestampMs = nowMs,
            type = "BOSS_DEFEATED",
            summary = "Defeated ${boss.bossName} (Rank ${boss.rankCode}) · +${boss.bonusXp} XP · +${boss.bonusStatPoints} PTS",
            xpEarned = boss.bonusXp,
        )
        val unlockLogs = newlyUnlocked.mapIndexed { idx, badge ->
            QuestLogEntry(
                id = UUID.randomUUID().toString(),
                dateKey = QuestMath.todayKey(),
                timestampMs = nowMs + 1 + idx,
                type = "ACHIEVEMENT_UNLOCKED",
                summary = "Achievement unlocked: ${badge.title} (+${badge.bonusStatPoints} PTS)",
            )
        }
        val newLogs = unlockLogs + bossLog + current.logs
        store.saveProfile(updatedProfile)
        store.saveWeeklyBoss(defeatedBoss)
        store.saveLogs(newLogs)
        scheduleCloudSync()

        _uiState.update {
            it.copy(
                profile = updatedProfile,
                weeklyBoss = defeatedBoss,
                logs = newLogs,
                showMonarchAscensionDialog = updatedProfile.isMonarchOfStrength && !updatedProfile.monarchAscensionShown,
                statusBanner = "WEEKLY BOSS DEFEATED! +${boss.bonusXp} XP and +${boss.bonusStatPoints} Stat PTS earned.",
            )
        }
    }

    fun addCustomExercise(name: String, targetReps: Long, unit: String, step: Long) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val newExercise = CustomExercise(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            targetReps = targetReps.coerceIn(1L, 5000L),
            currentReps = 0L,
            unit = unit.trim().ifBlank { "reps" },
            step = step.coerceIn(1L, 100L),
        )
        _uiState.update { current ->
            val updated = current.customExercises + newExercise
            store.saveCustomExercises(updated)
            scheduleCloudSync()
            current.copy(customExercises = updated, statusBanner = "Added custom exercise: ${newExercise.name}.")
        }
    }

    fun updateCustomExerciseReps(exerciseId: String, newReps: Long) {
        _uiState.update { current ->
            val updated = current.customExercises.map { ex ->
                if (ex.id == exerciseId) ex.copy(currentReps = newReps.coerceIn(0L, ex.targetReps)) else ex
            }
            store.saveCustomExercises(updated)
            scheduleCloudSync()
            current.copy(customExercises = updated)
        }
    }

    fun deleteCustomExercise(exerciseId: String) {
        _uiState.update { current ->
            val updated = current.customExercises.filterNot { it.id == exerciseId }
            store.saveCustomExercises(updated)
            scheduleCloudSync()
            current.copy(customExercises = updated)
        }
    }

    // endregion

    // region === ZERO-KNOWLEDGE ENCRYPTED CLOUD SYNC ===

    private fun initializeCloudSyncState() {
        viewModelScope.launch {
            when (val res = cloudRepo.fetchBackup(expectedUserId = userId)) {
                is BackupCheckResult.Found -> {
                    pendingRemoteBackup = res.backup
                    val currentKey = activeSyncKey
                    if (currentKey == null) {
                        _uiState.update {
                            it.copy(
                                passphraseMode = PassphraseMode.UNLOCK_EXISTING,
                                passphraseError = null,
                                cloudSyncStatus = "Locked · Passphrase needed",
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                cloudSyncStatus = "Synced · Encrypted",
                                lastSyncedAtMs = maxOf(it.lastSyncedAtMs, res.backup.updatedAtMs),
                            )
                        }
                    }
                }
                is BackupCheckResult.NotFound -> {
                    pendingRemoteBackup = null
                    if (activeSyncKey == null) {
                        _uiState.update {
                            it.copy(
                                passphraseMode = PassphraseMode.SETUP_NEW,
                                passphraseError = null,
                                cloudSyncStatus = "Setup recovery passphrase",
                            )
                        }
                    } else {
                        syncNow()
                    }
                }
                is BackupCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            cloudSyncStatus = if (activeSyncKey != null) "Offline · Pending sync" else "Local encrypted",
                        )
                    }
                }
            }
        }
    }

    fun openPassphraseDialog() {
        val mode = when {
            activeSyncKey != null -> PassphraseMode.CHANGE_PASSPHRASE
            pendingRemoteBackup != null -> PassphraseMode.UNLOCK_EXISTING
            else -> PassphraseMode.SETUP_NEW
        }
        _uiState.update { it.copy(passphraseMode = mode, passphraseError = null) }
    }

    fun dismissPassphraseDialog() {
        _uiState.update { it.copy(passphraseMode = PassphraseMode.NONE, passphraseError = null) }
    }

    fun submitPassphrase(passphraseInput: String) {
        val mode = _uiState.value.passphraseMode
        if (mode == PassphraseMode.NONE) return
        val chars = passphraseInput.toCharArray()
        _uiState.update { it.copy(isCloudSyncBusy = true, passphraseError = null) }

        viewModelScope.launch {
            try {
                when (mode) {
                    PassphraseMode.UNLOCK_EXISTING -> {
                        val remote = pendingRemoteBackup ?: run {
                            _uiState.update { it.copy(isCloudSyncBusy = false, passphraseError = "Backup metadata unavailable. Try again.") }
                            return@launch
                        }
                        val salt = CloudKeyDerivation.decodeBase64(remote.saltBase64)
                        val derived = withContext(Dispatchers.Default) {
                            CloudKeyDerivation.deriveKey(chars, salt, remote.kdfIterations)
                        }
                        val decrypted = withContext(Dispatchers.Default) { remote.decryptWith(derived) }
                        if (decrypted == null) {
                            derived.fill(0)
                            _uiState.update {
                                it.copy(
                                    isCloudSyncBusy = false,
                                    passphraseError = "Incorrect recovery passphrase. Please try again.",
                                )
                            }
                            return@launch
                        }
                        val material = CloudSyncKeyMaterial(
                            keyBytes = derived,
                            saltBase64 = remote.saltBase64,
                            kdfIterations = remote.kdfIterations,
                            keyVersion = remote.keyVersion,
                        )
                        syncKeyStore.saveKeyMaterial(material)
                        syncKeyStore.setLastSyncedAtMs(remote.updatedAtMs)
                        activeSyncKey?.zeroize()
                        activeSyncKey = material
                        store.importSnapshot(decrypted)
                        val restoredProfile = store.loadProfile(accountDisplayName ?: "Shadow Candidate")
                        val restoredQuest = store.loadQuest(restoredProfile)
                        val restoredLogs = store.loadLogs()
                        val restoredCustom = store.loadCustomExercises()
                        val restoredBoss = store.loadWeeklyBoss(restoredProfile)

                        _uiState.update {
                            it.copy(
                                profile = restoredProfile,
                                quest = restoredQuest,
                                logs = restoredLogs,
                                customExercises = restoredCustom,
                                weeklyBoss = restoredBoss,
                                hasCloudSyncKey = true,
                                lastSyncedAtMs = remote.updatedAtMs,
                                cloudSyncStatus = "Restored · Encrypted",
                                passphraseMode = PassphraseMode.NONE,
                                passphraseError = null,
                                isCloudSyncBusy = false,
                                statusBanner = "Encrypted cloud backup unlocked and restored!",
                            )
                        }
                    }

                    PassphraseMode.SETUP_NEW, PassphraseMode.CHANGE_PASSPHRASE -> {
                        val salt = CloudKeyDerivation.generateSalt()
                        val derived = withContext(Dispatchers.Default) {
                            CloudKeyDerivation.deriveKey(chars, salt, CloudKeyDerivation.DEFAULT_KDF_ITERATIONS)
                        }
                        val nextVersion = (activeSyncKey?.keyVersion ?: 0) + 1
                        val material = CloudSyncKeyMaterial(
                            keyBytes = derived,
                            saltBase64 = CloudKeyDerivation.encodeBase64(salt),
                            kdfIterations = CloudKeyDerivation.DEFAULT_KDF_ITERATIONS,
                            keyVersion = nextVersion,
                        )
                        syncKeyStore.saveKeyMaterial(material)
                        activeSyncKey?.zeroize()
                        activeSyncKey = material
                        val snapshot = store.exportSnapshot(_uiState.value.profile)
                        val uploadRes = cloudRepo.uploadBackup(
                            snapshot = snapshot,
                            keyMaterial = material,
                            createNew = if (mode == PassphraseMode.SETUP_NEW) true else null,
                        )
                        uploadRes.onSuccess { ts ->
                            syncKeyStore.setLastSyncedAtMs(ts)
                            _uiState.update {
                                it.copy(
                                    hasCloudSyncKey = true,
                                    lastSyncedAtMs = ts,
                                    cloudSyncStatus = "Synced · E2EE Active",
                                    passphraseMode = PassphraseMode.NONE,
                                    isCloudSyncBusy = false,
                                    statusBanner = if (mode == PassphraseMode.CHANGE_PASSPHRASE) {
                                        "Recovery passphrase updated & backup re-encrypted."
                                    } else {
                                        "Encrypted cloud backup enabled!"
                                    },
                                )
                            }
                        }.onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    hasCloudSyncKey = true,
                                    cloudSyncStatus = "Saved locally · Sync retry pending",
                                    passphraseMode = PassphraseMode.NONE,
                                    isCloudSyncBusy = false,
                                    statusBanner = "Passphrase saved locally. Cloud sync will retry when online (${err.message}).",
                                )
                            }
                        }
                    }
                    PassphraseMode.NONE -> Unit
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isCloudSyncBusy = false,
                        passphraseError = e.message ?: "Unable to process recovery passphrase.",
                    )
                }
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    fun syncNow() {
        val material = activeSyncKey ?: run {
            openPassphraseDialog()
            return
        }
        if (_uiState.value.isCloudSyncBusy) return
        _uiState.update { it.copy(isCloudSyncBusy = true, cloudSyncStatus = "Syncing…") }
        viewModelScope.launch {
            val snapshot = store.exportSnapshot(_uiState.value.profile)
            cloudRepo.uploadBackup(snapshot, material)
                .onSuccess { ts ->
                    syncKeyStore.setLastSyncedAtMs(ts)
                    _uiState.update {
                        it.copy(
                            isCloudSyncBusy = false,
                            lastSyncedAtMs = ts,
                            cloudSyncStatus = "Synced · E2EE Active",
                            statusBanner = "Progress encrypted and backed up to cloud.",
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isCloudSyncBusy = false,
                            cloudSyncStatus = "Offline · Pending sync",
                        )
                    }
                }
        }
    }

    private fun scheduleCloudSync() {
        if (userId == "default_local" || activeSyncKey == null) return
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            delay(1800L)
            val material = activeSyncKey ?: return@launch
            val snapshot = store.exportSnapshot(_uiState.value.profile)
            cloudRepo.uploadBackup(snapshot, material)
                .onSuccess { ts ->
                    syncKeyStore.setLastSyncedAtMs(ts)
                    _uiState.update {
                        it.copy(
                            lastSyncedAtMs = ts,
                            cloudSyncStatus = "Synced · E2EE Active",
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(cloudSyncStatus = "Offline · Pending sync") }
                }
        }
    }

    // endregion

    // endregion

    // region === 4-HOUR PENALTY ZONE ===

    fun triggerPenaltyQuest() {
        val endsAt = System.currentTimeMillis() + DailyQuest.PENALTY_DURATION_MS
        _uiState.update { current ->
            val updated = current.quest.copy(
                penaltyActive = true,
                penaltyEndsAtMs = endsAt,
                penaltyTasks = DailyQuest.defaultPenaltyTasks(),
                penaltyOutcome = null,
            )
            store.saveQuest(updated)
            current.copy(
                quest = updated,
                penaltyRemainingMs = DailyQuest.PENALTY_DURATION_MS,
                hasEnteredDailyQuest = true,
                statusBanner = "PENALTY ZONE initiated! Complete all calisthenics within 4 hours to save your streak.",
            )
        }
        startPenaltyTicker()
    }

    fun togglePenaltyTask(taskId: String) {
        _uiState.update { current ->
            val q = current.quest
            if (!q.penaltyActive) return@update current
            val updatedTasks = q.penaltyTasks.map { t ->
                if (t.id == taskId) t.copy(completed = !t.completed) else t
            }
            val updated = q.copy(penaltyTasks = updatedTasks)
            store.saveQuest(updated)
            current.copy(quest = updated)
        }
    }

    fun completePenaltySurvival() {
        val current = _uiState.value
        val q = current.quest
        if (!q.penaltyActive || !q.allPenaltyTasksDone) return
        penaltyTimerJob?.cancel()

        val p = current.profile
        val progressedProfile = p.copy(
            penaltySurvivedCount = p.penaltySurvivedCount + 1,
            availableStatPoints = p.availableStatPoints + 1,
        )
        val (updatedProfile, newlyUnlocked) = AchievementsCatalog.reconcile(progressedProfile)
        val updatedQuest = q.copy(
            penaltyActive = false,
            penaltyEndsAtMs = 0L,
            penaltyOutcome = "SURVIVED",
        )
        val nowMs = System.currentTimeMillis()
        val generatedLogs = mutableListOf(
            QuestLogEntry(
                id = UUID.randomUUID().toString(),
                dateKey = q.dateKey,
                timestampMs = nowMs,
                type = "PENALTY_SURVIVED",
                summary = "Penalty Zone SURVIVED · Strike earned, streak preserved!",
            )
        )
        newlyUnlocked.forEachIndexed { idx, badge ->
            generatedLogs.add(
                0,
                QuestLogEntry(
                    id = UUID.randomUUID().toString(),
                    dateKey = q.dateKey,
                    timestampMs = nowMs + 1 + idx,
                    type = "ACHIEVEMENT_UNLOCKED",
                    summary = "Achievement unlocked: ${badge.title} (+${badge.bonusStatPoints} PTS)",
                )
            )
        }
        val newLogs = generatedLogs + current.logs
        store.saveProfile(updatedProfile)
        store.saveQuest(updatedQuest)
        store.saveLogs(newLogs)

        _uiState.update {
            it.copy(
                profile = updatedProfile,
                quest = updatedQuest,
                logs = newLogs,
                penaltyRemainingMs = 0L,
                statusBanner = if (newlyUnlocked.isNotEmpty()) {
                    "SURVIVAL STRIKE GRANTED! Unlocked: ${newlyUnlocked.joinToString { b -> b.title }}."
                } else {
                    "SURVIVAL STRIKE GRANTED! Streak preserved and +1 bonus stat point earned."
                },
            )
        }
    }

    fun failPenaltyZone() {
        penaltyTimerJob?.cancel()
        val current = _uiState.value
        val p = current.profile
        val updatedProfile = p.copy(
            streak = 0,
            penaltyFailedCount = p.penaltyFailedCount + 1,
        )
        val updatedQuest = current.quest.copy(
            penaltyActive = false,
            penaltyEndsAtMs = 0L,
            penaltyOutcome = "BROKEN",
        )
        val log = QuestLogEntry(
            id = UUID.randomUUID().toString(),
            dateKey = updatedQuest.dateKey,
            timestampMs = System.currentTimeMillis(),
            type = "STREAK_BROKEN",
            summary = "Penalty Zone failed · Daily streak reset to 0.",
        )
        val newLogs = listOf(log) + current.logs
        store.saveProfile(updatedProfile)
        store.saveQuest(updatedQuest)
        store.saveLogs(newLogs)

        _uiState.update {
            it.copy(
                profile = updatedProfile,
                quest = updatedQuest,
                logs = newLogs,
                penaltyRemainingMs = 0L,
                statusBanner = "Streak broken. Recover and start fresh tomorrow.",
            )
        }
    }

    private fun startPenaltyTicker() {
        penaltyTimerJob?.cancel()
        penaltyTimerJob = viewModelScope.launch {
            while (isActive) {
                val q = _uiState.value.quest
                if (!q.penaltyActive) break
                val remaining = (q.penaltyEndsAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _uiState.update { it.copy(penaltyRemainingMs = remaining) }
                if (remaining == 0L) {
                    failPenaltyZone()
                    break
                }
                delay(1000L)
            }
        }
    }

    // endregion

    // region === ATTRIBUTES ===

    fun allocateStatPoint(attr: StatAttribute) {
        _uiState.update { current ->
            val p = current.profile
            if (p.availableStatPoints <= 0) return@update current
            val updated = p.copy(
                availableStatPoints = p.availableStatPoints - 1,
                stats = p.stats.increment(attr),
            )
            store.saveProfile(updated)
            current.copy(profile = updated)
        }
    }

    // endregion

    // region === PLAYER & DAILY QUOTA SETTINGS ===

    fun requestSaveQuota(draft: QuotaDraft) {
        val current = _uiState.value.profile
        val cleanDraft = draft.copy(
            hunterName = draft.hunterName.trim().ifBlank { current.hunterName },
            targetPushUps = draft.targetPushUps.coerceIn(5L, 1000L),
            targetSitUps = draft.targetSitUps.coerceIn(5L, 1000L),
            targetSquats = draft.targetSquats.coerceIn(5L, 1000L),
            targetRunMeters = draft.targetRunMeters.coerceIn(500L, 50_000L),
        )
        when (QuestMath.classifyQuotaChange(current, cleanDraft)) {
            QuotaChangeType.NONE -> _uiState.update { it.copy(statusBanner = "No changes to save.") }
            QuotaChangeType.NAME_ONLY -> applyQuotaChange(cleanDraft, resetStreak = false, congratsNote = null)
            QuotaChangeType.DECREASE -> _uiState.update { it.copy(pendingDecreaseDraft = cleanDraft) }
            QuotaChangeType.INCREASE -> _uiState.update { it.copy(pendingIncreaseDraft = cleanDraft) }
        }
    }

    fun confirmQuotaDecrease() {
        val draft = _uiState.value.pendingDecreaseDraft ?: return
        applyQuotaChange(draft, resetStreak = true, congratsNote = null)
    }

    fun confirmQuotaIncrease() {
        val draft = _uiState.value.pendingIncreaseDraft ?: return
        val note = QuestMath.buildLevelUpCongratsNote(_uiState.value.profile, draft)
        applyQuotaChange(draft, resetStreak = false, congratsNote = note)
    }

    private fun applyQuotaChange(draft: QuotaDraft, resetStreak: Boolean, congratsNote: String?) {
        _uiState.update { current ->
            val updatedProfile = current.profile.copy(
                hunterName = draft.hunterName,
                streak = if (resetStreak) 0 else current.profile.streak,
                targetPushUps = draft.targetPushUps,
                targetSitUps = draft.targetSitUps,
                targetSquats = draft.targetSquats,
                targetRunMeters = draft.targetRunMeters,
            )
            val updatedQuest = current.quest.copy(
                targetPushUps = draft.targetPushUps,
                targetSitUps = draft.targetSitUps,
                targetSquats = draft.targetSquats,
                targetRunMeters = draft.targetRunMeters,
                pushUps = current.quest.pushUps.coerceAtMost(draft.targetPushUps),
                sitUps = current.quest.sitUps.coerceAtMost(draft.targetSitUps),
                squats = current.quest.squats.coerceAtMost(draft.targetSquats),
                runMeters = current.quest.runMeters.coerceAtMost(draft.targetRunMeters),
            )
            store.saveProfile(updatedProfile)
            store.saveQuest(updatedQuest)
            current.copy(
                profile = updatedProfile,
                quest = updatedQuest,
                pendingDecreaseDraft = null,
                pendingIncreaseDraft = null,
                levelUpCongratsMessage = congratsNote,
                statusBanner = if (resetStreak) "Daily quota lowered. Previous streak cleared."
                else "Player & daily quota updated.",
            )
        }
    }

    // endregion

    // region === DAILY ALARM (DEFAULT 5:00 AM) ===

    fun updateAlarm(enabled: Boolean, hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        _uiState.update { current ->
            val updated = current.profile.copy(
                alarmEnabled = enabled,
                alarmHour = h,
                alarmMinute = m,
            )
            store.saveProfile(updated)
            runCatching { QuestAlarmManager.scheduleDailyAlarm(appContext, enabled, h, m) }
            val label = QuestAlarmManager.formatAlarmTime(h, m)
            current.copy(
                profile = updated,
                statusBanner = if (enabled) "Daily Quest alarm set for $label." else "Daily Quest alarm turned off.",
            )
        }
    }

    // endregion

    // region === DAILY QUEST CONTROL ===

    fun startFreshDayForTesting() {
        val p = _uiState.value.profile
        if (p.isMonarchOfStrength) return
        val fresh = DailyQuest(
            dateKey = QuestMath.todayKey(),
            targetPushUps = p.targetPushUps,
            targetSitUps = p.targetSitUps,
            targetSquats = p.targetSquats,
            targetRunMeters = p.targetRunMeters,
        )
        store.saveQuest(fresh)
        penaltyTimerJob?.cancel()
        _uiState.update {
            it.copy(
                quest = fresh,
                penaltyRemainingMs = 0L,
                hasEnteredDailyQuest = false,
                statusBanner = "New Daily Quest generated.",
            )
        }
    }

    fun resetAllProgress() {
        penaltyTimerJob?.cancel()
        pedometerController.stopListeningOnly()
        store.resetAll()
        val freshProfile = UserProfile()
        val freshQuest = DailyQuest(
            dateKey = QuestMath.todayKey(),
            targetPushUps = freshProfile.targetPushUps,
            targetSitUps = freshProfile.targetSitUps,
            targetSquats = freshProfile.targetSquats,
            targetRunMeters = freshProfile.targetRunMeters,
        )
        store.saveProfile(freshProfile)
        store.saveQuest(freshQuest)
        runCatching {
            QuestAlarmManager.scheduleDailyAlarm(
                appContext,
                freshProfile.alarmEnabled,
                freshProfile.alarmHour,
                freshProfile.alarmMinute,
            )
        }
        _uiState.value = QuestUiState(
            profile = freshProfile,
            quest = freshQuest,
            accountEmail = accountEmail,
            accountDisplayName = accountDisplayName,
            encryptionLabel = store.encryptionLabel,
            statusBanner = "System reset. Your journey begins again at Level 1.",
        )
    }

    // endregion

    override fun onCleared() {
        penaltyTimerJob?.cancel()
        autoSyncJob?.cancel()
        activeSyncKey?.zeroize()
        activeSyncKey = null
        pedometerController.stopListeningOnly()
        super.onCleared()
    }
}
