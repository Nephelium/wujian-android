package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ConversationMemoryRecallTest {
    private val start = LocalDateTime.of(2026, 1, 1, 12, 0)

    @Test
    fun `matching message is returned with two turns of surrounding context`() {
        val messages = (0..6).map { index ->
            message(
                id = "m$index",
                text = if (index == 3) "元音时长分组还要重新核对" else "普通对话 $index",
                minute = index,
            )
        }

        val result = ConversationMemoryRecall.selectWindows(messages, "之前聊的元音时长分组", radius = 2)

        assertEquals(1, result.size)
        assertEquals(listOf("m1", "m2", "m3", "m4", "m5"), result.single().messages.map { it.id })
    }

    @Test
    fun `recent messages can be excluded while old matching window remains`() {
        val messages = listOf(
            message("old-before", "那天在图书馆", 0),
            message("old-hit", "讨论了论文异常值", 1),
            message("old-after", "后来决定重新导出", 2),
            message("recent-hit", "论文异常值", 100),
        )

        val result = ConversationMemoryRecall.selectWindows(
            messages = messages,
            query = "论文异常值",
            excludedMessageIds = setOf("recent-hit"),
            radius = 1,
        )

        assertTrue(result.single().messages.any { it.id == "old-hit" })
        assertFalse(result.single().messages.any { it.id == "recent-hit" })
    }

    @Test
    fun `unrelated query returns no invented memory`() {
        val result = ConversationMemoryRecall.selectWindows(
            messages = listOf(message("m1", "今天下雨了", 0)),
            query = "德语元音",
        )

        assertTrue(result.isEmpty())
    }

    private fun message(id: String, text: String, minute: Int) = ConversationMessage(
        id = id,
        conversationId = "conversation-main",
        senderKind = if (minute % 2 == 0) SenderKind.USER else SenderKind.AGENT,
        senderId = if (minute % 2 == 0) null else PRIMARY_AGENT_ID,
        text = text,
        createdAt = start.plusMinutes(minute.toLong()),
    )
}
