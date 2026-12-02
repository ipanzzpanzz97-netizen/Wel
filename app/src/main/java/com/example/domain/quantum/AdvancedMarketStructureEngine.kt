package com.example.domain.quantum

import com.example.data.model.AdvancedMarketFactors
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.EvidenceClaim
import com.example.data.model.EvidenceTag
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketTrade
import com.example.data.model.NewsIntelItemAssessment
import com.example.data.model.NewsIntelligenceReport
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PublisherTrustTier
import com.example.domain.analytics.IndicatorEngine
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Advanced Market Structure, Cross-Asset Correlation & News Intelligence Engine
 * (Quantum Forecast Engine Sections 5, 6 & 12).
 */
object AdvancedMarketStructureEngine {

    private const val UNAVAILABLE = "[UNAVAILABLE]"

    fun analyzeMarketFactors(
        pair: String,
        primaryCandles: List<OhlcvCandle>,
        indicators: IndicatorSnapshot?,
        orderBook: OrderBookSnapshot?,
        recentTrades: List<MarketTrade>,
        btcCandles: List<OhlcvCandle>,
        crossAssetCandles: List<OhlcvCandle>,
        crossAssetLabel: String = "ETHMYR"
    ): AdvancedMarketFactors {
        val closed = primaryCandles.filter { it.isClosed }.sortedBy { it.openTimeUtcMs }
        val (bos, choch) = detectBosAndChoch(closed)
        val (sweep, falseBreak) = detectLiquiditySweepAndFalseBreakout(closed)
        val poc = computeVolumeProfilePoc(closed)

        val obImbalance = orderBook?.let {
            "%+.2f (${it.stateLabel})".format(it.imbalanceRatio)
        } ?: "$UNAVAILABLE (Buku pesanan Luno tiada)"

        val spreadText = orderBook?.let {
            "%.1f bps".format(it.spreadBps)
        } ?: "$UNAVAILABLE (Spread buku pesanan tiada)"

        val volDeltaText = if (recentTrades.isNotEmpty()) {
            val buyVol = recentTrades.filter { it.isBuy }.sumOf { it.volume }
            val sellVol = recentTrades.filter { !it.isBuy }.sumOf { it.volume }
            val delta = buyVol - sellVol
            "%+.4f unit (${recentTrades.size} dagangan terkini)".format(delta)
        } else {
            "$UNAVAILABLE (Pita dagangan tidak tersedia)"
        }

        val btcCorr = if (pair.startsWith("XBT") || pair.startsWith("BTC")) {
            "1.00 (Aset rujukan BTC)"
        } else {
            computeRolling4HReturnCorrelation(closed, btcCandles)?.let {
                "%.2f (%s • 4J)".format(it, if (it > 0.6) "Korelasi positif tinggi" else if (it < -0.3) "Songsang" else "Sederhana/Rendah")
            } ?: "$UNAVAILABLE (Sejarah padanan 4J BTC tidak cukup)"
        }

        val crossCorr = if (pair == crossAssetLabel) {
            "1.00 (Aset rujukan $crossAssetLabel)"
        } else {
            computeRolling4HReturnCorrelation(closed, crossAssetCandles)?.let {
                "%.2f vs $crossAssetLabel (4J)".format(it)
            } ?: "$UNAVAILABLE (Sejarah padanan 4J $crossAssetLabel tidak cukup)"
        }

        val supportText = if (indicators?.supportZoneLow != null && indicators.supportZoneHigh != null) {
            "%,.2f – %,.2f".format(indicators.supportZoneLow, indicators.supportZoneHigh)
        } else UNAVAILABLE

        val resistanceText = if (indicators?.resistanceZoneLow != null && indicators.resistanceZoneHigh != null) {
            "%,.2f – %,.2f".format(indicators.resistanceZoneLow, indicators.resistanceZoneHigh)
        } else UNAVAILABLE

        val claims = mutableListOf<EvidenceClaim>()
        if (indicators != null) {
            claims.add(
                EvidenceClaim(
                    text = "Trend & Momentum (${indicators.timeframe.label}): EMA12=${indicators.ema12?.let { "%.2f".format(it) } ?: "N/A"}, EMA26=${indicators.ema26?.let { "%.2f".format(it) } ?: "N/A"}, RSI14=${indicators.rsi14?.let { "%.1f".format(it) } ?: "N/A"}.",
                    tag = EvidenceTag.OBSERVED,
                    sourceRef = "OHLCV + IndicatorEngine"
                )
            )
            claims.add(
                EvidenceClaim(
                    text = "Struktur Pasaran: $bos | $choch | $sweep.",
                    tag = EvidenceTag.INFERRED,
                    sourceRef = "Struktur Ayunan"
                )
            )
        }
        if (orderBook != null) {
            claims.add(
                EvidenceClaim(
                    text = "Kecairan Luno: Spread ${"%.1f".format(orderBook.spreadBps)} bps, Imbangan ${"%+.2f".format(orderBook.imbalanceRatio)}.",
                    tag = EvidenceTag.OBSERVED,
                    sourceRef = "Luno OrderBook"
                )
            )
        }

        return AdvancedMarketFactors(
            bosSignal = bos,
            chochSignal = choch,
            liquiditySweepSignal = sweep,
            falseBreakoutSignal = falseBreak,
            volumeProfilePoc = poc,
            orderBookImbalance = obImbalance,
            spreadBpsText = spreadText,
            volumeDeltaText = volDeltaText,
            btcCorrelationText = btcCorr,
            crossAssetCorrelationText = crossCorr,
            // Spot-only Luno integration: derivatives metrics are explicitly marked [UNAVAILABLE]
            fundingRateText = "$UNAVAILABLE (Pasaran spot Luno tiada kadar pendanaan derivatif)",
            openInterestText = "$UNAVAILABLE (Pasaran spot Luno tiada Open Interest derivatif)",
            supportZoneText = supportText,
            resistanceZoneText = resistanceText,
            technicalObservations = claims,
            doubleCountGuardNote = "Penjagaan Double-Counting Aktif: Kumpulan Trend (EMA/SMA), Momentum (RSI/MACD) dan Aliran/Volum (VWAP/OBV/Delta) digabung secara berasingan tanpa mengira berganda isyarat seragam."
        )
    }

