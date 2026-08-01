package com.jingjing.xinyu.domain.chat

import kotlin.random.Random

object ConversationTurnPolicy {
    fun mentionedAgentIds(message: String, agents: List<AgentProfile>): Set<String> = agents
        .filter { agent ->
            Regex("@${Regex.escape(agent.name)}(?=$|[\\s，,。.!！?？、:：；;])", RegexOption.IGNORE_CASE)
                .containsMatchIn(message)
        }
        .mapTo(linkedSetOf()) { it.id }

    fun orderedCandidates(
        message: String,
        agents: List<AgentProfile>,
        random: Random = Random.Default,
    ): List<AgentProfile> {
        if (agents.size <= 1) return agents
        val mentioned = mentionedAgentIds(message, agents)
        return (if (mentioned.isEmpty()) agents else agents.filter { it.id in mentioned }).shuffled(random)
    }

    fun nextRandomCandidate(
        agents: List<AgentProfile>,
        lastAgentId: String?,
        preferredAgentIds: Set<String> = emptySet(),
        random: Random = Random.Default,
    ): AgentProfile {
        require(agents.isNotEmpty()) { "候选角色不能为空" }
        val selectable = agents.filterNot { it.id == lastAgentId }.ifEmpty { agents }
        val preferred = selectable.filter { it.id in preferredAgentIds }
        return preferred.ifEmpty { selectable }.random(random)
    }
}
