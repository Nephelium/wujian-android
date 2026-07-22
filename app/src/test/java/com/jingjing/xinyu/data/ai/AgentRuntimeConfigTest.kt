package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.settings.AiProvider
import org.junit.Assert.assertThrows
import org.junit.Test

class AgentRuntimeConfigTest {
    @Test
    fun `non primary agent cannot receive local tools`() {
        val config = AgentRuntimeConfig(
            agentId = "agent-cat",
            agentName = "栖迟",
            provider = AiProvider.DEEPSEEK,
            baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl,
            model = AiProvider.DEEPSEEK.defaultModel,
            systemPrompt = "小猫",
            canUseLocalTools = true,
        )
        assertThrows(IllegalArgumentException::class.java) { config.validated() }
    }

    @Test
    fun `primary config validates secure endpoint`() {
        AgentRuntimeConfig(
            agentId = "agent-qiuye",
            agentName = "秋叶",
            provider = AiProvider.DEEPSEEK,
            baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl,
            model = AiProvider.DEEPSEEK.defaultModel,
            systemPrompt = "秋叶",
            canUseLocalTools = true,
        ).validated()
    }
}
