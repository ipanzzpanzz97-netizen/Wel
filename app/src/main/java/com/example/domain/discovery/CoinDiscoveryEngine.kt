package com.example.domain.discovery

import com.example.data.local.PaperSignalEntity
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.CoinClassification
import com.example.data.model.CoinDiscoveryAnalysis
import com.example.data.model.CoinDiscoveryScanSummary
import com.example.data.model.DailyOpportunityReport
import com.example.data.model.DataQualityState
import com.example.data.model.ExcludedPairInfo
import com.example.data.model.GeneratedScannerAlert
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketRegime
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PROBABILITY_NOT_VALIDATED_TEXT
import com.example.data.model.ProbabilityEstimate
import com.example.data.model.PublisherTrustTier
import com.example.data.model.UNAVAILABLE_FIELD_TEXT
import com.example.data.model.UserScanConfig
import com.example.domain.analytics.IndicatorEngine
import com.example.domain.analytics.SetupScoringEngine
import com.example.domain.quality.MarketDataQualityGate
import kotlin.math.abs

data class PairScanBundle(
    val ticker: CanonicalTicker,
    val candles: List<OhlcvCandle>,
    val orderBook: OrderBookSnapshot? = null,
    val higherTfCandles: List<OhlcvCandle> = emptyList(),
    val candleSourceNote: String = ""
)

/**
 * Core Automatic Luno Coin Discovery, Classification, Ranking, Bearish Radar,
 * Daily Report, and Intelligent Alert Engine (GEN9.1 Sections 153-168).
 */
object CoinDiscoveryEngine {

    val SUPPORTED_LUNO_SPOT_PAIRS: Set<String> = setOf(
        "XBTMYR", "ETHMYR", "XRPMYR", "SOLMYR", "LTCMYR", "BCHMYR",
        "ADAMYR", "AVAXMYR", "DOTMYR", "LINKMYR", "UNIMYR", "MATICMYR",
        "POLMYR", "DOGEMYR", "XBTUSDC", "ETHUSDC", "SOLUSDC", "XRPUSDC",
        "XBTUSDT", "ETHUSDT", "ETHXBT", "XRPXBT", "LTCXBT", "BCHXBT"
    )

    private val PAIR_REGEX = Regex("^[A-Z0-9]{5,10}$")

    fun isValidLunoSpotPairFormat(pair: String): Boolean {
        val clean = pair.trim().uppercase()
        if (!PAIR_REGEX.matches(clean)) return false
        val knownQuotes = listOf("MYR", "USDC", "USDT", "XBT", "ETH", "EUR", "GBP", "NGN", "ZAR", "IDR")
        return knownQuotes.any { q -> clean.endsWith(q) && clean.length > q.length }
    }

    fun isSupportedAndActivePair(ticker: CanonicalTicker): Pair<Boolean, String?> {
        val pair = ticker.pair.trim().uppercase()
        if (!isValidLunoSpotPairFormat(pair)) {
            return false to "Format pasangan tidak sah: $pair"
        }
        val activeStatus = ticker.status.uppercase()
        if (activeStatus.contains("DISABLED") || activeStatus.contains("POSTONLY") ||
            (!activeStatus.contains("ACTIVE") && !activeStatus.contains("CACHED"))
        ) {
            return false to "Pasangan tidak aktif / digantung (${ticker.status})"
        }
        if (ticker.lastPrice <= 0.0 || ticker.bidPrice <= 0.0 || ticker.askPrice <= 0.0) {
            return false to "Harga spot tidak sah (<= 0)"
        }
        if (ticker.askPrice < ticker.bidPrice) {
            return false to "Buku pesanan silang / harga bid melebihi ask"
        }
        return true to null
    }

    /**
     * Evaluates an explicitly requested pair that may be unsupported or missing from Luno tickers.
     */
    fun evaluateUnsupportedOrMissingPair(
        requestedPair: String,
        config: UserScanConfig,
        reason: String
    ): CoinDiscoveryAnalysis {
        val cleanPair = requestedPair.trim().uppercase().ifBlank { "UNKNOWN" }
        val baseCoin = cleanPair.removeSuffix("MYR").removeSuffix("USDC").removeSuffix("USDT").ifBlank { cleanPair }
        return CoinDiscoveryAnalysis(
            coin = baseCoin,
            tradingPair = cleanPair,
            dataStatus = DataQualityState.UNAVAILABLE,
            currentPrice = null,
            currentQuoteAsset = "N/A",
            marketTrend = UNAVAILABLE_FIELD_TEXT,
            classification = CoinClassification.INSUFFICIENT_DATA,
            setupScore = null,
            modelConfidenceLabel = "Tiada / Tidak Sah",
            validatedProbability = ProbabilityEstimate(
                eventDescription = "Tiada ramalan untuk pasangan tidak disokong/tiada data",
                horizonHours = config.forecastHorizonHours,
                entryReference = null,
                targetPrice = null,
                stopPrice = null,
                assetPair = cleanPair,
                timeframe = config.preferredTimeframe,
                regime = MarketRegime.MIXED_UNCERTAIN,
                sampleSize = 0,
                outOfSampleWinRate = null,
                brierScore = null,
                logLoss = null,
                calibrationError = null,
                uncertaintyIntervalText = "N/A",
                isValidated = false,
                validationNote = reason,
                displayLabel = PROBABILITY_NOT_VALIDATED_TEXT
            ),
            forecastHorizonHours = config.forecastHorizonHours,
            potentialEntryZone = UNAVAILABLE_FIELD_TEXT,
            targetPrice = UNAVAILABLE_FIELD_TEXT,
            invalidationLevel = UNAVAILABLE_FIELD_TEXT,
            estimatedNetRiskReward = null,
            supportingEvidence = emptyList(),
            opposingEvidence = listOf(reason),
            newsImpact = UNAVAILABLE_FIELD_TEXT,
            mainRisks = listOf(reason, "Pasangan tidak aktif atau tiada data pasaran Luno yang sah."),
            finalReasoning = "DITOLAK / INSUFFICIENT_DATA: $reason",
            btcComparisonNote = UNAVAILABLE_FIELD_TEXT,
            btcRelativeReturnPct = null,
            liquidity24hMyr = 0.0,
            spreadBps = 0.0,
            detectedSignals = emptyList(),
            isBearishRadarCandidate = false,
            bearishRadarReasons = emptyList(),
            rankScore = 0.0,
            rankingReasons = listOf("Ditolak: $reason"),
            regime = MarketRegime.MIXED_UNCERTAIN,
            candleTimestampUtcMs = null,
            dataLimitations = listOf(reason)
        )
    }

