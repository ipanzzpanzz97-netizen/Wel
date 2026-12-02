package com.example.data.repository

import android.content.Context
import android.util.Base64
import com.example.data.local.AppDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.local.ExperimentEntity
import com.example.data.local.ForecastEntity
import com.example.data.local.MarketSnapshotEntity
import com.example.data.local.ModelGovernanceEntity
import com.example.data.local.PaperPositionEntity
import com.example.data.local.PaperSignalEntity
import com.example.data.local.PaperTradeEntity
import com.example.data.local.PointInTimeSnapshotEntity
import com.example.data.local.QuantumForecastEntity
import com.example.data.local.ScannerAlertEntity
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.CoinClassification
import com.example.data.model.CoinDiscoveryAnalysis
import com.example.data.model.CoinDiscoveryScanSummary
import com.example.data.model.DataQualityState
import com.example.data.model.ExcludedPairInfo
import com.example.data.model.MarketTrade
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OrderBookEntry
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.PublisherTrustTier
import com.example.data.model.QuantumForecastReport
import com.example.data.model.QuantumHorizon
import com.example.data.model.UserScanConfig
import com.example.data.remote.LunoApiService
import com.example.data.remote.LunoTickerDto
import com.example.data.remote.PublicMarketDataService
import com.example.data.remote.TokenBucketRateLimiter
import com.example.domain.analytics.ForecastEvaluator
import com.example.domain.discovery.CoinDiscoveryEngine
import com.example.domain.discovery.PairScanBundle
import com.example.domain.discovery.PerformanceAnalyticsEngine
import com.example.domain.quality.MarketDataQualityGate
import com.example.domain.quality.QualityAuditReport
import com.example.domain.quantum.QuantumCalibrationAndDistributionEngine
import com.example.security.PromptInjectionGuard
import com.example.security.SecureKeyStoreManager
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
    val candleSourceNote: String,
    val resolvedTicker: CanonicalTicker? = null
)

