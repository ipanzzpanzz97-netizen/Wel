package com.example.data.local

import androidx.room.Entity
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