    fun scanMarket(
        bundles: List<PairScanBundle>,
        excludedPairsInput: List<ExcludedPairInfo>,
        btcCandles: List<OhlcvCandle>,
        news: List<NewsItem>,
        config: UserScanConfig,
        historicalSignals: List<PaperSignalEntity>,
        nowUtcMs: Long = System.currentTimeMillis(),
        minOosSamples: Int = CalibratedProbabilityEngine.DEFAULT_MIN_OOS_SAMPLES
    ): CoinDiscoveryScanSummary {
        val excluded = excludedPairsInput.toMutableList()
        val btcReturnPct = computeWindowReturnPct(btcCandles, 24)
        val btcIndicators = IndicatorEngine.analyze(btcCandles, config.preferredTimeframe)
        val btcTrendDesc = btcIndicators?.regime?.labelEn ?: "Unavailable"

        val analyzed = mutableListOf<CoinDiscoveryAnalysis>()

        for (bundle in bundles) {
            val (ok, rejectReason) = isSupportedAndActivePair(bundle.ticker)
            if (!ok) {
                excluded.add(ExcludedPairInfo(bundle.ticker.pair, rejectReason ?: "Tidak disokong"))
                continue
            }
            val item = analyzeSingleBundle(
                bundle = bundle,
                btcReturnPct = btcReturnPct,
                btcTrendDesc = btcTrendDesc,
                news = news,
                config = config,
                historicalSignals = historicalSignals,
                nowUtcMs = nowUtcMs,
                minOosSamples = minOosSamples
            )
            analyzed.add(item)
        }

        val ranked = analyzed.sortedByDescending { it.rankScore }
        val bearishRadar = ranked.filter { it.isBearishRadarCandidate }
        val report = buildDailyReport(ranked, bearishRadar, news, excluded, btcTrendDesc, nowUtcMs)

        return CoinDiscoveryScanSummary(
            scannedAtUtcMs = nowUtcMs,
            totalPairsSeen = bundles.size + excludedPairsInput.size,
            eligiblePairsCount = ranked.count { it.classification != CoinClassification.INSUFFICIENT_DATA },
            excludedPairs = excluded,
            btcBenchmarkPair = "XBTMYR",
            analyses = ranked,
            bearishRadar = bearishRadar,
            dailyReport = report,
            newAlertsCount = 0
        )
    }

