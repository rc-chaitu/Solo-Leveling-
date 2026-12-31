package com.example.data

import android.content.Context
import com.example.security.AesGcmDataCipher
import com.example.security.DataCipher
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-account encrypted persistence for System Quest.
 *
 * Every profile, daily quest, and workout log blob is encrypted with AES-256-GCM (Android Keystore
 * on device) and authenticated with the signed-in Google account UID as GCM AAD so one account
 * can never read or tamper with another account's encrypted records.
 */
class LocalQuestStore(
    context: Context,
    private val userId: String = "default_local",
    private val cipher: DataCipher = AesGcmDataCipher.forAndroidKeystoreOrTestFallback(userId),
) {

    private val accountHash = AesGcmDataCipher.sha256HexPrefix(userId)
    private val prefs = context.applicationContext.getSharedPreferences(
        "${PREFS_PREFIX}_$accountHash",
        Context.MODE_PRIVATE,
    )

    val encryptionLabel: String get() = cipher.algorithmLabel
    val isHardwareKeystore: Boolean get() = cipher.isHardwareKeystore

    /** Raw stored value (encrypted ciphertext) exposed solely for security verification tests. */
    fun rawEncryptedEntryForVerification(key: String): String? = prefs.getString(key, null)

    private fun putEncrypted(key: String, json: String) {
        val ciphertext = cipher.encrypt(json, associatedUserId = userId)
        prefs.edit().putString(key, ciphertext).apply()
    }

    private fun getDecrypted(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return cipher.decrypt(stored, associatedUserId = userId)
    }

    fun loadProfile(defaultHunterName: String = "Shadow Candidate"): UserProfile {
        val raw = getDecrypted(KEY_PROFILE) ?: return UserProfile(hunterName = defaultHunterName)
        return runCatching {
            val o = JSONObject(raw)
            val s = o.optJSONObject("stats")
            UserProfile(
                hunterName = o.optString("hunterName", defaultHunterName),
                level = o.optInt("level", 1).coerceIn(1, QuestMath.MAX_LEVEL),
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
                bossesDefeatedCount = o.optInt("bossesDefeatedCount", 0).coerceAtLeast(0),
            )
        }.getOrDefault(UserProfile(hunterName = defaultHunterName))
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
            put("bossesDefeatedCount", profile.bossesDefeatedCount)
        }
        putEncrypted(KEY_PROFILE, o.toString())
    }

    fun loadQuest(profile: UserProfile): DailyQuest {
        val today = QuestMath.todayKey()
        val raw = getDecrypted(KEY_QUEST) ?: return freshQuestForToday(today, profile)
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
        putEncrypted(KEY_QUEST, o.toString())
    }

    fun loadLogs(): List<QuestLogEntry> {
        val raw = getDecrypted(KEY_LOGS) ?: return emptyList()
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
        putEncrypted(KEY_LOGS, arr.toString())
    }

    fun loadCustomExercises(): List<CustomExercise> {
        val raw = getDecrypted(KEY_CUSTOM_EXERCISES) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val o = arr.getJSONObject(idx)
                CustomExercise(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    targetReps = o.optLong("targetReps", 20L).coerceAtLeast(1L),
                    currentReps = o.optLong("currentReps", 0L).coerceAtLeast(0L),
                    unit = o.optString("unit", "reps").ifBlank { "reps" },
                    step = o.optLong("step", 5L).coerceAtLeast(1L),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCustomExercises(exercises: List<CustomExercise>) {
        val arr = JSONArray().apply {
            exercises.take(30).forEach { e ->
                put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("name", e.name)
                        put("targetReps", e.targetReps)
                        put("currentReps", e.currentReps)
                        put("unit", e.unit)
                        put("step", e.step)
                    }
                )
            }
        }
        putEncrypted(KEY_CUSTOM_EXERCISES, arr.toString())
    }

    fun loadWeeklyBoss(profile: UserProfile): WeeklyBossChallenge {
        val currentWeek = QuestMath.currentWeekKey()
        val raw = getDecrypted(KEY_WEEKLY_BOSS) ?: return QuestMath.generateWeeklyBoss(profile.level, currentWeek)
        return runCatching {
            val o = JSONObject(raw)
            val savedWeek = o.optString("weekKey", "")
            if (savedWeek != currentWeek) {
                return QuestMath.generateWeeklyBoss(profile.level, currentWeek)
            }
            WeeklyBossChallenge(
                weekKey = currentWeek,
                bossName = o.optString("bossName", "Shadow Goblin Chief"),
                rankCode = o.optString("rankCode", profile.rank.code),
                targetPushUps = o.optLong("targetPushUps", 250L).coerceAtLeast(1L),
                targetSitUps = o.optLong("targetSitUps", 250L).coerceAtLeast(1L),
                targetSquats = o.optLong("targetSquats", 300L).coerceAtLeast(1L),
                targetRunMeters = o.optLong("targetRunMeters", 15_000L).coerceAtLeast(500L),
                progressPushUps = o.optLong("progressPushUps", 0L).coerceAtLeast(0L),
                progressSitUps = o.optLong("progressSitUps", 0L).coerceAtLeast(0L),
                progressSquats = o.optLong("progressSquats", 0L).coerceAtLeast(0L),
                progressRunMeters = o.optLong("progressRunMeters", 0L).coerceAtLeast(0L),
                bonusXp = o.optLong("bonusXp", 450L).coerceAtLeast(100L),
                bonusStatPoints = o.optInt("bonusStatPoints", 4).coerceAtLeast(1),
                defeated = o.optBoolean("defeated", false),
            )
        }.getOrElse { QuestMath.generateWeeklyBoss(profile.level, currentWeek) }
    }

    fun saveWeeklyBoss(boss: WeeklyBossChallenge) {
        val o = JSONObject().apply {
            put("weekKey", boss.weekKey)
            put("bossName", boss.bossName)
            put("rankCode", boss.rankCode)
            put("targetPushUps", boss.targetPushUps)
            put("targetSitUps", boss.targetSitUps)
            put("targetSquats", boss.targetSquats)
            put("targetRunMeters", boss.targetRunMeters)
            put("progressPushUps", boss.progressPushUps)
            put("progressSitUps", boss.progressSitUps)
            put("progressSquats", boss.progressSquats)
            put("progressRunMeters", boss.progressRunMeters)
            put("bonusXp", boss.bonusXp)
            put("bonusStatPoints", boss.bonusStatPoints)
            put("defeated", boss.defeated)
        }
        putEncrypted(KEY_WEEKLY_BOSS, o.toString())
    }

    fun exportSnapshot(defaultProfile: UserProfile): PlaintextBackupSnapshot {
        val profileJson = getDecrypted(KEY_PROFILE) ?: run {
            saveProfile(defaultProfile)
            getDecrypted(KEY_PROFILE) ?: "{}"
        }
        val questJson = getDecrypted(KEY_QUEST) ?: "{}"
        val logsJson = getDecrypted(KEY_LOGS) ?: "[]"
        val customJson = getDecrypted(KEY_CUSTOM_EXERCISES) ?: "[]"
        val bossJson = getDecrypted(KEY_WEEKLY_BOSS) ?: "{}"
        return PlaintextBackupSnapshot(
            profileJson = profileJson,
            questJson = questJson,
            logsJson = logsJson,
            customExercisesJson = customJson,
            weeklyBossJson = bossJson,
        )
    }

    fun importSnapshot(snapshot: PlaintextBackupSnapshot) {
        putEncrypted(KEY_PROFILE, snapshot.profileJson)
        putEncrypted(KEY_QUEST, snapshot.questJson)
        putEncrypted(KEY_LOGS, snapshot.logsJson)
        putEncrypted(KEY_CUSTOM_EXERCISES, snapshot.customExercisesJson)
        putEncrypted(KEY_WEEKLY_BOSS, snapshot.weeklyBossJson)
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
        private const val PREFS_PREFIX = "system_quest_enc_v1"
        const val KEY_PROFILE = "profile_enc"
        const val KEY_QUEST = "quest_enc"
        const val KEY_LOGS = "logs_enc"
        const val KEY_CUSTOM_EXERCISES = "custom_exercises_enc"
        const val KEY_WEEKLY_BOSS = "weekly_boss_enc"
    }
}
