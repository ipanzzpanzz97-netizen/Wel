package com.example.domain.quantum

import com.example.data.local.QuantumForecastEntity
import com.example.data.model.CalibrationBinPoint
import com.example.data.model.DataQualityState
import com.example.data.model.HorizonProbabilityBreakdown
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.OhlcvCandle
import com.example.data.model.PriceDistributionEstimate
import com.example.data.model.QuantumCalibrationDashboard
import com.example.data.model.QuantumCalibrationStatus
import com.example.data.model.QuantumHorizon
import com.example.data.model.QuantumPerformanceBreakdown
import com.example.domain.analytics.IndicatorEngine
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Walk-Forward Probability Calibration, Return Distribution & Immutable Ledger Evaluation Engine
 * (Quantum Forecast Engine Sections 3, 4, 9).
 */
object QuantumCalibrationAndDistributionEngine {

    private const val NEUTRAL_BAND_FRAC = 0.0070 // Minimum +/-0.70% neutral band (Luno 0.70% fee awareness)
    const val DEFAULT_MIN_OOS_SAMPLES = 15

    fun estimateDistribution(
        candles: List<OhlcvCandle>,
        currentPrice: Double?,
        horizon: QuantumHorizon
    ): PriceDistributionEstimate? {
        if (currentPrice == null || currentPrice <= 0.0) return null
        val closed = candles.filter { it.isClosed }.sortedBy { it.openTimeUtcMs }
        val step = horizon.lookaheadCandles
        if (closed.size < step + 12) return null

        val returnsPct = mutableListOf<Double>()
        val adverseExcursionsPct = mutableListOf<Double>()
        val favorableExcursionsPct = mutableListOf<Double>()

        for (i in 0 until (closed.size - step)) {
            val entry = closed[i].close
            if (entry <= 0.0) continue
            val window = closed.subList(i + 1, i + 1 + step)
            val endClose = window.last().close
            val maxHigh = window.maxOf { it.high }
            val minLow = window.minOf { it.low }

            returnsPct.add(((endClose - entry) / entry) * 100.0)
            favorableExcursionsPct.add((((maxHigh - entry) / entry) * 100.0).coerceAtLeast(0.0))
            adverseExcursionsPct.add((((entry - minLow) / entry) * 100.0).coerceAtLeast(0.0))
        }

        if (returnsPct.size < 10) return null
        val sortedRet = returnsPct.sorted()
        val meanRet = sortedRet.average()
        val p10Ret = percentile(sortedRet, 0.10)
        val p25Ret = percentile(sortedRet, 0.25)
        val p50Ret = percentile(sortedRet, 0.50)
        val p75Ret = percentile(sortedRet, 0.75)
        val p90Ret = percentile(sortedRet, 0.90)

        val variance = sortedRet.sumOf { (it - meanRet).pow(2) } / sortedRet.size
        val volPct = sqrt(variance)

        val maeP85 = percentile(adverseExcursionsPct.sorted(), 0.85)
        val mfeP85 = percentile(favorableExcursionsPct.sorted(), 0.85)

        return PriceDistributionEstimate(
            expectedReturnPct = meanRet,
            expectedPrice = currentPrice * (1.0 + meanRet / 100.0),
            medianPrice = currentPrice * (1.0 + p50Ret / 100.0),
            p10Price = currentPrice * (1.0 + p10Ret / 100.0),
            p25Price = currentPrice * (1.0 + p25Ret / 100.0),
            p75Price = currentPrice * (1.0 + p75Ret / 100.0),
            p90Price = currentPrice * (1.0 + p90Ret / 100.0),
            expectedVolatilityPct = volPct,
            maeEstimatePct = maeP85,
            mfeEstimatePct = mfeP85
        )
    }

