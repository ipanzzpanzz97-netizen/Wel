package com.example.data.model

enum class SystemOperatingHealth(val labelBm: String, val labelEn: String) {
    NORMAL("NORMAL", "NORMAL"),
    DEGRADED("DEGRADED (Berjaga-jaga)", "DEGRADED"),
    HALTED("HALTED (Dihentikan)", "HALTED")
}

data class DataLineageRecord(
    val datasetName: String,
    val source: String,
    val eventTimestampUtcMs: Long?,
    val receivedTimestampUtcMs: Long?,
    val processedTimestampUtcMs: Long,
    val usedTimestampUtcMs: Long,
    val lagMs: Long?,
    val conflictDetected: Boolean = false,
    val conflictDetail: String? = null
)

data class TailRiskReport(
    val var95Pct: Double,
    val var99Pct: Double,
    val cvar95Pct: Double,
    val cvar99Pct: Double,
    val studentTDf: Int,
    val monteCarloPaths: Int,
    val deterministicSeed: Long,
    val gapStressLossPct: Double,
    val spreadShockBps: Double,
    val liquidityDroughtNote: String,
    val flashCrashLossPct: Double,
    val limitBreached: Boolean,
    val breachReason: String?,
    val assumptionsNote: String
)

data class ExecutionRealityAudit(
    val chartLastPrice: Double?,
    val bestBidPrice: Double?,
    val bestAskPrice: Double?,
    val simulatedFillPrice: Double?,
    val simulatedSpreadBps: Double?,
    val roundTripFeePct: Double,
    val simulatedSlippageBps: Double,
    val partialFillRatioPct: Double,
    val orderFailureRisk: String,
    val limitFillAssumptionNote: String
)

enum class DecisionUtilityAction(val labelBm: String, val labelEn: String) {
    BUY("BUY", "BUY"),
    SELL_HOLDING("SELL HOLDING", "SELL HOLDING"),
    WAIT("WAIT", "WAIT"),
    NO_TRADE("NO TRADE", "NO TRADE")
}

data class DecisionUtilityOption(
    val action: DecisionUtilityAction,
    val expectedGrossReturnPct: Double,
    val transactionCostPct: Double,
    val tailRiskPenaltyPct: Double,
    val netUtilityPct: Double,
    val feasible: Boolean,
    val rationale: String
)

data class DecisionUtilityComparison(
    val options: List<DecisionUtilityOption>,
    val selectedAction: DecisionUtilityAction,
    val minimumEdgeThresholdPct: Double,
    val netEdgePct: Double,
    val summaryNote: String
)

data class AdversarialAuditResult(
    val criticLabel: String,
    val invalidatingEvidence: List<String>,
    val opposingScenarioSummary: String,
    val detectedBiases: List<String>,
    val consensusBlockedByDataQuality: Boolean
)

data class PrequentialMonitorSummary(
    val totalLedgerCount: Int,
    val settledCount: Int,
    val pendingImmatureCount: Int,
    val calibrationDriftScore: Double?,
    val directionalDriftPct: Double?,
    val noTradeRatePct: Double,
    val expectancyDecayAlert: Boolean,
    val statusNote: String
)

data class MultipleTestingReport(
    val totalTrialsRecorded: Int,
    val purgedEmbargoCandles: Int,
    val cpcvFoldsEvaluated: Int,
    val selectionBiasRiskLabel: String,
    val deflatedEdgeWarning: String,
    val untouchedHoldoutNote: String
)

data class DeploymentGateItem(
    val gateNumber: Int,
    val titleBm: String,
    val titleEn: String,
    val passed: Boolean,
    val detail: String
)

enum class DeploymentMode(val labelBm: String, val labelEn: String) {
    SHADOW_MODE("SHADOW MODE (Ujian Tanpa Eksekusi)", "SHADOW MODE"),
    NO_TRADE("NO TRADE (Sekatan Aktif)", "NO TRADE"),
    LIMITED_READY("SEDIA TERHAD (Audit Penuh)", "LIMITED READY")
}

data class DeploymentGateChecklist(
    val mode: DeploymentMode,
    val items: List<DeploymentGateItem>,
    val passedCount: Int,
    val totalCount: Int,
    val rationale: String
)
