package com.jingjing.xinyu.domain.model

import java.time.LocalDate
import java.time.LocalDateTime

enum class EntryKind {
    NOTE,
    JOURNAL,
    IDEA,
    WISH,
}

data class Entry(
    val id: String,
    val kind: EntryKind,
    val title: String,
    val plainText: String,
    val logicalDate: LocalDate,
    val updatedAt: LocalDateTime,
    val tags: List<String> = emptyList(),
    val revision: Int = 0,
    val isAiDraft: Boolean = false,
    val documentJson: String = "",
    val attachmentPaths: List<String> = emptyList(),
    val origin: String = "USER",
)

data class DailyState(
    val date: LocalDate,
    val mood: Int,
    val energy: Int,
    val stress: Int,
    val social: Int,
    val sleep: Int,
    val source: StateSource,
    val confidence: Float? = null,
    val note: String = "",
) {
    init {
        require(mood in -3..3) { "mood must be between -3 and 3" }
        require(energy in 0..5) { "energy must be between 0 and 5" }
        require(stress in 0..5) { "stress must be between 0 and 5" }
        require(social in 0..5) { "social must be between 0 and 5" }
        require(sleep in 0..5) { "sleep must be between 0 and 5" }
        require(confidence == null || confidence in 0f..1f) {
            "confidence must be between 0 and 1"
        }
    }
}

enum class StateSource {
    DEMO,
    SELF,
    AI_INFERRED,
    MIXED,
}

data class CalendarItem(
    val id: String,
    val title: String,
    val startsAt: LocalDateTime,
    val accent: Long,
    val durationMinutes: Int = 60,
    val isCompleted: Boolean = false,
)

enum class AgentMemoryCategory {
    FACT,
    PREFERENCE,
    REMINDER,
    MOMENT,
    OTHER,
}

enum class AgentMemorySource {
    USER,
    AGENT,
}

data class AgentMemory(
    val id: String,
    val agentId: String,
    val content: String,
    val category: AgentMemoryCategory,
    val importance: Int,
    val source: AgentMemorySource,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
) {
    init {
        require(agentId.isNotBlank()) { "agentId must not be blank" }
        require(content.isNotBlank()) { "memory content must not be blank" }
        require(importance in 1..5) { "importance must be between 1 and 5" }
    }
}

enum class Speaker {
    USER,
    COMPANION,
}

data class ChatMessage(
    val id: String,
    val speaker: Speaker,
    val text: String,
    val createdAt: LocalDateTime,
    val attachmentPaths: List<String> = emptyList(),
    val status: MessageStatus = MessageStatus.SENT,
)

enum class MessageStatus {
    SENDING,
    SENT,
    FAILED,
}

data class MemoryReference(
    val entryId: String,
    val title: String,
    val date: LocalDate,
    val excerpt: String,
)

data class AiActionRecord(
    val id: String,
    val callId: String,
    val toolName: String,
    val reason: String,
    val targetId: String?,
    val status: String,
    val createdAt: LocalDateTime,
    val undoneAt: LocalDateTime?,
)
