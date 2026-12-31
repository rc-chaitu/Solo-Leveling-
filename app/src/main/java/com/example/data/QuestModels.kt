package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HunterRank(val code: String, val title: String, val minLevel: Int) {
    E("E", "Awakened", 1),
    D("D", "Challenger", 10),
    C("C", "Vanguard", 25),
    B("B", "Striker", 45),
    A("A", "Champion", 65),
    S("S", "National", 80),
    SM("SM", "Monarch of Strength", 100);

    companion object {
        fun forLevel(level: Int): HunterRank = when {
            level >= 100 -> SM
            level >= 80 -> S
            level >= 65 -> A
            level >= 45 -> B
            level >= 25 -> C
            level >= 10 -> D
            else -> E
        }
    }
}

enum class StatAttribute(val code: String, val label: String) {
    STR("STR", "Strength"),
    AGI("AGI", "Agility"),
    VIT("VIT", "Vitality"),
    INT("INT", "Intelligence"),
    PER("PER", "Perception"),
}

/** Attributes default strictly to 0 and grow via daily quest stat points. */
data class PlayerStats(
    val str: Int = 0,
    val agi: Int = 0,
    val vit: Int = 0,
    val intl: Int = 0,
    val per: Int = 0,
) {
    fun get(attr: StatAttribute): Int = when (attr) {
        StatAttribute.STR -> str
        StatAttribute.AGI -> agi
        StatAttribute.VIT -> vit
        StatAttribute.INT -> intl
        StatAttribute.PER -> per
    }

    fun increment(attr: StatAttribute): PlayerStats = when (attr) {
        StatAttribute.STR -> copy(str = str + 1)
        StatAttribute.AGI -> copy(agi = agi + 1)
        StatAttribute.VIT -> copy(vit = vit + 1)
        StatAttribute.INT -> copy(intl = intl + 1)
        StatAttribute.PER -> copy(per = per + 1)
    }

    val totalAllocated: Int get() = str + agi + vit + intl + per
}

data class UserProfile(
    val hunterName: String = "Shadow Candidate",
    val level: Int = 1,
    val currentXp: Long = 0L,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val totalQuestsCleared: Int = 0,
    val penaltySurvivedCount: Int = 0,
    val penaltyFailedCount: Int = 0,
    val totalPushUpsAllTime: Long = 0L,
    val totalSitUpsAllTime: Long = 0L,
    val totalSquatsAllTime: Long = 0L,
    val totalRunMetersAllTime: Long = 0L,
    val availableStatPoints: Int = 0,
    val stats: PlayerStats = PlayerStats(),
    // Daily quest quota targets
    val targetPushUps: Long = 100L,
    val targetSitUps: Long = 100L,
    val targetSquats: Long = 100L,
    val targetRunMeters: Long = 10_000L,
    // Daily quest alarm (default 5:00 AM)
    val alarmEnabled: Boolean = true,
    val alarmHour: Int = 5,
    val alarmMinute: Int = 0,
    // Automated achievement & Level 100 ascension tracking
    val unlockedBadgeIds: Set<String> = emptySet(),
    val monarchAscensionShown: Boolean = false,
    val bossesDefeatedCount: Int = 0,
) {
    val rank: HunterRank get() = HunterRank.forLevel(level)
    val isMonarchOfStrength: Boolean get() = level >= QuestMath.MAX_LEVEL
    val xpForNextLevel: Long get() = QuestMath.xpForNextLevel(level)
    val xpProgress: Float
        get() = if (isMonarchOfStrength) 1f
        else (currentXp.toFloat() / xpForNextLevel.coerceAtLeast(1L)).coerceIn(0f, 1f)
}

data class PenaltyTask(
    val id: String,
    val title: String,
    val description: String,
    val completed: Boolean = false,
)

