package com.blocked.engine.templates

import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.CompatibilityTier
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EnforcementBehaviour
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import java.util.UUID

enum class TemplateCategory {
    SOCIAL_MEDIA,
    WEB,
    APPLICATIONS,
    CUSTOM,
}

data class BlockingTemplate(
    val id: String,
    val category: TemplateCategory,
    val titleKey: String,
    val descriptionKey: String,
    val limitationKey: String,
    val compatibilityTier: CompatibilityTier,
    val targetFeature: TargetFeature,
    val blockingMethod: BlockingMethod,
    val defaultPackage: String? = null,
    val defaultDomains: List<String> = emptyList(),
    val defaultUrlPatterns: List<String> = emptyList(),
    val defaultAllowanceMinutes: Int? = null,
    val defaultEnforcement: EnforcementBehaviour = EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER,
) {
    fun instantiateRule(
        name: String,
        customMessage: String = "",
        idOverride: String = UUID.randomUUID().toString(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): BlockingRule = BlockingRule(
        id = idOverride,
        name = name,
        targetPackage = defaultPackage,
        targetFeature = targetFeature,
        blockingMethod = blockingMethod,
        enforcementBehaviour = defaultEnforcement,
        isEnabled = true,
        schedule = RuleSchedule(alwaysActive = true),
        dailyAllowance = if (defaultAllowanceMinutes != null && defaultAllowanceMinutes > 0) {
            DailyAllowance(enabled = true, limitSeconds = defaultAllowanceMinutes * 60)
        } else {
            DailyAllowance(enabled = false, limitSeconds = 0)
        },
        overridePolicy = OverridePolicy(
            allowTemporaryOverride = true,
            durationMinutes = 5,
            maxOverridesPerDay = 2,
        ),
        customMessage = customMessage,
        priority = if (targetFeature == TargetFeature.YOUTUBE_SHORTS) 200 else 100,
        domainPatterns = defaultDomains,
        urlPatterns = defaultUrlPatterns,
        updatedAtEpochMs = nowEpochMs,
    )
}

object TemplateCatalog {

    val all: List<BlockingTemplate> = listOf(
        // Social Media
        BlockingTemplate(
            id = "tpl_youtube_shorts",
            category = TemplateCategory.SOCIAL_MEDIA,
            titleKey = "tpl_yt_shorts_title",
            descriptionKey = "tpl_yt_shorts_desc",
            limitationKey = "tpl_yt_shorts_limit",
            compatibilityTier = CompatibilityTier.TESTED_PRIMARY,
            targetFeature = TargetFeature.YOUTUBE_SHORTS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            defaultPackage = "com.google.android.youtube",
            defaultEnforcement = EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER,
        ),
        BlockingTemplate(
            id = "tpl_instagram_reels",
            category = TemplateCategory.SOCIAL_MEDIA,
            titleKey = "tpl_ig_reels_title",
            descriptionKey = "tpl_ig_reels_desc",
            limitationKey = "tpl_ig_reels_limit",
            compatibilityTier = CompatibilityTier.BEST_EFFORT_UI,
            targetFeature = TargetFeature.INSTAGRAM_REELS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            defaultPackage = "com.instagram.android",
            defaultEnforcement = EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER,
        ),
        BlockingTemplate(
            id = "tpl_tiktok_fyp",
            category = TemplateCategory.SOCIAL_MEDIA,
            titleKey = "tpl_tiktok_fyp_title",
            descriptionKey = "tpl_tiktok_fyp_desc",
            limitationKey = "tpl_tiktok_fyp_limit",
            compatibilityTier = CompatibilityTier.BEST_EFFORT_UI,
            targetFeature = TargetFeature.TIKTOK_FOR_YOU,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            defaultPackage = "com.zhiliaoapp.musically",
            defaultEnforcement = EnforcementBehaviour.REDIRECT_SAFE_TAB_WITH_BANNER,
        ),
        BlockingTemplate(
            id = "tpl_reddit_feeds",
            category = TemplateCategory.SOCIAL_MEDIA,
            titleKey = "tpl_reddit_title",
            descriptionKey = "tpl_reddit_desc",
            limitationKey = "tpl_reddit_limit",
            compatibilityTier = CompatibilityTier.BEST_EFFORT_UI,
            targetFeature = TargetFeature.REDDIT_FEEDS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            defaultPackage = "com.reddit.frontpage",
            defaultEnforcement = EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER,
        ),

        // Web
        BlockingTemplate(
            id = "tpl_web_domain",
            category = TemplateCategory.WEB,
            titleKey = "tpl_web_domain_title",
            descriptionKey = "tpl_web_domain_desc",
            limitationKey = "tpl_web_domain_limit",
            compatibilityTier = CompatibilityTier.NETWORK_DNS,
            targetFeature = TargetFeature.NETWORK_DOMAIN,
            blockingMethod = BlockingMethod.VPN_LOCAL_DNS,
            defaultEnforcement = EnforcementBehaviour.VPN_NXDOMAIN,
        ),
        BlockingTemplate(
            id = "tpl_web_subdomain",
            category = TemplateCategory.WEB,
            titleKey = "tpl_web_subdomain_title",
            descriptionKey = "tpl_web_subdomain_desc",
            limitationKey = "tpl_web_domain_limit",
            compatibilityTier = CompatibilityTier.NETWORK_DNS,
            targetFeature = TargetFeature.NETWORK_DOMAIN,
            blockingMethod = BlockingMethod.VPN_LOCAL_DNS,
            defaultEnforcement = EnforcementBehaviour.VPN_NXDOMAIN,
        ),
        BlockingTemplate(
            id = "tpl_web_url_pattern",
            category = TemplateCategory.WEB,
            titleKey = "tpl_web_url_title",
            descriptionKey = "tpl_web_url_desc",
            limitationKey = "tpl_web_url_limit",
            compatibilityTier = CompatibilityTier.BEST_EFFORT_UI,
            targetFeature = TargetFeature.BROWSER_URL_PATTERN,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            defaultUrlPatterns = listOf("youtube.com/shorts/*"),
            defaultEnforcement = EnforcementBehaviour.NAVIGATE_BACK_WITH_BANNER,
        ),
        BlockingTemplate(
            id = "tpl_web_category",
            category = TemplateCategory.WEB,
            titleKey = "tpl_web_category_title",
            descriptionKey = "tpl_web_category_desc",
            limitationKey = "tpl_web_category_limit",
            compatibilityTier = CompatibilityTier.NETWORK_DNS,
            targetFeature = TargetFeature.NETWORK_DOMAIN,
            blockingMethod = BlockingMethod.VPN_LOCAL_DNS,
            defaultDomains = listOf("bet365.com", "draftkings.com", "fanduel.com"),
            defaultEnforcement = EnforcementBehaviour.VPN_NXDOMAIN,
        ),

        // Applications
        BlockingTemplate(
            id = "tpl_app_whole",
            category = TemplateCategory.APPLICATIONS,
            titleKey = "tpl_app_whole_title",
            descriptionKey = "tpl_app_whole_desc",
            limitationKey = "tpl_app_system_limit",
            compatibilityTier = CompatibilityTier.SYSTEM_API,
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
            defaultEnforcement = EnforcementBehaviour.BLOCK_OVERLAY,
        ),
        BlockingTemplate(
            id = "tpl_app_daily_limit",
            category = TemplateCategory.APPLICATIONS,
            titleKey = "tpl_app_daily_title",
            descriptionKey = "tpl_app_daily_desc",
            limitationKey = "tpl_app_usage_limit",
            compatibilityTier = CompatibilityTier.SYSTEM_API,
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.USAGE_LIMIT,
            defaultAllowanceMinutes = 30,
            defaultEnforcement = EnforcementBehaviour.BLOCK_OVERLAY,
        ),
        BlockingTemplate(
            id = "tpl_app_scheduled",
            category = TemplateCategory.APPLICATIONS,
            titleKey = "tpl_app_schedule_title",
            descriptionKey = "tpl_app_schedule_desc",
            limitationKey = "tpl_app_system_limit",
            compatibilityTier = CompatibilityTier.SYSTEM_API,
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
            defaultEnforcement = EnforcementBehaviour.BLOCK_OVERLAY,
        ),
        BlockingTemplate(
            id = "tpl_focus_session",
            category = TemplateCategory.APPLICATIONS,
            titleKey = "tpl_focus_title",
            descriptionKey = "tpl_focus_desc",
            limitationKey = "tpl_app_system_limit",
            compatibilityTier = CompatibilityTier.SYSTEM_API,
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
            defaultEnforcement = EnforcementBehaviour.BLOCK_OVERLAY,
        ),

        // Custom
        BlockingTemplate(
            id = "tpl_custom_rule",
            category = TemplateCategory.CUSTOM,
            titleKey = "tpl_custom_title",
            descriptionKey = "tpl_custom_desc",
            limitationKey = "tpl_custom_limit",
            compatibilityTier = CompatibilityTier.SYSTEM_API,
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
            defaultEnforcement = EnforcementBehaviour.BLOCK_OVERLAY,
        ),
    )

    fun byId(id: String): BlockingTemplate? = all.firstOrNull { it.id == id }
    fun byCategory(category: TemplateCategory): List<BlockingTemplate> = all.filter { it.category == category }
}
