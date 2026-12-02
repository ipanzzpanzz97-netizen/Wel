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

    @Query("SELECT * FROM market_snapshots ORDER BY pair ASC")
    suspend fun getAllSnapshotsOnce(): List<MarketSnapshotEntity>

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

/**
 * Immutable Paper Signal Tracker DAO (Sec 162).
 * Intentionally provides NO delete methods so failed signals cannot be erased.
 */
@Dao
interface PaperSignalDao {
    @Query("SELECT * FROM paper_signals ORDER BY timestampUtcMs DESC")
    fun observeAllSignals(): Flow<List<PaperSignalEntity>>

    @Query("SELECT * FROM paper_signals ORDER BY timestampUtcMs DESC")
    suspend fun getAllSignalsOnce(): List<PaperSignalEntity>

    @Query("SELECT * FROM paper_signals WHERE outcomeStatus = 'PENDING'")
    suspend fun getPendingSignals(): List<PaperSignalEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImmutableSignal(signal: PaperSignalEntity)

    @Query(
        "UPDATE paper_signals SET outcomeStatus = :status, evaluatedPrice = :price, evaluatedAtUtcMs = :evaluatedAt, netReturnPctAfterCosts = :netReturnPct, brierScore = :brier, logLoss = :logLoss WHERE signalId = :id AND outcomeStatus = 'PENDING'"
    )
    suspend fun evaluatePendingSignal(
        id: String,
        status: String,
        price: Double?,
        evaluatedAt: Long,
        netReturnPct: Double?,
        brier: Double?,
        logLoss: Double?
    )
}

@Dao
interface ScannerAlertDao {
    @Query("SELECT * FROM scanner_alerts ORDER BY createdAtUtcMs DESC LIMIT 150")
    fun observeAlerts(): Flow<List<ScannerAlertEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM scanner_alerts WHERE dedupKey = :dedupKey)")
    suspend fun existsByDedupKey(dedupKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlertIfNew(alert: ScannerAlertEntity): Long

    @Query("UPDATE scanner_alerts SET isRead = 1 WHERE alertId = :alertId")
    suspend fun markAlertRead(alertId: String)

    @Query("UPDATE scanner_alerts SET isRead = 1")
    suspend fun markAllRead()
}

/**
 * Immutable Quantum Forecast DAO (Sec 9).
 * Intentionally provides NO delete/edit methods on past forecasts.
 */
@Dao
interface QuantumForecastDao {
    @Query("SELECT * FROM quantum_forecasts ORDER BY timestampUtcMs DESC")
    fun observeAllQuantumForecasts(): Flow<List<QuantumForecastEntity>>

    @Query("SELECT * FROM quantum_forecasts WHERE outcomeStatus = 'PENDING'")
    suspend fun getPendingQuantumForecasts(): List<QuantumForecastEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImmutableForecast(entity: QuantumForecastEntity)

    @Query(
        """
        UPDATE quantum_forecasts
        SET outcomeStatus = :outcomeStatus,
            actualPrice = :actualPrice,
            evaluatedAtUtcMs = :evaluatedAt,
            multiClassBrier = :brier,
            multiClassLogLoss = :logLoss,
            absError = :absError,
            squaredError = :squaredError
        WHERE quantumId = :id AND outcomeStatus = 'PENDING'
        """
    )
    suspend fun settlePendingForecast(
        id: String,
        outcomeStatus: String,
        actualPrice: Double?,
        evaluatedAt: Long,
        brier: Double?,
        logLoss: Double?,
        absError: Double?,
        squaredError: Double?
    )
}

@Dao
interface PointInTimeSnapshotDao {
    @Query("SELECT * FROM pit_snapshots ORDER BY decisionTimeUtcMs DESC LIMIT 100")
    fun observeSnapshots(): Flow<List<PointInTimeSnapshotEntity>>

    @Query("SELECT * FROM pit_snapshots WHERE quantumReportId = :reportId LIMIT 1")
    suspend fun getSnapshotForReport(reportId: String): PointInTimeSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImmutableSnapshot(snapshot: PointInTimeSnapshotEntity)
}

@Dao
interface ModelGovernanceDao {
    @Query("SELECT * FROM model_governance ORDER BY createdAtUtcMs DESC")
    fun observeModelVersions(): Flow<List<ModelGovernanceEntity>>

    @Query("SELECT * FROM model_governance ORDER BY createdAtUtcMs DESC")
    suspend fun getAllVersionsOnce(): List<ModelGovernanceEntity>

    @Query("SELECT * FROM model_governance WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveChampion(): ModelGovernanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModelVersion(entity: ModelGovernanceEntity)

    @Query("UPDATE model_governance SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE model_governance SET isActive = 1, role = 'CHAMPION' WHERE versionId = :versionId")
    suspend fun activateVersion(versionId: String)

    @Query("UPDATE model_governance SET isActive = 0, role = 'ROLLED_BACK' WHERE versionId = :versionId")
    suspend fun markRolledBack(versionId: String)
}
