package com.blocked.engine

import com.blocked.engine.evaluator.BlockingEngine
import com.blocked.engine.evaluator.ScheduleEvaluator
import com.blocked.engine.model.BlockDecision
import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.DailyAllowance
import com.blocked.engine.model.EvaluationContext
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.RuleSchedule
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.model.UiTreeSnapshot
import com.blocked.engine.templates.TemplateCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockingEngineAndScheduleTest {

    private val engine = BlockingEngine()

    @Test
    fun scheduleEvaluatorHandlesSameDayAndOvernightWindows() {
        val workHours = RuleSchedule(
            alwaysActive = false,
            daysOfWeek = setOf(1, 2, 3, 4, 5), // Mon-Fri
            startMinute = 9 * 60,
            endMinute = 17 * 60,
        )
        assertTrue(ScheduleEvaluator.isActive(workHours, localDayOfWeek = 1, localMinuteOfDay = 10 * 60))
        assertFalse(ScheduleEvaluator.isActive(workHours, localDayOfWeek = 1, localMinuteOfDay = 18 * 60))
        assertFalse(ScheduleEvaluator.isActive(workHours, localDayOfWeek = 6, localMinuteOfDay = 10 * 60))

        // Overnight: Friday night 22:00 -> Saturday morning 07:00
        val bedtime = RuleSchedule(
            alwaysActive = false,
            daysOfWeek = setOf(5),
            startMinute = 22 * 60,
            endMinute = 7 * 60,
        )
        assertTrue(ScheduleEvaluator.isActive(bedtime, localDayOfWeek = 5, localMinuteOfDay = 23 * 60))
        assertTrue(ScheduleEvaluator.isActive(bedtime, localDayOfWeek = 6, localMinuteOfDay = 6 * 60 + 30))
        assertFalse(ScheduleEvaluator.isActive(bedtime, localDayOfWeek = 6, localMinuteOfDay = 8 * 60))
        assertFalse(ScheduleEvaluator.isActive(bedtime, localDayOfWeek = 5, localMinuteOfDay = 12 * 60))
    }

    @Test
    fun higherPriorityRuleWinsAndPackageWhitelistSkips() {
        val low = BlockingRule(
            id = "low",
            name = "Low priority block",
            targetPackage = "com.example.game",
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
            priority = 50,
            customMessage = "Low",
        )
        val high = low.copy(id = "high", name = "High priority block", priority = 250, customMessage = "High")
        val snap = UiTreeSnapshot("com.example.game", timestampEpochMs = 1L, nodes = emptyList())
        val ctx = EvaluationContext(nowEpochMs = 1L, localDayOfWeek = 2, localMinuteOfDay = 600)

        val decision = engine.evaluate(listOf(low, high), snap, ctx)
        assertTrue(decision is BlockDecision.Block)
        assertEquals("high", (decision as BlockDecision.Block).rule.id)

        val whitelisted = high.copy(
            exceptions = listOf(RuleException("w1", ExceptionType.WHITELIST_PACKAGE, "com.example.game")),
        )
        val nextDecision = engine.evaluate(listOf(low, whitelisted), snap, ctx)
        assertEquals("low", (nextDecision as BlockDecision.Block).rule.id)
    }

    @Test
    fun usageLimitEvaluationRespectsDailyAllowance() {
        val rule = BlockingRule(
            id = "limit",
            name = "Game 30m limit",
            targetPackage = "com.example.game",
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.USAGE_LIMIT,
            dailyAllowance = DailyAllowance(enabled = true, limitSeconds = 1800),
        )
        val ctx = EvaluationContext(nowEpochMs = 1000L, localDayOfWeek = 3, localMinuteOfDay = 700)

        val under = engine.evaluateUsageLimit(listOf(rule), "com.example.game", usedSecondsToday = 600, ctx)
        assertTrue(under is BlockDecision.AllowAndTrackUsage)
        assertEquals(1200, (under as BlockDecision.AllowAndTrackUsage).remainingSeconds)

        val over = engine.evaluateUsageLimit(listOf(rule), "com.example.game", usedSecondsToday = 1900, ctx)
        assertTrue(over is BlockDecision.Block)
    }

    @Test
    fun wholeAppRuleMatchesEvenWithEmptyUiTree() {
        val rule = BlockingRule(
            id = "app-block",
            name = "Block Calculator",
            targetPackage = "com.miui.calculator",
            targetFeature = TargetFeature.WHOLE_APP,
            blockingMethod = BlockingMethod.ACCESSIBILITY_APP,
        )
        val snap = UiTreeSnapshot("com.miui.calculator", timestampEpochMs = 1L, nodes = emptyList())
        val ctx = EvaluationContext(nowEpochMs = 1L, localDayOfWeek = 1, localMinuteOfDay = 600)
        val decision = engine.evaluate(listOf(rule), snap, ctx)
        assertTrue(decision is BlockDecision.Block)
        assertEquals("app-block", (decision as BlockDecision.Block).rule.id)
    }

    @Test
    fun templateCatalogIncludesAllRequiredTemplatesWithHonestMetadata() {
        val ids = TemplateCatalog.all.map { it.id }.toSet()
        assertTrue("tpl_youtube_shorts" in ids)
        assertTrue("tpl_instagram_reels" in ids)
        assertTrue("tpl_tiktok_fyp" in ids)
        assertTrue("tpl_reddit_feeds" in ids)
        assertTrue("tpl_web_domain" in ids)
        assertTrue("tpl_web_url_pattern" in ids)
        assertTrue("tpl_app_whole" in ids)
        assertTrue("tpl_app_daily_limit" in ids)
        assertTrue("tpl_custom_rule" in ids)
        assertTrue(TemplateCatalog.all.all { it.limitationKey.isNotBlank() })
    }
}
