package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.settings.AiProvider
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID

data class AgentRuntimeConfig(
    val agentId: String,
    val agentName: String,
    val provider: AiProvider,
    val baseUrl: String,
    val model: String,
    val systemPrompt: String,
    val canUseLocalTools: Boolean,
    val canSearchChatHistory: Boolean = true,
    val canUseAgentMemoryTools: Boolean = true,
    val canReadLocalEntries: Boolean = false,
    val historyMaxCharacters: Int = 6000,
) {
    fun validated(): AgentRuntimeConfig = apply {
        require(agentId.isNotBlank()) { "角色 ID 不能为空" }
        require(agentName.isNotBlank()) { "角色名称不能为空" }
        require(baseUrl.startsWith("https://")) { "Base URL 必须使用 HTTPS" }
        require(model.isNotBlank()) { "模型名称不能为空" }
        require(!canUseLocalTools || agentId == PRIMARY_AGENT_ID) { "只有秋叶可以使用本地工具" }
        require(!canReadLocalEntries || agentId == PRIMARY_AGENT_ID) { "只有秋叶可以读取本地记录" }
    }
}

fun AgentProfile.toRuntimeConfig(systemPromptOverride: String = personaPrompt): AgentRuntimeConfig =
    AgentRuntimeConfig(
        agentId = id,
        agentName = name,
        provider = provider,
        baseUrl = baseUrl,
        model = model,
        systemPrompt = systemPromptOverride,
        canUseLocalTools = canUseLocalTools,
        canSearchChatHistory = true,
        canUseAgentMemoryTools = true,
        canReadLocalEntries = id == PRIMARY_AGENT_ID,
    )

fun AppSettings.toPrimaryRuntimeConfig(): AgentRuntimeConfig = AgentRuntimeConfig(
    agentId = PRIMARY_AGENT_ID,
    agentName = companionName,
    provider = provider,
    baseUrl = baseUrl,
    model = model,
    systemPrompt = systemPrompt,
    canUseLocalTools = true,
    canSearchChatHistory = true,
    canUseAgentMemoryTools = true,
    canReadLocalEntries = true,
    historyMaxCharacters = com.jingjing.xinyu.domain.ai.AiContextBudget(aiContextCharacters).history,
)
