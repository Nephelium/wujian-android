package com.jingjing.xinyu.domain.chat

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDateTime

enum class ChatTraceKind {
    STARTED, REPLY, PASS, END, MISSING_KEY, REQUEST_FAILED, FINISHED, CANCELLED,
    DISABLED, QUIET_HOURS, NETWORK, CHARGING, COOLDOWN, BUSY,
}

data class ChatTraceEvent(
    val at: LocalDateTime,
    val kind: ChatTraceKind,
    val agentName: String = "",
    val count: Int = 0,
)

/** Process-local, bounded diagnostics. Never include messages, keys or server response bodies. */
class ConversationDiagnostics {
    private val events = MutableStateFlow<Map<String, List<ChatTraceEvent>>>(emptyMap())
    val snapshots = events.asStateFlow()

    fun record(conversationId: String, kind: ChatTraceKind, agentName: String = "", count: Int = 0) {
        val event = ChatTraceEvent(LocalDateTime.now(), kind, agentName, count)
        events.update { previous ->
            val recent = (previous[conversationId].orEmpty() + event).takeLast(80)
            (previous - conversationId).entries.toList().takeLast(49).associate { it.toPair() } + (conversationId to recent)
        }
    }
}
