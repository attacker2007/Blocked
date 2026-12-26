package com.blocked.engine

import com.blocked.engine.evaluator.TimerMilestone
import com.blocked.engine.evaluator.TimerMilestoneHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerMilestoneHelperTest {

    @Test
    fun milestoneTransitionsTriggerExactlyOnceAtThresholds() {
        assertEquals(TimerMilestone.NONE, TimerMilestoneHelper.milestoneFor(90, 89))
        assertEquals(TimerMilestone.ONE_MINUTE_LEFT, TimerMilestoneHelper.milestoneFor(61, 60))
        assertEquals(TimerMilestone.NONE, TimerMilestoneHelper.milestoneFor(60, 59))
        assertEquals(TimerMilestone.FIFTEEN_SECONDS_LEFT, TimerMilestoneHelper.milestoneFor(16, 15))
        assertEquals(TimerMilestone.NONE, TimerMilestoneHelper.milestoneFor(15, 14))
        assertEquals(TimerMilestone.EXPIRED, TimerMilestoneHelper.milestoneFor(1, 0))
        assertEquals(TimerMilestone.EXPIRED, TimerMilestoneHelper.milestoneFor(0, -1))
    }

    @Test
    fun formatDurationProducesCompactReadableStrings() {
        assertEquals("0s", TimerMilestoneHelper.formatDuration(-5))
        assertEquals("45s", TimerMilestoneHelper.formatDuration(45))
        assertEquals("1m 30s", TimerMilestoneHelper.formatDuration(90))
        assertEquals("10m", TimerMilestoneHelper.formatDuration(600))
        assertEquals("1h", TimerMilestoneHelper.formatDuration(3600))
        assertEquals("1h 15m", TimerMilestoneHelper.formatDuration(4500))
    }
}
