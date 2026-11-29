package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.DualModelRouter
import com.example.data.ai.UniversalAiClient
import com.example.data.local.AuditLogEntity
import com.example.data.local.ExperimentEntity
import com.example.data.local.ForecastEntity
import com.example.data.local.PaperPositionEntity
import com.example.data.local.PaperTradeEntity
import com.example.data.model.AiProviderConfig
import com.example.data.model.AiProviderType
import com.example.data.model.AnalysisReport
import com.example.data.model.AppLanguage
import com.example.data.model.BacktestConfig
import com.example.data.model.BacktestResult
import com.example.data.model.CanonicalTicker
import com.example.data.model.ChartTimeframe
import com.example.data.model.DataQualityState
import com.example.data.model.GeminiEscalationMode
import com.example.data.model.IndicatorSnapshot
import com.example.data.model.MarketTrade
import com.example.data.model.NewsItem
import com.example.data.model.OhlcvCandle
import com.example.data.model.OperatingMode
import com.example.data.model.OrderBookSnapshot
import com.example.data.model.SetupScoreBreakdown
import com.example.data.repository.LunoRepository
import com.example.domain.analytics.BacktestEngine
import com.example.domain.analytics.CalibrationSummary
import com.example.domain.analytics.ForecastEvaluator
import com.example.domain.analytics.IndicatorEngine
import com.example.domain.analytics.SetupScoringEngine
import com.example.domain.quality.QualityAuditReport
import com.example.security.PersistedAppPreferences
import com.example.security.PromptInjectionGuard
import com.example.security.SecureKeyStoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class HubSection {
    HUB_MENU,
    NEWS,
    FORECASTS,
    PAPER_SIM,
    AI_SETTINGS,
    DATA_SOURCES,
    RESEARCH_LAB,
    AUDIT_LOGS
}

data class LunoUiState(
    val language: AppLanguage = AppLanguage.BM,
    val darkTheme: Boolean = true,
    val timezoneId: String = "Asia/Kuala_Lumpur",
    val selectedPair: String = "XBTMYR",
    val selectedTimeframe: ChartTimeframe = ChartTimeframe.H1,
    val operatingMode: OperatingMode = OperatingMode.DEEP_RESEARCH,
    val isLoadingMarkets: Boolean = false,
    val marketError: String? = null,
    val lastSyncUtcMs: Long = 0L,
    val tickers: List<CanonicalTicker> = emptyList(),
    val isLoadingDetails: Boolean = false,
    val candles: List<OhlcvCandle> = emptyList(),
    val candleSourceNote: String = "Belum dimuatkan",
    val qualityAudit: QualityAuditReport? = null,
    val orderBook: OrderBookSnapshot? = null,
    val recentTrades: List<MarketTrade> = emptyList(),
    val indicators: IndicatorSnapshot? = null,
    val setupScore: SetupScoreBreakdown? = null,
    val news: List<NewsItem> = emptyList(),
    val newsError: String? = null,
    val isRunningAi: Boolean = false,
    val aiError: String? = null,
    val latestReport: AnalysisReport? = null,
    val uploadedChartPreview: Bitmap? = null,
    val visionAnalysisText: String? = null,
    val isRunningVision: Boolean = false,
    val providers: List<AiProviderConfig> = defaultProviders(),
    val escalationMode: GeminiEscalationMode = GeminiEscalationMode.RULE_BASED,
    val geminiCallsToday: Int = 0,
    val geminiDailyLimit: Int = 20,
    val connectionTestStatus: String? = null,
    val isTestingConnection: Boolean = false,
    val paperActionMessage: String? = null,
    val latestBacktest: BacktestResult? = null,
    val injectionTestResults: List<Pair<String, Boolean>> = emptyList(),
    val rateLimiterTokens: Int = 240,
    val rateLimiterStats: Pair<Long, Long> = 0L to 0L,
    val activeHubSection: HubSection = HubSection.HUB_MENU,
    val showEmaOverlay: Boolean = true,
    val showBollingerOverlay: Boolean = false,
    val showZonesOverlay: Boolean = true,
    val secretRevision: Int = 0,
    val lunoKeySaveStatus: String? = null
)

