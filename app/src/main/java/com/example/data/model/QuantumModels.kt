package com.example.data.model

enum class QuantumHorizon(
    val code: String,
    val labelBm: String,
    val labelEn: String,
    val durationHours: Double,
    val sourceTimeframe: ChartTimeframe,
    val lookaheadCandles: Int
) {
    M15("15m", "15 Minit", "15 Minutes", 0.25, ChartTimeframe.M5, 3),
    H1("1h", "1 Jam", "1 Hour", 1.0, ChartTimeframe.M15, 4),
    H4("4h", "4 Jam", "4 Hours", 4.0, ChartTimeframe.H1, 4),
    H24("24h", "24 Jam", "24 Hours", 24.0, ChartTimeframe.H4, 6),
    D7("7d", "7 Hari", "7 Days", 168.0, ChartTimeframe.D1, 7)
}

enum class QuantumCalibrationStatus(val label: String) {
    CALIBRATED("CALIBRATED (OUT-OF-SAMPLE)"),
    UNCALIBRATED_ESTIMATE("UNCALIBRATED ESTIMATE")
}

enum class QuantumActionDecision(val labelBm: String, val labelEn: String) {
    TRADE("TRADE (Penyelidikan Sahaja)", "TRADE (Research Setup)"),
    WATCH("WATCH (Pantau Pengesahan)", "WATCH (Monitor Confirmation)"),
    NO_TRADE("NO-TRADE (Perlindungan Aktif)", "NO-TRADE (Protection Active)")
}

data class HorizonProbabilityBreakdown(
    val directionalBullishPct: Double,
    val directionalBearishPct: Double,
    val directionalNeutralPct: Double, // Always sums to 100.0 with bullish + bearish
    val targetReachedProbabilityPct: Double?,
    val modelConfidenceLabel: String,
    val dataQuality: DataQualityState,
    val calibrationStatus: QuantumCalibrationStatus,
    val oosSampleSize: Int,
    val oosBrierScore: Double?,
    val oosLogLoss: Double?,
    val calibrationNote: String
)

data class PriceDistributionEstimate(
    val expectedReturnPct: Double,
    val expectedPrice: Double,
    val medianPrice: Double,
    val p10Price: Double,
    val p25Price: Double,
    val p75Price: Double,
    val p90Price: Double,
    val expectedVolatilityPct: Double,
    val maeEstimatePct: Double, // Maximum Adverse Excursion
    val mfeEstimatePct: Double  // Maximum Favorable Excursion
)

data class QuantumScenario(
    val directionLabel: String,
    val triggerCondition: String,
    val supportingEvidence: List<String>,
    val targetPrice: String,
    val expectedDuration: String,
    val invalidationLevel: String,
    val changeRisks: List<String>
)

data class AdvancedMarketFactors(
    val bosSignal: String,
    val chochSignal: String,
    val liquiditySweepSignal: String,
    val falseBreakoutSignal: String,
    val volumeProfilePoc: String,
    val orderBookImbalance: String,
    val spreadBpsText: String,
    val volumeDeltaText: String,
    val btcCorrelationText: String,
    val crossAssetCorrelationText: String,
    val fundingRateText: String,
    val openInterestText: String,
    val supportZoneText: String,
    val resistanceZoneText: String,
    val technicalObservations: List<EvidenceClaim>, // Strictly tagged [OBSERVED] / [INFERRED]
    val doubleCountGuardNote: String
)

data class NewsIntelItemAssessment(
    val headline: String,
    val publisher: String,
    val ageHours: Long,
    val categoryTag: String, // Macro / Regulatory / Exchange / Tokenomics / Crypto
    val verificationTag: EvidenceTag,
    val pricedInAssessment: String,
    val impactOnBtcAndAlts: String
)

data class NewsIntelligenceReport(
    val items: List<NewsIntelItemAssessment>,
    val macroSummary: String,
    val hasCriticalUnverifiedNews: Boolean,
    val caveatNote: String
)

data class AiEnsembleSummary(
    val deepSeekSummary: String,
    val deepSeekDirection: String?,
    val geminiSummary: String,
    val geminiDirection: String?,
    val geminiInvoked: Boolean,
    val modelsDisagree: Boolean,
    val disagreementReason: String?
)

data class HorizonForecastResult(
    val horizon: QuantumHorizon,
    val dataStatus: DataQualityState,
    val candleSource: String,
    val candleCount: Int,
    val regime: MarketRegime,
    val probabilities: HorizonProbabilityBreakdown,
    val distribution: PriceDistributionEstimate?,
    val expectedRewardToRisk: Double?,
    val actionDecision: QuantumActionDecision,
    val noTradeReasons: List<String>,
    val uncertaintyLevelLabel: String,
    val bullishScenario: QuantumScenario,
    val bearishScenario: QuantumScenario,
    val neutralScenario: QuantumScenario,
    val technicalSummary: String
)

data class QuantumForecastReport(
    val reportId: String,
    val generatedAtUtcMs: Long,
    val pair: String,
    val currentPrice: Double?,
    val quoteAsset: String,
    val dataSources: List<String>,
    val marketFactors: AdvancedMarketFactors,
    val newsIntel: NewsIntelligenceReport,
    val aiEnsemble: AiEnsembleSummary,
    val horizonForecasts: List<HorizonForecastResult>,
    val overallDecision: QuantumActionDecision,
    val overallNoTradeReasons: List<String>,
    val zeroHallucinationAuditNote: String,
    val systemHealth: SystemOperatingHealth = SystemOperatingHealth.NORMAL,
    val systemHealthReasons: List<String> = emptyList(),
    val dataLineage: List<DataLineageRecord> = emptyList(),
    val tailRisk: TailRiskReport? = null,
    val executionAudit: ExecutionRealityAudit? = null,
    val decisionUtility: DecisionUtilityComparison? = null,
    val adversarialAudit: AdversarialAuditResult? = null,
    val multipleTesting: MultipleTestingReport? = null,
    val deploymentGate: DeploymentGateChecklist? = null,
    val reproducibilityId: String? = null,
    val inputHashSha256: String? = null
)

data class CalibrationBinPoint(
    val binLabel: String,
    val count: Int,
    val avgPredictedPct: Double,
    val observedFrequencyPct: Double
)

data class QuantumPerformanceBreakdown(
    val groupLabel: String,
    val count: Int,
    val directionalAccuracyPct: Double?,
    val brierScore: Double?,
    val maePct: Double?
)

data class QuantumCalibrationDashboard(
    val totalRecords: Int,
    val evaluatedRecords: Int,
    val pendingRecords: Int,
    val brierScore: Double?,
    val logLoss: Double?,
    val directionalAccuracyPct: Double?,
    val maeAbsolute: Double?,
    val rmseAbsolute: Double?,
    val calibrationCurve: List<CalibrationBinPoint>,
    val byHorizon: List<QuantumPerformanceBreakdown>,
    val byRegime: List<QuantumPerformanceBreakdown>,
    val statusNote: String
)
