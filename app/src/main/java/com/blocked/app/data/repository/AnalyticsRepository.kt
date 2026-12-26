package com.blocked.app.data.repository

import com.blocked.app.data.local.db.AnalyticsDao
import com.blocked.app.data.local.db.BlockEventEntity
import com.blocked.app.data.local.db.DailyBlockCountTuple
import com.blocked.app.data.local.db.FeatureUsageDailyEntity
import com.blocked.app.data.local.db.OverrideSessionEntity
import com.blocked.app.data.local.db.PackageBlockCountTuple
import com.blocked.app.data.local.db.RuleEntityMapper
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.TargetFeature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnalyticsRepository @Inject constructor(
    private val analyticsDao: AnalyticsDao,
) {
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun todayKey(): String = LocalDate.now().format(dateFormatter)

    fun daysAgoKey(days: Int): String = LocalDate.now().minusDays(days.toLong()).format(dateFormatter)

    fun observeTodayBlockCount(): Flow<Int> = analyticsDao.observeBlockCountForDate(todayKey())

    fun observeTodayEstimatedMinutesSaved(): Flow<Int> =
        analyticsDao.observeEstimatedMinutesSavedForDate(todayKey())

    fun observeTodayShortFormBlockCount(): Flow<Int> =
        analyticsDao.observeShortFormBlockCountForDate(todayKey())

    fun observeSevenDayTrend(): Flow<List<DailyBlockCountTuple>> =
        analyticsDao.observeDailyTrend(daysAgoKey(6))

    fun observeTopBlockedTargets(): Flow<List<PackageBlockCountTuple>> =
        analyticsDao.observeTopBlockedTargets(daysAgoKey(6))

    fun observeRecentEvents(limit: Int = 25): Flow<List<BlockEventEntity>> =
        analyticsDao.observeRecentEvents(limit)

    fun observeTodayFeatureUsage(): Flow<List<FeatureUsageDailyEntity>> =
        analyticsDao.observeUsageForDate(todayKey())

    fun observeActiveOverrides(nowMs: Long = System.currentTimeMillis()): Flow<List<OverrideGrant>> =
        analyticsDao.observeActiveOverrides(nowMs).map { list -> list.map(RuleEntityMapper::toOverrideGrant) }

    suspend fun getActiveOverridesOnce(nowMs: Long = System.currentTimeMillis()): List<OverrideGrant> =
        analyticsDao.getActiveOverridesOnce(nowMs).map(RuleEntityMapper::toOverrideGrant)

    suspend fun getTodayUsedSecondsMap(): Map<String, Int> =
        analyticsDao.getUsageForDateOnce(todayKey()).associate { it.ruleId to it.measuredSeconds }

    suspend fun getTodayOverrideCountsMap(): Map<String, Int> =
        analyticsDao.getOverrideCountsForDate(todayKey()).associate { it.rule_id to it.count }

    suspend fun recordBlockEvent(
        ruleId: String,
        ruleName: String,
        packageName: String?,
        feature: TargetFeature,
        domain: String? = null,
        actionTaken: String,
        wasOverridden: Boolean = false,
        estimatedMinutesSaved: Int = 0,
    ) {
        analyticsDao.insertEvent(
            BlockEventEntity(
                timestampEpochMs = System.currentTimeMillis(),
                dateKey = todayKey(),
                ruleId = ruleId,
                ruleName = ruleName,
                packageName = packageName,
                featureType = feature.name,
                domain = domain,
                actionTaken = actionTaken,
                wasOverridden = wasOverridden,
                estimatedMinutesSaved = if (wasOverridden) 0 else estimatedMinutesSaved,
            ),
        )
    }

    suspend fun incrementMeasuredFeatureSeconds(
        ruleId: String,
        packageName: String?,
        feature: TargetFeature,
        deltaSeconds: Int,
    ) {
        val dateKey = todayKey()
        val current = analyticsDao.getMeasuredSeconds(dateKey, ruleId) ?: 0
        analyticsDao.upsertDailyUsage(
            FeatureUsageDailyEntity(
                dateKey = dateKey,
                ruleId = ruleId,
                packageName = packageName,
                featureType = feature.name,
                measuredSeconds = current + deltaSeconds,
            ),
        )
    }

    suspend fun resetDailyUsage(ruleId: String) {
        analyticsDao.deleteDailyUsageForRule(todayKey(), ruleId)
    }

    suspend fun grantTemporaryOverride(
        ruleId: String,
        durationMinutes: Int,
        reason: String = "user_requested",
    ): OverrideGrant {
        val now = System.currentTimeMillis()
        val expires = now + durationMinutes.coerceIn(1, 120) * 60_000L
        analyticsDao.insertOverride(
            OverrideSessionEntity(
                ruleId = ruleId,
                dateKey = todayKey(),
                grantedAtEpochMs = now,
                expiresAtEpochMs = expires,
                reason = reason,
            ),
        )
        return OverrideGrant(
            ruleId = ruleId,
            grantedAtEpochMs = now,
            expiresAtEpochMs = expires,
            reason = reason,
        )
    }

    suspend fun clearAllLocal() {
        analyticsDao.clearEvents()
        analyticsDao.clearDailyUsage()
        analyticsDao.clearOverrides()
    }
}