    private fun analyzeSingleBundle(
        bundle: PairScanBundle,
        btcReturnPct: Double?,
        btcTrendDesc: String,
        news: List<NewsItem>,
        config: UserScanConfig,
        historicalSignals: List<PaperSignalEntity>,
        nowUtcMs: Long,
        minOosSamples: Int
    ): CoinDiscoveryAnalysis {
        val ticker = bundle.ticker
        val pair = ticker.pair.uppercase()
        val coin = ticker.baseAsset.uppercase()
        val (validCandles, audit) = MarketDataQualityGate.validateCandles(
            rawCandles = bundle.candles,
            timeframe = config.preferredTimeframe,
            ticker = ticker,
            nowUtcMs = nowUtcMs
        )
        val indicators = IndicatorEngine.analyze(validCandles, config.preferredTimeframe)
        val htfIndicators = if (bundle.higherTfCandles.isNotEmpty()) {
            IndicatorEngine.analyze(bundle.higherTfCandles, ChartTimeframe.D1)
        } else null

        val higherTfAligned = when {
            indicators == null -> null
            htfIndicators?.ema12 != null && htfIndicators.ema26 != null &&
                indicators.ema12 != null && indicators.ema26 != null ->
                (indicators.ema12 > indicators.ema26) == (htfIndicators.ema12 > htfIndicators.ema26)
            indicators.sma20 != null -> indicators.latestClose > indicators.sma20
            else -> null
        }

        val relevantNews = news.filter { item ->
            !item.injectionFlagged && (
                item.affectedAssets.any { it.equals(coin, true) || (coin == "XBT" && it.equals("BTC", true)) } ||
                    item.affectedAssets.contains("CRYPTO")
                )
        }
        val specificNews = relevantNews.filter { item ->
            item.affectedAssets.any { it.equals(coin, true) || (coin == "XBT" && it.equals("BTC", true)) }
        }

        val liquidityMyr = estimateLiquidityMyr(ticker, bundle.orderBook)
        val effectiveSpreadBps = bundle.orderBook?.spreadBps ?: ticker.spreadBps
        val setupBreakdown = SetupScoringEngine.evaluate(
            indicators = indicators,
            orderBook = bundle.orderBook,
            news = relevantNews,
            higherTimeframeAligned = higherTfAligned,
            dataQuality = audit.overallState
        )

        val coinReturnPct = computeWindowReturnPct(validCandles, 24)
        val btcRelPct = if (coinReturnPct != null && btcReturnPct != null) coinReturnPct - btcReturnPct else null
        val btcCompNote = when {
            btcRelPct == null -> UNAVAILABLE_FIELD_TEXT
            btcRelPct > 1.5 -> "Mengatasi BTC (%+.2f%% berbanding BTC; Regim BTC: %s)".format(btcRelPct, btcTrendDesc)
            btcRelPct < -1.5 -> "Ketinggalan di belakang BTC (%+.2f%% berbanding BTC; Regim BTC: %s)".format(btcRelPct, btcTrendDesc)
            else -> "Seiring BTC (%+.2f%% berbanding BTC; Regim BTC: %s)".format(btcRelPct, btcTrendDesc)
        }

        val dataLimitations = mutableListOf<String>()
        dataLimitations.addAll(audit.notes)
        if (news.isEmpty()) dataLimitations.add("Sumber berita tidak tersedia / kosong.")
        if (bundle.orderBook == null) dataLimitations.add("Kedalaman buku pesanan penuh tidak tersedia.")
        if (validCandles.size < 35) dataLimitations.add("Bilangan lilin terlalu sedikit (${validCandles.size} lilin).")

        // Section 165: Failure & Fallback Protocol
        val isDataBroken = audit.overallState in setOf(
            DataQualityState.INVALID,
            DataQualityState.UNAVAILABLE,
            DataQualityState.STALE
        ) || indicators == null || validCandles.size < 35

        if (isDataBroken) {
            val staleReason = when (audit.overallState) {
                DataQualityState.STALE -> "Data ticker atau lilin sudah lapuk (STALE)."
                DataQualityState.INVALID -> "Data lilin mengandungi ralat OHLCV (INVALID)."
                else -> "Data lilin atau harga langsung tidak mencukupi."
            }
            return CoinDiscoveryAnalysis(
                coin = coin,
                tradingPair = pair,
                dataStatus = audit.overallState,
                currentPrice = ticker.lastPrice.takeIf { it > 0.0 },
                currentQuoteAsset = ticker.quoteAsset,
                marketTrend = indicators?.regime?.labelBm ?: UNAVAILABLE_FIELD_TEXT,
                classification = CoinClassification.INSUFFICIENT_DATA,
                setupScore = setupBreakdown.totalScore.takeIf { indicators != null },
                modelConfidenceLabel = "Rendah (Data Tidak Segar/Tidak Lengkap)",
                validatedProbability = ProbabilityEstimate(
                    eventDescription = "Tiada ramalan kerana data tidak sah/lapuk",
                    horizonHours = config.forecastHorizonHours,
                    entryReference = ticker.lastPrice,
                    targetPrice = null,
                    stopPrice = null,
                    assetPair = pair,
                    timeframe = config.preferredTimeframe,
                    regime = indicators?.regime ?: MarketRegime.MIXED_UNCERTAIN,
                    sampleSize = 0,
                    outOfSampleWinRate = null,
                    brierScore = null,
                    logLoss = null,
                    calibrationError = null,
                    uncertaintyIntervalText = "N/A",
                    isValidated = false,
                    validationNote = staleReason,
                    displayLabel = PROBABILITY_NOT_VALIDATED_TEXT
                ),
                forecastHorizonHours = config.forecastHorizonHours,
                potentialEntryZone = UNAVAILABLE_FIELD_TEXT,
                targetPrice = UNAVAILABLE_FIELD_TEXT,
                invalidationLevel = UNAVAILABLE_FIELD_TEXT,
                estimatedNetRiskReward = null,
                supportingEvidence = emptyList(),
                opposingEvidence = listOf(staleReason),
                newsImpact = summarizeNewsImpact(specificNews, relevantNews, news.isEmpty()),
                mainRisks = listOf(staleReason) + dataLimitations,
                finalReasoning = "DIHENTIKAN (INSUFFICIENT_DATA): $staleReason Tiada kesimpulan arah boleh dibuat.",
                btcComparisonNote = btcCompNote,
                btcRelativeReturnPct = btcRelPct,
                liquidity24hMyr = liquidityMyr,
                spreadBps = effectiveSpreadBps,
                detectedSignals = emptyList(),
                isBearishRadarCandidate = false,
                bearishRadarReasons = emptyList(),
                rankScore = 5.0,
                rankingReasons = listOf("Diturunkan: $staleReason"),
                regime = indicators?.regime ?: MarketRegime.MIXED_UNCERTAIN,
                candleTimestampUtcMs = indicators?.latestClosedTimestampUtcMs,
                dataLimitations = dataLimitations
            )
        }

        // At this point indicators != null and candles >= 35
        val atr = indicators!!.atr14 ?: (ticker.lastPrice * 0.015)
        val atrPct = (atr / ticker.lastPrice) * 100.0

        val detectedSignals = detectTechnicalSignals(validCandles, indicators)
        val (bearishRadarFlag, bearishReasons) = detectBearishRadar(validCandles, indicators, detectedSignals, specificNews)
        val (positiveNewsHits, negativeNewsHits) = classifyNewsSentiment(specificNews.ifEmpty { relevantNews })

        val directionalBias = determineDirectionBias(indicators, detectedSignals, bearishRadarFlag)
        val isBearishSetup = directionalBias == "BEARISH"

        // Derive realistic entry, target, and invalidation prices in ticker quote currency
        val entryRef = ticker.lastPrice
        val (targetVal, invalidVal) = if (isBearishSetup) {
            val supTarget = indicators.supportZoneLow?.takeIf { it < entryRef * 0.985 && entryRef - it < atr * 5.0 }
                ?: (entryRef - atr * 2.6)
            val resStop = indicators.resistanceZoneHigh?.takeIf { it > entryRef * 1.005 && it - entryRef < atr * 2.5 }
                ?: (entryRef + atr * 1.35)
            supTarget.coerceAtLeast(entryRef * 0.5) to resStop
        } else {
            val resTarget = indicators.resistanceZoneHigh?.takeIf { it > entryRef * 1.015 && it - entryRef < atr * 5.0 }
                ?: (entryRef + atr * 2.6)
            val supStop = indicators.supportZoneLow?.takeIf { it < entryRef * 0.995 && entryRef - it < atr * 2.5 }
                ?: (entryRef - atr * 1.35)
            resTarget to supStop.coerceAtLeast(entryRef * 0.5)
        }

        val rrValidation = RiskRewardValidator.validate(
            entryPrice = entryRef,
            targetPrice = targetVal,
            invalidationPrice = invalidVal,
            spreadBps = effectiveSpreadBps,
            estimatedLiquidityMyr = liquidityMyr,
            atrPct = atrPct,
            config = config
        )

        val probabilityEstimate = CalibratedProbabilityEngine.estimateCalibratedProbability(
            pair = pair,
            timeframe = config.preferredTimeframe,
            regime = indicators.regime,
            direction = directionalBias,
            candles = validCandles,
            entryReference = entryRef,
            targetPrice = targetVal,
            stopPrice = invalidVal,
            horizonHours = config.forecastHorizonHours,
            dataQuality = audit.overallState,
            historicalSignals = historicalSignals,
            minOutOfSampleCount = minOosSamples
        )

        val supporting = mutableListOf<String>()
        val opposing = mutableListOf<String>()

        supporting.add("Struktur ${config.preferredTimeframe.label}: ${indicators.structureSummary}")
        if (higherTfAligned == true) {
            supporting.add("Selari dengan trend rangka masa harian (D1)")
        } else if (higherTfAligned == false) {
            opposing.add("Konflik dengan arah rangka masa lebih tinggi")
        }
        if (detectedSignals.isNotEmpty()) {
            supporting.addAll(detectedSignals.take(3))
        }
        if (btcRelPct != null) {
            if ((!isBearishSetup && btcRelPct > 1.0) || (isBearishSetup && btcRelPct < -1.0)) {
                supporting.add(btcCompNote)
            } else if ((!isBearishSetup && btcRelPct < -2.5) || (isBearishSetup && btcRelPct > 2.5)) {
                opposing.add("Kekuatan relatif berlawanan dengan BTC (%+.2f%%)".format(btcRelPct))
            }
        }
        if (positiveNewsHits.isNotEmpty()) {
            supporting.add("Berita positif disahkan: ${positiveNewsHits.first()}")
        }
        if (negativeNewsHits.isNotEmpty()) {
            if (isBearishSetup) supporting.add("Berita negatif disahkan: ${negativeNewsHits.first()}")
            else opposing.add("Risiko berita negatif: ${negativeNewsHits.first()}")
        }
        if (!rrValidation.passed && rrValidation.rejectionReason != null) {
            opposing.add("R:R Ditolak: ${rrValidation.rejectionReason}")
        }
        if (audit.overallState == DataQualityState.DEGRADED) {
            opposing.add("Kualiti data separa (DEGRADED) — semak nota mata wang/selang masa")
        }

        // Strict deterministic Classification (Sec 154)
        val isWatchlisted = pair in config.watchlistPairs
        val jumpWarning = audit.notes.any { it.contains("Lompatan harga luar biasa") }
        val classification = classifyCoin(
            setupScore = setupBreakdown.totalScore,
            indicators = indicators,
            rrValidation = rrValidation,
            directionalBias = directionalBias,
            bearishRadarFlag = bearishRadarFlag,
            higherTfAligned = higherTfAligned,
            isWatchlisted = isWatchlisted,
            liquidityOk = liquidityMyr >= config.minLiquidityMyr,
            spreadOk = effectiveSpreadBps <= config.maxAcceptableSpreadBps * config.riskTolerance.maxSpreadMultiplier,
            jumpWarning = jumpWarning,
            negativeNewsCount = negativeNewsHits.size,
            positiveNewsCount = positiveNewsHits.size
        )

        val modelConfidenceLabel = when {
            audit.overallState == DataQualityState.DEGRADED || setupBreakdown.isIncomplete -> "Rendah / Bersyarat"
            setupBreakdown.totalScore >= 72.0 && higherTfAligned == true -> "Sederhana-Tinggi (Bukan Probabiliti)"
            setupBreakdown.totalScore >= 58.0 -> "Sederhana (Bukan Probabiliti)"
            else -> "Rendah (Bukan Probabiliti)"
        }

        // Opportunity Ranking Engine (Sec 157)
        val (rankScore, rankingReasons) = computeOpportunityRank(
            setupScore = setupBreakdown.totalScore,
            higherTfAligned = higherTfAligned,
            liquidityMyr = liquidityMyr,
            minLiquidityMyr = config.minLiquidityMyr,
            spreadBps = effectiveSpreadBps,
            rrValidation = rrValidation,
            probability = probabilityEstimate,
            dataQuality = audit.overallState,
            newsCount = specificNews.size,
            classification = classification
        )

        val mainRisks = mutableListOf<String>()
        if (effectiveSpreadBps > 35.0) mainRisks.add("Spread bida-tanya agak lebar (%.1f bps)".format(effectiveSpreadBps))
        if (liquidityMyr < config.minLiquidityMyr * 1.5) mainRisks.add("Kecairan Luno terhad (~MYR %.0f / 24j)".format(liquidityMyr))
        if (atrPct > 3.5) mainRisks.add("Volatiliti tinggi (ATR %.2f%% setiap lilin)".format(atrPct))
        if (!probabilityEstimate.isValidated) mainRisks.add("Probabiliti belum disahkan secara empirikal ($PROBABILITY_NOT_VALIDATED_TEXT)")
        if (mainRisks.isEmpty()) mainRisks.add("Risiko pasaran kripto am & gelinciran pelaksanaan")

        val entryZoneStr = "${ticker.quoteAsset} %,.2f – %,.2f".format(rrValidation.entryLow, rrValidation.entryHigh)
        val targetStr = "${ticker.quoteAsset} %,.2f (%+.2f%% kasar)".format(
            targetVal,
            ((targetVal - entryRef) / entryRef) * 100.0
        )
        val invalidStr = "${ticker.quoteAsset} %,.2f (%+.2f%% risiko)".format(
            invalidVal,
            ((invalidVal - entryRef) / entryRef) * 100.0
        )

        val finalReasoning = buildFinalReasoning(
            pair = pair,
            classification = classification,
            setupScore = setupBreakdown.totalScore,
            rrValidation = rrValidation,
            probabilityEstimate = probabilityEstimate,
            regime = indicators.regime
        )

        return CoinDiscoveryAnalysis(
            coin = coin,
            tradingPair = pair,
            dataStatus = audit.overallState,
            currentPrice = ticker.lastPrice,
            currentQuoteAsset = ticker.quoteAsset,
            marketTrend = "${indicators.regime.labelBm} • ${indicators.structureSummary}",
            classification = classification,
            setupScore = setupBreakdown.totalScore,
            modelConfidenceLabel = modelConfidenceLabel,
            validatedProbability = probabilityEstimate,
            forecastHorizonHours = config.forecastHorizonHours,
            potentialEntryZone = entryZoneStr,
            targetPrice = targetStr,
            invalidationLevel = invalidStr,
            estimatedNetRiskReward = rrValidation,
            supportingEvidence = supporting,
            opposingEvidence = opposing.ifEmpty { listOf("Tiada percanggahan besar dikesan pada snapshot semasa") },
            newsImpact = summarizeNewsImpact(specificNews, relevantNews, news.isEmpty()),
            mainRisks = mainRisks,
            finalReasoning = finalReasoning,
            btcComparisonNote = btcCompNote,
            btcRelativeReturnPct = btcRelPct,
            liquidity24hMyr = liquidityMyr,
            spreadBps = effectiveSpreadBps,
            detectedSignals = detectedSignals,
            isBearishRadarCandidate = bearishRadarFlag,
            bearishRadarReasons = bearishReasons,
            rankScore = rankScore,
            rankingReasons = rankingReasons,
            regime = indicators.regime,
            candleTimestampUtcMs = indicators.latestClosedTimestampUtcMs,
            dataLimitations = dataLimitations
        )
    }

