package com.example.data

enum class BadgeCategory(val label: String) {
    LEVEL("Level"),
    STREAK("Streak"),
    VOLUME("Volume"),
    PENALTY("Survival"),
}

data class AchievementBadge(
    val id: String,
    val title: String,
    val description: String,
    val category: BadgeCategory,
    val requirementText: String,
    val bonusStatPoints: Int = 1,
    val progressOf: (UserProfile) -> Pair<Long, Long>,
    val isUnlocked: (UserProfile) -> Boolean,
) {
    fun progressFraction(profile: UserProfile): Float {
        val (cur, goal) = progressOf(profile)
        return (cur.toFloat() / goal.coerceAtLeast(1L)).coerceIn(0f, 1f)
    }

    fun progressLabel(profile: UserProfile): String {
        val (cur, goal) = progressOf(profile)
        val clamped = cur.coerceAtMost(goal)
        return "$clamped / $goal"
    }
}

object AchievementsCatalog {
    val ALL: List<AchievementBadge> = listOf(
        AchievementBadge(
            id = "first_clear",
            title = "First Awakening",
            description = "Complete your very first Daily Quest.",
            category = BadgeCategory.STREAK,
            requirementText = "1 Quest",
            bonusStatPoints = 1,
            progressOf = { it.totalQuestsCleared.toLong() to 1L },
            isUnlocked = { it.totalQuestsCleared >= 1 },
        ),
        AchievementBadge(
            id = "streak_3",
            title = "Iron Habit",
            description = "Hold a 3-day consecutive quest streak.",
            category = BadgeCategory.STREAK,
            requirementText = "3-Day Streak",
            bonusStatPoints = 1,
            progressOf = { it.bestStreak.toLong() to 3L },
            isUnlocked = { it.bestStreak >= 3 },
        ),
        AchievementBadge(
            id = "streak_7",
            title = "Unbroken Week",
            description = "Complete daily quests for 7 straight days.",
            category = BadgeCategory.STREAK,
            requirementText = "7-Day Streak",
            bonusStatPoints = 2,
            progressOf = { it.bestStreak.toLong() to 7L },
            isUnlocked = { it.bestStreak >= 7 },
        ),
        AchievementBadge(
            id = "streak_30",
            title = "System Sovereign",
            description = "Maintain an unstoppable 30-day streak.",
            category = BadgeCategory.STREAK,
            requirementText = "30-Day Streak",
            bonusStatPoints = 3,
            progressOf = { it.bestStreak.toLong() to 30L },
            isUnlocked = { it.bestStreak >= 30 },
        ),
        AchievementBadge(
            id = "pushups_500",
            title = "Steel Arms",
            description = "Log 500 lifetime push-ups.",
            category = BadgeCategory.VOLUME,
            requirementText = "500 Push-ups",
            bonusStatPoints = 1,
            progressOf = { it.totalPushUpsAllTime to 500L },
            isUnlocked = { it.totalPushUpsAllTime >= 500L },
        ),
        AchievementBadge(
            id = "pushups_2000",
            title = "Titan Press",
            description = "Log 2,000 lifetime push-ups.",
            category = BadgeCategory.VOLUME,
            requirementText = "2,000 Push-ups",
            bonusStatPoints = 2,
            progressOf = { it.totalPushUpsAllTime to 2_000L },
            isUnlocked = { it.totalPushUpsAllTime >= 2_000L },
        ),
        AchievementBadge(
            id = "runner_25k",
            title = "Swift Shadow",
            description = "Accumulate 25 km of logged running/steps.",
            category = BadgeCategory.VOLUME,
            requirementText = "25 km Total",
            bonusStatPoints = 2,
            progressOf = { (it.totalRunMetersAllTime / 1000L) to 25L },
            isUnlocked = { it.totalRunMetersAllTime >= 25_000L },
        ),
        AchievementBadge(
            id = "penalty_survivor",
            title = "Penalty Survivor",
            description = "Finish all calisthenics tasks inside the 4-hour Penalty Zone.",
            category = BadgeCategory.PENALTY,
            requirementText = "1 Penalty Clear",
            bonusStatPoints = 2,
            progressOf = { it.penaltySurvivedCount.toLong() to 1L },
            isUnlocked = { it.penaltySurvivedCount >= 1 },
        ),
        AchievementBadge(
            id = "lvl_10",
            title = "Vanguard Teal",
            description = "Automatically unlocked at Level 10 with Vanguard Teal HUD.",
            category = BadgeCategory.LEVEL,
            requirementText = "Lv. 10",
            bonusStatPoints = 2,
            progressOf = { it.level.toLong() to 10L },
            isUnlocked = { it.level >= 10 },
        ),
        AchievementBadge(
            id = "lvl_25",
            title = "Striker Cobalt",
            description = "Automatically unlocked at Level 25 with Striker Cobalt HUD.",
            category = BadgeCategory.LEVEL,
            requirementText = "Lv. 25",
            bonusStatPoints = 2,
            progressOf = { it.level.toLong() to 25L },
            isUnlocked = { it.level >= 25 },
        ),
        AchievementBadge(
            id = "lvl_50",
            title = "Monarch Gold",
            description = "Automatically unlocked at Level 50 with Monarch Gold HUD.",
            category = BadgeCategory.LEVEL,
            requirementText = "Lv. 50",
            bonusStatPoints = 3,
            progressOf = { it.level.toLong() to 50L },
            isUnlocked = { it.level >= 50 },
        ),
        AchievementBadge(
            id = "lvl_75",
            title = "Apex Crimson",
            description = "Automatically unlocked at Level 75 with Apex Crimson HUD.",
            category = BadgeCategory.LEVEL,
            requirementText = "Lv. 75",
            bonusStatPoints = 3,
            progressOf = { it.level.toLong() to 75L },
            isUnlocked = { it.level >= 75 },
        ),
        AchievementBadge(
            id = "lvl_100",
            title = "Monarch of Strength",
            description = "Reach Level 100 to become the power of a Monarch of Strength.",
            category = BadgeCategory.LEVEL,
            requirementText = "Lv. 100",
            bonusStatPoints = 10,
            progressOf = { it.level.toLong() to 100L },
            isUnlocked = { it.level >= 100 },
        ),
        AchievementBadge(
            id = "boss_first",
            title = "Raid Breaker",
            description = "Defeat your first auto-scaling Weekly Boss Challenge.",
            category = BadgeCategory.PENALTY,
            requirementText = "1 Boss Clear",
            bonusStatPoints = 2,
            progressOf = { it.bossesDefeatedCount.toLong() to 1L },
            isUnlocked = { it.bossesDefeatedCount >= 1 },
        ),
        AchievementBadge(
            id = "boss_5",
            title = "Gate Conqueror",
            description = "Defeat 5 Weekly Boss Challenges across your training.",
            category = BadgeCategory.PENALTY,
            requirementText = "5 Boss Clears",
            bonusStatPoints = 4,
            progressOf = { it.bossesDefeatedCount.toLong() to 5L },
            isUnlocked = { it.bossesDefeatedCount >= 5 },
        ),
    )

    fun unlockedFor(profile: UserProfile): List<AchievementBadge> =
        ALL.filter { it.id in profile.unlockedBadgeIds || it.isUnlocked(profile) }

    /**
     * Automatically evaluates every achievement against current player progress,
     * persists newly unlocked IDs, and grants bonus stat points once per badge.
     */
    fun reconcile(profile: UserProfile): Pair<UserProfile, List<AchievementBadge>> {
        val newlyUnlocked = ALL.filter { badge ->
            badge.id !in profile.unlockedBadgeIds && badge.isUnlocked(profile)
        }
        if (newlyUnlocked.isEmpty()) return profile to emptyList()

        val bonusPts = newlyUnlocked.sumOf { it.bonusStatPoints }
        val updatedIds = profile.unlockedBadgeIds + newlyUnlocked.map { it.id }
        val updatedProfile = profile.copy(
            unlockedBadgeIds = updatedIds,
            availableStatPoints = profile.availableStatPoints + bonusPts,
        )
        return updatedProfile to newlyUnlocked
    }
}
