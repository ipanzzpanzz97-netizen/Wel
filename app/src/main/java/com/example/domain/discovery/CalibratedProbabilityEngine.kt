package com.example.domain.discovery

import com.example.data.local.PaperSignalEntity
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.MarketRegime
import com.example.data.model.OhlcvCandle
import com.example.data.model.PROBABILITY_NOT_VALIDATED_TEXT
import com.example.data.model.ProbabilityEstimate
import com.example.domain.analytics.IndicatorEngine
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Calibrated Probability Engine (GEN9.1 Sec 155).
 * Performs chronological out-of-sample validation by asset, timeframe, and market regime.
 * NEVER converts Setup Score or AI Confidence into a probability.
 * Emits [PROBABILITY NOT VALIDATED] whenever historical out-of-sample evidence is insufficient.
 */
object CalibratedProbabilityEngine {

    const val DEFAULT_MIN_OOS_SAMPLES = 15
    private const val MAX_ACCEPTABLE_BRIER = 0.25
    private const val MAX_ACCEPTABLE_CAL_ERROR = 0.12

    fun estimateCalibratedProbability(
        pair: String,
        timeframe: ChartTimeframe,
        regime: MarketRegime,
        direction: String, // "BULLISH" or "BEARISH"
        candles: List<OhlcvCandle>,
        entryReference: Double?,
        targetPrice: Double?,
        stopPrice: Double?,
        horizonHours: Int,
        dataQuality: DataQualityState,
        historicalSignals: List<PaperSignalEntity> = emptyList(),
        minOutOfSampleCount: Int = DEFAULT_MIN_OOS_SAMPLES
    ): ProbabilityEstimate {
        val eventDesc = if (direction == "BEARISH") {
            "Harga $pair mencecah sasaran turun sebelum paras batal dalam ${horizonHours}j"
        } else {
            "Harga $pair mencecah sasaran naik sebelum paras batal dalam ${horizonHours}j"
        }

        if (dataQuality == DataQualityState.INVALID ||
            dataQuality == DataQualityState.UNAVAILABLE ||
            dataQuality == DataQualityState.STALE ||
            entryReference == null || entryReference <= 0.0 ||
            targetPrice == null || targetPrice <= 0.0 ||
            stopPrice == null || stopPrice <= 0.0
        ) {
            return unvalidatedEstimate(
                eventDescription = eventDesc,
                horizonHours = horizonHours,
                entryReference = entryReference,
                targetPrice = targetPrice,
                stopPrice = stopPrice,
                pair = pair,
                timeframe = timeframe,
                regime = regime,
                sampleSize = 0,
                reason = "Data pasaran tidak segar/tidak lengkap untuk penentukuran probabiliti."
            )
        }

        val closed = candles.filter { it.isClosed }.sortedBy { it.openTimeUtcMs }
        val horizonCandles = ((horizonHours * 3600) / timeframe.lunoSeconds).coerceIn(3, 24)
        val warmup = 28

        if (closed.size < warmup + horizonCandles + 16) {
            return unvalidatedEstimate(
                eventDescription = eventDesc,
                horizonHours = horizonHours,
                entryReference = entryReference,
                targetPrice = targetPrice,
                stopPrice = stopPrice,
                pair = pair,
                timeframe = timeframe,
                regime = regime,
                sampleSize = 0,
                reason = "Bilangan lilin sejarah (${closed.size}) tidak mencukupi untuk ujian luar sampel kronologi."
            )
        }

        val targetFrac = (abs(targetPrice - entryReference) / entryReference).coerceIn(0.003, 0.25)
        val stopFrac = (abs(entryReference - stopPrice) / entryReference).coerceIn(0.002, 0.20)

        val closes = closed.map { it.close }
        val ema12 = IndicatorEngine.emaSeries(closes, 12)
        val ema26 = IndicatorEngine.emaSeries(closes, 26)

        val splitIndex = ((closed.size - horizonCandles) * 0.55).toInt()
            .coerceIn(warmup + 4, closed.size - horizonCandles - 6)

        var trainMatched = 0
        var trainHits = 0
        for (i in warmup until splitIndex) {
            val f = ema12.getOrNull(i) ?: Double.NaN
            val s = ema26.getOrNull(i) ?: Double.NaN
            if (f.isNaN() || s.isNaN()) continue
            val aligned = if (direction == "BEARISH") f < s else f > s
            if (!aligned) continue
            trainMatched++
            if (didHitTargetBeforeStop(closed, i, horizonCandles, direction, targetFrac, stopFrac)) {
                trainHits++
            }
        }

        // Prior from chronological in-sample training fold (Laplace smoothed)
        val trainPredictedProb = ((trainHits + 1.0) / (trainMatched + 2.0)).coerceIn(0.05, 0.95)

        // Chronological out-of-sample test fold evaluation
        var oosCount = 0
        var oosHits = 0
        var brierSum = 0.0
        var logLossSum = 0.0

        val testEnd = closed.size - horizonCandles - 1
        for (i in splitIndex..testEnd) {
            val f = ema12.getOrNull(i) ?: Double.NaN
            val s = ema26.getOrNull(i) ?: Double.NaN
            if (f.isNaN() || s.isNaN()) continue
            val aligned = if (direction == "BEARISH") f < s else f > s
            if (!aligned) continue

            val outcome = if (didHitTargetBeforeStop(closed, i, horizonCandles, direction, targetFrac, stopFrac)) 1.0 else 0.0
            oosCount++
            if (outcome == 1.0) oosHits++
            brierSum += (trainPredictedProb - outcome).pow(2)
            val pClamped = trainPredictedProb.coerceIn(1e-6, 1.0 - 1e-6)
            logLossSum += -(outcome * ln(pClamped) + (1.0 - outcome) * ln(1.0 - pClamped))
        }

        // Incorporate resolved paper signals for the exact asset + regime if any
        val matchingResolvedSignals = historicalSignals.filter {
            it.pair == pair && it.regime == regime.name && it.outcomeStatus in setOf("HIT", "MISSED", "INVALIDATED")
        }
        for (sig in matchingResolvedSignals) {
            val outcome = if (sig.outcomeStatus == "HIT") 1.0 else 0.0
            val pUsed = (sig.validatedProbability ?: trainPredictedProb).coerceIn(1e-6, 1.0 - 1e-6)
            oosCount++
            if (outcome == 1.0) oosHits++
            brierSum += (pUsed - outcome).pow(2)
            logLossSum += -(outcome * ln(pUsed) + (1.0 - outcome) * ln(1.0 - pUsed))
        }

        if (oosCount < minOutOfSampleCount) {
            return unvalidatedEstimate(
                eventDescription = eventDesc,
                horizonHours = horizonHours,
                entryReference = entryReference,
                targetPrice = targetPrice,
                stopPrice = stopPrice,
                pair = pair,
                timeframe = timeframe,
                regime = regime,
                sampleSize = oosCount,
                reason = "Sampel luar sampel ($oosCount) < minimum ($minOutOfSampleCount) untuk $pair (${timeframe.label}, ${regime.name})."
            )
        }

        val empiricalWinRate = oosHits.toDouble() / oosCount.toDouble()
        val brierScore = brierSum / oosCount.toDouble()
        val logLoss = logLossSum / oosCount.toDouble()
        val calibrationError = abs(trainPredictedProb - empiricalWinRate)
        val (ciLow, ciHigh) = wilsonConfidenceInterval95(oosHits, oosCount)

        val calibratedPassed = brierScore <= MAX_ACCEPTABLE_BRIER && calibrationError <= MAX_ACCEPTABLE_CAL_ERROR
        if (!calibratedPassed) {
            return ProbabilityEstimate(
                eventDescription = eventDesc,
                horizonHours = horizonHours,
                entryReference = entryReference,
                targetPrice = targetPrice,
                stopPrice = stopPrice,
                assetPair = pair,
                timeframe = timeframe,
                regime = regime,
                sampleSize = oosCount,
                outOfSampleWinRate = empiricalWinRate,
                brierScore = brierScore,
                logLoss = logLoss,
                calibrationError = calibrationError,
                uncertaintyIntervalText = "%.0f%%–%.0f%% (n=%d)".format(ciLow * 100.0, ciHigh * 100.0, oosCount),
                isValidated = false,
                validationNote = "Kalibrasi luar sampel gagal (Brier=%.3f, Ralat=%.1f%%). Probabiliti tidak disahkan.".format(
                    brierScore,
                    calibrationError * 100.0
                ),
                displayLabel = PROBABILITY_NOT_VALIDATED_TEXT
            )
        }

        val formattedProb = "%.1f%% (95%% CI %.0f%%–%.0f%%)".format(
            empiricalWinRate * 100.0,
            ciLow * 100.0,
            ciHigh * 100.0
        )

        return ProbabilityEstimate(
            eventDescription = eventDesc,
            horizonHours = horizonHours,
            entryReference = entryReference,
            targetPrice = targetPrice,
            stopPrice = stopPrice,
            assetPair = pair,
            timeframe = timeframe,
            regime = regime,
            sampleSize = oosCount,
            outOfSampleWinRate = empiricalWinRate,
            brierScore = brierScore,
            logLoss = logLoss,
            calibrationError = calibrationError,
            uncertaintyIntervalText = "%.0f%%–%.0f%%".format(ciLow * 100.0, ciHigh * 100.0),
            isValidated = true,
            validationNote = "Disahkan luar sampel kronologi (n=$oosCount, Brier=%.3f, LogLoss=%.3f, Ralat=%.1f%%).".format(
                brierScore,
                logLoss,
                calibrationError * 100.0
            ),
            displayLabel = formattedProb
        )
    }