    fun analyzeNewsIntelligence(
        pair: String,
        news: List<NewsItem>,
        ticker: CanonicalTicker?,
        nowUtcMs: Long = System.currentTimeMillis()
    ): NewsIntelligenceReport {
        val baseCoin = pair.removeSuffix("MYR").removeSuffix("USDC").removeSuffix("USDT")
        val normalizedCoin = if (baseCoin == "XBT") "BTC" else baseCoin
        val coinKeywords = assetKeywordsFor(normalizedCoin)

        if (news.isEmpty()) {
            return NewsIntelligenceReport(
                items = emptyList(),
                macroSummary = "$UNAVAILABLE (Suapan berita tidak tersedia pada sesi ini.)",
                hasCriticalUnverifiedNews = false,
                caveatNote = "Sentimen positif tidak menjamin harga naik; ketiadaan berita disahkan mengekalkan fokus kepada data harga."
            )
        }

        // Point-in-Time strict filter: prohibit future-dated news (publishedAtUtcMs > nowUtcMs)
        val futureDroppedCount = news.count { it.publishedAtUtcMs > nowUtcMs }
        val pitCleanNews = news
            .filter { !it.injectionFlagged && it.publishedAtUtcMs <= nowUtcMs }
            .sortedWith(
                compareByDescending<NewsItem> { item ->
                    val haystack = "${item.headline} ${item.summary}".lowercase()
                    item.affectedAssets.any { it.equals(normalizedCoin, true) } ||
                        coinKeywords.any { kw -> haystack.contains(kw) }
                }.thenByDescending { it.publishedAtUtcMs }
            )
            .take(8)

        var unverifiedCritical = false
        val assessed = pitCleanNews.map { item ->
            val txt = "${item.headline} ${item.summary}".lowercase()
            val ageHours = ((nowUtcMs - item.publishedAtUtcMs).coerceAtLeast(0L) / 3_600_000L)

            val categoryTag = when {
                txt.contains("fed") || txt.contains("fomc") || txt.contains("cpi") || txt.contains("inflation") ||
                    txt.contains("interest rate") || txt.contains("bank") || txt.contains("bnm") -> "Makro / Bank Pusat / Kadar Faedah"
                txt.contains("sec") || txt.contains("regulation") || txt.contains("lawsuit") || txt.contains("scam") ||
                    txt.contains("ban") || txt.contains("etf") -> "Regulasi & Dasar"
                txt.contains("hack") || txt.contains("exploit") || txt.contains("outage") || txt.contains("insolvency") ||
                    txt.contains("exchange") -> "Insiden Bursa / Keselamatan"
                txt.contains("unlock") || txt.contains("upgrade") || txt.contains("burn") || txt.contains("mainnet") -> "Token Unlock / Fundamental"
                else -> "Pasaran Kripto"
            }

            val verificationTag = when (item.trustTier) {
                PublisherTrustTier.PRIMARY_OFFICIAL, PublisherTrustTier.ESTABLISHED_MEDIA -> EvidenceTag.OBSERVED
                PublisherTrustTier.SPECIALIST -> EvidenceTag.INFERRED
                PublisherTrustTier.UNVERIFIED_LEAD -> EvidenceTag.UNVERIFIED
            }

            if (verificationTag == EvidenceTag.UNVERIFIED &&
                (categoryTag.contains("Insiden") || categoryTag.contains("Regulasi"))
            ) {
                unverifiedCritical = true
            }

            val pricedIn = when {
                ageHours >= 24L -> "Berkemungkinan besar telah diambil kira oleh pasaran (>24j)."
                ageHours >= 8L -> "Sebahagian mungkin sudah diserap harga (${ageHours}j lalu)."
                else -> "Pemangkin baharu (<8j) — semak tindak balas volum sebenar."
            }

            val mentionsCoin = item.affectedAssets.any { it.equals(normalizedCoin, true) } ||
                coinKeywords.any { kw -> txt.contains(kw) }
            val impactDesc = when {
                mentionsCoin -> "Berkaitan langsung dengan $normalizedCoin & limpahan sentimen pasaran."
                item.affectedAssets.contains("BTC") -> "Mempengaruhi BTC terlebih dahulu; altcoin bertindak balas secara berperingkat."
                else -> "Impak makro/pasaran umum."
            }

            NewsIntelItemAssessment(
                headline = item.headline,
                publisher = item.publisher,
                ageHours = ageHours,
                categoryTag = categoryTag,
                verificationTag = verificationTag,
                pricedInAssessment = pricedIn,
                impactOnBtcAndAlts = impactDesc
            )
        }

        val macroCount = assessed.count { it.categoryTag.contains("Makro") || it.categoryTag.contains("Regulasi") }
        val unverifiedCount = assessed.count { it.verificationTag == EvidenceTag.UNVERIFIED }
        val assetSpecificCount = assessed.count { it.impactOnBtcAndAlts.contains(normalizedCoin) }
        val macroSummary = "${assessed.size} berita PIT ditapis ($assetSpecificCount khusus $normalizedCoin, $macroCount makro/regulasi, $unverifiedCount [BELUM DISAHKAN]). " +
            if (ticker != null) "Harga rujukan semasa ${ticker.pair}: ${"%,.2f".format(ticker.lastPrice)}." else ""

        val pitNote = if (futureDroppedCount > 0) " [$futureDroppedCount berita masa hadapan disekat oleh kawalan PIT]." else ""
        return NewsIntelligenceReport(
            items = assessed,
            macroSummary = macroSummary,
            hasCriticalUnverifiedNews = unverifiedCritical,
            caveatNote = "Peringatan: Sentimen berita positif tidak bermaksud harga pasti naik; sahkan dengan struktur harga dan volum.$pitNote"
        )
    }

