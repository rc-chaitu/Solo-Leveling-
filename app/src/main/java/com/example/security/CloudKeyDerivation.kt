package com.example.security

import android.content.Context
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Zero-knowledge client-side key derivation and AES-256-GCM encryption for Firestore cloud backups.
 *
 * Uses PBKDF2WithHmacSHA256 (random 16-byte salt, 256,000 iterations, 256-bit derived key) and
 * AES/GCM/NoPadding (random 12-byte IV, 128-bit auth tag, AAD bound to the Google account UID).
 */
object CloudKeyDerivation {
    const val DEFAULT_KDF_ITERATIONS = 256_000
    const val MIN_KDF_ITERATIONS = 256_000
    const val MAX_KDF_ITERATIONS = 1_000_000
    const val SALT_BYTES = 16
    const val KEY_BYTES = 32
    const val IV_BYTES = 12
    const val GCM_TAG_BITS = 128
    const val PREFIX_E2E_V1 = "e2e:v1:"
    const val MIN_PASSPHRASE_LENGTH = 8

    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"

    fun generateSalt(): ByteArray =
        ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    fun encodeBase64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    fun decodeBase64(encoded: String): ByteArray =
        Base64.decode(encoded, Base64.NO_WRAP)

    fun deriveKey(
        passphrase: CharArray,
        salt: ByteArray,
        iterations: Int = DEFAULT_KDF_ITERATIONS,
    ): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty" }
        require(salt.size >= SALT_BYTES) { "Salt must be at least $SALT_BYTES bytes" }
        require(iterations in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            "KDF iterations must be between $MIN_KDF_ITERATIONS and $MAX_KDF_ITERATIONS"
        }
        val spec = PBEKeySpec(passphrase, salt, iterations, KEY_BYTES * 8)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun encryptWithKey(
        plaintext: String,
        rawKey32Bytes: ByteArray,
        associatedUserId: String,
    ): String {
        require(rawKey32Bytes.size == KEY_BYTES) { "AES-256 key must be exactly 32 bytes" }
        val plainBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        val aadBytes = associatedUserId.toByteArray(StandardCharsets.UTF_8)
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        var combined: ByteArray? = null
        try {
            val keySpec = SecretKeySpec(rawKey32Bytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aadBytes)
            val body = cipher.doFinal(plainBytes)
            combined = ByteArray(iv.size + body.size).apply {
                System.arraycopy(iv, 0, this, 0, iv.size)
                System.arraycopy(body, 0, this, iv.size, body.size)
            }
            return PREFIX_E2E_V1 + encodeBase64(combined)
        } finally {
            plainBytes.fill(0)
            aadBytes.fill(0)
            iv.fill(0)
            combined?.fill(0)
        }
    }

    fun decryptWithKey(
        payload: String,
        rawKey32Bytes: ByteArray,
        associatedUserId: String,
    ): String? {
        if (!payload.startsWith(PREFIX_E2E_V1) || rawKey32Bytes.size != KEY_BYTES) return null
        val encoded = payload.removePrefix(PREFIX_E2E_V1)
        val aadBytes = associatedUserId.toByteArray(StandardCharsets.UTF_8)
        var combined: ByteArray? = null
        var decrypted: ByteArray? = null
        return try {
            combined = decodeBase64(encoded)
            if (combined.size <= IV_BYTES + (GCM_TAG_BITS / 8)) return null
            val iv = combined.copyOfRange(0, IV_BYTES)
            val body = combined.copyOfRange(IV_BYTES, combined.size)
            val keySpec = SecretKeySpec(rawKey32Bytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aadBytes)
            decrypted = cipher.doFinal(body)
            String(decrypted, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            // Fail closed on wrong passphrase, tampered ciphertext, or mismatched account UID
            null
        } finally {
            aadBytes.fill(0)
            combined?.fill(0)
            decrypted?.fill(0)
        }
    }
}

/**
 * Holds metadata for the currently unlocked zero-knowledge cloud sync key.
 */
data class CloudSyncKeyMaterial(
    val keyBytes: ByteArray,
    val saltBase64: String,
    val kdfIterations: Int,
    val keyVersion: Int,
) {
    fun zeroize() {
        keyBytes.fill(0)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CloudSyncKeyMaterial) return false
        return keyBytes.contentEquals(other.keyBytes) &&
            saltBase64 == other.saltBase64 &&
            kdfIterations == other.kdfIterations &&
            keyVersion == other.keyVersion
    }

    override fun hashCode(): Int {
        var result = keyBytes.contentHashCode()
        result = 31 * result + saltBase64.hashCode()
        result = 31 * result + kdfIterations
        result = 31 * result + keyVersion
        return result
    }
}

/**
 * Caches the derived 32-byte cloud sync key locally wrapped inside the Android Keystore cipher,
 * so the same device auto-unlocks on subsequent launches while a new phone requires the
 * user's personal recovery passphrase.
 */
class CloudSyncKeyStore(
    context: Context,
    private val userId: String,
    private val localCipher: DataCipher = AesGcmDataCipher.forAndroidKeystoreOrTestFallback(userId),
) {
    private val accountHash = AesGcmDataCipher.sha256HexPrefix(userId)
    private val prefs = context.applicationContext.getSharedPreferences(
        "system_quest_cloud_key_v1_$accountHash",
        Context.MODE_PRIVATE,
    )

    fun hasSavedKey(): Boolean = prefs.getString(KEY_WRAPPED_SYNC_KEY, null) != null

    fun saveKeyMaterial(material: CloudSyncKeyMaterial) {
        val rawBase64 = CloudKeyDerivation.encodeBase64(material.keyBytes)
        val wrapped = localCipher.encrypt(rawBase64, associatedUserId = userId)
        prefs.edit()
            .putString(KEY_WRAPPED_SYNC_KEY, wrapped)
            .putString(KEY_SALT_B64, material.saltBase64)
            .putInt(KEY_ITERATIONS, material.kdfIterations)
            .putInt(KEY_VERSION, material.keyVersion)
            .apply()
    }

    fun loadKeyMaterial(): CloudSyncKeyMaterial? {
        val wrapped = prefs.getString(KEY_WRAPPED_SYNC_KEY, null) ?: return null
        val saltBase64 = prefs.getString(KEY_SALT_B64, null) ?: return null
        val iterations = prefs.getInt(KEY_ITERATIONS, CloudKeyDerivation.DEFAULT_KDF_ITERATIONS)
        val version = prefs.getInt(KEY_VERSION, 1)
        val rawBase64 = localCipher.decrypt(wrapped, associatedUserId = userId) ?: return null
        val bytes = runCatching { CloudKeyDerivation.decodeBase64(rawBase64) }.getOrNull() ?: return null
        if (bytes.size != CloudKeyDerivation.KEY_BYTES) {
            bytes.fill(0)
            return null
        }
        return CloudSyncKeyMaterial(
            keyBytes = bytes,
            saltBase64 = saltBase64,
            kdfIterations = iterations,
            keyVersion = version,
        )
    }

    fun getLastSyncedAtMs(): Long = prefs.getLong(KEY_LAST_SYNCED_MS, 0L)

    fun setLastSyncedAtMs(timestampMs: Long) {
        prefs.edit().putLong(KEY_LAST_SYNCED_MS, timestampMs).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_WRAPPED_SYNC_KEY = "wrapped_sync_key"
        private const val KEY_SALT_B64 = "salt_b64"
        private const val KEY_ITERATIONS = "kdf_iterations"
        private const val KEY_VERSION = "key_version"
        private const val KEY_LAST_SYNCED_MS = "last_synced_ms"
    }
}
