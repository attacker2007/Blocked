package com.blocked.app.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "blocking_rules",
    indices = [
        Index(value = ["target_package"]),
        Index(value = ["is_enabled", "priority"]),
    ],
)
data class RuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "target_package") val targetPackage: String?,
    @ColumnInfo(name = "target_feature") val targetFeature: String,
    @ColumnInfo(name = "blocking_method") val blockingMethod: String,
    @ColumnInfo(name = "enforcement_behaviour") val enforcementBehaviour: String,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean,
    @ColumnInfo(name = "schedule_json") val scheduleJson: String,
    @ColumnInfo(name = "allowance_enabled") val allowanceEnabled: Boolean,
    @ColumnInfo(name = "allowance_seconds") val allowanceSeconds: Int,
    @ColumnInfo(name = "exceptions_json") val exceptionsJson: String,
    @ColumnInfo(name = "override_policy_json") val overridePolicyJson: String,
    @ColumnInfo(name = "custom_message") val customMessage: String,
    val priority: Int,
    @ColumnInfo(name = "domain_patterns_json") val domainPatternsJson: String,
    @ColumnInfo(name = "url_patterns_json") val urlPatternsJson: String,
    @ColumnInfo(name = "subreddit_patterns_json") val subredditPatternsJson: String,
    @ColumnInfo(name = "is_parent_managed") val isParentManaged: Boolean,
    @ColumnInfo(name = "sync_state") val syncState: String = "PENDING",
    @ColumnInfo(name = "updated_at_ms") val updatedAtEpochMs: Long,
    @ColumnInfo(name = "deleted_at_ms") val deletedAtEpochMs: Long? = null,
)

@Entity(
    tableName = "block_events",
    indices = [
        Index(value = ["timestamp_ms"]),
        Index(value = ["date_key", "rule_id"]),
    ],
)
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "timestamp_ms") val timestampEpochMs: Long,
    @ColumnInfo(name = "date_key") val dateKey: String,
    @ColumnInfo(name = "rule_id") val ruleId: String,
    @ColumnInfo(name = "rule_name") val ruleName: String,
    @ColumnInfo(name = "package_name") val packageName: String?,
    @ColumnInfo(name = "feature_type") val featureType: String,
    val domain: String?,
    @ColumnInfo(name = "action_taken") val actionTaken: String,
    @ColumnInfo(name = "was_overridden") val wasOverridden: Boolean = false,
    @ColumnInfo(name = "estimated_minutes_saved") val estimatedMinutesSaved: Int = 0,
)

@Entity(
    tableName = "feature_usage_daily",
    primaryKeys = ["date_key", "rule_id"],
)
data class FeatureUsageDailyEntity(
    @ColumnInfo(name = "date_key") val dateKey: String,
    @ColumnInfo(name = "rule_id") val ruleId: String,
    @ColumnInfo(name = "package_name") val packageName: String?,
    @ColumnInfo(name = "feature_type") val featureType: String,
    @ColumnInfo(name = "measured_seconds") val measuredSeconds: Int,
)

@Entity(
    tableName = "override_sessions",
    indices = [Index(value = ["rule_id", "date_key"])],
)
data class OverrideSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "rule_id") val ruleId: String,
    @ColumnInfo(name = "date_key") val dateKey: String,
    @ColumnInfo(name = "granted_at_ms") val grantedAtEpochMs: Long,
    @ColumnInfo(name = "expires_at_ms") val expiresAtEpochMs: Long,
    val reason: String,
)

@Entity(
    tableName = "sync_queue",
    indices = [Index(value = ["rule_id"])],
)
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "rule_id") val ruleId: String,
    val operation: String, // UPSERT | DELETE
    @ColumnInfo(name = "enqueued_at_ms") val enqueuedAtEpochMs: Long,
)
