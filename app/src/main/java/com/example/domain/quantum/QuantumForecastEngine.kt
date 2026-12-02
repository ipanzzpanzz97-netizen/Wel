package com.example.domain.quantum

import com.example.data.local.ExperimentEntity
import com.example.data.local.QuantumForecastEntity
import com.example.data.model.AiEnsembleSummary
import com.example.data.model.AnalysisReport
import com.example.data.model.CanonicalTicker
import com.example.data.model.DataQualityState
import com.example.data.model.DeploymentMode
import com.example.data.model.HorizonForecastResult
import com.example.data.model.IndicatorSnapshot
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
import com.example.data.model.SystemOperatingHealth
import com.example.domain.analytics.IndicatorEngine
import com.example.domain.quality.MarketDataQualityGate
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * LUNO AI — Quantum Forecast Engine Orchestrator (GEN13–GEN15).
 * Independently evaluates 15m, 1h, 4h, 24h, and 7d horizons without copying between timeframes,
 * enforces EMA Pullback reconciliation, Luno 0.70% fee-adjusted R:R, Student-t Tail-Risk & Decision Utility,
 * Point-in-Time Lineage, Degraded-Mode Control, and the 7-Gate Shadow Deployment Checklist.
 */
object QuantumForecastEngine {

    private const val UNAVAILABLE = "[UNAVAILABLE]"
    private const val LUNO_ROUND_TRIP_FEE_PCT = 0.70 // 0.35% maker/base x 2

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
        minOosSampleSize: Int = QuantumCalibrationAndDistributionEngine.DEFAULT_MIN_OOS_SAMPLES,
        experiments: List<ExperimentEntity> = emptyList(),
        quantumRecords: List<QuantumForecastEntity> = emptyList(),
        rateLimitThrottledCount: Long = 0L,
        activeModelVersion: String = "Quantum-v1.5-GEN15"
    ): QuantumForecastReport {
        val currentPrice = ticker?.lastPrice?.takeIf { it > 0.0 }
        val quoteAsset = ticker?.quoteAsset ?: "MYR"

        // Use H24 (ChartTimeframe.H4) for Rolling 4H correlation when available, falling back to H4/H1
        val correlationCandles = candlesByHorizon[QuantumHorizon.H24]?.takeIf { it.size >= 15 }
            ?: candlesByHorizon[QuantumHorizon.H4]?.takeIf { it.isNotEmpty() }
            ?: candlesByHorizon[QuantumHorizon.H1].orEmpty()

        val primaryCandles = candlesByHorizon[QuantumHorizon.H4]?.takeIf { it.isNotEmpty() }
            ?: candlesByHorizon[QuantumHorizon.H1].orEmpty()
        val primaryIndicators = IndicatorEngine.analyze(
            primaryCandles,
            QuantumHorizon.H4.sourceTimeframe
        )
        val pocPrice = AdvancedMarketStructureEngine.computeVolumeProfilePocPrice(primaryCandles)

        // GEN15 Sec 1 & 2: Data Lineage & Outage/Degraded Control
        val (lineageRecords, systemHealth, healthReasons) = TailRiskAndGovernanceEngine.buildDataLineageAndHealth(
            pair = pair,
            ticker = ticker,
            orderBook = orderBook,
            candlesByHorizon = candlesByHorizon,
            newsCount = news.size,
            nowUtcMs = nowUtcMs,
            rateLimitThrottledCount = rateLimitThrottledCount
        )

        val marketFactors = AdvancedMarketStructureEngine.analyzeMarketFactors(
            pair = pair,
            primaryCandles = correlationCandles,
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

        // Sec 13 #1: EMA Pullback Conflict Fix -> BULLISH_PULLBACK aligns with BULLISH, preventing false conflict
        val quantBias = classifyQuantitativeBias(primaryIndicators, pocPrice)
        val reconciledAi = reconcileEnsembleDisagreement(aiEnsemble, quantBias)

        val horizonResults = QuantumHorizon.entries.map { horizon ->
            val rawCandles = candlesByHorizon[horizon].orEmpty()
            evaluateSingleHorizon(
                horizon = horizon,
                ticker = ticker,
                rawCandles = rawCandles,
                orderBook = orderBook,
                hasCriticalUnverifiedNews = newsIntel.hasCriticalUnverifiedNews,
                aiEnsemble = reconciledAi,
                systemHealth = systemHealth,
                nowUtcMs = nowUtcMs,
                minOosSampleSize = minOosSampleSize
            )
        }

        // GEN15 Sec 4: Heavy-Tailed Student-t Monte Carlo Tail-Risk & Stress Engine
        val tailRisk = TailRiskAndGovernanceEngine.evaluateTailRisk(
            pair = pair,
            candles = primaryCandles,
            orderBook = orderBook,
            nowUtcMs = nowUtcMs
        )

        // GEN15 Sec 9: Execution Reality Audit
        val executionAudit = TailRiskAndGovernanceEngine.evaluateExecutionReality(
            ticker = ticker,
            orderBook = orderBook,
            candles = primaryCandles
        )

        val h4Result = horizonResults.find { it.horizon == QuantumHorizon.H4 } ?: horizonResults.firstOrNull()

        // GEN15 Sec 3: Decision-Utility Optimization (BUY vs SELL HOLDING vs WAIT vs NO TRADE)
        val decisionUtility = TailRiskAndGovernanceEngine.optimizeDecisionUtility(
            primaryHorizon = h4Result,
            executionAudit = executionAudit,
            tailRisk = tailRisk,
            systemHealth = systemHealth
        )

        // GEN15 Sec 5: Adversarial Forecast Audit
        val adversarialAudit = TailRiskAndGovernanceEngine.runAdversarialAudit(
            aiEnsemble = reconciledAi,
            indicators = primaryIndicators,
            primaryHorizon = h4Result,
            systemHealth = systemHealth,
            newsIntel = newsIntel
        )

        // GEN15 Sec 8: Multiple-Testing & Purged CPCV Summary
        val multipleTesting = TailRiskAndGovernanceEngine.buildMultipleTestingReport(
            experiments = experiments,
            embargoCandles = 4
        )

        // GEN15 Sec 12: Automated 7-Point Final Deployment Gate
        val deploymentGate = TailRiskAndGovernanceEngine.evaluateDeploymentGate(
            systemHealth = systemHealth,
            horizonForecasts = horizonResults,
            experiments = experiments,
            quantumRecords = quantumRecords,
            tailRisk = tailRisk
        )

        val allNoTradeReasons = buildList {
            addAll(healthReasons)
            tailRisk.breachReason?.let { add(it) }
            addAll(horizonResults.flatMap { it.noTradeReasons })
        }.distinct()

        val overallDecision = when {
            systemHealth == SystemOperatingHealth.HALTED ||
                tailRisk.limitBreached ||
                deploymentGate.mode == DeploymentMode.NO_TRADE ||
                horizonResults.all { it.actionDecision == QuantumActionDecision.NO_TRADE } -> QuantumActionDecision.NO_TRADE
            horizonResults.any { it.actionDecision == QuantumActionDecision.TRADE } &&
                systemHealth == SystemOperatingHealth.NORMAL -> QuantumActionDecision.TRADE
            else -> QuantumActionDecision.WATCH
        }

        val dataSources = buildList {
            add(ticker?.let { "Luno Spot (${it.exchange})" } ?: "Luno Spot ($UNAVAILABLE)")
            add(orderBook?.let { "Luno OrderBook (${it.stateLabel})" } ?: "OrderBook ($UNAVAILABLE)")
            add("Multi-Horizon OHLCV (${horizonResults.count { it.candleCount > 0 }}/5 tersedia)")
            add(if (news.isEmpty()) "Berita ($UNAVAILABLE)" else "Berita PIT Disanitasi (${newsIntel.items.size})")
        }

        val reportId = "QNT-" + UUID.randomUUID().toString().take(8).uppercase()
        val reproducibilityId = "REP-$reportId-$activeModelVersion"
        val fingerprintInput = "$pair|$nowUtcMs|${currentPrice ?: 0.0}|${primaryCandles.size}|${newsIntel.items.size}|$activeModelVersion|${reconciledAi.deepSeekDirection}|${reconciledAi.geminiDirection}"
        val inputHash = TailRiskAndGovernanceEngine.computeSha256(fingerprintInput)

        return QuantumForecastReport(
            reportId = reportId,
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
            zeroHallucinationAuditNote = "Peraturan Sifar-Halusinasi GEN15 Aktif: Semua harga/indikator yang tiada ditandakan [UNAVAILABLE]; fakta [OBSERVED], tafsiran [INFERRED], dakwaan belum disahkan [UNVERIFIED], dan kawalan mod ${deploymentGate.mode.labelBm} dipatuhi.",
            systemHealth = systemHealth,
            systemHealthReasons = healthReasons,
            dataLineage = lineageRecords,
            tailRisk = tailRisk,
            executionAudit = executionAudit,
            decisionUtility = decisionUtility,
            adversarialAudit = adversarialAudit,
            multipleTesting = multipleTesting,
            deploymentGate = deploymentGate,
            reproducibilityId = reproducibilityId,
            inputHashSha256 = inputHash
        )
    }

    /**
     * Sec 13 #1: If EMA12 > EMA26 and price pulls back while remaining at/above structural support or POC,
     * classify as BULLISH_PULLBACK rather than BEARISH.
     */
    fun classifyQuantitativeBias(
        indicators: IndicatorSnapshot?,
        pocPrice: Double? = null
    ): String? {
        if (indicators == null) return null
        val ema12 = indicators.ema12 ?: return null
        val ema26 = indicators.ema26 ?: return null
        val price = indicators.latestClose
        val supLow = indicators.supportZoneLow ?: 0.0
        return when {
            ema12 > ema26 && price < ema12 && (price >= supLow || (pocPrice != null && price >= pocPrice)) ->
                "BULLISH_PULLBACK"
            ema12 >= ema26 -> "NAIK"
            else -> "TURUN"
        }
    }

    private fun evaluateSingleHorizon(
        horizon: QuantumHorizon,
        ticker: CanonicalTicker?,
        rawCandles: List<OhlcvCandle>,
        orderBook: OrderBookSnapshot?,
        hasCriticalUnverifiedNews: Boolean,
        aiEnsemble: AiEnsembleSummary,
        systemHealth: SystemOperatingHealth,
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

        // Sec 13 #3: Fix R:R = 0.00 bug & deduct Luno Maker 0.70% round-trip fee (0.35% x 2)
        val structuralRewardAndRr = if (distribution != null && currentPrice != null && currentPrice > 0.0) {
            val resTarget = indicators?.resistanceZoneHigh?.takeIf { it > currentPrice } ?: 0.0
            val p90Target = distribution.p90Price.takeIf { it > currentPrice } ?: 0.0
            val structuralTarget = max(resTarget, p90Target)
            val grossUpsidePct = if (structuralTarget > currentPrice) {
                ((structuralTarget - currentPrice) / currentPrice) * 100.0
            } else {
                distribution.mfeEstimatePct
            }
            val netRewardPct = (grossUpsidePct - LUNO_ROUND_TRIP_FEE_PCT).coerceAtLeast(0.0)

            val supStop = indicators?.supportZoneLow?.takeIf { it in (currentPrice * 0.5)..currentPrice } ?: (currentPrice * 0.985)
            val p10Stop = distribution.p10Price.takeIf { it in (currentPrice * 0.5)..currentPrice } ?: supStop
            val structuralStop = min(supStop, p10Stop)
            val structuralRiskPct = ((currentPrice - structuralStop) / currentPrice) * 100.0
            val denomRiskPct = maxOf(structuralRiskPct, distribution.maeEstimatePct, 0.85)
            Pair(netRewardPct, netRewardPct / denomRiskPct)
        } else null

        val netTargetPct = structuralRewardAndRr?.first
        val expectedRr = structuralRewardAndRr?.second

        // Section 10 + GEN15 No-Trade Protection triggers
        val noTradeReasons = mutableListOf<String>()
        if (systemHealth == SystemOperatingHealth.HALTED) {
            noTradeReasons.add("${horizon.code}: Sistem dalam status HALTED (gangguan data kritikal).")
        }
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
        val bullDominant = probabilities.directionalBullishPct >= probabilities.directionalBearishPct
        if (bullDominant && netTargetPct != null && netTargetPct < 1.50) {
            noTradeReasons.add("${horizon.code}: Ruang ganjaran bersih (+${"%.2f".format(netTargetPct)}%) < +1.50% selepas yuran Luno 0.70%.")
        }
        if (expectedRr != null && expectedRr < 1.15) {
            noTradeReasons.add("${horizon.code}: Ganjaran bersih berbanding risiko struktur tidak berbaloi (R:R ${"%.2f".format(expectedRr)}).")
        }
        if (probabilities.calibrationStatus == QuantumCalibrationStatus.UNCALIBRATED_ESTIMATE) {
            noTradeReasons.add("${horizon.code}: Sampel luar sampel belum mencukupi (UNCALIBRATED ESTIMATE).")
        }

        val dominantProb = maxOf(probabilities.directionalBullishPct, probabilities.directionalBearishPct)
        val decision = when {
            noTradeReasons.isNotEmpty() -> QuantumActionDecision.NO_TRADE
            systemHealth == SystemOperatingHealth.NORMAL && dominantProb >= 55.0 && (expectedRr ?: 0.0) >= 1.4 ->
                QuantumActionDecision.TRADE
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
        val bearTarget = distribution?.let { "$quote %,.2f (P25 • Zon Jaring Beli Diskaun)".format(it.p25Price) } ?: UNAVAILABLE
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
        // Sec 13 #8: Malaysia Spot Context (no shorting/margin terminology)
        val bearishScenario = QuantumScenario(
            directionLabel = "Senario Bearish / Kawal Risiko Spot (${horizon.code})",
            triggerCondition = "Penutupan lilin ${horizon.sourceTimeframe.label} di bawah sokongan — aktifkan Paras Jual Kawal Risiko atau tunggu Zon Jaring Beli Diskaun.",
            supportingEvidence = listOfNotNull(
                indicators?.regimeRationale,
                "P(BEARISH) = ${"%.1f".format(probabilities.directionalBearishPct)}%"
            ),
            targetPrice = bearTarget,
            expectedDuration = horizon.labelBm,
            invalidationLevel = resInv,
            changeRisks = listOf("Sapuan kecairan bawah (liquidity sweep) & pemulihan pantas di Zon Jaring Beli Diskaun", "Berita institusi positif mengejut")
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
                ?: if (geminiInvoked) "Semakan mendalam Gemini selesai." else "Gemini (Stage-3): Dipanggil secara wajib apabila konflik atau isu kompleks dikesan.",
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
                disagreementReason = "Model AI ($aiDir) bercanggah dengan arah kuantitatif ($quantBias)."
            )
        }
        return ensemble
    }

    fun normalizeDirection(raw: String?): String? {
        val up = raw?.trim()?.uppercase() ?: return null
        return when {
            up.contains("BULLISH_PULLBACK") || up.contains("NAIK") || up.contains("BULL") || up.contains("UP") -> "BULLISH"
            up.contains("TURUN") || up.contains("BEAR") || up.contains("DOWN") -> "BEARISH"
            up.contains("MENDATAR") || up.contains("NEUT") || up.contains("SIDE") -> "NEUTRAL"
            else -> null
        }
    }
}
