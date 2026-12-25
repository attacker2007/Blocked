package com.blocked.engine.model

/**
 * Lightweight, privacy-preserving snapshot of an accessibility UI node.
 * Password fields and sensitive text payloads are intentionally excluded
 * before construction in the Android service layer.
 */
data class UiNodeSnapshot(
    val nodeId: String,
    val viewIdResourceName: String? = null,
    val className: String? = null,
    val text: String? = null,
    val contentDescription: String? = null,
    val isVisibleToUser: Boolean = true,
    val isSelected: Boolean = false,
    val isClickable: Boolean = false,
    val isScrollable: Boolean = false,
    val isEditable: Boolean = false,
    val isPassword: Boolean = false,
    val isFullScreen: Boolean = false,
    val depth: Int = 0,
    val parentId: String? = null,
) {
    /** Normalized short resource ID without the `package:id/` prefix. */
    val shortViewId: String?
        get() = viewIdResourceName?.substringAfter(":id/", missingDelimiterValue = viewIdResourceName)
}

data class UiTreeSnapshot(
    val packageName: String,
    val windowTitle: String? = null,
    val timestampEpochMs: Long,
    val nodes: List<UiNodeSnapshot>,
    val isPictureInPicture: Boolean = false,
    val isScreenInteractive: Boolean = true,
) {
    val visibleNodes: List<UiNodeSnapshot>
        get() = nodes.filter { it.isVisibleToUser && !it.isPassword }
}

enum class DetectionSource {
    VIEW_ID_PRIMARY,
    STRUCTURAL_FALLBACK,
    URL_BAR,
    PACKAGE_MATCH,
}

data class DetectionMatch(
    val feature: TargetFeature,
    val confidence: Float,
    val source: DetectionSource,
    val detail: String = "",
    val matchedValue: String? = null,
    /** Optional safe tab node ID (e.g. YouTube Home or Subscriptions tab) for non-disruptive redirect. */
    val safeTabNodeId: String? = null,
    val matchedPackage: String? = null,
)

sealed interface DetectionResult {
    data object NotMatched : DetectionResult
    data class Matched(val match: DetectionMatch) : DetectionResult
}

data class EvaluationContext(
    val nowEpochMs: Long,
    val localDayOfWeek: Int, // 1 = Monday .. 7 = Sunday
    val localMinuteOfDay: Int, // 0..1439
    val usedSecondsByRuleId: Map<String, Int> = emptyMap(),
    val overridesUsedTodayByRuleId: Map<String, Int> = emptyMap(),
    val activeOverrides: List<OverrideGrant> = emptyList(),
)

sealed interface BlockDecision {
    data object Allow : BlockDecision

    data class AllowAndTrackUsage(
        val rule: BlockingRule,
        val match: DetectionMatch,
        val usedSeconds: Int,
        val remainingSeconds: Int,
    ) : BlockDecision

    data class AllowTemporarily(
        val rule: BlockingRule,
        val overrideGrant: OverrideGrant,
        val match: DetectionMatch,
    ) : BlockDecision

    data class Block(
        val rule: BlockingRule,
        val match: DetectionMatch,
        val enforcement: EnforcementBehaviour,
        val customMessage: String,
        val canTemporaryOverride: Boolean,
        val remainingOverridesToday: Int,
        val reason: String,
    ) : BlockDecision
}