    private fun estimateLiquidityMyr(ticker: CanonicalTicker, orderBook: OrderBookSnapshot?): Double {
        val volValue = ticker.volume24hBase * ticker.lastPrice
        val bookValue = orderBook?.let { ob ->
            ob.bids.take(5).sumOf { it.price * it.volume } + ob.asks.take(5).sumOf { it.price * it.volume }
        } ?: 0.0
        val quoteScale = if (ticker.quoteAsset == "USDC" || ticker.quoteAsset == "USDT") 4.4 else 1.0
        return maxOf(volValue * quoteScale, bookValue * quoteScale * 5.0)
    }

    private fun computeWindowReturnPct(candles: List<OhlcvCandle>, lookback: Int): Double? {
        val closed = candles.filter { it.isClosed }
        if (closed.size < 4) return null
        val slice = closed.takeLast(minOf(lookback, closed.size))
        val first = slice.first().close
        val last = slice.last().close
        return if (first > 0.0) ((last - first) / first) * 100.0 else null
    }

    private fun detectTechnicalSignals(
        candles: List<OhlcvCandle>,
        indicators: IndicatorSnapshot
    ): List<String> {
        val signals = mutableListOf<String>()
        val latest = candles.last()
        val prev = candles[candles.size - 2]
        val avgVol = candles.takeLast(20).map { it.volume }.average().coerceAtLeast(1e-9)

        val resLow = indicators.resistanceZoneLow
        val resHigh = indicators.resistanceZoneHigh
        val supLow = indicators.supportZoneLow
        val supHigh = indicators.supportZoneHigh

        if (resLow != null && latest.close > resLow && prev.close <= resLow) {
            signals.add("Penembusan rintangan (Breakout) pada lilin tertutup")
        } else if (resLow != null && prev.high > resLow && latest.close < resLow) {
            signals.add("Penembusan gagal / penolakan di rintangan (Failed Breakout)")
        }

        if (supHigh != null && latest.close < supHigh && prev.close >= supHigh) {
            signals.add("Pecahan sokongan (Breakdown) disahkan pada penutupan")
        } else if (supHigh != null && latest.low <= supHigh && latest.close > supHigh) {
            signals.add("Ujian semula zon sokongan (Support Retest)")
        }

        if (latest.volume > avgVol * 1.85) {
            if (latest.close < latest.open) {
                signals.add("Volum jualan luar biasa (%.1fx purata 20 lilin)".format(latest.volume / avgVol))
            } else {
                signals.add("Volum belian meningkat (%.1fx purata 20 lilin)".format(latest.volume / avgVol))
            }
        }

        // Negative momentum divergence: recent price high higher than prior segment while RSI drops or weak
        if (candles.size >= 24 && indicators.rsi14 != null) {
            val firstHalf = candles.dropLast(10).takeLast(14)
            val secondHalf = candles.takeLast(10)
            val h1 = firstHalf.maxOf { it.high }
            val h2 = secondHalf.maxOf { it.high }
            val rsi1 = IndicatorEngine.rsi14(candles.dropLast(10).map { it.close })
            val rsi2 = indicators.rsi14
            if (h2 > h1 && rsi1 != null && rsi2 < rsi1 - 5.0) {
                signals.add("Capahan momentum negatif (Bearish RSI Divergence)")
            }
        }

        if (indicators.ema12 != null && indicators.ema26 != null) {
            if (indicators.ema12 > indicators.ema26 && latest.close > indicators.ema12) {
                signals.add("EMA12 di atas EMA26 (aliran menaik jangka pendek)")
            } else if (indicators.ema12 < indicators.ema26 && latest.close < indicators.ema12) {
                signals.add("EMA12 di bawah EMA26 (tekanan menurun jangka pendek)")
            }
        }
        return signals
    }

