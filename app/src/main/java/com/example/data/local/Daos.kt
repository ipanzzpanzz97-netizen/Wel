package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MarketSnapshotDao {
    @Query("SELECT * FROM market_snapshots ORDER BY pair ASC")
    fun observeAllSnapshots(): Flow<List<MarketSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(snapshots: List<MarketSnapshotEntity>)
}

@Dao
interface ForecastDao {
    @Query("SELECT * FROM forecasts ORDER BY createdAtUtcMs DESC")
    fun observeAllForecasts(): Flow<List<ForecastEntity>>

    @Query("SELECT * FROM forecasts WHERE outcomeStatus = 'PENDING'")
    suspend fun getPendingForecasts(): List<ForecastEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertForecastImmutable(forecast: ForecastEntity)

    @Query(
        "UPDATE forecasts SET outcomeStatus = :status, evaluatedPrice = :price, evaluatedAtUtcMs = :evaluatedAt, brierScore = :brier WHERE forecastId = :id AND outcomeStatus = 'PENDING'"
    )
    suspend fun scorePendingForecast(
        id: String,
        status: String,
        price: Double?,
        evaluatedAt: Long,
        brier: Double?
    )
}

@Dao
interface PaperTradingDao {
    @Query("SELECT * FROM paper_positions ORDER BY pair ASC")
    fun observePositions(): Flow<List<PaperPositionEntity>>

    @Query("SELECT * FROM paper_positions WHERE pair = :pair LIMIT 1")
    suspend fun getPosition(pair: String): PaperPositionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosition(position: PaperPositionEntity)

    @Query("DELETE FROM paper_positions WHERE pair = :pair")
    suspend fun deletePosition(pair: String)

    @Query("DELETE FROM paper_positions")
    suspend fun clearPositions()

    @Query("SELECT * FROM paper_trades ORDER BY timestampUtcMs DESC")
    fun observeTrades(): Flow<List<PaperTradeEntity>>

    @Insert
    suspend fun insertTrade(trade: PaperTradeEntity)

    @Query("DELETE FROM paper_trades")
    suspend fun clearTrades()
}

@Dao
interface ExperimentDao {
    @Query("SELECT * FROM experiments ORDER BY createdAtUtcMs DESC")
    fun observeExperiments(): Flow<List<ExperimentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExperiment(experiment: ExperimentEntity)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestampUtcMs DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertLog(log: AuditLogEntity)

    @Query("DELETE FROM audit_logs")
    suspend fun clearLogs()
}
