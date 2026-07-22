package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.WujianRepository
import com.jingjing.xinyu.data.settings.SecretStore
import com.jingjing.xinyu.data.settings.SettingsRepository
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.AgentTurnDecision
import com.jingjing.xinyu.domain.chat.AgentTurnParser
import com.jingjing.xinyu.domain.chat.AutonomousSession
import com.jingjing.xinyu.domain.chat.AutonomousSessionStatus
import com.jingjing.xinyu.domain.chat.AutonomousTrigger
import com.jingjing.xinyu.domain.chat.Conversation
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.ConversationPromptContext
import com.jingjing.xinyu.domain.chat.ConversationType
import com.jingjing.xinyu.domain.chat.ConversationTurnPolicy
import com.jingjing.xinyu.domain.chat.AgentMessageSplitter
import com.jingjing.xinyu.domain.chat.ChatReplyPreferencesCodec
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.PromptComposer
import com.jingjing.xinyu.domain.chat.SenderKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.random.Random

data class ConversationSendResult(
    val replyCount: Int,
    val skippedAgentNames: List<String> = emptyList(),
)

class ConversationOrchestrator(
    private val repository: WujianRepository,
    private val settingsRepository: SettingsRepository,
    private val secretStore: SecretStore,
    private val client: OpenAiCompatibleClient,
    private val toolExecutor: AiToolExecutor,
) {
    suspend fun sendUserMessage(
        conversationId: String,
        text: String,
        attachmentPaths: List<String> = emptyList(),
    ): ConversationSendResult {
        val conversation = requireNotNull(repository.getConversation(conversationId)) { "会话不存在" }
        val now = LocalDateTime.now()
        repository.saveConversationMessage(
            ConversationMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                senderKind = SenderKind.USER,
                senderId = null,
                text = text.trim(),
                createdAt = now,
                attachmentPaths = attachmentPaths,
                userParticipated = true,
            ),
        )
        delay(USER_MESSAGE_SETTLE_MILLIS)
        val agents = repository.getConversationAgents(conversationId).filter { it.enabled }
        require(agents.isNotEmpty()) { "当前会话里没有可用角色" }
        if (conversation.type == ConversationType.DIRECT) {
            val agent = agents.first()
            val key = secretStore.readApiKey(agent.id)
            require(key.isNotBlank()) { "请先为${agent.name}填写 API Key" }
            val turn = requestTurn(
                agent = agent,
                conversation = conversation,
                allAgents = agents,
                apiKey = key,
                userParticipated = true,
                allowTools = agent.id == PRIMARY_AGENT_ID,
            )
            val saved = saveAgentReplies(conversation.id, agent.id, turn, userParticipated = true)
            return ConversationSendResult(saved)
        }

        val mentionedIds = ConversationTurnPolicy.mentionedAgentIds(text, agents)
        val candidates = ConversationTurnPolicy.orderedCandidates(text, agents)
        return if (mentionedIds.isNotEmpty()) {
            replyToExplicitMentions(conversation, agents, candidates)
        } else {
            runUserSeededGroupSession(conversation, agents, candidates)
        }
    }

    private suspend fun replyToExplicitMentions(
        conversation: Conversation,
        allAgents: List<AgentProfile>,
        candidates: List<AgentProfile>,
    ): ConversationSendResult {
        val skipped = mutableListOf<String>()
        var replyCount = 0
        candidates.forEach { agent ->
            val key = secretStore.readApiKey(agent.id)
            if (key.isBlank()) {
                skipped += agent.name
                return@forEach
            }
            val turn = requestTurn(
                agent = agent,
                conversation = conversation,
                allAgents = allAgents,
                apiKey = key,
                userParticipated = true,
                explicitlyMentioned = true,
                allowTools = agent.id == PRIMARY_AGENT_ID,
            )
            if (turn.replies.isNotEmpty() || turn.toolResults.isNotEmpty()) {
                replyCount += saveAgentReplies(conversation.id, agent.id, turn, userParticipated = true)
            }
        }
        if (replyCount == 0 && skipped.isNotEmpty()) error("请先为${skipped.joinToString("、")}填写 API Key")
        return ConversationSendResult(replyCount, skipped)
    }

    private suspend fun runUserSeededGroupSession(
        conversation: Conversation,
        allAgents: List<AgentProfile>,
        candidates: List<AgentProfile>,
    ): ConversationSendResult {
        val budget = conversation.maxAutonomousMessages.coerceIn(1, 20)
        var session = AutonomousSession(
            id = "user-${UUID.randomUUID()}",
            conversationId = conversation.id,
            trigger = AutonomousTrigger.USER,
            maxMessages = budget,
            usedMessages = 0,
            consecutivePasses = 0,
            userParticipated = true,
            status = AutonomousSessionStatus.RUNNING,
            startedAt = LocalDateTime.now(),
        )
        repository.saveAutonomousSession(session)
        val skipped = linkedSetOf<String>()
        var lastAgentId: String? = null
        var attempts = 0
        var qiuyeToolsAttempted = false
        var lastFailure: Throwable? = null
        val maxAttempts = budget + candidates.size * 2
        try {
            while (session.remainingMessages > 0 && session.consecutivePasses < MAX_CONSECUTIVE_PASSES && attempts < maxAttempts) {
            val agent = ConversationTurnPolicy.nextRandomCandidate(candidates, lastAgentId)
            attempts++
            val key = secretStore.readApiKey(agent.id)
            if (key.isBlank()) {
                skipped += agent.name
                continue
            }
            lastAgentId = agent.id
            val allowTools = agent.id == PRIMARY_AGENT_ID && !qiuyeToolsAttempted
            if (allowTools) qiuyeToolsAttempted = true
            val attempted = runCatching {
                requestTurn(
                    agent = agent,
                    conversation = conversation,
                    allAgents = allAgents,
                    apiKey = key,
                    remaining = session.remainingMessages,
                    userParticipated = true,
                    allowTools = allowTools,
                )
            }
            if (attempted.isFailure) {
                lastFailure = attempted.exceptionOrNull()
                if (lastFailure is CancellationException) throw lastFailure
                session = session.copy(consecutivePasses = session.consecutivePasses + 1)
                repository.saveAutonomousSession(session)
                continue
            }
            val turn = attempted.getOrThrow()
            when {
                turn.decision == AgentTurnDecision.END -> break
                turn.decision == AgentTurnDecision.PASS || turn.replies.isEmpty() -> {
                    session = session.copy(consecutivePasses = session.consecutivePasses + 1)
                }
                else -> {
                    val saved = saveAgentReplies(
                        conversationId = conversation.id,
                        agentId = agent.id,
                        turn = turn,
                        sessionId = session.id,
                        userParticipated = true,
                        maxMessages = session.remainingMessages,
                    )
                    session = session.copy(usedMessages = session.usedMessages + saved, consecutivePasses = 0)
                }
            }
                repository.saveAutonomousSession(session)
            }
        } catch (error: CancellationException) {
            withContext(NonCancellable) {
                repository.saveAutonomousSession(
                    session.copy(status = AutonomousSessionStatus.FINISHED, endedAt = LocalDateTime.now()),
                )
            }
            throw error
        }
        session = session.copy(status = AutonomousSessionStatus.FINISHED, endedAt = LocalDateTime.now())
        repository.saveAutonomousSession(session)
        if (session.usedMessages == 0 && skipped.isNotEmpty()) error("请先为${skipped.joinToString("、")}填写 API Key")
        if (session.usedMessages == 0 && lastFailure != null) throw lastFailure
        return ConversationSendResult(session.usedMessages, skipped.toList())
    }

    private suspend fun requestTurn(
        agent: AgentProfile,
        conversation: Conversation,
        allAgents: List<AgentProfile>,
        apiKey: String,
        remaining: Int? = null,
        userParticipated: Boolean,
        proactiveTurn: Boolean = false,
        explicitlyMentioned: Boolean = false,
        allowTools: Boolean,
    ): AgentReplyAttempt {
        var completion = requestAgent(
            agent = agent,
            conversation = conversation,
            allAgents = allAgents,
            apiKey = apiKey,
            remaining = remaining,
            userParticipated = userParticipated,
            proactiveTurn = proactiveTurn,
            explicitlyMentioned = explicitlyMentioned,
            allowTools = allowTools,
        )
        var supplementalMemory = ""
        var searchRound = 0
        while (searchRound < MAX_MEMORY_SEARCH_ROUNDS) {
            val searchCalls = completion.toolCalls.filter { it.name == MEMORY_SEARCH_TOOL }.take(2)
            if (searchCalls.isEmpty()) break
            val searchResults = searchCalls.map { call ->
                val query = call.arguments.optString("query").trim()
                val limit = call.arguments.optInt("limit", 8).coerceIn(1, 12)
                val currentSettings = settingsRepository.settings.first()
                val result = repository.recallAgentConversationContext(
                    agentId = agent.id,
                    query = query,
                    currentConversationId = conversation.id,
                    userName = currentSettings.userName,
                    maxCharacters = 42_000,
                    maxWindows = limit,
                    contextRadius = currentSettings.chatRecallContextRadius,
                )
                buildString {
                    appendLine("[${agent.name}主动检索：${query.ifBlank { "未提供关键词" }}]")
                    appendLine(result.ifBlank { "没有找到足够相关的旧聊天。不要因此编造回忆。" })
                }
            }.joinToString("\n")
            supplementalMemory = (supplementalMemory + "\n" + searchResults).trim()
            searchRound++
            completion = requestAgent(
                agent = agent,
                conversation = conversation,
                allAgents = allAgents,
                apiKey = apiKey,
                remaining = remaining,
                userParticipated = userParticipated,
                supplementalMemory = supplementalMemory,
                proactiveTurn = proactiveTurn,
                explicitlyMentioned = explicitlyMentioned,
                allowTools = allowTools,
            )
        }
        val toolResults = completion.toolCalls
            .filterNot { it.name == MEMORY_SEARCH_TOOL }
            .filter { call -> call.name == AGENT_MEMORY_TOOL || (allowTools && agent.id == PRIMARY_AGENT_ID) }
            .take(MAX_TOOL_CALLS)
            .map { call -> toolExecutor.execute(call, callerAgentId = agent.id) }
        val parsed = AgentTurnParser.parse(completion.text, settingsRepository.settings.first().userName)
        val verifiedResults = buildList {
            addAll(toolResults)
            if (toolResults.none { it.success } && VerifiedToolClaimPolicy.claimsLocalWriteSucceeded(parsed.text)) {
                add(ToolExecution(null, false, "App 未收到成功的本地工具调用；上方自然语言不代表日程或记录已经写入"))
            }
        }
        val settings = settingsRepository.settings.first()
        val preferences = ChatReplyPreferencesCodec.decode(settings.chatReplyPreferencesJson)
        val maxReplyCharacters = when (conversation.type) {
            ConversationType.DIRECT -> preferences.privateLimit(agent.id)
            ConversationType.GROUP -> preferences.groupLimit(conversation.id, agent.id)
        }
        val replies = AgentMessageSplitter.split(parsed.text, maxReplyCharacters, conversation.type)
        return AgentReplyAttempt(
            decision = if (replies.isNotEmpty() || verifiedResults.isNotEmpty()) AgentTurnDecision.REPLY else parsed.decision,
            replies = replies,
            mentionsUser = parsed.mentionsUser,
            toolResults = verifiedResults,
        )
    }

    private suspend fun saveAgentReplies(
        conversationId: String,
        agentId: String,
        turn: AgentReplyAttempt,
        sessionId: String? = null,
        userParticipated: Boolean,
        maxMessages: Int = Int.MAX_VALUE,
    ): Int {
        val selectedReplies = turn.replies.take(maxMessages.coerceAtLeast(0))
        selectedReplies.forEachIndexed { index, reply ->
            repository.saveConversationMessage(
                ConversationMessage(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    senderKind = SenderKind.AGENT,
                    senderId = agentId,
                    text = reply,
                    createdAt = LocalDateTime.now(),
                    sessionId = sessionId,
                    mentionsUser = turn.mentionsUser && index == 0,
                    userParticipated = userParticipated,
                ),
            )
            if (index < selectedReplies.lastIndex) delay(Random.nextLong(MIN_BUBBLE_DELAY_MILLIS, MAX_BUBBLE_DELAY_MILLIS))
        }
        turn.toolResults.forEach { result ->
            repository.saveConversationMessage(
                ConversationMessage(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    senderKind = SenderKind.SYSTEM,
                    senderId = null,
                    text = if (result.success) result.message else "未执行：${result.message}",
                    createdAt = LocalDateTime.now(),
                    sessionId = sessionId,
                    userParticipated = userParticipated,
                ),
            )
        }
        return selectedReplies.size
    }

    suspend fun runDueAutonomous(now: LocalDateTime = LocalDateTime.now()): Int {
        val settings = settingsRepository.settings.first()
        if (!settings.proactiveChatEnabled) return 0
        var generated = 0
        repository.getProactiveCandidates(now).forEach { conversation ->
            if (!conversation.proactiveEnabled) return@forEach
            generated += when (conversation.type) {
                ConversationType.DIRECT -> runDirectProactiveTurn(conversation, now)
                ConversationType.GROUP -> runAutonomousSession(conversation, now)
            }
        }
        return generated
    }

    private suspend fun runDirectProactiveTurn(
        conversation: Conversation,
        now: LocalDateTime,
    ): Int {
        val agent = repository.getConversationAgents(conversation.id).firstOrNull { it.enabled }
        val key = agent?.let { secretStore.readApiKey(it.id) }.orEmpty()
        if (agent == null || key.isBlank()) {
            repository.scheduleNextProactive(conversation.id, nextEligibleAt(conversation, now))
            return 0
        }
        val result = requestTurn(
            agent = agent,
            conversation = conversation,
            allAgents = listOf(agent),
            apiKey = key,
            userParticipated = false,
            proactiveTurn = true,
            allowTools = false,
        )
        val saved = if (result.decision == AgentTurnDecision.REPLY) {
            saveAgentReplies(
                conversationId = conversation.id,
                agentId = agent.id,
                turn = result,
                userParticipated = false,
            )
        } else 0
        repository.scheduleNextProactive(conversation.id, nextEligibleAt(conversation, LocalDateTime.now()))
        return saved
    }

    suspend fun runAutonomousSession(
        conversation: Conversation,
        now: LocalDateTime = LocalDateTime.now(),
    ): Int {
        val agents = repository.getConversationAgents(conversation.id).filter { it.enabled }
        if (agents.isEmpty()) {
            repository.scheduleNextProactive(conversation.id, nextEligibleAt(conversation, now))
            return 0
        }
        val budget = conversation.maxAutonomousMessages.coerceIn(1, 20)
        var session = AutonomousSession(
            id = "autonomous-${UUID.randomUUID()}",
            conversationId = conversation.id,
            trigger = AutonomousTrigger.BACKGROUND,
            maxMessages = budget,
            usedMessages = 0,
            consecutivePasses = 0,
            userParticipated = false,
            status = AutonomousSessionStatus.RUNNING,
            startedAt = now,
        )
        repository.saveAutonomousSession(session)
        var lastAgentId: String? = null
        var attempts = 0
        val maxAttempts = budget + agents.size * 2
        try {
            while (session.remainingMessages > 0 && session.consecutivePasses < MAX_CONSECUTIVE_PASSES && attempts < maxAttempts) {
            val agent = ConversationTurnPolicy.nextRandomCandidate(agents, lastAgentId)
            attempts++
            val key = secretStore.readApiKey(agent.id)
            if (key.isBlank()) {
                session = session.copy(consecutivePasses = session.consecutivePasses + 1)
                repository.saveAutonomousSession(session)
                continue
            }
            lastAgentId = agent.id
            val attempted = runCatching {
                requestTurn(
                    agent = agent,
                    conversation = conversation,
                    allAgents = agents,
                    apiKey = key,
                    remaining = session.remainingMessages,
                    userParticipated = false,
                    proactiveTurn = session.usedMessages == 0,
                    allowTools = false,
                )
            }
            if (attempted.isFailure) {
                attempted.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                session = session.copy(consecutivePasses = session.consecutivePasses + 1)
                repository.saveAutonomousSession(session)
                continue
            }
            val result = attempted.getOrThrow()
            when (result.decision) {
                AgentTurnDecision.PASS -> session = session.copy(consecutivePasses = session.consecutivePasses + 1)
                AgentTurnDecision.END -> break
                AgentTurnDecision.REPLY -> {
                    if (result.replies.isEmpty()) {
                        session = session.copy(consecutivePasses = session.consecutivePasses + 1)
                    } else {
                        val saved = saveAgentReplies(
                            conversationId = conversation.id,
                            agentId = agent.id,
                            turn = result,
                            sessionId = session.id,
                            userParticipated = false,
                            maxMessages = session.remainingMessages,
                        )
                        session = session.copy(usedMessages = session.usedMessages + saved, consecutivePasses = 0)
                    }
                }
            }
                repository.saveAutonomousSession(session)
            }
        } catch (error: CancellationException) {
            withContext(NonCancellable) {
                repository.saveAutonomousSession(
                    session.copy(status = AutonomousSessionStatus.FINISHED, endedAt = LocalDateTime.now()),
                )
            }
            throw error
        }
        session = session.copy(status = AutonomousSessionStatus.FINISHED, endedAt = LocalDateTime.now())
        repository.saveAutonomousSession(session)
        repository.scheduleNextProactive(conversation.id, nextEligibleAt(conversation, LocalDateTime.now()))
        return session.usedMessages
    }

    private suspend fun requestAgent(
        agent: AgentProfile,
        conversation: Conversation,
        allAgents: List<AgentProfile>,
        apiKey: String,
        remaining: Int? = null,
        userParticipated: Boolean,
        supplementalMemory: String = "",
        proactiveTurn: Boolean = false,
        explicitlyMentioned: Boolean = false,
        allowTools: Boolean,
    ): AiCompletion {
        val settings = settingsRepository.settings.first()
        val officialDeepSeekLargeContext = agent.baseUrl.contains("api.deepseek.com", ignoreCase = true) &&
            agent.model.startsWith("deepseek-", ignoreCase = true)
        val preferences = ChatReplyPreferencesCodec.decode(settings.chatReplyPreferencesJson)
        val maxReplyCharacters = when (conversation.type) {
            ConversationType.DIRECT -> preferences.privateLimit(agent.id)
            ConversationType.GROUP -> preferences.groupLimit(conversation.id, agent.id)
        }
        val currentTime = ZonedDateTime.now()
        val promptContext = ConversationPromptContext(
                userName = settings.userName,
                conversationTitle = conversation.title,
                conversationType = conversation.type,
                memberNames = allAgents.map { it.name },
                remainingAutonomousMessages = remaining,
                userParticipated = userParticipated,
                proactiveTurn = proactiveTurn,
                explicitlyMentioned = explicitlyMentioned,
                maxReplyCharacters = maxReplyCharacters,
                currentDateTime = currentTime.toLocalDateTime(),
                timeZoneId = currentTime.zone.id,
            )
        val prompt = PromptComposer.composeStable(agent)
        val conversationPrompt = PromptComposer.composeConversation(agent, promptContext)
        val runtimePrompt = PromptComposer.composeRuntime(agent, promptContext)
        val config = agent.toRuntimeConfig(prompt).copy(
            canUseLocalTools = allowTools && agent.id == PRIMARY_AGENT_ID,
            canSearchChatHistory = true,
            canUseAgentMemoryTools = true,
        )
        val stableLocalContext = buildString {
            val roleMemories = repository.agentMemoryContext(
                agentId = agent.id,
                maxCharacters = if (officialDeepSeekLargeContext) 24_000 else 12_000,
            )
            if (roleMemories.isNotBlank()) {
                appendLine("[当前角色自己的记忆库；内容可由用户查看和修改]")
                appendLine(roleMemories)
            }
            if (agent.id == PRIMARY_AGENT_ID) {
                if (isNotEmpty()) appendLine()
                append(repository.contextForAi(if (officialDeepSeekLargeContext) 90_000 else 35_000))
            }
        }
        val dynamicMemory = buildString {
            if (supplementalMemory.isNotBlank()) {
                appendLine()
                appendLine("[该角色按需发起的聊天历史检索结果]")
                append(supplementalMemory)
            }
        }
        return client.completeAgent(
            config = config,
            apiKey = apiKey,
            history = repository.getConversationHistory(conversation.id),
            agentNames = allAgents.associate { it.id to it.name },
            localContext = stableLocalContext,
            conversationContext = conversationPrompt,
            runtimeContext = buildString {
                append(runtimePrompt)
                if (dynamicMemory.isNotBlank()) {
                    appendLine()
                    appendLine(dynamicMemory)
                }
            },
        )
    }

    private data class AgentReplyAttempt(
        val decision: AgentTurnDecision,
        val replies: List<String>,
        val mentionsUser: Boolean,
        val toolResults: List<ToolExecution> = emptyList(),
    )

    private fun nextEligibleAt(conversation: Conversation, from: LocalDateTime): LocalDateTime {
        val minimum = conversation.minimumSilenceMinutes.coerceAtLeast(120)
        return from.plusMinutes(minimum.toLong())
    }

    private companion object {
        const val MEMORY_SEARCH_TOOL = "search_chat_history"
        const val AGENT_MEMORY_TOOL = "save_agent_memory"
        const val MAX_TOOL_CALLS = 4
        const val MAX_MEMORY_SEARCH_ROUNDS = 2
        const val MAX_CONSECUTIVE_PASSES = 3
        const val USER_MESSAGE_SETTLE_MILLIS = 650L
        const val MIN_BUBBLE_DELAY_MILLIS = 180L
        const val MAX_BUBBLE_DELAY_MILLIS = 520L
    }
}

internal object VerifiedToolClaimPolicy {
    private val successClaims = listOf(
        Regex("(已|已经)(加入|添加|创建|写入|保存).{0,8}(日历|日程|备忘|日记|记录)"),
        Regex("(日历|日程|备忘|日记|记录).{0,8}(已|已经)(加入|添加|创建|写入|保存)"),
    )

    fun claimsLocalWriteSucceeded(text: String): Boolean = successClaims.any { it.containsMatchIn(text) }
}
