package com.example.domain.analytics

import com.example.data.model.DataQualityState
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketRegime
import com.example.data.model.NewsItem
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.SetupScoreBreakdown
import com.example.data.model.SetupScoreComponent

/**
 * Formal Setup-Quality Score 0-100 (GEN9 Section 54).
 * Explicitly a research-priority score, NOT a probability of profit.
 */
object SetupScoringEngine {

    fun evaluate(
        indicators: IndicatorSnapshot?,
        orderBook: OrderBookSnapshot?,
        news: List<NewsItem>,
        higherTimeframeAligned: Boolean?,
        dataQuality: DataQualityState
    ): SetupScoreBreakdown {
        val components = mutableListOf<SetupScoreComponent>()

        // 1. Market structure & trend alignment (20 pts)
        if (indicators != null) {
            val pts = when (indicators.regime) {
                MarketRegime.TRENDING_UP, MarketRegime.TRENDING_DOWN -> 16.0
                MarketRegime.RANGE_BOUND -> 11.0
                MarketRegime.HIGH_VOLATILITY_TRANSITION -> 8.0
                MarketRegime.MIXED_UNCERTAIN -> 6.0
                MarketRegime.LOW_LIQUIDITY -> 3.0
            }
            components.add(
                SetupScoreComponent(
                    nameBm = "Struktur & Aliran Pasaran",
                    nameEn = "Market Structure & Trend",
                    maxPoints = 20,
                    awardedPoints = pts,
                    evidenceNote = indicators.structureSummary,
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Struktur & Aliran Pasaran", "Market Structure & Trend", 20, null, "Tiada data lilin", false))
        }

        // 2. Location & zone quality (15 pts)
        if (indicators?.supportZoneHigh != null && indicators.resistanceZoneLow != null) {
            val close = indicators.latestClose
            val nearSupport = close <= indicators.supportZoneHigh * 1.015
            val nearResistance = close >= indicators.resistanceZoneLow * 0.985
            val pts = if (nearSupport || nearResistance) 12.5 else 7.5
            components.add(
                SetupScoreComponent(
                    nameBm = "Lokasi & Kualiti Zon S/R",
                    nameEn = "Location & Zone Quality",
                    maxPoints = 15,
                    awardedPoints = pts,
                    evidenceNote = if (nearSupport) "Berhampiran zon sokongan terukur" else if (nearResistance) "Berhampiran zon rintangan terukur" else "Di tengah julat",
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Lokasi & Kualiti Zon S/R", "Location & Zone Quality", 15, null, "Zon belum terbentuk", false))
        }

        // 3. Momentum & volatility context (10 pts)
        if (indicators?.rsi14 != null && indicators.atr14 != null) {
            val rsi = indicators.rsi14
            val pts = when {
                rsi in 40.0..65.0 -> 8.0
                rsi in 30.0..40.0 || rsi in 65.0..75.0 -> 6.0
                else -> 4.5
            }
            components.add(
                SetupScoreComponent(
                    nameBm = "Momentum & Volatiliti (RSI/ATR)",
                    nameEn = "Momentum & Volatility",
                    maxPoints = 10,
                    awardedPoints = pts,
                    evidenceNote = "RSI(14)=%.1f | Penunjuk berkaitan tidak dikira berganda".format(rsi),
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Momentum & Volatiliti", "Momentum & Volatility", 10, null, "Data pemanasan tidak cukup", false))
        }

        // 4. Volume & liquidity confirmation (15 pts)
        if (indicators?.vwap != null && indicators.obv != null) {
            val aboveVwap = indicators.latestClose >= indicators.vwap
            val pts = if (aboveVwap) 11.0 else 8.5
            components.add(
                SetupScoreComponent(
                    nameBm = "Pengesahan Volum & VWAP",
                    nameEn = "Volume & Liquidity Context",
                    maxPoints = 15,
                    awardedPoints = pts,
                    evidenceNote = if (aboveVwap) "Harga di atas VWAP" else "Harga di bawah VWAP",
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Pengesahan Volum & VWAP", "Volume & Liquidity Context", 15, null, "Data volum tiada", false))
        }

        // 5. Order-flow / Orderbook snapshot (10 pts)
        if (orderBook != null && orderBook.stateLabel == "VALID") {
            val spreadOk = orderBook.spreadBps < 45.0
            val pts = if (spreadOk) 8.5 else 4.0
            components.add(
                SetupScoreComponent(
                    nameBm = "Buku Pesanan & Spread Luno",
                    nameEn = "Order-Book & Spread",
                    maxPoints = 10,
                    awardedPoints = pts,
                    evidenceNote = "Spread %.1f bps | Imbangan %.2f".format(orderBook.spreadBps, orderBook.imbalanceRatio),
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Buku Pesanan & Spread Luno", "Order-Book & Spread", 10, null, "Snapshot buku pesanan tiada/tidak sah", false))
        }

        // 6. Verified news / catalyst context (10 pts)
        if (news.isNotEmpty()) {
            val cleanVerified = news.count { !it.injectionFlagged }
            val pts = if (cleanVerified >= 3) 7.5 else 5.0
            components.add(
                SetupScoreComponent(
                    nameBm = "Konteks Berita & Pemangkin",
                    nameEn = "Catalyst & News Context",
                    maxPoints = 10,
                    awardedPoints = pts,
                    evidenceNote = "$cleanVerified item berita ditapis (sentimen bukan isyarat automatik)",
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Konteks Berita & Pemangkin", "Catalyst & News Context", 10, null, "Tiada suapan berita semasa", false))
        }

        // 7. Multi-timeframe alignment (10 pts)
        if (higherTimeframeAligned != null) {
            val pts = if (higherTimeframeAligned) 8.5 else 4.0
            components.add(
                SetupScoreComponent(
                    nameBm = "Keselarasan Pelbagai Tempoh",
                    nameEn = "Multi-Timeframe Agreement",
                    maxPoints = 10,
                    awardedPoints = pts,
                    evidenceNote = if (higherTimeframeAligned) "Selari dengan rangka masa lebih tinggi" else "Konflik dengan rangka masa lebih tinggi",
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Keselarasan Pelbagai Tempoh", "Multi-Timeframe Agreement", 10, null, "Rangka masa tinggi belum dimuat", false))
        }

        // 8. Risk/reward geometry & invalidation clarity (10 pts)
        if (indicators?.atr14 != null && indicators.supportZoneLow != null) {
            components.add(
                SetupScoreComponent(
                    nameBm = "Kejelasan Pembatalan & Risiko",
                    nameEn = "Risk & Invalidation Clarity",
                    maxPoints = 10,
                    awardedPoints = 8.0,
                    evidenceNote = "Tahap pembatalan berasaskan ATR ditakrifkan",
                    available = true
                )
            )
        } else {
            components.add(SetupScoreComponent("Kejelasan Pembatalan & Risiko", "Risk & Invalidation Clarity", 10, null, "Parameter pembatalan tiada", false))
        }

        val availableWeight = components.filter { it.available }.sumOf { it.maxPoints }
        val awardedSum = components.mapNotNull { it.awardedPoints }.sum()
        val coveragePct = availableWeight.toDouble()
        val isIncomplete = coveragePct < 70.0 || dataQuality == DataQualityState.INVALID || dataQuality == DataQualityState.UNAVAILABLE

        val normalizedScore = if (availableWeight > 0) {
            (awardedSum / availableWeight.toDouble()) * 100.0
        } else 0.0

        val cappedScore = if (dataQuality == DataQualityState.STALE || dataQuality == DataQualityState.CONFLICTED) {
            minOf(normalizedScore, 45.0)
        } else {
            normalizedScore
        }

        return SetupScoreBreakdown(
            totalScore = cappedScore,
            maxPossibleAvailable = availableWeight,
            coveragePercent = coveragePct,
            isIncomplete = isIncomplete,
            components = components,
            disclaimer = "Skor Keutamaan Penyelidikan (0-100) BUKAN kebarangkalian keuntungan."
        )
    }
}
