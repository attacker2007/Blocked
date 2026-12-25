package com.blocked.engine.network

import com.blocked.engine.evaluator.ScheduleEvaluator
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.TargetFeature

sealed interface DomainDecision {
    data object Allow : DomainDecision
    data class AllowByException(val rule: BlockingRule, val matchedPattern: String) : DomainDecision
    data class Block(val rule: BlockingRule, val matchedPattern: String) : DomainDecision
}

/**
 * Local domain and subdomain matcher for VpnService DNS filtering.
 *
 * Guarantees:
 * - Exact domain & dot-boundary subdomain matching (`example.com` matches `sub.example.com`,
 *   never `notexample.com`).
 * - Allowlist exceptions always take precedence over block rules.
 * - Feature-only rules (e.g., YOUTUBE_SHORTS) never trigger platform-wide domain blocks.
 */
object DomainMatcher {

    fun normalizeDomain(raw: String): String {
        return raw.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
            .removePrefix("*.")
            .trimEnd('.')
    }

    fun matchesDomain(queryDomain: String, rawPattern: String): Boolean {
        val domain = normalizeDomain(queryDomain)
        val pattern = normalizeDomain(rawPattern)
        if (domain.isEmpty() || pattern.isEmpty()) return false
        return domain == pattern || domain.endsWith(".$pattern")
    }

    fun evaluate(
        queryDomain: String,
        rules: List<BlockingRule>,
        localDayOfWeek: Int,
        localMinuteOfDay: Int,
        nowEpochMs: Long,
        activeOverrides: List<OverrideGrant> = emptyList(),
    ): DomainDecision {
        val normalized = normalizeDomain(queryDomain)
        if (normalized.isEmpty()) return DomainDecision.Allow

        val networkRules = rules
            .filter {
                it.isEnabled &&
                    it.targetFeature == TargetFeature.NETWORK_DOMAIN &&
                    it.blockingMethod == BlockingMethod.VPN_LOCAL_DNS
            }
            .sortedByDescending { it.priority }

        for (rule in networkRules) {
            if (!ScheduleEvaluator.isActive(rule.schedule, localDayOfWeek, localMinuteOfDay)) {
                continue
            }
            if (activeOverrides.any { it.ruleId == rule.id && it.isActiveAt(nowEpochMs) }) {
                continue
            }

            // Exceptions take strict precedence over block patterns.
            val whitelistMatch = rule.exceptions
                .firstOrNull {
                    it.type == ExceptionType.WHITELIST_DOMAIN &&
                        matchesDomain(normalized, it.pattern)
                }
            if (whitelistMatch != null) {
                return DomainDecision.AllowByException(rule, whitelistMatch.pattern)
            }

            val blockedPattern = rule.domainPatterns.firstOrNull { matchesDomain(normalized, it) }
            if (blockedPattern != null) {
                return DomainDecision.Block(rule, blockedPattern)
            }
        }

        return DomainDecision.Allow
    }
}
