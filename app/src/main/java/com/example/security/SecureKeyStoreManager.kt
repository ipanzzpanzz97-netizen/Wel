package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and stores user-configured API keys locally using Android Keystore AES/GCM.
 * Never logs or exposes plaintext keys in diagnostics or UI lists.
 */
class SecureKeyStoreManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun saveSecret(slotId: String, plainSecret: String) {
        val trimmed = plainSecret.trim()
        if (trimmed.isEmpty()) {
            deleteSecret(slotId)
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(trimmed.toByteArray(StandardCharsets.UTF_8))
        val payload = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs.edit().putString(KEY_PREFIX + slotId, payload).apply()
    }

    fun getSecret(slotId: String): String? {
        val payload = prefs.getString(KEY_PREFIX + slotId, null) ?: return null
        return try {
            val parts = payload.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun hasSecret(slotId: String): Boolean = !getSecret(slotId).isNullOrBlank()

    fun getMaskedSecret(slotId: String): String {
        val secret = getSecret(slotId) ?: return "Tiada kunci / Not set"
        return if (secret.length <= 8) {
            "••••••••"
        } else {
            "${secret.take(4)}••••${secret.takeLast(4)}"
        }
    }

    fun deleteSecret(slotId: String) {
        prefs.edit().remove(KEY_PREFIX + slotId).apply()
    }

    fun clearAllSecrets() {
        prefs.edit().clear().apply()
    }

    fun hasAcknowledgedDeviceKeyRisk(): Boolean =
        prefs.getBoolean(RISK_ACK_KEY, false)

    fun setAcknowledgedDeviceKeyRisk(acknowledged: Boolean) {
        prefs.edit().putBoolean(RISK_ACK_KEY, acknowledged).apply()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "luno_ai_master_secret_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "luno_ai_encrypted_secrets"
        private const val KEY_PREFIX = "secret_"
        private const val RISK_ACK_KEY = "device_key_risk_acknowledged"

        fun redactForLog(input: String): String {
            return input
                .replace(Regex("(sk-[A-Za-z0-9_\\-]{8,})"), "[REDACTED_API_KEY]")
                .replace(Regex("(AIza[0-9A-Za-z_\\-]{20,})"), "[REDACTED_GOOGLE_KEY]")
                .replace(Regex("(Bearer\\s+[A-Za-z0-9._\\-]+)", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
        }
    }
}
