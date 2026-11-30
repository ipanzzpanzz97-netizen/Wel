package com.example.data.model

const val UNAVAILABLE_FIELD_TEXT = "[DATA TIDAK MENCUKUPI / UNAVAILABLE]"
const val PROBABILITY_NOT_VALIDATED_TEXT = "[PROBABILITY NOT VALIDATED]"

enum class CoinClassification(val labelBm: String, val labelEn: String) {
    BUY_CANDIDATE("CALON BELI (BUY CANDIDATE)", "BUY CANDIDATE"),
    SELL_REDUCE_CANDIDATE("CALON JUAL / KURANGKAN (SELL / REDUCE)", "SELL / REDUCE CANDIDATE"),
    WAIT("TUNGGU PENGESAHAN (WAIT)", "WAIT"),
    WATCHLIST("SENARAI PANTAU (WATCHLIST)", "WATCHLIST"),
    AVOID("ELAKKAN (AVOID)", "AVOID"),
    NO_TRADE("TIADA DAGANGAN (NO-TRADE)", "NO-TRADE"),
    INSUFFICIENT_DATA("DATA TIDAK MENCUKUPI (INSUFFICIENT DATA)", "INSUFFICIENT DATA")
}

enum class ScanRiskTolerance(
    val labelBm: String,
    val labelEn: String,
    val minNetRiskReward: Double,
    val maxSpreadMultiplier: Double
) {
    CONSERVATIVE("Konservatif (R:R >= 2.0)", "Conservative (R:R >= 2.0)", 2.0, 0.8),
    MODERATE("Sederhana (R:R >= 1.5)", "Moderate (R:R >= 1.5)", 1.5, 1.0),
    AGGRESSIVE("Agresif (R:R >= 1.3)", "Aggressive (R:R >= 1.3)", 1.3, 1.25)
}

enum class ScanFrequency(val labelBm: String, val labelEn: String, val intervalMinutes: Int) {
    MANUAL("Manual Sahaja", "Manual Only", 0),
    EVERY_15_MIN("Setiap 15 Minit", "Every 15 Minutes", 15),
    HOURLY("Setiap 1 Jam", "Hourly", 60),
    FOUR_HOURLY("Setiap 4 Jam", "Every 4 Hours", 240)
}

data class UserScanConfig(
    val selectedUniversePairs: List<String> = emptyList(), // Empty = scan all supported active Luno spot pairs
    val preferredTimeframe: ChartTimeframe = ChartTimeframe.H1,
    val minLiquidityMyr: Double = 25_000.0,
    val maxAcceptableSpreadBps: Double = 60.0,
    val riskTolerance: ScanRiskTolerance = ScanRiskTolerance.MODERATE,
    val forecastHorizonHours: Int = 24,
    val watchlistPairs: List<String> = listOf("XBTMYR", "ETHMYR", "SOLMYR", "XRPMYR"),
    val scanFrequency: ScanFrequency = ScanFrequency.MANUAL,
    val takerFeeBps: Double = 25.0,
    val baseSlippageBps: Double = 15.0
)

data class ProbabilityEstimate(
    val eventDescription: String,
    val horizonHours: Int,
    val entryReference: Double?,
    val targetPrice: Double?,
    val stopPrice: Double?,
    val assetPair: String,
    val timeframe: ChartTimeframe,
    val regime: MarketRegime,
    val sampleSize: Int,
    val outOfSampleWinRate: Double?,
    val brierScore: Double?,
    val logLoss: Double?,
    val calibrationError: Double?,
    val uncertaintyIntervalText: String,
    val isValidated: Boolean,
    val validationNote: String,
    val displayLabel: String
)

data class RiskRewardValidation(
    val entryLow: Double,
    val entryHigh: Double,
    val targetPrice: Double,
    val invalidationLevel: Double,
    val grossRewardPct: Double,
    val riskPct: Double,
    val estimatedFeeBps: Double,
    val estimatedSpreadBps: Double,
    val estimatedSlippageBps: Double,
    val netRewardToRiskRatio: Double,
    val estimatedLiquidityMyr: Double,
    val passed: Boolean,
    val rejectionReason: String?
)

