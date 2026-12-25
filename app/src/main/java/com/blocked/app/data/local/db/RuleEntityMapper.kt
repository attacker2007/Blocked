package com.blocked.app.data.local.db

import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object RuleEntityMapper {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun toDomain(entity: RuleEntity): BlockingRule {
        val schedule = runCatching {
            json.decodeFromString<RuleSchedule>(entity.scheduleJson)
        }.getOrDefault(RuleSchedule())

        val exceptions = runCatching {
            json.decodeFromString<List<RuleException>>(entity.exceptionsJson)
        }.getOrDefault(emptyList())

        val overridePolicy = runCatching {
            json.decodeFromString<OverridePolicy>(entity.overridePolicyJson)
        }.getOrDefault(OverridePolicy())

        val domains = runCatching {
            json.decodeFromString<List<String>>(entity.domainPatternsJson)
        }.getOrDefault(emptyList())

        val urls = runCatching {
            json.decodeFromString<List<String>>(entity.urlPatternsJson)
        }.getOrDefault(emptyList())

        val subreddits = runCatching {
            json.decodeFromString<List<String>>(entity.subredditPatternsJson)
        }.getOrDefault(emptyList())

        return BlockingRule(
            id = entity.id,
            name = entity.name,
            targetPackage = entity.targetPackage,
            targetFeature = runCatching { TargetFeature.valueOf(entity.targetFeature) }
                .getOrDefault(TargetFeature.WHOLE_APP),
            blockingMethod = runCatching { BlockingMethod.valueOf(entity.blockingMethod) }
                .getOrDefault(BlockingMethod.ACCESSIBILITY_APP),
            enforcementBehaviour = runCatching { EnforcementBehaviour.valueOf(entity.enforcementBehaviour) }
                .getOrDefault(EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER),
            isEnabled = entity.isEnabled,
            schedule = schedule,
            dailyAllowance = DailyAllowance(
                enabled = entity.allowanceEnabled,
                limitSeconds = entity.allowanceSeconds,
            ),
            exceptions = exceptions,
            overridePolicy = overridePolicy,
            customMessage = entity.customMessage,
            priority = entity.priority,
            domainPatterns = domains,
            urlPatterns = urls,
            subredditPatterns = subreddits,
            isParentManaged = entity.isParentManaged,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
    }

    fun toEntity(
        rule: BlockingRule,
        syncState: String = "PENDING",
        deletedAtEpochMs: Long? = null,
    ): RuleEntity = RuleEntity(
        id = rule.id,
        name = rule.name,
        targetPackage = rule.targetPackage,
        targetFeature = rule.targetFeature.name,
        blockingMethod = rule.blockingMethod.name,
        enforcementBehaviour = rule.enforcementBehaviour.name,
        isEnabled = rule.isEnabled,
        scheduleJson = json.encodeToString(rule.schedule),
        allowanceEnabled = rule.dailyAllowance.enabled,
        allowanceSeconds = rule.dailyAllowance.limitSeconds,
        exceptionsJson = json.encodeToString(rule.exceptions),
        overridePolicyJson = json.encodeToString(rule.overridePolicy),
        customMessage = rule.customMessage,
        priority = rule.priority,
        domainPatternsJson = json.encodeToString(rule.domainPatterns),
        urlPatternsJson = json.encodeToString(rule.urlPatterns),
        subredditPatternsJson = json.encodeToString(rule.subredditPatterns),
        isParentManaged = rule.isParentManaged,
        syncState = syncState,
        updatedAtEpochMs = rule.updatedAtEpochMs,
        deletedAtEpochMs = deletedAtEpochMs,
    )

    fun toOverrideGrant(entity: OverrideSessionEntity): OverrideGrant = OverrideGrant(
        ruleId = entity.ruleId,
        grantedAtEpochMs = entity.grantedAtEpochMs,
        expiresAtEpochMs = entity.expiresAtEpochMs,
        reason = entity.reason,
    )
}
