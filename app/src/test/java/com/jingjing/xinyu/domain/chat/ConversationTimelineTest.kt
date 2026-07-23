package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ConversationTimelineTest {
    @Test
    fun `first message and five minute gap show a time separator`() {
        val start = LocalDateTime.of(2026, 7, 23, 16, 5)

        assertTrue(ConversationTimelinePolicy.shouldShowTimeSeparator(null, start))
        assertFalse(ConversationTimelinePolicy.shouldShowTimeSeparator(start, start.plusMinutes(4).plusSeconds(59)))
        assertTrue(ConversationTimelinePolicy.shouldShowTimeSeparator(start, start.plusMinutes(5)))
    }

    @Test
    fun `crossing a date always shows a separator`() {
        val previous = LocalDateTime.of(2026, 7, 23, 23, 59)
        val current = LocalDateTime.of(2026, 7, 24, 0, 1)

        assertTrue(ConversationTimelinePolicy.shouldShowTimeSeparator(previous, current))
    }

    @Test
    fun `separator always includes date and adds year when needed`() {
        val reference = LocalDate.of(2026, 7, 23)

        assertEquals(
            "7月23日 16:05",
            ConversationTimelinePolicy.formatTimeSeparator(
                LocalDateTime.of(2026, 7, 23, 16, 5),
                reference,
            ),
        )
        assertEquals(
            "2025年12月31日 23:58",
            ConversationTimelinePolicy.formatTimeSeparator(
                LocalDateTime.of(2025, 12, 31, 23, 58),
                reference,
            ),
        )
    }

    @Test
    fun `context timestamps are stripped from every generated bubble`() {
        val source = """
            [2026-07-23T16:05:17.568139 秋叶] （轻轻点头）
            ${AgentMessageSplitter.MESSAGE_DELIMITER}
            [2026-07-23T16:05:22.213735 栗子] 嗯，位置留着呢。
        """.trimIndent()

        assertEquals(
            "（轻轻点头）${AgentMessageSplitter.MESSAGE_DELIMITER}嗯，位置留着呢。",
            ConversationMessagePresentation.stripContextMetadata(source),
        )
    }

    @Test
    fun `message splitter removes echoed metadata before applying limits`() {
        val result = AgentMessageSplitter.split(
            "[2026-07-23T16:05:18 秋叶] 春天午后的湿度刚好。",
            maxTotalCharacters = 240,
            conversationType = ConversationType.GROUP,
        )

        assertEquals(listOf("春天午后的湿度刚好。"), result)
    }
}
