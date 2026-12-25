package com.blocked.engine.evaluator

import com.blocked.engine.model.RuleSchedule

object ScheduleEvaluator {

    /**
     * Evaluates whether [schedule] is active at the given local day-of-week (1=Mon..7=Sun)
     * and minute-of-day (0..1439).
     *
     * Handles both same-day windows (e.g., 09:00..17:00) and overnight windows
     * (e.g., 22:00..07:00) where the trailing morning segment belongs to the previous
     * day's scheduled evening start.
     */
    fun isActive(
        schedule: RuleSchedule,
        localDayOfWeek: Int,
        localMinuteOfDay: Int,
    ): Boolean {
        if (schedule.alwaysActive) return true
        if (schedule.daysOfWeek.isEmpty()) return false
        val minute = localMinuteOfDay.coerceIn(0, 1439)
        val start = schedule.startMinute.coerceIn(0, 1439)
        val end = schedule.endMinute.coerceIn(0, 1439)

        return if (start <= end) {
            localDayOfWeek in schedule.daysOfWeek && minute in start..end
        } else {
            // Overnight window: e.g., 22:00 (1320) -> 07:00 (420)
            val inEveningSegment = localDayOfWeek in schedule.daysOfWeek && minute >= start
            val previousDay = if (localDayOfWeek == 1) 7 else localDayOfWeek - 1
            val inMorningSegment = previousDay in schedule.daysOfWeek && minute <= end
            inEveningSegment || inMorningSegment
        }
    }
}
