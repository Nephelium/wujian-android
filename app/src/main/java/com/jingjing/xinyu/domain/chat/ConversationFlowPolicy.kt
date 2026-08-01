package com.jingjing.xinyu.domain.chat

import java.time.Duration
import java.time.LocalDateTime

object UserMessageSubmissionPolicy {
    const val DUPLICATE_WINDOW_SECONDS: Long = 8

    fun isAccidentalDuplicate(
        previous: ConversationMessage?,
        text: String,
        attachmentPaths: List<String>,
        now: LocalDateTime,
    ): Boolean {
        if (previous?.senderKind != SenderKind.USER) return false
        val seconds = Duration.between(previous.createdAt, now).seconds
        if (seconds !in 0..DUPLICATE_WINDOW_SECONDS) return false
        return previous.text.trim() == text.trim() && previous.attachmentPaths == attachmentPaths
    }
}

object GroupConversationCadence {
    const val MIN_TYPING_DELAY_MILLIS: Long = 1_000
    const val MAX_TYPING_DELAY_MILLIS: Long = 3_800
    const val MIN_BUBBLE_DELAY_MILLIS: Long = 650
    const val MAX_BUBBLE_DELAY_MILLIS: Long = 1_350
    const val EXTRA_CLOSING_MESSAGES: Int = 1

    fun typingDelayMillis(characterCount: Int, jitterMillis: Long): Long =
        (850L + characterCount.coerceAtLeast(0) * 18L + jitterMillis.coerceAtLeast(0))
            .coerceIn(MIN_TYPING_DELAY_MILLIS, MAX_TYPING_DELAY_MILLIS)

    fun bubbleDelayMillis(jitterMillis: Long): Long =
        (MIN_BUBBLE_DELAY_MILLIS + jitterMillis.coerceAtLeast(0))
            .coerceAtMost(MAX_BUBBLE_DELAY_MILLIS)

    fun fitRepliesToBudget(replies: List<String>, maxMessages: Int): List<String> {
        if (maxMessages <= 0 || replies.isEmpty()) return emptyList()
        if (replies.size <= maxMessages) return replies
        if (maxMessages == 1) return listOf(replies.joinToString("\n"))
        return replies.take(maxMessages - 1) + replies.drop(maxMessages - 1).joinToString("\n")
    }
}
