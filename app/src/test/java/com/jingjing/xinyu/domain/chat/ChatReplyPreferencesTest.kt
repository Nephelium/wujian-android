package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatReplyPreferencesTest {
    @Test
    fun `reply preferences survive settings json round trip`() {
        val source = ChatReplyPreferences()
            .withPrivateLimit("agent-cat", 860)
            .withGroupLimits("group-rain", mapOf("agent-cat" to 180, "agent-dog" to 220))

        assertEquals(source, ChatReplyPreferencesCodec.decode(ChatReplyPreferencesCodec.encode(source)))
    }

    @Test
    fun `invalid json falls back to useful defaults`() {
        val decoded = ChatReplyPreferencesCodec.decode("not-json")

        assertEquals(DEFAULT_PRIVATE_REPLY_CHARACTERS, decoded.privateLimit("agent-cat"))
        assertEquals(DEFAULT_GROUP_REPLY_CHARACTERS, decoded.groupLimit("group-rain", "agent-cat"))
    }

    @Test
    fun `explicit message delimiters create consecutive bubbles`() {
        val result = AgentMessageSplitter.split(
            "第一条很短。[[MSG]]第二条也很短。[[MSG]]（轻轻点头）",
            maxTotalCharacters = 240,
            conversationType = ConversationType.GROUP,
        )

        assertEquals(listOf("第一条很短。", "第二条也很短。", "（轻轻点头）"), result)
    }

    @Test
    fun `group reply is split into short bubbles and hard limited in total`() {
        val source = "这是第一句话，用来解释今天发生的事情。".repeat(20)

        val result = AgentMessageSplitter.split(source, 180, ConversationType.GROUP)

        assertTrue(result.size > 1)
        assertTrue(result.all { it.length <= 90 })
        assertTrue(result.sumOf { it.length } <= 180)
        assertTrue(result.last().endsWith("…"))
    }

    @Test
    fun `private reply keeps a larger bubble budget`() {
        val source = "一".repeat(300)

        val result = AgentMessageSplitter.split(source, 1_000, ConversationType.DIRECT)

        assertEquals(2, result.size)
        assertEquals(260, result.first().length)
    }

    @Test
    fun `deleting an agent removes private and group reply preferences`() {
        val source = ChatReplyPreferences()
            .withPrivateLimit("agent-cat", 860)
            .withPrivateLimit("agent-dog", 900)
            .withGroupLimits("group-rain", mapOf("agent-cat" to 180, "agent-dog" to 220))

        val result = source.withoutAgent("agent-cat")

        assertEquals(DEFAULT_PRIVATE_REPLY_CHARACTERS, result.privateLimit("agent-cat"))
        assertEquals(900, result.privateLimit("agent-dog"))
        assertEquals(DEFAULT_GROUP_REPLY_CHARACTERS, result.groupLimit("group-rain", "agent-cat"))
        assertEquals(220, result.groupLimit("group-rain", "agent-dog"))
    }
}