    /**
     * Chronological out-of-sample 3-class directional probability estimator (P(BULLISH)+P(BEARISH)+P(NEUTRAL) == 100%).
     * Strictly separates Directional Probability, Target-Reached Probability, Model Confidence, and Data Quality.
     */
    fun estimateHorizonProbabilities(
        candles: List<OhlcvCandle>,
        indicators: IndicatorSnapshot?,
        distribution: PriceDistributionEstimate?,
        horizon: QuantumHorizon,
        dataQuality: DataQualityState,
        modelConfidenceLabel: String,
        minOosSampleSize: Int = DEFAULT_MIN_OOS_SAMPLES
    ): HorizonProbabilityBreakdown {
        val closed = candles.filter { it.isClosed }.sortedBy { it.openTimeUtcMs }
        val step = horizon.lookaheadCandles
        val warmup = 26

        if (dataQuality in setOf(DataQualityState.INVALID, DataQualityState.UNAVAILABLE, DataQualityState.STALE) ||
            closed.size < warmup + step + 14 ||
            indicators == null
        ) {
            return HorizonProbabilityBreakdown(
                directionalBullishPct = 33.3,
                directionalBearishPct = 33.3,
                directionalNeutralPct = 33.4,
                targetReachedProbabilityPct = null,
                modelConfidenceLabel = modelConfidenceLabel,
                dataQuality = dataQuality,
                calibrationStatus = QuantumCalibrationStatus.UNCALIBRATED_ESTIMATE,
                oosSampleSize = 0,
                oosBrierScore = null,
                oosLogLoss = null,
                calibrationNote = "Data tidak segar atau sejarah lilin kurang daripada ${warmup + step + 14} lilin — UNCALIBRATED ESTIMATE."
            )
        }

        val closes = closed.map { it.close }
        val ema12 = IndicatorEngine.emaSeries(closes, 12)
        val ema26 = IndicatorEngine.emaSeries(closes, 26)
        val maxStart = closed.size - step - 1
        val split = (warmup + ((maxStart - warmup) * 0.55).toInt()).coerceIn(warmup + 4, maxStart - 4)

        // Current regime direction key: +1 bullish bias, -1 bearish bias
        val curBias = if ((indicators.ema12 ?: 0.0) >= (indicators.ema26 ?: 0.0)) 1 else -1

        val atrFrac = if (indicators.atr14 != null && indicators.latestClose > 0.0) {
            (indicators.atr14 / indicators.latestClose) * 0.5
        } else 0.0
        val neutralBandFrac = max(NEUTRAL_BAND_FRAC, atrFrac)

        // 1. Fit empirical 3-class frequencies strictly on in-sample chronological fold [warmup .. split)
        var trainTotal = 0
        var trainBull = 0
        var trainBear = 0
        var trainNeut = 0

        for (i in warmup until split) {
            val f = ema12.getOrNull(i) ?: Double.NaN
            val s = ema26.getOrNull(i) ?: Double.NaN
            if (f.isNaN() || s.isNaN()) continue
            val bias = if (f >= s) 1 else -1
            if (bias != curBias) continue

            val entry = closed[i].close
            val future = closed[i + step].close
            val ret = (future - entry) / entry
            trainTotal++
            when {
                ret > neutralBandFrac -> trainBull++
                ret < -neutralBandFrac -> trainBear++
                else -> trainNeut++
            }
        }

        // Laplace-smoothed probabilities from train split (strictly summing to 1.0)
        val denomTrain = (trainTotal + 3.0)
        val pBullTrain = (trainBull + 1.0) / denomTrain
        val pBearTrain = (trainBear + 1.0) / denomTrain
        val pNeutTrain = (1.0 - pBullTrain - pBearTrain).coerceAtLeast(0.01)
        val normSum = pBullTrain + pBearTrain + pNeutTrain
        val predBull = pBullTrain / normSum
        val predBear = pBearTrain / normSum
        val predNeut = 1.0 - predBull - predBear

        // 2. Evaluate strictly on untouched out-of-sample chronological fold [split .. maxStart]
        var oosN = 0
        var oosBullHits = 0
        var oosBearHits = 0
        var oosNeutHits = 0
        var brierSum = 0.0
        var logLossSum = 0.0
        var targetHitCount = 0

        val targetPctFrac = distribution?.let {
            abs(it.expectedReturnPct / 100.0).coerceIn(0.007, 0.12)
        } ?: 0.015

        for (i in split..maxStart) {
            val f = ema12.getOrNull(i) ?: Double.NaN
            val s = ema26.getOrNull(i) ?: Double.NaN
            if (f.isNaN() || s.isNaN()) continue
            val bias = if (f >= s) 1 else -1
            if (bias != curBias) continue

            val entry = closed[i].close
            val future = closed[i + step].close
            val ret = (future - entry) / entry
            val actualClass = when {
                ret > neutralBandFrac -> "BULLISH"
                ret < -neutralBandFrac -> "BEARISH"
                else -> "NEUTRAL"
            }

            oosN++
            val yBull = if (actualClass == "BULLISH") 1.0 else 0.0
            val yBear = if (actualClass == "BEARISH") 1.0 else 0.0
            val yNeut = if (actualClass == "NEUTRAL") 1.0 else 0.0
            if (yBull == 1.0) oosBullHits++ else if (yBear == 1.0) oosBearHits++ else oosNeutHits++

            brierSum += (predBull - yBull).pow(2) + (predBear - yBear).pow(2) + (predNeut - yNeut).pow(2)
            val pActual = when (actualClass) {
                "BULLISH" -> predBull
                "BEARISH" -> predBear
                else -> predNeut
            }.coerceIn(1e-6, 1.0 - 1e-6)
            logLossSum += -ln(pActual)

            // Target reached evaluation (separate measure from directional probability)
            val window = closed.subList(i + 1, i + 1 + step)
            val hitTarget = if (predBull >= predBear) {
                window.any { it.high >= entry * (1.0 + targetPctFrac) }
            } else {
                window.any { it.low <= entry * (1.0 - targetPctFrac) }
            }
            if (hitTarget) targetHitCount++
        }

        val rawBlendBull = if (oosN > 0) (predBull + (oosBullHits.toDouble() / oosN)) * 0.5 else predBull
        val rawBlendBear = if (oosN > 0) (predBear + (oosBearHits.toDouble() / oosN)) * 0.5 else predBear
        val rawBlendNeut = (1.0 - rawBlendBull - rawBlendBear).coerceAtLeast(0.01)

        // GEN15 Temperature Scaling (T > 1.0) dampens overconfident >90% spikes on small samples (n < 50)
        val temperature = when {
            oosN < 25 -> 1.85
            oosN < 50 -> 1.55
            else -> 1.15
        }
        val (scaledBull, scaledBear, _) = applyTemperatureScaling(
            rawBlendBull,
            rawBlendBear,
            rawBlendNeut,
            temperature
        )
        val (bullPct, bearPct, neutPct) = roundSumTo100(scaledBull * 100.0, scaledBear * 100.0)

        val brier = if (oosN > 0) brierSum / oosN else null
        val logLoss = if (oosN > 0) logLossSum / oosN else null
        val targetReachedPct = if (oosN > 0) (targetHitCount.toDouble() / oosN) * 100.0 else null

        val isCalibrated = oosN >= minOosSampleSize && brier != null && brier <= 0.66
        val status = if (isCalibrated) {
            QuantumCalibrationStatus.CALIBRATED
        } else {
            QuantumCalibrationStatus.UNCALIBRATED_ESTIMATE
        }

        val note = when {
            isCalibrated -> "Dikalibrasi luar sampel (n=$oosN >= $minOosSampleSize, T=${"%.2f".format(temperature)}, Brier=%.3f, LogLoss=%.3f).".format(brier, logLoss ?: 0.0)
            oosN < minOosSampleSize -> "UNCALIBRATED ESTIMATE: Sampel luar sampel tidak mencukupi ($oosN < $minOosSampleSize; T=${"%.2f".format(temperature)})."
            else -> "UNCALIBRATED ESTIMATE: Sampel memadai (n=$oosN >= $minOosSampleSize), namun skor Brier (%.3f > 0.66) belum stabil.".format(brier ?: 0.0)
        }

        return HorizonProbabilityBreakdown(
            directionalBullishPct = bullPct,
            directionalBearishPct = bearPct,
            directionalNeutralPct = neutPct,
            targetReachedProbabilityPct = targetReachedPct,
            modelConfidenceLabel = modelConfidenceLabel,
            dataQuality = dataQuality,
            calibrationStatus = status,
            oosSampleSize = oosN,
            oosBrierScore = brier,
            oosLogLoss = logLoss,
            calibrationNote = note
        )
    }

