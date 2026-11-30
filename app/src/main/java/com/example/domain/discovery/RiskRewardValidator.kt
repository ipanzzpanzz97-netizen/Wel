package com.example.domain.discovery

import com.example.data.model.RiskRewardValidation
import com.example.data.model.UserScanConfig
import kotlin.math.abs

/**
 * Risk-Reward Validation Engine (GEN9.1 Sec 156).
 * Includes round-trip fees, bid-ask spread, volatility-adjusted slippage,
 * liquidity checks, and invalidation feasibility.
 */
object RiskRewardValidator {

    fun validate(
        entryPrice: Double,
        targetPrice: Double,
        invalidationPrice: Double,
        spreadBps: Double,
        estimatedLiquidityMyr: Double,
        atrPct: Double?,
        config: UserScanConfig
    ): RiskRewardValidation {
        if (entryPrice <= 0.0 || targetPrice <= 0.0 || invalidationPrice <= 0.0) {
            return RiskRewardValidation(
                entryLow = entryPrice,
                entryHigh = entryPrice,
                targetPrice = targetPrice,
                invalidationLevel = invalidationPrice,
                grossRewardPct = 0.0,
                riskPct = 0.0,
                estimatedFeeBps = config.takerFeeBps * 2.0,
                estimatedSpreadBps = spreadBps,
                estimatedSlippageBps = config.baseSlippageBps * 2.0,
                netRewardToRiskRatio = 0.0,
                estimatedLiquidityMyr = estimatedLiquidityMyr,
                passed = false,
                rejectionReason = "Harga rujukan, sasaran atau paras batal tidak sah."
            )
        }

        val entryBandHalf = entryPrice * ((spreadBps.coerceAtLeast(5.0) / 10_000.0) * 0.5).coerceIn(0.001, 0.006)
        val entryLow = (entryPrice - entryBandHalf).coerceAtLeast(0.0)
        val entryHigh = entryPrice + entryBandHalf

        val grossRewardPct = (abs(targetPrice - entryPrice) / entryPrice) * 100.0
        val riskPct = (abs(entryPrice - invalidationPrice) / entryPrice) * 100.0

        val roundTripFeeBps = config.takerFeeBps * 2.0
        val volPenaltyBps = if (atrPct != null && atrPct > 2.5) (atrPct - 2.5) * 8.0 else 0.0
        val liqPenaltyBps = if (estimatedLiquidityMyr < config.minLiquidityMyr * 2.0) 10.0 else 0.0
        val roundTripSlippageBps = (config.baseSlippageBps * 2.0) + volPenaltyBps + liqPenaltyBps

        val totalCostPct = (roundTripFeeBps + spreadBps + roundTripSlippageBps) / 100.0
        val netRewardPct = grossRewardPct - totalCostPct
        val effectiveRiskPct = riskPct + (totalCostPct * 0.5)
        val netRr = if (effectiveRiskPct > 0.0) netRewardPct / effectiveRiskPct else 0.0

        val maxAllowedSpread = config.maxAcceptableSpreadBps * config.riskTolerance.maxSpreadMultiplier
        val minRequiredRr = config.riskTolerance.minNetRiskReward

        val rejectionReason = when {
            estimatedLiquidityMyr < config.minLiquidityMyr ->
                "Kecairan 24j (%.0f MYR) di bawah had minimum (%.0f MYR).".format(estimatedLiquidityMyr, config.minLiquidityMyr)
            spreadBps > maxAllowedSpread ->
                "Spread semasa (%.1f bps) melebihi had maksimum (%.1f bps).".format(spreadBps, maxAllowedSpread)
            riskPct < 0.35 ->
                "Jarak paras batal terlalu sempit (%.2f%%) untuk pelaksanaan realistik.".format(riskPct)
            netRewardPct <= 0.0 ->
                "Ganjaran kasar (%.2f%%) tidak menutup kos yuran + spread + gelinciran (%.2f%%).".format(grossRewardPct, totalCostPct)
            netRr < minRequiredRr ->
                "Nisbah R:R bersih (%.2f:1) di bawah keperluan toleransi risiko (%.2f:1).".format(netRr, minRequiredRr)
            else -> null
        }

        return RiskRewardValidation(
            entryLow = entryLow,
            entryHigh = entryHigh,
            targetPrice = targetPrice,
            invalidationLevel = invalidationPrice,
            grossRewardPct = grossRewardPct,
            riskPct = riskPct,
            estimatedFeeBps = roundTripFeeBps,
            estimatedSpreadBps = spreadBps,
            estimatedSlippageBps = roundTripSlippageBps,
            netRewardToRiskRatio = netRr.coerceAtLeast(0.0),
            estimatedLiquidityMyr = estimatedLiquidityMyr,
            passed = rejectionReason == null,
            rejectionReason = rejectionReason
        )
    }
}
