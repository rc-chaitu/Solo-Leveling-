package com.example

import android.app.Application
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.DailyQuest
import com.example.data.LocalQuestStore
import com.example.data.QuestLogEntry
import com.example.data.QuestMath
import com.example.data.UserProfile
import com.example.security.AesGcmDataCipher
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.SystemQuestTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EncryptionSecurityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aesGcmEncryptsWithFreshIvAndBlocksWrongUserOrTampering() {
        val rawKey = ByteArray(32) { (it * 7 + 3).toByte() }
        val cipher = AesGcmDataCipher.fromRawKeyForTests(rawKey)
        val secretJson = """{"hunterName":"ShadowMonarch","pushUps":100}"""

        val ct1 = cipher.encrypt(secretJson, associatedUserId = "google-uid-alice")
        val ct2 = cipher.encrypt(secretJson, associatedUserId = "google-uid-alice")

        // Must be prefixed and never expose plaintext
        assertTrue(ct1.startsWith(AesGcmDataCipher.PREFIX_V1))
        assertFalse(ct1.contains("ShadowMonarch"))
        // Fresh random IV yields different ciphertext every write
        assertNotEquals(ct1, ct2)

        // Same account decrypts cleanly
        assertEquals(secretJson, cipher.decrypt(ct1, associatedUserId = "google-uid-alice"))

        // Different Google account (wrong AAD) must fail closed
        assertNull(cipher.decrypt(ct1, associatedUserId = "google-uid-bob"))

        // Tampering with ciphertext byte must fail GCM tag verification
        val payloadBytes = Base64.decode(ct1.removePrefix(AesGcmDataCipher.PREFIX_V1), Base64.NO_WRAP)
        payloadBytes[payloadBytes.lastIndex] = (payloadBytes[payloadBytes.lastIndex].toInt() xor 0xFF).toByte()
        val tampered = AesGcmDataCipher.PREFIX_V1 + Base64.encodeToString(payloadBytes, Base64.NO_WRAP)
        assertNull(cipher.decrypt(tampered, associatedUserId = "google-uid-alice"))
    }

    @Test
    fun localQuestStoreStoresOnlyEncryptedCiphertextAndIsolatesAccounts() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val storeAlice = LocalQuestStore(app, userId = "uid-alice")
        val storeBob = LocalQuestStore(app, userId = "uid-bob")
        storeAlice.resetAll()
        storeBob.resetAll()

        storeAlice.saveProfile(UserProfile(hunterName = "AlicePrivate", level = 42, streak = 19))
        storeAlice.saveQuest(DailyQuest(dateKey = QuestMath.todayKey(), pushUps = 88L))
        storeAlice.saveLogs(
            listOf(
                QuestLogEntry(
                    id = "a-1",
                    dateKey = QuestMath.todayKey(),
                    timestampMs = 1_700_000_000_000L,
                    type = "QUEST_CLEARED",
                    summary = "Secret Alice Workout",
                )
            )
        )

        val rawProfile = storeAlice.rawEncryptedEntryForVerification(LocalQuestStore.KEY_PROFILE)
        val rawQuest = storeAlice.rawEncryptedEntryForVerification(LocalQuestStore.KEY_QUEST)
        val rawLogs = storeAlice.rawEncryptedEntryForVerification(LocalQuestStore.KEY_LOGS)

        assertNotNull(rawProfile)
        assertNotNull(rawQuest)
        assertNotNull(rawLogs)
        assertTrue(rawProfile!!.startsWith(AesGcmDataCipher.PREFIX_V1))
        assertFalse(rawProfile.contains("AlicePrivate"))
        assertFalse(rawQuest!!.contains("88"))
        assertFalse(rawLogs!!.contains("Secret Alice Workout"))

        // Alice reads her own decrypted data
        assertEquals("AlicePrivate", storeAlice.loadProfile().hunterName)
        assertEquals(42, storeAlice.loadProfile().level)
        assertEquals(88L, storeAlice.loadQuest(storeAlice.loadProfile()).pushUps)
        assertEquals("Secret Alice Workout", storeAlice.loadLogs().single().summary)

        // Bob cannot see Alice's data at all
        assertNotEquals("AlicePrivate", storeBob.loadProfile().hunterName)
        assertEquals(1, storeBob.loadProfile().level)
        assertTrue(storeBob.loadLogs().isEmpty())
    }

    @Test
    fun authScreenDisplaysGoogleSignInButtonAndEncryptionNotice() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            SystemQuestTheme(playerLevel = 1) {
                AuthScreen(onAuthSuccess = {}, autoAttemptOnLaunch = false)
            }
        }
        composeTestRule.mainClock.advanceTimeBy(100L)
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("SIGN IN WITH GOOGLE").assertIsDisplayed()
        composeTestRule.onNodeWithText("SYSTEM ACCESS GATE").assertIsDisplayed()
    }
}
