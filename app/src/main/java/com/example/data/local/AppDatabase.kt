package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MarketSnapshotEntity::class,
        ForecastEntity::class,
        PaperPositionEntity::class,
        PaperTradeEntity::class,
        ExperimentEntity::class,
        AuditLogEntity::class,
        PaperSignalEntity::class,
        ScannerAlertEntity::class,
        QuantumForecastEntity::class,
        PointInTimeSnapshotEntity::class,
        ModelGovernanceEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun marketSnapshotDao(): MarketSnapshotDao
    abstract fun forecastDao(): ForecastDao
    abstract fun paperTradingDao(): PaperTradingDao
    abstract fun experimentDao(): ExperimentDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun paperSignalDao(): PaperSignalDao
    abstract fun scannerAlertDao(): ScannerAlertDao
    abstract fun quantumForecastDao(): QuantumForecastDao
    abstract fun pointInTimeSnapshotDao(): PointInTimeSnapshotDao
    abstract fun modelGovernanceDao(): ModelGovernanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `paper_signals` (
                        `signalId` TEXT NOT NULL,
                        `timestampUtcMs` INTEGER NOT NULL,
                        `coin` TEXT NOT NULL,
                        `pair` TEXT NOT NULL,
                        `classification` TEXT NOT NULL,
                        `referencePrice` REAL NOT NULL,
                        `horizonHours` INTEGER NOT NULL,
                        `expiryAtUtcMs` INTEGER NOT NULL,
                        `targetPrice` REAL NOT NULL,
                        `invalidationPrice` REAL NOT NULL,
                        `validatedProbability` REAL,
                        `setupScore` REAL,
                        `regime` TEXT NOT NULL,
                        `supportingEvidence` TEXT NOT NULL,
                        `outcomeStatus` TEXT NOT NULL,
                        `evaluatedPrice` REAL,
                        `evaluatedAtUtcMs` INTEGER,
                        `netReturnPctAfterCosts` REAL,
                        `brierScore` REAL,
                        `logLoss` REAL,
                        PRIMARY KEY(`signalId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `scanner_alerts` (
                        `alertId` TEXT NOT NULL,
                        `dedupKey` TEXT NOT NULL,
                        `pair` TEXT NOT NULL,
                        `alertType` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `createdAtUtcMs` INTEGER NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        PRIMARY KEY(`alertId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_scanner_alerts_dedupKey` ON `scanner_alerts` (`dedupKey`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `quantum_forecasts` (
                        `quantumId` TEXT NOT NULL,
                        `timestampUtcMs` INTEGER NOT NULL,
                        `pair` TEXT NOT NULL,
                        `horizonCode` TEXT NOT NULL,
                        `expiryAtUtcMs` INTEGER NOT NULL,
                        `referencePrice` REAL NOT NULL,
                        `pBullish` REAL NOT NULL,
                        `pBearish` REAL NOT NULL,
                        `pNeutral` REAL NOT NULL,
                        `expectedPrice` REAL NOT NULL,
                        `medianPrice` REAL NOT NULL,
                        `p10Price` REAL NOT NULL,
                        `p90Price` REAL NOT NULL,
                        `calibrationStatus` TEXT NOT NULL,
                        `regime` TEXT NOT NULL,
                        `modelVersion` TEXT NOT NULL,
                        `dataSource` TEXT NOT NULL,
                        `actionDecision` TEXT NOT NULL,
                        `outcomeStatus` TEXT NOT NULL,
                        `actualPrice` REAL,
                        `evaluatedAtUtcMs` INTEGER,
                        `multiClassBrier` REAL,
                        `multiClassLogLoss` REAL,
                        `absError` REAL,
                        `squaredError` REAL,
                        PRIMARY KEY(`quantumId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pit_snapshots` (
                        `snapshotId` TEXT NOT NULL,
                        `quantumReportId` TEXT NOT NULL,
                        `pair` TEXT NOT NULL,
                        `decisionTimeUtcMs` INTEGER NOT NULL,
                        `tickerLastPrice` REAL,
                        `tickerEventUtcMs` INTEGER,
                        `orderBookSpreadBps` REAL,
                        `candleCountsSummary` TEXT NOT NULL,
                        `newsCountUsed` INTEGER NOT NULL,
                        `lineageJson` TEXT NOT NULL,
                        `inputHashSha256` TEXT NOT NULL,
                        `systemHealth` TEXT NOT NULL,
                        `deploymentMode` TEXT NOT NULL,
                        PRIMARY KEY(`snapshotId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `model_governance` (
                        `versionId` TEXT NOT NULL,
                        `modelName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `promptVersion` TEXT NOT NULL,
                        `paramsSummary` TEXT NOT NULL,
                        `changeReason` TEXT NOT NULL,
                        `oosBrier` REAL,
                        `oosReturnPct` REAL,
                        `trialCountAtEval` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `rolledBackFromVersionId` TEXT,
                        `createdAtUtcMs` INTEGER NOT NULL,
                        PRIMARY KEY(`versionId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "luno_ai_research.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
