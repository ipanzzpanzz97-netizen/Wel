package com.example.domain.quantum

import com.example.data.model.AiEnsembleSummary
import com.example.data.model.AnalysisReport
import com.example.data.model.CanonicalTicker
import com.example.data.model.DataQualityState
import com.example.data.model.HorizonForecastResult
import com.example.data.model.MarketRegime
import com.example.data.model.MarketTrade
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.QuantumActionDecision
import com.example.data.model.QuantumCalibrationStatus
import com.example.data.model.QuantumForecastReport
import com.example.data.model.QuantumHorizon
import com.example.data.model.QuantumScenario
import com.example.domain.analytics.IndicatorEngine
import com.example.domain.quality.MarketDataQualityGate
import java.util.UUID
import kotlin.math.abs

/**
 * LUNO AI — Quantum Forecast Engine Orchestrator (Sections 1–12).
 * Independently evaluates 15m, 1h, 4h, 24h, and 7d horizons without copying between timeframes,
 * preserves DeepSeek vs Gemini disagreements, enforces No-Trade Protection, and follows Zero-Hallucination rules.
 */
object QuantumForecastEngine {

    private const val UNAVAILABLE = "[UNAVAILABLE]"

    fun generateForecastReport(
        pair: String,
        ticker: CanonicalTicker?,
        candlesByHorizon: Map<QuantumHorizon, List<OhlcvCandle>>,
        btcCandlesForCorrelation: List<OhlcvCandle>,
        crossAssetCandles: List<OhlcvCandle>,
        orderBook: OrderBookSnapshot?,
        recentTrades: List<MarketTrade>,
        news: List<NewsItem>,
        aiEnsemble: AiEnsembleSummary,
        nowUtcMs: Long = System.currentTimeMillis(),
        minOosSampleSize: Int = QuantumCalibrationAndDistributionEngine.DEFAULT_MIN_OOS_SAMPLES
    ): QuantumForecastReport {
        val currentPrice = ticker?.lastPrice?.takeIf { it > 0.0 }
        val quoteAsset = ticker?.quoteAsset ?: "MYR"

        val primaryCandles = candlesByHorizon[QuantumHorizon.H4]?.takeIf { it.isNotEmpty() }
            ?: candlesByHorizon[QuantumHorizon.H1].orEmpty()
        val primaryIndicators = IndicatorEngine.analyze(
            primaryCandles,
            QuantumHorizon.H4.sourceTimeframe
        )

        val marketFactors = AdvancedMarketStructureEngine.analyzeMarketFactors(
            pair = pair,
            primaryCandles = primaryCandles,
            indicators = primaryIndicators,
            orderBook = orderBook,
            recentTrades = recentTrades,
            btcCandles = btcCandlesForCorrelation,
            crossAssetCandles = crossAssetCandles
        )

        val newsIntel = AdvancedMarketStructureEngine.analyzeNewsIntelligence(
            pair = pair,
            news = news,
            ticker = ticker,
            nowUtcMs = nowUtcMs
        )

        // Check AI ensemble disagreement against quantitative bias
        val h4Bias = primaryIndicators?.let {
            if ((it.ema12 ?: 0.0) >= (it.ema26 ?: 0.0)) "NAIK" else "TURUN"
        }
        val reconciledAi = reconcileEnsembleDisagreement(aiEnsemble, h4Bias)

        val horizonResults = QuantumHorizon.entries.map { horizon ->
            val rawCandles = candlesByHorizon[horizon].orEmpty()
            evaluateSingleHorizon(
                horizon = horizon,
                ticker = ticker,
                rawCandles = rawCandles,
                orderBook = orderBook,
                hasCriticalUnverifiedNews = newsIntel.hasCriticalUnverifiedNews,
                aiEnsemble = reconciledAi,
                nowUtcMs = nowUtcMs,
                minOosSampleSize = minOosSampleSize
            )
        }

        val allNoTradeReasons = horizonResults
            .flatMap { it.noTradeReasons }
            .distinct()

        val overallDecision = when {
            horizonResults.all { it.actionDecision == QuantumActionDecision.NO_TRADE } -> QuantumActionDecision.NO_TRADE
            horizonResults.any { it.actionDecision == QuantumActionDecision.TRADE } -> QuantumActionDecision.TRADE
            else -> QuantumActionDecision.WATCH
        }

        val dataSources = buildList {
            add(ticker?.let { "Luno Spot (${it.exchange})" } ?: "Luno Spot ($UNAVAILABLE)")
            add(orderBook?.let { "Luno OrderBook (${it.stateLabel})" } ?: "OrderBook ($UNAVAILABLE)")
            add("Multi-Horizon OHLCV (${horizonResults.count { it.candleCount > 0 }}/5 tersedia)")
            add(if (news.isEmpty()) "Berita ($UNAVAILABLE)" else "Berita Disanitasi (${news.size})")
        }

        return QuantumForecastReport(
            reportId = "QNT-" + UUID.randomUUID().toString().take(8).uppercase(),
            generatedAtUtcMs = nowUtcMs,
            pair = pair,
            currentPrice = currentPrice,
            quoteAsset = quoteAsset,
            dataSources = dataSources,
            marketFactors = marketFactors,
            newsIntel = newsIntel,
            aiEnsemble = reconciledAi,
            horizonForecasts = horizonResults,
            overallDecision = overallDecision,
            overallNoTradeReasons = allNoTradeReasons,
            zeroHallucinationAuditNote = "Peraturan Sifar-Halusinasi Aktif: Semua harga/indikator yang tiada ditandakan [UNAVAILABLE]; fakta [OBSERVED], tafsiran [INFERRED], dan dakwaan belum disahkan [UNVERIFIED] dipisahkan."
        )
    }

