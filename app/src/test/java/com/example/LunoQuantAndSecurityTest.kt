package com.example

import com.example.data.model.BacktestConfig
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.OhlcvCandle
import com.example.domain.analytics.BacktestEngine
import com.example.domain.analytics.IndicatorEngine
import com.example.domain.analytics.SetupScoringEngine
import com.example.domain.quality.MarketDataQualityGate
import com.example.security.PromptInjectionGuard
import com.example.security.SecureKeyStoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LunoQuantAndSecurityTest {

    private fun generateTrendCandles(count: Int, stepMs: Long = 3_600_000L): List<OhlcvCandle> {
        val baseTime = System.currentTimeMillis() - (count * stepMs)
        return (0 until count).map { i ->
            val open = 300_000.0 + i * 250.0
            val close = open + if (i % 4 == 0) -120.0 else 320.0
            val high = maxOf(open, close) + 150.0
            val low = minOf(open, close) - 100.0
            OhlcvCandle(
                openTimeUtcMs = baseTime + i * stepMs,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 12.5 + (i % 5),
                isClosed = true,
                source = "TestVector",
                quoteCurrency = "MYR"
            )
        }
    }

    @Test
    fun qualityGate_rejectsInvalidOhlcAndDuplicates() {
        val now = System.currentTimeMillis()
        val candles = listOf(
            OhlcvCandle(now - 7_200_000L, 100.0, 110.0, 95.0, 105.0, 10.0, true, "Test", "MYR"),
            // Duplicate timestamp
            OhlcvCandle(now - 7_200_000L, 100.0, 110.0, 95.0, 105.0, 10.0, true, "Test", "MYR"),
            // Impossible OHLC (high < close)
            OhlcvCandle(now - 3_600_000L, 100.0, 90.0, 85.0, 105.0, 10.0, true, "Test", "MYR"),
            // Valid latest candle
            OhlcvCandle(now - 1_800_000L, 105.0, 115.0, 102.0, 112.0, 15.0, true, "Test", "MYR")
        )
        val (valid, audit) = MarketDataQualityGate.validateCandles(candles, ChartTimeframe.H1, null, now)
        assertEquals(2, valid.size)
        assertEquals(1, audit.rejectedCandleCount)
        assertEquals(1, audit.duplicateTimestamps)
    }

    @Test
    fun indicatorEngine_returnsNullWhenWarmupInsufficient() {
        val shortCandles = generateTrendCandles(10)
        val snap = IndicatorEngine.analyze(shortCandles, ChartTimeframe.H1)
        assertNotNull(snap)
        assertNull(snap?.sma20)
        assertNull(snap?.rsi14)
        assertNull(snap?.macdLine)
    }

    @Test
    fun indicatorEngine_computesValidIndicatorsOnSufficientHistory() {
        val candles = generateTrendCandles(80)
        val snap = IndicatorEngine.analyze(candles, ChartTimeframe.H1)
        assertNotNull(snap)
        assertNotNull(snap?.sma20)
        assertNotNull(snap?.sma50)
        assertNotNull(snap?.rsi14)
        assertTrue((snap?.rsi14 ?: 0.0) in 0.0..100.0)
        assertNotNull(snap?.macdLine)
        assertNotNull(snap?.atr14)
    }

    @Test
    fun setupScoring_marksIncompleteWhenCoverageLow() {
        val score = SetupScoringEngine.evaluate(
            indicators = null,
            orderBook = null,
            news = emptyList(),
            higherTimeframeAligned = null,
            dataQuality = DataQualityState.UNAVAILABLE
        )
        assertTrue(score.isIncomplete)
        assertEquals(0.0, score.totalScore, 0.001)
    }

    @Test
    fun backtestEngine_rejectsInsufficientSample() {
        val small = generateTrendCandles(20)
        val res = BacktestEngine.runWalkForward(small, BacktestConfig("XBTMYR", ChartTimeframe.H1))
        assertFalse(res.passedOutOfSampleGate)
        assertNotNull(res.rejectionReason)
    }

    @Test
    fun promptInjectionGuard_passesAllSelfTestsAndRedactsSecrets() {
        val suite = PromptInjectionGuard.runSelfTestSuite()
        assertTrue(suite.all { it.second })

        val redacted = SecureKeyStoreManager.redactForLog("Error with key sk-abcdef1234567890 and Bearer xyz123token")
        assertFalse(redacted.contains("sk-abcdef"))
        assertFalse(redacted.contains("xyz123token"))
    }

    @Test
    fun minuteTimeframes_validateFreshnessAndComputeIndicators() {
        val now = System.currentTimeMillis()
        listOf(ChartTimeframe.M1, ChartTimeframe.M5, ChartTimeframe.M15, ChartTimeframe.M30).forEach { tf ->
            val stepMs = tf.lunoSeconds * 1000L
            val candles = generateTrendCandles(40, stepMs = stepMs)
            val (valid, audit) = MarketDataQualityGate.validateCandles(candles, tf, null, now)
            assertEquals(40, valid.size)
            assertEquals(DataQualityState.PASS, audit.overallState)
            val snap = IndicatorEngine.analyze(valid, tf)
            assertNotNull(snap)
            assertNotNull(snap?.rsi14)
        }
    }
}