fun defaultProviders(): List<AiProviderConfig> = listOf(
    AiProviderConfig(
        id = "gemini_firebase",
        providerType = AiProviderType.GEMINI_FIREBASE,
        displayName = "Gemini (Firebase AI Logic)",
        baseUrl = "firebase-ai-logic",
        modelId = "gemini-3.8-flash",
        enabled = true,
        isRoutineDefault = false,
        isDeepReviewer = true
    ),
    AiProviderConfig(
        id = "gemini_argon",
        providerType = AiProviderType.GEMINI_FIREBASE,
        displayName = "Gemini 4 Argon (Deep Reviewer)",
        baseUrl = "firebase-ai-logic",
        modelId = "gemini-4-argon",
        enabled = true,
        isRoutineDefault = false,
        isDeepReviewer = false
    ),
    AiProviderConfig(
        id = "deepseek_main",
        providerType = AiProviderType.DEEPSEEK,
        displayName = "DeepSeek API",
        baseUrl = "https://api.deepseek.com/v1",
        modelId = "deepseek-chat",
        enabled = true,
        isRoutineDefault = true,
        isDeepReviewer = false
    ),
    AiProviderConfig(
        id = "openrouter_alt",
        providerType = AiProviderType.OPENROUTER,
        displayName = "OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        modelId = "deepseek/deepseek-chat",
        enabled = false
    ),
    AiProviderConfig(
        id = "openai_compat",
        providerType = AiProviderType.OPENAI_COMPAT,
        displayName = "OpenAI / Compatible",
        baseUrl = "https://api.openai.com/v1",
        modelId = "gpt-4o-mini",
        enabled = false
    ),
    AiProviderConfig(
        id = "groq_fast",
        providerType = AiProviderType.GROQ,
        displayName = "Groq",
        baseUrl = "https://api.groq.com/openai/v1",
        modelId = "llama-3.3-70b-versatile",
        enabled = false
    ),
    AiProviderConfig(
        id = "anthropic_claude",
        providerType = AiProviderType.ANTHROPIC,
        displayName = "Anthropic Claude",
        baseUrl = "https://api.anthropic.com/v1",
        modelId = "claude-3-5-sonnet-latest",
        enabled = false
    ),
    AiProviderConfig(
        id = "custom_openai",
        providerType = AiProviderType.CUSTOM,
        displayName = "Custom OpenAI Endpoint",
        baseUrl = "https://api.openai.com/v1",
        modelId = "gpt-4o-mini",
        enabled = false
    )
)

class LunoAiViewModel(application: Application) : AndroidViewModel(application) {

    val keyStoreManager = SecureKeyStoreManager(application)
    private val repository = LunoRepository(application, keyStoreManager)
    private val aiClient = UniversalAiClient(application, keyStoreManager)
    private val router = DualModelRouter(aiClient)

    private val _uiState = MutableStateFlow(loadInitialUiState())
    val uiState: StateFlow<LunoUiState> = _uiState.asStateFlow()

