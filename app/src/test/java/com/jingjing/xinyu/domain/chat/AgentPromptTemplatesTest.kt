package com.jingjing.xinyu.domain.chat

import com.jingjing.xinyu.data.settings.AiProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AgentPromptTemplatesTest {
    @Test
    fun `known standard roles receive detailed replacement prompts`() {
        val replacement = AgentPromptTemplates.replacementForExisting(agent("standard", "栗子"))

        assertEquals(DOG_PERSONA_PROMPT, replacement)
        assertTrue(replacement.orEmpty().length > 800)
        assertTrue(replacement.orEmpty().contains("内在矛盾"))
        assertTrue(replacement.orEmpty().contains("权限边界"))
    }

    @Test
    fun `primary persona is never selected for replacement`() {
        assertNull(AgentPromptTemplates.replacementForExisting(agent(PRIMARY_AGENT_ID, "秋叶", AgentRole.PRIMARY)))
    }

    @Test
    fun `unknown custom role keeps its persona and gains runtime depth rules`() {
        val custom = agent("custom", "小鹤").copy(personaPrompt = "我喜欢观察云。")

        assertNull(AgentPromptTemplates.replacementForExisting(custom))
        val runtime = AgentPromptTemplates.runtimePersona(custom)
        assertTrue(runtime.startsWith("我喜欢观察云。"))
        assertTrue(runtime.contains("长期扮演要求"))
    }

    private fun agent(id: String, name: String, role: AgentRole = AgentRole.STANDARD) = AgentProfile(
        id = id,
        name = name,
        provider = AiProvider.DEEPSEEK,
        baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl,
        model = AiProvider.DEEPSEEK.defaultModel,
        personaPrompt = "old",
        role = role,
        createdAt = LocalDateTime.MIN,
        updatedAt = LocalDateTime.MIN,
    )
}
