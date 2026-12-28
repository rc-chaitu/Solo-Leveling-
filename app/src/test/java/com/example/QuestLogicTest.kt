package com.example

import com.example.data.AchievementsCatalog
import com.example.data.HunterRank
import com.example.data.PlayerStats
import com.example.data.QuestMath
import com.example.data.QuotaChangeType
import com.example.data.QuotaDraft
import com.example.data.UserProfile
import com.example.ui.theme.LevelThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestLogicTest {

    @Test
    fun attributesDefaultToZero() {
        val stats = PlayerStats()
        assertEquals(0, stats.str)
        assertEquals(0, stats.agi)
        assertEquals(0, stats.vit)
        assertEquals(0, stats.intl)
        assertEquals(0, stats.per)
        assertEquals(0, stats.totalAllocated)
    }

    @Test
    fun runningProgressStopsAtDailyGoal() {
        val capped = QuestMath.capRunMeters(current = 9_500L, delta = 2_000L, goal = 10_000L)
        assertEquals(10_000L, capped)
        val staysCapped = QuestMath.capRunMeters(current = 10_000L, delta = 1_500L, goal = 10_000L)
        assertEquals(10_000L, staysCapped)
    }

    @Test
    fun quotaChangeClassifiesDecreaseAndIncreaseCorrectly() {
        val profile = UserProfile(targetPushUps = 100L, targetSitUps = 100L, targetSquats = 100L, targetRunMeters = 10_000L)
        val lower = QuotaDraft("Hunter", 80L, 100L, 100L, 10_000L)
        val higher = QuotaDraft("Hunter", 120L, 100L, 100L, 10_000L)
        assertEquals(QuotaChangeType.DECREASE, QuestMath.classifyQuotaChange(profile, lower))
        assertEquals(QuotaChangeType.INCREASE, QuestMath.classifyQuotaChange(profile, higher))
    }

    @Test
    fun level100UnlocksMonarchOfStrengthAndPurpleTheme() {
        assertFalse(LevelThemes.forLevel(1).isShadowMonarch)
        assertTrue(LevelThemes.forLevel(100).isShadowMonarch)
        assertEquals("Shadow Monarch", LevelThemes.forLevel(100).tierName)

        val (cappedLevel, _) = QuestMath.applyXp(level = 99, currentXp = 0L, xpGain = 500_000L)
        assertEquals(QuestMath.MAX_LEVEL, cappedLevel)

        val monarch = UserProfile(level = cappedLevel)
        assertTrue(monarch.isMonarchOfStrength)
        assertEquals(HunterRank.SM, monarch.rank)
        assertEquals("Monarch of Strength", monarch.rank.title)
        assertEquals(1f, monarch.xpProgress, 0.0001f)
        assertTrue(AchievementsCatalog.unlockedFor(monarch).any { it.id == "lvl_100" && it.title == "Monarch of Strength" })
    }

    @Test
    fun reconcileAutomaticallyUnlocksLevelBadgesOnce() {
        val profile = UserProfile(level = 25, availableStatPoints = 0)
        val (reconciled, newlyUnlocked) = AchievementsCatalog.reconcile(profile)
        assertTrue(newlyUnlocked.any { it.id == "lvl_10" })
        assertTrue(newlyUnlocked.any { it.id == "lvl_25" })
        assertTrue(reconciled.unlockedBadgeIds.containsAll(listOf("lvl_10", "lvl_25")))
        assertEquals(4, reconciled.availableStatPoints)

        // Running reconcile again must not double-grant points
        val (secondProfile, secondUnlocked) = AchievementsCatalog.reconcile(reconciled)
        assertTrue(secondUnlocked.isEmpty())
        assertEquals(4, secondProfile.availableStatPoints)
    }

    @Test
    fun defaultAlarmIs5Am() {
        val profile = UserProfile()
        assertTrue(profile.alarmEnabled)
        assertEquals(5, profile.alarmHour)
        assertEquals(0, profile.alarmMinute)
    }
}