    private fun assetKeywordsFor(coin: String): List<String> = when (coin.uppercase()) {
        "BTC", "XBT" -> listOf("bitcoin", "btc", "luno")
        "ETH" -> listOf("ethereum", "eth", "ether")
        "SOL" -> listOf("solana", "sol")
        "XRP" -> listOf("ripple", "xrp")
        "ADA" -> listOf("cardano", "ada")
        "LTC" -> listOf("litecoin", "ltc")
        "BCH" -> listOf("bitcoin cash", "bch")
        "AVAX" -> listOf("avalanche", "avax")
        "DOT" -> listOf("polkadot", "dot")
        "LINK" -> listOf("chainlink", "link")
        "UNI" -> listOf("uniswap", "uni")
        else -> listOf(coin.lowercase(), "luno")
    }

    private fun detectBosAndChoch(candles: List<OhlcvCandle>): Pair<String, String> {
        if (candles.size < 20) return "$UNAVAILABLE (<20 lilin)" to "$UNAVAILABLE (<20 lilin)"
        val recent = candles.takeLast(30)
        val prior = recent.dropLast(5)
        val latest = recent.last()

        val priorSwingHigh = prior.maxOf { it.high }
        val priorSwingLow = prior.minOf { it.low }
        val midIdx = prior.size / 2
        val firstHalfHigh = prior.take(midIdx).maxOf { it.high }
        val secondHalfHigh = prior.drop(midIdx).maxOf { it.high }
        val firstHalfLow = prior.take(midIdx).minOf { it.low }
        val secondHalfLow = prior.drop(midIdx).minOf { it.low }

        val wasDowntrend = secondHalfHigh < firstHalfHigh && secondHalfLow <= firstHalfLow
        val wasUptrend = secondHalfLow > firstHalfLow && secondHalfHigh >= firstHalfHigh

        val bos = when {
            latest.close > priorSwingHigh -> "BOS Bullish (Penutupan melepasi puncak ayunan %.2f)".format(priorSwingHigh)
            latest.close < priorSwingLow -> "BOS Bearish (Penutupan di bawah dasar ayunan %.2f)".format(priorSwingLow)
            else -> "Tiada BOS baharu (harga dalam julat %.2f–%.2f)".format(priorSwingLow, priorSwingHigh)
        }

        val choch = when {
            wasDowntrend && latest.close > secondHalfHigh -> "CHoCH Bullish (Peralihan struktur daripada aliran turun)"
            wasUptrend && latest.close < secondHalfLow -> "CHoCH Bearish (Peralihan struktur daripada aliran naik)"
            else -> "Tiada CHoCH disahkan"
        }
        return bos to choch
    }

