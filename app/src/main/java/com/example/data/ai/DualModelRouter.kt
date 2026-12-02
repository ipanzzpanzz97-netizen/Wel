package com.example.data.ai

import com.example.data.model.AiProviderConfig
import com.example.data.model.AiProviderType
import com.example.data.model.AnalysisReport
import com.example.data.model.AppLanguage
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.EvidenceClaim
import com.example.data.model.EvidenceTag
import com.example.data.model.GeminiEscalationMode
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketRegime
import com.example.data.model.NewsItem
import com.example.data.model.OperatingMode
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.ScenarioDetail
import com.example.data.model.SetupScoreBreakdown
import org.json.JSONObject
import java.util.UUID

data class RoutingOutcome(
    val report: AnalysisReport,
    val totalTokensEstimated: Int,
    val geminiWasCalled: Boolean,
    val routineProviderError: String?,
    val geminiError: String?
)

/**
 * Dual-Model Token-Optimized Router (GEN8.4 Sec 116 & GEN9 Sec 137-138).
 * Stage 0: Deterministic Pre-filter & Data Quality Gate
 * Stage 1: Routine Engine (DeepSeek / Custom / Any OpenAI or Anthropic provider)
 * Stage 2: Deterministic Escalation Gate
 * Stage 3: Independent Gemini Adversarial Review (Firebase.ai)
 * Stage 4: Deterministic Synthesis preserving disagreements & audit trail
 */
