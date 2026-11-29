package com.example.domain.quality

import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.OhlcvCandle
import kotlin.math.abs

data class QualityAuditReport(
    val overallState: DataQualityState,
    val tickerAgeSec: Long,
    val validCandleCount: Int,
    val rejectedCandleCount: Int,
    val duplicateTimestamps: Int,
    val missingIntervalCount: Int,
    val outOfOrderCount: Int,
    val notes: List<String>
)

/**
 * Deterministic Market Data Quality Gate (GEN9 Section 120 & GEN8.4 Section 23).
 * Never silently repairs or fabricates missing candles.
 */
object MarketDataQualityGate {

    private const val TICKER_FRESH_MS = 120_000L
    private const val TICKER_STALE_MS = 900_000L

    fun evaluateTickerFreshness(
        eventTimestampMs: Long,
        nowUtcMs: Long = System.currentTimeMillis()
    ): DataQualityState {
        if (eventTimestampMs <= 0L) return DataQualityState.UNAVAILABLE
        val age = (nowUtcMs - eventTimestampMs).coerceAtLeast(0L)
        return when {
            age <= TICKER_FRESH_MS -> DataQualityState.PASS
            age <= TICKER_STALE_MS -> DataQualityState.DEGRADED
            else -> DataQualityState.STALE
        }
    }

    fun validateCandles(
        rawCandles: List<OhlcvCandle>,
        timeframe: ChartTimeframe,
        ticker: CanonicalTicker?,
        nowUtcMs: Long = System.currentTimeMillis()
    ): Pair<List<OhlcvCandle>, QualityAuditReport> {
        val notes = mutableListOf<String>()

        if (rawCandles.isEmpty()) {
            return emptyList<OhlcvCandle>() to QualityAuditReport(
                overallState = if (ticker == null) DataQualityState.UNAVAILABLE else DataQualityState.DEGRADED,
                tickerAgeSec = ticker?.let { (nowUtcMs - it.eventTimestampUtcMs) / 1000L } ?: -1L,
                validCandleCount = 0,
                rejectedCandleCount = 0,
                duplicateTimestamps = 0,
                missingIntervalCount = 0,
                outOfOrderCount = 0,
                notes = listOf("Tiada data lilin OHLCV diperoleh / No OHLCV candles available.")
            )
        }

        val valid = mutableListOf<OhlcvCandle>()
        var rejected = 0
        var duplicates = 0
        var outOfOrder = 0
        var missingIntervals = 0
        val seenTimestamps = HashSet<Long>()
        var prevTime = Long.MIN_VALUE

        for (c in rawCandles) {
            val ohlcValid = c.open > 0.0 && c.close > 0.0 && c.high > 0.0 && c.low > 0.0 &&
                c.high >= maxOf(c.open, c.close) &&
                c.low <= minOf(c.open, c.close) &&
                c.high >= c.low &&
                c.volume >= 0.0

            if (!ohlcValid) {
                rejected++
                continue
            }
            if (!seenTimestamps.add(c.openTimeUtcMs)) {
                duplicates++
                continue
            }
            if (prevTime != Long.MIN_VALUE) {
                if (c.openTimeUtcMs < prevTime) {
                    outOfOrder++
                } else {
                    val expectedStepMs = timeframe.lunoSeconds * 1000L
                    val diff = c.openTimeUtcMs - prevTime
                    if (diff > expectedStepMs * 1.5) {
                        val gapCount = ((diff / expectedStepMs) - 1L).toInt().coerceAtLeast(1)
                        missingIntervals += gapCount
                    }
                }
            }
            prevTime = c.openTimeUtcMs
            valid.add(c)
        }

        val sortedValid = valid.sortedBy { it.openTimeUtcMs }
        val tickerAgeSec = ticker?.let { ((nowUtcMs - it.eventTimestampUtcMs).coerceAtLeast(0L)) / 1000L } ?: -1L

        val latestCandleAgeMs = (nowUtcMs - sortedValid.last().openTimeUtcMs).coerceAtLeast(0L)
        val maxAllowedCandleAgeMs = maxOf(timeframe.lunoSeconds * 1000L * 4L, 600_000L)

        if (rejected > 0) notes.add("$rejected lilin ditolak kerana ralat OHLCV.")
        if (duplicates > 0) notes.add("$duplicates cap masa pendua ditapis.")
        if (missingIntervals > 0) notes.add("$missingIntervals selang masa hilang dikesan.")
        if (outOfOrder > 0) notes.add("$outOfOrder susunan masa tidak teratur disusun semula.")

        // Check cross-quote disclosure (e.g., Luno MYR vs public USD/MYR candle quote)
        val candleQuote = sortedValid.last().quoteCurrency
        if (ticker != null && ticker.quoteAsset != candleQuote) {
            notes.add(
                "Nota mata wang sebut harga: Ticker Luno ialah ${ticker.pair} (${ticker.quoteAsset}), manakala carta awam ialah $candleQuote."
            )
        }

        // Abnormal jump check (> 35% single candle move)
        val jumpDetected = sortedValid.any {
            val pct = abs(it.close - it.open) / it.open
            pct > 0.35
        }
        if (jumpDetected) {
            notes.add("Lompatan harga luar biasa (>35% dalam satu lilin) dikesan — semak kesahihan suapan.")
        }

        val state = when {
            sortedValid.isEmpty() -> DataQualityState.INVALID
            ticker?.qualityState == DataQualityState.STALE -> DataQualityState.STALE
            latestCandleAgeMs > maxAllowedCandleAgeMs -> DataQualityState.STALE
            rejected > sortedValid.size / 3 -> DataQualityState.INVALID
            missingIntervals > 3 || ticker?.qualityState == DataQualityState.DEGRADED -> DataQualityState.DEGRADED
            else -> DataQualityState.PASS
        }

        return sortedValid to QualityAuditReport(
            overallState = state,
            tickerAgeSec = tickerAgeSec,
            validCandleCount = sortedValid.size,
            rejectedCandleCount = rejected,
            duplicateTimestamps = duplicates,
            missingIntervalCount = missingIntervals,
            outOfOrderCount = outOfOrder,
            notes = notes
        )
    }
}