    private fun detectLiquiditySweepAndFalseBreakout(candles: List<OhlcvCandle>): Pair<String, String> {
        if (candles.size < 15) return "$UNAVAILABLE (<15 lilin)" to "$UNAVAILABLE (<15 lilin)"
        val lookback = candles.dropLast(2).takeLast(20)
        val prevHigh = lookback.maxOf { it.high }
        val prevLow = lookback.minOf { it.low }
        val lastTwo = candles.takeLast(2)

        val sweepUp = lastTwo.any { it.high > prevHigh && it.close < prevHigh }
        val sweepDown = lastTwo.any { it.low < prevLow && it.close > prevLow }

        val sweep = when {
            sweepUp && sweepDown -> "Sapuan kecairan dua hala (atas %.2f & bawah %.2f)".format(prevHigh, prevLow)
            sweepUp -> "Liquidity Sweep Atas (ekor melepasi %.2f namun ditutup semula di bawah)".format(prevHigh)
            sweepDown -> "Liquidity Sweep Bawah (ekor di bawah %.2f namun pulih di atas)".format(prevLow)
            else -> "Tiada Liquidity Sweep ketara pada 2 lilin terkini"
        }

        val falseBreak = when {
            sweepUp -> "False Breakout Bullish dikesan pada rintangan %.2f".format(prevHigh)
            sweepDown -> "False Breakdown Bearish dikesan pada sokongan %.2f".format(prevLow)
            else -> "Tiada False Breakout semasa"
        }
        return sweep to falseBreak
    }

    fun computeVolumeProfilePocPrice(candles: List<OhlcvCandle>, bins: Int = 12): Double? {
        val withVol = candles.filter { it.volume > 0.0 }
        if (withVol.size < 10) return null
        val minLow = withVol.minOf { it.low }
        val maxHigh = withVol.maxOf { it.high }
        val span = (maxHigh - minLow)
        if (span <= 0.0) return null

        val binVols = DoubleArray(bins)
        val binSize = span / bins
        for (c in withVol) {
            val typical = (c.high + c.low + c.close) / 3.0
            val idx = (((typical - minLow) / binSize).toInt()).coerceIn(0, bins - 1)
            binVols[idx] += c.volume
        }
        val maxIdx = binVols.indices.maxByOrNull { binVols[it] } ?: return null
        return minLow + (maxIdx + 0.5) * binSize
    }

