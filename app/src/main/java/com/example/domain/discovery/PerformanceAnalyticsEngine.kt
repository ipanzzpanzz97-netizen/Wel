package com.example.domain.discovery

import com.example.data.local.PaperSignalEntity
import com.example.data.model.PerformanceBreakdownRow
import com.example.data.model.PerformanceDashboardSummary
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

/**
 * Paper Signal Evaluator & Performance Dashboard Calculator (GEN9.1 Sec 162 & 163).
 */
object PerformanceAnalyticsEngine {

    data class SignalEvaluationOutcome(
        val status: String,
        val evaluatedPrice: Double?,
        val netReturnPctAfterCosts: Double?,
        val brierScore: Double?,
        val logLoss: Double?
    )

    fun evaluateSignal(
        signal: PaperSignalEntity,
        currentPrice: Double?,
        roundTripCostBps: Double = 95.0 // 50 bps fees + 30 bps slippage + 15 bps est. spread
    ): SignalEvaluationOutcome {
        if (currentPrice == null || currentPrice <= 0.0 || signal.referencePrice <= 0.0) {
            return SignalEvaluationOutcome("EXPIRED_UNAVAILABLE", null, null, null, null)
        }

        val isBearish = signal.classification == "SELL_REDUCE_CANDIDATE"
        val rawReturnPct = if (isBearish) {
            ((signal.referencePrice - currentPrice) / signal.referencePrice) * 100.0
        } else {
            ((currentPrice - signal.referencePrice) / signal.referencePrice) * 100.0
        }
        val netReturnPct = rawReturnPct - (roundTripCostBps / 100.0)

        val invalidated = if (isBearish) {
            currentPrice >= signal.invalidationPrice
        } else {
            currentPrice <= signal.invalidationPrice
        }
        val hit = if (isBearish) {
            !invalidated && currentPrice <= signal.targetPrice
        } else {
            !invalidated && currentPrice >= signal.targetPrice
        }

        val status = when {
            invalidated -> "INVALIDATED"
            hit -> "HIT"
            else -> "MISSED"
        }

        val y = if (status == "HIT") 1.0 else 0.0
        val brier = signal.validatedProbability?.let { p ->
            (p.coerceIn(0.0, 1.0) - y).pow(2)
        }
        val logLoss = signal.validatedProbability?.let { rawP ->
            val p = rawP.coerceIn(1e-6, 1.0 - 1e-6)
            -(y * ln(p) + (1.0 - y) * ln(1.0 - p))
        }

        return SignalEvaluationOutcome(
            status = status,
            evaluatedPrice = currentPrice,
            netReturnPctAfterCosts = netReturnPct,
            brierScore = brier,
            logLoss = logLoss
        )
    }

