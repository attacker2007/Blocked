package com.blocked.engine.evaluator

import com.blocked.engine.detector.FeatureDetectorRegistry
import com.blocked.engine.model.BlockDecision
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionMatch
import com.blocked.engine.model.DetectionResult
import com.blocked.engine.model.DetectionSource
import com.blocked.engine.model.EvaluationContext
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiTreeSnapshot

/**
 * Deterministic, stateless, offline-first rule evaluator.
 * Evaluates enabled rules sorted by descending priority.
 */
class BlockingEngine(
    private val detectorRegistry: FeatureDetectorRegistry = FeatureDetectorRegistry(),
) {

    fun evaluate(
        rules: List<BlockingRule>,
        snapshot: UiTreeSnapshot,
        context: EvaluationContext,
    ): BlockDecision {
        if (!snapshot.isScreenInteractive) return BlockDecision.Allow

        val candidateRules = rules
            .asSequence()
            .filter { it.isEnabled }
            .filter { it.blockingMethod != BlockingMethod.VPN_LOCAL_DNS }
            .sortedByDescending { it.priority }
            .toList()

        for (rule in candidateRules) {
            // 1. Check schedule
            if (!ScheduleEvaluator.isActive(rule.schedule, context.localDayOfWeek, context.localMinuteOfDay)) {
                continue
            }

            // 2. Check package-level whitelist exception
            val packageWhitelisted = rule.exceptions.any {
                it.type == ExceptionType.WHITELIST_PACKAGE &&
                    it.pattern.equals(snapshot.packageName, ignoreCase = true)
            }
            if (packageWhitelisted) continue

            // 3. Match target feature or whole app
            val match = matchRule(rule, snapshot) ?: continue

            // 4. Check active temporary override grant
            val activeOverride = context.activeOverrides.firstOrNull {
                it.ruleId == rule.id && it.isActiveAt(context.nowEpochMs)
            }
            if (activeOverride != null) {
                return BlockDecision.AllowTemporarily(
                    rule = rule,
                    overrideGrant = activeOverride,
                    match = match,
                )
            }

            // 5. Check daily allowance (if configured and not yet exhausted)
            if (rule.dailyAllowance.enabled && rule.dailyAllowance.limitSeconds > 0) {
                val usedSeconds = context.usedSecondsByRuleId[rule.id] ?: 0
                val remaining = rule.dailyAllowance.limitSeconds - usedSeconds
                if (remaining > 0) {
                    return BlockDecision.AllowAndTrackUsage(
                        rule = rule,
                        match = match,
                        usedSeconds = usedSeconds,
                        remainingSeconds = remaining,
                    )
                }
            }

            // 6. Compute override eligibility & return block decision
            val overridesUsed = context.overridesUsedTodayByRuleId[rule.id] ?: 0
            val remainingOverrides = (rule.overridePolicy.maxOverridesPerDay - overridesUsed).coerceAtLeast(0)
            val canOverride = rule.overridePolicy.allowTemporaryOverride && remainingOverrides > 0

            val reason = when {
                rule.dailyAllowance.enabled && rule.dailyAllowance.limitSeconds > 0 ->
                    "Daily limit reached (${rule.dailyAllowance.limitSeconds / 60} min)"
                match.detail.isNotBlank() -> match.detail
                else -> "Blocked by rule: ${rule.name}"
            }

            return BlockDecision.Block(
                rule = rule,
                match = match,
                enforcement = rule.enforcementBehaviour,
                customMessage = rule.customMessage,
                canTemporaryOverride = canOverride,
                remainingOverridesToday = remainingOverrides,
                reason = reason,
            )
        }

        return BlockDecision.Allow
    }

    /**
     * Evaluates whole-app usage limits using UsageStatsManager totals independently of UI trees.
     */
    fun evaluateUsageLimit(
        rules: List<BlockingRule>,
        packageName: String,
        usedSecondsToday: Int,
        context: EvaluationContext,
    ): BlockDecision {
        val matchingRules = rules
            .filter {
                it.isEnabled &&
                    it.targetFeature == TargetFeature.WHOLE_APP &&
                    it.targetPackage == packageName &&
                    it.dailyAllowance.enabled &&
                    it.dailyAllowance.limitSeconds > 0
            }
            .sortedByDescending { it.priority }

        for (rule in matchingRules) {
            if (!ScheduleEvaluator.isActive(rule.schedule, context.localDayOfWeek, context.localMinuteOfDay)) {
                continue
            }
            val match = DetectionMatch(
                feature = TargetFeature.WHOLE_APP,
                confidence = 1.0f,
                source = DetectionSource.PACKAGE_MATCH,
                detail = "Daily app limit: ${usedSecondsToday / 60} / ${rule.dailyAllowance.limitSeconds / 60} min",
                matchedValue = packageName,
                matchedPackage = packageName,
            )
            val activeOverride = context.activeOverrides.firstOrNull {
                it.ruleId == rule.id && it.isActiveAt(context.nowEpochMs)
            }
            if (activeOverride != null) {
                return BlockDecision.AllowTemporarily(rule, activeOverride, match)
            }
            val remaining = rule.dailyAllowance.limitSeconds - usedSecondsToday
            if (remaining > 0) {
                return BlockDecision.AllowAndTrackUsage(rule, match, usedSecondsToday, remaining)
            }
            val overridesUsed = context.overridesUsedTodayByRuleId[rule.id] ?: 0
            val remainingOverrides = (rule.overridePolicy.maxOverridesPerDay - overridesUsed).coerceAtLeast(0)
            return BlockDecision.Block(
                rule = rule,
                match = match,
                enforcement = rule.enforcementBehaviour,
                customMessage = rule.customMessage,
                canTemporaryOverride = rule.overridePolicy.allowTemporaryOverride && remainingOverrides > 0,
                remainingOverridesToday = remainingOverrides,
                reason = match.detail,
            )
        }
        return BlockDecision.Allow
    }

    private fun matchRule(rule: BlockingRule, snapshot: UiTreeSnapshot): DetectionMatch? {
        return when (rule.targetFeature) {
            TargetFeature.WHOLE_APP -> {
                if (rule.targetPackage == snapshot.packageName && !snapshot.isPictureInPicture) {
                    DetectionMatch(
                        feature = TargetFeature.WHOLE_APP,
                        confidence = 1.0f,
                        source = DetectionSource.PACKAGE_MATCH,
                        detail = "Foreground app matched: ${snapshot.packageName}",
                        matchedValue = snapshot.packageName,
                        matchedPackage = snapshot.packageName,
                    )
                } else {
                    null
                }
            }

            TargetFeature.NETWORK_DOMAIN -> null

            else -> {
                val detector = detectorRegistry.detectorFor(rule.targetFeature) ?: return null
                if (!detector.supports(snapshot.packageName)) return null
                when (val result = detector.detect(snapshot, rule)) {
                    is DetectionResult.Matched -> result.match
                    DetectionResult.NotMatched -> null
                }
            }
        }
    }

    fun shouldInspectPackage(packageName: String, rules: List<BlockingRule>): Boolean {
        return detectorRegistry.hasDetectorForPackage(packageName, rules)
    }
}