    /**
     * Evaluates realized Brier Score and Log Loss over an explicit binary outcome series.
     */
    fun computeCalibrationMetrics(predictions: List<Pair<Double, Boolean>>): Triple<Double, Double, Double>? {
        if (predictions.isEmpty()) return null
        var brier = 0.0
        var logLoss = 0.0
        var predSum = 0.0
        var outcomeSum = 0.0
        for ((rawP, hit) in predictions) {
            val p = rawP.coerceIn(1e-6, 1.0 - 1e-6)
            val y = if (hit) 1.0 else 0.0
            brier += (p - y).pow(2)
            logLoss += -(y * ln(p) + (1.0 - y) * ln(1.0 - p))
            predSum += p
            outcomeSum += y
        }
        val n = predictions.size.toDouble()
        val calError = abs((predSum / n) - (outcomeSum / n))
        return Triple(brier / n, logLoss / n, calError)
    }

    private fun didHitTargetBeforeStop(
        candles: List<OhlcvCandle>,
        entryIndex: Int,
        horizonCandles: Int,
        direction: String,
        targetFrac: Double,
        stopFrac: Double
    ): Boolean {
        val entry = candles[entryIndex].close
        if (entry <= 0.0) return false
        val endIdx = minOf(candles.lastIndex, entryIndex + horizonCandles)
        if (direction == "BEARISH") {
            val target = entry * (1.0 - targetFrac)
            val stop = entry * (1.0 + stopFrac)
            for (j in (entryIndex + 1)..endIdx) {
                val c = candles[j]
                // Conservative ordering: if stop breached inside same candle, treat as invalidated
                if (c.high >= stop) return false
                if (c.low <= target) return true
            }
        } else {
            val target = entry * (1.0 + targetFrac)
            val stop = entry * (1.0 - stopFrac)
            for (j in (entryIndex + 1)..endIdx) {
                val c = candles[j]
                if (c.low <= stop) return false
                if (c.high >= target) return true
            }
        }
        return false
    }