    fun applyTemperatureScaling(
        pBull: Double,
        pBear: Double,
        pNeut: Double,
        temperature: Double
    ): Triple<Double, Double, Double> {
        val invT = 1.0 / temperature.coerceAtLeast(1.0)
        val sb = pBull.coerceIn(1e-4, 1.0).pow(invT)
        val sr = pBear.coerceIn(1e-4, 1.0).pow(invT)
        val sn = pNeut.coerceIn(1e-4, 1.0).pow(invT)
        val total = (sb + sr + sn).coerceAtLeast(1e-9)
        return Triple(sb / total, sr / total, sn / total)
    }

    fun roundSumTo100(rawBull: Double, rawBear: Double): Triple<Double, Double, Double> {
        val b = ((rawBull * 10.0).toInt() / 10.0).coerceIn(0.0, 100.0)
        val r = ((rawBear * 10.0).toInt() / 10.0).coerceIn(0.0, (100.0 - b))
        val n = ((100.0 - b - r) * 10.0).let { kotlin.math.round(it) / 10.0 }.coerceAtLeast(0.0)
        return Triple(b, r, n)
    }

    /**
     * Evaluates an expired immutable QuantumForecastEntity against real settlement price.
     */
    fun evaluateForecastOutcome(
        forecast: QuantumForecastEntity,
        actualPrice: Double?
    ): SettlementResult {
        if (actualPrice == null || actualPrice <= 0.0 || forecast.referencePrice <= 0.0) {
            return SettlementResult("EXPIRED_UNAVAILABLE", null, null, null, null, null)
        }
        val ret = (actualPrice - forecast.referencePrice) / forecast.referencePrice
        val actualClass = when {
            ret > NEUTRAL_BAND_FRAC -> "BULLISH"
            ret < -NEUTRAL_BAND_FRAC -> "BEARISH"
            else -> "NEUTRAL"
        }
        val yBull = if (actualClass == "BULLISH") 1.0 else 0.0
        val yBear = if (actualClass == "BEARISH") 1.0 else 0.0
        val yNeut = if (actualClass == "NEUTRAL") 1.0 else 0.0

        val brier = (forecast.pBullish - yBull).pow(2) +
            (forecast.pBearish - yBear).pow(2) +
            (forecast.pNeutral - yNeut).pow(2)

        val pTrue = when (actualClass) {
            "BULLISH" -> forecast.pBullish
            "BEARISH" -> forecast.pBearish
            else -> forecast.pNeutral
        }.coerceIn(1e-6, 1.0 - 1e-6)
        val logLoss = -ln(pTrue)

        val absErr = abs(actualPrice - forecast.expectedPrice)
        val sqErr = absErr.pow(2)

        return SettlementResult(
            outcomeStatus = actualClass,
            actualPrice = actualPrice,
            multiClassBrier = brier,
            multiClassLogLoss = logLoss,
            absError = absErr,
            squaredError = sqErr
        )
    }