    private fun computeVolumeProfilePoc(candles: List<OhlcvCandle>, bins: Int = 12): String {
        val withVol = candles.filter { it.volume > 0.0 }
        if (withVol.size < 10) return "$UNAVAILABLE (Data volum tidak cukup)"
        val minLow = withVol.minOf { it.low }
        val maxHigh = withVol.maxOf { it.high }
        val span = (maxHigh - minLow)
        if (span <= 0.0) return "$UNAVAILABLE (Julat harga sifar)"

        val binVols = DoubleArray(bins)
        val binSize = span / bins
        for (c in withVol) {
            val typical = (c.high + c.low + c.close) / 3.0
            val idx = (((typical - minLow) / binSize).toInt()).coerceIn(0, bins - 1)
            binVols[idx] += c.volume
        }
        val maxIdx = binVols.indices.maxByOrNull { binVols[it] } ?: return UNAVAILABLE
        val pocPrice = minLow + (maxIdx + 0.5) * binSize
        val totalVol = binVols.sum().coerceAtLeast(1e-9)
        val sharePct = (binVols[maxIdx] / totalVol) * 100.0
        return "POC ~%,.2f (%.1f%% tumpuan volum)".format(pocPrice, sharePct)
    }

    /**
     * Resamples candles into 4-hour buckets (rolling 4H returns) so local thin 5m/15m Luno pairs
     * with flat zero-trade bars do not falsely drive correlation toward zero.
     */
    fun computeRolling4HReturnCorrelation(seriesA: List<OhlcvCandle>, seriesB: List<OhlcvCandle>): Double? {
        val h4A = aggregateTo4HBuckets(seriesA)
        val h4B = aggregateTo4HBuckets(seriesB)
        return computeReturnCorrelation(h4A, h4B) ?: computeReturnCorrelation(seriesA, seriesB)
    }

    private fun aggregateTo4HBuckets(candles: List<OhlcvCandle>): List<OhlcvCandle> {
        val closed = candles.filter { it.isClosed && it.close > 0.0 }.sortedBy { it.openTimeUtcMs }
        if (closed.size < 4) return closed
        val stepMedian = (1 until closed.size).map { closed[it].openTimeUtcMs - closed[it - 1].openTimeUtcMs }
            .sorted()
            .let { it[it.size / 2] }
        val bucketMs = 4L * 3_600_000L
        // Already >= 4h candles
        if (stepMedian >= bucketMs * 0.85) return closed

        return closed.groupBy { it.openTimeUtcMs / bucketMs }
            .toSortedMap()
            .values
            .map { group ->
                OhlcvCandle(
                    openTimeUtcMs = (group.first().openTimeUtcMs / bucketMs) * bucketMs,
                    open = group.first().open,
                    high = group.maxOf { it.high },
                    low = group.minOf { it.low },
                    close = group.last().close,
                    volume = group.sumOf { it.volume },
                    isClosed = true,
                    source = group.last().source,
                    quoteCurrency = group.last().quoteCurrency
                )
            }
    }

    fun computeReturnCorrelation(seriesA: List<OhlcvCandle>, seriesB: List<OhlcvCandle>): Double? {
        if (seriesA.size < 12 || seriesB.size < 12) return null
        val mapB = seriesB.associateBy { it.openTimeUtcMs }
        val paired = seriesA.mapNotNull { a ->
            val b = mapB[a.openTimeUtcMs] ?: return@mapNotNull null
            a.close to b.close
        }
        val alignedPairs = if (paired.size >= 12) {
            paired
        } else {
            val n = minOf(seriesA.size, seriesB.size)
            if (n < 12) return null
            seriesA.takeLast(n).zip(seriesB.takeLast(n)).map { it.first.close to it.second.close }
        }

        val retA = mutableListOf<Double>()
        val retB = mutableListOf<Double>()
        for (i in 1 until alignedPairs.size) {
            val prevA = alignedPairs[i - 1].first
            val curA = alignedPairs[i].first
            val prevB = alignedPairs[i - 1].second
            val curB = alignedPairs[i].second
            if (prevA > 0 && curA > 0 && prevB > 0 && curB > 0) {
                val rA = ln(curA / prevA)
                val rB = ln(curB / prevB)
                // Skip dual flat zero-trade bars if we still have plenty of active bars
                if (abs(rA) > 1e-9 || abs(rB) > 1e-9) {
                    retA.add(rA)
                    retB.add(rB)
                }
            }
        }
        if (retA.size < 10) return null
        val meanA = retA.average()
        val meanB = retB.average()
        var cov = 0.0
        var varA = 0.0
        var varB = 0.0
        for (i in retA.indices) {
            val da = retA[i] - meanA
            val db = retB[i] - meanB
            cov += da * db
            varA += da * da
            varB += db * db
        }
        val denom = sqrt(varA * varB)
        if (denom <= 1e-12) return null
        return (cov / denom).coerceIn(-1.0, 1.0)
    }
}