    private fun evaluateSingleHorizon(
        horizon: QuantumHorizon,
        ticker: CanonicalTicker?,
        rawCandles: List<OhlcvCandle>,
        orderBook: OrderBookSnapshot?,
        hasCriticalUnverifiedNews: Boolean,
        aiEnsemble: AiEnsembleSummary,
        nowUtcMs: Long,
        minOosSampleSize: Int
    ): HorizonForecastResult {
        val (validCandles, audit) = MarketDataQualityGate.validateCandles(
            rawCandles = rawCandles,
            timeframe = horizon.sourceTimeframe,
            ticker = ticker,
            nowUtcMs = nowUtcMs
        )
        val indicators = IndicatorEngine.analyze(validCandles, horizon.sourceTimeframe)
        val currentPrice = ticker?.lastPrice?.takeIf { it > 0.0 } ?: validCandles.lastOrNull()?.close
        val distribution = QuantumCalibrationAndDistributionEngine.estimateDistribution(
            candles = validCandles,
            currentPrice = currentPrice,
            horizon = horizon
        )

        val spreadBps = orderBook?.spreadBps ?: ticker?.spreadBps
        val atrPct = if (indicators?.atr14 != null && currentPrice != null && currentPrice > 0.0) {
            (indicators.atr14 / currentPrice) * 100.0
        } else null

        val confidenceLabel = when {
            audit.overallState != DataQualityState.PASS || indicators == null -> "Rendah (Data Tidak Penuh)"
            aiEnsemble.modelsDisagree -> "Rendah-Sederhana (Model AI Bercanggah)"
            indicators.regime in setOf(MarketRegime.TRENDING_UP, MarketRegime.TRENDING_DOWN) -> "Sederhana-Tinggi"
            else -> "Sederhana"
        }

        val probabilities = QuantumCalibrationAndDistributionEngine.estimateHorizonProbabilities(
            candles = validCandles,
            indicators = indicators,
            distribution = distribution,
            horizon = horizon,
            dataQuality = audit.overallState,
            modelConfidenceLabel = confidenceLabel,
            minOosSampleSize = minOosSampleSize
        )

        // Expected R:R from distribution MFE vs MAE
        val expectedRr = if (distribution != null && distribution.maeEstimatePct > 0.0) {
            val netRewardPct = (abs(distribution.expectedReturnPct) - 0.85).coerceAtLeast(0.0) // deduct ~85bps fees/spread/slippage
            netRewardPct / distribution.maeEstimatePct
        } else null

        // Section 10: No-Trade Protection triggers
        val noTradeReasons = mutableListOf<String>()
        if (ticker == null || currentPrice == null || indicators == null ||
            audit.overallState in setOf(DataQualityState.INVALID, DataQualityState.UNAVAILABLE, DataQualityState.STALE)
        ) {
            noTradeReasons.add("${horizon.code}: Data tidak lengkap atau terlalu lama (${audit.overallState.label}).")
        }
        if (spreadBps != null && spreadBps > 65.0) {
            noTradeReasons.add("${horizon.code}: Spread tidak munasabah (${"%.1f".format(spreadBps)} bps > 65 bps).")
        }
        if ((atrPct != null && atrPct > 4.5) || audit.notes.any { it.contains("Lompatan harga luar biasa") }) {
            noTradeReasons.add("${horizon.code}: Volatiliti luar biasa dikesan.")
        }
        if (hasCriticalUnverifiedNews) {
            noTradeReasons.add("${horizon.code}: Berita kritikal belum disahkan ([UNVERIFIED]).")
        }
        if (aiEnsemble.modelsDisagree) {
            noTradeReasons.add("${horizon.code}: Percanggahan model AI/bukti (${aiEnsemble.disagreementReason}).")
        }
        if (expectedRr != null && expectedRr < 1.15) {
            noTradeReasons.add("${horizon.code}: Ganjaran jangkaan berbanding MAE tidak berbaloi (R:R ${"%.2f".format(expectedRr)}).")
        }
        if (probabilities.calibrationStatus == QuantumCalibrationStatus.UNCALIBRATED_ESTIMATE) {
            noTradeReasons.add("${horizon.code}: Sampel luar sampel belum mencukupi (UNCALIBRATED ESTIMATE).")
        }

        val dominantProb = maxOf(probabilities.directionalBullishPct, probabilities.directionalBearishPct)
        val decision = when {
            noTradeReasons.isNotEmpty() -> QuantumActionDecision.NO_TRADE
            dominantProb >= 55.0 && (expectedRr ?: 0.0) >= 1.4 -> QuantumActionDecision.TRADE
            else -> QuantumActionDecision.WATCH
        }

        val uncertaintyLabel = when {
            probabilities.calibrationStatus == QuantumCalibrationStatus.UNCALIBRATED_ESTIMATE -> "Tinggi (Belum Dikalibrasi)"
            distribution != null && distribution.expectedVolatilityPct > 3.5 -> "Tinggi (Julat P10–P90 Lebar)"
            probabilities.oosSampleSize >= 20 -> "Sederhana / Terukur (Brier ${"%.3f".format(probabilities.oosBrierScore ?: 0.0)})"
            else -> "Sederhana"
        }

        val quote = ticker?.quoteAsset ?: "MYR"
        val bullTarget = distribution?.let { "$quote %,.2f (P75)".format(it.p75Price) } ?: UNAVAILABLE
        val bearTarget = distribution?.let { "$quote %,.2f (P25)".format(it.p25Price) } ?: UNAVAILABLE
        val neutralTarget = distribution?.let { "$quote %,.2f (Median)".format(it.medianPrice) } ?: UNAVAILABLE

        val supInv = indicators?.supportZoneLow?.let { "$quote %,.2f".format(it) } ?: UNAVAILABLE
        val resInv = indicators?.resistanceZoneHigh?.let { "$quote %,.2f".format(it) } ?: UNAVAILABLE

        val bullishScenario = QuantumScenario(
            directionLabel = "Senario Bullish (${horizon.code})",
            triggerCondition = "Penutupan lilin ${horizon.sourceTimeframe.label} di atas rintangan dengan sokongan volum.",
            supportingEvidence = listOfNotNull(
                indicators?.structureSummary,
                "P(BULLISH) = ${"%.1f".format(probabilities.directionalBullishPct)}%"
            ),
            targetPrice = bullTarget,
            expectedDuration = horizon.labelBm,
            invalidationLevel = supInv,
            changeRisks = listOf("Penolakan rintangan palsu (false breakout)", "Lonjakan spread atau berita makro negatif")
        )
        val bearishScenario = QuantumScenario(
            directionLabel = "Senario Bearish (${horizon.code})",
            triggerCondition = "Penutupan lilin ${horizon.sourceTimeframe.label} di bawah sokongan dengan tekanan jualan.",
            supportingEvidence = listOfNotNull(
                indicators?.regimeRationale,
                "P(BEARISH) = ${"%.1f".format(probabilities.directionalBearishPct)}%"
            ),
            targetPrice = bearTarget,
            expectedDuration = horizon.labelBm,
            invalidationLevel = resInv,
            changeRisks = listOf("Sapuan kecairan bawah (liquidity sweep) & pemulihan pantas", "Berita institusi positif mengejut")
        )
        val neutralScenario = QuantumScenario(
            directionLabel = "Senario Neutral / Mendatar (${horizon.code})",
            triggerCondition = "Harga kekal di antara $supInv dan $resInv tanpa pengembangan volum.",
            supportingEvidence = listOf("P(NEUTRAL) = ${"%.1f".format(probabilities.directionalNeutralPct)}%"),
            targetPrice = neutralTarget,
            expectedDuration = horizon.labelBm,
            invalidationLevel = "Penembusan sah di luar julat P25–P75",
            changeRisks = listOf("Letusan volatiliti selepas mampatan Bollinger")
        )

        val techSummary = if (indicators != null) {
            "${horizon.sourceTimeframe.label}: ${indicators.regime.labelBm} | RSI14=${indicators.rsi14?.let { "%.1f".format(it) } ?: "N/A"} | Candle=${validCandles.size}"
        } else {
            "$UNAVAILABLE (Lilin tidak cukup)"
        }

        return HorizonForecastResult(
            horizon = horizon,
            dataStatus = audit.overallState,
            candleSource = validCandles.lastOrNull()?.source ?: UNAVAILABLE,
            candleCount = validCandles.size,
            regime = indicators?.regime ?: MarketRegime.MIXED_UNCERTAIN,
            probabilities = probabilities,
            distribution = distribution,
            expectedRewardToRisk = expectedRr,
            actionDecision = decision,
            noTradeReasons = noTradeReasons,
            uncertaintyLevelLabel = uncertaintyLabel,
            bullishScenario = bullishScenario,
            bearishScenario = bearishScenario,
            neutralScenario = neutralScenario,
            technicalSummary = techSummary
        )
    }