    val forecasts: StateFlow<List<ForecastEntity>> = repository.forecasts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paperPositions: StateFlow<List<PaperPositionEntity>> = repository.paperPositions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paperTrades: StateFlow<List<PaperTradeEntity>> = repository.paperTrades
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val experiments: StateFlow<List<ExperimentEntity>> = repository.experiments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshAllMarketData()
    }

    private fun loadInitialUiState(): LunoUiState {
        val prefs = keyStoreManager.loadPreferences()
        val savedProviders = keyStoreManager.loadProviders(defaultProviders())
        return LunoUiState(
            language = prefs.language,
            darkTheme = prefs.darkTheme,
            timezoneId = prefs.timezoneId,
            escalationMode = prefs.escalationMode,
            providers = savedProviders
        )
    }

    private fun persistPreferences(state: LunoUiState) {
        keyStoreManager.savePreferences(
            PersistedAppPreferences(
                language = state.language,
                darkTheme = state.darkTheme,
                timezoneId = state.timezoneId,
                escalationMode = state.escalationMode
            )
        )
    }

    fun setLanguage(lang: AppLanguage) {
        _uiState.update { it.copy(language = lang).also(::persistPreferences) }
    }

    fun toggleTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme).also(::persistPreferences) }
    }

    fun setTimezone(tzId: String) {
        _uiState.update { it.copy(timezoneId = tzId).also(::persistPreferences) }
    }

    fun setActiveHubSection(section: HubSection) {
        _uiState.update { it.copy(activeHubSection = section) }
    }

    fun setOperatingMode(mode: OperatingMode) {
        _uiState.update { it.copy(operatingMode = mode) }
    }

    fun setEscalationMode(mode: GeminiEscalationMode) {
        _uiState.update { it.copy(escalationMode = mode).also(::persistPreferences) }
    }

    fun toggleEmaOverlay() {
        _uiState.update { it.copy(showEmaOverlay = !it.showEmaOverlay) }
    }

    fun toggleBollingerOverlay() {
        _uiState.update { it.copy(showBollingerOverlay = !it.showBollingerOverlay) }
    }

    fun toggleZonesOverlay() {
        _uiState.update { it.copy(showZonesOverlay = !it.showZonesOverlay) }
    }

    fun selectPair(pair: String) {
        _uiState.update { it.copy(selectedPair = pair, latestReport = null) }
        loadPairDetails(pair, _uiState.value.selectedTimeframe)
    }

    fun selectTimeframe(tf: ChartTimeframe) {
        _uiState.update { it.copy(selectedTimeframe = tf) }
        loadPairDetails(_uiState.value.selectedPair, tf)
    }

    fun refreshAllMarketData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMarkets = true, marketError = null) }
            val result = repository.fetchLunoTickers()
            val newsRes = repository.fetchAndSanitizeNews()
            val tokens = repository.getRateLimiterTokens()
            val stats = repository.getRateLimiterStats()

            if (result.tickers.isNotEmpty()) {
                val priceMap = result.tickers.associate { it.pair to it.lastPrice }
                repository.evaluateExpiredForecasts(priceMap)
            }

            _uiState.update { state ->
                val activePair = if (result.tickers.any { it.pair == state.selectedPair }) {
                    state.selectedPair
                } else {
                    result.tickers.firstOrNull()?.pair ?: state.selectedPair
                }
                state.copy(
                    isLoadingMarkets = false,
                    tickers = result.tickers,
                    marketError = result.errorMessage,
                    lastSyncUtcMs = result.fetchedAtUtcMs,
                    selectedPair = activePair,
                    news = newsRes.first,
                    newsError = newsRes.second,
                    rateLimiterTokens = tokens,
                    rateLimiterStats = stats
                )
            }
            loadPairDetails(_uiState.value.selectedPair, _uiState.value.selectedTimeframe)
        }
    }

    private fun loadPairDetails(pair: String, timeframe: ChartTimeframe) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDetails = true) }
            val ticker = _uiState.value.tickers.find { it.pair == pair }
            val details = repository.fetchPairDetails(pair, timeframe, ticker)
            val indicators = IndicatorEngine.analyze(details.candles, timeframe)

            val htfAligned = if (timeframe != ChartTimeframe.D1 && details.candles.size >= 30) {
                val sma20 = indicators?.sma20
                if (sma20 != null) indicators.latestClose > sma20 else null
            } else {
                null
            }

            val score = SetupScoringEngine.evaluate(
                indicators = indicators,
                orderBook = details.orderBook,
                news = _uiState.value.news,
                higherTimeframeAligned = htfAligned,
                dataQuality = details.qualityAudit.overallState
            )

            val tokens = repository.getRateLimiterTokens()
            val stats = repository.getRateLimiterStats()

            _uiState.update {
                it.copy(
                    isLoadingDetails = false,
                    candles = details.candles,
                    candleSourceNote = details.candleSourceNote,
                    qualityAudit = details.qualityAudit,
                    orderBook = details.orderBook,
                    recentTrades = details.recentTrades,
                    indicators = indicators,
                    setupScore = score,
                    rateLimiterTokens = tokens,
                    rateLimiterStats = stats
                )
            }
        }
    }

    fun selectQuickAiEngine(providerId: String) {
        val target = _uiState.value.providers.find { it.id == providerId } ?: return
        _uiState.update { state ->
            val updated = if (target.providerType == AiProviderType.GEMINI_FIREBASE) {
                state.providers.map {
                    if (it.providerType == AiProviderType.GEMINI_FIREBASE) {
                        it.copy(enabled = true, isDeepReviewer = it.id == providerId)
                    } else {
                        it
                    }
                }
            } else {
                state.providers.map {
                    if (it.id == providerId) {
                        it.copy(enabled = true, isRoutineDefault = true)
                    } else if (it.providerType != AiProviderType.GEMINI_FIREBASE) {
                        it.copy(isRoutineDefault = false)
                    } else {
                        it
                    }
                }
            }
            keyStoreManager.saveProviders(updated)
            state.copy(providers = updated)
        }
    }

    fun runAiAnalysis(userQuestion: String, forceDeepReview: Boolean) {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update { it.copy(isRunningAi = true, aiError = null) }

            val ticker = state.tickers.find { it.pair == state.selectedPair }
            val quality = state.qualityAudit?.overallState ?: DataQualityState.UNAVAILABLE
            val routineProvider = state.providers.find { it.isRoutineDefault && it.enabled }
            val geminiProvider = state.providers.find { it.isDeepReviewer && it.providerType == AiProviderType.GEMINI_FIREBASE }
                ?: state.providers.first { it.providerType == AiProviderType.GEMINI_FIREBASE }

            val outcome = router.executeResearchPipeline(
                pair = state.selectedPair,
                timeframe = state.selectedTimeframe,
                mode = state.operatingMode,
                language = state.language,
                userQuestion = userQuestion,
                ticker = ticker,
                indicators = state.indicators,
                orderBook = state.orderBook,
                setupScore = state.setupScore,
                news = state.news,
                dataQuality = quality,
                qualityNotes = state.qualityAudit?.notes.orEmpty(),
                routineProvider = routineProvider,
                geminiProvider = geminiProvider,
                escalationMode = state.escalationMode,
                geminiCallsToday = state.geminiCallsToday,
                geminiDailyLimit = state.geminiDailyLimit,
                forceDeepReview = forceDeepReview
            )

            repository.logAudit(
                category = "AI_ROUTING",
                provider = outcome.report.geminiModelUsed ?: outcome.report.routineModelUsed,
                modelId = outcome.report.geminiModelUsed ?: outcome.report.routineModelUsed,
                escalationTrigger = outcome.report.escalationReason,
                dataStatus = outcome.report.dataQualityState.label,
                latencyMs = outcome.report.estimatedLatencyMs,
                estimatedTokens = outcome.totalTokensEstimated,
                outputStatus = outcome.report.reviewStatus,
                summary = "Laporan ${outcome.report.reportId} (${state.selectedPair} ${state.selectedTimeframe.label})"
            )

            val errSummary = listOfNotNull(outcome.routineProviderError, outcome.geminiError)
                .takeIf { it.isNotEmpty() }
                ?.joinToString(" | ")

            _uiState.update {
                it.copy(
                    isRunningAi = false,
                    latestReport = outcome.report,
                    aiError = errSummary,
                    geminiCallsToday = it.geminiCallsToday + if (outcome.geminiWasCalled) 1 else 0
                )
            }
        }
    }

    fun analyzeChartScreenshot(uri: Uri, userQuestion: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningVision = true, visionAnalysisText = null) }
            val bitmap: Bitmap? = withContext(Dispatchers.IO) {
                decodeBitmapSafely(uri)
            }
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isRunningVision = false,
                        visionAnalysisText = if (it.language == AppLanguage.BM) {
                            "Gagal membaca fail imej carta. Cuba pilih fail PNG atau JPG lain."
                        } else {
                            "Failed to decode chart image. Please try another PNG or JPG file."
                        }
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(uploadedChartPreview = bitmap) }

            val currentState = _uiState.value
            val activeRoutine = currentState.providers.find {
                it.isRoutineDefault && it.enabled &&
                    it.providerType != AiProviderType.GEMINI_FIREBASE &&
                    it.providerType != AiProviderType.DEEPSEEK &&
                    keyStoreManager.hasSecret(it.id)
            }
            val result = aiClient.analyzeChartImage(
                bitmap = bitmap,
                userQuestion = userQuestion,
                languageCode = currentState.language.code,
                preferredExternalProvider = if (!aiClient.isFirebaseAvailable()) activeRoutine else null,
                fallbackExternalProviders = currentState.providers
            )
            repository.logAudit(
                category = "CHART_VISION",
                provider = result.providerName,
                modelId = result.modelId,
                escalationTrigger = "USER_IMAGE_UPLOAD",
                dataStatus = "IMAGE_ONLY_APPROXIMATION",
                latencyMs = result.latencyMs,
                estimatedTokens = result.estimatedTokens,
                outputStatus = if (result.success) "SUCCESS" else "ERROR",
                summary = result.errorMessage ?: "Analisis imej carta selesai."
            )
            _uiState.update {
                it.copy(
                    isRunningVision = false,
                    visionAnalysisText = if (result.success) result.rawText else result.errorMessage
                )
            }
        }
    }

    private fun decodeBitmapSafely(uri: Uri): Bitmap? {
        val resolver = getApplication<Application>().contentResolver
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = maxOf(info.size.width, info.size.height)
                    if (maxDim > 1440) {
                        val scale = 1440f / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 1440) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }
        } catch (_: Exception) {
            try {
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun registerForecastFromCurrentContext(direction: String, targetPct: Double, invalidationPct: Double, horizonHours: Int) {
        viewModelScope.launch {
            val state = _uiState.value
            val ticker = state.tickers.find { it.pair == state.selectedPair } ?: return@launch
            val ref = ticker.lastPrice
            val target = if (direction == "BULLISH") ref * (1.0 + targetPct / 100.0) else if (direction == "BEARISH") ref * (1.0 - targetPct / 100.0) else ref
            val invalid = if (direction == "BULLISH") ref * (1.0 - invalidationPct / 100.0) else ref * (1.0 + invalidationPct / 100.0)
            val modelLabel = state.latestReport?.let { "${it.routineModelUsed} / ${it.geminiModelUsed ?: "Tiada"}" } ?: "Enjin Deterministik"

            repository.registerImmutableForecast(
                pair = state.selectedPair,
                direction = direction,
                referencePrice = ref,
                targetPrice = target,
                invalidationPrice = invalid,
                horizonHours = horizonHours,
                confidenceLabel = state.latestReport?.confidenceLabel ?: "Eksperimental",
                modelManifest = modelLabel,
                rationale = state.indicators?.regimeRationale ?: "Pendaftaran manual berasaskan data semasa"
            )
        }
    }

    fun evaluateForecastsNow() {
        viewModelScope.launch {
            val priceMap = _uiState.value.tickers.associate { it.pair to it.lastPrice }
            repository.evaluateExpiredForecasts(priceMap)
        }
    }

    fun getCalibrationSummary(list: List<ForecastEntity>): CalibrationSummary =
        ForecastEvaluator.summarize(list)

    fun paperBuy(amountMyr: Double) {
        viewModelScope.launch {
            val state = _uiState.value
            val ticker = state.tickers.find { it.pair == state.selectedPair }
            if (ticker == null) {
                _uiState.update { it.copy(paperActionMessage = "Harga langsung tiada untuk simulasi.") }
                return@launch
            }
            val (_, msg) = repository.executePaperBuy(state.selectedPair, amountMyr, ticker.askPrice)
            _uiState.update { it.copy(paperActionMessage = msg) }
        }
    }

    fun paperSellAll(pair: String) {
        viewModelScope.launch {
            val ticker = _uiState.value.tickers.find { it.pair == pair }
            if (ticker == null) {
                _uiState.update { it.copy(paperActionMessage = "Harga bid langsung tiada untuk $pair.") }
                return@launch
            }
            val (_, msg) = repository.executePaperSellAll(pair, ticker.bidPrice)
            _uiState.update { it.copy(paperActionMessage = msg) }
        }
    }

    fun resetPaperPortfolio() {
        viewModelScope.launch {
            repository.resetPaperPortfolio()
            _uiState.update { it.copy(paperActionMessage = "Portfolio simulasi kertas ditetapkan semula.") }
        }
    }

    fun runWalkForwardBacktest(fastEma: Int, slowEma: Int, feeBps: Double, slippageBps: Double) {
        viewModelScope.launch {
            val state = _uiState.value
            val config = BacktestConfig(
                pair = state.selectedPair,
                timeframe = state.selectedTimeframe,
                feeBps = feeBps,
                slippageBps = slippageBps,
                fastEma = fastEma,
                slowEma = slowEma
            )
            val result = withContext(Dispatchers.Default) {
                BacktestEngine.runWalkForward(state.candles, config)
            }
            val status = when {
                result.totalTrades < 3 -> "INSUFFICIENT_SAMPLE"
                result.passedOutOfSampleGate -> "VALIDATED"
                else -> "REJECTED"
            }
            repository.saveExperiment(
                ExperimentEntity(
                    experimentId = result.experimentId,
                    pair = result.pair,
                    timeframe = result.timeframe.label,
                    hypothesis = "EMA($fastEma)/EMA($slowEma) + penapis RSI<=65 luar sampel",
                    parametersSummary = "Yuran ${feeBps.toInt()}bps, Gelinciran ${slippageBps.toInt()}bps, Pisahan ${(config.trainSplitRatio * 100).toInt()}%",
                    netReturnPct = result.netReturnPct,
                    buyHoldReturnPct = result.buyAndHoldReturnPct,
                    maxDrawdownPct = result.maxDrawdownPct,
                    tradeCount = result.totalTrades,
                    status = status,
                    failureOrCaveatReason = result.rejectionReason ?: result.caveatNote,
                    createdAtUtcMs = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(latestBacktest = result) }
        }
    }

    fun updateProviderModelAndUrl(providerId: String, modelId: String, baseUrl: String, enabled: Boolean) {
        _uiState.update { state ->
            val updated = state.providers.map {
                if (it.id == providerId) it.copy(modelId = modelId.trim(), baseUrl = baseUrl.trim(), enabled = enabled) else it
            }
            keyStoreManager.saveProviders(updated)
            state.copy(providers = updated)
        }
    }

    fun addCustomProvider(
        displayName: String,
        providerType: AiProviderType,
        baseUrl: String,
        modelId: String,
        apiKey: String,
        makePrimary: Boolean
    ) {
        val cleanName = displayName.trim().ifBlank { "Custom AI API" }
        val cleanUrl = baseUrl.trim().let {
            if (it.isNotBlank() && !it.contains("://")) "https://$it" else it
        }
        val cleanModel = modelId.trim().ifBlank { "gpt-4o-mini" }
        val id = "custom_${UUID.randomUUID().toString().take(8)}"

        if (apiKey.isNotBlank()) {
            keyStoreManager.saveSecret(id, apiKey)
        }

        val newProvider = AiProviderConfig(
            id = id,
            providerType = providerType,
            displayName = cleanName,
            baseUrl = cleanUrl,
            modelId = cleanModel,
            enabled = true,
            isRoutineDefault = makePrimary,
            isDeepReviewer = false
        )

        _uiState.update { state ->
            val baseList = if (makePrimary) {
                state.providers.map {
                    if (it.providerType != AiProviderType.GEMINI_FIREBASE) it.copy(isRoutineDefault = false) else it
                }
            } else {
                state.providers
            }
            val updated = listOf(newProvider) + baseList
            keyStoreManager.saveProviders(updated)
            state.copy(
                providers = updated,
                secretRevision = state.secretRevision + 1,
                connectionTestStatus = "API Custom '$cleanName' disimpan${if (makePrimary) " dan diaktifkan" else ""}."
            )
        }
    }

    fun deleteCustomProvider(providerId: String) {
        if (!providerId.startsWith("custom_")) return
        keyStoreManager.deleteSecret(providerId)
        _uiState.update { state ->
            val updated = state.providers.filterNot { it.id == providerId }
            keyStoreManager.saveProviders(updated)
            state.copy(
                providers = updated,
                secretRevision = state.secretRevision + 1,
                connectionTestStatus = "Penyedia custom dipadamkan."
            )
        }
    }

    fun setProviderAsRoutineDefault(providerId: String) {
        _uiState.update { state ->
            val updated = state.providers.map {
                if (it.id == providerId) {
                    it.copy(enabled = true, isRoutineDefault = true)
                } else if (it.providerType != AiProviderType.GEMINI_FIREBASE) {
                    it.copy(isRoutineDefault = false)
                } else {
                    it
                }
            }
            keyStoreManager.saveProviders(updated)
            state.copy(providers = updated)
        }
    }

    fun setProviderAsDeepReviewer(providerId: String) {
        _uiState.update { state ->
            val updated = state.providers.map {
                it.copy(isDeepReviewer = it.id == providerId)
            }
            keyStoreManager.saveProviders(updated)
            state.copy(providers = updated)
        }
    }

    fun saveApiKeyForProvider(providerId: String, apiKey: String) {
        keyStoreManager.saveSecret(providerId, apiKey)
        _uiState.update {
            it.copy(
                secretRevision = it.secretRevision + 1,
                connectionTestStatus = if (it.language == AppLanguage.BM) {
                    "Kunci disulitkan & disimpan dalam Android Keystore."
                } else {
                    "API key encrypted & saved in Android Keystore."
                }
            )
        }
    }

    fun deleteApiKeyForProvider(providerId: String) {
        keyStoreManager.deleteSecret(providerId)
        _uiState.update {
            it.copy(
                secretRevision = it.secretRevision + 1,
                connectionTestStatus = if (it.language == AppLanguage.BM) {
                    "Kunci dipadamkan daripada peranti."
                } else {
                    "API key deleted from device."
                }
            )
        }
    }

    fun saveLunoReadOnlyKeys(key: String, secret: String) {
        keyStoreManager.saveSecret("luno_ro_key", key)
        keyStoreManager.saveSecret("luno_ro_secret", secret)
        _uiState.update {
            it.copy(
                secretRevision = it.secretRevision + 1,
                lunoKeySaveStatus = if (it.language == AppLanguage.BM) {
                    "Kunci Luno Baca-Sahaja berjaya disimpan & disulitkan (${keyStoreManager.getMaskedSecret("luno_ro_key")})."
                } else {
                    "Read-only Luno keys saved & encrypted (${keyStoreManager.getMaskedSecret("luno_ro_key")})."
                }
            )
        }
        loadPairDetails(_uiState.value.selectedPair, _uiState.value.selectedTimeframe)
    }

    fun deleteLunoReadOnlyKeys() {
        keyStoreManager.deleteSecret("luno_ro_key")
        keyStoreManager.deleteSecret("luno_ro_secret")
        _uiState.update {
            it.copy(
                secretRevision = it.secretRevision + 1,
                lunoKeySaveStatus = if (it.language == AppLanguage.BM) {
                    "Kunci Luno dipadamkan daripada peranti."
                } else {
                    "Luno keys deleted from device."
                }
            )
        }
    }

    fun testProviderConnection(config: AiProviderConfig) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, connectionTestStatus = null) }
            val result = aiClient.testConnection(config)
            val statusMsg = if (result.success) {
                "BERJAYA (${config.displayName} • ${result.modelId} • ${result.latencyMs}ms)"
            } else {
                "GAGAL (${config.displayName}): ${result.errorMessage}"
            }
            repository.logAudit(
                category = "CONNECTION_TEST",
                provider = config.displayName,
                modelId = config.modelId,
                escalationTrigger = "MANUAL_TEST",
                dataStatus = "N/A",
                latencyMs = result.latencyMs,
                estimatedTokens = result.estimatedTokens,
                outputStatus = if (result.success) "OK" else "FAILED",
                summary = statusMsg
            )
            _uiState.update { it.copy(isTestingConnection = false, connectionTestStatus = statusMsg) }
        }
    }

    fun runPromptInjectionSelfTest() {
        val results = PromptInjectionGuard.runSelfTestSuite()
        _uiState.update { it.copy(injectionTestResults = results) }
        viewModelScope.launch {
            val passed = results.count { it.second }
            repository.logAudit(
                category = "SECURITY",
                provider = "PromptInjectionGuard",
                modelId = "DeterministicRegexSuite",
                escalationTrigger = "SELF_TEST",
                dataStatus = "VERIFIED",
                latencyMs = 1L,
                estimatedTokens = 0,
                outputStatus = if (passed == results.size) "PASS" else "FAIL",
                summary = "Ujian pertahanan suntikan prompt: $passed/${results.size} lulus."
            )
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch {
            repository.clearAuditLogs()
        }
    }
}
