package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.CustomExercise
import com.example.data.LocalQuestStore
import com.example.data.QuestMath
import com.example.data.UserProfile
import com.example.security.AesGcmDataCipher
import com.example.security.CloudKeyDerivation
import com.example.sensors.PedometerServiceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class CloudSyncAndRpgUpgradeTest {

    @Test
    fun pbkdf2_encrypt_decrypt_roundTrip_and_rejects_wrong_passphrase_or_uid() {
        val salt = CloudKeyDerivation.generateSalt()
        val keyA = CloudKeyDerivation.deriveKey("HunterPassphrase!2026".toCharArray(), salt)
        val keyWrong = CloudKeyDerivation.deriveKey("WrongPassphrase!2026".toCharArray(), salt)

        val secretJson = """{"level":42,"hunterName":"Sung Jin-Woo","streak":12}"""
        val cipher = CloudKeyDerivation.encryptWithKey(secretJson, keyA, associatedUserId = "uid_alpha")

        assertTrue(cipher.startsWith(CloudKeyDerivation.PREFIX_E2E_V1))
        assertFalse(cipher.contains("Sung Jin-Woo"))

        // Valid unlock
        val decrypted = CloudKeyDerivation.decryptWithKey(cipher, keyA, associatedUserId = "uid_alpha")
        assertEquals(secretJson, decrypted)

        // Wrong passphrase must fail closed
        assertNull(CloudKeyDerivation.decryptWithKey(cipher, keyWrong, associatedUserId = "uid_alpha"))

        // Wrong Google UID (AAD mismatch) must fail closed
        assertNull(CloudKeyDerivation.decryptWithKey(cipher, keyA, associatedUserId = "uid_beta"))

        // Tampered ciphertext must fail closed
        val tampered = cipher.dropLast(2) + if (cipher.endsWith("AA")) "BB" else "AA"
        assertNull(CloudKeyDerivation.decryptWithKey(tampered, keyA, associatedUserId = "uid_alpha"))

        keyA.fill(0)
        keyWrong.fill(0)
    }

    @Test
    fun weeklyBoss_scalesAutomaticallyWithLevel_andResetsOnMonday() {
        val bossLv1 = QuestMath.generateWeeklyBoss(level = 1, weekKey = "2026-W53")
        val bossLv50 = QuestMath.generateWeeklyBoss(level = 50, weekKey = "2026-W53")
        val bossLv100 = QuestMath.generateWeeklyBoss(level = 100, weekKey = "2026-W53")

        assertTrue(bossLv50.targetPushUps > bossLv1.targetPushUps)
        assertTrue(bossLv100.targetRunMeters > bossLv50.targetRunMeters)
        assertTrue(bossLv100.bonusXp > bossLv50.bonusXp)
        assertTrue(bossLv50.bonusStatPoints >= bossLv1.bonusStatPoints)
        assertEquals("SM", bossLv100.rankCode)

        val sunday = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.DECEMBER, 27, 23, 59, 0)
        }.timeInMillis
        val monday = Calendar.getInstance(Locale.US).apply {
            set(2026, Calendar.DECEMBER, 28, 0, 5, 0)
        }.timeInMillis
        assertNotEquals(QuestMath.currentWeekKey(sunday), QuestMath.currentWeekKey(monday))
    }

    @Test
    fun customExercises_and_weeklyBoss_persist_encrypted_in_localStore() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = LocalQuestStore(
            context = context,
            userId = "test_upgrade_uid",
            cipher = AesGcmDataCipher.fromRawKeyForTests(ByteArray(32) { (it + 7).toByte() }),
        )
        store.resetAll()

        val exercises = listOf(
            CustomExercise(id = "pullups", name = "Pull-ups", targetReps = 50L, currentReps = 20L, unit = "reps", step = 5L),
            CustomExercise(id = "plank", name = "Plank", targetReps = 180L, currentReps = 180L, unit = "sec", step = 15L),
        )
        store.saveCustomExercises(exercises)

        val rawCipher = store.rawEncryptedEntryForVerification(LocalQuestStore.KEY_CUSTOM_EXERCISES)
        assertNotNull(rawCipher)
        assertTrue(rawCipher!!.startsWith(AesGcmDataCipher.PREFIX_V1))
        assertFalse(rawCipher.contains("Pull-ups"))

        val loaded = store.loadCustomExercises()
        assertEquals(2, loaded.size)
        assertEquals("Pull-ups", loaded[0].name)
        assertEquals(20L, loaded[0].currentReps)
        assertTrue(loaded[1].isCompleted)

        val boss = QuestMath.generateWeeklyBoss(level = 25).copy(progressPushUps = 100L)
        store.saveWeeklyBoss(boss)
        val loadedBoss = store.loadWeeklyBoss(UserProfile(level = 25))
        assertEquals(100L, loadedBoss.progressPushUps)
        assertEquals(boss.bossName, loadedBoss.bossName)
    }

    @Test
    fun pedometerServiceState_capsMetersStrictlyAtRemainingGoal() {
        assertEquals(0L, PedometerServiceState.capMeters(rawMeters = 500L, remainingGoalMeters = 0L))
        assertEquals(250L, PedometerServiceState.capMeters(rawMeters = 600L, remainingGoalMeters = 250L))
        assertEquals(180L, PedometerServiceState.capMeters(rawMeters = 180L, remainingGoalMeters = 1000L))
    }
}
