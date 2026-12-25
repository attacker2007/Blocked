package com.blocked.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        RuleEntity::class,
        BlockEventEntity::class,
        FeatureUsageDailyEntity::class,
        OverrideSessionEntity::class,
        SyncQueueEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class BlockedDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao
    abstract fun analyticsDao(): AnalyticsDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        const val DB_NAME = "blocked_local.db"
    }
}

object Migrations {
    /**
     * Explicit migration registry. Add Migration(1, 2), etc. here as the schema evolves.
     * Never use fallbackToDestructiveMigration() in production so user rules are preserved.
     */
    val ALL: Array<Migration> = emptyArray()
}