    private fun detectBearishRadar(
        candles: List<OhlcvCandle>,
        indicators: IndicatorSnapshot,
        detectedSignals: List<String>,
        specificNews: List<NewsItem>
    ): Pair<Boolean, List<String>> {
        val reasons = mutableListOf<String>()
        if (indicators.regime == MarketRegime.TRENDING_DOWN || indicators.structureSummary.contains("Lower Highs")) {
            reasons.add("Struktur pasaran melemah (${indicators.structureSummary})")
        }
        detectedSignals.filter {
            it.contains("Failed Breakout", true) ||
                it.contains("Breakdown", true) ||
                it.contains("Volum jualan luar biasa", true) ||
                it.contains("Capahan momentum negatif", true)
        }.forEach { reasons.add(it) }

        val resLow = indicators.resistanceZoneLow
        if (resLow != null && candles.last().high >= resLow && candles.last().close < resLow * 0.992) {
            reasons.add("Penolakan jelas di zon rintangan utama")
        }

        val (_, negNews) = classifyNewsSentiment(specificNews)
        if (negNews.isNotEmpty()) {
            reasons.add("Berita negatif disahkan: ${negNews.first()}")
        }

        // Guard Sec 158: Do NOT blindly label every small dip as bearish radar unless >=2 bearish signals or confirmed breakdown/failed breakout
        val isBearishCandidate = reasons.size >= 2 ||
            reasons.any { it.contains("Breakdown", true) || it.contains("Failed Breakout", true) }
        return isBearishCandidate to reasons
    }

