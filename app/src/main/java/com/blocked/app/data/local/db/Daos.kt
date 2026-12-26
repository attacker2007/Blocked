package com.blocked.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RuleDao {
    @Query("SELECT * FROM blocking_rules WHERE deleted_at_ms IS NULL ORDER BY priority DESC, updated_at_ms DESC")
    fun observeAllActive(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM blocking_rules WHERE deleted_at_ms IS NULL AND is_enabled = 1 ORDER BY priority DESC")
    fun observeEnabled(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM blocking_rules WHERE deleted_at_ms IS NULL AND is_enabled = 1 ORDER BY priority DESC")
    suspend fun getEnabledOnce(): List<RuleEntity>

    @Query("SELECT * FROM blocking_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RuleEntity?

    @Query("SELECT * FROM blocking_rules WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<RuleEntity?>

    @Query("SELECT * FROM blocking_rules WHERE target_feature = :feature AND deleted_at_ms IS NULL LIMIT 1")
    fun observeByFeature(feature: String): Flow<RuleEntity?>

    @Query("SELECT * FROM blocking_rules WHERE target_package = :packageName AND deleted_at_ms IS NULL ORDER BY priority DESC")
    fun observeByPackage(packageName: String): Flow<List<RuleEntity>>

    @Query("SELECT * FROM blocking_rules WHERE id IN (:ids)")
    suspend fun getByIdsIncludingDeleted(ids: List<String>): List<RuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RuleEntity>)

    @Query("UPDATE blocking_rules SET is_enabled = :enabled, updated_at_ms = :nowMs, sync_state = 'PENDING' WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, nowMs: Long)

    @Query("UPDATE blocking_rules SET deleted_at_ms = :nowMs, updated_at_ms = :nowMs, is_enabled = 0, sync_state = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, nowMs: Long)

    @Query("DELETE FROM blocking_rules")
    suspend fun clearAll()
}

data class DailyBlockCountTuple(
    val date_key: String,
    val count: Int,
    val estimated_minutes: Int,
)

data class PackageBlockCountTuple(
    val package_name: String?,
    val feature_type: String,
    val count: Int,
)

@Dao
interface AnalyticsDao {
    @Insert
    suspend fun insertEvent(event: BlockEventEntity)

    @Query("SELECT COUNT(*) FROM block_events WHERE date_key = :dateKey")
    fun observeBlockCountForDate(dateKey: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(estimated_minutes_saved), 0) FROM block_events WHERE date_key = :dateKey AND was_overridden = 0")
    fun observeEstimatedMinutesSavedForDate(dateKey: String): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM block_events
        WHERE date_key = :dateKey
          AND was_overridden = 0
          AND feature_type IN ('YOUTUBE_SHORTS', 'INSTAGRAM_REELS', 'TIKTOK_FOR_YOU')
        """,
    )
    fun observeShortFormBlockCountForDate(dateKey: String): Flow<Int>

    @Query(
        """
        SELECT date_key, COUNT(*) AS count, COALESCE(SUM(CASE WHEN was_overridden = 0 THEN estimated_minutes_saved ELSE 0 END), 0) AS estimated_minutes
        FROM block_events
        WHERE date_key >= :fromDateKey
        GROUP BY date_key
        ORDER BY date_key ASC
        """,
    )
    fun observeDailyTrend(fromDateKey: String): Flow<List<DailyBlockCountTuple>>

    @Query(
        """
        SELECT package_name, feature_type, COUNT(*) AS count
        FROM block_events
        WHERE date_key >= :fromDateKey
        GROUP BY package_name, feature_type
        ORDER BY count DESC
        LIMIT 10
        """,
    )
    fun observeTopBlockedTargets(fromDateKey: String): Flow<List<PackageBlockCountTuple>>

    @Query("SELECT * FROM block_events ORDER BY timestamp_ms DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 25): Flow<List<BlockEventEntity>>

    @Query("SELECT * FROM feature_usage_daily WHERE date_key = :dateKey")
    fun observeUsageForDate(dateKey: String): Flow<List<FeatureUsageDailyEntity>>

    @Query("SELECT * FROM feature_usage_daily WHERE date_key = :dateKey")
    suspend fun getUsageForDateOnce(dateKey: String): List<FeatureUsageDailyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyUsage(entity: FeatureUsageDailyEntity)

    @Query("SELECT measured_seconds FROM feature_usage_daily WHERE date_key = :dateKey AND rule_id = :ruleId LIMIT 1")
    suspend fun getMeasuredSeconds(dateKey: String, ruleId: String): Int?

    @Query("DELETE FROM feature_usage_daily WHERE date_key = :dateKey AND rule_id = :ruleId")
    suspend fun deleteDailyUsageForRule(dateKey: String, ruleId: String)

    @Insert
    suspend fun insertOverride(session: OverrideSessionEntity)

    @Query("SELECT * FROM override_sessions WHERE expires_at_ms > :nowMs")
    fun observeActiveOverrides(nowMs: Long): Flow<List<OverrideSessionEntity>>

    @Query("SELECT * FROM override_sessions WHERE expires_at_ms > :nowMs")
    suspend fun getActiveOverridesOnce(nowMs: Long): List<OverrideSessionEntity>

    @Query("SELECT COUNT(*) FROM override_sessions WHERE rule_id = :ruleId AND date_key = :dateKey")
    suspend fun countOverridesForDay(ruleId: String, dateKey: String): Int

    @Query("SELECT rule_id, COUNT(*) AS count FROM override_sessions WHERE date_key = :dateKey GROUP BY rule_id")
    suspend fun getOverrideCountsForDate(dateKey: String): List<OverrideCountTuple>

    @Query("DELETE FROM block_events")
    suspend fun clearEvents()

    @Query("DELETE FROM feature_usage_daily")
    suspend fun clearDailyUsage()

    @Query("DELETE FROM override_sessions")
    suspend fun clearOverrides()
}

data class OverrideCountTuple(
    val rule_id: String,
    val count: Int,
)

@Dao
interface SyncQueueDao {
    @Insert
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("SELECT * FROM sync_queue ORDER BY enqueued_at_ms ASC LIMIT :limit")
    suspend fun peekBatch(limit: Int = 100): List<SyncQueueEntity>

    @Query("DELETE FROM sync_queue WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observePendingCount(): Flow<Int>

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()
}
