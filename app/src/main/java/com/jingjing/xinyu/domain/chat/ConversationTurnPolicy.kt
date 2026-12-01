package com.jingjing.xinyu.domain.chat

import kotlin.random.Random

object ConversationTurnPolicy {
    /**
     * Finds `@name` mentions (half- or full-width @). Chinese text often continues right after the
     * name ("@秋叶你觉得呢"), so no separator is required; the longest matching name wins so "@栗子二号"
     * never also selects "栗子". Latin names still need a word boundary ("@Ann" is not "@Anna").
     */
    fun mentionedAgentIds(message: String, agents: List<AgentProfile>): Set<String> {
        val byLongestName = agents.filter { it.name.isNotBlank() }.sortedByDescending { it.name.length }
        val mentioned = linkedSetOf<String>()
        message.forEachIndexed { index, char ->
            if (char != '@' && char != '＠') return@forEachIndexed
            val rest = message.substring(index + 1)
            byLongestName.firstOrNull { agent ->
                rest.startsWith(agent.name, ignoreCase = true) && !continuesLatinWord(agent.name, rest.getOrNull(agent.name.length))
            }?.let { mentioned += it.id }
        }
        return agents.map { it.id }.filterTo(linkedSetOf()) { it in mentioned }
    }

    private fun continuesLatinWord(name: String, next: Char?): Boolean =
        next != null && name.last().isAsciiLetterOrDigit() && next.isAsciiLetterOrDigit()

    private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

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
