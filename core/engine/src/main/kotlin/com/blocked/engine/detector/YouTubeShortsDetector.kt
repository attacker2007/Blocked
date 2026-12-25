package com.blocked.engine.detector

import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionMatch
import com.blocked.engine.model.DetectionResult
import com.blocked.engine.model.DetectionSource
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiNodeSnapshot
import com.blocked.engine.model.UiTreeSnapshot

/**
 * Flagship YouTube Shorts detector.
 *
 * Design principles:
 * 1. Negative guards run FIRST so regular videos, full-screen playback, search,
 *    subscriptions, and background audio/PiP are never falsely blocked.
 * 2. Primary matching checks known YouTube Shorts container/player view IDs
 *    (excluding Home/Subscriptions Shorts preview shelves).
 * 3. Structural fallback handles YouTube UI updates and A/B tests without
 *    relying on brittle screen coordinates.
 */
class YouTubeShortsDetector : FeatureDetector {

    override val feature: TargetFeature = TargetFeature.YOUTUBE_SHORTS
    override val supportedPackages: Set<String> = setOf(YOUTUBE_PACKAGE)

    override fun detect(snapshot: UiTreeSnapshot, rule: BlockingRule): DetectionResult {
        if (snapshot.packageName != YOUTUBE_PACKAGE) return DetectionResult.NotMatched
        if (snapshot.isPictureInPicture) return DetectionResult.NotMatched

        val nodes = snapshot.visibleNodes
        if (nodes.isEmpty()) return DetectionResult.NotMatched

        // Negative Guard 1: User is typing/actively searching in YouTube.
        val isSearchFocused = nodes.any { node ->
            node.isEditable && (
                node.shortViewId in SEARCH_VIEW_IDS ||
                    node.contentDescription?.contains("search", ignoreCase = true) == true
                )
        }
        val hasReelPlayer = nodes.any { it.shortViewId in PRIMARY_SHORTS_PLAYER_IDS }
        if (isSearchFocused && !hasReelPlayer) {
            return DetectionResult.NotMatched
        }

        // Negative Guard 2: Regular video player (including full-screen watch player) without a reel container.
        val hasRegularPlayer = nodes.any { it.shortViewId in REGULAR_PLAYER_IDS }
        val hasReelContainer = nodes.any { it.shortViewId in PRIMARY_SHORTS_CONTAINER_IDS }
        if (hasRegularPlayer && !hasReelContainer && !hasReelPlayer) {
            return DetectionResult.NotMatched
        }

        // Negative Guard 3: Respect channel/keyword whitelists inside the Shorts overlay if configured.
        val whitelistPatterns = rule.exceptions
            .filter {
                it.type == ExceptionType.WHITELIST_CHANNEL ||
                    it.type == ExceptionType.WHITELIST_KEYWORD
            }
            .map { it.pattern.trim().lowercase() }
            .filter { it.isNotEmpty() }

        val safeTabNodeId = findSafeTabNodeId(nodes)

        // Primary Detection: Known Shorts player / reel viewer view IDs.
        // Note: Preview shelves (`shorts_shelf`, `reel_shelf`) on Home/Subscriptions are intentionally excluded.
        val primaryMatches = nodes.filter { node ->
            val shortId = node.shortViewId ?: return@filter false
            shortId in PRIMARY_SHORTS_PLAYER_IDS || shortId in PRIMARY_SHORTS_CONTAINER_IDS
        }

        if (primaryMatches.isNotEmpty()) {
            // Confirm we are not simply looking at a Home feed shelf preview alongside the Shorts shelf ID.
            val onlyShelfPreview = primaryMatches.all { it.shortViewId in SHELF_PREVIEW_IDS }
            if (!onlyShelfPreview) {
                if (isWhitelisted(nodes, whitelistPatterns)) {
                    return DetectionResult.NotMatched
                }
                val matchedId = primaryMatches.first().shortViewId.orEmpty()
                return DetectionResult.Matched(
                    DetectionMatch(
                        feature = TargetFeature.YOUTUBE_SHORTS,
                        confidence = 0.96f,
                        source = DetectionSource.VIEW_ID_PRIMARY,
                        detail = "Matched Shorts view ID: $matchedId",
                        matchedValue = matchedId,
                        safeTabNodeId = safeTabNodeId,
                        matchedPackage = YOUTUBE_PACKAGE,
                    ),
                )
            }
        }

        // Structural Fallback (for obfuscated / updated YouTube builds without relying on coordinates):
        // Require BOTH:
        //  (a) Selected "Shorts" navigation tab OR explicit "Shorts" player marker, AND
        //  (b) Vertical swipe feed container (ViewPager/ViewPager2/RecyclerView), AND
        //  (c) Characteristic Shorts overlay action stack (>= 2 actions among Like/Dislike/Comment/Share/Remix).
        val hasSelectedShortsTab = nodes.any { node ->
            node.isSelected && node.matchesAnyLabel(SHORTS_LABELS)
        }
        val hasShortsTitleMarker = nodes.any { node ->
            !node.isClickable && node.text?.trim()?.lowercase() in SHORTS_LABELS
        }
        val hasVerticalFeedPager = nodes.any { node ->
            node.isScrollable && node.className?.let { cls ->
                cls.contains("ViewPager", ignoreCase = true) ||
                    cls.contains("RecyclerView", ignoreCase = true)
            } == true
        }
        val actionHits = countDistinctShortsActions(nodes)
        val hasSubscriptionsOrHomeFeedOnly = nodes.any { node ->
            node.isSelected && node.matchesAnyLabel(SAFE_TAB_LABELS)
        }

        if (!hasSubscriptionsOrHomeFeedOnly &&
            !hasRegularPlayer &&
            (hasSelectedShortsTab || hasShortsTitleMarker) &&
            hasVerticalFeedPager &&
            actionHits >= 2
        ) {
            if (isWhitelisted(nodes, whitelistPatterns)) {
                return DetectionResult.NotMatched
            }
            return DetectionResult.Matched(
                DetectionMatch(
                    feature = TargetFeature.YOUTUBE_SHORTS,
                    confidence = if (hasSelectedShortsTab) 0.88f else 0.78f,
                    source = DetectionSource.STRUCTURAL_FALLBACK,
                    detail = "Matched Shorts structural fallback (tab=$hasSelectedShortsTab, actions=$actionHits)",
                    safeTabNodeId = safeTabNodeId,
                    matchedPackage = YOUTUBE_PACKAGE,
                ),
            )
        }

        return DetectionResult.NotMatched
    }