data class QuantumDataBundle(
    val ticker: CanonicalTicker?,
    val orderBook: OrderBookSnapshot?,
    val recentTrades: List<MarketTrade>,
    val candlesByHorizon: Map<QuantumHorizon, List<OhlcvCandle>>,
    val btcCandlesForCorrelation: List<OhlcvCandle>,
    val crossAssetCandles: List<OhlcvCandle>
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
    val paperSignals: Flow<List<PaperSignalEntity>> = db.paperSignalDao().observeAllSignals()
    val scannerAlerts: Flow<List<ScannerAlertEntity>> = db.scannerAlertDao().observeAlerts()
    val quantumForecasts: Flow<List<QuantumForecastEntity>> = db.quantumForecastDao().observeAllQuantumForecasts()
    val pitSnapshots: Flow<List<PointInTimeSnapshotEntity>> = db.pointInTimeSnapshotDao().observeSnapshots()
    val modelGovernanceVersions: Flow<List<ModelGovernanceEntity>> = db.modelGovernanceDao().observeModelVersions()

    suspend fun getRateLimiterTokens(): Int = rateLimiter.availableTokensSnapshot()
    fun getRateLimiterStats(): Pair<Long, Long> = rateLimiter.totalRequests to rateLimiter.throttledRequests

    private val priorityPairs = listOf(
        "XBTMYR", "ETHMYR", "XRPMYR", "SOLMYR", "LTCMYR", "BCHMYR",
        "ADAMYR", "AVAXMYR", "DOTMYR", "LINKMYR", "UNIMYR", "XBTUSDC"
    )
    private val topWatchlistSet = setOf("XBTMYR", "ETHMYR", "XRPMYR", "SOLMYR")

    suspend fun fetchLunoTickers(): MarketFetchResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val prioritySet = priorityPairs.toSet()
        var networkError: String? = null

        // Tier 1: Bulk /api/1/tickers endpoint
        var parsed: List<CanonicalTicker> = try {
            rateLimiter.acquire()
            val response = lunoApi.getTickers()
            val allValid = response.tickers.mapNotNull { parseTickerDto(it, now) }
            val myrPreferred = allValid.filter { it.pair.endsWith("MYR") || it.pair in prioritySet }
            (if (myrPreferred.isNotEmpty()) myrPreferred else allValid)
                .sortedWith(compareByDescending<CanonicalTicker> { it.pair in topWatchlistSet }.thenBy { it.pair })
        } catch (e: Exception) {
            networkError = e.localizedMessage ?: "Tiada sambungan"
            emptyList()
        }

        // Tier 2: Single-pair /api/1/ticker?pair=... fallback if bulk /tickers returned empty or failed
        if (parsed.isEmpty()) {
            val singlePairResults = coroutineScope {
                priorityPairs.map { pair ->
                    async {
                        try {
                            rateLimiter.acquire()
                            parseTickerDto(lunoApi.getTicker(pair), now, fallbackPair = pair)
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            if (singlePairResults.isNotEmpty()) {
                parsed = singlePairResults.sortedWith(
                    compareByDescending<CanonicalTicker> { it.pair in topWatchlistSet }.thenBy { it.pair }
                )
                networkError = null
            }
        }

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
            return@withContext MarketFetchResult(parsed, null, now)
        }

        // Tier 3: Room cached snapshots (marked honestly via evaluateTickerFreshness -> STALE)
        val cached = db.marketSnapshotDao().getAllSnapshotsOnce().map { entity ->
            val (base, quote) = splitPair(entity.pair)
            val mid = ((entity.bidPrice + entity.askPrice) / 2.0).coerceAtLeast(1e-9)
            val spreadBps = ((entity.askPrice - entity.bidPrice).coerceAtLeast(0.0) / mid) * 10_000.0
            CanonicalTicker(
                pair = entity.pair,
                baseAsset = base,
                quoteAsset = quote,
                exchange = entity.exchange,
                lastPrice = entity.lastPrice,
                bidPrice = entity.bidPrice,
                askPrice = entity.askPrice,
                volume24hBase = entity.volume24h,
                spreadBps = spreadBps,
                eventTimestampUtcMs = entity.eventTimestampUtcMs,
                receivedTimestampUtcMs = entity.receivedTimestampUtcMs,
                status = "CACHED (${entity.status})",
                qualityState = MarketDataQualityGate.evaluateTickerFreshness(entity.eventTimestampUtcMs, now)
            )
        }.sortedWith(compareByDescending<CanonicalTicker> { it.pair in topWatchlistSet }.thenBy { it.pair })

        if (cached.isNotEmpty()) {
            val msg = if (networkError != null) {
                "Mod cache (STALE) — suapan langsung Luno gagal: $networkError"
            } else {
                "Mod cache (STALE) — API Luno memulangkan senarai kosong."
            }
            return@withContext MarketFetchResult(cached, msg, now)
        }

        val errMsg = if (networkError != null) {
            "Suapan langsung Luno gagal: $networkError"
        } else {
            "API Luno tidak memulangkan pasangan aktif. Cuba Muat Semula sebentar lagi."
        }
        MarketFetchResult(
            tickers = emptyList(),
            errorMessage = errMsg,
            fetchedAtUtcMs = now
        )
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
                timestampUtcMs = normalizeEpochMs(obDto.timestamp, now),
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
                MarketTrade(it.sequence, normalizeEpochMs(it.timestamp, now), p, v, it.isBuy)
            }
        } catch (_: Exception) {
            emptyList()
        }

        // 2b. Resolve spot ticker if bulk feed missed it (via /api/1/ticker or live OrderBook)
        var effectiveTicker = ticker
        if (effectiveTicker == null) {
            effectiveTicker = try {
                rateLimiter.acquire()
                parseTickerDto(lunoApi.getTicker(pair), now, fallbackPair = pair)
            } catch (_: Exception) {
                null
            }
        }
        if (effectiveTicker == null && orderBook != null && orderBook.bids.isNotEmpty() && orderBook.asks.isNotEmpty()) {
            val bestBid = orderBook.bids.first().price
            val bestAsk = orderBook.asks.first().price
            val lastObs = trades.firstOrNull()?.price ?: ((bestBid + bestAsk) / 2.0)
            effectiveTicker = CanonicalTicker(
                pair = pair,
                baseAsset = base,
                quoteAsset = quote,
                exchange = "Luno (OrderBook)",
                lastPrice = lastObs,
                bidPrice = bestBid,
                askPrice = bestAsk,
                volume24hBase = 0.0,
                spreadBps = orderBook.spreadBps,
                eventTimestampUtcMs = orderBook.timestampUtcMs,
                receivedTimestampUtcMs = now,
                status = "ACTIVE",
                qualityState = MarketDataQualityGate.evaluateTickerFreshness(orderBook.timestampUtcMs, now)
            )
        }

        // 3. Candles: Prefer Luno Exchange API if user entered read-only Luno credentials, else public OHLCV
        val lunoKey = keyStoreManager.getSecret("luno_ro_key")
        val lunoSecret = keyStoreManager.getSecret("luno_ro_secret")
        val hasLunoKeys = !lunoKey.isNullOrBlank() && !lunoSecret.isNullOrBlank()
        var rawCandles: List<OhlcvCandle> = emptyList()
        var sourceNote = ""
        var lunoCandleErrorNote: String? = null

        if (hasLunoKeys) {
            try {
                rateLimiter.acquire()
                val creds = Base64.encodeToString("$lunoKey:$lunoSecret".toByteArray(), Base64.NO_WRAP)
                val since = now - (timeframe.lunoSeconds * 1000L * 400L)
                val res = lunoApi.getCandles("Basic $creds", pair, since, timeframe.lunoSeconds)
                rawCandles = res.candles.mapNotNull { c ->
                    val o = c.open.toDoubleOrNull() ?: return@mapNotNull null
                    val h = c.high.toDoubleOrNull() ?: return@mapNotNull null
                    val l = c.low.toDoubleOrNull() ?: return@mapNotNull null
                    val cl = c.close.toDoubleOrNull() ?: return@mapNotNull null
                    val v = c.volume.toDoubleOrNull() ?: 0.0
                    OhlcvCandle(
                        openTimeUtcMs = normalizeEpochMs(c.timestamp, now),
                        open = o,
                        high = h,
                        low = l,
                        close = cl,
                        volume = v,
                        isClosed = true,
                        source = "Luno Exchange Candles",
                        quoteCurrency = quote
                    )
                }
                if (rawCandles.isNotEmpty()) {
                    sourceNote = "Luno Exchange API (Baca-Sahaja) • $pair"
                } else {
                    lunoCandleErrorNote = "Luno API memulangkan 0 lilin"
                }
            } catch (e: Exception) {
                rawCandles = emptyList()
                lunoCandleErrorNote = "Kunci Luno gagal (${e.localizedMessage ?: "HTTP"})"
            }
        }

        if (rawCandles.isEmpty()) {
            val fsym = if (base == "XBT") "BTC" else base
            val tsym = if (quote == "USDC") "USD" else quote
            val keyHint = lunoCandleErrorNote ?: "Luno baca-sahaja belum diisi"

            // Try requested quote first (e.g. MYR)
            val primaryItems = try {
                val ccRes = publicApi.getCandles(
                    endpoint = timeframe.ccEndpoint,
                    fsym = fsym,
                    tsym = tsym,
                    limit = 400,
                    aggregate = timeframe.aggregate
                )
                ccRes.data?.candles.orEmpty().filter { it.open > 0.0 && it.high > 0.0 && it.low > 0.0 && it.close > 0.0 }
            } catch (_: Exception) {
                emptyList()
            }

            if (primaryItems.isNotEmpty()) {
                rawCandles = primaryItems.mapIndexed { idx, c ->
                    OhlcvCandle(
                        openTimeUtcMs = c.time * 1000L,
                        open = c.open,
                        high = c.high,
                        low = c.low,
                        close = c.close,
                        volume = c.volumefrom,
                        isClosed = idx < primaryItems.lastIndex,
                        source = "CryptoCompare Public OHLCV",
                        quoteCurrency = tsym
                    )
                }
                sourceNote = "CryptoCompare OHLCV ($fsym/$tsym) • $keyHint"
            } else if (tsym == "MYR") {
                // Always fallback to USD benchmark if CryptoCompare has no data / Response:Error for MYR (very common on 1m/5m/15m/30m & alts)
                val usdItems = try {
                    val usdRes = publicApi.getCandles(
                        endpoint = timeframe.ccEndpoint,
                        fsym = fsym,
                        tsym = "USD",
                        limit = 400,
                        aggregate = timeframe.aggregate
                    )
                    usdRes.data?.candles.orEmpty().filter { it.open > 0.0 && it.high > 0.0 && it.low > 0.0 && it.close > 0.0 }
                } catch (_: Exception) {
                    emptyList()
                }
                if (usdItems.isNotEmpty()) {
                    rawCandles = usdItems.mapIndexed { idx, c ->
                        OhlcvCandle(
                            openTimeUtcMs = c.time * 1000L,
                            open = c.open,
                            high = c.high,
                            low = c.low,
                            close = c.close,
                            volume = c.volumefrom,
                            isClosed = idx < usdItems.lastIndex,
                            source = "CryptoCompare Public OHLCV (USD Benchmark)",
                            quoteCurrency = "USD"
                        )
                    }
                    sourceNote = "CryptoCompare ($fsym/USD Penanda Aras) — sebut harga berbeza daripada Luno MYR"
                }
            }
        }

        if (sourceNote.isBlank()) {
            sourceNote = "Tiada sumber OHLCV dapat dicapai buat masa ini."
        }

        val (validCandles, audit) = MarketDataQualityGate.validateCandles(rawCandles, timeframe, effectiveTicker, now)
        PairDetailFetchResult(
            candles = validCandles,
            qualityAudit = audit,
            orderBook = orderBook,
            recentTrades = trades,
            candleSourceNote = sourceNote,
            resolvedTicker = if (ticker == null) effectiveTicker else null
        )
    }

    private fun parseTickerDto(
        dto: LunoTickerDto,
        now: Long,
        fallbackPair: String? = null
    ): CanonicalTicker? {
        val rawPair = dto.pair.ifBlank { fallbackPair.orEmpty() }.trim().uppercase(Locale.US)
        if (rawPair.isBlank()) return null
        val parsedBid = dto.bid?.toDoubleOrNull()?.takeIf { it > 0.0 }
        val parsedAsk = dto.ask?.toDoubleOrNull()?.takeIf { it > 0.0 }
        val parsedLast = dto.lastTrade?.toDoubleOrNull()?.takeIf { it > 0.0 }
            ?: when {
                parsedBid != null && parsedAsk != null -> (parsedBid + parsedAsk) / 2.0
                parsedBid != null -> parsedBid
                parsedAsk != null -> parsedAsk
                else -> null
            } ?: return null

        val bid = parsedBid ?: parsedLast
        val ask = parsedAsk ?: parsedLast
        val vol = dto.rolling24HourVolume?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val mid = ((bid + ask) / 2.0).coerceAtLeast(1e-9)
        val spreadBps = ((ask - bid).coerceAtLeast(0.0) / mid) * 10_000.0
        val (base, quote) = splitPair(rawPair)
        val eventTs = normalizeEpochMs(dto.timestamp, now)

        return CanonicalTicker(
            pair = rawPair,
            baseAsset = base,
            quoteAsset = quote,
            exchange = "Luno",
            lastPrice = parsedLast,
            bidPrice = bid,
            askPrice = ask,
            volume24hBase = vol,
            spreadBps = spreadBps,
            eventTimestampUtcMs = eventTs,
            receivedTimestampUtcMs = now,
            status = dto.status ?: "ACTIVE",
            qualityState = MarketDataQualityGate.evaluateTickerFreshness(eventTs, now)
        )
    }

    private fun normalizeEpochMs(rawTs: Long, nowMs: Long): Long {
        return when {
            rawTs <= 0L -> nowMs
            rawTs < 10_000_000_000L -> rawTs * 1000L // Convert epoch seconds to ms if needed
            else -> rawTs
        }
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

    suspend fun discoverAndScanLunoMarket(
        config: UserScanConfig,
        existingTickers: List<CanonicalTicker>,
        news: List<NewsItem>
    ): CoinDiscoveryScanSummary = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val excluded = mutableListOf<ExcludedPairInfo>()

        // Discover all live Luno spot pairs dynamically (fallback to existing tickers if bulk endpoint fails)
        val rawDiscoveredTickers: List<CanonicalTicker> = try {
            rateLimiter.acquire()
            val response = lunoApi.getTickers()
            val parsed = response.tickers.mapNotNull { dto ->
                val rawPair = dto.pair.trim().uppercase()
                val t = parseTickerDto(dto, now)
                if (t == null && rawPair.isNotBlank()) {
                    excluded.add(ExcludedPairInfo(rawPair, "Harga/status ticker tidak sah"))
                }
                t
            }
            if (parsed.isNotEmpty()) parsed else existingTickers
        } catch (_: Exception) {
            existingTickers
        }

        val tickerByPair = rawDiscoveredTickers.associateBy { it.pair.uppercase() }
        val targetUniverse: List<CanonicalTicker>
        val unsupportedRequested = mutableListOf<CoinDiscoveryAnalysis>()

        if (config.selectedUniversePairs.isNotEmpty()) {
            val chosen = mutableListOf<CanonicalTicker>()
            for (req in config.selectedUniversePairs) {
                val clean = req.trim().uppercase()
                val found = tickerByPair[clean]
                if (found != null) {
                    chosen.add(found)
                } else {
                    val reason = "Pasangan $clean tidak disokong atau tidak aktif di Luno."
                    excluded.add(ExcludedPairInfo(clean, reason))
                    unsupportedRequested.add(CoinDiscoveryEngine.evaluateUnsupportedOrMissingPair(clean, config, reason))
                }
            }
            targetUniverse = chosen
        } else {
            val activePairs = rawDiscoveredTickers.filter { t ->
                val (ok, reason) = CoinDiscoveryEngine.isSupportedAndActivePair(t)
                if (!ok) {
                    excluded.add(ExcludedPairInfo(t.pair, reason ?: "Tidak aktif"))
                }
                ok
            }
            // Prioritize MYR pairs + user watchlist + XBTMYR benchmark, capped safely for rate limits
            val watchSet = config.watchlistPairs.toSet()
            targetUniverse = activePairs
                .sortedWith(
                    compareByDescending<CanonicalTicker> { it.pair == "XBTMYR" }
                        .thenByDescending { it.pair in watchSet }
                        .thenByDescending { it.pair.endsWith("MYR") }
                        .thenByDescending { it.volume24hBase * it.lastPrice }
                )
                .take(14)
        }

        val semaphore = Semaphore(3)
        val bundles = coroutineScope {
            targetUniverse.map { ticker ->
                async {
                    semaphore.withPermit {
                        val details = fetchPairDetails(ticker.pair, config.preferredTimeframe, ticker)
                        PairScanBundle(
                            ticker = details.resolvedTicker ?: ticker,
                            candles = details.candles,
                            orderBook = details.orderBook,
                            candleSourceNote = details.candleSourceNote
                        )
                    }
                }
            }.awaitAll()
        }

        val btcTicker = tickerByPair["XBTMYR"] ?: tickerByPair["XBTUSDC"]
        val btcBundle = bundles.find { it.ticker.pair == (btcTicker?.pair ?: "XBTMYR") }
        val btcCandles = btcBundle?.candles ?: if (btcTicker != null) {
            fetchPairDetails(btcTicker.pair, config.preferredTimeframe, btcTicker).candles
        } else {
            emptyList()
        }

        val priceMap = rawDiscoveredTickers.associate { it.pair.uppercase() to it.lastPrice }
        evaluateExpiredPaperSignals(priceMap, config)
        val historicalSignals = db.paperSignalDao().getAllSignalsOnce()

        val baseSummary = CoinDiscoveryEngine.scanMarket(
            bundles = bundles,
            excludedPairsInput = excluded,
            btcCandles = btcCandles,
            news = news,
            config = config,
            historicalSignals = historicalSignals,
            nowUtcMs = now
        )

        val generatedAlerts = CoinDiscoveryEngine.generateAlerts(baseSummary.analyses, now)
        var newAlertsInserted = 0
        for (alert in generatedAlerts) {
            val rowId = db.scannerAlertDao().insertAlertIfNew(
                ScannerAlertEntity(
                    alertId = "ALT-" + UUID.randomUUID().toString().take(8).uppercase(),
                    dedupKey = alert.dedupKey,
                    pair = alert.pair,
                    alertType = alert.alertType,
                    severity = alert.severity,
                    title = alert.title,
                    message = alert.message,
                    createdAtUtcMs = alert.createdAtUtcMs,
                    isRead = false
                )
            )
            if (rowId != -1L) newAlertsInserted++
        }

        val mergedAnalyses = (baseSummary.analyses + unsupportedRequested).sortedByDescending { it.rankScore }
        val finalSummary = baseSummary.copy(
            analyses = mergedAnalyses,
            newAlertsCount = newAlertsInserted
        )

        logAudit(
            category = "COIN_DISCOVERY",
            provider = "LunoCoinDiscoveryEngine",
            modelId = config.preferredTimeframe.label,
            escalationTrigger = "USER_SCAN",
            dataStatus = "${finalSummary.eligiblePairsCount}/${finalSummary.totalPairsSeen} ELIGIBLE",
            latencyMs = System.currentTimeMillis() - now,
            estimatedTokens = 0,
            outputStatus = finalSummary.dailyReport.overallActionLabel,
            summary = "Imbasan Luno: ${finalSummary.eligiblePairsCount} layak, ${finalSummary.excludedPairs.size} dikecualikan, $newAlertsInserted amaran baharu."
        )

        finalSummary
    }

    suspend fun recordImmutablePaperSignal(
        analysis: CoinDiscoveryAnalysis,
        config: UserScanConfig
    ): Boolean {
        val price = analysis.currentPrice ?: return false
        val rr = analysis.estimatedNetRiskReward ?: return false
        if (analysis.classification == CoinClassification.INSUFFICIENT_DATA) return false

        val now = System.currentTimeMillis()
        val signal = PaperSignalEntity(
            signalId = "SIG-" + UUID.randomUUID().toString().take(8).uppercase(),
            timestampUtcMs = now,
            coin = analysis.coin,
            pair = analysis.tradingPair,
            classification = analysis.classification.name,
            referencePrice = price,
            horizonHours = analysis.forecastHorizonHours,
            expiryAtUtcMs = now + analysis.forecastHorizonHours * 3600_000L,
            targetPrice = rr.targetPrice,
            invalidationPrice = rr.invalidationLevel,
            validatedProbability = if (analysis.validatedProbability.isValidated) {
                analysis.validatedProbability.outOfSampleWinRate
            } else null,
            setupScore = analysis.setupScore,
            regime = analysis.regime.name,
            supportingEvidence = analysis.supportingEvidence.take(3).joinToString(" | "),
            outcomeStatus = "PENDING"
        )
        db.paperSignalDao().insertImmutableSignal(signal)
        logAudit(
            category = "PAPER_SIGNAL",
            provider = "PaperSignalTracker",
            modelId = config.preferredTimeframe.label,
            escalationTrigger = "IMMUTABLE_RECORD",
            dataStatus = analysis.dataStatus.label,
            latencyMs = 0L,
            estimatedTokens = 0,
            outputStatus = "PENDING",
            summary = "Signal kertas ${signal.signalId}: ${signal.pair} (${signal.classification}) tempoh ${signal.horizonHours}j."
        )
        return true
    }

    suspend fun evaluateExpiredPaperSignals(
        currentPrices: Map<String, Double>,
        config: UserScanConfig = UserScanConfig()
    ): Int {
        val now = System.currentTimeMillis()
        val pending = db.paperSignalDao().getPendingSignals()
        var evaluated = 0
        val costBps = config.takerFeeBps * 2.0 + config.baseSlippageBps * 2.0 + 15.0
        for (sig in pending) {
            if (now >= sig.expiryAtUtcMs) {
                val outcome = PerformanceAnalyticsEngine.evaluateSignal(
                    signal = sig,
                    currentPrice = currentPrices[sig.pair],
                    roundTripCostBps = costBps
                )
                db.paperSignalDao().evaluatePendingSignal(
                    id = sig.signalId,
                    status = outcome.status,
                    price = outcome.evaluatedPrice,
                    evaluatedAt = now,
                    netReturnPct = outcome.netReturnPctAfterCosts,
                    brier = outcome.brierScore,
                    logLoss = outcome.logLoss
                )
                evaluated++
            }
        }
        return evaluated
    }

    suspend fun fetchQuantumDataBundle(
        pair: String,
        currentTickers: List<CanonicalTicker>
    ): QuantumDataBundle = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val ticker = currentTickers.find { it.pair.equals(pair, ignoreCase = true) }
        val baseDetails = fetchPairDetails(pair, ChartTimeframe.H1, ticker)
        val effectiveTicker = baseDetails.resolvedTicker ?: ticker

        val semaphore = Semaphore(3)
        val otherHorizons = QuantumHorizon.entries.filter { it.sourceTimeframe != ChartTimeframe.H1 }

        val horizonMap = coroutineScope {
            val deferred = otherHorizons.map { horizon ->
                async {
                    semaphore.withPermit {
                        horizon to fetchRawCandlesOnly(pair, horizon.sourceTimeframe, now)
                    }
                }
            }
            val btcPair = when {
                pair.startsWith("XBT", true) -> null
                currentTickers.any { it.pair == "XBTMYR" } -> "XBTMYR"
                else -> "XBTMYR"
            }
            val crossPair = when {
                pair.startsWith("ETH", true) -> "XBTMYR"
                else -> "ETHMYR"
            }
            val btcDeferred = async {
                semaphore.withPermit {
                    if (btcPair != null) fetchRawCandlesOnly(btcPair, ChartTimeframe.H4, now) else emptyList()
                }
            }
            val crossDeferred = async {
                semaphore.withPermit {
                    fetchRawCandlesOnly(crossPair, ChartTimeframe.H4, now)
                }
            }

            val map = mutableMapOf<QuantumHorizon, List<OhlcvCandle>>()
            map[QuantumHorizon.H4] = baseDetails.candles
            deferred.awaitAll().forEach { (h, list) -> map[h] = list }

            val btcList = btcDeferred.await().ifEmpty { map[QuantumHorizon.H24].orEmpty() }
            val crossList = crossDeferred.await()

            QuantumDataBundle(
                ticker = effectiveTicker,
                orderBook = baseDetails.orderBook,
                recentTrades = baseDetails.recentTrades,
                candlesByHorizon = map,
                btcCandlesForCorrelation = btcList,
                crossAssetCandles = crossList
            )
        }
        horizonMap
    }

    private suspend fun fetchRawCandlesOnly(
        pair: String,
        timeframe: ChartTimeframe,
        now: Long
    ): List<OhlcvCandle> {
        val (base, quote) = splitPair(pair)
        val lunoKey = keyStoreManager.getSecret("luno_ro_key")
        val lunoSecret = keyStoreManager.getSecret("luno_ro_secret")
        if (!lunoKey.isNullOrBlank() && !lunoSecret.isNullOrBlank()) {
            try {
                rateLimiter.acquire()
                val creds = Base64.encodeToString("$lunoKey:$lunoSecret".toByteArray(), Base64.NO_WRAP)
                val since = now - (timeframe.lunoSeconds * 1000L * 400L)
                val res = lunoApi.getCandles("Basic $creds", pair, since, timeframe.lunoSeconds)
                val parsed = res.candles.mapNotNull { c ->
                    val o = c.open.toDoubleOrNull() ?: return@mapNotNull null
                    val h = c.high.toDoubleOrNull() ?: return@mapNotNull null
                    val l = c.low.toDoubleOrNull() ?: return@mapNotNull null
                    val cl = c.close.toDoubleOrNull() ?: return@mapNotNull null
                    val v = c.volume.toDoubleOrNull() ?: 0.0
                    OhlcvCandle(
                        openTimeUtcMs = normalizeEpochMs(c.timestamp, now),
                        open = o,
                        high = h,
                        low = l,
                        close = cl,
                        volume = v,
                        isClosed = true,
                        source = "Luno Exchange Candles",
                        quoteCurrency = quote
                    )
                }
                if (parsed.isNotEmpty()) return parsed
            } catch (_: Exception) {
                // Fall back to public OHLCV
            }
        }

        val fsym = if (base == "XBT") "BTC" else base
        val tsym = if (quote == "USDC") "USD" else quote
        val primaryItems = try {
            val ccRes = publicApi.getCandles(
                endpoint = timeframe.ccEndpoint,
                fsym = fsym,
                tsym = tsym,
                limit = 400,
                aggregate = timeframe.aggregate
            )
            ccRes.data?.candles.orEmpty().filter { it.open > 0.0 && it.high > 0.0 && it.low > 0.0 && it.close > 0.0 }
        } catch (_: Exception) {
            emptyList()
        }
        if (primaryItems.isNotEmpty()) {
            return primaryItems.mapIndexed { idx, c ->
                OhlcvCandle(
                    openTimeUtcMs = c.time * 1000L,
                    open = c.open,
                    high = c.high,
                    low = c.low,
                    close = c.close,
                    volume = c.volumefrom,
                    isClosed = idx < primaryItems.lastIndex,
                    source = "CryptoCompare Public OHLCV",
                    quoteCurrency = tsym
                )
            }
        }

        if (tsym == "MYR") {
            val usdItems = try {
                val usdRes = publicApi.getCandles(
                    endpoint = timeframe.ccEndpoint,
                    fsym = fsym,
                    tsym = "USD",
                    limit = 400,
                    aggregate = timeframe.aggregate
                )
                usdRes.data?.candles.orEmpty().filter { it.open > 0.0 && it.high > 0.0 && it.low > 0.0 && it.close > 0.0 }
            } catch (_: Exception) {
                emptyList()
            }
            if (usdItems.isNotEmpty()) {
                return usdItems.mapIndexed { idx, c ->
                    OhlcvCandle(
                        openTimeUtcMs = c.time * 1000L,
                        open = c.open,
                        high = c.high,
                        low = c.low,
                        close = c.close,
                        volume = c.volumefrom,
                        isClosed = idx < usdItems.lastIndex,
                        source = "CryptoCompare Public OHLCV (USD Benchmark)",
                        quoteCurrency = "USD"
                    )
                }
            }
        }
        return emptyList()
    }

    suspend fun saveImmutableQuantumHorizonForecasts(report: QuantumForecastReport): Int {
        val refPrice = report.currentPrice?.takeIf { it > 0.0 } ?: return 0
        val now = report.generatedAtUtcMs
        var saved = 0
        val ensembleLabel = buildString {
            append(report.aiEnsemble.deepSeekDirection ?: "DS:N/A")
            if (report.aiEnsemble.geminiInvoked) {
                append("|GEM:${report.aiEnsemble.geminiDirection ?: "N/A"}")
            }
            if (report.aiEnsemble.modelsDisagree) {
                append("|DISAGREE")
            }
        }
        for (h in report.horizonForecasts) {
            val dist = h.distribution ?: continue
            val expiryMs = now + (h.horizon.durationHours * 3600_000.0).toLong()
            val entity = QuantumForecastEntity(
                quantumId = "QFC-" + UUID.randomUUID().toString().take(8).uppercase(),
                timestampUtcMs = now,
                pair = report.pair,
                horizonCode = h.horizon.code,
                expiryAtUtcMs = expiryMs,
                referencePrice = refPrice,
                pBullish = h.probabilities.directionalBullishPct / 100.0,
                pBearish = h.probabilities.directionalBearishPct / 100.0,
                pNeutral = h.probabilities.directionalNeutralPct / 100.0,
                expectedPrice = dist.expectedPrice,
                medianPrice = dist.medianPrice,
                p10Price = dist.p10Price,
                p90Price = dist.p90Price,
                regime = h.regime.name,
                calibrationStatus = h.probabilities.calibrationStatus.name,
                actionDecision = h.actionDecision.name,
                modelVersion = "Quantum-v1.0 ($ensembleLabel)",
                dataSource = h.candleSource,
                outcomeStatus = "PENDING"
            )
            db.quantumForecastDao().insertImmutableForecast(entity)
            saved++
        }
        if (saved > 0) {
            logAudit(
                category = "QUANTUM_FORECAST",
                provider = "QuantumForecastEngine",
                modelId = "Quantum-v1.0",
                escalationTrigger = if (report.aiEnsemble.geminiInvoked) "ENSEMBLE_DEEP" else "QUANT_STAGE1",
                dataStatus = report.overallDecision.name,
                latencyMs = 0L,
                estimatedTokens = 0,
                outputStatus = "IMMUTABLE_SAVED ($saved)",
                summary = "$saved ramalan Quantum kekal (${report.pair}) disimpan sebelum hasil diketahui."
            )
        }
        return saved
    }

    suspend fun evaluateExpiredQuantumForecasts(currentPrices: Map<String, Double>): Int {
        val now = System.currentTimeMillis()
        val pending = db.quantumForecastDao().getPendingQuantumForecasts()
        var evaluated = 0
        for (fc in pending) {
            if (now >= fc.expiryAtUtcMs) {
                val res = QuantumCalibrationAndDistributionEngine.evaluateForecastOutcome(
                    forecast = fc,
                    actualPrice = currentPrices[fc.pair.uppercase()]
                )
                db.quantumForecastDao().settlePendingForecast(
                    id = fc.quantumId,
                    outcomeStatus = res.outcomeStatus,
                    actualPrice = res.actualPrice,
                    evaluatedAt = now,
                    brier = res.multiClassBrier,
                    logLoss = res.multiClassLogLoss,
                    absError = res.absError,
                    squaredError = res.squaredError
                )
                evaluated++
            }
        }
        return evaluated
    }

    suspend fun savePointInTimeSnapshot(report: QuantumForecastReport) {
        val candleSummary = report.horizonForecasts.joinToString(",") { "${it.horizon.code}:${it.candleCount}" }
        val lineageSummary = report.dataLineage.joinToString(" | ") {
            "${it.datasetName}[src=${it.source},lag=${it.lagMs ?: -1}ms,conflict=${it.conflictDetected}]"
        }
        val tickerLineage = report.dataLineage.firstOrNull()
        val entity = PointInTimeSnapshotEntity(
            snapshotId = "PIT-" + UUID.randomUUID().toString().take(8).uppercase(),
            quantumReportId = report.reportId,
            pair = report.pair,
            decisionTimeUtcMs = report.generatedAtUtcMs,
            tickerLastPrice = report.currentPrice,
            tickerEventUtcMs = tickerLineage?.eventTimestampUtcMs,
            orderBookSpreadBps = report.executionAudit?.simulatedSpreadBps,
            candleCountsSummary = candleSummary,
            newsCountUsed = report.newsIntel.items.size,
            lineageJson = lineageSummary,
            inputHashSha256 = report.inputHashSha256 ?: "",
            systemHealth = report.systemHealth.name,
            deploymentMode = report.deploymentGate?.mode?.name ?: "SHADOW_MODE"
        )
        db.pointInTimeSnapshotDao().insertImmutableSnapshot(entity)
    }

    suspend fun ensureDefaultChampionModel(): ModelGovernanceEntity {
        val existing = db.modelGovernanceDao().getActiveChampion()
        if (existing != null) return existing
        val all = db.modelGovernanceDao().getAllVersionsOnce()
        if (all.isNotEmpty()) {
            val latest = all.first()
            db.modelGovernanceDao().activateVersion(latest.versionId)
            return latest.copy(isActive = true, role = "CHAMPION")
        }
        val baseline = ModelGovernanceEntity(
            versionId = "Quantum-v1.5-GEN15",
            modelName = "Quantum Institutional Engine",
            role = "CHAMPION",
            promptVersion = "GEN15-PIT-v1",
            paramsSummary = "TempScale(n<50->1.55/1.85), Band=max(0.70%,0.5ATR), Fee=0.70%, StudentT(df=4)",
            changeReason = "Konfigurasi asas institusi GEN15 dengan kalibrasi keselamatan.",
            oosBrier = null,
            oosReturnPct = null,
            trialCountAtEval = 1,
            isActive = true,
            createdAtUtcMs = System.currentTimeMillis()
        )
        db.modelGovernanceDao().upsertModelVersion(baseline)
        return baseline
    }

    suspend fun registerChallengerModel(
        versionId: String,
        paramsSummary: String,
        changeReason: String,
        oosBrier: Double?,
        oosReturnPct: Double?,
        trialCount: Int
    ): ModelGovernanceEntity {
        val challenger = ModelGovernanceEntity(
            versionId = versionId,
            modelName = "Quantum Challenger",
            role = "CHALLENGER",
            promptVersion = "GEN15-PIT-v1",
            paramsSummary = paramsSummary,
            changeReason = changeReason,
            oosBrier = oosBrier,
            oosReturnPct = oosReturnPct,
            trialCountAtEval = trialCount,
            isActive = false,
            createdAtUtcMs = System.currentTimeMillis()
        )
        db.modelGovernanceDao().upsertModelVersion(challenger)
        return challenger
    }

    suspend fun promoteChallengerIfValid(versionId: String, validatedBacktestCount: Int): Pair<Boolean, String> {
        // Section 6: Forbid promoting a challenger on only a single backtest
        if (validatedBacktestCount < 2) {
            return false to "Promosi disekat (Seksyen 6): Memerlukan >= 2 ujian walk-forward/multi-aset yang lulus sebelum menukar Champion."
        }
        val all = db.modelGovernanceDao().getAllVersionsOnce()
        val target = all.find { it.versionId == versionId } ?: return false to "Versi $versionId tidak ditemui."
        db.modelGovernanceDao().deactivateAll()
        db.modelGovernanceDao().activateVersion(target.versionId)
        logAudit(
            category = "MODEL_GOVERNANCE",
            provider = "GovernanceEngine",
            modelId = target.versionId,
            escalationTrigger = "CHALLENGER_PROMOTION",
            dataStatus = "PROMOTED",
            latencyMs = 0L,
            estimatedTokens = 0,
            outputStatus = "CHAMPION_ACTIVE",
            summary = "Model ${target.versionId} dinaikkan ke CHAMPION selepas $validatedBacktestCount ujian sah."
        )
        return true to "Model ${target.versionId} diaktifkan sebagai CHAMPION."
    }

    suspend fun rollbackActiveModel(): Pair<Boolean, String> {
        val all = db.modelGovernanceDao().getAllVersionsOnce().sortedByDescending { it.createdAtUtcMs }
        val active = all.firstOrNull { it.isActive }
        val fallback = all.firstOrNull { !it.isActive && it.role != "ROLLED_BACK" }
        if (active == null || fallback == null) {
            return false to "Tiada versi terdahulu yang tersedia untuk rollback."
        }
        db.modelGovernanceDao().markRolledBack(active.versionId)
        db.modelGovernanceDao().upsertModelVersion(
            fallback.copy(isActive = true, role = "CHAMPION", rolledBackFromVersionId = active.versionId)
        )
        logAudit(
            category = "MODEL_GOVERNANCE",
            provider = "GovernanceEngine",
            modelId = fallback.versionId,
            escalationTrigger = "INSTANT_ROLLBACK",
            dataStatus = "ROLLED_BACK",
            latencyMs = 0L,
            estimatedTokens = 0,
            outputStatus = "ROLLBACK_OK",
            summary = "Rollback serta-merta daripada ${active.versionId} kembali ke ${fallback.versionId}."
        )
        return true to "Rollback berjaya: ${active.versionId} -> ${fallback.versionId}."
    }

    suspend fun markAlertRead(alertId: String) {
        db.scannerAlertDao().markAlertRead(alertId)
    }

    suspend fun markAllAlertsRead() {
        db.scannerAlertDao().markAllRead()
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
