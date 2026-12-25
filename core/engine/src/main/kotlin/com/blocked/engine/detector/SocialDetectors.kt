package com.blocked.engine.detector

import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionMatch
import com.blocked.engine.model.DetectionResult
import com.blocked.engine.model.DetectionSource
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiTreeSnapshot

class InstagramReelsDetector : FeatureDetector {

    override val feature: TargetFeature = TargetFeature.INSTAGRAM_REELS
    override val supportedPackages: Set<String> = setOf(INSTAGRAM_PACKAGE)

    override fun detect(snapshot: UiTreeSnapshot, rule: BlockingRule): DetectionResult {
        if (snapshot.packageName != INSTAGRAM_PACKAGE) return DetectionResult.NotMatched
        val nodes = snapshot.visibleNodes

        // Never interfere with Direct Messages, Search, or Profile.
        val isInDirectMessages = nodes.any { it.shortViewId in DM_VIEW_IDS }
        if (isInDirectMessages) return DetectionResult.NotMatched

        val safeTabNodeId = nodes.firstOrNull { node ->
            node.isClickable && !node.isSelected &&
                (node.contentDescription?.lowercase() in SAFE_TABS || node.text?.lowercase() in SAFE_TABS)
        }?.nodeId

        val primaryMatch = nodes.firstOrNull { it.shortViewId in REELS_VIEW_IDS }
        if (primaryMatch != null) {
            return DetectionResult.Matched(
                DetectionMatch(
                    feature = TargetFeature.INSTAGRAM_REELS,
                    confidence = 0.92f,
                    source = DetectionSource.VIEW_ID_PRIMARY,
                    detail = "Matched Instagram Reels view ID: ${primaryMatch.shortViewId}",
                    matchedValue = primaryMatch.shortViewId,
                    safeTabNodeId = safeTabNodeId,
                    matchedPackage = INSTAGRAM_PACKAGE,
                ),
            )
        }

        val hasSelectedReelsTab = nodes.any { node ->
            node.isSelected && (
                node.contentDescription?.trim()?.lowercase() in REELS_LABELS ||
                    node.text?.trim()?.lowercase() in REELS_LABELS
                )
        }
        val hasVerticalPager = nodes.any { node ->
            node.isScrollable && node.className?.contains("ViewPager", ignoreCase = true) == true
        }
        if (hasSelectedReelsTab && hasVerticalPager) {
            return DetectionResult.Matched(
                DetectionMatch(
                    feature = TargetFeature.INSTAGRAM_REELS,
                    confidence = 0.80f,
                    source = DetectionSource.STRUCTURAL_FALLBACK,
                    detail = "Matched Instagram Reels selected tab with vertical pager",
                    safeTabNodeId = safeTabNodeId,
                    matchedPackage = INSTAGRAM_PACKAGE,
                ),
            )
        }

        return DetectionResult.NotMatched
    }

    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"

        val REELS_VIEW_IDS = setOf(
            "clips_viewer_view_pager",
            "clips_video_container",
            "clips_media_info_component",
            "reel_viewer_container",
        )

        val DM_VIEW_IDS = setOf(
            "direct_inbox",
            "message_list",
            "row_thread_composer_edittext",
            "direct_thread_header_container",
        )

        private val REELS_LABELS = setOf("reels", "ريلز")
        private val SAFE_TABS = setOf("home", "profile", "search and explore", "الرئيسية", "الملف الشخصي")
    }
}

class TikTokForYouDetector : FeatureDetector {

    override val feature: TargetFeature = TargetFeature.TIKTOK_FOR_YOU
    override val supportedPackages: Set<String> = TIKTOK_PACKAGES

