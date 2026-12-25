package com.blocked.engine

import com.blocked.engine.detector.YouTubeShortsDetector
import com.blocked.engine.evaluator.BlockingEngine
import com.blocked.engine.model.BlockDecision
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.DetectionSource
import com.blocked.engine.model.EvaluationContext
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.OverrideGrant
import com.blocked.engine.model.OverridePolicy
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiNodeSnapshot
import com.blocked.engine.model.UiTreeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeShortsDetectorTest {

    private val engine = BlockingEngine()
    private val ytPkg = YouTubeShortsDetector.YOUTUBE_PACKAGE

    private fun shortsRule(
        allowanceSeconds: Int = 0,
        exceptions: List<RuleException> = emptyList(),
        allowOverride: Boolean = true,
        maxOverrides: Int = 2,
    ) = BlockingRule(
        id = "rule-yt-shorts",
        name = "Block YouTube Shorts",
        targetPackage = ytPkg,
        targetFeature = TargetFeature.YOUTUBE_SHORTS,
        blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
        dailyAllowance = DailyAllowance(enabled = allowanceSeconds > 0, limitSeconds = allowanceSeconds),
        exceptions = exceptions,
        overridePolicy = OverridePolicy(allowOverride, durationMinutes = 5, maxOverridesPerDay = maxOverrides),
        customMessage = "Stay focused on full videos.",
        priority = 200,
    )

    private fun baseContext(
        nowMs: Long = 1_000_000L,
        usedSeconds: Map<String, Int> = emptyMap(),
        overridesUsed: Map<String, Int> = emptyMap(),
        activeOverrides: List<OverrideGrant> = emptyList(),
    ) = EvaluationContext(
        nowEpochMs = nowMs,
        localDayOfWeek = 1,
        localMinuteOfDay = 600,
        usedSecondsByRuleId = usedSeconds,
        overridesUsedTodayByRuleId = overridesUsed,
        activeOverrides = activeOverrides,
    )

    private fun bottomNavNodes(selectedTab: String): List<UiNodeSnapshot> = listOf(
        UiNodeSnapshot(
            nodeId = "nav-home",
            text = "Home",
            contentDescription = "Home",
            isSelected = selectedTab == "Home",
            isClickable = true,
        ),
        UiNodeSnapshot(
            nodeId = "nav-shorts",
            text = "Shorts",
            contentDescription = "Shorts",
            isSelected = selectedTab == "Shorts",
            isClickable = true,
        ),
        UiNodeSnapshot(
            nodeId = "nav-subs",
            text = "Subscriptions",
            contentDescription = "Subscriptions",
            isSelected = selectedTab == "Subscriptions",
            isClickable = true,
        ),
    )

    @Test
    fun homeScreenWithoutShortsPlayerIsAllowed() {
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = bottomNavNodes("Home") + listOf(
                UiNodeSnapshot("feed", viewIdResourceName = "$ytPkg:id/results", className = "androidx.recyclerview.widget.RecyclerView", isScrollable = true),
                // Preview shelf on Home must NOT trigger Shorts player block
                UiNodeSnapshot("shelf", viewIdResourceName = "$ytPkg:id/shorts_shelf", text = "Shorts"),
            ),
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), snapshot, baseContext()))
    }

    @Test
    fun regularVideoPlaybackIsAllowed() {
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("watch", viewIdResourceName = "$ytPkg:id/watch_player"),
                UiNodeSnapshot("panel", viewIdResourceName = "$ytPkg:id/watch_panel", text = "MIT OpenCourseWare — Linear Algebra"),
                UiNodeSnapshot("bar", viewIdResourceName = "$ytPkg:id/watch_while_time_bar_view"),
            ),
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), snapshot, baseContext()))
    }

    @Test
    fun fullscreenRegularVideoIsAllowed() {
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("player", viewIdResourceName = "$ytPkg:id/player_view", isFullScreen = true),
                UiNodeSnapshot("fs", viewIdResourceName = "$ytPkg:id/fullscreen_button", contentDescription = "Exit full screen"),
                UiNodeSnapshot("play", viewIdResourceName = "$ytPkg:id/player_control_play_pause_replay_button"),
            ),
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), snapshot, baseContext()))
    }

    @Test
    fun searchScreenIsAllowed() {
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("search", viewIdResourceName = "$ytPkg:id/search_edit_text", text = "shorts documentary", isEditable = true),
                UiNodeSnapshot("results", viewIdResourceName = "$ytPkg:id/results", isScrollable = true),
            ),
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), snapshot, baseContext()))
    }

    @Test
    fun subscriptionsTabIsAllowed() {
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = bottomNavNodes("Subscriptions") + listOf(
                UiNodeSnapshot("subs-list", viewIdResourceName = "$ytPkg:id/section_list", className = "androidx.recyclerview.widget.RecyclerView", isScrollable = true),
                UiNodeSnapshot("reel-shelf", viewIdResourceName = "$ytPkg:id/reel_shelf"),
            ),
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), snapshot, baseContext()))
    }

    @Test
    fun backgroundAudioAndPictureInPictureAreAllowed() {
        val otherAppSnapshot = UiTreeSnapshot(
            packageName = "com.example.notes",
            timestampEpochMs = 1L,
            nodes = listOf(UiNodeSnapshot("note", text = "Taking notes while listening")),
        )
        val pipSnapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 2L,
            nodes = listOf(UiNodeSnapshot("pip", viewIdResourceName = "$ytPkg:id/reel_watch_player")),
            isPictureInPicture = true,
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), otherAppSnapshot, baseContext()))
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(shortsRule()), pipSnapshot, baseContext()))
    }

    @Test
    fun shortsFeedPrimaryViewIdsAreBlockedWithSafeTab() {
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = bottomNavNodes("Shorts") + listOf(
                UiNodeSnapshot("reel-recycler", viewIdResourceName = "$ytPkg:id/reel_recycler", isScrollable = true),
                UiNodeSnapshot("reel-player", viewIdResourceName = "$ytPkg:id/reel_watch_player"),
            ),
        )
        val decision = engine.evaluate(listOf(shortsRule()), snapshot, baseContext())
        assertTrue(decision is BlockDecision.Block)
        val block = decision as BlockDecision.Block
        assertEquals(TargetFeature.YOUTUBE_SHORTS, block.match.feature)
        assertEquals(DetectionSource.VIEW_ID_PRIMARY, block.match.source)
        assertEquals("nav-home", block.match.safeTabNodeId)
        assertTrue(block.canTemporaryOverride)
        assertEquals(2, block.remainingOverridesToday)
    }

    @Test
    fun shortsFeedStructuralFallbackHandlesObfuscatedViewIds() {
        // Simulates a YouTube update where reel_recycler / reel_watch_player are renamed/obfuscated.
        val snapshot = UiTreeSnapshot(
            packageName = ytPkg,
            timestampEpochMs = 1L,
            nodes = bottomNavNodes("Shorts") + listOf(
                UiNodeSnapshot("pager", viewIdResourceName = "$ytPkg:id/obf_a1b2", className = "androidx.viewpager2.widget.ViewPager2", isScrollable = true),
                UiNodeSnapshot("like", contentDescription = "Like this video"),
                UiNodeSnapshot("comment", contentDescription = "Comment"),
                UiNodeSnapshot("remix", contentDescription = "Remix"),
            ),
        )
        val decision = engine.evaluate(listOf(shortsRule()), snapshot, baseContext())
        assertTrue(decision is BlockDecision.Block)
        assertEquals(DetectionSource.STRUCTURAL_FALLBACK, (decision as BlockDecision.Block).match.source)
    }

    @Test
    fun navigationTransitionsOnlyBlockWhenShortsIsActive() {
        val rules = listOf(shortsRule())
        val home = UiTreeSnapshot(ytPkg, timestampEpochMs = 1, nodes = bottomNavNodes("Home"))
        val shorts = UiTreeSnapshot(
            ytPkg,
            timestampEpochMs = 2,
            nodes = bottomNavNodes("Shorts") + listOf(
                UiNodeSnapshot("rp", viewIdResourceName = "$ytPkg:id/reel_player_page_container"),
            ),
        )
        val regularVideo = UiTreeSnapshot(
            ytPkg,
            timestampEpochMs = 3,
            nodes = listOf(UiNodeSnapshot("wp", viewIdResourceName = "$ytPkg:id/watch_player")),
        )

        assertEquals(BlockDecision.Allow, engine.evaluate(rules, home, baseContext()))
        assertTrue(engine.evaluate(rules, shorts, baseContext()) is BlockDecision.Block)
        assertEquals(BlockDecision.Allow, engine.evaluate(rules, regularVideo, baseContext()))
    }

    @Test
    fun shortsDailyAllowanceTracksUsageThenBlocksWhenExhausted() {
        val rule = shortsRule(allowanceSeconds = 300) // 5 minutes
        val shortsSnapshot = UiTreeSnapshot(
            ytPkg,
            timestampEpochMs = 10L,
            nodes = listOf(UiNodeSnapshot("r", viewIdResourceName = "$ytPkg:id/reel_watch_player")),
        )

        val underLimit = engine.evaluate(
            listOf(rule),
            shortsSnapshot,
            baseContext(usedSeconds = mapOf(rule.id to 120)),
        )
        assertTrue(underLimit is BlockDecision.AllowAndTrackUsage)
        assertEquals(180, (underLimit as BlockDecision.AllowAndTrackUsage).remainingSeconds)

        val overLimit = engine.evaluate(
            listOf(rule),
            shortsSnapshot,
            baseContext(usedSeconds = mapOf(rule.id to 300)),
        )
        assertTrue(overLimit is BlockDecision.Block)
        assertTrue((overLimit as BlockDecision.Block).reason.contains("Daily limit"))
    }

    @Test
    fun temporaryOverrideAllowsUntilExpiryAndRespectsDailyCap() {
        val rule = shortsRule(allowOverride = true, maxOverrides = 1)
        val shortsSnapshot = UiTreeSnapshot(
            ytPkg,
            timestampEpochMs = 5000L,
            nodes = listOf(UiNodeSnapshot("r", viewIdResourceName = "$ytPkg:id/reel_watch_player")),
        )

        val grant = OverrideGrant(ruleId = rule.id, grantedAtEpochMs = 1000L, expiresAtEpochMs = 10_000L)
        val allowed = engine.evaluate(
            listOf(rule),
            shortsSnapshot,
            baseContext(nowMs = 5000L, activeOverrides = listOf(grant)),
        )
        assertTrue(allowed is BlockDecision.AllowTemporarily)

        val expiredAndCapped = engine.evaluate(
            listOf(rule),
            shortsSnapshot,
            baseContext(nowMs = 15_000L, activeOverrides = listOf(grant), overridesUsed = mapOf(rule.id to 1)),
        )
        assertTrue(expiredAndCapped is BlockDecision.Block)
        assertFalse((expiredAndCapped as BlockDecision.Block).canTemporaryOverride)
    }

    @Test
    fun whitelistedChannelExceptionAllowsMatchingShort() {
        val rule = shortsRule(
            exceptions = listOf(RuleException("ex-1", ExceptionType.WHITELIST_CHANNEL, "@crashcourse")),
        )
        val snapshot = UiTreeSnapshot(
            ytPkg,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("rp", viewIdResourceName = "$ytPkg:id/reel_watch_player"),
                UiNodeSnapshot("ch", text = "@CrashCourse"),
            ),
        )
        assertEquals(BlockDecision.Allow, engine.evaluate(listOf(rule), snapshot, baseContext()))
    }

    @Test
    fun arabicLocalizedShortsFallbackMatches() {
        val snapshot = UiTreeSnapshot(
            ytPkg,
            timestampEpochMs = 1L,
            nodes = listOf(
                UiNodeSnapshot("tab", text = "شورتس", isSelected = true, isClickable = true),
                UiNodeSnapshot("pager", className = "androidx.viewpager2.widget.ViewPager2", isScrollable = true),
                UiNodeSnapshot("like", contentDescription = "أعجبني"),
                UiNodeSnapshot("comment", contentDescription = "تعليق"),
            ),
        )
        val decision = engine.evaluate(listOf(shortsRule()), snapshot, baseContext())
        assertNotNull(decision)
        assertTrue(decision is BlockDecision.Block)
    }
}
