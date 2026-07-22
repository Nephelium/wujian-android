package com.jingjing.xinyu.domain.chat

import com.jingjing.xinyu.data.settings.AiProvider
import java.time.LocalDateTime

const val PRIMARY_AGENT_ID: String = "agent-qiuye"
const val PRIMARY_CONVERSATION_ID: String = "conversation-qiuye-main"

enum class AgentRole {
    PRIMARY,
    STANDARD,
}

enum class ConversationType {
    DIRECT,
    GROUP,
}

enum class SenderKind {
    USER,
    AGENT,
    SYSTEM,
}

enum class AutonomousSessionStatus {
    RUNNING,
    FINISHED,
    FAILED,
}

enum class AutonomousTrigger {
    USER,
    MANUAL,
    BACKGROUND,
}

enum class AgentTurnDecision {
    REPLY,
    PASS,
    END,
}

data class AgentProfile(
    val id: String,
    val name: String,
    val avatarPath: String = "",
    val provider: AiProvider,
    val baseUrl: String,
    val model: String,
    val personaPrompt: String,
    val role: AgentRole = AgentRole.STANDARD,
    val enabled: Boolean = true,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    val isPrimary: Boolean get() = id == PRIMARY_AGENT_ID && role == AgentRole.PRIMARY
    val canUseLocalTools: Boolean get() = isPrimary
}

data class Conversation(
    val id: String,
    val type: ConversationType,
    val title: String,
    val backgroundKey: String,
    val proactiveEnabled: Boolean,
    val minimumSilenceMinutes: Int,
    val maxAutonomousMessages: Int,
    val lastActivityAt: LocalDateTime,
    val nextProactiveAt: LocalDateTime,
    val createdAt: LocalDateTime,
    val isPinned: Boolean = false,
) {
    init {
        require(minimumSilenceMinutes >= 120) { "minimum silence must be at least two hours" }
        require(AutonomyPolicy.isValidBudget(maxAutonomousMessages)) { "autonomous message budget must be 1..20" }
    }
}

data class ConversationMessage(
    val id: String,
    val conversationId: String,
    val senderKind: SenderKind,
    val senderId: String?,
    val text: String,
    val createdAt: LocalDateTime,
    val attachmentPaths: List<String> = emptyList(),
    val status: String = "SENT",
    val sessionId: String? = null,
    val mentionsUser: Boolean = false,
    val readAt: LocalDateTime? = null,
    val userParticipated: Boolean = false,
)

data class AutonomousSession(
    val id: String,
    val conversationId: String,
    val trigger: AutonomousTrigger,
    val maxMessages: Int,
    val usedMessages: Int,
    val consecutivePasses: Int,
    val userParticipated: Boolean,
    val status: AutonomousSessionStatus,
    val startedAt: LocalDateTime,
    val endedAt: LocalDateTime? = null,
) {
    val remainingMessages: Int get() = (maxMessages - usedMessages).coerceAtLeast(0)
}

data class ConversationPreview(
    val conversation: Conversation,
    val memberNames: List<String>,
    val lastMessage: ConversationMessage?,
    val unreadCount: Int,
    val mentionCount: Int,
)

data class AgentTurnResult(
    val decision: AgentTurnDecision,
    val text: String = "",
    val mentionsUser: Boolean = false,
)

