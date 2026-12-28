package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fast, login-free, crash-proof local persistence for System Quest using SharedPreferences + org.json.
 */
class LocalQuestStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadProfile(): UserProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return UserProfile()
        return runCatching {
            val o = JSONObject(raw)
            val s = o.optJSONObject("stats")
            UserProfile(
                hunterName = o.optString("hunterName", "Shadow Candidate"),
                level = o.optInt("level", 1).coerceAtLeast(1),
                currentXp = o.optLong("currentXp", 0L).coerceAtLeast(0L),
                streak = o.optInt("streak", 0).coerceAtLeast(0),
                bestStreak = o.optInt("bestStreak", 0).coerceAtLeast(0),
                totalQuestsCleared = o.optInt("totalQuestsCleared", 0).coerceAtLeast(0),
                penaltySurvivedCount = o.optInt("penaltySurvivedCount", 0).coerceAtLeast(0),
                penaltyFailedCount = o.optInt("penaltyFailedCount", 0).coerceAtLeast(0),
                totalPushUpsAllTime = o.optLong("totalPushUpsAllTime", 0L).coerceAtLeast(0L),
                totalSitUpsAllTime = o.optLong("totalSitUpsAllTime", 0L).coerceAtLeast(0L),
                totalSquatsAllTime = o.optLong("totalSquatsAllTime", 0L).coerceAtLeast(0L),
                totalRunMetersAllTime = o.optLong("totalRunMetersAllTime", 0L).coerceAtLeast(0L),
                availableStatPoints = o.optInt("availableStatPoints", 0).coerceAtLeast(0),
                stats = if (s != null) PlayerStats(
                    str = s.optInt("str", 0),
                    agi = s.optInt("agi", 0),
                    vit = s.optInt("vit", 0),
                    intl = s.optInt("intl", 0),
                    per = s.optInt("per", 0),
                ) else PlayerStats(),
                targetPushUps = o.optLong("targetPushUps", 100L).coerceAtLeast(1L),
                targetSitUps = o.optLong("targetSitUps", 100L).coerceAtLeast(1L),
                targetSquats = o.optLong("targetSquats", 100L).coerceAtLeast(1L),
                targetRunMeters = o.optLong("targetRunMeters", 10_000L).coerceAtLeast(500L),
                alarmEnabled = o.optBoolean("alarmEnabled", true),
                alarmHour = o.optInt("alarmHour", 5).coerceIn(0, 23),
                alarmMinute = o.optInt("alarmMinute", 0).coerceIn(0, 59),
                unlockedBadgeIds = buildSet {
                    val arr = o.optJSONArray("unlockedBadgeIds")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val id = arr.optString(i, "")
                            if (id.isNotBlank()) add(id)
                        }
                    }
                },
                monarchAscensionShown = o.optBoolean("monarchAscensionShown", false),
            )
        }.getOrDefault(UserProfile())
    }

    fun saveProfile(profile: UserProfile) {
        val o = JSONObject().apply {
            put("hunterName", profile.hunterName)
            put("level", profile.level)
            put("currentXp", profile.currentXp)
            put("streak", profile.streak)
            put("bestStreak", profile.bestStreak)
            put("totalQuestsCleared", profile.totalQuestsCleared)
            put("penaltySurvivedCount", profile.penaltySurvivedCount)
            put("penaltyFailedCount", profile.penaltyFailedCount)
            put("totalPushUpsAllTime", profile.totalPushUpsAllTime)
            put("totalSitUpsAllTime", profile.totalSitUpsAllTime)
            put("totalSquatsAllTime", profile.totalSquatsAllTime)
            put("totalRunMetersAllTime", profile.totalRunMetersAllTime)
            put("availableStatPoints", profile.availableStatPoints)
            put(
                "stats",
                JSONObject().apply {
                    put("str", profile.stats.str)
                    put("agi", profile.stats.agi)
                    put("vit", profile.stats.vit)
                    put("intl", profile.stats.intl)
                    put("per", profile.stats.per)
                },
            )
            put("targetPushUps", profile.targetPushUps)
            put("targetSitUps", profile.targetSitUps)
            put("targetSquats", profile.targetSquats)
            put("targetRunMeters", profile.targetRunMeters)
            put("alarmEnabled", profile.alarmEnabled)
            put("alarmHour", profile.alarmHour)
            put("alarmMinute", profile.alarmMinute)
            put("unlockedBadgeIds", JSONArray().apply { profile.unlockedBadgeIds.forEach { put(it) } })
            put("monarchAscensionShown", profile.monarchAscensionShown)
        }
        prefs.edit().putString(KEY_PROFILE, o.toString()).apply()
    }

    fun loadQuest(profile: UserProfile): DailyQuest {
        val today = QuestMath.todayKey()
        val raw = prefs.getString(KEY_QUEST, null)
        if (raw == null) {
            return freshQuestForToday(today, profile)
        }
        return runCatching {
            val o = JSONObject(raw)
            val savedDate = o.optString("dateKey", today)
            if (savedDate != today) {
                return freshQuestForToday(today, profile)
            }
            val tasksArr = o.optJSONArray("penaltyTasks")
            val tasks = if (tasksArr != null && tasksArr.length() > 0) {
                List(tasksArr.length()) { idx ->
                    val t = tasksArr.getJSONObject(idx)
                    PenaltyTask(
                        id = t.getString("id"),
                        title = t.getString("title"),
                        description = t.optString("description", ""),
                        completed = t.optBoolean("completed", false),
                    )
                }
            } else DailyQuest.defaultPenaltyTasks()

            DailyQuest(
                dateKey = today,
                pushUps = o.optLong("pushUps", 0L).coerceAtLeast(0L),
                sitUps = o.optLong("sitUps", 0L).coerceAtLeast(0L),
                squats = o.optLong("squats", 0L).coerceAtLeast(0L),
                runMeters = o.optLong("runMeters", 0L).coerceAtLeast(0L),
                stepsCount = o.optLong("stepsCount", 0L).coerceAtLeast(0L),
                targetPushUps = o.optLong("targetPushUps", profile.targetPushUps).coerceAtLeast(1L),
                targetSitUps = o.optLong("targetSitUps", profile.targetSitUps).coerceAtLeast(1L),
                targetSquats = o.optLong("targetSquats", profile.targetSquats).coerceAtLeast(1L),
                targetRunMeters = o.optLong("targetRunMeters", profile.targetRunMeters).coerceAtLeast(500L),
                isCleared = o.optBoolean("isCleared", false),
                penaltyActive = o.optBoolean("penaltyActive", false),
                penaltyEndsAtMs = o.optLong("penaltyEndsAtMs", 0L),
                penaltyTasks = tasks,
                penaltyOutcome = if (o.isNull("penaltyOutcome")) null else o.optString("penaltyOutcome"),
            )
        }.getOrElse { freshQuestForToday(today, profile) }
    }

    fun saveQuest(quest: DailyQuest) {
        val o = JSONObject().apply {
            put("dateKey", quest.dateKey)
            put("pushUps", quest.pushUps)
            put("sitUps", quest.sitUps)
            put("squats", quest.squats)
            put("runMeters", quest.runMeters)
            put("stepsCount", quest.stepsCount)
            put("targetPushUps", quest.targetPushUps)
            put("targetSitUps", quest.targetSitUps)
            put("targetSquats", quest.targetSquats)
            put("targetRunMeters", quest.targetRunMeters)
            put("isCleared", quest.isCleared)
            put("penaltyActive", quest.penaltyActive)
            put("penaltyEndsAtMs", quest.penaltyEndsAtMs)
            put(
                "penaltyTasks",
                JSONArray().apply {
                    quest.penaltyTasks.forEach { t ->
                        put(
                            JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("description", t.description)
                                put("completed", t.completed)
                            }
                        )
                    }
                },
            )
            put("penaltyOutcome", quest.penaltyOutcome ?: JSONObject.NULL)
        }
        prefs.edit().putString(KEY_QUEST, o.toString()).apply()
    }

    fun loadLogs(): List<QuestLogEntry> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val o = arr.getJSONObject(idx)
                QuestLogEntry(
                    id = o.getString("id"),
                    dateKey = o.getString("dateKey"),
                    timestampMs = o.getLong("timestampMs"),
                    type = o.getString("type"),
                    summary = o.getString("summary"),
                    pushUps = o.optLong("pushUps", 0L),
                    sitUps = o.optLong("sitUps", 0L),
                    squats = o.optLong("squats", 0L),
                    runMeters = o.optLong("runMeters", 0L),
                    xpEarned = o.optLong("xpEarned", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveLogs(logs: List<QuestLogEntry>) {
        val trimmed = logs.take(100)
        val arr = JSONArray().apply {
            trimmed.forEach { l ->
                put(
                    JSONObject().apply {
                        put("id", l.id)
                        put("dateKey", l.dateKey)
                        put("timestampMs", l.timestampMs)
                        put("type", l.type)
                        put("summary", l.summary)
                        put("pushUps", l.pushUps)
                        put("sitUps", l.sitUps)
                        put("squats", l.squats)
                        put("runMeters", l.runMeters)
                        put("xpEarned", l.xpEarned)
                    }
                )
            }
        }
        prefs.edit().putString(KEY_LOGS, arr.toString()).apply()
    }

    fun resetAll() {
        prefs.edit().clear().apply()
    }

    private fun freshQuestForToday(today: String, profile: UserProfile): DailyQuest = DailyQuest(
        dateKey = today,
        targetPushUps = profile.targetPushUps,
        targetSitUps = profile.targetSitUps,
        targetSquats = profile.targetSquats,
        targetRunMeters = profile.targetRunMeters,
    )

    companion object {
        private const val PREFS_NAME = "system_quest_solo_store_v1"
        private const val KEY_PROFILE = "profile_json"
        private const val KEY_QUEST = "quest_json"
        private const val KEY_LOGS = "logs_json"
    }
}
