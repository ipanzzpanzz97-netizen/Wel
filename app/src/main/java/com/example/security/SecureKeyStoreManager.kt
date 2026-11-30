package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.AiProviderConfig
import com.example.data.model.AiProviderType
import com.example.data.model.AppLanguage
import com.example.data.model.GeminiEscalationMode
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class PersistedAppPreferences(
    val language: AppLanguage = AppLanguage.BM,
    val darkTheme: Boolean = true,
    val timezoneId: String = "Asia/Kuala_Lumpur",
    val escalationMode: GeminiEscalationMode = GeminiEscalationMode.RULE_BASED
)

/**
 * Encrypts and stores user-configured API keys locally using Android Keystore AES/GCM,
 * and persists non-secret provider configurations and UI preferences locally.
 */
class SecureKeyStoreManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val appPrefs = context.getSharedPreferences(APP_PREFS_NAME, Context.MODE_PRIVATE)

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
        prefs.edit().putString(KEY_PREFIX + slotId, payload).commit()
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
        prefs.edit().remove(KEY_PREFIX + slotId).commit()
    }

    fun clearAllSecrets() {
        prefs.edit().clear().apply()
    }

    fun hasAcknowledgedDeviceKeyRisk(): Boolean =
        prefs.getBoolean(RISK_ACK_KEY, true)

    fun setAcknowledgedDeviceKeyRisk(acknowledged: Boolean) {
        prefs.edit().putBoolean(RISK_ACK_KEY, acknowledged).commit()
    }

    fun saveProviders(providers: List<AiProviderConfig>) {
        val arr = JSONArray()
        providers.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("providerType", p.providerType.name)
                    put("displayName", p.displayName)
                    put("baseUrl", p.baseUrl)
                    put("modelId", p.modelId)
                    put("enabled", p.enabled)
                    put("temperature", p.temperature)
                    put("maxTokens", p.maxTokens)
                    put("timeoutSec", p.timeoutSec)
                    put("isRoutineDefault", p.isRoutineDefault)
                    put("isDeepReviewer", p.isDeepReviewer)
                }
            )
        }
        appPrefs.edit().putString(PROVIDERS_KEY, arr.toString()).commit()
    }

    fun loadProviders(defaults: List<AiProviderConfig>): List<AiProviderConfig> {
        val raw = appPrefs.getString(PROVIDERS_KEY, null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            val loaded = mutableListOf<AiProviderConfig>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val typeName = obj.optString("providerType", AiProviderType.CUSTOM.name)
                val type = AiProviderType.entries.find { it.name == typeName } ?: AiProviderType.CUSTOM
                loaded.add(
                    AiProviderConfig(
                        id = obj.optString("id"),
                        providerType = type,
                        displayName = obj.optString("displayName"),
                        baseUrl = obj.optString("baseUrl"),
                        modelId = obj.optString("modelId"),
                        enabled = obj.optBoolean("enabled", true),
                        temperature = obj.optDouble("temperature", 0.2),
                        maxTokens = obj.optInt("maxTokens", 700),
                        timeoutSec = obj.optInt("timeoutSec", 45),
                        isRoutineDefault = obj.optBoolean("isRoutineDefault", false),
                        isDeepReviewer = obj.optBoolean("isDeepReviewer", false)
                    )
                )
            }
            if (loaded.isEmpty()) defaults else loaded
        } catch (_: Exception) {
            defaults
        }
    }

    fun savePreferences(preferences: PersistedAppPreferences) {
        appPrefs.edit()
            .putString(PREF_LANG, preferences.language.name)
            .putBoolean(PREF_DARK, preferences.darkTheme)
            .putString(PREF_TZ, preferences.timezoneId)
            .putString(PREF_ESC, preferences.escalationMode.name)
            .commit()
    }

    fun loadPreferences(): PersistedAppPreferences {
        val langName = appPrefs.getString(PREF_LANG, AppLanguage.BM.name)
        val escName = appPrefs.getString(PREF_ESC, GeminiEscalationMode.RULE_BASED.name)
        return PersistedAppPreferences(
            language = AppLanguage.entries.find { it.name == langName } ?: AppLanguage.BM,
            darkTheme = appPrefs.getBoolean(PREF_DARK, true),
            timezoneId = appPrefs.getString(PREF_TZ, "Asia/Kuala_Lumpur") ?: "Asia/Kuala_Lumpur",
            escalationMode = GeminiEscalationMode.entries.find { it.name == escName } ?: GeminiEscalationMode.RULE_BASED
        )
    }

    fun saveUserScanConfig(config: com.example.data.model.UserScanConfig) {
        val obj = JSONObject().apply {
            put("selectedUniversePairs", JSONArray(config.selectedUniversePairs))
            put("preferredTimeframe", config.preferredTimeframe.name)
            put("minLiquidityMyr", config.minLiquidityMyr)
            put("maxAcceptableSpreadBps", config.maxAcceptableSpreadBps)
            put("riskTolerance", config.riskTolerance.name)
            put("forecastHorizonHours", config.forecastHorizonHours)
            put("watchlistPairs", JSONArray(config.watchlistPairs))
            put("scanFrequency", config.scanFrequency.name)
            put("takerFeeBps", config.takerFeeBps)
            put("baseSlippageBps", config.baseSlippageBps)
        }
        appPrefs.edit().putString(USER_SCAN_CONFIG_KEY, obj.toString()).commit()
    }

    fun loadUserScanConfig(): com.example.data.model.UserScanConfig {
        val raw = appPrefs.getString(USER_SCAN_CONFIG_KEY, null)
            ?: return com.example.data.model.UserScanConfig()
        return try {
            val obj = JSONObject(raw)
            val universeArr = obj.optJSONArray("selectedUniversePairs")
            val universeList = buildList {
                if (universeArr != null) {
                    for (i in 0 until universeArr.length()) {
                        universeArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val watchArr = obj.optJSONArray("watchlistPairs")
            val watchList = buildList {
                if (watchArr != null) {
                    for (i in 0 until watchArr.length()) {
                        watchArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val tfName = obj.optString("preferredTimeframe", com.example.data.model.ChartTimeframe.H1.name)
            val riskName = obj.optString("riskTolerance", com.example.data.model.ScanRiskTolerance.MODERATE.name)
            val freqName = obj.optString("scanFrequency", com.example.data.model.ScanFrequency.MANUAL.name)

            com.example.data.model.UserScanConfig(
                selectedUniversePairs = universeList,
                preferredTimeframe = com.example.data.model.ChartTimeframe.entries.find { it.name == tfName }
                    ?: com.example.data.model.ChartTimeframe.H1,
                minLiquidityMyr = obj.optDouble("minLiquidityMyr", 25_000.0).coerceAtLeast(0.0),
                maxAcceptableSpreadBps = obj.optDouble("maxAcceptableSpreadBps", 60.0).coerceAtLeast(1.0),
                riskTolerance = com.example.data.model.ScanRiskTolerance.entries.find { it.name == riskName }
                    ?: com.example.data.model.ScanRiskTolerance.MODERATE,
                forecastHorizonHours = obj.optInt("forecastHorizonHours", 24).coerceIn(1, 336),
                watchlistPairs = if (watchArr != null) watchList else listOf("XBTMYR", "ETHMYR", "SOLMYR", "XRPMYR"),
                scanFrequency = com.example.data.model.ScanFrequency.entries.find { it.name == freqName }
                    ?: com.example.data.model.ScanFrequency.MANUAL,
                takerFeeBps = obj.optDouble("takerFeeBps", 25.0).coerceAtLeast(0.0),
                baseSlippageBps = obj.optDouble("baseSlippageBps", 15.0).coerceAtLeast(0.0)
            )
        } catch (_: Exception) {
            com.example.data.model.UserScanConfig()
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "luno_ai_master_secret_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "luno_ai_encrypted_secrets"
        private const val APP_PREFS_NAME = "luno_ai_app_config"
        private const val KEY_PREFIX = "secret_"
        private const val RISK_ACK_KEY = "device_key_risk_acknowledged"
        private const val PROVIDERS_KEY = "providers_json_v1"
        private const val USER_SCAN_CONFIG_KEY = "user_scan_config_v1"
        private const val PREF_LANG = "pref_lang"
        private const val PREF_DARK = "pref_dark"
        private const val PREF_TZ = "pref_tz"
        private const val PREF_ESC = "pref_esc"

        fun redactForLog(input: String): String {
            return input
                .replace(Regex("(sk-[A-Za-z0-9_\\-]{8,})"), "[REDACTED_API_KEY]")
                .replace(Regex("(AIza[0-9A-Za-z_\\-]{20,})"), "[REDACTED_GOOGLE_KEY]")
                .replace(Regex("(Bearer\\s+[A-Za-z0-9._\\-]+)", RegexOption.IGNORE_CASE), "Bearer [REDACTED]")
        }
    }
}
