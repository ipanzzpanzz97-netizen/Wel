package com.example.data.model

enum class AppLanguage(val code: String, val label: String) {
    BM("BM", "Bahasa Melayu"),
    EN("EN", "English")
}

enum class OperatingMode(val labelBm: String, val labelEn: String) {
    QUICK_SCAN("Imbasan Pantas", "Quick Scan"),
    DEEP_RESEARCH("Penyelidikan Mendalam", "Deep Research"),
    CHART_ONLY("Analisis Carta Sahaja", "Chart-Only Analysis"),
    NEWS_ONLY("Penyelidikan Berita", "News-Only Research"),
    FORECAST_REVIEW("Semakan Ramalan", "Forecast Review"),
    PAPER_SIMULATION("Simulasi Kertas", "Paper Simulation"),
    DATA_AUDIT("Audit Kualiti Data", "Data-Audit Mode")
}

enum class DataQualityState(val label: String) {
    PASS("LIVE / FRESH"),
    DEGRADED("PARTIAL / DEGRADED"),
    STALE("STALE"),
    CONFLICTED("CONFLICTED"),
    INVALID("INVALID"),
    UNAVAILABLE("UNAVAILABLE")
}

enum class EvidenceTag(val tag: String) {
    OBSERVED("[DIPERHATIKAN]"),
    INFERRED("[DISIMPULKAN]"),
    UNVERIFIED("[BELUM DISAHKAN]"),
    INSUFFICIENT("[DATA TIDAK MENCUKUPI]"),
    UNAVAILABLE("[UNAVAILABLE]")
}

enum class ChartTimeframe(
    val label: String,
    val lunoSeconds: Int,
    val ccEndpoint: String,
    val aggregate: Int
) {
    M1("1m", 60, "histominute", 1),
    M5("5m", 300, "histominute", 5),
    M15("15m", 900, "histominute", 15),
    M30("30m", 1800, "histominute", 30),
    H1("1h", 3600, "histohour", 1),
    H4("4h", 14400, "histohour", 4),
    D1("1d", 86400, "histoday", 1)
}

data class CanonicalTicker(
    val pair: String,
    val baseAsset: String,
    val quoteAsset: String,
    val exchange: String,
    val lastPrice: Double,
    val bidPrice: Double,
    val askPrice: Double,
    val volume24hBase: Double,
    val spreadBps: Double,
    val eventTimestampUtcMs: Long,
    val receivedTimestampUtcMs: Long,
    val status: String,
    val qualityState: DataQualityState
)

data class OhlcvCandle(
    val openTimeUtcMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val isClosed: Boolean = true,
    val source: String,
    val quoteCurrency: String
)

data class OrderBookEntry(
    val price: Double,
    val volume: Double
)

data class OrderBookSnapshot(
    val pair: String,
    val exchange: String,
    val timestampUtcMs: Long,
    val bids: List<OrderBookEntry>,
    val asks: List<OrderBookEntry>,
    val spreadAbs: Double,
    val spreadBps: Double,
    val imbalanceRatio: Double,
    val stateLabel: String
)

data class MarketTrade(
    val sequence: Long,
    val timestampUtcMs: Long,
    val price: Double,
    val volume: Double,
    val isBuy: Boolean
)

enum class PublisherTrustTier(val labelBm: String, val labelEn: String) {
    PRIMARY_OFFICIAL("Sumber Rasmi / Pengawal Selia", "Official / Regulator"),
    ESTABLISHED_MEDIA("Media Kewangan Diiktiraf", "Established Financial Media"),
    SPECIALIST("Penerbitan Pakar Kripto", "Crypto Specialist"),
    UNVERIFIED_LEAD("Petunjuk Belum Disahkan", "Unverified Lead")
}

data class NewsItem(
    val id: String,
    val headline: String,
    val publisher: String,
    val url: String,
    val publishedAtUtcMs: Long,
    val affectedAssets: List<String>,
    val category: String,
    val summary: String,
    val trustTier: PublisherTrustTier,
    val verificationStatus: String,
    val injectionFlagged: Boolean,
    val duplicateClusterCount: Int = 1
)

enum class MarketRegime(val labelBm: String, val labelEn: String) {
    TRENDING_UP("Aliran Menaik (Trending Up)", "Trending Up"),
    TRENDING_DOWN("Aliran Menurun (Trending Down)", "Trending Down"),
    RANGE_BOUND("Julat Mendatar (Range-Bound)", "Range-Bound"),
    HIGH_VOLATILITY_TRANSITION("Peralihan Volatiliti Tinggi", "High-Volatility Transition"),
    LOW_LIQUIDITY("Kecairan Rendah / Tertekan", "Low Liquidity / Stressed"),
    MIXED_UNCERTAIN("Bercampur / Tidak Pasti", "Mixed / Uncertain")
}

data class IndicatorSnapshot(
    val timeframe: ChartTimeframe,
    val candleCount: Int,
    val latestClosedTimestampUtcMs: Long,
    val latestClose: Double,
    val sma20: Double?,
    val sma50: Double?,
    val ema12: Double?,
    val ema26: Double?,
    val rsi14: Double?,
    val macdLine: Double?,
    val macdSignal: Double?,
    val macdHist: Double?,
    val bbUpper: Double?,
    val bbMiddle: Double?,
    val bbLower: Double?,
    val atr14: Double?,
    val vwap: Double?,
    val obv: Double?,
    val supportZoneLow: Double?,
    val supportZoneHigh: Double?,
    val resistanceZoneLow: Double?,
    val resistanceZoneHigh: Double?,
    val structureSummary: String,
    val observedPatterns: List<String>,
    val regime: MarketRegime,
    val regimeRationale: String
)

