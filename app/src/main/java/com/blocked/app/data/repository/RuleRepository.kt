package com.blocked.app.data.repository

import com.blocked.app.data.local.db.RuleDao
import com.blocked.app.data.local.db.RuleEntityMapper
import com.blocked.app.data.local.db.SyncQueueDao
import com.blocked.app.data.local.db.SyncQueueEntity
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RuleRepository @Inject constructor(
    private val ruleDao: RuleDao,
    private val syncQueueDao: SyncQueueDao,
) {
    val allRules: Flow<List<BlockingRule>> = ruleDao.observeAllActive().map { list ->
        list.map(RuleEntityMapper::toDomain)
    }

    val enabledRules: Flow<List<BlockingRule>> = ruleDao.observeEnabled().map { list ->
        list.map(RuleEntityMapper::toDomain)
    }

    fun observeRule(id: String): Flow<BlockingRule?> = ruleDao.observeById(id).map { entity ->
        entity?.takeIf { it.deletedAtEpochMs == null }?.let(RuleEntityMapper::toDomain)
    }

    fun observeRulesForPackage(packageName: String): Flow<List<BlockingRule>> =
        ruleDao.observeByPackage(packageName).map { list -> list.map(RuleEntityMapper::toDomain) }

    fun observeYouTubeShortsRule(): Flow<BlockingRule?> =
        ruleDao.observeByFeature(TargetFeature.YOUTUBE_SHORTS.name).map { it?.let(RuleEntityMapper::toDomain) }

    suspend fun getEnabledOnce(): List<BlockingRule> =
        ruleDao.getEnabledOnce().map(RuleEntityMapper::toDomain)

    suspend fun getById(id: String): BlockingRule? =
        ruleDao.getById(id)?.takeIf { it.deletedAtEpochMs == null }?.let(RuleEntityMapper::toDomain)

    suspend fun upsertRule(rule: BlockingRule) {
        val now = System.currentTimeMillis()
        val updated = rule.copy(updatedAtEpochMs = now)
        ruleDao.upsert(RuleEntityMapper.toEntity(updated, syncState = "PENDING"))
        syncQueueDao.enqueue(
            SyncQueueEntity(
                ruleId = updated.id,
                operation = "UPSERT",
                enqueuedAtEpochMs = now,
            ),
        )
    }

    suspend fun setRuleEnabled(id: String, enabled: Boolean) {
        val now = System.currentTimeMillis()
        ruleDao.setEnabled(id, enabled, now)
        syncQueueDao.enqueue(
            SyncQueueEntity(
                ruleId = id,
                operation = "UPSERT",
                enqueuedAtEpochMs = now,
            ),
        )
    }

    suspend fun deleteRule(id: String) {
        val now = System.currentTimeMillis()
        ruleDao.softDelete(id, now)
        syncQueueDao.enqueue(
            SyncQueueEntity(
                ruleId = id,
                operation = "DELETE",
                enqueuedAtEpochMs = now,
            ),
        )
    }

    suspend fun ensureDefaultYouTubeShortsRule(defaultName: String, defaultMessage: String): BlockingRule {
        val current = ruleDao.getEnabledOnce().firstOrNull { it.targetFeature == TargetFeature.YOUTUBE_SHORTS.name }
        if (current != null) return RuleEntityMapper.toDomain(current)

        val rule = BlockingRule(
            id = YOUTUBE_SHORTS_DEFAULT_ID,
            name = defaultName,
            targetPackage = "com.google.android.youtube",
            targetFeature = TargetFeature.YOUTUBE_SHORTS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            enforcementBehaviour = EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER,
            isEnabled = true,
            schedule = RuleSchedule(alwaysActive = true),
            dailyAllowance = DailyAllowance(enabled = false, limitSeconds = 0),
            overridePolicy = OverridePolicy(
                allowTemporaryOverride = true,
                durationMinutes = 5,
                maxOverridesPerDay = 2,
            ),
            customMessage = defaultMessage,
            priority = 200,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        upsertRule(rule)
        return rule
    }

    suspend fun replaceAllFromBackup(rules: List<BlockingRule>) {
        val now = System.currentTimeMillis()
        ruleDao.clearAll()
        val entities = rules.map { RuleEntityMapper.toEntity(it.copy(updatedAtEpochMs = now), syncState = "PENDING") }
        ruleDao.upsertAll(entities)
    }

    suspend fun clearAllLocal() {
        ruleDao.clearAll()
        syncQueueDao.clearAll()
    }

    fun newRuleId(): String = UUID.randomUUID().toString()

    companion object {
        const val YOUTUBE_SHORTS_DEFAULT_ID = "00000000-0000-4000-8000-000000000101"
    }
}
