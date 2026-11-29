package com.example.data.repository

import android.content.Context
import android.util.Base64
import com.example.data.local.AppDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.local.ExperimentEntity
import com.example.data.local.ForecastEntity
import com.example.data.local.MarketSnapshotEntity
import com.example.data.local.PaperPositionEntity
import com.example.data.local.PaperTradeEntity
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.MarketTrade
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookEntry
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PublisherTrustTier
import com.example.data.remote.LunoApiService
import com.example.data.remote.PublicMarketDataService
import com.example.data.remote.TokenBucketRateLimiter
import com.example.domain.analytics.ForecastEvaluator
import com.example.domain.quality.MarketDataQualityGate
import com.example.domain.quality.QualityAuditReport
import com.example.security.PromptInjectionGuard
import com.example.security.SecureKeyStoreManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class MarketFetchResult(
    val tickers: List<CanonicalTicker>,
    val errorMessage: String?,
    val fetchedAtUtcMs: Long
)

data class PairDetailFetchResult(
    val candles: List<OhlcvCandle>,
    val qualityAudit: QualityAuditReport,
    val orderBook: OrderBookSnapshot?,
    val recentTrades: List<MarketTrade>,
    val candleSourceNote: String
)

class LunoRepository(
    context: Context,
    val keyStoreManager: SecureKeyStoreManager
) {
    private val db = AppDatabase.getInstance(context)
    private val rateLimiter = TokenBucketRateLimiter()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val lunoApi: LunoApiService = Retrofit.Builder()
        .baseUrl("https://api.luno.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(LunoApiService::class.java)

    private val publicApi: PublicMarketDataService = Retrofit.Builder()
        .baseUrl("https://min-api.cryptocompare.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(PublicMarketDataService::class.java)

    val cachedSnapshots: Flow<List<MarketSnapshotEntity>> = db.marketSnapshotDao().observeAllSnapshots()
    val forecasts: Flow<List<ForecastEntity>> = db.forecastDao().observeAllForecasts()
    val paperPositions: Flow<List<PaperPositionEntity>> = db.paperTradingDao().observePositions()
    val paperTrades: Flow<List<PaperTradeEntity>> = db.paperTradingDao().observeTrades()
    val experiments: Flow<List<ExperimentEntity>> = db.experimentDao().observeExperiments()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().observeAuditLogs()

    suspend fun getRateLimiterTokens(): Int = rateLimiter.availableTokensSnapshot()
    fun getRateLimiterStats(): Pair<Long, Long> = rateLimiter.totalRequests to rateLimiter.throttledRequests

    suspend fun fetchLunoTickers(): MarketFetchResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        try {
            rateLimiter.acquire()
            val response = lunoApi.getTickers()
            val priorityPairs = setOf(
                "XBTMYR", "ETHMYR", "XRPMYR", "SOLMYR", "LTCMYR", "BCHMYR",
                "ADAMYR", "AVAXMYR", "DOTMYR", "LINKMYR", "UNIMYR", "XBTUSDC"
            )
            val parsed = response.tickers
                .filter { it.pair.isNotBlank() && (it.pair.endsWith("MYR") || it.pair in priorityPairs) }
                .mapNotNull { dto ->
                    val last = dto.lastTrade?.toDoubleOrNull() ?: return@mapNotNull null
                    val bid = dto.bid?.toDoubleOrNull() ?: last
                    val ask = dto.ask?.toDoubleOrNull() ?: last
                    val vol = dto.rolling24HourVolume?.toDoubleOrNull() ?: 0.0
                    val mid = ((bid + ask) / 2.0).coerceAtLeast(1e-9)
                    val spreadBps = ((ask - bid).coerceAtLeast(0.0) / mid) * 10_000.0
                    val (base, quote) = splitPair(dto.pair)
                    CanonicalTicker(
                        pair = dto.pair,
                        baseAsset = base,
                        quoteAsset = quote,
                        exchange = "Luno",
                        lastPrice = last,
                        bidPrice = bid,
                        askPrice = ask,
                        volume24hBase = vol,
                        spreadBps = spreadBps,
                        eventTimestampUtcMs = if (dto.timestamp > 0L) dto.timestamp else now,
                        receivedTimestampUtcMs = now,
                        status = dto.status ?: "ACTIVE",
                        qualityState = MarketDataQualityGate.evaluateTickerFreshness(dto.timestamp, now)
                    )
                }
                .sortedWith(compareByDescending<CanonicalTicker> { it.pair in setOf("XBTMYR", "ETHMYR", "XRPMYR", "SOLMYR") }.thenBy { it.pair })

            if (parsed.isNotEmpty()) {
                db.marketSnapshotDao().upsertAll(
                    parsed.map {
                        MarketSnapshotEntity(
                            pair = it.pair,
                            lastPrice = it.lastPrice,
                            bidPrice = it.bidPrice,
                            askPrice = it.askPrice,
                            volume24h = it.volume24hBase,
                            exchange = it.exchange,
                            eventTimestampUtcMs = it.eventTimestampUtcMs,
                            receivedTimestampUtcMs = it.receivedTimestampUtcMs,
                            status = it.status
                        )
                    }
                )
            }
            MarketFetchResult(parsed, null, now)
        } catch (e: Exception) {
            MarketFetchResult(
                tickers = emptyList(),
                errorMessage = "Suapan langsung Luno gagal: ${e.localizedMessage ?: "Tiada sambungan"}",
                fetchedAtUtcMs = now
            )
        }
    }

    suspend fun fetchPairDetails(
        pair: String,
        timeframe: ChartTimeframe,
        ticker: CanonicalTicker?
    ): PairDetailFetchResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val (base, quote) = splitPair(pair)

        // 1. OrderBook Top
        val orderBook = try {
            rateLimiter.acquire()
            val obDto = lunoApi.getOrderBookTop(pair)
            val bids = obDto.bids.take(10).mapNotNull {
                val p = it.price.toDoubleOrNull()
                val v = it.volume.toDoubleOrNull()
                if (p != null && v != null && p > 0 && v >= 0) OrderBookEntry(p, v) else null
            }
            val asks = obDto.asks.take(10).mapNotNull {
                val p = it.price.toDoubleOrNull()
                val v = it.volume.toDoubleOrNull()
                if (p != null && v != null && p > 0 && v >= 0) OrderBookEntry(p, v) else null
            }
            val bestBid = bids.firstOrNull()?.price ?: 0.0
            val bestAsk = asks.firstOrNull()?.price ?: 0.0
            val crossed = bestBid > 0 && bestAsk > 0 && bestBid >= bestAsk
            val spreadAbs = (bestAsk - bestBid).coerceAtLeast(0.0)
            val mid = ((bestAsk + bestBid) / 2.0).coerceAtLeast(1e-9)
            val spreadBps = (spreadAbs / mid) * 10_000.0
            val bidVol = bids.take(5).sumOf { it.volume }
            val askVol = asks.take(5).sumOf { it.volume }
            val imbalance = if (bidVol + askVol > 0) (bidVol - askVol) / (bidVol + askVol) else 0.0
            OrderBookSnapshot(
                pair = pair,
                exchange = "Luno",
                timestampUtcMs = if (obDto.timestamp > 0) obDto.timestamp else now,
                bids = bids,
                asks = asks,
                spreadAbs = spreadAbs,
                spreadBps = spreadBps,
                imbalanceRatio = imbalance,
                stateLabel = if (crossed || bids.isEmpty() || asks.isEmpty()) "INVALID" else "VALID"
            )
        } catch (_: Exception) {
            null
        }

        // 2. Recent Trades
        val trades = try {
            rateLimiter.acquire()
            lunoApi.getTrades(pair).trades.take(40).mapNotNull {
                val p = it.price.toDoubleOrNull() ?: return@mapNotNull null
                val v = it.volume.toDoubleOrNull() ?: return@mapNotNull null
                MarketTrade(it.sequence, it.timestamp, p, v, it.isBuy)
            }
        } catch (_: Exception) {
            emptyList()
        }

        // 3. Candles: Prefer Luno Exchange API if user entered read-only Luno credentials, else public OHLCV
        val lunoKey = keyStoreManager.getSecret("luno_ro_key")
        val lunoSecret = keyStoreManager.getSecret("luno_ro_secret")
        var rawCandles: List<OhlcvCandle> = emptyList()
        var sourceNote = ""

        if (!lunoKey.isNullOrBlank() && !lunoSecret.isNullOrBlank()) {
            try {
                rateLimiter.acquire()
                val creds = Base64.encodeToString("$lunoKey:$lunoSecret".toByteArray(), Base64.NO_WRAP)
                val since = now - (timeframe.lunoSeconds * 1000L * 120L)
                val res = lunoApi.getCandles("Basic $creds", pair, since, timeframe.lunoSeconds)
                rawCandles = res.candles.mapNotNull { c ->
                    val o = c.open.toDoubleOrNull() ?: return@mapNotNull null
                    val h = c.high.toDoubleOrNull() ?: return@mapNotNull null
                    val l = c.low.toDoubleOrNull() ?: return@mapNotNull null
                    val cl = c.close.toDoubleOrNull() ?: return@mapNotNull null
                    val v = c.volume.toDoubleOrNull() ?: 0.0
                    OhlcvCandle(c.timestamp, o, h, l, cl, v, isClosed = true, source = "Luno Exchange Candles", quoteCurrency = quote)
                }
                if (rawCandles.isNotEmpty()) {
                    sourceNote = "Luno Exchange API (Baca-Sahaja) • $pair"
                }
            } catch (_: Exception) {
                rawCandles = emptyList()
            }
        }

        if (rawCandles.isEmpty()) {
            val fsym = if (base == "XBT") "BTC" else base
            val tsym = if (quote == "USDC") "USD" else quote
            try {
                val ccRes = publicApi.getCandles(
                    endpoint = timeframe.ccEndpoint,
                    fsym = fsym,
                    tsym = tsym,
                    limit = 120,
                    aggregate = timeframe.aggregate
                )
                val items = ccRes.data?.candles.orEmpty()
                if (items.isNotEmpty()) {
                    rawCandles = items.mapIndexed { idx, c ->
                        OhlcvCandle(
                            openTimeUtcMs = c.time * 1000L,
                            open = c.open,
                            high = c.high,
                            low = c.low,
                            close = c.close,
                            volume = c.volumefrom,
                            isClosed = idx < items.lastIndex,
                            source = "CryptoCompare Public OHLCV",
                            quoteCurrency = tsym
                        )
                    }
                    sourceNote = "CryptoCompare OHLCV ($fsym/$tsym) • Luno baca-sahaja belum diisi"
                }
            } catch (_: Exception) {
                // Fallback attempt in USD if MYR candle pair is sparse on public feed
                if (tsym == "MYR") {
                    try {
                        val usdRes = publicApi.getCandles(
                            endpoint = timeframe.ccEndpoint,
                            fsym = fsym,
                            tsym = "USD",
                            limit = 120,
                            aggregate = timeframe.aggregate
                        )
                        val items = usdRes.data?.candles.orEmpty()
                        rawCandles = items.mapIndexed { idx, c ->
                            OhlcvCandle(
                                openTimeUtcMs = c.time * 1000L,
                                open = c.open,
                                high = c.high,
                                low = c.low,
                                close = c.close,
                                volume = c.volumefrom,
                                isClosed = idx < items.lastIndex,
                                source = "CryptoCompare Public OHLCV (USD Benchmark)",
                                quoteCurrency = "USD"
                            )
                        }
                        sourceNote = "CryptoCompare ($fsym/USD Penanda Aras) — sebut harga berbeza daripada Luno MYR"
                    } catch (_: Exception) {
                        rawCandles = emptyList()
                    }
                }
            }
        }

        if (sourceNote.isBlank()) {
            sourceNote = "Tiada sumber OHLCV dapat dicapai buat masa ini."
        }

        val (validCandles, audit) = MarketDataQualityGate.validateCandles(rawCandles, timeframe, ticker, now)
        PairDetailFetchResult(
            candles = validCandles,
            qualityAudit = audit,
            orderBook = orderBook,
            recentTrades = trades,
            candleSourceNote = sourceNote
        )
    }

    suspend fun fetchAndSanitizeNews(): Pair<List<NewsItem>, String?> = withContext(Dispatchers.IO) {
        val seenHeadlines = mutableSetOf<String>()
        val items = mutableListOf<NewsItem>()

        try {
            val res = publicApi.getLatestNews(lang = "EN")
            for (dto in res.data.take(35)) {
                val normalizedTitle = dto.title.lowercase().replace(Regex("[^a-z0-9 ]"), "").take(48)
                if (normalizedTitle.isBlank() || !seenHeadlines.add(normalizedTitle)) continue

                val headlineGuard = PromptInjectionGuard.sanitizeExternalText(dto.title)
                val bodyGuard = PromptInjectionGuard.sanitizeExternalText(dto.body)
                val flagged = headlineGuard.injectionDetected || bodyGuard.injectionDetected
                val publisher = dto.sourceInfo?.name?.takeIf { it.isNotBlank() } ?: dto.source

                val tier = when {
                    publisher.contains("Reuters", true) || publisher.contains("Bloomberg", true) ->
                        PublisherTrustTier.ESTABLISHED_MEDIA
                    publisher.contains("CoinDesk", true) || publisher.contains("Cointelegraph", true) ||
                        publisher.contains("The Block", true) || publisher.contains("Decrypt", true) ->
                        PublisherTrustTier.SPECIALIST
                    else -> PublisherTrustTier.UNVERIFIED_LEAD
                }

                val assets = extractMentionedAssets(dto.title + " " + dto.categories)
                items.add(
                    NewsItem(
                        id = dto.id,
                        headline = headlineGuard.sanitizedText,
                        publisher = publisher,
                        url = dto.url,
                        publishedAtUtcMs = dto.publishedOn * 1000L,
                        affectedAssets = assets,
                        category = dto.categories.split("|").firstOrNull().orEmpty().ifBlank { "Pasaran" },
                        summary = bodyGuard.sanitizedText.take(260),
                        trustTier = tier,
                        verificationStatus = if (tier == PublisherTrustTier.UNVERIFIED_LEAD) "[BELUM DISAHKAN]" else "Sumber Media Bernama",
                        injectionFlagged = flagged
                    )
                )
            }
        } catch (_: Exception) {
            // Fall through to RSS fallback below
        }

        if (items.isEmpty()) {
            val rssSources = listOf(
                "CoinDesk" to "https://www.coindesk.com/arc/outboundfeeds/rss/",
                "Cointelegraph" to "https://cointelegraph.com/rss"
            )
            for ((publisher, feedUrl) in rssSources) {
                if (items.size >= 15) break
                val rssItems = fetchRssNews(publisher, feedUrl, seenHeadlines)
                items.addAll(rssItems)
            }
        }

        if (items.isNotEmpty()) {
            items to null
        } else {
            emptyList<NewsItem>() to "Berita pasaran tidak dapat dicapai buat masa ini."
        }
    }

    private fun fetchRssNews(
        publisher: String,
        feedUrl: String,
        seenHeadlines: MutableSet<String>
    ): List<NewsItem> {
        return try {
            val req = Request.Builder()
                .url(feedUrl)
                .header("User-Agent", "LunoAI-Research/1.0")
                .build()
            val xml = okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                resp.body?.string().orEmpty()
            }
            if (xml.isBlank()) return emptyList()

            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            val results = mutableListOf<NewsItem>()
            var inItem = false
            var title = ""
            var link = ""
            var desc = ""
            var pubDate = ""
            var currentTag = ""

            val rfc822 = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && results.size < 12) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty().lowercase()
                        if (currentTag == "item") {
                            inItem = true
                            title = ""
                            link = ""
                            desc = ""
                            pubDate = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            val txt = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> title += txt
                                "link" -> link += txt
                                "description" -> desc += txt
                                "pubdate" -> pubDate += txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val endTag = parser.name.orEmpty().lowercase()
                        if (endTag == "item" && inItem) {
                            inItem = false
                            val cleanTitle = title.replace(Regex("<[^>]*>"), "").trim()
                            val normalized = cleanTitle.lowercase().replace(Regex("[^a-z0-9 ]"), "").take(48)
                            if (cleanTitle.isNotBlank() && seenHeadlines.add(normalized)) {
                                val cleanDesc = desc.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
                                val headlineGuard = PromptInjectionGuard.sanitizeExternalText(cleanTitle)
                                val bodyGuard = PromptInjectionGuard.sanitizeExternalText(cleanDesc)
                                val flagged = headlineGuard.injectionDetected || bodyGuard.injectionDetected
                                val publishedMs = try {
                                    rfc822.parse(pubDate.trim())?.time ?: System.currentTimeMillis()
                                } catch (_: Exception) {
                                    System.currentTimeMillis()
                                }
                                results.add(
                                    NewsItem(
                                        id = UUID.randomUUID().toString(),
                                        headline = headlineGuard.sanitizedText,
                                        publisher = publisher,
                                        url = link.trim(),
                                        publishedAtUtcMs = publishedMs,
                                        affectedAssets = extractMentionedAssets(cleanTitle),
                                        category = "Pasaran",
                                        summary = bodyGuard.sanitizedText.take(260),
                                        trustTier = PublisherTrustTier.SPECIALIST,
                                        verificationStatus = "Sumber Media Bernama",
                                        injectionFlagged = flagged
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
            results
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun registerImmutableForecast(
        pair: String,
        direction: String,
        referencePrice: Double,
        targetPrice: Double,
        invalidationPrice: Double,
        horizonHours: Int,
        confidenceLabel: String,
        modelManifest: String,
        rationale: String
    ) {
        val now = System.currentTimeMillis()
        val forecast = ForecastEntity(
            forecastId = "FC-" + UUID.randomUUID().toString().take(8).uppercase(),
            pair = pair,
            direction = direction,
            referencePrice = referencePrice,
            targetThresholdPrice = targetPrice,
            invalidationPrice = invalidationPrice,
            probabilityCalibrated = null, // Uncalibrated until empirical sample collected
            confidenceLabel = confidenceLabel,
            horizonHours = horizonHours,
            createdAtUtcMs = now,
            expiryAtUtcMs = now + horizonHours * 3600_000L,
            dataCutoffUtcMs = now,
            modelManifest = modelManifest,
            rationale = rationale,
            outcomeStatus = "PENDING"
        )
        db.forecastDao().insertForecastImmutable(forecast)
        logAudit(
            category = "FORECAST",
            provider = "ForecastRegister",
            modelId = modelManifest,
            escalationTrigger = "NONE",
            dataStatus = "IMMUTABLE_SAVED",
            latencyMs = 0L,
            estimatedTokens = 0,
            outputStatus = "PENDING",
            summary = "Ramalan ${forecast.forecastId} untuk $pair ($direction, tempoh ${horizonHours}j) didaftarkan."
        )
    }

    suspend fun evaluateExpiredForecasts(currentPrices: Map<String, Double>): Int {
        val now = System.currentTimeMillis()
        val pending = db.forecastDao().getPendingForecasts()
        var evaluatedCount = 0
        for (fc in pending) {
            if (now >= fc.expiryAtUtcMs) {
                val price = currentPrices[fc.pair]
                val (status, evalPrice, brier) = ForecastEvaluator.evaluateOutcome(fc, price)
                db.forecastDao().scorePendingForecast(fc.forecastId, status, evalPrice, now, brier)
                evaluatedCount++
            }
        }
        return evaluatedCount
    }

    suspend fun executePaperBuy(
        pair: String,
        amountMyr: Double,
        marketAskPrice: Double,
        slippageBps: Double = 15.0,
        feeBps: Double = 25.0
    ): Pair<Boolean, String> {
        if (amountMyr <= 0 || marketAskPrice <= 0) return false to "Jumlah atau harga pasaran tidak sah."
        val fee = amountMyr * (feeBps / 10_000.0)
        val fillPrice = marketAskPrice * (1.0 + slippageBps / 10_000.0)
        val slipCost = (fillPrice - marketAskPrice) * ((amountMyr - fee) / fillPrice)
        val baseQty = (amountMyr - fee) / fillPrice
        if (baseQty <= 0) return false to "Baki tidak mencukupi selepas yuran."

        val existing = db.paperTradingDao().getPosition(pair)
        val newQty = (existing?.baseQuantity ?: 0.0) + baseQty
        val newCost = (existing?.totalCostBasisMyr ?: 0.0) + amountMyr
        val newAvg = newCost / newQty

        db.paperTradingDao().upsertPosition(
            PaperPositionEntity(
                pair = pair,
                baseQuantity = newQty,
                averageEntryPrice = newAvg,
                totalCostBasisMyr = newCost,
                updatedAtUtcMs = System.currentTimeMillis()
            )
        )
        db.paperTradingDao().insertTrade(
            PaperTradeEntity(
                pair = pair,
                side = "BUY",
                quantityBase = baseQty,
                marketPrice = marketAskPrice,
                fillPriceWithSlippage = fillPrice,
                feeMyr = fee,
                slippageMyr = slipCost,
                realizedPnlMyr = 0.0,
                note = "Simulasi Kertas Sahaja (Yuran ${feeBps.toInt()}bps + Gelinciran ${slippageBps.toInt()}bps)",
                timestampUtcMs = System.currentTimeMillis()
            )
        )
        return true to "Beli kertas berjaya: %.6f unit pada %.2f".format(baseQty, fillPrice)
    }

    suspend fun executePaperSellAll(
        pair: String,
        marketBidPrice: Double,
        slippageBps: Double = 15.0,
        feeBps: Double = 25.0
    ): Pair<Boolean, String> {
        val existing = db.paperTradingDao().getPosition(pair)
            ?: return false to "Tiada pegangan kertas untuk $pair."
        if (marketBidPrice <= 0) return false to "Harga bid tidak sah."

        val fillPrice = marketBidPrice * (1.0 - slippageBps / 10_000.0)
        val grossProceeds = existing.baseQuantity * fillPrice
        val fee = grossProceeds * (feeBps / 10_000.0)
        val slipCost = (marketBidPrice - fillPrice) * existing.baseQuantity
        val netProceeds = grossProceeds - fee
        val realizedPnl = netProceeds - existing.totalCostBasisMyr

        db.paperTradingDao().deletePosition(pair)
        db.paperTradingDao().insertTrade(
            PaperTradeEntity(
                pair = pair,
                side = "SELL",
                quantityBase = existing.baseQuantity,
                marketPrice = marketBidPrice,
                fillPriceWithSlippage = fillPrice,
                feeMyr = fee,
                slippageMyr = slipCost,
                realizedPnlMyr = realizedPnl,
                note = "Tutup posisi simulasi kertas (Untung/Rugi Bersih: %.2f)".format(realizedPnl),
                timestampUtcMs = System.currentTimeMillis()
            )
        )
        return true to "Jual kertas selesai: P&L Bersih %.2f".format(realizedPnl)
    }

    suspend fun resetPaperPortfolio() {
        db.paperTradingDao().clearPositions()
        db.paperTradingDao().clearTrades()
    }

    suspend fun saveExperiment(exp: ExperimentEntity) {
        db.experimentDao().insertExperiment(exp)
    }

    suspend fun logAudit(
        category: String,
        provider: String,
        modelId: String,
        escalationTrigger: String,
        dataStatus: String,
        latencyMs: Long,
        estimatedTokens: Int,
        outputStatus: String,
        summary: String
    ) {
        db.auditLogDao().insertLog(
            AuditLogEntity(
                requestId = "REQ-" + UUID.randomUUID().toString().take(8).uppercase(),
                timestampUtcMs = System.currentTimeMillis(),
                category = category,
                provider = provider,
                modelId = modelId,
                escalationTrigger = escalationTrigger,
                dataStatus = dataStatus,
                latencyMs = latencyMs,
                estimatedTokens = estimatedTokens,
                outputStatus = outputStatus,
                summary = SecureKeyStoreManager.redactForLog(summary)
            )
        )
    }

    suspend fun clearAuditLogs() {
        db.auditLogDao().clearLogs()
    }

    private fun splitPair(pair: String): Pair<String, String> {
        val quotes = listOf("MYR", "USDC", "USDT", "BTC", "XBT", "ETH", "EUR", "GBP", "NGN", "ZAR", "IDR")
        for (q in quotes) {
            if (pair.endsWith(q) && pair.length > q.length) {
                return pair.removeSuffix(q) to q
            }
        }
        return pair.take(3) to pair.drop(3).ifBlank { "MYR" }
    }

    private fun extractMentionedAssets(text: String): List<String> {
        val assets = mutableListOf<String>()
        if (text.contains("BTC", true) || text.contains("Bitcoin", true)) assets.add("BTC")
        if (text.contains("ETH", true) || text.contains("Ethereum", true)) assets.add("ETH")
        if (text.contains("XRP", true) || text.contains("Ripple", true)) assets.add("XRP")
        if (text.contains("SOL", true) || text.contains("Solana", true)) assets.add("SOL")
        if (text.contains("ADA", true) || text.contains("Cardano", true)) assets.add("ADA")
        return assets.ifEmpty { listOf("CRYPTO") }
    }
}