class DualModelRouter(
    private val aiClient: UniversalAiClient
) {
    suspend fun executeResearchPipeline(
        pair: String,
        timeframe: ChartTimeframe,
        mode: OperatingMode,
        language: AppLanguage,
        userQuestion: String,
        ticker: CanonicalTicker?,
        indicators: IndicatorSnapshot?,
        orderBook: OrderBookSnapshot?,
        setupScore: SetupScoreBreakdown?,
        news: List<NewsItem>,
        dataQuality: DataQualityState,
        qualityNotes: List<String>,
        routineProvider: AiProviderConfig?,
        geminiProvider: AiProviderConfig,
        escalationMode: GeminiEscalationMode,
        geminiCallsToday: Int,
        geminiDailyLimit: Int,
        forceDeepReview: Boolean,
        externalQuantBias: String? = null
    ): RoutingOutcome {
        val start = System.currentTimeMillis()
        val reportId = "RPT-" + UUID.randomUUID().toString().take(8).uppercase()
        val nowMs = System.currentTimeMillis()

        // STAGE 0: Hard Data Quality Gate
        if (dataQuality == DataQualityState.INVALID || dataQuality == DataQualityState.UNAVAILABLE || ticker == null) {
            val safeReport = buildAbstentionReport(
                reportId = reportId,
                mode = mode,
                nowMs = nowMs,
                pair = pair,
                timeframe = timeframe,
                dataQuality = dataQuality,
                qualityNotes = qualityNotes,
                startMs = start
            )
            return RoutingOutcome(safeReport, 0, false, null, null)
        }

        val evidencePacket = buildCompactEvidencePacket(
            pair = pair,
            timeframe = timeframe,
            mode = mode,
            ticker = ticker,
            indicators = indicators,
            orderBook = orderBook,
            setupScore = setupScore,
            news = news,
            dataQuality = dataQuality,
            qualityNotes = qualityNotes,
            userQuestion = userQuestion
        )

        val langPrompt = if (language == AppLanguage.BM) {
            "Gunakan Bahasa Melayu ringkas, mudah difahami & jimat token. Maksimum 12-15 patah perkataan per poin."
        } else {
            "Use brief, easy-to-understand English to save tokens. Max 12-15 words per bullet."
        }

        val firebaseAvailable = aiClient.isFirebaseAvailable()
        val geminiReviewerActive = firebaseAvailable && geminiProvider.enabled && escalationMode != GeminiEscalationMode.OFF

        val routineSystemPrompt = if (geminiReviewerActive) {
            """
                You are a concise Crypto Market Analyst in LUNO AI.
                $langPrompt
                Rules: Use ONLY supplied numbers; no trade advice; be super brief and direct.
                Return strict JSON ONLY with keys:
                predictedDirection ("NAIK"|"TURUN"|"MENDATAR"), summaryShort (1-2 short sentences), targetPrice (number), invalidationPrice (number), observations (max 2 short items), interpretations (max 3 short items), bullishCondition, bullishInvalidation, bearishCondition, bearishInvalidation, neutralCondition, counterarguments (max 2 short items), riskFactors (max 2 short items), confidenceLabel, confidenceRationale (1 short sentence), auditWhatCouldBeWrong (1 short sentence), escalationNeeded (boolean), escalationReason.
            """.trimIndent()
        } else {
            """
                You are a concise Crypto Market Analyst in LUNO AI.
                $langPrompt
                Rules: Answer directly & briefly using ONLY supplied numbers; no trade advice; save tokens.
                Return strict JSON ONLY with keys:
                predictedDirection ("NAIK"|"TURUN"|"MENDATAR"), summaryShort (1-2 short sentences), targetPrice (number), invalidationPrice (number), observations (max 2 short items), interpretations (max 3 short items), bullishCondition, bullishInvalidation, bearishCondition, bearishInvalidation, neutralCondition, counterarguments (max 2 short items), riskFactors (max 2 short items), confidenceLabel, confidenceRationale (1 short sentence), auditWhatCouldBeWrong (1 short sentence).
            """.trimIndent()
        }

        // STAGE 1: Routine Engine (DeepSeek / OpenRouter / OpenAI / Groq / Claude / Custom)
        var routineJson: JSONObject? = null
        var routineRawFallback: String? = null
        var routineModelLabel = "Enjin Deterministik Sahaja"
        var routineTokens = 0
        var routineError: String? = null
        var routineSucceeded = false

        if (routineProvider != null && routineProvider.enabled && routineProvider.providerType != AiProviderType.GEMINI_FIREBASE) {
            val res = aiClient.callExternalProvider(routineProvider, routineSystemPrompt, evidencePacket)
            routineTokens += res.estimatedTokens
            if (res.success && !res.rawText.isNullOrBlank()) {
                routineSucceeded = true
                routineModelLabel = "${routineProvider.displayName} (${routineProvider.modelId})"
                routineJson = parseJsonSafely(res.rawText)
                if (routineJson == null) {
                    // Preserve non-JSON custom model output gracefully instead of discarding it
                    routineRawFallback = res.rawText.trim()
                }
            } else {
                routineError = res.errorMessage
            }
        }

        // STAGE 2: Deterministic Escalation Gate
        val triggers = mutableListOf<String>()
        if (forceDeepReview || mode == OperatingMode.DEEP_RESEARCH) {
            triggers.add("Permintaan Analisis Penuh oleh pengguna")
        }
        if (indicators?.regime == MarketRegime.HIGH_VOLATILITY_TRANSITION) {
            triggers.add("Regim volatiliti tinggi dikesan")
        }
        if (dataQuality == DataQualityState.DEGRADED || dataQuality == DataQualityState.STALE || dataQuality == DataQualityState.CONFLICTED) {
            triggers.add("Status kualiti data ${dataQuality.label}")
        }
        if (news.any { it.injectionFlagged }) {
            triggers.add("Bendera keselamatan suntikan prompt pada suapan berita")
        }
        if (routineJson?.optBoolean("escalationNeeded", false) == true) {
            triggers.add("Eskalasi Stage-1: ${routineJson.optString("escalationReason", "Konflik bukti")}")
        }
        val stage1RawDir = routineJson?.optString("predictedDirection")?.trim()?.uppercase()
            ?: when {
                routineRawFallback?.contains("NAIK", ignoreCase = true) == true -> "BULLISH"
                routineRawFallback?.contains("TURUN", ignoreCase = true) == true -> "BEARISH"
                else -> null
            }
        val normStage1 = normalizeDirToken(stage1RawDir)
        val normQuant = normalizeDirToken(externalQuantBias ?: indicators?.let {
            if ((it.ema12 ?: 0.0) >= (it.ema26 ?: 0.0)) "BULLISH" else "BEARISH"
        })
        val hasStage1QuantConflict = normStage1 != null && normQuant != null &&
            normStage1 != "NEUTRAL" && normQuant != "NEUTRAL" && normStage1 != normQuant
        if (hasStage1QuantConflict) {
            triggers.add("Konflik wajib Stage-1 ($normStage1) vs Quant ($normQuant) — Gemini Stage-3 Arbiter dipaksa")
        }
        if (!routineSucceeded && escalationMode != GeminiEscalationMode.OFF) {
            triggers.add("Tiada Stage-1 aktif/berjaya — teruskan semakan Gemini jika tersedia")
        }

        val budgetAvailable = geminiCallsToday < geminiDailyLimit
        val mandatoryConflictOverride = hasStage1QuantConflict && firebaseAvailable && geminiProvider.enabled && budgetAvailable
        val shouldEscalateToGemini = mandatoryConflictOverride || (geminiReviewerActive && when (escalationMode) {
            GeminiEscalationMode.OFF -> false
            GeminiEscalationMode.ALWAYS_DEEP -> (forceDeepReview || mode == OperatingMode.DEEP_RESEARCH) && budgetAvailable
            GeminiEscalationMode.RULE_BASED -> triggers.isNotEmpty() && budgetAvailable && (forceDeepReview || !routineSucceeded || triggers.any { !it.startsWith("Permintaan") })
            GeminiEscalationMode.USER_APPROVAL -> forceDeepReview && budgetAvailable
        })

        // STAGE 3: Independent Gemini Adversarial Review
        var geminiJson: JSONObject? = null
        var geminiModelUsed: String? = null
        var geminiTokens = 0
        var geminiError: String? = null

        if (shouldEscalateToGemini) {
            val stage1Summary = routineJson?.toString()?.take(1800)
                ?: routineRawFallback?.take(1800)
                ?: "Tiada output Stage-1."
            val geminiPrompt = """
                Anda ialah Pengulas Skeptikal & Penyelidik Mendalam bebas (Gemini Stage-3, GEN9 Seksyen 137).
                $langPrompt
                TUGAS ANDA:
                1. Semak paket bukti di bawah secara bebas. JANGAN bersetuju secara membuta tuli dengan Stage-1.
                2. Cari andaian lemah, risiko tersembunyi, hujah berlawanan terkuat, dan apa yang boleh membatalkan tesis.
                3. DILARANG mencipta angka harga atau lilin yang tiada dalam paket bukti.
                4. DILARANG memberi arahan dagangan wang sebenar.

                [PAKET BUKTI]
                $evidencePacket

                [DAPATAN STAGE-1 UNTUK DICABAR]
                $stage1Summary
            """.trimIndent()

            val gemRes = aiClient.callStructuredGemini(geminiProvider.modelId, geminiPrompt)
            geminiTokens += gemRes.estimatedTokens
            if (gemRes.success && !gemRes.rawText.isNullOrBlank()) {
                geminiModelUsed = "Gemini (${geminiProvider.modelId})"
                geminiJson = parseJsonSafely(gemRes.rawText)
                if (geminiJson == null) {
                    geminiError = "Gagal menghurai JSON berstruktur Gemini."
                }
            } else {
                // If custom Stage-1 already succeeded, treat unavailable Firebase Gemini softly rather than a blocking error
                if (!routineSucceeded) {
                    geminiError = gemRes.errorMessage
                }
            }
        }

        // STAGE 4: Deterministic Synthesis
        val primaryAiJson = geminiJson ?: routineJson
        val reviewStatus = when {
            geminiJson != null -> "GEMINI-REVIEWED"
            routineSucceeded && geminiReviewerActive -> "STAGE-1 SELESAI (${routineProvider?.displayName ?: "AI"})"
            routineSucceeded -> "ANALISIS SELESAI (${routineProvider?.displayName ?: "Custom AI"})"
            !budgetAvailable && triggers.isNotEmpty() -> "NOT GEMINI-REVIEWED (Had Bajet Harian)"
            escalationMode == GeminiEscalationMode.OFF -> "ANALISIS DETERMINISTIK"
            geminiError != null -> "NOT GEMINI-REVIEWED (Ralat Gemini)"
            else -> "ANALISIS DETERMINISTIK"
        }

        val escalationReason = when {
            geminiJson != null && triggers.isNotEmpty() -> triggers.joinToString(" • ")
            routineSucceeded -> "Analisis lengkap dijana oleh ${routineProvider?.displayName ?: "enjin AI aktif"}."
            triggers.isNotEmpty() -> triggers.joinToString(" • ")
            else -> "Analisis berasaskan data pasaran Luno semasa."
        }

        val observations = buildObservations(ticker, indicators, orderBook, primaryAiJson)
        val interpretations = buildInterpretations(indicators, setupScore, routineJson, geminiJson, routineRawFallback, routineModelLabel)

        val bullish = ScenarioDetail(
            title = "Senario Kenaikan (Bullish)",
            condition = primaryAiJson?.optString("bullishCondition")?.takeIf { it.isNotBlank() }
                ?: "Penutupan lilin sah di atas zon rintangan dengan sokongan volum relatif.",
            invalidation = primaryAiJson?.optString("bullishInvalidation")?.takeIf { it.isNotBlank() }
                ?: indicators?.supportZoneLow?.let { "Penutupan di bawah sokongan %.2f".format(it) }
                ?: "Penurunan menembusi sokongan struktur terkini."
        )
        val bearish = ScenarioDetail(
            title = "Senario Penurunan (Bearish)",
            condition = primaryAiJson?.optString("bearishCondition")?.takeIf { it.isNotBlank() }
                ?: "Penolakan pada rintangan dan penembusan di bawah sokongan terkini.",
            invalidation = primaryAiJson?.optString("bearishInvalidation")?.takeIf { it.isNotBlank() }
                ?: indicators?.resistanceZoneHigh?.let { "Penutupan melepasi rintangan %.2f".format(it) }
                ?: "Pemulihan struktur Higher High disahkan."
        )
        val neutral = ScenarioDetail(
            title = "Senario Mendatar / Tunggu (Neutral)",
            condition = primaryAiJson?.optString("neutralCondition")?.takeIf { it.isNotBlank() }
                ?: "Harga kekal dalam julat sokongan-rintangan sementara volatiliti menyusut.",
            invalidation = "Pecahan jelas dengan pengesahan penutupan lilin dan volum."
        )

        val counterargs = extractStringList(geminiJson ?: routineJson, "counterarguments").ifEmpty {
            listOf(
                "Corak carta adalah subjektif; lilin semasa belum tentu membentuk aliran berterusan.",
                "Kecairan buku pesanan Luno boleh ditarik balik serta-merta dan tidak mewakili pasaran global penuh."
            )
        }

        val risks = extractStringList(primaryAiJson, "riskFactors").ifEmpty {
            listOf(
                "Risiko jurang harga (gap), gelinciran, dan perubahan sentimen makro mengejut.",
                "Sekiranya sumber OHLCV awam berbeza sebut harga dengan Luno MYR, tukaran mata wang boleh mempengaruhi tahap tepat."
            )
        }

        val missing = mutableListOf<String>()
        if (orderBook == null) missing.add("Buku pesanan Luno tidak tersedia.")
        if (indicators == null) missing.add("Data lilin OHLCV tidak mencukupi.")
        if (news.isEmpty() && mode == OperatingMode.NEWS_ONLY) missing.add("Tiada berita pasaran semasa dimuatkan.")
        if (routineError != null) missing.add("Stage-1 (${routineProvider?.displayName}): $routineError")
        if (geminiError != null) missing.add("Stage-3 Gemini: $geminiError")

        val confLabel = primaryAiJson?.optString("confidenceLabel")?.takeIf { it.isNotBlank() }
            ?: if (dataQuality == DataQualityState.PASS && indicators != null) "Sederhana / Medium" else "Rendah / Low"
        val confRationale = primaryAiJson?.optString("confidenceRationale")?.takeIf { it.isNotBlank() }
            ?: "Penilaian berdasarkan liputan penunjuk ${setupScore?.coveragePercent?.toInt() ?: 0}% dan status data ${dataQuality.label}. Label keyakinan bukan kebarangkalian."

        val auditNotes = buildList {
            primaryAiJson?.optString("auditWhatCouldBeWrong")?.takeIf { it.isNotBlank() }?.let { add(it) }
            addAll(qualityNotes.take(2))
            add("Simulasi kajian sahaja — bukan nasihat pelaburan.")
        }

        val rawDir = primaryAiJson?.optString("predictedDirection")?.uppercase()?.trim().orEmpty()
        val predictedDirection = when {
            rawDir.contains("NAIK") || rawDir.contains("BULL") || rawDir.contains("UP") -> "NAIK"
            rawDir.contains("TURUN") || rawDir.contains("BEAR") || rawDir.contains("DOWN") -> "TURUN"
            rawDir.contains("MENDATAR") || rawDir.contains("NEUTRAL") || rawDir.contains("SIDE") -> "MENDATAR"
            routineRawFallback?.contains("NAIK", ignoreCase = true) == true -> "NAIK"
            routineRawFallback?.contains("TURUN", ignoreCase = true) == true -> "TURUN"
            indicators?.regime == MarketRegime.TRENDING_UP -> "NAIK"
            indicators?.regime == MarketRegime.TRENDING_DOWN -> "TURUN"
            else -> "MENDATAR"
        }

        val parsedTarget = primaryAiJson?.optDouble("targetPrice", 0.0)?.takeIf { !it.isNaN() && it > 0.0 }
        val parsedInv = primaryAiJson?.optDouble("invalidationPrice", 0.0)?.takeIf { !it.isNaN() && it > 0.0 }

        val targetHint = parsedTarget ?: when (predictedDirection) {
            "NAIK" -> indicators?.resistanceZoneHigh ?: (ticker.lastPrice * 1.03)
            "TURUN" -> indicators?.supportZoneLow ?: (ticker.lastPrice * 0.97)
            else -> indicators?.resistanceZoneLow ?: (ticker.lastPrice * 1.01)
        }
        val invalidationHint = parsedInv ?: when (predictedDirection) {
            "NAIK" -> indicators?.supportZoneLow ?: (ticker.lastPrice * 0.98)
            "TURUN" -> indicators?.resistanceZoneHigh ?: (ticker.lastPrice * 1.02)
            else -> indicators?.supportZoneLow ?: (ticker.lastPrice * 0.985)
        }

        val routineDirRaw = routineJson?.optString("predictedDirection")?.takeIf { it.isNotBlank() }
            ?: when {
                routineRawFallback?.contains("NAIK", ignoreCase = true) == true -> "NAIK"
                routineRawFallback?.contains("TURUN", ignoreCase = true) == true -> "TURUN"
                else -> null
            }
        val geminiDirRaw = geminiJson?.optString("predictedDirection")?.takeIf { it.isNotBlank() }
        val routineSumRaw = routineJson?.optString("summaryShort")?.takeIf { it.isNotBlank() }
            ?: routineRawFallback?.take(220)
        val geminiSumRaw = geminiJson?.optString("summaryShort")?.takeIf { it.isNotBlank() }
            ?: geminiJson?.optJSONArray("interpretations")?.optString(0)?.takeIf { it.isNotBlank() }

        val summaryShort = primaryAiJson?.optString("summaryShort")?.takeIf { it.isNotBlank() }
            ?: routineRawFallback?.take(220)
            ?: interpretations.firstOrNull()?.text
            ?: "Harga ${ticker.pair} sekitar ${"%.2f".format(ticker.lastPrice)} dengan kecenderungan $predictedDirection."

        val report = AnalysisReport(
            reportId = reportId,
            mode = mode,
            generatedAtUtcMs = nowMs,
            pair = pair,
            timeframe = timeframe,
            dataQualityState = dataQuality,
            sourceManifest = listOf(
                "Luno (${ticker.exchange})",
                indicators?.let { "OHLCV ${timeframe.label} (${it.candleCount})" } ?: "OHLCV Tiada",
                "Berita (${news.size})"
            ),
            missingData = missing,
            observations = observations,
            interpretations = interpretations,
            bullishScenario = bullish,
            bearishScenario = bearish,
            neutralScenario = neutral,
            riskAndLimitations = risks.take(2),
            counterarguments = counterargs.take(2),
            confidenceLabel = confLabel,
            confidenceRationale = confRationale,
            auditNotes = auditNotes,
            routineModelUsed = routineModelLabel,
            geminiModelUsed = geminiModelUsed,
            reviewStatus = reviewStatus,
            escalationReason = escalationReason,
            estimatedLatencyMs = System.currentTimeMillis() - start,
            predictedDirection = predictedDirection,
            summaryShort = summaryShort,
            targetPriceHint = targetHint,
            invalidationPriceHint = invalidationHint,
            routineDirectionRaw = routineDirRaw,
            geminiDirectionRaw = geminiDirRaw,
            routineSummaryRaw = routineSumRaw,
            geminiSummaryRaw = geminiSumRaw
        )

        return RoutingOutcome(
            report = report,
            totalTokensEstimated = routineTokens + geminiTokens,
            geminiWasCalled = geminiJson != null,
            routineProviderError = routineError,
            geminiError = geminiError
        )
    }

    private fun buildCompactEvidencePacket(
        pair: String,
        timeframe: ChartTimeframe,
        mode: OperatingMode,
        ticker: CanonicalTicker,
        indicators: IndicatorSnapshot?,
        orderBook: OrderBookSnapshot?,
        setupScore: SetupScoreBreakdown?,
        news: List<NewsItem>,
        dataQuality: DataQualityState,
        qualityNotes: List<String>,
        userQuestion: String
    ): String {
        val newsLines = news.take(2).joinToString(" | ") { it.headline.take(80) }.ifBlank { "Tiada" }
        return """
            PAIR:$pair TF:${timeframe.label} QUALITY:${dataQuality.label}
            PRICE:last=${ticker.lastPrice} bid=${ticker.bidPrice} ask=${ticker.askPrice} spread=${"%.1f".format(ticker.spreadBps)}bps
            OB:${orderBook?.let { "imb=${"%.2f".format(it.imbalanceRatio)} ${it.stateLabel}" } ?: "N/A"}
            IND:${
            indicators?.let {
                "rsi=${it.rsi14?.let { r -> "%.1f".format(r) }} ema12=${it.ema12?.let { e -> "%.2f".format(e) }} ema26=${it.ema26?.let { e -> "%.2f".format(e) }} sup=${it.supportZoneLow?.let { s -> "%.2f".format(s) }}-${it.supportZoneHigh?.let { s -> "%.2f".format(s) }} res=${it.resistanceZoneLow?.let { r -> "%.2f".format(r) }}-${it.resistanceZoneHigh?.let { r -> "%.2f".format(r) }} reg=${it.regime.name}"
            } ?: "N/A"
        }
            SCORE:${setupScore?.let { "${"%.0f".format(it.totalScore)}/100" } ?: "N/A"}
            NEWS:$newsLines
            Q:${userQuestion.ifBlank { "Jangkaan arah dan paras penting." }}
        """.trimIndent()
    }

    private fun buildObservations(
        ticker: CanonicalTicker,
        indicators: IndicatorSnapshot?,
        orderBook: OrderBookSnapshot?,
        aiJson: JSONObject?
    ): List<EvidenceClaim> {
        val aiObs = extractStringList(aiJson, "observations").take(3)
        if (aiObs.isNotEmpty()) {
            return aiObs.map { EvidenceClaim(it, EvidenceTag.OBSERVED, "Ringkasan AI") }
        }
        val list = mutableListOf<EvidenceClaim>()
        list.add(
            EvidenceClaim(
                text = "${ticker.pair}: ${"%.2f".format(ticker.lastPrice)} ${ticker.quoteAsset} (Spread ${"%.1f".format(ticker.spreadBps)} bps).",
                tag = EvidenceTag.OBSERVED,
                sourceRef = "Luno API"
            )
        )
        if (indicators != null) {
            list.add(
                EvidenceClaim(
                    text = "${indicators.timeframe.label} ${indicators.regime.labelBm} · RSI ${indicators.rsi14?.let { "%.1f".format(it) } ?: "N/A"}.",
                    tag = EvidenceTag.OBSERVED,
                    sourceRef = "Penunjuk Teknikal"
                )
            )
        }
        return list
    }

    private fun buildInterpretations(
        indicators: IndicatorSnapshot?,
        setupScore: SetupScoreBreakdown?,
        routineJson: JSONObject?,
        geminiJson: JSONObject?,
        routineRawFallback: String?,
        routineModelLabel: String
    ): List<EvidenceClaim> {
        val list = mutableListOf<EvidenceClaim>()
        extractStringList(routineJson, "interpretations").take(3).forEach {
            list.add(EvidenceClaim(it, EvidenceTag.INFERRED, routineModelLabel))
        }
        if (routineJson == null && !routineRawFallback.isNullOrBlank()) {
            list.add(EvidenceClaim(routineRawFallback.take(800), EvidenceTag.INFERRED, routineModelLabel))
        }
        extractStringList(geminiJson, "interpretations").take(2).forEach {
            list.add(EvidenceClaim("[Semakan Gemini] $it", EvidenceTag.INFERRED, "Gemini"))
        }
        if (list.isEmpty()) {
            indicators?.regimeRationale?.let {
                list.add(EvidenceClaim(it, EvidenceTag.INFERRED, "Pengelas Regim"))
            }
            if (setupScore != null) {
                list.add(
                    EvidenceClaim(
                        text = "Skor Setup: ${"%.0f".format(setupScore.totalScore)}/100.",
                        tag = EvidenceTag.INFERRED,
                        sourceRef = "SetupScoringEngine"
                    )
                )
            }
        }
        return list
    }

    private fun buildAbstentionReport(
        reportId: String,
        mode: OperatingMode,
        nowMs: Long,
        pair: String,
        timeframe: ChartTimeframe,
        dataQuality: DataQualityState,
        qualityNotes: List<String>,
        startMs: Long
    ): AnalysisReport {
        return AnalysisReport(
            reportId = reportId,
            mode = mode,
            generatedAtUtcMs = nowMs,
            pair = pair,
            timeframe = timeframe,
            dataQualityState = dataQuality,
            sourceManifest = listOf("Pintu Kualiti Data: GAGAL (${dataQuality.label})"),
            missingData = qualityNotes.ifEmpty { listOf("Data pasaran langsung tidak tersedia atau tidak sah.") },
            observations = listOf(
                EvidenceClaim(
                    "Sistem berhenti pada sempadan bukti yang diketahui kerana kualiti data berada pada status ${dataQuality.label}.",
                    EvidenceTag.INSUFFICIENT,
                    "MarketDataQualityGate"
                )
            ),
            interpretations = listOf(
                EvidenceClaim(
                    "Tiada kesimpulan arah pasaran boleh dibuat tanpa data harga dan lilin yang disahkan.",
                    EvidenceTag.UNAVAILABLE,
                    "Polisi Abstensi GEN9"
                )
            ),
            bullishScenario = ScenarioDetail("Senario Kenaikan", "Tidak dapat dinilai (data tiada)", "Menunggu data sah"),
            bearishScenario = ScenarioDetail("Senario Penurunan", "Tidak dapat dinilai (data tiada)", "Menunggu data sah"),
            neutralScenario = ScenarioDetail("Senario Mendatar", "Pegang status pemerhatian sehingga suapan pulih.", "Suapan data kembali FRESH"),
            riskAndLimitations = listOf("Analisis disekat oleh pintu keselamatan data (Seksyen 120) untuk mengelakkan nilai rekaan."),
            counterarguments = listOf("Jangan buat andaian pasaran semasa suapan terputus atau lapuk."),
            confidenceLabel = "Data Tidak Mencukupi / Insufficient",
            confidenceRationale = "Kegagalan pintu kualiti data menghentikan panggilan AI bagi mengelakkan halusinasi.",
            auditNotes = qualityNotes + "Dasar P0: Tiada data palsu dipaparkan.",
            routineModelUsed = "Disekat (Gate P0)",
            geminiModelUsed = null,
            reviewStatus = "ABSTAINED (DATA QUALITY GATE)",
            escalationReason = "Panggilan AI ditahan kerana data tidak sah/tiada.",
            estimatedLatencyMs = System.currentTimeMillis() - startMs
        )
    }

    private fun parseJsonSafely(raw: String): JSONObject? {
        return try {
            val trimmed = raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val startIdx = trimmed.indexOf('{')
            val endIdx = trimmed.lastIndexOf('}')
            if (startIdx >= 0 && endIdx > startIdx) {
                JSONObject(trimmed.substring(startIdx, endIdx + 1))
            } else {
                JSONObject(trimmed)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractStringList(json: JSONObject?, key: String): List<String> {
        if (json == null) return emptyList()
        val arr = json.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).takeIf { it.isNotBlank() }
        }
    }

    private fun normalizeDirToken(raw: String?): String? {
        val up = raw?.trim()?.uppercase() ?: return null
        return when {
            up.contains("BULLISH_PULLBACK") || up.contains("NAIK") || up.contains("BULL") || up.contains("UP") -> "BULLISH"
            up.contains("TURUN") || up.contains("BEAR") || up.contains("DOWN") -> "BEARISH"
            up.contains("MENDATAR") || up.contains("NEUT") || up.contains("SIDE") -> "NEUTRAL"
            else -> null
        }
    }
}
