package com.jingjing.xinyu.domain.chat

import kotlin.random.Random

/** One fair first pass, then bounded free conversation. END retires only its speaker. */
class GroupTurnScheduler(agentIds: List<String>, private val random: Random = Random.Default) {
    private val available = agentIds.distinct().toMutableSet()
    private val firstPass = available.shuffled(random).toMutableList()
    private val silent = mutableSetOf<String>()
    private var lastAgentId: String? = null

    val activeAgentIds: Set<String> get() = available.toSet()
    val isFirstPass: Boolean get() = firstPass.isNotEmpty()

    fun next(preferredIds: Set<String> = emptySet()): String? {
        if (firstPass.isNotEmpty()) {
            val selected = firstPass.firstOrNull { it in preferredIds } ?: firstPass.first()
            firstPass.remove(selected)
            return selected.also { lastAgentId = it }
        }
        val candidates = (available - silent).filterNot { it == lastAgentId }
        if (candidates.isEmpty()) return null
        return candidates.filter { it in preferredIds }.ifEmpty { candidates }.random(random)
            .also { lastAgentId = it }
    }

    fun record(agentId: String, decision: AgentTurnDecision) {
        when (decision) {
            AgentTurnDecision.END -> retire(agentId)
            AgentTurnDecision.PASS -> silent.add(agentId)
            AgentTurnDecision.REPLY -> {
                silent.clear()
                // Nobody needs to reply to their own message to establish that a round has ended.
                silent.add(agentId)
            }
        }
    }

    fun retire(agentId: String) {
        available.remove(agentId)
        firstPass.remove(agentId)
        silent.remove(agentId)
    }
}
