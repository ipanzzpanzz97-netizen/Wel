package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ModelGovernanceEntity
import com.example.data.local.PointInTimeSnapshotEntity
import com.example.data.local.QuantumForecastEntity
import com.example.data.model.AiEnsembleSummary
import com.example.data.model.BacktestConfig
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.DecisionUtilityAction
import com.example.data.model.DeploymentMode
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketRegime
import com.example.data.model.MarketTrade
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookEntry
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PublisherTrustTier
import com.example.data.model.QuantumActionDecision
import com.example.data.model.QuantumHorizon
import com.example.data.model.SystemOperatingHealth
import com.example.data.repository.LunoRepository
import com.example.security.SecureKeyStoreManager
import com.example.domain.analytics.BacktestEngine
import com.example.domain.quantum.AdvancedMarketStructureEngine
import com.example.domain.quantum.QuantumCalibrationAndDistributionEngine
import com.example.domain.quantum.QuantumForecastEngine
import com.example.domain.quantum.TailRiskAndGovernanceEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Gen15GovernanceAuditTest {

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

    private fun makeSeries(
        count: Int,
        nowMs: Long,
        stepMs: Long,
        startPrice: Double = 100.0,
        driftPerCandle: Double = 0.6
    ): List<OhlcvCandle> {
        val baseTs = nowMs - count * stepMs
        var price = startPrice
        return (0 until count).map { i ->
            val osc = if (i % 4 == 0) -0.35 else 0.25
            val open = price
            val close = (open + driftPerCandle + osc).coerceAtLeast(1.0)
            val high = maxOf(open, close) + 0.8
            val low = (minOf(open, close) - 0.6).coerceAtLeast(0.5)
            price = close
            OhlcvCandle(
                openTimeUtcMs = baseTs + i * stepMs,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 450.0 + (i % 7) * 60.0,
                isClosed = true,
                source = "LunoGen15Test",
                quoteCurrency = "MYR"
            )
        }
    }

    private fun makeTicker(pair: String, price: Double, nowMs: Long, quality: DataQualityState = DataQualityState.PASS): CanonicalTicker {
        val quote = if (pair.endsWith("USDC")) "USDC" else "MYR"
        return CanonicalTicker(
            pair = pair,
            baseAsset = pair.removeSuffix(quote),
            quoteAsset = quote,
            exchange = "Luno",
            lastPrice = price,
            bidPrice = price * 0.9995,
            askPrice = price * 1.0005,
            volume24hBase = 500.0,
            spreadBps = 10.0,
            eventTimestampUtcMs = nowMs - 10_000L,
            receivedTimestampUtcMs = nowMs,
            status = "ACTIVE",
            qualityState = quality
        )
    }

    private fun makeOrderBook(pair: String, mid: Double, nowMs: Long): OrderBookSnapshot {
        val bid = mid * 0.9995
        val ask = mid * 1.0005
        return OrderBookSnapshot(
            pair = pair,
            exchange = "Luno",
            timestampUtcMs = nowMs,
            bids = listOf(OrderBookEntry(bid, 2.0), OrderBookEntry(mid * 0.9990, 3.0)),
            asks = listOf(OrderBookEntry(ask, 2.0), OrderBookEntry(mid * 1.0010, 3.0)),
            spreadAbs = ask - bid,
            spreadBps = 10.0,
            imbalanceRatio = 0.05,
            stateLabel = "VALID"
        )
    }

    @Test
    fun `migration 3 to 4 creates pit_snapshots and model_governance tables safely`() {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `quantum_forecasts` (`quantumId` TEXT NOT NULL PRIMARY KEY)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(rawDb)

        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='pit_snapshots'").use { c ->
            assertTrue(c.moveToFirst())
        }
        rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='model_governance'").use { c ->
            assertTrue(c.moveToFirst())
        }
        helper.close()
    }

    @Test
    fun `pit snapshot dao ignores duplicate inserts and repository blocks single-backtest promotion`() = runTest {
        val dao = db.pointInTimeSnapshotDao()
        val snap = PointInTimeSnapshotEntity(
            snapshotId = "PIT-001",
            quantumReportId = "QNT-001",
            pair = "ETHMYR",
            decisionTimeUtcMs = 1_700_000_000_000L,
            tickerLastPrice = 12_000.0,
            tickerEventUtcMs = 1_699_999_990_000L,
            orderBookSpreadBps = 10.0,
            candleCountsSummary = "15m=400;1h=400;4h=400;24h=400;7d=400",
            newsCountUsed = 3,
            lineageJson = "[]",
            inputHashSha256 = "abc123",
            systemHealth = "NORMAL",
            deploymentMode = "SHADOW_MODE"
        )
        dao.insertImmutableSnapshot(snap)
        dao.insertImmutableSnapshot(snap.copy(tickerLastPrice = 99_999.0))
        val stored = dao.observeSnapshots().first()
        assertEquals(1, stored.size)
        assertEquals(12_000.0, stored.first().tickerLastPrice!!, 0.01)

        // Governance rules via LunoRepository (Sec 6: single-backtest promotion forbidden + rollback)
        val repo = LunoRepository(context, SecureKeyStoreManager(context))
        repo.ensureDefaultChampionModel()
        repo.registerChallengerModel(
            versionId = "V2-CHALL",
            paramsSummary = "params2",
            changeReason = "tune",
            oosBrier = 0.35,
            oosReturnPct = 3.0,
            trialCount = 2
        )
        val singleTestPromotion = repo.promoteChallengerIfValid("V2-CHALL", validatedBacktestCount = 1)
        assertFalse(singleTestPromotion.first)
        assertTrue(singleTestPromotion.second.contains("disekat"))

        val validPromotion = repo.promoteChallengerIfValid("V2-CHALL", validatedBacktestCount = 2)
        assertTrue(validPromotion.first)
        val rollbackRes = repo.rollbackActiveModel()
        assertTrue(rollbackRes.first)
    }

    @Test
    fun `pit news filter blocks future timestamps and prioritizes active asset first`() {
        val now = 1_700_000_000_000L
        val news = listOf(
            NewsItem("n1", "Bitcoin breaks ATH", "CoinDesk", "", now - 3_600_000L, listOf("BTC"), "Market", "BTC move", PublisherTrustTier.ESTABLISHED_MEDIA, "Verified", false),
            NewsItem("n2", "Ethereum staking upgrade boosts ETH demand", "Reuters", "", now - 7_200_000L, listOf("ETH"), "Tokenomics", "ETH catalyst", PublisherTrustTier.ESTABLISHED_MEDIA, "Verified", false),
            NewsItem("n3", "Future leaked headline", "CoinDesk", "", now + 600_000L, listOf("ETH"), "Market", "Future news", PublisherTrustTier.ESTABLISHED_MEDIA, "Verified", false)
        )
        val report = AdvancedMarketStructureEngine.analyzeNewsIntelligence("ETHMYR", news, makeTicker("ETHMYR", 12_000.0, now), now)
        assertEquals(2, report.items.size)
        assertTrue(report.items.first().headline.contains("Ethereum"))
        assertFalse(report.items.any { it.headline.contains("Future") })
        assertTrue(report.caveatNote.contains("disekat oleh kawalan PIT"))
    }

    @Test
    fun `ema pullback classifies BULLISH_PULLBACK without triggering false conflict`() {
        val ind = IndicatorSnapshot(
            timeframe = ChartTimeframe.H1,
            candleCount = 120,
            latestClosedTimestampUtcMs = 1_700_000_000_000L,
            latestClose = 244_500.0,
            sma20 = 244_000.0,
            sma50 = 242_000.0,
            ema12 = 245_000.0,
            ema26 = 243_500.0,
            rsi14 = 48.0,
            macdLine = 200.0,
            macdSignal = 180.0,
            macdHist = 20.0,
            bbUpper = 248_000.0,
            bbMiddle = 244_500.0,
            bbLower = 241_000.0,
            atr14 = 1_500.0,
            vwap = 244_200.0,
            obv = 1000.0,
            supportZoneLow = 242_000.0,
            supportZoneHigh = 243_500.0,
            resistanceZoneLow = 247_500.0,
            resistanceZoneHigh = 249_500.0,
            structureSummary = "Higher lows",
            observedPatterns = emptyList(),
            regime = MarketRegime.TRENDING_UP,
            regimeRationale = "EMA12 > EMA26"
        )
        val bias = QuantumForecastEngine.classifyQuantitativeBias(ind, pocPrice = 244_000.0)
        assertEquals("BULLISH_PULLBACK", bias)
        assertEquals("BULLISH", QuantumForecastEngine.normalizeDirection(bias))
    }

    @Test
    fun `temperature scaling dampens extreme confidence on small samples`() {
        val (sb, sr, sn) = QuantumCalibrationAndDistributionEngine.applyTemperatureScaling(
            pBull = 0.94,
            pBear = 0.03,
            pNeut = 0.03,
            temperature = 1.85
        )
        assertTrue(sb < 0.85)
        assertEquals(1.0, sb + sr + sn, 1e-6)
    }

    @Test
    fun `backtest engine enforces 4-candle embargo and records trials`() {
        val now = 1_700_000_000_000L
        val candles = makeSeries(200, now, 3_600_000L, startPrice = 1000.0, driftPerCandle = 1.2)
        val res = BacktestEngine.runWalkForward(
            rawCandles = candles,
            config = BacktestConfig(pair = "ETHMYR", timeframe = ChartTimeframe.H1, feeBps = 35.0, embargoCandles = 4),
            totalTrialsEvaluated = 7
        )
        assertEquals(4, res.embargoSkippedCandles)
        assertEquals(7, res.totalTrialsEvaluated)
    }

    @Test
    fun `rolling 4h correlation computes finite score on overlapping 4h series`() {
        val now = 1_700_000_000_000L
        val step4h = 4 * 3_600_000L
        val s1 = makeSeries(60, now, step4h, startPrice = 10_000.0, driftPerCandle = 25.0)
        val s2 = makeSeries(60, now, step4h, startPrice = 200_000.0, driftPerCandle = 500.0)
        val corr = AdvancedMarketStructureEngine.computeRolling4HReturnCorrelation(s1, s2)
        assertNotNull(corr)
        assertTrue(corr!! in -1.0..1.0)
    }

    @Test
    fun `gen15 report produces valid tail risk, non-zero R-R after fee, decision utility, and safe deployment gate`() {
        val now = 1_700_000_000_000L
        val candlesByH = mapOf(
            QuantumHorizon.M15 to makeSeries(320, now, 5 * 60_000L, startPrice = 11_000.0, driftPerCandle = 28.0),
            QuantumHorizon.H1 to makeSeries(320, now, 15 * 60_000L, startPrice = 11_000.0, driftPerCandle = 45.0),
            QuantumHorizon.H4 to makeSeries(320, now, 3_600_000L, startPrice = 11_000.0, driftPerCandle = 180.0),
            QuantumHorizon.H24 to makeSeries(320, now, 4 * 3_600_000L, startPrice = 11_000.0, driftPerCandle = 240.0),
            QuantumHorizon.D7 to makeSeries(180, now, 24 * 3_600_000L, startPrice = 11_000.0, driftPerCandle = 350.0)
        )
        val lastPrice = candlesByH[QuantumHorizon.H4]!!.last().close
        val ticker = makeTicker("ETHMYR", lastPrice, now)
        val ob = makeOrderBook("ETHMYR", lastPrice, now)
        val trades = listOf(
            MarketTrade(1L, now - 20_000L, lastPrice, 0.5, isBuy = true),
            MarketTrade(2L, now - 10_000L, lastPrice, 0.2, isBuy = false)
        )
        val aiEnsemble = AiEnsembleSummary("Bullish setup", "BULLISH", "Confirmed bullish", "BULLISH", true, false, null)

        val report = QuantumForecastEngine.generateForecastReport(
            pair = "ETHMYR",
            ticker = ticker,
            candlesByHorizon = candlesByH,
            btcCandlesForCorrelation = makeSeries(200, now, 4 * 3_600_000L, startPrice = 240_000.0, driftPerCandle = 200.0),
            crossAssetCandles = makeSeries(200, now, 4 * 3_600_000L, startPrice = 500.0, driftPerCandle = 2.0),
            orderBook = ob,
            recentTrades = trades,
            news = emptyList(),
            aiEnsemble = aiEnsemble,
            nowUtcMs = now,
            activeModelVersion = "Quantum-v1.5-GEN15"
        )

        assertEquals(SystemOperatingHealth.NORMAL, report.systemHealth)
        val tr = requireNotNull(report.tailRisk)
        assertTrue(tr.cvar95Pct >= tr.var95Pct)
        assertEquals(4, tr.studentTDf)
        assertNotNull(report.executionAudit)
        assertEquals(0.70, report.executionAudit!!.roundTripFeePct, 0.001)
        assertNotNull(report.decisionUtility)
        assertEquals(4, report.decisionUtility!!.options.size)
        assertNotNull(report.deploymentGate)
        // Without settled >=20 and validated multi-asset experiments, must remain SHADOW_MODE or NO_TRADE (never live/LIMITED_READY prematurely)
        assertTrue(report.deploymentGate!!.mode in setOf(DeploymentMode.SHADOW_MODE, DeploymentMode.NO_TRADE))
        assertNotNull(report.reproducibilityId)
        assertEquals(64, report.inputHashSha256?.length)

        val h4 = report.horizonForecasts.find { it.horizon == QuantumHorizon.H4 }!!
        assertTrue((h4.expectedRewardToRisk ?: 0.0) > 0.0)
        assertTrue(h4.bearishScenario.targetPrice.contains("Zon Jaring Beli Diskaun"))
    }

    @Test
    fun `missing ticker forces HALTED health, NO_TRADE utility, and NO_TRADE deployment gate`() {
        val now = 1_700_000_000_000L
        val aiEnsemble = AiEnsembleSummary("No data", null, "No data", null, false, false, null)
        val report = QuantumForecastEngine.generateForecastReport(
            pair = "ETHMYR",
            ticker = null,
            candlesByHorizon = emptyMap(),
            btcCandlesForCorrelation = emptyList(),
            crossAssetCandles = emptyList(),
            orderBook = null,
            recentTrades = emptyList(),
            news = emptyList(),
            aiEnsemble = aiEnsemble,
            nowUtcMs = now
        )
        assertEquals(SystemOperatingHealth.HALTED, report.systemHealth)
        assertEquals(QuantumActionDecision.NO_TRADE, report.overallDecision)
        assertEquals(DecisionUtilityAction.NO_TRADE, report.decisionUtility?.selectedAction)
        assertEquals(DeploymentMode.NO_TRADE, report.deploymentGate?.mode)
    }

    @Test
    fun `prequential monitor detects high no-trade rate and separates pending vs settled`() {
        val now = 1_700_000_000_000L
        val records = (1..8).map { idx ->
            QuantumForecastEntity(
                quantumId = "Q-$idx",
                timestampUtcMs = now - idx * 60_000L,
                pair = "XBTMYR",
                horizonCode = "4h",
                expiryAtUtcMs = now,
                referencePrice = 240_000.0,
                pBullish = 0.6,
                pBearish = 0.2,
                pNeutral = 0.2,
                expectedPrice = 242_000.0,
                medianPrice = 241_500.0,
                p10Price = 237_000.0,
                p90Price = 245_000.0,
                calibrationStatus = "CALIBRATED",
                regime = "TRENDING_UP",
                modelVersion = "Quantum-v1.5-GEN15",
                dataSource = "Luno",
                actionDecision = "NO_TRADE",
                outcomeStatus = if (idx <= 6) "BULLISH" else "PENDING",
                multiClassBrier = if (idx <= 6) 0.24 else null
            )
        }
        val summary = TailRiskAndGovernanceEngine.summarizePrequentialMonitoring(records)
        assertEquals(6, summary.settledCount)
        assertEquals(2, summary.pendingImmatureCount)
        assertEquals(100.0, summary.noTradeRatePct, 0.1)
        assertTrue(summary.expectancyDecayAlert)
    }
}