data class DailyQuest(
    val dateKey: String = QuestMath.todayKey(),
    val pushUps: Long = 0L,
    val sitUps: Long = 0L,
    val squats: Long = 0L,
    val runMeters: Long = 0L,
    val stepsCount: Long = 0L,
    val targetPushUps: Long = 100L,
    val targetSitUps: Long = 100L,
    val targetSquats: Long = 100L,
    val targetRunMeters: Long = 10_000L,
    val isCleared: Boolean = false,
    val penaltyActive: Boolean = false,
    val penaltyEndsAtMs: Long = 0L,
    val penaltyTasks: List<PenaltyTask> = defaultPenaltyTasks(),
    val penaltyOutcome: String? = null, // "SURVIVED" | "BROKEN" | null
) {
    val targetStepsEstimate: Long
        get() = QuestMath.metersToSteps(targetRunMeters)

    val isPushUpsDone: Boolean get() = pushUps >= targetPushUps
    val isSitUpsDone: Boolean get() = sitUps >= targetSitUps
    val isSquatsDone: Boolean get() = squats >= targetSquats
    val isRunningDone: Boolean get() = runMeters >= targetRunMeters

    val allObjectivesDone: Boolean
        get() = isPushUpsDone && isSitUpsDone && isSquatsDone && isRunningDone

    val overallProgress: Float
        get() {
            val p1 = (pushUps.toFloat() / targetPushUps.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val p2 = (sitUps.toFloat() / targetSitUps.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val p3 = (squats.toFloat() / targetSquats.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val p4 = (runMeters.toFloat() / targetRunMeters.coerceAtLeast(1L)).coerceIn(0f, 1f)
            return (p1 + p2 + p3 + p4) / 4f
        }

    val allPenaltyTasksDone: Boolean
        get() = penaltyTasks.isNotEmpty() && penaltyTasks.all { it.completed }

    companion object {
        const val PENALTY_DURATION_MS = 4L * 60L * 60L * 1000L // 4 hours

        fun defaultPenaltyTasks(): List<PenaltyTask> = listOf(
            PenaltyTask("burpees", "40 Burpees", "Full chest-to-floor explosive calisthenics."),
            PenaltyTask("plank", "3-Min Plank Hold", "Accumulate 180s rigid core plank."),
            PenaltyTask("lunges", "60 Walking Lunges", "30 per leg, full range of motion."),
            PenaltyTask("climbers", "100 Mountain Climbers", "Keep steady tempo until complete."),
        )
    }
}

data class QuestLogEntry(
    val id: String,
    val dateKey: String,
    val timestampMs: Long,
    val type: String, // "QUEST_CLEARED" | "PENALTY_SURVIVED" | "STREAK_BROKEN" | "LEVEL_UP"
    val summary: String,
    val pushUps: Long = 0L,
    val sitUps: Long = 0L,
    val squats: Long = 0L,
    val runMeters: Long = 0L,
    val xpEarned: Long = 0L,
)

data class CustomExercise(
    val id: String,
    val name: String,
    val targetReps: Long,
    val currentReps: Long = 0L,
    val unit: String = "reps",
    val step: Long = 5L,
) {
    val isCompleted: Boolean get() = currentReps >= targetReps
    val progress: Float get() = (currentReps.toFloat() / targetReps.coerceAtLeast(1L)).coerceIn(0f, 1f)
}

data class WeeklyBossChallenge(
    val weekKey: String,
    val bossName: String,
    val rankCode: String,
    val targetPushUps: Long,
    val targetSitUps: Long,
    val targetSquats: Long,
    val targetRunMeters: Long,
    val progressPushUps: Long = 0L,
    val progressSitUps: Long = 0L,
    val progressSquats: Long = 0L,
    val progressRunMeters: Long = 0L,
    val bonusXp: Long,
    val bonusStatPoints: Int,
    val defeated: Boolean = false,
) {
    val allTargetsComplete: Boolean
        get() = progressPushUps >= targetPushUps &&
            progressSitUps >= targetSitUps &&
            progressSquats >= targetSquats &&
            progressRunMeters >= targetRunMeters

    val bossHpRemainingFraction: Float
        get() {
            val p1 = (progressPushUps.toFloat() / targetPushUps.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val p2 = (progressSitUps.toFloat() / targetSitUps.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val p3 = (progressSquats.toFloat() / targetSquats.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val p4 = (progressRunMeters.toFloat() / targetRunMeters.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val dealt = (p1 + p2 + p3 + p4) / 4f
            return (1f - dealt).coerceIn(0f, 1f)
        }
}

data class RewardSummary(
    val xpGained: Long,
    val statPointsGained: Int,
    val streakAfter: Int,
    val previousLevel: Int,
    val newLevel: Int,
    val leveledUp: Boolean,
    val newRank: HunterRank,
    val unlockedBadges: List<AchievementBadge> = emptyList(),
    val isMonarchAscension: Boolean = false,
)

data class QuotaDraft(
    val hunterName: String,
    val targetPushUps: Long,
    val targetSitUps: Long,
    val targetSquats: Long,
    val targetRunMeters: Long,
)

enum class QuotaChangeType { NONE, NAME_ONLY, DECREASE, INCREASE }

object QuestMath {
    const val MAX_LEVEL = 100
    const val METERS_PER_STEP = 0.76
    const val BASE_QUEST_XP = 150L
    const val BASE_STAT_POINTS = 3

    fun todayKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    /** ISO week key (Monday start) so weekly bosses automatically reset every Monday. */
    fun currentWeekKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMs
        }
        val year = if (cal.get(Calendar.MONTH) == Calendar.JANUARY && cal.get(Calendar.WEEK_OF_YEAR) >= 52) {
            cal.get(Calendar.YEAR) - 1
        } else if (cal.get(Calendar.MONTH) == Calendar.DECEMBER && cal.get(Calendar.WEEK_OF_YEAR) == 1) {
            cal.get(Calendar.YEAR) + 1
        } else {
            cal.get(Calendar.YEAR)
        }
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    /** Generates an auto-scaled Weekly Boss Challenge based on the player's current level. */
    fun generateWeeklyBoss(level: Int, weekKey: String = currentWeekKey()): WeeklyBossChallenge {
        val safeLevel = level.coerceIn(1, MAX_LEVEL)
        val scale = 1.0 + (safeLevel - 1) * 0.045
        val rank = HunterRank.forLevel(safeLevel)
        val bossName = when {
            safeLevel >= 100 -> "Sovereign Titan"
            safeLevel >= 80 -> "Ashborn Sentinel"
            safeLevel >= 65 -> "Crimson Warlord"
            safeLevel >= 45 -> "Ice Bear Alpha"
            safeLevel >= 25 -> "Iron Golem Captain"
            safeLevel >= 10 -> "Steel Fang Lycan"
            else -> "Shadow Goblin Chief"
        }
        val targetPushUps = ((250 * scale) / 10).toLong() * 10L
        val targetSitUps = ((250 * scale) / 10).toLong() * 10L
        val targetSquats = ((300 * scale) / 10).toLong() * 10L
        val targetRunMeters = ((15_000 * (1.0 + (safeLevel - 1) * 0.02)) / 500).toLong() * 500L
        val bonusXp = 450L + (safeLevel * 25L)
        val bonusStats = 4 + (safeLevel / 20)

        return WeeklyBossChallenge(
            weekKey = weekKey,
            bossName = bossName,
            rankCode = rank.code,
            targetPushUps = targetPushUps.coerceAtLeast(250L),
            targetSitUps = targetSitUps.coerceAtLeast(250L),
            targetSquats = targetSquats.coerceAtLeast(300L),
            targetRunMeters = targetRunMeters.coerceAtLeast(15_000L),
            bonusXp = bonusXp,
            bonusStatPoints = bonusStats,
        )
    }

    fun daysUntilNextMonday(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance(Locale.US).apply { timeInMillis = nowMs }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (dow + 5) % 7
        return (7 - daysFromMonday).coerceIn(1, 7)
    }

    fun xpForNextLevel(level: Int): Long {
        val safeLevel = level.coerceAtLeast(1)
        return 120L + (safeLevel - 1) * 45L
    }

    fun metersToSteps(meters: Long): Long =
        (meters.coerceAtLeast(0L) / METERS_PER_STEP).toLong().coerceAtLeast(1L)

    fun stepsToMeters(steps: Long): Long =
        (steps.coerceAtLeast(0L) * METERS_PER_STEP).toLong()

    /** Running progress strictly capped so it never exceeds today's goal. */
    fun capRunMeters(current: Long, delta: Long, goal: Long): Long {
        val safeGoal = goal.coerceAtLeast(1L)
        if (current >= safeGoal) return safeGoal
        return (current + delta.coerceAtLeast(0L)).coerceIn(0L, safeGoal)
    }

    fun capSteps(currentMeters: Long, deltaSteps: Long, goalMeters: Long): Pair<Long, Long> {
        val safeGoal = goalMeters.coerceAtLeast(1L)
        val deltaMeters = stepsToMeters(deltaSteps)
        val newMeters = capRunMeters(currentMeters, deltaMeters, safeGoal)
        val newSteps = metersToSteps(newMeters).coerceAtMost(metersToSteps(safeGoal))
        return newSteps to newMeters
    }

    fun formatMetersAsKm(meters: Long): String {
        val km = meters.coerceAtLeast(0L) / 1000.0
        return if (meters % 1000L == 0L) "${meters / 1000L}km"
        else String.format(Locale.US, "%.1fkm", km)
    }

    fun formatCountdown(remainingMs: Long): String {
        val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun classifyQuotaChange(current: UserProfile, draft: QuotaDraft): QuotaChangeType {
        val decreased = draft.targetPushUps < current.targetPushUps ||
            draft.targetSitUps < current.targetSitUps ||
            draft.targetSquats < current.targetSquats ||
            draft.targetRunMeters < current.targetRunMeters
        if (decreased) return QuotaChangeType.DECREASE

        val increased = draft.targetPushUps > current.targetPushUps ||
            draft.targetSitUps > current.targetSitUps ||
            draft.targetSquats > current.targetSquats ||
            draft.targetRunMeters > current.targetRunMeters
        if (increased) return QuotaChangeType.INCREASE

        return if (draft.hunterName.trim() != current.hunterName) QuotaChangeType.NAME_ONLY else QuotaChangeType.NONE
    }

    fun applyXp(level: Int, currentXp: Long, xpGain: Long): Pair<Int, Long> {
        var lvl = level.coerceIn(1, MAX_LEVEL)
        if (lvl >= MAX_LEVEL) {
            return MAX_LEVEL to xpForNextLevel(MAX_LEVEL)
        }
        var xp = currentXp.coerceAtLeast(0L) + xpGain.coerceAtLeast(0L)
        while (lvl < MAX_LEVEL && xp >= xpForNextLevel(lvl)) {
            xp -= xpForNextLevel(lvl)
            lvl++
        }
        if (lvl >= MAX_LEVEL) {
            return MAX_LEVEL to xpForNextLevel(MAX_LEVEL)
        }
        return lvl to xp
    }

    fun buildLevelUpCongratsNote(profile: UserProfile, draft: QuotaDraft): String {
        val parts = mutableListOf<String>()
        parts.add("Outstanding resolve, ${draft.hunterName.ifBlank { profile.hunterName }}!")
        if (profile.totalQuestsCleared > 0) {
            parts.add("You have cleared ${profile.totalQuestsCleared} daily quest${if (profile.totalQuestsCleared == 1) "" else "s"} with a best streak of ${profile.bestStreak} day${if (profile.bestStreak == 1) "" else "s"}.")
        }
        if (profile.totalPushUpsAllTime > 0 || profile.totalRunMetersAllTime > 0) {
            parts.add("Lifetime volume: ${profile.totalPushUpsAllTime} push-ups and ${formatMetersAsKm(profile.totalRunMetersAllTime)} run.")
        }
        parts.add("New targets locked in: ${draft.targetPushUps} push-ups · ${draft.targetSitUps} sit-ups · ${draft.targetSquats} squats · ${formatMetersAsKm(draft.targetRunMeters)}.")
        return parts.joinToString(" ")
    }
}