    private fun determineDirectionBias(
        indicators: IndicatorSnapshot,
        detectedSignals: List<String>,
        bearishRadarFlag: Boolean
    ): String {
        val bullSignals = (if (indicators.ema12 != null && indicators.ema26 != null && indicators.ema12 > indicators.ema26) 1 else 0) +
            (if (indicators.regime == MarketRegime.TRENDING_UP) 1 else 0) +
            detectedSignals.count { it.contains("Breakout", true) && !it.contains("Failed", true) || it.contains("Support Retest", true) }
        val bearSignals = (if (indicators.ema12 != null && indicators.ema26 != null && indicators.ema12 < indicators.ema26) 1 else 0) +
            (if (indicators.regime == MarketRegime.TRENDING_DOWN) 1 else 0) +
            (if (bearishRadarFlag) 1 else 0)

        return if (bearSignals > bullSignals) "BEARISH" else "BULLISH"
    }

    private fun classifyCoin(
        setupScore: Double,
        indicators: IndicatorSnapshot,
        rrValidation: com.example.data.model.RiskRewardValidation,
        directionalBias: String,
        bearishRadarFlag: Boolean,
        higherTfAligned: Boolean?,
        isWatchlisted: Boolean,
        liquidityOk: Boolean,
        spreadOk: Boolean,
        jumpWarning: Boolean,
        negativeNewsCount: Int,
        positiveNewsCount: Int
    ): CoinClassification {
        if (!liquidityOk || !spreadOk || jumpWarning) {
            return CoinClassification.AVOID
        }
        if (indicators.regime == MarketRegime.LOW_LIQUIDITY) {
            return CoinClassification.AVOID
        }

        val bullTrendClean = directionalBias == "BULLISH" &&
            indicators.ema12 != null && indicators.ema26 != null && indicators.ema12 > indicators.ema26 &&
            indicators.regime != MarketRegime.TRENDING_DOWN &&
            negativeNewsCount == 0

        if (bullTrendClean && rrValidation.passed && setupScore >= 62.0 && higherTfAligned != false) {
            return CoinClassification.BUY_CANDIDATE
        }

        val bearRiskClean = directionalBias == "BEARISH" &&
            bearishRadarFlag &&
            indicators.ema12 != null && indicators.ema26 != null && indicators.ema12 < indicators.ema26 &&
            rrValidation.passed && setupScore >= 60.0 && positiveNewsCount == 0

        if (bearRiskClean) {
            return CoinClassification.SELL_REDUCE_CANDIDATE
        }

        if (indicators.regime == MarketRegime.HIGH_VOLATILITY_TRANSITION && !rrValidation.passed) {
            return CoinClassification.AVOID
        }

        if (setupScore >= 54.0 || (higherTfAligned == true && rrValidation.netRewardToRiskRatio >= 1.1)) {
            return if (isWatchlisted) CoinClassification.WATCHLIST else CoinClassification.WAIT
        }

        if (isWatchlisted) {
            return CoinClassification.WATCHLIST
        }

        return CoinClassification.NO_TRADE
    }

