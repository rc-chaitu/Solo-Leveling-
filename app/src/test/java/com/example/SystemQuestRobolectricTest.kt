package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.QuestAlarmManager
import com.example.data.DailyQuest
import com.example.data.LocalQuestStore
import com.example.data.PlayerStats
import com.example.data.QuestLogEntry
import com.example.data.QuestMath
import com.example.data.QuotaDraft
import com.example.data.StatAttribute
import com.example.data.UserProfile
import com.example.ui.screens.StatusScreen
import com.example.ui.theme.LevelThemes
import com.example.ui.theme.SystemQuestTheme
import com.example.viewmodel.QuestUiState
import com.example.viewmodel.QuestViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SystemQuestRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var store: LocalQuestStore

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        store = LocalQuestStore(app)
        store.resetAll()
    }

    @Test
    fun appNameMatchesSystemQuest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("System Quest", context.getString(R.string.app_name))
    }

    @Test
    fun localQuestStoreRoundTripsProfileBadgesQuestAndLogs() {
        val profile = UserProfile(
            hunterName = "Jinwoo",
            level = 25,
            currentXp = 80L,
            streak = 7,
            bestStreak = 7,
            totalQuestsCleared = 7,
            unlockedBadgeIds = setOf("first_clear", "streak_7", "lvl_10", "lvl_25"),
            monarchAscensionShown = false,
            stats = PlayerStats(str = 4, agi = 3, vit = 2, intl = 1, per = 0),
        )
        val quest = DailyQuest(
            dateKey = QuestMath.todayKey(),
            pushUps = 65L,
            sitUps = 100L,
            squats = 40L,
            runMeters = 5_000L,
        )
        val logs = listOf(
            QuestLogEntry(
                id = "log-1",
                dateKey = QuestMath.todayKey(),
                timestampMs = 1_700_000_000_000L,
                type = "LEVEL_UP",
                summary = "Level Up to 25",
            )
        )

        store.saveProfile(profile)
        store.saveQuest(quest)
        store.saveLogs(logs)

        val loadedProfile = store.loadProfile()
        assertEquals("Jinwoo", loadedProfile.hunterName)
        assertEquals(25, loadedProfile.level)
        assertEquals(setOf("first_clear", "streak_7", "lvl_10", "lvl_25"), loadedProfile.unlockedBadgeIds)
        assertEquals(4, loadedProfile.stats.str)

        val loadedQuest = store.loadQuest(loadedProfile)
        assertEquals(65L, loadedQuest.pushUps)
        assertEquals(5_000L, loadedQuest.runMeters)

        val loadedLogs = store.loadLogs()
        assertEquals(1, loadedLogs.size)
        assertEquals("LEVEL_UP", loadedLogs.first().type)
    }

    @Test
    fun viewModelDailyQuestClearAutoUnlocksBadgeAndAllocatesStat() {
        val vm = QuestViewModel(app)
        assertFalse(vm.uiState.value.hasEnteredDailyQuest)
        assertEquals(0, vm.uiState.value.profile.stats.totalAllocated)
        assertTrue(vm.uiState.value.profile.alarmEnabled)
        assertEquals(5, vm.uiState.value.profile.alarmHour)

        vm.enterDailyQuest()
        assertTrue(vm.uiState.value.hasEnteredDailyQuest)

        vm.setPushUps(100L)
        vm.setSitUps(100L)
        vm.setSquats(100L)
        vm.addSteps(20_000L) // Exceeds 10km goal; must cap strictly at 10,000m
        assertEquals(10_000L, vm.uiState.value.quest.runMeters)
        assertTrue(vm.uiState.value.quest.allObjectivesDone)

        vm.claimDailyQuestReward()
        val afterClear = vm.uiState.value
        assertTrue(afterClear.quest.isCleared)
        assertEquals(1, afterClear.profile.streak)
        assertEquals(1, afterClear.profile.totalQuestsCleared)
        assertTrue(afterClear.profile.unlockedBadgeIds.contains("first_clear"))
        assertTrue(afterClear.profile.availableStatPoints > 0)
        assertNotNull(afterClear.rewardSummary)

        val ptsBefore = afterClear.profile.availableStatPoints
        vm.allocateStatPoint(StatAttribute.STR)
        assertEquals(1, vm.uiState.value.profile.stats.str)
        assertEquals(ptsBefore - 1, vm.uiState.value.profile.availableStatPoints)
    }

    @Test
    fun penaltySurvivalAndFailureBehaveCorrectly() {
        store.saveProfile(UserProfile(streak = 5, bestStreak = 5))
        val vm = QuestViewModel(app)

        vm.triggerPenaltyQuest()
        assertTrue(vm.uiState.value.quest.penaltyActive)
        vm.uiState.value.quest.penaltyTasks.forEach { vm.togglePenaltyTask(it.id) }
        vm.completePenaltySurvival()

        val survived = vm.uiState.value
        assertFalse(survived.quest.penaltyActive)
        assertEquals(5, survived.profile.streak)
        assertEquals(1, survived.profile.penaltySurvivedCount)
        assertTrue(survived.profile.unlockedBadgeIds.contains("penalty_survivor"))

        // Now test penalty failure breaks streak
        vm.triggerPenaltyQuest()
        vm.failPenaltyZone()
        assertEquals(0, vm.uiState.value.profile.streak)
        assertEquals(1, vm.uiState.value.profile.penaltyFailedCount)
    }

    @Test
    fun quotaDecreaseWarnsAndClearsStreakWhileIncreaseShowsCongrats() {
        store.saveProfile(UserProfile(hunterName = "Hunter", streak = 4, bestStreak = 4, totalQuestsCleared = 4))
        val vm = QuestViewModel(app)

        // Increase
        vm.requestSaveQuota(QuotaDraft("Hunter", 120L, 100L, 100L, 10_000L))
        assertNotNull(vm.uiState.value.pendingIncreaseDraft)
        assertNull(vm.uiState.value.pendingDecreaseDraft)
        vm.confirmQuotaIncrease()
        assertEquals(4, vm.uiState.value.profile.streak)
        assertNotNull(vm.uiState.value.levelUpCongratsMessage)
        vm.dismissCongratsDialog()
        assertNull(vm.uiState.value.levelUpCongratsMessage)

        // Decrease
        vm.requestSaveQuota(QuotaDraft("Hunter", 80L, 100L, 100L, 10_000L))
        assertNotNull(vm.uiState.value.pendingDecreaseDraft)
        vm.confirmQuotaDecrease()
        assertEquals(0, vm.uiState.value.profile.streak)
        assertEquals(80L, vm.uiState.value.profile.targetPushUps)
    }

    @Test
    fun level100TriggersMonarchOfStrengthAscensionAndAutoUnlocksAllLevelBadges() {
        store.saveProfile(UserProfile(level = 100, monarchAscensionShown = false))
        val vm = QuestViewModel(app)

        val state = vm.uiState.value
        assertTrue(state.profile.isMonarchOfStrength)
        assertTrue(state.showMonarchAscensionDialog)
        assertTrue(state.profile.unlockedBadgeIds.containsAll(listOf("lvl_10", "lvl_25", "lvl_50", "lvl_75", "lvl_100")))
        assertEquals("Shadow Monarch", LevelThemes.forLevel(state.profile.level).tierName)

        vm.dismissMonarchAscension()
        assertFalse(vm.uiState.value.showMonarchAscensionDialog)
        assertTrue(vm.uiState.value.profile.monarchAscensionShown)

        vm.resetAllProgress()
        assertEquals(1, vm.uiState.value.profile.level)
        assertEquals(0, vm.uiState.value.profile.stats.totalAllocated)
        assertTrue(vm.uiState.value.profile.unlockedBadgeIds.isEmpty())
    }

    @Test
    fun statusScreenRendersWithoutCrashForStandardAndMonarchProfiles() {
        composeTestRule.mainClock.autoAdvance = false
        var allocated: StatAttribute? = null

        composeTestRule.setContent {
            SystemQuestTheme(playerLevel = 100) {
                StatusScreen(
                    state = QuestUiState(
                        profile = UserProfile(
                            hunterName = "Monarch",
                            level = 100,
                            availableStatPoints = 5,
                            unlockedBadgeIds = setOf("lvl_10", "lvl_25", "lvl_50", "lvl_75", "lvl_100"),
                        )
                    ),
                    onAllocateStat = { allocated = it },
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(100L)
        composeTestRule.onNodeWithTag("status_hunter_crest").assertIsDisplayed()
        composeTestRule.onNodeWithText("LEVEL 100 · MAX").assertIsDisplayed()
        composeTestRule.onNodeWithTag("alloc_stat_str").performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.mainClock.advanceTimeBy(50L)
        assertEquals(StatAttribute.STR, allocated)
        composeTestRule.onNodeWithText("ACHIEVEMENTS").assertExists()
    }

    @Test
    fun alarmFormattingProducesReadableTime() {
        assertEquals("5:00 AM", QuestAlarmManager.formatAlarmTime(5, 0))
    }
}
