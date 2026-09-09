package com.jingjing.xinyu.domain.chat

import java.time.Duration
import java.time.LocalDateTime

data class ChatEngagement(
    val lastUserAt: LocalDateTime?,
    val recentUserMessages: Int,
    val recentActiveDays: Int,
    val lastAutonomousAt: LocalDateTime?,
)

object AdaptiveProactivePolicy {
    fun intervalMinutes(engagement: ChatEngagement, now: LocalDateTime, minimum: Int, adaptive: Boolean): Long {
        val floor = minimum.coerceAtLeast(120).toLong()
        if (!adaptive) return floor
        val lastUser = engagement.lastUserAt ?: return maxOf(floor, 7 * 24 * 60L)
        val awayHours = Duration.between(lastUser, now).toHours().coerceAtLeast(0)
        val cadence = when {
            awayHours >= 7 * 24 -> 7 * 24 * 60L
            awayHours >= 3 * 24 -> 48 * 60L
            awayHours >= 24 -> 24 * 60L
            engagement.recentUserMessages >= 12 && engagement.recentActiveDays >= 2 -> 4 * 60L
            else -> 12 * 60L
        }
        val unansweredFloor = if (engagement.lastAutonomousAt?.isAfter(lastUser) == true) 24 * 60L else 0L
        return maxOf(floor, cadence, unansweredFloor)
    }

    fun eligibleAt(engagement: ChatEngagement, now: LocalDateTime, minimum: Int, adaptive: Boolean): LocalDateTime {
        val anchor = listOfNotNull(engagement.lastUserAt, engagement.lastAutonomousAt).maxOrNull()
        // Do not create a first unsolicited conversation with a person who has never chatted here.
        if (anchor == null || engagement.lastUserAt == null) return now.plusDays(7)
        return anchor.plusMinutes(intervalMinutes(engagement, now, minimum, adaptive))
    }
}
