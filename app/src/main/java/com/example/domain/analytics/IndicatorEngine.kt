package com.example.domain.analytics

import com.example.data.model.ChartTimeframe
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketRegime
import com.example.data.model.OhlcvCandle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Deterministic technical and quantitative indicator engine (GEN8.4 Sec 82 & GEN9 Sec 123).
 * Uses strictly closed candle data and returns null when warm-up periods are not satisfied.
 */
object IndicatorEngine {

    fun sma(values: List<Double>, period: Int): Double? {
        if (period <= 0 || values.size < period) return null
        return values.takeLast(period).average()
    }

    fun emaSeries(values: List<Double>, period: Int): List<Double> {
        if (period <= 0 || values.size < period) return emptyList()
        val k = 2.0 / (period + 1.0)
        val result = MutableList(values.size) { Double.NaN }
        val seed = values.take(period).average()
        result[period - 1] = seed
        var prev = seed
        for (i in period until values.size) {
            val current = values[i] * k + prev * (1.0 - k)
            result[i] = current
            prev = current
        }
        return result
    }

    fun rsi14(closes: List<Double>, period: Int = 14): Double? {
        if (closes.size <= period) return null
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum += abs(diff)
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) abs(diff) else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
        }
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun macd(closes: List<Double>): Triple<Double, Double, Double>? {
        if (closes.size < 35) return null
        val ema12 = emaSeries(closes, 12)
        val ema26 = emaSeries(closes, 26)
        val macdLineSeries = mutableListOf<Double>()
        for (i in closes.indices) {
            val e12 = ema12.getOrNull(i) ?: Double.NaN
            val e26 = ema26.getOrNull(i) ?: Double.NaN
            if (!e12.isNaN() && !e26.isNaN()) {
                macdLineSeries.add(e12 - e26)
            }
        }
        if (macdLineSeries.size < 9) return null
        val signalSeries = emaSeries(macdLineSeries, 9)
        val macdVal = macdLineSeries.last()
        val signalVal = signalSeries.lastOrNull()?.takeIf { !it.isNaN() } ?: return null
        return Triple(macdVal, signalVal, macdVal - signalVal)
    }

    fun bollingerBands(closes: List<Double>, period: Int = 20, stdMult: Double = 2.0): Triple<Double, Double, Double>? {
        if (closes.size < period) return null
        val window = closes.takeLast(period)
        val mean = window.average()
        val variance = window.sumOf { (it - mean).pow(2) } / period
        val std = sqrt(variance)
        return Triple(mean + stdMult * std, mean, mean - stdMult * std)
    }

    fun atr14(candles: List<OhlcvCandle>, period: Int = 14): Double? {
        if (candles.size <= period) return null
        val trs = mutableListOf<Double>()
        for (i in 1 until candles.size) {
            val cur = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                cur.high - cur.low,
                max(abs(cur.high - prevClose), abs(cur.low - prevClose))
            )
            trs.add(tr)
        }
        if (trs.size < period) return null
        var atr = trs.take(period).average()
        for (i in period until trs.size) {
            atr = (atr * (period - 1) + trs[i]) / period
        }
        return atr
    }

    fun obv(candles: List<OhlcvCandle>): Double? {
        if (candles.size < 2) return null
        var obvVal = 0.0
        for (i in 1 until candles.size) {
            when {
                candles[i].close > candles[i - 1].close -> obvVal += candles[i].volume
                candles[i].close < candles[i - 1].close -> obvVal -= candles[i].volume
            }
        }
        return obvVal
    }

    fun vwap(candles: List<OhlcvCandle>, lookback: Int = 24): Double? {
        val window = candles.takeLast(lookback)
        if (window.isEmpty()) return null
        var pv = 0.0
        var vol = 0.0
        for (c in window) {
            val typical = (c.high + c.low + c.close) / 3.0
            pv += typical * c.volume
            vol += c.volume
        }
        return if (vol > 0.0) pv / vol else null
    }

    fun analyze(candles: List<OhlcvCandle>, timeframe: ChartTimeframe): IndicatorSnapshot? {
        val closed = candles.filter { it.isClosed }
        if (closed.isEmpty()) return null

        val closes = closed.map { it.close }
        val latest = closed.last()
        val sma20 = sma(closes, 20)
        val sma50 = sma(closes, 50)
        val ema12 = emaSeries(closes, 12).lastOrNull()?.takeIf { !it.isNaN() }
        val ema26 = emaSeries(closes, 26).lastOrNull()?.takeIf { !it.isNaN() }
        val rsi = rsi14(closes)
        val macdTuple = macd(closes)
        val bbTuple = bollingerBands(closes)
        val atr = atr14(closed)
        val obvVal = obv(closed)
        val vwapVal = vwap(closed)

        // Support / Resistance zones using recent swing lows & highs with ATR-bounded zone width
        val recentWindow = closed.takeLast(minOf(48, closed.size))
        val swingLow = recentWindow.minOf { it.low }
        val swingHigh = recentWindow.maxOf { it.high }
        val zoneHalfWidth = (atr ?: (latest.close * 0.01)) * 0.35

        // Market structure check (HH/HL vs LH/LL across 3 segments)
        val structure = detectMarketStructure(closed)
        val patterns = detectCandlePatterns(closed)
        val (regime, rationale) = classifyRegime(latest.close, ema12, ema26, sma50, atr, bbTuple, structure)

        return IndicatorSnapshot(
            timeframe = timeframe,
            candleCount = closed.size,
            latestClosedTimestampUtcMs = latest.openTimeUtcMs,
            latestClose = latest.close,
            sma20 = sma20,
            sma50 = sma50,
            ema12 = ema12,
            ema26 = ema26,
            rsi14 = rsi,
            macdLine = macdTuple?.first,
            macdSignal = macdTuple?.second,
            macdHist = macdTuple?.third,
            bbUpper = bbTuple?.first,
            bbMiddle = bbTuple?.second,
            bbLower = bbTuple?.third,
            atr14 = atr,
            vwap = vwapVal,
            obv = obvVal,
            supportZoneLow = (swingLow - zoneHalfWidth).coerceAtLeast(0.0),
            supportZoneHigh = swingLow + zoneHalfWidth,
            resistanceZoneLow = (swingHigh - zoneHalfWidth).coerceAtLeast(0.0),
            resistanceZoneHigh = swingHigh + zoneHalfWidth,
            structureSummary = structure,
            observedPatterns = patterns,
            regime = regime,
            regimeRationale = rationale
        )
    }

    private fun detectMarketStructure(candles: List<OhlcvCandle>): String {
        if (candles.size < 18) return "Sejarah tidak mencukupi (<18 lilin) untuk struktur ayunan."
        val chunkSize = candles.size / 3
        val seg1 = candles.subList(0, chunkSize)
        val seg2 = candles.subList(chunkSize, chunkSize * 2)
        val seg3 = candles.subList(chunkSize * 2, candles.size)

        val h1 = seg1.maxOf { it.high }
        val h2 = seg2.maxOf { it.high }
        val h3 = seg3.maxOf { it.high }
        val l1 = seg1.minOf { it.low }
        val l2 = seg2.minOf { it.low }
        val l3 = seg3.minOf { it.low }

        return when {
            h3 > h2 && h2 > h1 && l3 > l2 && l2 > l1 -> "Struktur Menaik (Higher Highs & Higher Lows)"
            h3 < h2 && h2 < h1 && l3 < l2 && l2 < l1 -> "Struktur Menurun (Lower Highs & Lower Lows)"
            h3 > h2 && l3 < l2 -> "Peluasan Julat / Volatiliti Bercampur"
            else -> "Konsolidasi / Julat Mendatar (Range-Bound)"
        }
    }

    private fun detectCandlePatterns(candles: List<OhlcvCandle>): List<String> {
        if (candles.size < 2) return emptyList()
        val found = mutableListOf<String>()
        val cur = candles.last()
        val prev = candles[candles.size - 2]

        val body = abs(cur.close - cur.open)
        val range = (cur.high - cur.low).coerceAtLeast(1e-9)
        val upperWick = cur.high - maxOf(cur.open, cur.close)
        val lowerWick = minOf(cur.open, cur.close) - cur.low

        if (body / range < 0.12) {
            found.add("Doji (Ketidakpastian pasaran pada lilin terkini)")
        }
        if (lowerWick > body * 2.0 && upperWick < body * 0.6) {
            found.add("Bullish Pin Bar / Penolakan Bawah (Perlu pengesahan susulan)")
        }
        if (upperWick > body * 2.0 && lowerWick < body * 0.6) {
            found.add("Bearish Pin Bar / Penolakan Atas (Perlu pengesahan susulan)")
        }
        if (cur.high <= prev.high && cur.low >= prev.low) {
            found.add("Inside Bar (Mampatan volatiliti berbanding lilin sebelum)")
        }
        val prevBody = abs(prev.close - prev.open)
        if (prev.close < prev.open && cur.close > cur.open && cur.close >= prev.open && cur.open <= prev.close && body > prevBody) {
            found.add("Bullish Engulfing (Lihat pengesahan volum)")
        } else if (prev.close > prev.open && cur.close < cur.open && cur.open >= prev.close && cur.close <= prev.open && body > prevBody) {
            found.add("Bearish Engulfing (Lihat pengesahan volum)")
        }
        return found
    }

    private fun classifyRegime(
        close: Double,
        ema12: Double?,
        ema26: Double?,
        sma50: Double?,
        atr: Double?,
        bb: Triple<Double, Double, Double>?,
        structure: String
    ): Pair<MarketRegime, String> {
        if (ema12 == null || ema26 == null || atr == null || bb == null) {
            return MarketRegime.MIXED_UNCERTAIN to "Data penunjuk masih dalam fasa pemanasan (warm-up)."
        }
        val atrPct = (atr / close) * 100.0
        val bbWidthPct = ((bb.first - bb.third) / bb.second) * 100.0

        return when {
            atrPct > 3.5 || bbWidthPct > 12.0 ->
                MarketRegime.HIGH_VOLATILITY_TRANSITION to
                    "ATR relatif %.2f%% dan lebar Bollinger %.2f%% menunjukkan peralihan volatiliti tinggi.".format(atrPct, bbWidthPct)

            ema12 > ema26 && (sma50 == null || close > sma50) && structure.contains("Menaik") ->
                MarketRegime.TRENDING_UP to
                    "EMA12 di atas EMA26 dan harga mengekalkan struktur Higher Highs/Higher Lows."

            ema12 < ema26 && (sma50 == null || close < sma50) && structure.contains("Menurun") ->
                MarketRegime.TRENDING_DOWN to
                    "EMA12 di bawah EMA26 selari dengan struktur Lower Highs/Lower Lows."

            bbWidthPct < 3.2 ->
                MarketRegime.RANGE_BOUND to
                    "Lebar Bollinger sempit (%.2f%%) menandakan pasaran mendatar / mampatan.".format(bbWidthPct)

            else ->
                MarketRegime.MIXED_UNCERTAIN to
                    "Isyarat tren dan struktur bercampur — elakkan kesimpulan satu hala tanpa pengesahan."
        }
    }
}