data class ExcludedPairInfo(
    val pair: String,
    val reason: String
)

data class CoinDiscoveryAnalysis(
    // Section 168: 18 Standard Coin Scanner Output fields
    val coin: String,
    val tradingPair: String,
    val dataStatus: DataQualityState,
    val currentPrice: Double?,
    val currentQuoteAsset: String,
    val marketTrend: String,
    val classification: CoinClassification,
    val setupScore: Double?,
    val modelConfidenceLabel: String,
    val validatedProbability: ProbabilityEstimate,
    val forecastHorizonHours: Int,
    val potentialEntryZone: String,
    val targetPrice: String,
    val invalidationLevel: String,
    val estimatedNetRiskReward: RiskRewardValidation?,
    val supportingEvidence: List<String>,
    val opposingEvidence: List<String>,
    val newsImpact: String,
    val mainRisks: List<String>,
    val finalReasoning: String,

    // Additional discovery, ranking, BTC relative & bearish radar telemetry (Sections 153, 157, 158, 159)
    val btcComparisonNote: String,
    val btcRelativeReturnPct: Double?,
    val liquidity24hMyr: Double,
    val spreadBps: Double,
    val detectedSignals: List<String>,
    val isBearishRadarCandidate: Boolean,
    val bearishRadarReasons: List<String>,
    val rankScore: Double,
    val rankingReasons: List<String>,
    val regime: MarketRegime,
    val candleTimestampUtcMs: Long?,
    val dataLimitations: List<String>
)

data class DailyOpportunityReport(
    val generatedAtUtcMs: Long,
    val overallActionLabel: String,
    val bestBullishOpportunities: List<CoinDiscoveryAnalysis>,
    val bestBearishRiskCandidates: List<CoinDiscoveryAnalysis>,
    val watchlistCoins: List<CoinDiscoveryAnalysis>,
    val avoidCoins: List<CoinDiscoveryAnalysis>,
    val overallMarketCondition: String,
    val verifiedPositiveNews: List<String>,
    val verifiedNegativeNews: List<String>,
    val dataQualityAndLimitations: List<String>
)

data class GeneratedScannerAlert(
    val dedupKey: String,
    val pair: String,
    val alertType: String,
    val severity: String,
    val title: String,
    val message: String,
    val createdAtUtcMs: Long
)

data class CoinDiscoveryScanSummary(
    val scannedAtUtcMs: Long,
    val totalPairsSeen: Int,
    val eligiblePairsCount: Int,
    val excludedPairs: List<ExcludedPairInfo>,
    val btcBenchmarkPair: String,
    val analyses: List<CoinDiscoveryAnalysis>,
    val bearishRadar: List<CoinDiscoveryAnalysis>,
    val dailyReport: DailyOpportunityReport,
    val newAlertsCount: Int
)

data class PerformanceBreakdownRow(
    val label: String,
    val sampleSize: Int,
    val winRatePct: Double?,
    val avgReturnPct: Double?,
    val brierScore: Double?
)

data class PerformanceDashboardSummary(
    val totalSignals: Int,
    val evaluatedSignals: Int,
    val pendingSignals: Int,
    val winRatePct: Double?,
    val averageGainPct: Double?,
    val averageLossPct: Double?,
    val profitFactor: Double?,
    val maxDrawdownPct: Double?,
    val brierScore: Double?,
    val logLoss: Double?,
    val calibrationError: Double?,
    val falsePositiveRatePct: Double?,
    val byCoin: List<PerformanceBreakdownRow>,
    val byRegime: List<PerformanceBreakdownRow>,
    val evaluationPeriodNote: String,
    val costAssumptionNote: String,
    val statusNote: String
)