    fun buildEnsembleSummary(
        routineReport: AnalysisReport?,
        geminiInvoked: Boolean,
        deepSeekOutput: String?,
        geminiOutput: String?,
        deepSeekDir: String?,
        geminiDir: String?
    ): AiEnsembleSummary {
        val dsDirNorm = normalizeDirection(deepSeekDir ?: routineReport?.predictedDirection)
        val gemDirNorm = normalizeDirection(geminiDir)
        val disagree = dsDirNorm != null && gemDirNorm != null && dsDirNorm != gemDirNorm
        val reason = if (disagree) {
            "DeepSeek ($dsDirNorm) bercanggah dengan semakan Gemini ($gemDirNorm) — perbezaan dikekalkan tanpa memaksa persetujuan."
        } else null

        return AiEnsembleSummary(
            deepSeekSummary = deepSeekOutput?.takeIf { it.isNotBlank() }
                ?: routineReport?.summaryShort?.takeIf { it.isNotBlank() }
                ?: "DeepSeek (Stage-1): Pemantauan indikator deterministik & perubahan struktur pasaran.",
            deepSeekDirection = dsDirNorm,
            geminiSummary = geminiOutput?.takeIf { it.isNotBlank() }
                ?: if (geminiInvoked) "Semakan mendalam Gemini selesai." else "Gemini (Stage-3): Dipanggil apabila nilai penyelidikan mendalam melebihi kos token.",
            geminiDirection = gemDirNorm,
            geminiInvoked = geminiInvoked,
            modelsDisagree = disagree,
            disagreementReason = reason
        )
    }

    private fun reconcileEnsembleDisagreement(
        ensemble: AiEnsembleSummary,
        quantBias: String?
    ): AiEnsembleSummary {
        if (ensemble.modelsDisagree) return ensemble
        val ds = normalizeDirection(ensemble.deepSeekDirection)
        val gem = normalizeDirection(ensemble.geminiDirection)
        val q = normalizeDirection(quantBias)
        val aiDir = gem ?: ds
        if (aiDir != null && q != null && aiDir != "NEUTRAL" && q != "NEUTRAL" && aiDir != q) {
            return ensemble.copy(
                modelsDisagree = true,
                disagreementReason = "Model AI ($aiDir) bercanggah dengan arah kuantitatif EMA/struktur ($q)."
            )
        }
        return ensemble
    }

    private fun normalizeDirection(raw: String?): String? {
        val up = raw?.trim()?.uppercase() ?: return null
        return when {
            up.contains("NAIK") || up.contains("BULL") || up.contains("UP") -> "BULLISH"
            up.contains("TURUN") || up.contains("BEAR") || up.contains("DOWN") -> "BEARISH"
            up.contains("MENDATAR") || up.contains("NEUT") || up.contains("SIDE") -> "NEUTRAL"
            else -> null
        }
    }
}
