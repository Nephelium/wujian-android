package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ConversationFlowPolicyTest {
    @Test
    fun `identical user resend inside eight seconds is deduplicated`() {
        val now = LocalDateTime.of(2026, 8, 1, 12, 0, 8)
        val previous = ConversationMessage(
            id = "one",
            conversationId = "conversation",
            senderKind = SenderKind.USER,
            senderId = null,
            text = "我到杭州啦",
            createdAt = now.minusSeconds(5),
            attachmentPaths = listOf("ticket.jpg"),
        )

        assertTrue(UserMessageSubmissionPolicy.isAccidentalDuplicate(previous, "我到杭州啦", listOf("ticket.jpg"), now))
        assertFalse(UserMessageSubmissionPolicy.isAccidentalDuplicate(previous, "我到杭州啦！", listOf("ticket.jpg"), now))
        assertFalse(UserMessageSubmissionPolicy.isAccidentalDuplicate(previous, "我到杭州啦", listOf("ticket.jpg"), now.plusSeconds(9)))
    }

    @Test
    fun `group cadence grows with content and remains bounded`() {
        assertEquals(1_000L, GroupConversationCadence.typingDelayMillis(1, 0))
        assertTrue(GroupConversationCadence.typingDelayMillis(80, 400) > 1_000L)
        assertEquals(3_800L, GroupConversationCadence.typingDelayMillis(500, 900))
        assertEquals(650L, GroupConversationCadence.bubbleDelayMillis(0))
        assertEquals(1_350L, GroupConversationCadence.bubbleDelayMillis(5_000))
    }

    @Test
    fun `message budget keeps the ending instead of dropping half a reply`() {
        val fitted = GroupConversationCadence.fitRepliesToBudget(
            replies = listOf("第一句。", "中间一句。", "最后自然收束。"),
            maxMessages = 2,
        )

        assertEquals(listOf("第一句。", "中间一句。\n最后自然收束。"), fitted)
    }
}