    private fun computeOpportunityRank(
        setupScore: Double,
        higherTfAligned: Boolean?,
        liquidityMyr: Double,
        minLiquidityMyr: Double,
        spreadBps: Double,
        rrValidation: com.example.data.model.RiskRewardValidation,
        probability: ProbabilityEstimate,
        dataQuality: DataQualityState,
        newsCount: Int,
        classification: CoinClassification
    ): Pair<Double, List<String>> {
        val reasons = mutableListOf<String>()
        var score = setupScore * 0.45

        if (higherTfAligned == true) {
            score += 12.0
            reasons.add("Trend selari (+12)")
        }
        val liqRatio = (liquidityMyr / minLiquidityMyr.coerceAtLeast(1.0)).coerceIn(0.0, 5.0)
        val liqPts = liqRatio * 2.5
        score += liqPts
        reasons.add("Kecairan (+%.1f)".format(liqPts))

        if (spreadBps <= 20.0) {
            score += 8.0
            reasons.add("Spread ketat %.1f bps (+8)".format(spreadBps))
        }
        if (rrValidation.passed) {
            val rrPts = (rrValidation.netRewardToRiskRatio * 6.0).coerceAtMost(18.0)
            score += rrPts
            reasons.add("R:R Bersih %.2f:1 (+%.1f)".format(rrValidation.netRewardToRiskRatio, rrPts))
        } else {
            score -= 10.0
            reasons.add("R:R gagal penapis (-10)")
        }
        if (probability.isValidated) {
            score += 8.0
            reasons.add("Probabiliti luar sampel disahkan (+8)")
        }
        if (dataQuality == DataQualityState.PASS) {
            score += 5.0
            reasons.add("Data segar LIVE/PASS (+5)")
        }
        if (newsCount > 0) {
            score += 3.0
            reasons.add("Berita aset tersedia (+3)")
        }
        if (classification == CoinClassification.AVOID || classification == CoinClassification.NO_TRADE) {
            score *= 0.65
        }
        return score.coerceIn(0.0, 100.0) to reasons
    }

    private fun classifyNewsSentiment(news: List<NewsItem>): Pair<List<String>, List<String>> {
        val posWords = listOf("etf", "approval", "inflow", "upgrade", "partnership", "adoption", "rally", "surge", "institutional", "license")
        val negWords = listOf("hack", "exploit", "sec", "lawsuit", "ban", "outflow", "insolvency", "delist", "crackdown", "breach", "suspend")
        val pos = mutableListOf<String>()
        val neg = mutableListOf<String>()
        for (item in news.filter { !it.injectionFlagged && it.trustTier != PublisherTrustTier.UNVERIFIED_LEAD }) {
            val text = "${item.headline} ${item.summary}".lowercase()
            val hasPos = posWords.any { text.contains(it) }
            val hasNeg = negWords.any { text.contains(it) }
            if (hasPos && !hasNeg) pos.add("${item.publisher}: ${item.headline}")
            if (hasNeg && !hasPos) neg.add("${item.publisher}: ${item.headline}")
        }
        return pos to neg
    }

    private fun summarizeNewsImpact(
        specificNews: List<NewsItem>,
        relevantNews: List<NewsItem>,
        feedUnavailable: Boolean
    ): String {
        if (feedUnavailable) return UNAVAILABLE_FIELD_TEXT
        val chosen = specificNews.ifEmpty { relevantNews }
        if (chosen.isEmpty()) return "Tiada berita khusus aset disahkan dalam suapan semasa."
        val (pos, neg) = classifyNewsSentiment(chosen)
        return when {
            pos.isNotEmpty() && neg.isNotEmpty() -> "Bercampur (${pos.size} positif, ${neg.size} negatif): ${pos.first()} | ${neg.first()}"
            pos.isNotEmpty() -> "Positif disahkan: ${pos.first()}"
            neg.isNotEmpty() -> "Negatif disahkan: ${neg.first()}"
            else -> "Neutral (${chosen.size} artikel media disahkan untuk pemantauan)"
        }
    }

    private fun buildFinalReasoning(
        pair: String,
        classification: CoinClassification,
        setupScore: Double,
        rrValidation: com.example.data.model.RiskRewardValidation,
        probabilityEstimate: ProbabilityEstimate,
        regime: MarketRegime
    ): String {
        val rrTxt = if (rrValidation.passed) {
            "R:R bersih %.2f:1 lulus selepas yuran & spread".format(rrValidation.netRewardToRiskRatio)
        } else {
            "R:R ditolak (${rrValidation.rejectionReason})"
        }
        return "${classification.labelEn} untuk $pair (${regime.labelEn}). Skor kualiti setup %.1f/100; $rrTxt; probabiliti: ${probabilityEstimate.displayLabel}. Penyelidikan sahaja, bukan nasihat kewangan.".format(setupScore)
    }

