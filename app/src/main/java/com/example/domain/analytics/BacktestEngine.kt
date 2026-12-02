package com.example.domain.analytics

import com.example.data.model.BacktestConfig
import com.example.data.model.BacktestResult
import com.example.data.model.OhlcvCandle
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Chronological walk-forward backtest engine (GEN9 Section 56 & 134).
 * Prevents lookahead bias by evaluating signals strictly on closed candle i
 * and executing hypothetical fills at candle i+1 open with fees & slippage.
 */
object BacktestEngine {

    fun runWalkForward(
        rawCandles: List<OhlcvCandle>,
        config: BacktestConfig,
        totalTrialsEvaluated: Int = 1
    ): BacktestResult {
        val candles = rawCandles.filter { it.isClosed }.sortedBy { it.openTimeUtcMs }
        val expId = "EXP-" + UUID.randomUUID().toString().take(8).uppercase()

        if (candles.size < config.slowEma + 25) {
            return BacktestResult(
                experimentId = expId,
                pair = config.pair,
                timeframe = config.timeframe,
                totalCandles = candles.size,
                trainCandles = 0,
                testCandles = 0,
                totalTrades = 0,
                winCount = 0,
                lossCount = 0,
                grossReturnPct = 0.0,
                netReturnPct = 0.0,
                buyAndHoldReturnPct = 0.0,
                maxDrawdownPct = 0.0,
                profitFactor = 0.0,
                sharpeWithCaveat = 0.0,
                totalFeesPaidMyr = 0.0,
                totalSlippagePaidMyr = 0.0,
                passedOutOfSampleGate = false,
                rejectionReason = "Sampel tidak mencukupi (${candles.size} lilin). Perlukan sekurang-kurangnya ${config.slowEma + 25} lilin.",
                caveatNote = "Keputusan ditolak oleh pintu kualiti saiz sampel.",
                embargoSkippedCandles = 0,
                totalTrialsEvaluated = totalTrialsEvaluated
            )
        }

        val splitIndex = (candles.size * config.trainSplitRatio).toInt().coerceIn(config.slowEma + 5, candles.size - 12)
        val embargo = config.embargoCandles.coerceIn(0, 20)
        val testStartIndex = (splitIndex + embargo).coerceAtMost(candles.size - 8)
        val embargoSkipped = (testStartIndex - splitIndex).coerceAtLeast(0)

        val closes = candles.map { it.close }
        val fastEmaSeries = IndicatorEngine.emaSeries(closes, config.fastEma)
        val slowEmaSeries = IndicatorEngine.emaSeries(closes, config.slowEma)

        // Evaluate strictly on the untouched chronological OUT-OF-SAMPLE holdout after embargo [testStartIndex .. end)
        var cash = config.initialCapitalMyr
        var positionUnits = 0.0
        var entryPrice = 0.0
        var grossPnl = 0.0
        var totalFees = 0.0
        var totalSlippage = 0.0
        var winCount = 0
        var lossCount = 0
        var grossWins = 0.0
        var grossLosses = 0.0
        var peakEquity = config.initialCapitalMyr
        var maxDrawdownPct = 0.0
        val equityReturns = mutableListOf<Double>()
        var prevEquity = config.initialCapitalMyr

        val feeRate = config.feeBps / 10_000.0
        val slipRate = config.slippageBps / 10_000.0

        for (i in testStartIndex until candles.size - 1) {
            val fast = fastEmaSeries.getOrNull(i) ?: Double.NaN
            val slow = slowEmaSeries.getOrNull(i) ?: Double.NaN
            val rsi = IndicatorEngine.rsi14(closes.subList(0, i + 1)) ?: 50.0
            val nextOpen = candles[i + 1].open

            if (!fast.isNaN() && !slow.isNaN()) {
                // Entry condition evaluated on closed candle i -> executed at i+1 open
                if (positionUnits == 0.0 && fast > slow && rsi <= config.rsiBuyMax) {
                    val execPrice = nextOpen * (1.0 + slipRate)
                    val slippageCost = (nextOpen * slipRate) * (cash / execPrice)
                    val fee = cash * feeRate
                    val deployable = (cash - fee).coerceAtLeast(0.0)
                    positionUnits = deployable / execPrice
                    entryPrice = execPrice
                    totalFees += fee
                    totalSlippage += slippageCost
                    cash = 0.0
                } else if (positionUnits > 0.0 && fast < slow) {
                    // Exit condition evaluated on closed candle i -> executed at i+1 open
                    val execPrice = nextOpen * (1.0 - slipRate)
                    val grossProceeds = positionUnits * nextOpen
                    val proceedsAfterSlip = positionUnits * execPrice
                    val slippageCost = grossProceeds - proceedsAfterSlip
                    val fee = proceedsAfterSlip * feeRate
                    val netProceeds = (proceedsAfterSlip - fee).coerceAtLeast(0.0)
                    val tradeGross = (nextOpen - entryPrice) * positionUnits
                    val tradeNet = netProceeds - (positionUnits * entryPrice)

                    grossPnl += tradeGross
                    if (tradeNet >= 0) {
                        winCount++
                        grossWins += tradeNet
                    } else {
                        lossCount++
                        grossLosses += abs(tradeNet)
                    }
                    totalFees += fee
                    totalSlippage += slippageCost
                    cash = netProceeds
                    positionUnits = 0.0
                }
            }

            val markEquity = cash + positionUnits * candles[i + 1].close
            if (markEquity > peakEquity) peakEquity = markEquity
            val dd = if (peakEquity > 0) ((peakEquity - markEquity) / peakEquity) * 100.0 else 0.0
            maxDrawdownPct = max(maxDrawdownPct, dd)

            if (prevEquity > 0) {
                equityReturns.add((markEquity - prevEquity) / prevEquity)
            }
            prevEquity = markEquity
        }

        // Mark-to-market at end of holdout window
        val finalEquity = cash + positionUnits * candles.last().close
        val netReturnPct = ((finalEquity - config.initialCapitalMyr) / config.initialCapitalMyr) * 100.0
        val grossReturnPct = ((finalEquity + totalFees + totalSlippage - config.initialCapitalMyr) / config.initialCapitalMyr) * 100.0

        val bnhStart = candles[testStartIndex].open
        val bnhEnd = candles.last().close
        val buyAndHoldPct = if (bnhStart > 0) ((bnhEnd - bnhStart) / bnhStart) * 100.0 else 0.0

        val profitFactor = if (grossLosses > 0.0) grossWins / grossLosses else if (grossWins > 0.0) 9.99 else 0.0
        val sharpe = computeAnnualizedSharpe(equityReturns, config.timeframe.lunoSeconds)

        val totalTrades = winCount + lossCount
        val rejection = when {
            totalTrades < 3 -> "Bilangan dagangan luar sampel terlalu rendah ($totalTrades). Tidak cukup signifikan."
            netReturnPct < 0.0 -> "Pulangan bersih luar sampel negatif (%.2f%%) selepas yuran & gelinciran.".format(netReturnPct)
            netReturnPct < buyAndHoldPct && maxDrawdownPct > 15.0 -> "Gagal mengatasi penanda aras Beli & Simpan dengan risiko drawdown tinggi."
            else -> null
        }

        return BacktestResult(
            experimentId = expId,
            pair = config.pair,
            timeframe = config.timeframe,
            totalCandles = candles.size,
            trainCandles = splitIndex,
            testCandles = candles.size - testStartIndex,
            totalTrades = totalTrades,
            winCount = winCount,
            lossCount = lossCount,
            grossReturnPct = grossReturnPct,
            netReturnPct = netReturnPct,
            buyAndHoldReturnPct = buyAndHoldPct,
            maxDrawdownPct = maxDrawdownPct,
            profitFactor = profitFactor,
            sharpeWithCaveat = sharpe,
            totalFeesPaidMyr = totalFees,
            totalSlippagePaidMyr = totalSlippage,
            passedOutOfSampleGate = rejection == null,
            rejectionReason = rejection,
            caveatNote = "Simulasi penyelidikan (embargo $embargoSkipped lilin, percubaan #$totalTrialsEvaluated). Tiada kebocoran masa depan (eksekusi i+1 open).",
            embargoSkippedCandles = embargoSkipped,
            totalTrialsEvaluated = totalTrialsEvaluated
        )
    }

    private fun computeAnnualizedSharpe(returns: List<Double>, periodSeconds: Int): Double {
        if (returns.size < 5) return 0.0
        val mean = returns.average()
        val variance = returns.sumOf { (it - mean).pow(2) } / returns.size
        val std = sqrt(variance)
        if (std <= 1e-9) return 0.0
        val periodsPerYear = (365.0 * 24.0 * 3600.0) / periodSeconds.toDouble()
        return (mean / std) * sqrt(periodsPerYear)
    }
}
