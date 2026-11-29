package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiProviderConfig
import com.example.data.model.AiProviderType
import com.example.security.SecureKeyStoreManager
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

    suspend fun callStructuredGemini(
        modelId: String,
        prompt: String
    ): AiCallResult {
        val start = System.currentTimeMillis()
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
            AiCallResult(
                success = false,
                rawText = null,
                errorMessage = e.localizedMessage ?: "Ralat Firebase AI Logic.",
                providerName = "Firebase AI Logic",
                modelId = modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }

    suspend fun analyzeChartImageWithGemini(
        bitmap: Bitmap,
        userQuestion: String,
        languageCode: String
    ): AiCallResult {
        val start = System.currentTimeMillis()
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
            AiCallResult(false, null, e.localizedMessage ?: "Analisis visi gagal.", "Firebase AI Logic", "gemini-3.8-flash", 0, System.currentTimeMillis() - start)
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
                errorMessage = "Kunci API untuk ${config.displayName} belum dikonfigurasi.",
                providerName = config.displayName,
                modelId = config.modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }

        if (config.baseUrl.isBlank() || !config.baseUrl.startsWith("https://")) {
            return@withContext AiCallResult(
                success = false,
                rawText = null,
                errorMessage = "URL asas mesti menggunakan HTTPS yang sah.",
                providerName = config.displayName,
                modelId = config.modelId,
                estimatedTokens = 0,
                latencyMs = System.currentTimeMillis() - start
            )
        }

        try {
            val cleanBase = config.baseUrl.trimEnd('/')
            val (endpointUrl, requestJson, isAnthropic) = if (config.providerType == AiProviderType.ANTHROPIC) {
                val json = JSONObject().apply {
                    put("model", config.modelId)
                    put("max_tokens", config.maxTokens)
                    put("system", systemPrompt)
                    put("messages", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("content", userPrompt)
                    }))
                }
                Triple("$cleanBase/messages", json, true)
            } else {
                val json = JSONObject().apply {
                    put("model", config.modelId)
                    put("temperature", config.temperature)
                    put("max_tokens", config.maxTokens)
                    put("messages", JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", userPrompt))
                    })
                    if (config.providerType == AiProviderType.DEEPSEEK || config.providerType == AiProviderType.OPENAI_COMPAT) {
                        put("response_format", JSONObject().put("type", "json_object"))
                    }
                }
                Triple("$cleanBase/chat/completions", json, false)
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

            val latency = System.currentTimeMillis() - start
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val safeErr = SecureKeyStoreManager.redactForLog(bodyStr.take(260))
                return@withContext AiCallResult(
                    success = false,
                    rawText = null,
                    errorMessage = "HTTP ${response.code}: $safeErr",
                    providerName = config.displayName,
                    modelId = config.modelId,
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
                AiCallResult(false, null, "Respons model kosong.", config.displayName, config.modelId, estTokens, latency)
            } else {
                AiCallResult(true, contentText, null, config.displayName, config.modelId, estTokens, latency)
            }
        } catch (e: TimeoutCancellationException) {
            AiCallResult(false, null, "Tamat masa sambungan ke ${config.displayName}.", config.displayName, config.modelId, 0, System.currentTimeMillis() - start)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val safeMsg = SecureKeyStoreManager.redactForLog(e.localizedMessage ?: "Ralat rangkaian.")
            AiCallResult(false, null, safeMsg, config.displayName, config.modelId, 0, System.currentTimeMillis() - start)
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
            systemPrompt = "Return valid JSON: {\"status\":\"ok\",\"message\":\"Connection verified\"}",
            userPrompt = "Ping connection test."
        )
    }

    companion object {
        private const val TAG = "UniversalAiClient"
    }
}