    fun wilsonConfidenceInterval95(successes: Int, total: Int): Pair<Double, Double> {
        if (total <= 0) return 0.0 to 1.0
        val z = 1.96
        val n = total.toDouble()
        val p = successes.toDouble() / n
        val denom = 1.0 + (z * z) / n
        val center = (p + (z * z) / (2.0 * n)) / denom
        val margin = (z * sqrt((p * (1.0 - p) + (z * z) / (4.0 * n)) / n)) / denom
        return (center - margin).coerceIn(0.0, 1.0) to (center + margin).coerceIn(0.0, 1.0)
    }

    private fun unvalidatedEstimate(
        eventDescription: String,
        horizonHours: Int,
        entryReference: Double?,
        targetPrice: Double?,
        stopPrice: Double?,
        pair: String,
        timeframe: ChartTimeframe,
        regime: MarketRegime,
        sampleSize: Int,
        reason: String
    ): ProbabilityEstimate = ProbabilityEstimate(
        eventDescription = eventDescription,
        horizonHours = horizonHours,
        entryReference = entryReference,
        targetPrice = targetPrice,
        stopPrice = stopPrice,
        assetPair = pair,
        timeframe = timeframe,
        regime = regime,
        sampleSize = sampleSize,
        outOfSampleWinRate = null,
        brierScore = null,
        logLoss = null,
        calibrationError = null,
        uncertaintyIntervalText = "N/A",
        isValidated = false,
        validationNote = reason,
        displayLabel = PROBABILITY_NOT_VALIDATED_TEXT
    )
}
