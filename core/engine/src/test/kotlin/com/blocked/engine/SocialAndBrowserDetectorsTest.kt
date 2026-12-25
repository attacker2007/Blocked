package com.blocked.engine

import com.blocked.engine.detector.BrowserUrlDetector
import com.blocked.engine.detector.InstagramReelsDetector
import com.blocked.engine.detector.RedditFeedDetector
import com.blocked.engine.detector.TikTokForYouDetector
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DetectionResult
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiNodeSnapshot
import com.blocked.engine.model.UiTreeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialAndBrowserDetectorsTest {

    @Test
    fun instagramReelsBlockedButDirectMessagesPreserved() {
        val detector = InstagramReelsDetector()
        val rule = BlockingRule(
            id = "ig",
            name = "Instagram Reels",
            targetPackage = InstagramReelsDetector.INSTAGRAM_PACKAGE,
            targetFeature = TargetFeature.INSTAGRAM_REELS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
        )

        val reels = UiTreeSnapshot(
            packageName = InstagramReelsDetector.INSTAGRAM_PACKAGE,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("c", viewIdResourceName = "com.instagram.android:id/clips_viewer_view_pager"),
                UiNodeSnapshot("home", contentDescription = "Home", isClickable = true),
            ),
        )
        assertTrue(detector.detect(reels, rule) is DetectionResult.Matched)

        val dm = UiTreeSnapshot(
            packageName = InstagramReelsDetector.INSTAGRAM_PACKAGE,
            timestampEpochMs = 2L,
            nodes = listOf(
                UiNodeSnapshot("dm", viewIdResourceName = "com.instagram.android:id/direct_inbox"),
                UiNodeSnapshot("msgs", viewIdResourceName = "com.instagram.android:id/message_list"),
            ),
        )
        assertEquals(DetectionResult.NotMatched, detector.detect(dm, rule))
    }

    @Test
    fun tiktokForYouBlockedWhileInboxAllowed() {
        val detector = TikTokForYouDetector()
        val pkg = "com.zhiliaoapp.musically"
        val rule = BlockingRule(
            id = "tt",
            name = "TikTok For You",
            targetPackage = pkg,
            targetFeature = TargetFeature.TIKTOK_FOR_YOU,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
        )

        val fyp = UiTreeSnapshot(
            packageName = pkg,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("fy", text = "For You", isSelected = true, isClickable = true),
                UiNodeSnapshot("inbox", text = "Inbox", isSelected = false, isClickable = true),
                UiNodeSnapshot("vp", className = "androidx.viewpager.widget.ViewPager", isScrollable = true),
            ),
        )
        assertTrue(detector.detect(fyp, rule) is DetectionResult.Matched)

        val inbox = UiTreeSnapshot(
            packageName = pkg,
            timestampEpochMs = 2L,
            nodes = listOf(
                UiNodeSnapshot("fy", text = "For You", isSelected = false, isClickable = true),
                UiNodeSnapshot("inbox", text = "Inbox", isSelected = true, isClickable = true),
            ),
        )
        assertEquals(DetectionResult.NotMatched, detector.detect(inbox, rule))
    }

    @Test
    fun redditSubredditAndVideoFeedDetected() {
        val detector = RedditFeedDetector()
        val rule = BlockingRule(
            id = "rd",
            name = "Reddit Distractions",
            targetPackage = RedditFeedDetector.REDDIT_PACKAGE,
            targetFeature = TargetFeature.REDDIT_FEEDS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            subredditPatterns = listOf("r/memes", "funny"),
        )

        val blockedSub = UiTreeSnapshot(
            RedditFeedDetector.REDDIT_PACKAGE,
            timestampEpochMs = 1L,
            nodes = listOf(UiNodeSnapshot("hdr", text = "r/memes")),
        )
        assertTrue(detector.detect(blockedSub, rule) is DetectionResult.Matched)

        val allowedSub = UiTreeSnapshot(
            RedditFeedDetector.REDDIT_PACKAGE,
            timestampEpochMs = 2L,
            nodes = listOf(UiNodeSnapshot("hdr", text = "r/kotlin")),
        )
        assertEquals(DetectionResult.NotMatched, detector.detect(allowedSub, rule))
    }

    @Test
    fun browserUrlBlocksYouTubeShortsButAllowsWatchVideosAndWhitelist() {
        val detector = BrowserUrlDetector()
        val rule = BlockingRule(
            id = "url",
            name = "Block Web Shorts",
            targetFeature = TargetFeature.BROWSER_URL_PATTERN,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            urlPatterns = listOf("youtube.com/shorts/*"),
            exceptions = listOf(
                RuleException("e1", ExceptionType.WHITELIST_URL_PATTERN, "youtube.com/shorts/allowed-edu"),
            ),
        )

        val shortsUrl = UiTreeSnapshot(
            "com.android.chrome",
            timestampEpochMs = 1L,
            nodes = listOf(UiNodeSnapshot("bar", viewIdResourceName = "com.android.chrome:id/url_bar", text = "https://m.youtube.com/shorts/abc123")),
        )
        assertTrue(detector.detect(shortsUrl, rule) is DetectionResult.Matched)

        val watchUrl = UiTreeSnapshot(
            "com.android.chrome",
            timestampEpochMs = 2L,
            nodes = listOf(UiNodeSnapshot("bar", viewIdResourceName = "com.android.chrome:id/url_bar", text = "https://www.youtube.com/watch?v=lecture123")),
        )
        assertEquals(DetectionResult.NotMatched, detector.detect(watchUrl, rule))

        val whitelistedUrl = UiTreeSnapshot(
            "com.android.chrome",
            timestampEpochMs = 3L,
            nodes = listOf(UiNodeSnapshot("bar", viewIdResourceName = "com.android.chrome:id/url_bar", text = "https://youtube.com/shorts/allowed-edu")),
        )
        assertEquals(DetectionResult.NotMatched, detector.detect(whitelistedUrl, rule))
    }
}
