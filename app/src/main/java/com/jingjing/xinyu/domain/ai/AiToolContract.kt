package com.jingjing.xinyu.domain.ai

import java.time.LocalDateTime
import java.time.LocalDate

sealed interface AiToolCall {
    val callId: String
    val reason: String
    val requiresConfirmation: Boolean
    val isReversible: Boolean

    data class CreateEntry(
        override val callId: String,
        val kind: String,
        val title: String,
        val plainText: String,
        override val reason: String,
    ) : AiToolCall {
        override val requiresConfirmation: Boolean = false
        override val isReversible: Boolean = true
    }

    data class UpdateEntry(
        override val callId: String,
        val entryId: String,
        val expectedRevision: Int,
        val changes: Map<String, String>,
        override val reason: String,
    ) : AiToolCall {
        init {
            require(entryId.isNotBlank()) { "entryId cannot be blank" }
            require(expectedRevision >= 0) { "expectedRevision cannot be negative" }
            require(changes.isNotEmpty()) { "changes cannot be empty" }
        }

        override val requiresConfirmation: Boolean = false
        override val isReversible: Boolean = true
    }

    data class DeleteEntry(
        override val callId: String,
        val entryId: String,
        override val reason: String,
    ) : AiToolCall {
        override val requiresConfirmation: Boolean = true
        override val isReversible: Boolean = true
    }

    data class CreateCalendarEvent(
        override val callId: String,
        val title: String,
        val startsAt: LocalDateTime,
        val durationMinutes: Int,
        override val reason: String,
    ) : AiToolCall {
        init {
            require(durationMinutes > 0) { "durationMinutes must be positive" }
        }

        override val requiresConfirmation: Boolean = false
        override val isReversible: Boolean = true
    }

    data class SaveDailyState(
        override val callId: String,
        val date: LocalDate,
        val mood: Int,
        val energy: Int,
        val stress: Int,
        val social: Int,
        override val reason: String,
    ) : AiToolCall {
        init {
            require(mood in -3..3)
            require(energy in 0..5)
            require(stress in 0..5)
            require(social in 0..5)
        }

        override val requiresConfirmation: Boolean = false
        override val isReversible: Boolean = true
    }
}

data class AiToolExecutionResult(
    val callId: String,
    val success: Boolean,
    val message: String,
    val undoToken: String? = null,
)
