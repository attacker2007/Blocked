package com.blocked.engine.model

import kotlinx.serialization.Serializable

@Serializable
enum class TargetFeature(val defaultPackage: String? = null) {
    YOUTUBE_SHORTS("com.google.android.youtube"),
    INSTAGRAM_REELS("com.instagram.android"),
    TIKTOK_FOR_YOU("com.zhiliaoapp.musically"),
    REDDIT_FEEDS("com.reddit.frontpage"),
    BROWSER_URL_PATTERN(null),
    NETWORK_DOMAIN(null),
    WHOLE_APP(null),
}

@Serializable
enum class BlockingMethod {
    ACCESSIBILITY_FEATURE,
    ACCESSIBILITY_APP,
    VPN_LOCAL_DNS,
    USAGE_LIMIT,
}

@Serializable
enum class EnforcementBehaviour {
    NAVIGATE_BACK_WITH_BANNER,
    REDIRECT_SAFE_TAB_WITH_BANNER,
    BLOCK_OVERLAY,
    VPN_NXDOMAIN,
}

@Serializable
enum class CompatibilityTier {
    TESTED_PRIMARY,
    BEST_EFFORT_UI,
    NETWORK_DNS,
    SYSTEM_API,
}

@Serializable
enum class ExceptionType {
    WHITELIST_DOMAIN,
    WHITELIST_URL_PATTERN,
    WHITELIST_CHANNEL,
    WHITELIST_KEYWORD,
    WHITELIST_PACKAGE,
}

@Serializable
data class RuleSchedule(
    val alwaysActive: Boolean = true,
    /** ISO day-of-week integers: 1 = Monday .. 7 = Sunday. */
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    /** Minutes since midnight (0..1439). */
    val startMinute: Int = 0,
    /** Minutes since midnight (0..1439). May be less than [startMinute] for overnight windows. */
    val endMinute: Int = 1439,
    val timezoneId: String = "UTC",
)

@Serializable
data class DailyAllowance(
    val enabled: Boolean = false,
    val limitSeconds: Int = 0,
)

@Serializable
data class RuleException(
    val id: String,
    val type: ExceptionType,
    val pattern: String,
)

@Serializable
data class OverridePolicy(
    val allowTemporaryOverride: Boolean = true,
    val durationMinutes: Int = 5,
    val maxOverridesPerDay: Int = 2,
)

@Serializable
data class BlockingRule(
    val id: String,
    val name: String,
    val targetPackage: String? = null,
    val targetFeature: TargetFeature,
    val blockingMethod: BlockingMethod,
    val enforcementBehaviour: EnforcementBehaviour = EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER,
    val isEnabled: Boolean = true,
    val schedule: RuleSchedule = RuleSchedule(),
    val dailyAllowance: DailyAllowance = DailyAllowance(),
    val exceptions: List<RuleException> = emptyList(),
    val overridePolicy: OverridePolicy = OverridePolicy(),
    val customMessage: String = "",
    val priority: Int = 100,
    val domainPatterns: List<String> = emptyList(),
    val urlPatterns: List<String> = emptyList(),
    val subredditPatterns: List<String> = emptyList(),
    val isParentManaged: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class OverrideGrant(
    val ruleId: String,
    val grantedAtEpochMs: Long,
    val expiresAtEpochMs: Long,
    val reason: String = "",
) {
    fun isActiveAt(nowEpochMs: Long): Boolean = nowEpochMs in grantedAtEpochMs until expiresAtEpochMs
}
