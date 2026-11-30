package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.PaperSignalEntity
import com.example.data.local.ScannerAlertEntity
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.CoinClassification
import com.example.data.model.DataQualityState
import com.example.data.model.MarketRegime
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookEntry
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PROBABILITY_NOT_VALIDATED_TEXT
import com.example.data.model.ScanFrequency
import com.example.data.model.ScanRiskTolerance
import com.example.data.model.UNAVAILABLE_FIELD_TEXT
import com.example.data.model.UserScanConfig
import com.example.domain.discovery.CalibratedProbabilityEngine
import com.example.domain.discovery.CoinDiscoveryEngine
import com.example.domain.discovery.PairScanBundle
import com.example.domain.discovery.PerformanceAnalyticsEngine
import com.example.domain.discovery.RiskRewardValidator
import com.example.security.SecureKeyStoreManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * Scanner Acceptance Tests (GEN9.1 Section 166).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScannerAcceptanceTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun makeTicker(
        pair: String,
        price: Double = 100.0,
        bid: Double = 99.9,
        ask: Double = 100.1,
        volBase: Double = 1000.0,
        status: String = "ACTIVE",
        eventTs: Long = System.currentTimeMillis()
    ): CanonicalTicker {
        val quote = if (pair.endsWith("USDC")) "USDC" else "MYR"
        val base = pair.removeSuffix(quote)
        val mid = (bid + ask) / 2.0
        return CanonicalTicker(
            pair = pair,
            baseAsset = base,
            quoteAsset = quote,
            exchange = "Luno",
            lastPrice = price,
            bidPrice = bid,
            askPrice = ask,
            volume24hBase = volBase,
            spreadBps = ((ask - bid) / mid) * 10_000.0,
            eventTimestampUtcMs = eventTs,
            receivedTimestampUtcMs = System.currentTimeMillis(),
            status = status,
            qualityState = if (System.currentTimeMillis() - eventTs > 900_000L) DataQualityState.STALE else DataQualityState.PASS
        )
    }

    private fun makeCandles(
        count: Int,
        nowMs: Long = System.currentTimeMillis(),
        stepMs: Long = 3_600_000L,
        startPrice: Double = 100.0,
        driftPerCandle: Double = 0.25,
        oscillation: Double = 0.35
    ): List<OhlcvCandle> {
        val baseTs = nowMs - count * stepMs
        var price = startPrice
        return (0 until count).map { i ->
            val delta = driftPerCandle + (if (i % 3 == 0) -oscillation else oscillation * 0.5)
            val open = price
            val close = (open + delta).coerceAtLeast(1.0)
            val high = maxOf(open, close) + 0.6
            val low = (minOf(open, close) - 0.5).coerceAtLeast(0.5)
            price = close
            OhlcvCandle(
                openTimeUtcMs = baseTs + i * stepMs,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 500.0 + (i % 7) * 50.0,
                isClosed = true,
                source = "Test",
                quoteCurrency = "MYR"
            )
        }
    }

    @Test
    fun unsupportedCoinRejection_returnsInsufficientDataAndUnavailableFields() {
        val config = UserScanConfig()
        val res = CoinDiscoveryEngine.evaluateUnsupportedOrMissingPair(
            requestedPair = "PEPEINR",
            config = config,
            reason = "Pasangan PEPEINR tidak disokong di Luno."
        )
        assertEquals(CoinClassification.INSUFFICIENT_DATA, res.classification)
        assertEquals(DataQualityState.UNAVAILABLE, res.dataStatus)
        assertEquals(PROBABILITY_NOT_VALIDATED_TEXT, res.validatedProbability.displayLabel)
        assertFalse(res.validatedProbability.isValidated)
        assertEquals(UNAVAILABLE_FIELD_TEXT, res.targetPrice)
        assertEquals(UNAVAILABLE_FIELD_TEXT, res.invalidationLevel)
    }

    @Test
    fun staleDataDetection_blocksProbabilityAndActionableSignals() {
        val now = System.currentTimeMillis()
        val staleTs = now - 3_600_000L * 2L // 2 hours old
        val staleTicker = makeTicker("XBTMYR", price = 300_000.0, bid = 299_800.0, ask = 300_100.0, eventTs = staleTs)
        val staleCandles = makeCandles(80, nowMs = staleTs)
        val bundle = PairScanBundle(ticker = staleTicker, candles = staleCandles)

        val summary = CoinDiscoveryEngine.scanMarket(
            bundles = listOf(bundle),
            excludedPairsInput = emptyList(),
            btcCandles = staleCandles,
            news = emptyList(),
            config = UserScanConfig(),
            historicalSignals = emptyList(),
            nowUtcMs = now
        )

        assertEquals(1, summary.analyses.size)
        val item = summary.analyses.first()
        assertEquals(DataQualityState.STALE, item.dataStatus)
        assertEquals(CoinClassification.INSUFFICIENT_DATA, item.classification)
        assertFalse(item.validatedProbability.isValidated)
        assertEquals(PROBABILITY_NOT_VALIDATED_TEXT, item.validatedProbability.displayLabel)
    }

    @Test
    fun incorrectPairDetection_rejectsInvalidFormatAndDisabledPairs() {
        val badFormat = makeTicker("INVALID!!")
        val disabled = makeTicker("ETHMYR", status = "DISABLED")
        val crossed = makeTicker("SOLMYR", price = 700.0, bid = 710.0, ask = 700.0)

        assertFalse(CoinDiscoveryEngine.isSupportedAndActivePair(badFormat).first)
        assertFalse(CoinDiscoveryEngine.isSupportedAndActivePair(disabled).first)
        assertFalse(CoinDiscoveryEngine.isSupportedAndActivePair(crossed).first)

        val summary = CoinDiscoveryEngine.scanMarket(
            bundles = listOf(
                PairScanBundle(badFormat, makeCandles(50)),
                PairScanBundle(disabled, makeCandles(50)),
                PairScanBundle(crossed, makeCandles(50))
            ),
            excludedPairsInput = emptyList(),
            btcCandles = makeCandles(50),
            news = emptyList(),
            config = UserScanConfig(),
            historicalSignals = emptyList()
        )
        assertEquals(0, summary.analyses.size)
        assertEquals(3, summary.excludedPairs.size)
        assertEquals("NO-TRADE", summary.dailyReport.overallActionLabel)
    }

    @Test
    fun probabilityCalibration_returnsNotValidatedOnSmallSample_andComputesMetricsOnCalibratedSeries() {
        val now = System.currentTimeMillis()
        val shortCandles = makeCandles(40, nowMs = now)
        val smallSampleRes = CalibratedProbabilityEngine.estimateCalibratedProbability(
            pair = "XBTMYR",
            timeframe = ChartTimeframe.H1,
            regime = MarketRegime.TRENDING_UP,
            direction = "BULLISH",
            candles = shortCandles,
            entryReference = 110.0,
            targetPrice = 115.0,
            stopPrice = 107.0,
            horizonHours = 6,
            dataQuality = DataQualityState.PASS
        )
        assertFalse(smallSampleRes.isValidated)
        assertEquals(PROBABILITY_NOT_VALIDATED_TEXT, smallSampleRes.displayLabel)

        // Check Brier Score & Log Loss on empirical 70% hit series (7 hits, 3 misses at p=0.70)
        val predictions = List(7) { 0.70 to true } + List(3) { 0.70 to false }
        val metrics = CalibratedProbabilityEngine.computeCalibrationMetrics(predictions)
        assertNotNull(metrics)
        val (brier, logLoss, calError) = metrics!!
        // Expected Brier = 0.7*(0.3^2) + 0.3*(0.7^2) = 0.063 + 0.147 = 0.21
        assertEquals(0.21, brier, 0.001)
        assertTrue(logLoss > 0.5 && logLoss < 0.7)
        assertEquals(0.0, calError, 0.001)

        // Verify chronological out-of-sample calibration succeeds on sustained clean trending candles when horizon fits
        val richCandles = makeCandles(160, nowMs = now, driftPerCandle = 0.55, oscillation = 0.15)
        val entry = richCandles.last().close
        val calibrated = CalibratedProbabilityEngine.estimateCalibratedProbability(
            pair = "XBTMYR",
            timeframe = ChartTimeframe.H1,
            regime = MarketRegime.TRENDING_UP,
            direction = "BULLISH",
            candles = richCandles,
            entryReference = entry,
            targetPrice = entry * 1.015,
            stopPrice = entry * 0.97,
            horizonHours = 8,
            dataQuality = DataQualityState.PASS,
            minOutOfSampleCount = 12
        )
        assertTrue(calibrated.sampleSize >= 12)
        assertNotNull(calibrated.brierScore)
        assertNotNull(calibrated.logLoss)
        assertTrue(calibrated.isValidated)
        assertNotEquals(PROBABILITY_NOT_VALIDATED_TEXT, calibrated.displayLabel)
    }

    @Test
    fun feeAndSpreadCalculations_rejectLowLiquidityWideSpreadAndPoorNetRiskReward() {
        val config = UserScanConfig(
            minLiquidityMyr = 50_000.0,
            maxAcceptableSpreadBps = 40.0,
            riskTolerance = ScanRiskTolerance.MODERATE, // min net R:R 1.5
            takerFeeBps = 25.0,
            baseSlippageBps = 15.0
        )

        // 1. Wide spread fails
        val wideSpreadRr = RiskRewardValidator.validate(
            entryPrice = 100.0,
            targetPrice = 105.0,
            invalidationPrice = 98.0,
            spreadBps = 75.0,
            estimatedLiquidityMyr = 200_000.0,
            atrPct = 1.5,
            config = config
        )
        assertFalse(wideSpreadRr.passed)
        assertTrue(wideSpreadRr.rejectionReason?.contains("Spread") == true)

        // 2. Low liquidity fails
        val lowLiqRr = RiskRewardValidator.validate(
            entryPrice = 100.0,
            targetPrice = 105.0,
            invalidationPrice = 98.0,
            spreadBps = 15.0,
            estimatedLiquidityMyr = 10_000.0,
            atrPct = 1.5,
            config = config
        )
        assertFalse(lowLiqRr.passed)

        // 3. Gross 2% vs 2% looks 1:1 -> after 50bps fees + 20bps spread + 30bps slippage (1.0% cost), net R:R < 1.5 -> fails
        val tightTargetRr = RiskRewardValidator.validate(
            entryPrice = 100.0,
            targetPrice = 102.0,
            invalidationPrice = 98.0,
            spreadBps = 20.0,
            estimatedLiquidityMyr = 200_000.0,
            atrPct = 1.2,
            config = config
        )
        assertFalse(tightTargetRr.passed)
        assertTrue(tightTargetRr.netRewardToRiskRatio < 1.5)

        // 4. Strong 6% target vs 2% risk with tight 10bps spread passes net R:R after fees/slippage
        val strongRr = RiskRewardValidator.validate(
            entryPrice = 100.0,
            targetPrice = 106.0,
            invalidationPrice = 98.0,
            spreadBps = 10.0,
            estimatedLiquidityMyr = 500_000.0,
            atrPct = 1.2,
            config = config
        )
        assertTrue(strongRr.passed)
        assertTrue(strongRr.netRewardToRiskRatio >= 1.5)
    }

    @Test
    fun falseBuyAndSellPreventsMisclassification_andProducesNoTradeReport() {
        val now = System.currentTimeMillis()
        // Choppy sideways market with wide spread -> must NOT emit BUY_CANDIDATE or SELL_REDUCE_CANDIDATE
        val flatCandles = (0 until 70).map { i ->
            val p = 100.0 + if (i % 2 == 0) 0.4 else -0.4
            OhlcvCandle(
                openTimeUtcMs = now - (70 - i) * 3_600_000L,
                open = p,
                high = p + 0.5,
                low = p - 0.5,
                close = p,
                volume = 300.0,
                isClosed = true,
                source = "Test",
                quoteCurrency = "MYR"
            )
        }
        val wideTicker = makeTicker("XRPMYR", price = 10.0, bid = 9.90, ask = 10.10, volBase = 100_000.0) // ~200 bps spread
        val summary = CoinDiscoveryEngine.scanMarket(
            bundles = listOf(PairScanBundle(wideTicker, flatCandles)),
            excludedPairsInput = emptyList(),
            btcCandles = flatCandles,
            news = emptyList(),
            config = UserScanConfig(maxAcceptableSpreadBps = 50.0),
            historicalSignals = emptyList(),
            nowUtcMs = now
        )

        val item = summary.analyses.first()
        assertNotEquals(CoinClassification.BUY_CANDIDATE, item.classification)
        assertNotEquals(CoinClassification.SELL_REDUCE_CANDIDATE, item.classification)
        assertEquals(CoinClassification.AVOID, item.classification)
        assertEquals("NO-TRADE", summary.dailyReport.overallActionLabel)
    }

    @Test
    fun duplicateAlertsSuppressed_forUnchangedMarketCondition() = runTest {
        val dao = db.scannerAlertDao()
        val now = System.currentTimeMillis()
        val baseAlert = ScannerAlertEntity(
            alertId = "ALT-1",
            dedupKey = "XBTMYR:BREAKOUT:20261:170000",
            pair = "XBTMYR",
            alertType = "BREAKOUT_CONFIRMED",
            severity = "INFO",
            title = "XBTMYR Breakout",
            message = "Confirmed above resistance",
            createdAtUtcMs = now
        )
        val duplicateAlert = baseAlert.copy(alertId = "ALT-2", createdAtUtcMs = now + 10_000L)
        val changedAlert = baseAlert.copy(
            alertId = "ALT-3",
            dedupKey = "XBTMYR:BREAKDOWN:20261:170360",
            alertType = "BREAKDOWN_CONFIRMED"
        )

        val r1 = dao.insertAlertIfNew(baseAlert)
        val r2 = dao.insertAlertIfNew(duplicateAlert)
        val r3 = dao.insertAlertIfNew(changedAlert)

        assertTrue(r1 != -1L)
        assertEquals(-1L, r2)
        assertTrue(r3 != -1L)
        val stored = dao.observeAlerts().first()
        assertEquals(2, stored.size)
    }

    @Test
    fun missingNewsSources_handledGracefullyWithUnavailableLabel() {
        val now = System.currentTimeMillis()
        val candles = makeCandles(80, nowMs = now)
        val lastClose = candles.last().close
        val ticker = makeTicker("ETHMYR", price = lastClose, bid = lastClose * 0.9995, ask = lastClose * 1.0005, volBase = 5000.0)
        val ob = OrderBookSnapshot(
            pair = "ETHMYR",
            exchange = "Luno",
            timestampUtcMs = now,
            bids = listOf(OrderBookEntry(lastClose * 0.9995, 10.0)),
            asks = listOf(OrderBookEntry(lastClose * 1.0005, 10.0)),
            spreadAbs = lastClose * 0.001,
            spreadBps = 10.0,
            imbalanceRatio = 0.0,
            stateLabel = "VALID"
        )

        val summary = CoinDiscoveryEngine.scanMarket(
            bundles = listOf(PairScanBundle(ticker, candles, ob)),
            excludedPairsInput = emptyList(),
            btcCandles = candles,
            news = emptyList(), // Missing news feed
            config = UserScanConfig(),
            historicalSignals = emptyList(),
            nowUtcMs = now
        )

        val item = summary.analyses.first()
        assertEquals(UNAVAILABLE_FIELD_TEXT, item.newsImpact)
        assertTrue(summary.dailyReport.dataQualityAndLimitations.any { it.contains(UNAVAILABLE_FIELD_TEXT) })
    }

    @Test
    fun paperSignalTrackerAndPerformanceDashboard_persistImmutableOutcomes() = runTest {
        val dao = db.paperSignalDao()
        val now = System.currentTimeMillis()

        val hitSignal = PaperSignalEntity(
            signalId = "SIG-HIT",
            timestampUtcMs = now - 86_400_000L,
            coin = "XBT",
            pair = "XBTMYR",
            classification = "BUY_CANDIDATE",
            referencePrice = 100.0,
            horizonHours = 24,
            expiryAtUtcMs = now - 1000L,
            targetPrice = 105.0,
            invalidationPrice = 97.0,
            validatedProbability = 0.70,
            setupScore = 76.0,
            regime = MarketRegime.TRENDING_UP.name,
            supportingEvidence = "Trend aligned",
            outcomeStatus = "PENDING"
        )
        val missSignal = hitSignal.copy(
            signalId = "SIG-MISS",
            coin = "ETH",
            pair = "ETHMYR",
            validatedProbability = 0.65
        )
        dao.insertImmutableSignal(hitSignal)
        dao.insertImmutableSignal(missSignal)

        val evalHit = PerformanceAnalyticsEngine.evaluateSignal(hitSignal, currentPrice = 106.0)
        assertEquals("HIT", evalHit.status)
        dao.evaluatePendingSignal("SIG-HIT", evalHit.status, evalHit.evaluatedPrice, now, evalHit.netReturnPctAfterCosts, evalHit.brierScore, evalHit.logLoss)

        val evalMiss = PerformanceAnalyticsEngine.evaluateSignal(missSignal, currentPrice = 96.0)
        assertEquals("INVALIDATED", evalMiss.status)
        dao.evaluatePendingSignal("SIG-MISS", evalMiss.status, evalMiss.evaluatedPrice, now, evalMiss.netReturnPctAfterCosts, evalMiss.brierScore, evalMiss.logLoss)

        val all = dao.getAllSignalsOnce()
        assertEquals(2, all.size)

        val dash = PerformanceAnalyticsEngine.summarizeDashboard(all)
        assertEquals(2, dash.evaluatedSignals)
        assertEquals(50.0, dash.winRatePct ?: 0.0, 0.01)
        assertEquals(50.0, dash.falsePositiveRatePct ?: 0.0, 0.01)
        assertNotNull(dash.brierScore)
        assertNotNull(dash.logLoss)
        assertNotNull(dash.maxDrawdownPct)
        assertEquals(2, dash.byCoin.size)
    }

    @Test
    fun userScanConfig_persistsAndLoadsWithoutSilentOverrides() {
        val store = SecureKeyStoreManager(context)
        val customConfig = UserScanConfig(
            selectedUniversePairs = listOf("XBTMYR", "SOLMYR", "LINKMYR"),
            preferredTimeframe = ChartTimeframe.M30,
            minLiquidityMyr = 75_000.0,
            maxAcceptableSpreadBps = 35.0,
            riskTolerance = ScanRiskTolerance.CONSERVATIVE,
            forecastHorizonHours = 12,
            watchlistPairs = listOf("SOLMYR", "LINKMYR"),
            scanFrequency = ScanFrequency.HOURLY
        )
        store.saveUserScanConfig(customConfig)
        val loaded = store.loadUserScanConfig()
        assertEquals(customConfig, loaded)
    }
}
