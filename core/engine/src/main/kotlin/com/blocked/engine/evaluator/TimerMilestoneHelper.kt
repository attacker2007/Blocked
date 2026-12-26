package com.blocked.engine.evaluator

enum class TimerMilestone {
    NONE,
    ONE_MINUTE_LEFT,
    FIFTEEN_SECONDS_LEFT,
    EXPIRED,
}

/**
 * Pure helper for daily countdown timers: milestone threshold detection
 * and human-readable duration formatting.
 */
object TimerMilestoneHelper {

    fun milestoneFor(previousRemainingSeconds: Int, currentRemainingSeconds: Int): TimerMilestone {
        return when {
            currentRemainingSeconds <= 0 -> TimerMilestone.EXPIRED
            previousRemainingSeconds > 15 && currentRemainingSeconds <= 15 -> TimerMilestone.FIFTEEN_SECONDS_LEFT
            previousRemainingSeconds > 60 && currentRemainingSeconds <= 60 -> TimerMilestone.ONE_MINUTE_LEFT
            else -> TimerMilestone.NONE
        }
    }

    fun formatDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            minutes > 0 && seconds > 0 && safe < 120 -> "${minutes}m ${seconds}s"
            minutes > 0 -> "${minutes}m"
            else -> "${seconds}s"
        }
    }
}
