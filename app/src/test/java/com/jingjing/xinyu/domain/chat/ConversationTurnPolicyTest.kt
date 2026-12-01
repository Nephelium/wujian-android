package com.jingjing.xinyu.domain.chat

import com.jingjing.xinyu.data.settings.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDateTime
import kotlin.random.Random

class ConversationTurnPolicyTest {
    private val agents = listOf(agent("qiuye", "秋叶"), agent("lizi", "栗子"), agent("qiu", "秋"))

    @Test
    fun `mention routes only to exact named agent`() {
        assertEquals(setOf("lizi"), ConversationTurnPolicy.mentionedAgentIds("@栗子 这句只问你", agents))
        assertEquals(setOf("qiuye"), ConversationTurnPolicy.mentionedAgentIds("@秋叶，看看这个", agents))
    }

    @Test
    fun `chinese text may follow a mention directly`() {
        assertEquals(setOf("qiuye"), ConversationTurnPolicy.mentionedAgentIds("@秋叶你觉得呢", agents))
        assertEquals(setOf("lizi"), ConversationTurnPolicy.mentionedAgentIds("＠栗子在吗", agents))
    }

    @Test
    fun `longest name wins and latin names need a word boundary`() {
        val named = agents + agent("lizi2", "栗子二号") + agent("ann", "Ann")
        assertEquals(setOf("lizi2"), ConversationTurnPolicy.mentionedAgentIds("@栗子二号 你来", named))
        assertEquals(emptySet<String>(), ConversationTurnPolicy.mentionedAgentIds("@Anna hi", named))
        assertEquals(setOf("ann"), ConversationTurnPolicy.mentionedAgentIds("@ann 你好", named))
    }

    @Test
    fun `multiple mentions can select multiple agents`() {
        assertEquals(setOf("qiuye", "lizi"), ConversationTurnPolicy.mentionedAgentIds("@秋叶 @栗子 一起看看", agents))
    }

    @Test
    fun `unmentioned group order is shuffled rather than primary first`() {
        val first = ConversationTurnPolicy.orderedCandidates("随便聊聊", agents, Random(1)).map { it.id }
        val second = ConversationTurnPolicy.orderedCandidates("随便聊聊", agents, Random(2)).map { it.id }

        assertNotEquals(first, second)
    }

    @Test
    fun `next candidate does not immediately repeat when alternatives exist`() {
        val selected = ConversationTurnPolicy.nextRandomCandidate(agents, lastAgentId = "qiuye", random = Random(7))

        assertNotEquals("qiuye", selected.id)
    }

    @Test
    fun `agent mention takes priority on the next turn`() {
        val selected = ConversationTurnPolicy.nextRandomCandidate(
            agents = agents,
            lastAgentId = "qiuye",
            preferredAgentIds = setOf("lizi"),
            random = Random(7),
        )

        assertEquals("lizi", selected.id)
    }

    private fun agent(id: String, name: String) = AgentProfile(
        id = id,
        name = name,
        provider = AiProvider.DEEPSEEK,
        baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl,
        model = AiProvider.DEEPSEEK.defaultModel,
        personaPrompt = "test",
        createdAt = LocalDateTime.MIN,
        updatedAt = LocalDateTime.MIN,
    )
}
