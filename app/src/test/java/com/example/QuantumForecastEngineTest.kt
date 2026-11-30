package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.QuantumForecastEntity
import com.example.data.model.AiEnsembleSummary
import com.example.data.model.CanonicalTicker
import com.example.data.model.DataQualityState
import com.example.data.model.EvidenceTag
import com.example.data.model.MarketRegime
import com.example.data.model.MarketTrade
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookEntry
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PublisherTrustTier
import com.example.data.model.QuantumActionDecision
import com.example.data.model.QuantumCalibrationStatus
import com.example.data.model.QuantumHorizon
import com.example.domain.quantum.AdvancedMarketStructureEngine
import com.example.domain.quantum.QuantumCalibrationAndDistributionEngine
import com.example.domain.quantum.QuantumForecastEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Quantum Forecast Engine Acceptance Tests (Sections 1–12).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuantumForecastEngineTest {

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
        pair: String = "ETHMYR",
        price: Double = 12_000.0,
        bid: Double = 11_995.0,
        ask: Double = 12_005.0,
        eventTs: Long = System.currentTimeMillis()
    ): CanonicalTicker {
        val mid = (bid + ask) / 2.0
        val quote = if (pair.endsWith("USDC")) "USDC" else "MYR"
        val base = pair.removeSuffix(quote)
        return CanonicalTicker(
            pair = pair,
            baseAsset = base,
            quoteAsset = quote,
            exchange = "Luno",
            lastPrice = price,
            bidPrice = bid,
            askPrice = ask,
            volume24hBase = 500.0,
            spreadBps = ((ask - bid) / mid) * 10_000.0,
            eventTimestampUtcMs = eventTs,
            receivedTimestampUtcMs = System.currentTimeMillis(),
            status = "ACTIVE",
            qualityState = if (System.currentTimeMillis() - eventTs > 900_000L) DataQualityState.STALE else DataQualityState.PASS
        )
    }

    private fun makeSeries(
        count: Int,
        nowMs: Long,
        stepMs: Long,
        startPrice: Double = 100.0,
        driftPerCandle: Double = 0.5,
        oscillation: Double = 0.2
    ): List<OhlcvCandle> {
        val baseTs = nowMs - count * stepMs
        var price = startPrice
        return (0 until count).map { i ->
            val delta = driftPerCandle + (if (i % 3 == 0) -oscillation else oscillation * 0.4)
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
                volume = 400.0 + (i % 5) * 80.0,
                isClosed = true,
                source = "TestSeries",
                quoteCurrency = "MYR"
            )
        }
    }

    private fun makeOrderBook(pair: String, mid: Double, spreadBps: Double = 10.0): OrderBookSnapshot {
        val halfSpread = mid * (spreadBps / 20_000.0)
        return OrderBookSnapshot(
            pair = pair,
            exchange = "Luno",
            timestampUtcMs = System.currentTimeMillis(),
            bids = listOf(OrderBookEntry(mid - halfSpread, 12.0), OrderBookEntry(mid - halfSpread * 2, 8.0)),
            asks = listOf(OrderBookEntry(mid + halfSpread, 6.0), OrderBookEntry(mid + halfSpread * 2, 4.0)),
            spreadAbs = halfSpread * 2.0,
            spreadBps = spreadBps,
            imbalanceRatio = 0.33,
            stateLabel = "VALID"
        )
    }

    @Test
    fun multiHorizonIndependenceAndNormalization_neverCopiesAcrossTimeframesAndSumsTo100() {
        val now = System.currentTimeMillis()
        // Give M15 downward drift, H1 flat, H4/H24/D7 bullish drift -> forecasts MUST differ
        val candlesByHorizon = mapOf(
            QuantumHorizon.M15 to makeSeries(120, now, 300_000L, startPrice = 100.0, driftPerCandle = -0.35, oscillation = 0.12),
            QuantumHorizon.H1 to makeSeries(120, now, 900_000L, startPrice = 100.0, driftPerCandle = 0.02, oscillation = 0.25),
            QuantumHorizon.H4 to makeSeries(120, now, 3_600_000L, startPrice = 100.0, driftPerCandle = 0.45, oscillation = 0.15),
            QuantumHorizon.H24 to makeSeries(120, now, 14_400_000L, startPrice = 100.0, driftPerCandle = 0.85, oscillation = 0.20),
            QuantumHorizon.D7 to makeSeries(120, now, 86_400_000L, startPrice = 100.0, driftPerCandle = 1.25, oscillation = 0.30)
        )
        val ticker = makeTicker(pair = "ETHMYR", price = 150.0, bid = 149.95, ask = 150.05, eventTs = now)
        val ob = makeOrderBook("ETHMYR", 150.0, spreadBps = 8.0)

        val report = QuantumForecastEngine.generateForecastReport(
            pair = "ETHMYR",
            ticker = ticker,
            candlesByHorizon = candlesByHorizon,
            btcCandlesForCorrelation = candlesByHorizon[QuantumHorizon.H24]!!,
            crossAssetCandles = candlesByHorizon[QuantumHorizon.H4]!!,
            orderBook = ob,
            recentTrades = emptyList(),
            news = emptyList(),
            aiEnsemble = AiEnsembleSummary("DeepSeek NAIK", "BULLISH", "Gemini NAIK", "BULLISH", true, false, null),
            nowUtcMs = now,
            minOosSampleSize = 10
        )

        assertEquals(5, report.horizonForecasts.size)

        // All 5 horizons must sum to 100.0%
        for (h in report.horizonForecasts) {
            val sum = h.probabilities.directionalBullishPct +
                h.probabilities.directionalBearishPct +
                h.probabilities.directionalNeutralPct
            assertEquals("Horizon ${h.horizon.code} probability sum must be 100%", 100.0, sum, 0.25)

            // Distribution quantile ordering invariants
            val d = h.distribution
            assertNotNull(d)
            assertTrue(d!!.p10Price <= d.p25Price)
            assertTrue(d.p25Price <= d.medianPrice)
            assertTrue(d.medianPrice <= d.p75Price)
            assertTrue(d.p75Price <= d.p90Price)
            assertTrue(d.maeEstimatePct >= 0.0)
            assertTrue(d.mfeEstimatePct >= 0.0)
        }

        // M15 (down drift) must NOT equal D7 (up drift)
        val m15 = report.horizonForecasts.first { it.horizon == QuantumHorizon.M15 }
        val d7 = report.horizonForecasts.first { it.horizon == QuantumHorizon.D7 }
        assertNotEquals(m15.probabilities.directionalBullishPct, d7.probabilities.directionalBullishPct, 0.5)
        assertTrue(m15.probabilities.directionalBearishPct > d7.probabilities.directionalBearishPct)
        assertNotEquals(m15.distribution!!.expectedPrice, d7.distribution!!.expectedPrice, 0.5)
    }

    @Test
    fun uncalibratedEstimateLabel_enforcedWhenSampleIsSmall() {
        val now = System.currentTimeMillis()
        val shortCandles = makeSeries(50, now, 3_600_000L, driftPerCandle = 0.4)
        val ticker = makeTicker(price = shortCandles.last().close, bid = shortCandles.last().close - 0.1, ask = shortCandles.last().close + 0.1, eventTs = now)
        val report = QuantumForecastEngine.generateForecastReport(
            pair = "SOLMYR",
            ticker = ticker,
            candlesByHorizon = mapOf(QuantumHorizon.H4 to shortCandles),
            btcCandlesForCorrelation = shortCandles,
            crossAssetCandles = shortCandles,
            orderBook = null,
            recentTrades = emptyList(),
            news = emptyList(),
            aiEnsemble = AiEnsembleSummary("DS", null, "Gem", null, false, false, null),
            nowUtcMs = now,
            minOosSampleSize = 20
        )

        val h4 = report.horizonForecasts.first { it.horizon == QuantumHorizon.H4 }
        assertEquals(QuantumCalibrationStatus.UNCALIBRATED_ESTIMATE, h4.probabilities.calibrationStatus)
        assertEquals(QuantumActionDecision.NO_TRADE, h4.actionDecision)
        assertTrue(h4.noTradeReasons.any { it.contains("UNCALIBRATED ESTIMATE") })
    }

    @Test
    fun advancedMarketFactors_labelsSpotOnlyDerivativesUnavailableAndSeparatesEvidence() {
        val now = System.currentTimeMillis()
        val candles = makeSeries(90, now, 3_600_000L, driftPerCandle = 0.6)
        val btc = makeSeries(90, now, 3_600_000L, startPrice = 200_000.0, driftPerCandle = 250.0)
        val cross = makeSeries(90, now, 3_600_000L, startPrice = 500.0, driftPerCandle = 1.5)
        val trades = listOf(
            MarketTrade(1L, now - 1000L, 140.0, 4.0, isBuy = true),
            MarketTrade(2L, now - 500L, 140.2, 1.0, isBuy = false)
        )
        val factors = AdvancedMarketStructureEngine.analyzeMarketFactors(
            pair = "ETHMYR",
            primaryCandles = candles,
            indicators = com.example.domain.analytics.IndicatorEngine.analyze(candles, com.example.data.model.ChartTimeframe.H1),
            orderBook = makeOrderBook("ETHMYR", 140.0),
            recentTrades = trades,
            btcCandles = btc,
            crossAssetCandles = cross
        )

        assertTrue(factors.fundingRateText.contains("[UNAVAILABLE]"))
        assertTrue(factors.openInterestText.contains("[UNAVAILABLE]"))
        assertTrue(factors.volumeProfilePoc.contains("POC"))
        assertFalse(factors.btcCorrelationText.contains("[UNAVAILABLE]"))
        assertFalse(factors.crossAssetCorrelationText.contains("[UNAVAILABLE]"))
        assertTrue(factors.technicalObservations.any { it.tag == EvidenceTag.OBSERVED })
        assertTrue(factors.technicalObservations.any { it.tag == EvidenceTag.INFERRED })
    }

    @Test
    fun aiEnsembleDisagreement_preservedTransparentlyAndTriggersNoTradeProtection() {
        val now = System.currentTimeMillis()
        val candles = makeSeries(140, now, 3_600_000L, driftPerCandle = 0.55, oscillation = 0.1)
        val ticker = makeTicker(price = candles.last().close, bid = candles.last().close * 0.9995, ask = candles.last().close * 1.0005, eventTs = now)

        val ensemble = QuantumForecastEngine.buildEnsembleSummary(
            routineReport = null,
            geminiInvoked = true,
            deepSeekOutput = "Jangkaan naik jangka pendek.",
            geminiOutput = "Struktur berisiko turun kerana rintangan kuat.",
            deepSeekDir = "NAIK",
            geminiDir = "TURUN"
        )
        assertTrue(ensemble.modelsDisagree)
        assertEquals("BULLISH", ensemble.deepSeekDirection)
        assertEquals("BEARISH", ensemble.geminiDirection)

        val report = QuantumForecastEngine.generateForecastReport(
            pair = "XBTMYR",
            ticker = ticker,
            candlesByHorizon = QuantumHorizon.entries.associateWith { candles },
            btcCandlesForCorrelation = candles,
            crossAssetCandles = candles,
            orderBook = makeOrderBook("XBTMYR", ticker.lastPrice, spreadBps = 8.0),
            recentTrades = emptyList(),
            news = emptyList(),
            aiEnsemble = ensemble,
            nowUtcMs = now,
            minOosSampleSize = 5
        )

        assertTrue(report.aiEnsemble.modelsDisagree)
        assertEquals(QuantumActionDecision.NO_TRADE, report.overallDecision)
        assertTrue(report.overallNoTradeReasons.any { it.contains("Percanggahan model AI") })
    }

    @Test
    fun noTradeProtection_triggersOnWideSpreadStaleDataAndUnverifiedCriticalNews() {
        val now = System.currentTimeMillis()
        val candles = makeSeries(120, now, 3_600_000L, driftPerCandle = 0.5)
        val wideTicker = makeTicker(price = 100.0, bid = 99.0, ask = 101.0, eventTs = now) // ~200 bps spread
        val unverifiedCriticalNews = listOf(
            NewsItem(
                id = "n1",
                headline = "Unconfirmed rumor of major exchange hack halt",
                publisher = "UnknownBlog",
                url = "https://example.com",
                publishedAtUtcMs = now - 1000L,
                affectedAssets = listOf("BTC", "ETH"),
                category = "Security",
                summary = "Unverified alert",
                trustTier = PublisherTrustTier.UNVERIFIED_LEAD,
                verificationStatus = "[BELUM DISAHKAN]",
                injectionFlagged = false
            )
        )

        val report = QuantumForecastEngine.generateForecastReport(
            pair = "ETHMYR",
            ticker = wideTicker,
            candlesByHorizon = mapOf(QuantumHorizon.H4 to candles),
            btcCandlesForCorrelation = candles,
            crossAssetCandles = candles,
            orderBook = makeOrderBook("ETHMYR", 100.0, spreadBps = 200.0),
            recentTrades = emptyList(),
            news = unverifiedCriticalNews,
            aiEnsemble = AiEnsembleSummary("DS", "BULLISH", "Gem", "BULLISH", true, false, null),
            nowUtcMs = now,
            minOosSampleSize = 5
        )

        assertTrue(report.newsIntel.hasCriticalUnverifiedNews)
        assertEquals(QuantumActionDecision.NO_TRADE, report.overallDecision)
        assertTrue(report.overallNoTradeReasons.any { it.contains("Spread tidak munasabah") })
        assertTrue(report.overallNoTradeReasons.any { it.contains("Berita kritikal belum disahkan") })
    }

    @Test
    fun immutableCalibrationLedger_evaluatesBrierLogLossMaeRmseAndPreventsPostSettlementMutation() = runTest {
        val dao = db.quantumForecastDao()
        val now = System.currentTimeMillis()

        val bullForecast = QuantumForecastEntity(
            quantumId = "QFC-1",
            timestampUtcMs = now - 14_400_000L,
            pair = "XBTMYR",
            horizonCode = "4h",
            expiryAtUtcMs = now - 60_000L,
            referencePrice = 100_000.0,
            pBullish = 0.70,
            pBearish = 0.20,
            pNeutral = 0.10,
            expectedPrice = 102_000.0,
            medianPrice = 101_800.0,
            p10Price = 99_000.0,
            p90Price = 104_500.0,
            regime = MarketRegime.TRENDING_UP.name,
            calibrationStatus = QuantumCalibrationStatus.CALIBRATED.name,
            actionDecision = QuantumActionDecision.TRADE.name,
            modelVersion = "Quantum-v1.0",
            dataSource = "Luno Exchange",
            outcomeStatus = "PENDING"
        )
        val bearForecast = bullForecast.copy(
            quantumId = "QFC-2",
            horizonCode = "1h",
            pBullish = 0.15,
            pBearish = 0.70,
            pNeutral = 0.15,
            expectedPrice = 98_000.0,
            regime = MarketRegime.TRENDING_DOWN.name
        )

        dao.insertImmutableForecast(bullForecast)
        dao.insertImmutableForecast(bearForecast)

        // Settle QFC-1 with price 103,000 (+3% -> BULLISH hit)
        val eval1 = QuantumCalibrationAndDistributionEngine.evaluateForecastOutcome(bullForecast, actualPrice = 103_000.0)
        assertEquals("BULLISH", eval1.outcomeStatus)
        dao.settlePendingForecast("QFC-1", eval1.outcomeStatus, eval1.actualPrice, now, eval1.multiClassBrier, eval1.multiClassLogLoss, eval1.absError, eval1.squaredError)

        // Attempt to tamper/re-settle QFC-1 after it is no longer PENDING -> DAO guard MUST ignore
        dao.settlePendingForecast("QFC-1", "BEARISH", 50_000.0, now + 1000L, 2.0, 5.0, 52_000.0, 999.0)

        // Settle QFC-2 with price 101,000 (+1% -> BULLISH miss for bearish prediction)
        val eval2 = QuantumCalibrationAndDistributionEngine.evaluateForecastOutcome(bearForecast, actualPrice = 101_000.0)
        assertEquals("BULLISH", eval2.outcomeStatus)
        dao.settlePendingForecast("QFC-2", eval2.outcomeStatus, eval2.actualPrice, now, eval2.multiClassBrier, eval2.multiClassLogLoss, eval2.absError, eval2.squaredError)

        val stored = dao.observeAllQuantumForecasts().first()
        assertEquals(2, stored.size)
        val qfc1 = stored.first { it.quantumId == "QFC-1" }
        assertEquals("BULLISH", qfc1.outcomeStatus)
        assertEquals(103_000.0, qfc1.actualPrice ?: 0.0, 0.01)

        val dashboard = QuantumCalibrationAndDistributionEngine.summarizeCalibrationDashboard(stored)
        assertEquals(2, dashboard.evaluatedRecords)
        assertEquals(50.0, dashboard.directionalAccuracyPct ?: 0.0, 0.01)
        assertNotNull(dashboard.brierScore)
        assertNotNull(dashboard.logLoss)
        assertEquals(2_000.0, dashboard.maeAbsolute ?: 0.0, 0.01) // (|103k-102k| + |101k-98k|)/2 = (1000+3000)/2 = 2000
        assertNotNull(dashboard.rmseAbsolute)
        assertFalse(dashboard.calibrationCurve.isEmpty())
        assertEquals(2, dashboard.byHorizon.size)
        assertEquals(2, dashboard.byRegime.size)
    }
}
