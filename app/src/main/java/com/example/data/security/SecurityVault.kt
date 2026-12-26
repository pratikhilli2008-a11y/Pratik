package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * On-device cryptographic vault backed by Android Keystore (AES-256-GCM).
 * Encrypts saved deposit payloads at rest and generates salted HMAC slot tokens
 * so raw rupee amounts cannot be casually read from SQLite while the vault is sealed.
 */
class SecurityVault(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val masterKey: SecretKey by lazy { loadOrCreateMasterKey() }
    private val deviceSalt: ByteArray by lazy { loadOrCreateSalt() }

    fun slotTokenFor(amount: Int): String {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(deviceSalt, HMAC_ALGORITHM))
        val digest = mac.doFinal("slot:$amount".toByteArray(StandardCharsets.UTF_8))
        return bytesToHex(digest)
    }

    fun encryptPayload(plaintext: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, masterKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptPayload(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivSize = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivSize)
        val ciphertext = combined.copyOfRange(1 + ivSize, combined.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, masterKey, spec)
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    fun isHardwareKeystoreAvailable(): Boolean {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            ks.containsAlias(KEY_ALIAS)
        } catch (_: Exception) {
            false
        }
    }

    fun clearSaltForReset() {
        prefs.edit().remove(KEY_ENCRYPTED_SALT).apply()
    }

    private fun loadOrCreateMasterKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
            keyStore.load(null)
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                existing
            } else {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGen.init(spec)
                keyGen.generateKey()
            }
        } catch (_: Exception) {
            // Fallback strictly for non-Keystore JVM unit test hosts (e.g. Robolectric)
            val storedKey = prefs.getString(KEY_FALLBACK_AES, null)
            if (storedKey != null) {
                val bytes = Base64.decode(storedKey, Base64.NO_WRAP)
                SecretKeySpec(bytes, "AES")
            } else {
                val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
                prefs.edit().putString(KEY_FALLBACK_AES, Base64.encodeToString(raw, Base64.NO_WRAP)).apply()
                SecretKeySpec(raw, "AES")
            }
        }
    }

    private fun loadOrCreateSalt(): ByteArray {
        val storedEncrypted = prefs.getString(KEY_ENCRYPTED_SALT, null)
        if (storedEncrypted != null) {
            return try {
                Base64.decode(decryptPayload(storedEncrypted), Base64.NO_WRAP)
            } catch (_: Exception) {
                generateAndStoreSalt()
            }
        }
        return generateAndStoreSalt()
    }

    private fun generateAndStoreSalt(): ByteArray {
        val salt = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val encoded = Base64.encodeToString(salt, Base64.NO_WRAP)
        prefs.edit().putString(KEY_ENCRYPTED_SALT, encryptPayload(encoded)).apply()
        return salt
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = CharArray(bytes.size * 2)
        val digits = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            hexChars[i * 2] = digits[v ushr 4]
            hexChars[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hexChars)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "save365_vault_master_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val HMAC_ALGORITHM = "HmacSHA256"
        private const val PREFS_NAME = "save365_keystore_meta"
        private const val KEY_ENCRYPTED_SALT = "enc_slot_salt"
        private const val KEY_FALLBACK_AES = "jvm_fallback_key"
    }
}