    data class SettlementResult(
        val outcomeStatus: String,
        val actualPrice: Double?,
        val multiClassBrier: Double?,
        val multiClassLogLoss: Double?,
        val absError: Double?,
        val squaredError: Double?
    )

    fun summarizeCalibrationDashboard(records: List<QuantumForecastEntity>): QuantumCalibrationDashboard {
        val evaluated = records.filter { it.outcomeStatus in setOf("BULLISH", "BEARISH", "NEUTRAL") }
        val pending = records.count { it.outcomeStatus == "PENDING" }

        if (evaluated.isEmpty()) {
            return QuantumCalibrationDashboard(
                totalRecords = records.size,
                evaluatedRecords = 0,
                pendingRecords = pending,
                brierScore = null,
                logLoss = null,
                directionalAccuracyPct = null,
                maeAbsolute = null,
                rmseAbsolute = null,
                calibrationCurve = emptyList(),
                byHorizon = emptyList(),
                byRegime = emptyList(),
                statusNote = if (records.isEmpty()) "Tiada ramalan Quantum disimpan lagi." else "$pending ramalan sedang menunggu tamat tempoh."
            )
        }

        val brier = evaluated.mapNotNull { it.multiClassBrier }.average()
        val logLoss = evaluated.mapNotNull { it.multiClassLogLoss }.average()
        val hits = evaluated.count { rec ->
            val predictedDir = dominantDirection(rec)
            predictedDir == rec.outcomeStatus
        }
        val accuracyPct = (hits.toDouble() / evaluated.size.toDouble()) * 100.0
        val mae = evaluated.mapNotNull { it.absError }.average()
        val rmse = sqrt(evaluated.mapNotNull { it.squaredError }.average())

        // Reliability Calibration Curve across dominant-prediction confidence bins
        val binSpecs = listOf(
            "0–35%" to (0.0..0.35),
            "35–55%" to (0.35..0.55),
            "55–75%" to (0.55..0.75),
            "75–100%" to (0.75..1.01)
        )
        val curve = binSpecs.mapNotNull { (label, range) ->
            val inBin = evaluated.filter { rec ->
                val maxP = max(rec.pBullish, max(rec.pBearish, rec.pNeutral))
                maxP >= range.start && maxP < range.endInclusive
            }
            if (inBin.isEmpty()) null else {
                val avgP = inBin.map { max(it.pBullish, max(it.pBearish, it.pNeutral)) }.average() * 100.0
                val obsFreq = (inBin.count { dominantDirection(it) == it.outcomeStatus }.toDouble() / inBin.size) * 100.0
                CalibrationBinPoint(label, inBin.size, avgP, obsFreq)
            }
        }

        val byHorizon = evaluated.groupBy { it.horizonCode }.map { (hCode, list) ->
            val acc = (list.count { dominantDirection(it) == it.outcomeStatus }.toDouble() / list.size) * 100.0
            val b = list.mapNotNull { it.multiClassBrier }.average()
            val maePct = list.mapNotNull { rec ->
                val ae = rec.absError ?: return@mapNotNull null
                if (rec.referencePrice > 0.0) (ae / rec.referencePrice) * 100.0 else null
            }.takeIf { it.isNotEmpty() }?.average()
            QuantumPerformanceBreakdown(hCode, list.size, acc, b, maePct)
        }

        val byRegime = evaluated.groupBy { it.regime }.map { (reg, list) ->
            val acc = (list.count { dominantDirection(it) == it.outcomeStatus }.toDouble() / list.size) * 100.0
            val b = list.mapNotNull { it.multiClassBrier }.average()
            val maePct = list.mapNotNull { rec ->
                val ae = rec.absError ?: return@mapNotNull null
                if (rec.referencePrice > 0.0) (ae / rec.referencePrice) * 100.0 else null
            }.takeIf { it.isNotEmpty() }?.average()
            QuantumPerformanceBreakdown(reg, list.size, acc, b, maePct)
        }

        return QuantumCalibrationDashboard(
            totalRecords = records.size,
            evaluatedRecords = evaluated.size,
            pendingRecords = pending,
            brierScore = brier,
            logLoss = logLoss,
            directionalAccuracyPct = accuracyPct,
            maeAbsolute = mae,
            rmseAbsolute = rmse,
            calibrationCurve = curve,
            byHorizon = byHorizon,
            byRegime = byRegime,
            statusNote = "Dinilai daripada ${evaluated.size} ramalan kekal (tanpa pengubahan rekod lama)."
        )
    }

    private fun dominantDirection(rec: QuantumForecastEntity): String = when {
        rec.pBullish >= rec.pBearish && rec.pBullish >= rec.pNeutral -> "BULLISH"
        rec.pBearish >= rec.pBullish && rec.pBearish >= rec.pNeutral -> "BEARISH"
        else -> "NEUTRAL"
    }

    private fun percentile(sortedValues: List<Double>, p: Double): Double {
        if (sortedValues.isEmpty()) return 0.0
        if (sortedValues.size == 1) return sortedValues.first()
        val idx = (p.coerceIn(0.0, 1.0) * (sortedValues.size - 1))
        val lo = idx.toInt()
        val hi = (lo + 1).coerceAtMost(sortedValues.lastIndex)
        val frac = idx - lo
        return sortedValues[lo] + (sortedValues[hi] - sortedValues[lo]) * frac
    }
}