    override fun detect(snapshot: UiTreeSnapshot, rule: BlockingRule): DetectionResult {
        if (snapshot.packageName !in TIKTOK_PACKAGES) return DetectionResult.NotMatched
        val nodes = snapshot.visibleNodes

        val hasSafeTabSelected = nodes.any { node ->
            node.isSelected && (
                node.text?.trim()?.lowercase() in SAFE_TABS ||
                    node.contentDescription?.trim()?.lowercase() in SAFE_TABS
                )
        }
        if (hasSafeTabSelected) return DetectionResult.NotMatched

        val hasForYouSelected = nodes.any { node ->
            node.isSelected && (
                node.text?.trim()?.lowercase() in FOR_YOU_LABELS ||
                    node.contentDescription?.trim()?.lowercase() in FOR_YOU_LABELS
                )
        }
        val hasVerticalFeed = nodes.any { node ->
            node.isScrollable && node.className?.let {
                it.contains("ViewPager", ignoreCase = true) || it.contains("RecyclerView", ignoreCase = true)
            } == true
        }
        val safeTabNodeId = nodes.firstOrNull { node ->
            node.isClickable && !node.isSelected &&
                (node.text?.trim()?.lowercase() in SAFE_TABS || node.contentDescription?.trim()?.lowercase() in SAFE_TABS)
        }?.nodeId

        if (hasForYouSelected && hasVerticalFeed) {
            return DetectionResult.Matched(
                DetectionMatch(
                    feature = TargetFeature.TIKTOK_FOR_YOU,
                    confidence = 0.82f,
                    source = DetectionSource.STRUCTURAL_FALLBACK,
                    detail = "Matched TikTok For You selected tab with vertical feed",
                    safeTabNodeId = safeTabNodeId,
                    matchedPackage = snapshot.packageName,
                ),
            )
        }

        return DetectionResult.NotMatched
    }

    companion object {
        val TIKTOK_PACKAGES = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
        )
        private val FOR_YOU_LABELS = setOf("for you", "لك")
        private val SAFE_TABS = setOf("inbox", "profile", "friends", "following", "صندوق الوارد", "الملف الشخصي")
    }
}

class RedditFeedDetector : FeatureDetector {

    override val feature: TargetFeature = TargetFeature.REDDIT_FEEDS
    override val supportedPackages: Set<String> = setOf(REDDIT_PACKAGE)

    override fun detect(snapshot: UiTreeSnapshot, rule: BlockingRule): DetectionResult {
        if (snapshot.packageName != REDDIT_PACKAGE) return DetectionResult.NotMatched
        val nodes = snapshot.visibleNodes

        val blockedSubreddits = rule.subredditPatterns
            .map { normalizeSubreddit(it) }
            .filter { it.isNotEmpty() }

        if (blockedSubreddits.isNotEmpty()) {
            val matchedSub = nodes.firstNotNullOfOrNull { node ->
                val text = node.text?.trim()?.lowercase() ?: return@firstNotNullOfOrNull null
                if (!text.startsWith("r/")) return@firstNotNullOfOrNull null
                val candidate = normalizeSubreddit(text)
                blockedSubreddits.firstOrNull { it == candidate }
            }
            if (matchedSub != null) {
                return DetectionResult.Matched(
                    DetectionMatch(
                        feature = TargetFeature.REDDIT_FEEDS,
                        confidence = 0.88f,
                        source = DetectionSource.STRUCTURAL_FALLBACK,
                        detail = "Matched restricted subreddit: r/$matchedSub",
                        matchedValue = "r/$matchedSub",
                        matchedPackage = REDDIT_PACKAGE,
                    ),
                )
            }
        }

        val videoFeedNode = nodes.firstOrNull { it.shortViewId in VIDEO_FEED_VIEW_IDS }
        if (videoFeedNode != null) {
            return DetectionResult.Matched(
                DetectionMatch(
                    feature = TargetFeature.REDDIT_FEEDS,
                    confidence = 0.86f,
                    source = DetectionSource.VIEW_ID_PRIMARY,
                    detail = "Matched Reddit vertical video feed: ${videoFeedNode.shortViewId}",
                    matchedValue = videoFeedNode.shortViewId,
                    matchedPackage = REDDIT_PACKAGE,
                ),
            )
        }

        return DetectionResult.NotMatched
    }

    private fun normalizeSubreddit(raw: String): String =
        raw.trim().lowercase().removePrefix("r/").trimEnd('/')

    companion object {
        const val REDDIT_PACKAGE = "com.reddit.frontpage"
        val VIDEO_FEED_VIEW_IDS = setOf(
            "video_player_pager",
            "watch_feed",
            "theatre_video_pager",
        )
    }
}