data class SetupScoreComponent(
    val nameBm: String,
    val nameEn: String,
    val maxPoints: Int,
    val awardedPoints: Double?,
    val evidenceNote: String,
    val available: Boolean
)

data class SetupScoreBreakdown(
    val totalScore: Double,
    val maxPossibleAvailable: Int,
    val coveragePercent: Double,
    val isIncomplete: Boolean,
    val components: List<SetupScoreComponent>,
    val disclaimer: String
)

enum class GeminiEscalationMode(val labelBm: String, val labelEn: String) {
    RULE_BASED("Eskalasi Berasaskan Peraturan (Disyorkan)", "Rule-Based Escalation (Recommended)"),
    USER_APPROVAL("Minta Kelulusan Pengguna", "Ask User Approval"),
    ALWAYS_DEEP("Sentiasa Guna Gemini untuk Penyelidikan Mendalam", "Always Use Gemini for Deep Tasks"),
    OFF("Dimatikan (DeepSeek / Rutin Sahaja)", "Off (Routine Engine Only)")
}

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModelId: String
) {
    GEMINI_FIREBASE("Gemini (Firebase AI Logic - Tanpa Kunci)", "firebase-ai-logic", "gemini-3.8-flash"),
    DEEPSEEK("DeepSeek API", "https://api.deepseek.com/v1", "deepseek-chat"),
    OPENAI_COMPAT("OpenAI / Compatible", "https://api.openai.com/v1", "gpt-4o-mini"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "deepseek/deepseek-chat"),
    GROQ("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
    MISTRAL("Mistral AI", "https://api.mistral.ai/v1", "mistral-large-latest"),
    XAI("xAI Grok", "https://api.x.ai/v1", "grok-2-latest"),
    ANTHROPIC("Anthropic Claude", "https://api.anthropic.com/v1", "claude-3-5-sonnet-latest"),
    CUSTOM("Custom OpenAI-Compatible", "", "")
}

data class AiProviderConfig(
    val id: String,
    val providerType: AiProviderType,
    val displayName: String,
    val baseUrl: String,
    val modelId: String,
    val enabled: Boolean,
    val temperature: Double = 0.2,
    val maxTokens: Int = 700,
    val timeoutSec: Int = 45,
    val isRoutineDefault: Boolean = false,
    val isDeepReviewer: Boolean = false
)

data class EvidenceClaim(
    val text: String,
    val tag: EvidenceTag,
    val sourceRef: String
)

data class ScenarioDetail(
    val title: String,
    val condition: String,
    val invalidation: String
)

data class AnalysisReport(
    val reportId: String,
    val schemaVersion: String = "gen9.1",
    val mode: OperatingMode,
    val generatedAtUtcMs: Long,
    val pair: String,
    val timeframe: ChartTimeframe,
    val dataQualityState: DataQualityState,
    val sourceManifest: List<String>,
    val missingData: List<String>,
    val observations: List<EvidenceClaim>,
    val interpretations: List<EvidenceClaim>,
    val bullishScenario: ScenarioDetail,
    val bearishScenario: ScenarioDetail,
    val neutralScenario: ScenarioDetail,
    val riskAndLimitations: List<String>,
    val counterarguments: List<String>,
    val confidenceLabel: String,
    val confidenceRationale: String,
    val auditNotes: List<String>,
    val routineModelUsed: String,
    val geminiModelUsed: String?,
    val reviewStatus: String,
    val escalationReason: String,
    val estimatedLatencyMs: Long,
    val predictedDirection: String = "MENDATAR",
    val summaryShort: String = "",
    val targetPriceHint: Double? = null,
    val invalidationPriceHint: Double? = null,
    val routineDirectionRaw: String? = null,
    val geminiDirectionRaw: String? = null,
    val routineSummaryRaw: String? = null,
    val geminiSummaryRaw: String? = null
)

data class BacktestConfig(
    val pair: String,
    val timeframe: ChartTimeframe,
    val initialCapitalMyr: Double = 10_000.0,
    val feeBps: Double = 35.0,
    val slippageBps: Double = 15.0,
    val fastEma: Int = 12,
    val slowEma: Int = 26,
    val rsiBuyMax: Double = 65.0,
    val trainSplitRatio: Double = 0.65,
    val embargoCandles: Int = 4
)

data class BacktestResult(
    val experimentId: String,
    val pair: String,
    val timeframe: ChartTimeframe,
    val totalCandles: Int,
    val trainCandles: Int,
    val testCandles: Int,
    val totalTrades: Int,
    val winCount: Int,
    val lossCount: Int,
    val grossReturnPct: Double,
    val netReturnPct: Double,
    val buyAndHoldReturnPct: Double,
    val maxDrawdownPct: Double,
    val profitFactor: Double,
    val sharpeWithCaveat: Double,
    val totalFeesPaidMyr: Double,
    val totalSlippagePaidMyr: Double,
    val passedOutOfSampleGate: Boolean,
    val rejectionReason: String?,
    val caveatNote: String,
    val embargoSkippedCandles: Int = 0,
    val totalTrialsEvaluated: Int = 1
)