    private fun buildDailyReport(
        ranked: List<CoinDiscoveryAnalysis>,
        bearishRadar: List<CoinDiscoveryAnalysis>,
        news: List<NewsItem>,
        excluded: List<ExcludedPairInfo>,
        btcTrendDesc: String,
        nowUtcMs: Long
    ): DailyOpportunityReport {
        val bullish = ranked.filter { it.classification == CoinClassification.BUY_CANDIDATE }.take(5)
        val bearish = ranked.filter { it.classification == CoinClassification.SELL_REDUCE_CANDIDATE || it.isBearishRadarCandidate }.take(5)
        val watch = ranked.filter { it.classification == CoinClassification.WATCHLIST || it.classification == CoinClassification.WAIT }.take(6)
        val avoid = ranked.filter { it.classification == CoinClassification.AVOID }.take(6)

        val (posNews, negNews) = classifyNewsSentiment(news)
        val overallAction = if (bullish.isEmpty() && ranked.none { it.classification == CoinClassification.SELL_REDUCE_CANDIDATE }) {
            "NO-TRADE"
        } else {
            "SELECTIVE RESEARCH ONLY"
        }

        val marketCond = if (ranked.isEmpty()) {
            "Tiada pasangan Luno yang layak melepasi pintu kualiti data ($overallAction)."
        } else {
            "${ranked.size} pasangan Luno diimbas • BTC Regim: $btcTrendDesc • Calon Beli: ${bullish.size}, Radar Bearish: ${bearish.size}, Pantau/Tunggu: ${watch.size}, Elak: ${avoid.size}."
        }

        val limitations = buildList {
            if (excluded.isNotEmpty()) add("${excluded.size} pasangan dikecualikan daripada imbasan (tidak aktif/format/data tidak sah).")
            if (news.isEmpty()) add("Suapan berita tidak tersedia — impak berita ditandakan $UNAVAILABLE_FIELD_TEXT.")
            if (ranked.any { !it.validatedProbability.isValidated }) {
                add("Pasangan tanpa sampel luar sampel mencukupi memaparkan $PROBABILITY_NOT_VALIDATED_TEXT.")
            }
            add("Penyelidikan & simulasi kertas sahaja — tiada pelaksanaan dagangan automatik.")
        }

        return DailyOpportunityReport(
            generatedAtUtcMs = nowUtcMs,
            overallActionLabel = overallAction,
            bestBullishOpportunities = bullish,
            bestBearishRiskCandidates = bearish,
            watchlistCoins = watch,
            avoidCoins = avoid,
            overallMarketCondition = marketCond,
            verifiedPositiveNews = posNews.take(5).ifEmpty { listOf("Tiada berita positif kritikal disahkan") },
            verifiedNegativeNews = negNews.take(5).ifEmpty { listOf("Tiada berita negatif kritikal disahkan") },
            dataQualityAndLimitations = limitations
        )
    }

    /**
     * Generates deduplicated Intelligent Alerts (GEN9.1 Sec 161).
     * Produces deterministic `dedupKey` per condition bucket so unchanged market states do not repeat alerts.
     */
    fun generateAlerts(
        analyses: List<CoinDiscoveryAnalysis>,
        nowUtcMs: Long = System.currentTimeMillis()
    ): List<GeneratedScannerAlert> {
        val alerts = mutableListOf<GeneratedScannerAlert>()
        // Day bucket + rounded price/regime bucket ensures alert only repeats if material state changes
        val dayBucket = nowUtcMs / 86_400_000L

        for (item in analyses) {
            if (item.classification == CoinClassification.INSUFFICIENT_DATA) continue
            val pair = item.tradingPair

            item.detectedSignals.forEach { sig ->
                when {
                    sig.contains("Penembusan rintangan", true) -> alerts.add(
                        GeneratedScannerAlert(
                            dedupKey = "$pair:BREAKOUT:$dayBucket:${item.candleTimestampUtcMs ?: 0L}",
                            pair = pair,
                            alertType = "BREAKOUT_CONFIRMED",
                            severity = "INFO",
                            title = "$pair: Penembusan Rintangan",
                            message = "$sig pada ${item.currentQuoteAsset} ${"%,.2f".format(item.currentPrice ?: 0.0)}",
                            createdAtUtcMs = nowUtcMs
                        )
                    )
                    sig.contains("Pecahan sokongan", true) || sig.contains("Failed Breakout", true) -> alerts.add(
                        GeneratedScannerAlert(
                            dedupKey = "$pair:BREAKDOWN:$dayBucket:${item.candleTimestampUtcMs ?: 0L}",
                            pair = pair,
                            alertType = "BREAKDOWN_CONFIRMED",
                            severity = "CRITICAL",
                            title = "$pair: Amaran Pecahan / Gagal",
                            message = "$sig — Semak paras batal ${item.invalidationLevel}",
                            createdAtUtcMs = nowUtcMs
                        )
                    )
                    sig.contains("Volum", true) -> alerts.add(
                        GeneratedScannerAlert(
                            dedupKey = "$pair:VOLUME:$dayBucket:${item.candleTimestampUtcMs ?: 0L}",
                            pair = pair,
                            alertType = "ABNORMAL_VOLUME",
                            severity = "WARNING",
                            title = "$pair: Lonjakan Volum",
                            message = sig,
                            createdAtUtcMs = nowUtcMs
                        )
                    )
                    sig.contains("Ujian semula zon sokongan", true) -> alerts.add(
                        GeneratedScannerAlert(
                            dedupKey = "$pair:SR_APPROACH:$dayBucket:${item.candleTimestampUtcMs ?: 0L}",
                            pair = pair,
                            alertType = "SR_APPROACH",
                            severity = "INFO",
                            title = "$pair: Mendekati Zon Sokongan",
                            message = sig,
                            createdAtUtcMs = nowUtcMs
                        )
                    )
                }
            }

            if (item.classification == CoinClassification.AVOID && item.spreadBps > 60.0) {
                alerts.add(
                    GeneratedScannerAlert(
                        dedupKey = "$pair:RISK_DETERIORATION:$dayBucket",
                        pair = pair,
                        alertType = "RISK_DETERIORATION",
                        severity = "WARNING",
                        title = "$pair: Risiko Pelaksanaan Meningkat",
                        message = "Spread %.1f bps atau kecairan merosot (${item.mainRisks.firstOrNull().orEmpty()})".format(item.spreadBps),
                        createdAtUtcMs = nowUtcMs
                    )
                )
            }

            if (item.newsImpact.startsWith("Negatif disahkan") || item.newsImpact.startsWith("Positif disahkan")) {
                alerts.add(
                    GeneratedScannerAlert(
                        dedupKey = "$pair:NEWS:$dayBucket:${item.newsImpact.take(36).hashCode()}",
                        pair = pair,
                        alertType = "NEWS_CATALYST",
                        severity = if (item.newsImpact.startsWith("Negatif")) "WARNING" else "INFO",
                        title = "$pair: Berita Penting Disahkan",
                        message = item.newsImpact,
                        createdAtUtcMs = nowUtcMs
                    )
                )
            }
        }
        return alerts
    }
}