    fun summarizeDashboard(signals: List<PaperSignalEntity>): PerformanceDashboardSummary {
        val evaluated = signals
            .filter { it.outcomeStatus in setOf("HIT", "MISSED", "INVALIDATED") }
            .sortedBy { it.timestampUtcMs }
        val pendingCount = signals.count { it.outcomeStatus == "PENDING" }

        if (evaluated.isEmpty()) {
            return PerformanceDashboardSummary(
                totalSignals = signals.size,
                evaluatedSignals = 0,
                pendingSignals = pendingCount,
                winRatePct = null,
                averageGainPct = null,
                averageLossPct = null,
                profitFactor = null,
                maxDrawdownPct = null,
                brierScore = null,
                logLoss = null,
                calibrationError = null,
                falsePositiveRatePct = null,
                byCoin = emptyList(),
                byRegime = emptyList(),
                evaluationPeriodNote = if (signals.isEmpty()) "Tiada rekod signal kertas lagi." else "$pendingCount signal menunggu tamat tempoh.",
                costAssumptionNote = "Termasuk andaian kos yuran + spread + gelinciran (~95 bps pusingan).",
                statusNote = "DATA PENILAIAN TIDAK MENCUKUPI (<1 signal selesai dinilai)."
            )
        }

        val wins = evaluated.filter { it.outcomeStatus == "HIT" }
        val losses = evaluated.filter { it.outcomeStatus != "HIT" }

        val winRatePct = (wins.size.toDouble() / evaluated.size.toDouble()) * 100.0
        val falsePositiveRatePct = (losses.size.toDouble() / evaluated.size.toDouble()) * 100.0

        val positiveReturns = evaluated.mapNotNull { it.netReturnPctAfterCosts }.filter { it > 0.0 }
        val negativeReturns = evaluated.mapNotNull { it.netReturnPctAfterCosts }.filter { it < 0.0 }

        val avgGainPct = if (positiveReturns.isNotEmpty()) positiveReturns.average() else null
        val avgLossPct = if (negativeReturns.isNotEmpty()) negativeReturns.average() else null

        val grossWins = positiveReturns.sum()
        val grossLosses = negativeReturns.sumOf { abs(it) }
        val profitFactor = when {
            grossLosses > 0.0 -> grossWins / grossLosses
            grossWins > 0.0 -> 9.99
            else -> 0.0
        }

        // Cumulative equity curve & max drawdown over chronological signals
        var equity = 100.0
        var peak = 100.0
        var maxDd = 0.0
        for (sig in evaluated) {
            val ret = sig.netReturnPctAfterCosts ?: 0.0
            equity *= (1.0 + (ret / 100.0)).coerceAtLeast(0.01)
            if (equity > peak) peak = equity
            val dd = if (peak > 0.0) ((peak - equity) / peak) * 100.0 else 0.0
            maxDd = max(maxDd, dd)
        }

        val probPaired = evaluated.filter { it.validatedProbability != null }
        val avgBrier = probPaired.mapNotNull { it.brierScore }.takeIf { it.isNotEmpty() }?.average()
        val avgLogLoss = probPaired.mapNotNull { it.logLoss }.takeIf { it.isNotEmpty() }?.average()
        val calError = if (probPaired.isNotEmpty()) {
            val meanP = probPaired.mapNotNull { it.validatedProbability }.average()
            val meanY = probPaired.count { it.outcomeStatus == "HIT" }.toDouble() / probPaired.size.toDouble()
            abs(meanP - meanY)
        } else null

        val byCoin = evaluated.groupBy { it.coin }.map { (coin, list) ->
            val hitCount = list.count { it.outcomeStatus == "HIT" }
            PerformanceBreakdownRow(
                label = coin,
                sampleSize = list.size,
                winRatePct = (hitCount.toDouble() / list.size.toDouble()) * 100.0,
                avgReturnPct = list.mapNotNull { it.netReturnPctAfterCosts }.takeIf { it.isNotEmpty() }?.average(),
                brierScore = list.mapNotNull { it.brierScore }.takeIf { it.isNotEmpty() }?.average()
            )
        }.sortedByDescending { it.sampleSize }

        val byRegime = evaluated.groupBy { it.regime }.map { (regime, list) ->
            val hitCount = list.count { it.outcomeStatus == "HIT" }
            PerformanceBreakdownRow(
                label = regime,
                sampleSize = list.size,
                winRatePct = (hitCount.toDouble() / list.size.toDouble()) * 100.0,
                avgReturnPct = list.mapNotNull { it.netReturnPctAfterCosts }.takeIf { it.isNotEmpty() }?.average(),
                brierScore = list.mapNotNull { it.brierScore }.takeIf { it.isNotEmpty() }?.average()
            )
        }.sortedByDescending { it.sampleSize }

        return PerformanceDashboardSummary(
            totalSignals = signals.size,
            evaluatedSignals = evaluated.size,
            pendingSignals = pendingCount,
            winRatePct = winRatePct,
            averageGainPct = avgGainPct,
            averageLossPct = avgLossPct,
            profitFactor = profitFactor,
            maxDrawdownPct = maxDd,
            brierScore = avgBrier,
            logLoss = avgLogLoss,
            calibrationError = calError,
            falsePositiveRatePct = falsePositiveRatePct,
            byCoin = byCoin,
            byRegime = byRegime,
            evaluationPeriodNote = "${evaluated.size} dinilai daripada ${signals.size} signal kekal ($pendingCount menunggu)",
            costAssumptionNote = "Pulangan bersih selepas anggaran yuran, spread dan gelinciran. Signal gagal kekal disimpan.",
            statusNote = if (evaluated.size < 10) {
                "Sampel masih kecil (${evaluated.size} signal dinilai) — keputusan belum signifikan secara statistik."
            } else {
                "Prestasi dinilai daripada ${evaluated.size} signal kekal tanpa pemadaman rekod gagal."
            }
        )
    }
}
