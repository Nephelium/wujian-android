package com.jingjing.xinyu.domain.chat

import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.max

object AutonomyPolicy {
    const val MIN_MESSAGE_BUDGET: Int = 1
    const val DEFAULT_MESSAGE_BUDGET: Int = 10
    const val MAX_MESSAGE_BUDGET: Int = 20
    const val MIN_SILENCE_MINUTES: Int = 120
    const val CLOSING_THRESHOLD: Int = 3
    const val MAX_CONSECUTIVE_PASSES: Int = 2

    fun isValidBudget(value: Int): Boolean = value in MIN_MESSAGE_BUDGET..MAX_MESSAGE_BUDGET

    fun canBecomeProactiveCandidate(
        enabled: Boolean,
        lastActivityAt: LocalDateTime,
        nextProactiveAt: LocalDateTime,
        minimumSilenceMinutes: Int,
        now: LocalDateTime,
    ): Boolean {
        if (!enabled || minimumSilenceMinutes < MIN_SILENCE_MINUTES) return false
        if (now.isBefore(nextProactiveAt)) return false
        val silentMinutes = Duration.between(lastActivityAt, now).toMinutes()
        return silentMinutes >= minimumSilenceMinutes
    }

    fun shouldRequestClosing(remainingMessages: Int): Boolean =
        remainingMessages in 1..CLOSING_THRESHOLD

    fun shouldStop(remainingMessages: Int, consecutivePasses: Int): Boolean =
        remainingMessages <= 0 || consecutivePasses >= MAX_CONSECUTIVE_PASSES

    fun isJournalEligible(senderKind: SenderKind, userParticipated: Boolean): Boolean = when (senderKind) {
        SenderKind.USER -> true
        SenderKind.AGENT -> userParticipated
        SenderKind.SYSTEM -> false
    }

    fun remainingAfterReply(maxMessages: Int, usedMessages: Int): Int =
        max(0, maxMessages - usedMessages - 1)
}
