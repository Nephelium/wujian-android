package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.domain.chat.ConversationMessage

/** Transport boundary shared by production HTTP and deterministic, offline orchestration tests. */
interface AgentCompletionClient {
    suspend fun completeAgent(
        config: AgentRuntimeConfig,
        apiKey: String,
        history: List<ConversationMessage>,
        agentNames: Map<String, String>,
        userName: String,
        localContext: String = "",
        conversationContext: String = "",
        runtimeContext: String = "",
    ): AiCompletion
}
