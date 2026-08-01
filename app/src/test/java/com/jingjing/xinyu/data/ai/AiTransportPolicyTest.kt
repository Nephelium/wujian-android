package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.SenderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AiTransportPolicyTest {
    @Test
    fun `official deepseek chat models are treated as text only`() {
        assertEquals(
            ImageInputCapability.UNSUPPORTED,
            AiTransportPolicy.imageInputCapability("https://api.deepseek.com", "deepseek-chat"),
        )
        assertEquals(
            ImageInputCapability.UNKNOWN,
            AiTransportPolicy.imageInputCapability("https://example.com/v1", "custom-model"),
        )
    }

    @Test
    fun `only real user messages use the user api role`() {
        assertEquals("user", AiTransportPolicy.apiRole(message(SenderKind.USER)))
        assertEquals("assistant", AiTransportPolicy.apiRole(message(SenderKind.AGENT, "agent-lizi")))
        assertEquals("system", AiTransportPolicy.apiRole(message(SenderKind.SYSTEM)))
    }

    @Test
    fun `provenance distinguishes user from other ai`() {
        val otherAi = AiTransportPolicy.provenancePrefix(
            message(SenderKind.AGENT, "agent-lizi"),
            currentAgentId = "agent-qichi",
            currentAgentName = "栖迟",
            userName = "井井",
            agentNames = mapOf("agent-lizi" to "栗子"),
        )
        val user = AiTransportPolicy.provenancePrefix(
            message(SenderKind.USER),
            currentAgentId = "agent-qichi",
            currentAgentName = "栖迟",
            userName = "井井",
            agentNames = emptyMap(),
        )

        assertTrue(otherAi.contains("SOURCE=OTHER_AI"))
        assertTrue(otherAi.contains("NOT_USER"))
        assertTrue(user.contains("SOURCE=REAL_USER"))
        assertFalse(user.contains("NOT_USER"))
    }

    @Test
    fun `vision rejection can retry but unrelated errors cannot`() {
        assertTrue(AiTransportPolicy.shouldRetryWithoutImages(400, "image_url is not supported"))
        assertTrue(AiTransportPolicy.shouldRetryWithoutImages(422, "content must be a string"))
        assertFalse(AiTransportPolicy.shouldRetryWithoutImages(401, "invalid api key"))
        assertFalse(AiTransportPolicy.shouldRetryWithoutImages(400, "unknown tool"))
    }

    private fun message(kind: SenderKind, senderId: String? = null) = ConversationMessage(
        id = "message",
        conversationId = "conversation",
        senderKind = kind,
        senderId = senderId,
        text = "内容",
        createdAt = LocalDateTime.of(2026, 8, 1, 12, 0),
    )
}
