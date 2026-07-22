package com.jingjing.xinyu.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector

sealed class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector? = null,
) {
    data object Home : AppDestination("home", "此刻", Icons.Filled.Home)
    data object Entries : AppDestination("entries", "记录", Icons.Filled.Edit)
    data object Calendar : AppDestination("calendar", "日历", Icons.Filled.DateRange)
    data object AiCompanion : AppDestination("companion", "陪伴", Icons.Filled.Person)
    data object Conversation : AppDestination("conversation/{conversationId}", "对话") {
        fun createRoute(conversationId: String): String = "conversation/$conversationId"
    }
    data object JournalEditor : AppDestination("journal_editor?entryId={entryId}&kind={kind}", "写记录") {
        fun createRoute(entryId: String?, kind: String? = null): String {
            val parameters = buildList {
                if (!entryId.isNullOrBlank()) add("entryId=$entryId")
                if (!kind.isNullOrBlank()) add("kind=$kind")
            }
            return if (parameters.isEmpty()) "journal_editor" else "journal_editor?${parameters.joinToString("&")}" 
        }
    }
    data object Settings : AppDestination("settings", "设置")
    data object AgentMemory : AppDestination("agent_memory?agentId={agentId}", "记忆库") {
        fun createRoute(agentId: String? = null): String =
            if (agentId.isNullOrBlank()) "agent_memory" else "agent_memory?agentId=$agentId"
    }

}

val bottomDestinations: List<AppDestination>
    get() = listOf(
        AppDestination.Home,
        AppDestination.Entries,
        AppDestination.Calendar,
        AppDestination.AiCompanion,
    )