    private fun findSafeTabNodeId(nodes: List<UiNodeSnapshot>): String? {
        return nodes.firstOrNull { node ->
            node.isClickable &&
                !node.isSelected &&
                node.matchesAnyLabel(SAFE_TAB_LABELS)
        }?.nodeId
    }

    private fun countDistinctShortsActions(nodes: List<UiNodeSnapshot>): Int {
        val hits = mutableSetOf<String>()
        for (node in nodes) {
            val desc = node.contentDescription?.lowercase().orEmpty()
            val text = node.text?.lowercase().orEmpty()
            val combined = "$desc $text"
            for (keyword in SHORTS_ACTION_KEYWORDS) {
                if (combined.contains(keyword)) {
                    hits.add(keyword)
                }
            }
        }
        return hits.size
    }

    private fun isWhitelisted(nodes: List<UiNodeSnapshot>, patterns: List<String>): Boolean {
        if (patterns.isEmpty()) return false
        return nodes.any { node ->
            val combined = buildString {
                node.text?.let { append(it.lowercase()).append(' ') }
                node.contentDescription?.let { append(it.lowercase()) }
            }
            patterns.any { pattern -> combined.contains(pattern) }
        }
    }

    private fun UiNodeSnapshot.matchesAnyLabel(labels: Set<String>): Boolean {
        val t = text?.trim()?.lowercase()
        val d = contentDescription?.trim()?.lowercase()
        return (t != null && t in labels) || (d != null && d in labels)
    }

    companion object {
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"

        val PRIMARY_SHORTS_PLAYER_IDS = setOf(
            "reel_watch_player",
            "reel_player_page_container",
            "reel_player_overlay_container",
            "shorts_player_view",
            "reel_progress_bar",
            "reel_dyn_remix",
            "reel_pivot_button",
            "reel_player_header",
            "shorts_video_player",
        )

        val PRIMARY_SHORTS_CONTAINER_IDS = setOf(
            "reel_recycler",
            "reel_watch_fragment_root",
            "shorts_container",
        )

        val SHELF_PREVIEW_IDS = setOf(
            "reel_shelf",
            "shorts_shelf",
            "shorts_shelf_container",
        )

        val REGULAR_PLAYER_IDS = setOf(
            "watch_player",
            "player_view",
            "next_gen_watch_layout",
            "watch_while_time_bar_view",
            "player_control_play_pause_replay_button",
            "fullscreen_button",
            "watch_panel",
        )

        val SEARCH_VIEW_IDS = setOf(
            "search_edit_text",
            "search_src_text",
        )

        private val SHORTS_LABELS = setOf(
            "shorts",
            "شورتس",
            "فيديوهات shorts",
        )

        private val SAFE_TAB_LABELS = setOf(
            "home",
            "subscriptions",
            "الرئيسية",
            "الاشتراكات",
        )

        private val SHORTS_ACTION_KEYWORDS = setOf(
            "like",
            "dislike",
            "comment",
            "share",
            "remix",
            "sound",
            "أعجبني",
            "تعليق",
            "مشاركة",
        )
    }
}
