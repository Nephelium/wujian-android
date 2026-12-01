package com.jingjing.xinyu.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID

@Entity(
    tableName = "entries",
    indices = [Index("logicalDate"), Index("updatedAt")],
)
data class EntryEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val title: String,
    val documentJson: String,
    val plainText: String,
    val logicalDate: String,
    val updatedAt: String,
    val tagsJson: String,
    val revision: Int,
    val isAiDraft: Boolean,
    val attachmentPathsJson: String,
    @ColumnInfo(defaultValue = "'USER'") val origin: String = "USER",
)

@Entity(tableName = "journal_periods", primaryKeys = ["endDate", "weekly"])
data class JournalPeriodEntity(val endDate: String, val weekly: Boolean)

@Entity(tableName = "daily_states")
data class DailyStateEntity(
    @PrimaryKey val date: String,
    val mood: Int,
    val energy: Int,
    val stress: Int,
    val social: Int,
    val sleep: Int,
    val source: String,
    val confidence: Float?,
    val note: String,
)

@Entity(
    tableName = "calendar_items",
    indices = [Index("startsAt")],
)
data class CalendarItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val startsAt: String,
    val durationMinutes: Int,
    val accent: Long,
    val isCompleted: Boolean,
)

@Entity(
    tableName = "chat_messages",
    indices = [
        Index("createdAt"),
        Index(value = ["conversationId", "createdAt"]),
        Index(value = ["mentionsUser", "readAt"]),
    ],
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val speaker: String,
    val text: String,
    val createdAt: String,
    val attachmentPathsJson: String,
    val status: String,
    @ColumnInfo(defaultValue = "'conversation-qiuye-main'")
    val conversationId: String = PRIMARY_CONVERSATION_ID,
    @ColumnInfo(defaultValue = "'USER'")
    val senderKind: String = "USER",
    @ColumnInfo(defaultValue = "NULL")
    val agentId: String? = null,
    @ColumnInfo(defaultValue = "NULL")
    val sessionId: String? = null,
    @ColumnInfo(defaultValue = "0")
    val mentionsUser: Boolean = false,
    @ColumnInfo(defaultValue = "NULL")
    val readAt: String? = null,
    @ColumnInfo(defaultValue = "0")
    val userParticipated: Boolean = false,
)

@Entity(
    tableName = "agents",
    indices = [Index("role"), Index("updatedAt")],
)
data class AgentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarPath: String,
    val provider: String,
    val baseUrl: String,
    val model: String,
    val personaPrompt: String,
    val role: String,
    val enabled: Boolean,
    val createdAt: String,
    val updatedAt: String,
)

@Entity(
    tableName = "agent_memories",
    indices = [Index("agentId"), Index("updatedAt")],
)
data class AgentMemoryEntity(
    @PrimaryKey val id: String,
    val agentId: String,
    val content: String,
    val category: String,
    val importance: Int,
    val source: String,
    val createdAt: String,
    val updatedAt: String,
)

@Entity(
    tableName = "conversations",
    indices = [Index("type"), Index("lastActivityAt"), Index("nextProactiveAt")],
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val backgroundKey: String,
    val proactiveEnabled: Boolean,
    val minimumSilenceMinutes: Int,
    val maxAutonomousMessages: Int,
    val lastActivityAt: String,
    val nextProactiveAt: String,
    val createdAt: String,
    val isPinned: Boolean,
)

@Entity(
    tableName = "conversation_members",
    primaryKeys = ["conversationId", "agentId"],
    indices = [Index("agentId")],
)
data class ConversationMemberEntity(
    val conversationId: String,
    val agentId: String,
    val sortOrder: Int,
    val joinedAt: String,
)

@Entity(
    tableName = "autonomous_sessions",
    indices = [Index("conversationId"), Index("status"), Index("startedAt")],
)
data class AutonomousSessionEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val trigger: String,
    val maxMessages: Int,
    val usedMessages: Int,
    val consecutivePasses: Int,
    val userParticipated: Boolean,
    val status: String,
    val startedAt: String,
    val endedAt: String?,
)

@Entity(
    tableName = "attachments",
    indices = [Index("ownerType", "ownerId")],
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val ownerType: String,
    val ownerId: String,
    val localPath: String,
    val mimeType: String,
    val displayName: String,
    val createdAt: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "ai_action_logs",
    indices = [Index("createdAt")],
)
data class AiActionLogEntity(
    @PrimaryKey val id: String,
    val callId: String,
    val toolName: String,
    val reason: String,
    val targetId: String?,
    val beforeJson: String?,
    val afterJson: String?,
    val status: String,
    val createdAt: String,
    val undoneAt: String?,
)
