package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.model.AiProviderConfig
import com.example.data.model.AiProviderType
import com.example.security.SecureKeyStoreManager
import com.example.security.ensureFirebaseInitialized
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class AiCallResult(
    val success: Boolean,
    val rawText: String?,
    val errorMessage: String?,
    val providerName: String,
    val modelId: String,
    val estimatedTokens: Int,
    val latencyMs: Long
)

class UniversalAiClient(
    private val context: Context,
    private val keyStoreManager: SecureKeyStoreManager,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(55, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val structuredAnalysisSchema = Schema.obj(
        properties = mapOf(
            "observations" to Schema.array(
                items = Schema.string(),
                description = "Observed factual statements directly grounded in supplied data"
            ),
            "interpretations" to Schema.array(
                items = Schema.string(),
                description = "Analytical interpretations derived from evidence"
            ),
            "bullishCondition" to Schema.string(description = "Required condition for bullish scenario"),
            "bullishInvalidation" to Schema.string(description = "Condition that invalidates bullish scenario"),
            "bearishCondition" to Schema.string(description = "Required condition for bearish scenario"),
            "bearishInvalidation" to Schema.string(description = "Condition that invalidates bearish scenario"),
            "neutralCondition" to Schema.string(description = "Condition for range/neutral scenario"),
            "counterarguments" to Schema.array(
                items = Schema.string(),
                description = "Strongest opposing interpretations and failure cases"
            ),
            "riskFactors" to Schema.array(
                items = Schema.string(),
                description = "Key market, liquidity, and data-quality risks"
            ),
            "confidenceLabel" to Schema.enumeration(
                values = listOf("Tinggi / High", "Sederhana / Medium", "Rendah / Low", "Data Tidak Mencukupi / Insufficient"),
                description = "Qualitative confidence level, never a probability"
            ),
            "confidenceRationale" to Schema.string(description = "Why this confidence label was assigned"),
            "auditWhatCouldBeWrong" to Schema.string(description = "What could be wrong or missing in this analysis")
        )
    )

    private val geminiFlashStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = structuredAnalysisSchema
                temperature = 0.2f
            }
        )
    }

    private val geminiArgonStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-argon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = structuredAnalysisSchema
                temperature = 0.2f
            }
        )
    }

    private val geminiVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.15f
            }
        )
    }

    fun isFirebaseAvailable(): Boolean = ensureFirebaseInitialized(context)

    suspend fun callStructuredGemini(
        modelId: String,
        prompt: String
    ): AiCallResult {
        val start = System.currentTimeMillis()
        if (!ensureFirebaseInitialized(context)) {
            return AiCallResult(
                success = false,
                rawText = null,
                errorMessage = "Firebase AI Logic tidak aktif pada binaan APK ini. Sila tambah/aktifkan API AI Custom (cth. OpenRouter/OpenAI/DeepSeek) di Tetapan.",
                providerName = "Firebase AI Logic",
                modelId = modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }
        return try {
            val activeModel = when {
                modelId.contains("argon", ignoreCase = true) -> geminiArgonStructuredModel
                modelId == "gemini-3.8-flash" -> geminiFlashStructuredModel
                else -> Firebase.ai.generativeModel(
                    modelName = modelId,
                    generationConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = structuredAnalysisSchema
                        temperature = 0.2f
                    }
                )
            }
            val response = withTimeout(60_000L) {
                activeModel.generateContent(prompt)
            }
            val text = response.text
            val latency = System.currentTimeMillis() - start
            if (text.isNullOrBlank()) {
                AiCallResult(
                    success = false,
                    rawText = null,
                    errorMessage = "Gemini memulangkan respons kosong.",
                    providerName = "Firebase AI Logic",
                    modelId = modelId,
                    estimatedTokens = 0,
                    latencyMs = latency
                )
            } else {
                val approxTokens = ((prompt.length + text.length) / 4).coerceAtLeast(1)
                AiCallResult(
                    success = true,
                    rawText = text,
                    errorMessage = null,
                    providerName = "Firebase AI Logic",
                    modelId = modelId,
                    estimatedTokens = approxTokens,
                    latencyMs = latency
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI generation timed out", e)
            AiCallResult(
                success = false,
                rawText = null,
                errorMessage = "Tamat masa 60s semasa menunggu Gemini.",
                providerName = "Firebase AI Logic",
                modelId = modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            val detail = e.localizedMessage ?: "Ralat Firebase AI Logic."
            val friendly = if (detail.contains("403") || detail.contains("App Check", ignoreCase = true)) {
                "Firebase App Check menolak APK sideload ini. Guna API Custom/OpenRouter/OpenAI di Tetapan API."
            } else {
                detail
            }
            AiCallResult(
                success = false,
                rawText = null,
                errorMessage = friendly,
                providerName = "Firebase AI Logic",
                modelId = modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }

    suspend fun analyzeChartImage(
        bitmap: Bitmap,
        userQuestion: String,
        languageCode: String,
        preferredExternalProvider: AiProviderConfig?,
        fallbackExternalProviders: List<AiProviderConfig>
    ): AiCallResult {
        val langInstruction = if (languageCode == "BM") {
            "Jawab dalam Bahasa Melayu profesional yang jelas."
        } else {
            "Respond in clear professional English."
        }
        val prompt = """
            $langInstruction
            Anda ialah penganalisis visi carta kripto yang dikawal oleh bukti (GEN9 Seksyen 39 & 73).
            PERATURAN KETAT:
            1. Klasifikasikan input (carta lilin, papan pemuka, buku pesanan, atau bukan carta).
            2. Nyatakan simbol, bursa, dan rangka masa HANYA jika boleh dibaca dengan jelas pada imej. Jika kabur atau terpotong, nyatakan [IMAGE_UNREADABLE] atau [INSTRUMENT_UNVERIFIED].
            3. Labelkan semua bacaan harga visual sebagai [IMAGE_ONLY_APPROXIMATION]. JANGAN sesekali mendakwa nilai OHLCV tepat daripada piksel.
            4. Nyatakan struktur pasaran yang kelihatan, zon sokongan/rintangan anggaran, hujah berlawanan, dan syarat pembatalan.
            5. JANGAN beri arahan dagangan wang sebenar.
            Soalan pengguna: ${userQuestion.ifBlank { "Analisis struktur carta ini dan nyatakan had ketepatannya." }}
        """.trimIndent()

        // Try Firebase AI Logic first if initialized and user hasn't forced an external vision provider
        val firebaseReady = ensureFirebaseInitialized(context)
        if (firebaseReady && preferredExternalProvider == null) {
            val gemResult = analyzeChartImageWithGemini(bitmap, prompt)
            if (gemResult.success) return gemResult

            // Automatic fallback to any configured external provider with an API key
            val candidate = fallbackExternalProviders.firstOrNull {
                it.enabled && it.providerType != AiProviderType.GEMINI_FIREBASE &&
                    it.providerType != AiProviderType.DEEPSEEK &&
                    keyStoreManager.hasSecret(it.id)
            } ?: fallbackExternalProviders.firstOrNull {
                it.enabled && it.providerType != AiProviderType.GEMINI_FIREBASE &&
                    keyStoreManager.hasSecret(it.id)
            }
            if (candidate != null) {
                val extResult = callExternalVisionProvider(candidate, bitmap, prompt)
                if (extResult.success) return extResult
            }
            return gemResult
        }

        // Direct external vision provider path (or when Firebase is unavailable on sideloaded APK)
        val target = preferredExternalProvider ?: fallbackExternalProviders.firstOrNull {
            it.enabled && it.providerType != AiProviderType.GEMINI_FIREBASE && keyStoreManager.hasSecret(it.id)
        }
        if (target != null && target.providerType != AiProviderType.GEMINI_FIREBASE) {
            val extResult = callExternalVisionProvider(target, bitmap, prompt)
            if (extResult.success || !firebaseReady) return extResult
        }

        if (firebaseReady) {
            return analyzeChartImageWithGemini(bitmap, prompt)
        }

        return AiCallResult(
            success = false,
            rawText = null,
            errorMessage = "Imej dimuatkan, tetapi tiada enjin AI Visi aktif. Buka Tetapan API untuk masukkan kunci OpenAI / OpenRouter / Groq Vision / Custom API anda.",
            providerName = "Vision",
            modelId = "N/A",
            estimatedTokens = 0,
            latencyMs = 0L
        )
    }

    private suspend fun analyzeChartImageWithGemini(
        bitmap: Bitmap,
        prompt: String
    ): AiCallResult {
        val start = System.currentTimeMillis()
        return try {
            val response = withTimeout(60_000L) {
                geminiVisionModel.generateContent(
                    content {
                        image(bitmap)
                        text(prompt)
                    }
                )
            }
            val text = response.text
            val latency = System.currentTimeMillis() - start
            if (text.isNullOrBlank()) {
                AiCallResult(false, null, "Tiada respons visi daripada Gemini.", "Firebase AI Logic", "gemini-3.8-flash", 0, latency)
            } else {
                AiCallResult(true, text, null, "Firebase AI Logic", "gemini-3.8-flash", (prompt.length + text.length) / 4, latency)
            }
        } catch (e: TimeoutCancellationException) {
            AiCallResult(false, null, "Tamat masa 60s analisis imej carta.", "Firebase AI Logic", "gemini-3.8-flash", 0, System.currentTimeMillis() - start)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chart vision analysis failed", e)
            val msg = e.localizedMessage ?: "Analisis visi gagal."
            val friendly = if (msg.contains("403") || msg.contains("App Check", ignoreCase = true)) {
                "Firebase App Check menolak sambungan pada APK sideload. Sila tambah kunci OpenAI / OpenRouter / Custom Vision API di Tetapan."
            } else {
                msg
            }
            AiCallResult(false, null, friendly, "Firebase AI Logic", "gemini-3.8-flash", 0, System.currentTimeMillis() - start)
        }
    }

    private suspend fun callExternalVisionProvider(
        config: AiProviderConfig,
        bitmap: Bitmap,
        prompt: String
    ): AiCallResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val apiKey = keyStoreManager.getSecret(config.id)
        if (apiKey.isNullOrBlank()) {
            return@withContext AiCallResult(
                false, null,
                "Kunci API untuk ${config.displayName} belum dimasukkan.",
                config.displayName, config.modelId, 0, System.currentTimeMillis() - start
            )
        }

        val normalizedUrl = normalizeBaseUrl(config.baseUrl)
        if (normalizedUrl == null) {
            return@withContext AiCallResult(
                false, null,
                "URL asas mesti menggunakan HTTPS yang sah.",
                config.displayName, config.modelId, 0, System.currentTimeMillis() - start
            )
        }

        try {
            val base64Jpeg = encodeBitmapBase64(bitmap)
            val isAnthropic = config.providerType == AiProviderType.ANTHROPIC
            val endpointUrl = resolveEndpointUrl(normalizedUrl, isAnthropic)

            val requestJson = if (isAnthropic) {
                val contentArr = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "image")
                        put("source", JSONObject().apply {
                            put("type", "base64")
                            put("media_type", "image/jpeg")
                            put("data", base64Jpeg)
                        })
                    })
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", prompt)
                    })
                }
                JSONObject().apply {
                    put("model", config.modelId.trim())
                    put("max_tokens", config.maxTokens)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", contentArr)
                    }))
                }
            } else {
                val contentArr = JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "text")
                        put("text", prompt)
                    })
                    put(JSONObject().apply {
                        put("type", "image_url")
                        put("image_url", JSONObject().apply {
                            put("url", "data:image/jpeg;base64,$base64Jpeg")
                        })
                    })
                }
                JSONObject().apply {
                    put("model", config.modelId.trim())
                    put("max_tokens", config.maxTokens)
                    put("temperature", 0.2)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", contentArr)
                    }))
                }
            }

            val reqBuilder = Request.Builder()
                .url(endpointUrl)
                .post(requestJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

            if (isAnthropic) {
                reqBuilder
                    .addHeader("x-api-key", apiKey)
                    .addHeader("anthropic-version", "2023-06-01")
            } else {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }

            val response = withTimeout((config.timeoutSec * 1000L).coerceIn(15_000L, 60_000L)) {
                httpClient.newCall(reqBuilder.build()).execute()
            }
            val latency = System.currentTimeMillis() - start
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val safeErr = SecureKeyStoreManager.redactForLog(bodyStr.take(260))
                return@withContext AiCallResult(
                    false, null, "HTTP ${response.code}: $safeErr",
                    config.displayName, config.modelId, 0, latency
                )
            }

            val parsedJson = JSONObject(bodyStr)
            val contentText = if (isAnthropic) {
                parsedJson.optJSONArray("content")?.optJSONObject(0)?.optString("text")
            } else {
                parsedJson.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            }

            if (contentText.isNullOrBlank()) {
                AiCallResult(false, null, "Respons visi kosong daripada ${config.displayName}.", config.displayName, config.modelId, 0, latency)
            } else {
                AiCallResult(true, contentText, null, config.displayName, config.modelId, (prompt.length + contentText.length) / 4, latency)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val safeMsg = SecureKeyStoreManager.redactForLog(e.localizedMessage ?: "Ralat rangkaian visi.")
            AiCallResult(false, null, safeMsg, config.displayName, config.modelId, 0, System.currentTimeMillis() - start)
        }
    }

    suspend fun callExternalProvider(
        config: AiProviderConfig,
        systemPrompt: String,
        userPrompt: String
    ): AiCallResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        if (config.providerType == AiProviderType.GEMINI_FIREBASE) {
            return@withContext callStructuredGemini(config.modelId, "$systemPrompt\n\n$userPrompt")
        }

        val apiKey = keyStoreManager.getSecret(config.id)
        if (apiKey.isNullOrBlank()) {
            return@withContext AiCallResult(
                success = false,
                rawText = null,
                errorMessage = "Kunci API untuk ${config.displayName} belum dimasukkan.",
                providerName = config.displayName,
                modelId = config.modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }

        val normalizedUrl = normalizeBaseUrl(config.baseUrl)
        if (normalizedUrl == null) {
            return@withContext AiCallResult(
                success = false,
                rawText = null,
                errorMessage = "URL asas mesti menggunakan HTTPS yang sah (cth. https://api.openai.com/v1).",
                providerName = config.displayName,
                modelId = config.modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }

        val cleanModel = config.modelId.trim()
        if (cleanModel.isBlank()) {
            return@withContext AiCallResult(
                success = false,
                rawText = null,
                errorMessage = "Model ID untuk ${config.displayName} tidak boleh kosong.",
                providerName = config.displayName,
                modelId = config.modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }

        val isAnthropic = config.providerType == AiProviderType.ANTHROPIC
        val endpointUrl = resolveEndpointUrl(normalizedUrl, isAnthropic)
        val allowJsonMode = config.providerType == AiProviderType.DEEPSEEK || config.providerType == AiProviderType.OPENAI_COMPAT

        val firstAttempt = executeTextCompletionRequest(
            config = config,
            endpointUrl = endpointUrl,
            apiKey = apiKey,
            cleanModel = cleanModel,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            isAnthropic = isAnthropic,
            includeResponseFormatJson = allowJsonMode,
            startMs = start
        )

        // If provider rejects response_format=json_object (common on custom/OpenAI-compat proxies), retry cleanly without it
        if (!firstAttempt.success && allowJsonMode && firstAttempt.errorMessage?.contains("HTTP 400") == true) {
            return@withContext executeTextCompletionRequest(
                config = config,
                endpointUrl = endpointUrl,
                apiKey = apiKey,
                cleanModel = cleanModel,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                isAnthropic = false,
                includeResponseFormatJson = false,
                startMs = start
            )
        }
        firstAttempt
    }

    private suspend fun executeTextCompletionRequest(
        config: AiProviderConfig,
        endpointUrl: String,
        apiKey: String,
        cleanModel: String,
        systemPrompt: String,
        userPrompt: String,
        isAnthropic: Boolean,
        includeResponseFormatJson: Boolean,
        startMs: Long
    ): AiCallResult {
        return try {
            val requestJson = if (isAnthropic) {
                JSONObject().apply {
                    put("model", cleanModel)
                    put("max_tokens", config.maxTokens)
                    put("system", systemPrompt)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", userPrompt)
                    }))
                }
            } else {
                JSONObject().apply {
                    put("model", cleanModel)
                    put("temperature", config.temperature)
                    put("max_tokens", config.maxTokens)
                    put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userPrompt))
                    })
                    if (includeResponseFormatJson) {
                        put("response_format", JSONObject().put("type", "json_object"))
                    }
                }
            }

            val reqBuilder = Request.Builder()
                .url(endpointUrl)
                .post(requestJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

            if (isAnthropic) {
                reqBuilder
                    .addHeader("x-api-key", apiKey)
                    .addHeader("anthropic-version", "2023-06-01")
            } else {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }

            val response = withTimeout((config.timeoutSec * 1000L).coerceIn(10_000L, 60_000L)) {
                httpClient.newCall(reqBuilder.build()).execute()
            }

            val latency = System.currentTimeMillis() - startMs
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val safeErr = SecureKeyStoreManager.redactForLog(bodyStr.take(260))
                return AiCallResult(
                    success = false,
                    rawText = null,
                    errorMessage = "HTTP ${response.code}: $safeErr",
                    providerName = config.displayName,
                    modelId = cleanModel,
                    estimatedTokens = 0,
                    latencyMs = latency
                )
            }

            val parsedJson = JSONObject(bodyStr)
            val contentText = if (isAnthropic) {
                parsedJson.optJSONArray("content")?.optJSONObject(0)?.optString("text")
            } else {
                parsedJson.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
            }

            val usageTokens = parsedJson.optJSONObject("usage")?.optInt("total_tokens", 0) ?: 0
            val estTokens = if (usageTokens > 0) usageTokens else ((systemPrompt.length + userPrompt.length + (contentText?.length ?: 0)) / 4)

            if (contentText.isNullOrBlank()) {
                AiCallResult(false, null, "Respons model kosong.", config.displayName, cleanModel, estTokens, latency)
            } else {
                AiCallResult(true, contentText, null, config.displayName, cleanModel, estTokens, latency)
            }
        } catch (e: TimeoutCancellationException) {
            AiCallResult(false, null, "Tamat masa sambungan ke ${config.displayName}.", config.displayName, cleanModel, 0, System.currentTimeMillis() - startMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val safeMsg = SecureKeyStoreManager.redactForLog(e.localizedMessage ?: "Ralat rangkaian.")
            AiCallResult(false, null, safeMsg, config.displayName, cleanModel, 0, System.currentTimeMillis() - startMs)
        }
    }

    suspend fun testConnection(config: AiProviderConfig): AiCallResult {
        if (config.providerType == AiProviderType.GEMINI_FIREBASE) {
            return callStructuredGemini(
                config.modelId,
                """Balas dalam JSON mengikut skema. Ujian sambungan ringkas: nyatakan status sambungan berjaya dalam Bahasa Melayu."""
            )
        }
        return callExternalProvider(
            config = config.copy(maxTokens = 120),
            systemPrompt = "Reply with valid JSON: {\"status\":\"ok\",\"message\":\"Connection verified\"}",
            userPrompt = "Ping connection test."
        )
    }

    private fun normalizeBaseUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return null
        val withScheme = if (!trimmed.contains("://")) "https://$trimmed" else trimmed
        return if (withScheme.startsWith("https://")) withScheme else null
    }

    private fun resolveEndpointUrl(cleanBase: String, isAnthropic: Boolean): String {
        return if (isAnthropic) {
            if (cleanBase.endsWith("/messages")) cleanBase else "$cleanBase/messages"
        } else {
            if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
        }
    }

    private fun encodeBitmapBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }

    companion object {
        private const val TAG = "UniversalAiClient"
    }
}
