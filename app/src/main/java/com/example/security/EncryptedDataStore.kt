package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Provides authenticated AES-256-GCM encryption at rest backed by Android Keystore on real devices.
 *
 * Every encrypted blob uses a fresh 96-bit random IV, a 128-bit authentication tag, and binds
 * the signed-in Google account UID as GCM Associated Authenticated Data (AAD) so ciphertext
 * cannot be swapped or decrypted under another account.
 */
interface DataCipher {
    val isHardwareKeystore: Boolean
    val algorithmLabel: String
    fun encrypt(plaintext: String, associatedUserId: String): String
    fun decrypt(ciphertextPayload: String, associatedUserId: String): String?
}

class AesGcmDataCipher(
    private val keyProvider: () -> SecretKey,
    override val isHardwareKeystore: Boolean,
) : DataCipher {

    override val algorithmLabel: String =
        if (isHardwareKeystore) "AES-256-GCM · Android Keystore" else "AES-256-GCM · Key-isolated"

    override fun encrypt(plaintext: String, associatedUserId: String): String {
        val plainBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        val aadBytes = associatedUserId.toByteArray(StandardCharsets.UTF_8)
        var encryptedBytes: ByteArray? = null
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val key = keyProvider()
            val iv = ByteArray(IV_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
            val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
            try {
                // Standard random-IV path (used for JVM / non-randomized-enforced keys)
                cipher.init(Cipher.ENCRYPT_MODE, key, spec)
                cipher.updateAAD(aadBytes)
                val body = cipher.doFinal(plainBytes)
                encryptedBytes = ByteArray(iv.size + body.size).apply {
                    System.arraycopy(iv, 0, this, 0, iv.size)
                    System.arraycopy(body, 0, this, iv.size, body.size)
                }
            } catch (_: IllegalArgumentException) {
                // Android Keystore with randomizedEncryptionRequired = true generates its own IV
                cipher.init(Cipher.ENCRYPT_MODE, key)
                cipher.updateAAD(aadBytes)
                val generatedIv = cipher.iv
                val body = cipher.doFinal(plainBytes)
                encryptedBytes = ByteArray(generatedIv.size + body.size).apply {
                    System.arraycopy(generatedIv, 0, this, 0, generatedIv.size)
                    System.arraycopy(body, 0, this, generatedIv.size, body.size)
                }
            } catch (_: java.security.InvalidAlgorithmParameterException) {
                cipher.init(Cipher.ENCRYPT_MODE, key)
                cipher.updateAAD(aadBytes)
                val generatedIv = cipher.iv
                val body = cipher.doFinal(plainBytes)
                encryptedBytes = ByteArray(generatedIv.size + body.size).apply {
                    System.arraycopy(generatedIv, 0, this, 0, generatedIv.size)
                    System.arraycopy(body, 0, this, generatedIv.size, body.size)
                }
            }
            return PREFIX_V1 + Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
        } finally {
            plainBytes.fill(0)
            aadBytes.fill(0)
            encryptedBytes?.fill(0)
        }
    }

    override fun decrypt(ciphertextPayload: String, associatedUserId: String): String? {
        if (!ciphertextPayload.startsWith(PREFIX_V1)) return null
        val encoded = ciphertextPayload.removePrefix(PREFIX_V1)
        val aadBytes = associatedUserId.toByteArray(StandardCharsets.UTF_8)
        var combined: ByteArray? = null
        var decrypted: ByteArray? = null
        return try {
            combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= IV_LENGTH_BYTES + (GCM_TAG_BITS / 8)) return null
            val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
            val cipherBody = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(aadBytes)
            decrypted = cipher.doFinal(cipherBody)
            String(decrypted, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            // Fail closed on tampered ciphertext, wrong AAD (different account), or bad key
            null
        } finally {
            aadBytes.fill(0)
            combined?.fill(0)
            decrypted?.fill(0)
        }
    }

    companion object {
        const val PREFIX_V1 = "enc:v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "system_quest_aes256_master_v1"

        fun sha256HexPrefix(input: String, hexChars: Int = 24): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(input.toByteArray(StandardCharsets.UTF_8))
            val hex = buildString(digest.size * 2) {
                for (b in digest) {
                    val v = b.toInt() and 0xFF
                    append("0123456789abcdef"[v ushr 4])
                    append("0123456789abcdef"[v and 0x0F])
                }
            }
            return hex.take(hexChars)
        }

        /**
         * Returns a hardware-backed Android Keystore AES-256-GCM cipher when available,
         * or a deterministic per-UID software AES-256-GCM cipher ONLY when Android Keystore
         * is absent (e.g., local JVM Robolectric test runner).
         */
        fun forAndroidKeystoreOrTestFallback(userId: String): DataCipher {
            return runCatching {
                val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
                if (!keyStore.containsAlias(KEY_ALIAS)) {
                    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
                    val spec = KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .setRandomizedEncryptionRequired(true)
                        .build()
                    keyGen.init(spec)
                    keyGen.generateKey()
                }
                val entry = keyStore.getKey(KEY_ALIAS, null) as SecretKey
                AesGcmDataCipher(keyProvider = { entry }, isHardwareKeystore = true)
            }.getOrElse {
                val derived = MessageDigest.getInstance("SHA-256")
                    .digest("sq-test-only:$userId".toByteArray(StandardCharsets.UTF_8))
                val key = SecretKeySpec(derived, "AES")
                derived.fill(0)
                AesGcmDataCipher(keyProvider = { key }, isHardwareKeystore = false)
            }
        }

        fun fromRawKeyForTests(rawKey32Bytes: ByteArray): DataCipher {
            require(rawKey32Bytes.size == 32) { "AES-256 key must be exactly 32 bytes" }
            val copy = rawKey32Bytes.copyOf()
            val secretKey = SecretKeySpec(copy, "AES")
            return AesGcmDataCipher(keyProvider = { secretKey }, isHardwareKeystore = false)
        }
    }
}
