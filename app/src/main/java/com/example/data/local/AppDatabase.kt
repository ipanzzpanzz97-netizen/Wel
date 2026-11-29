package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MarketSnapshotEntity::class,
        ForecastEntity::class,
        PaperPositionEntity::class,
        PaperTradeEntity::class,
        ExperimentEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun marketSnapshotDao(): MarketSnapshotDao
    abstract fun forecastDao(): ForecastDao
    abstract fun paperTradingDao(): PaperTradingDao
    abstract fun experimentDao(): ExperimentDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "luno_ai_research.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
