package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "market_snapshots")
data class MarketSnapshotEntity(
    @PrimaryKey val pair: String,
    val lastPrice: Double,
    val bidPrice: Double,
    val askPrice: Double,
    val volume24h: Double,
    val exchange: String,
    val eventTimestampUtcMs: Long,
    val receivedTimestampUtcMs: Long,
    val status: String
)

@Entity(tableName = "forecasts")
data class ForecastEntity(
    @PrimaryKey val forecastId: String,
    val pair: String,
    val direction: String, // BULLISH, BEARISH, RANGE
    val referencePrice: Double,
    val targetThresholdPrice: Double,
    val invalidationPrice: Double,
    val probabilityCalibrated: Double?, // null if uncalibrated
    val confidenceLabel: String,
    val horizonHours: Int,
    val createdAtUtcMs: Long,
    val expiryAtUtcMs: Long,
    val dataCutoffUtcMs: Long,
    val modelManifest: String,
    val rationale: String,
    val outcomeStatus: String, // PENDING, HIT, MISSED, INVALIDATED, EXPIRED_UNAVAILABLE
    val evaluatedPrice: Double? = null,
    val evaluatedAtUtcMs: Long? = null,
    val brierScore: Double? = null
)

@Entity(tableName = "paper_positions")
data class PaperPositionEntity(
    @PrimaryKey val pair: String,
    val baseQuantity: Double,
    val averageEntryPrice: Double,
    val totalCostBasisMyr: Double,
    val updatedAtUtcMs: Long
)

@Entity(tableName = "paper_trades")
data class PaperTradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pair: String,
    val side: String, // BUY or SELL
    val quantityBase: Double,
    val marketPrice: Double,
    val fillPriceWithSlippage: Double,
    val feeMyr: Double,
    val slippageMyr: Double,
    val realizedPnlMyr: Double,
    val note: String,
    val timestampUtcMs: Long
)

@Entity(tableName = "experiments")
data class ExperimentEntity(
    @PrimaryKey val experimentId: String,
    val pair: String,
    val timeframe: String,
    val hypothesis: String,
    val parametersSummary: String,
    val netReturnPct: Double,
    val buyHoldReturnPct: Double,
    val maxDrawdownPct: Double,
    val tradeCount: Int,
    val status: String, // VALIDATED, REJECTED, INSUFFICIENT_SAMPLE
    val failureOrCaveatReason: String,
    val createdAtUtcMs: Long
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val requestId: String,
    val timestampUtcMs: Long,
    val category: String, // AI_ROUTING, DATA_GATE, SECURITY, FORECAST, PAPER_SIM
    val provider: String,
    val modelId: String,
    val escalationTrigger: String,
    val dataStatus: String,
    val latencyMs: Long,
    val estimatedTokens: Int,
    val outputStatus: String,
    val summary: String
)

/**
 * Immutable Paper Signal Tracker record (GEN9.1 Sec 162).
 */
@Entity(tableName = "paper_signals")
data class PaperSignalEntity(
    @PrimaryKey val signalId: String,
    val timestampUtcMs: Long,
    val coin: String,
    val pair: String,
    val classification: String, // BUY_CANDIDATE, SELL_REDUCE_CANDIDATE, WATCHLIST, WAIT, etc.
    val referencePrice: Double,
    val horizonHours: Int,
    val expiryAtUtcMs: Long,
    val targetPrice: Double,
    val invalidationPrice: Double,
    val validatedProbability: Double?, // Null when [PROBABILITY NOT VALIDATED]
    val setupScore: Double?,
    val regime: String,
    val supportingEvidence: String,
    val outcomeStatus: String, // PENDING, HIT, MISSED, INVALIDATED, EXPIRED_UNAVAILABLE
    val evaluatedPrice: Double? = null,
    val evaluatedAtUtcMs: Long? = null,
    val netReturnPctAfterCosts: Double? = null,
    val brierScore: Double? = null,
    val logLoss: Double? = null
)

/**
 * Deduplicated Intelligent Scanner Alert record (GEN9.1 Sec 161).
 */
@Entity(
    tableName = "scanner_alerts",
    indices = [Index(value = ["dedupKey"], unique = true)]
)
data class ScannerAlertEntity(
    @PrimaryKey val alertId: String,
    val dedupKey: String,
    val pair: String,
    val alertType: String, // SR_APPROACH, BREAKOUT_CONFIRMED, BREAKDOWN_CONFIRMED, ABNORMAL_VOLUME, INVALIDATION, NEWS_CATALYST, RISK_DETERIORATION
    val severity: String, // INFO, WARNING, CRITICAL
    val title: String,
    val message: String,
    val createdAtUtcMs: Long,
    val isRead: Boolean = false
)

/**
 * Immutable Quantum Forecast Ledger record (Quantum Engine Sec 9).
 * Stored BEFORE outcome is known and never modified retroactively after settlement.
 */
@Entity(tableName = "quantum_forecasts")
data class QuantumForecastEntity(
    @PrimaryKey val quantumId: String,
    val timestampUtcMs: Long,
    val pair: String,
    val horizonCode: String, // 15m, 1h, 4h, 24h, 7d
    val expiryAtUtcMs: Long,
    val referencePrice: Double,
    val pBullish: Double, // 0..1
    val pBearish: Double, // 0..1
    val pNeutral: Double, // 0..1
    val expectedPrice: Double,
    val medianPrice: Double,
    val p10Price: Double,
    val p90Price: Double,
    val calibrationStatus: String, // CALIBRATED or UNCALIBRATED_ESTIMATE
    val regime: String,
    val modelVersion: String,
    val dataSource: String,
    val actionDecision: String, // TRADE, WATCH, NO_TRADE
    val outcomeStatus: String = "PENDING", // PENDING, BULLISH, BEARISH, NEUTRAL, EXPIRED_UNAVAILABLE
    val actualPrice: Double? = null,
    val evaluatedAtUtcMs: Long? = null,
    val multiClassBrier: Double? = null,
    val multiClassLogLoss: Double? = null,
    val absError: Double? = null,
    val squaredError: Double? = null
)

/**
 * GEN15 Section 1 & 11: Immutable Point-in-Time Snapshot & Data Lineage record
 * allowing any forecast to be reconstructed from the exact inputs available at decision time.
 */
@Entity(tableName = "pit_snapshots")
data class PointInTimeSnapshotEntity(
    @PrimaryKey val snapshotId: String,
    val quantumReportId: String,
    val pair: String,
    val decisionTimeUtcMs: Long,
    val tickerLastPrice: Double?,
    val tickerEventUtcMs: Long?,
    val orderBookSpreadBps: Double?,
    val candleCountsSummary: String,
    val newsCountUsed: Int,
    val lineageJson: String,
    val inputHashSha256: String,
    val systemHealth: String,
    val deploymentMode: String
)

/**
 * GEN15 Section 6: Model Governance & Version Control ledger
 * Tracks champion/challenger model versions, prompt versions, parameters, change rationale, and rollback state.
 */
@Entity(tableName = "model_governance")
data class ModelGovernanceEntity(
    @PrimaryKey val versionId: String,
    val modelName: String,
    val role: String, // CHAMPION, CHALLENGER, ROLLED_BACK
    val promptVersion: String,
    val paramsSummary: String,
    val changeReason: String,
    val oosBrier: Double?,
    val oosReturnPct: Double?,
    val trialCountAtEval: Int,
    val isActive: Boolean,
    val rolledBackFromVersionId: String? = null,
    val createdAtUtcMs: Long
)
