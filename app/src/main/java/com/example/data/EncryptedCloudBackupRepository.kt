package com.example.data

import android.content.Context
import com.example.R
import com.example.security.CloudKeyDerivation
import com.example.security.CloudSyncKeyMaterial
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Decrypted backup snapshot transferred to/from Firestore via zero-knowledge E2EE.
 */
data class PlaintextBackupSnapshot(
    val profileJson: String,
    val questJson: String,
    val logsJson: String,
    val customExercisesJson: String,
    val weeklyBossJson: String,
)

/**
 * Raw encrypted Firestore backup document metadata + ciphertexts.
 */
data class RemoteEncryptedBackup(
    val userId: String,
    val saltBase64: String,
    val kdfIterations: Int,
    val keyVersion: Int,
    val schemaVersion: Int,
    val profileCipher: String,
    val questCipher: String,
    val logsCipher: String,
    val customExercisesCipher: String,
    val weeklyBossCipher: String,
    val updatedAtMs: Long,
) {
    fun decryptWith(keyBytes: ByteArray): PlaintextBackupSnapshot? {
        val profile = CloudKeyDerivation.decryptWithKey(profileCipher, keyBytes, userId) ?: return null
        val quest = CloudKeyDerivation.decryptWithKey(questCipher, keyBytes, userId) ?: return null
        val logs = CloudKeyDerivation.decryptWithKey(logsCipher, keyBytes, userId) ?: return null
        val custom = CloudKeyDerivation.decryptWithKey(customExercisesCipher, keyBytes, userId) ?: return null
        val boss = CloudKeyDerivation.decryptWithKey(weeklyBossCipher, keyBytes, userId) ?: return null
        return PlaintextBackupSnapshot(
            profileJson = profile,
            questJson = quest,
            logsJson = logs,
            customExercisesJson = custom,
            weeklyBossJson = boss,
        )
    }
}

sealed interface BackupCheckResult {
    data object NotFound : BackupCheckResult
    data class Found(val backup: RemoteEncryptedBackup) : BackupCheckResult
    data class Error(val message: String) : BackupCheckResult
}

/**
 * Manages zero-knowledge passphrase-encrypted backups in the provisioned named Firestore database.
 */
class EncryptedCloudBackupRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val databaseId: String = appContext.getString(R.string.firestore_database_id)

    private fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private fun requireUserId(): String {
        return FirebaseAuth.getInstance().currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required for encrypted cloud backup.")
    }

    private fun backupPath(uid: String): String = "users/$uid/backup/$BACKUP_DOC_ID"

    suspend fun fetchBackup(expectedUserId: String? = null): BackupCheckResult {
        val uid = expectedUserId ?: runCatching { requireUserId() }.getOrElse {
            return BackupCheckResult.Error(it.message ?: "Not signed in.")
        }
        val path = backupPath(uid)
        return try {
            val snap = firestore().document(path).get().await()
            if (!snap.exists()) {
                return BackupCheckResult.NotFound
            }
            val backup = RemoteEncryptedBackup(
                userId = snap.getString("userId") ?: return BackupCheckResult.NotFound,
                saltBase64 = snap.getString("saltBase64") ?: return BackupCheckResult.NotFound,
                kdfIterations = (snap.getLong("kdfIterations") ?: CloudKeyDerivation.DEFAULT_KDF_ITERATIONS.toLong()).toInt(),
                keyVersion = (snap.getLong("keyVersion") ?: 1L).toInt(),
                schemaVersion = (snap.getLong("schemaVersion") ?: 1L).toInt(),
                profileCipher = snap.getString("profileCipher") ?: return BackupCheckResult.NotFound,
                questCipher = snap.getString("questCipher") ?: return BackupCheckResult.NotFound,
                logsCipher = snap.getString("logsCipher") ?: return BackupCheckResult.NotFound,
                customExercisesCipher = snap.getString("customExercisesCipher") ?: return BackupCheckResult.NotFound,
                weeklyBossCipher = snap.getString("weeklyBossCipher") ?: return BackupCheckResult.NotFound,
                updatedAtMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: System.currentTimeMillis(),
            )
            BackupCheckResult.Found(backup)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val msg = handleFirestoreError(e, OperationType.GET, path)
            BackupCheckResult.Error(msg)
        }
    }

    suspend fun uploadBackup(
        snapshot: PlaintextBackupSnapshot,
        keyMaterial: CloudSyncKeyMaterial,
        createNew: Boolean? = null,
    ): Result<Long> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = backupPath(uid)
        return try {
            val encryptedFields = withContext(Dispatchers.Default) {
                hashMapOf<String, Any>(
                    "saltBase64" to keyMaterial.saltBase64,
                    "kdfIterations" to keyMaterial.kdfIterations.toLong(),
                    "keyVersion" to keyMaterial.keyVersion.toLong(),
                    "schemaVersion" to SCHEMA_VERSION.toLong(),
                    "profileCipher" to CloudKeyDerivation.encryptWithKey(snapshot.profileJson, keyMaterial.keyBytes, uid),
                    "questCipher" to CloudKeyDerivation.encryptWithKey(snapshot.questJson, keyMaterial.keyBytes, uid),
                    "logsCipher" to CloudKeyDerivation.encryptWithKey(snapshot.logsJson, keyMaterial.keyBytes, uid),
                    "customExercisesCipher" to CloudKeyDerivation.encryptWithKey(snapshot.customExercisesJson, keyMaterial.keyBytes, uid),
                    "weeklyBossCipher" to CloudKeyDerivation.encryptWithKey(snapshot.weeklyBossJson, keyMaterial.keyBytes, uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            val docRef = firestore().document(path)
            val shouldCreate = createNew ?: !docRef.get().await().exists()
            if (shouldCreate) {
                encryptedFields["userId"] = uid
                encryptedFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(encryptedFields).await()
            } else {
                docRef.update(encryptedFields).await()
            }
            Result.success(System.currentTimeMillis())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val op = if (createNew == true) OperationType.CREATE else OperationType.UPDATE
            val msg = handleFirestoreError(e, op, path)
            Result.failure(IllegalStateException(msg, e))
        }
    }

    companion object {
        const val BACKUP_DOC_ID = "state"
        const val SCHEMA_VERSION = 1
    }
}
