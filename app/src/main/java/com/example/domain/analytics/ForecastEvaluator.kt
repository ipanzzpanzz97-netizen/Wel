package com.example.domain.analytics

import com.example.data.local.ForecastEntity
import kotlin.math.pow

data class CalibrationSummary(
    val totalForecasts: Int,
    val evaluatedCount: Int,
    val pendingCount: Int,
    val hitCount: Int,
    val missedOrInvalidatedCount: Int,
    val directionalAccuracyPct: Double?,
    val averageBrierScore: Double?,
    val statusNote: String
)

/**
 * Evaluates expired forecasts against real market prices without rewriting original records (GEN9 Sec 125-126).
 */
object ForecastEvaluator {

    fun evaluateOutcome(
        forecast: ForecastEntity,
        currentPrice: Double?
    ): Triple<String, Double?, Double?> {
        if (currentPrice == null || currentPrice <= 0.0) {
            return Triple("EXPIRED_UNAVAILABLE", null, null)
        }
        val hit = when (forecast.direction) {
            "BULLISH" -> currentPrice >= forecast.targetThresholdPrice && currentPrice > forecast.invalidationPrice
            "BEARISH" -> currentPrice <= forecast.targetThresholdPrice && currentPrice < forecast.invalidationPrice
            else -> {
                val band = forecast.referencePrice * 0.025
                kotlin.math.abs(currentPrice - forecast.referencePrice) <= band
            }
        }
        val invalidated = when (forecast.direction) {
            "BULLISH" -> currentPrice <= forecast.invalidationPrice
            "BEARISH" -> currentPrice >= forecast.invalidationPrice
            else -> false
        }
        val status = when {
            invalidated -> "INVALIDATED"
            hit -> "HIT"
            else -> "MISSED"
        }
        val y = if (hit && !invalidated) 1.0 else 0.0
        val brier = forecast.probabilityCalibrated?.let { p ->
            (p.coerceIn(0.0, 1.0) - y).pow(2)
        }
        return Triple(status, currentPrice, brier)
    }

    fun summarize(forecasts: List<ForecastEntity>): CalibrationSummary {
        val evaluated = forecasts.filter { it.outcomeStatus in setOf("HIT", "MISSED", "INVALIDATED") }
        val pending = forecasts.count { it.outcomeStatus == "PENDING" }
        val hits = evaluated.count { it.outcomeStatus == "HIT" }
        val missed = evaluated.count { it.outcomeStatus == "MISSED" || it.outcomeStatus == "INVALIDATED" }
        val briers = evaluated.mapNotNull { it.brierScore }

        val acc = if (evaluated.size >= 3) (hits.toDouble() / evaluated.size) * 100.0 else null
        val avgBrier = if (briers.size >= 3) briers.average() else null
        val note = if (evaluated.size < 3) {
            "DATA PENILAIAN TIDAK MENCUKUPI (<3 ramalan tamat tempoh dinilai)."
        } else {
            "Dinilai daripada ${evaluated.size} ramalan kekal (termasuk gagal/batal)."
        }

        return CalibrationSummary(
            totalForecasts = forecasts.size,
            evaluatedCount = evaluated.size,
            pendingCount = pending,
            hitCount = hits,
            missedOrInvalidatedCount = missed,
            directionalAccuracyPct = acc,
            averageBrierScore = avgBrier,
            statusNote = note
        )
    }
}
