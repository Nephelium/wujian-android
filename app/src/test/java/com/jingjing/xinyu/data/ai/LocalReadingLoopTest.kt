package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.domain.ai.AiContextBudget
import com.jingjing.xinyu.domain.ai.LocalContextBudget
import com.jingjing.xinyu.domain.chat.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class LocalReadingLoopTest {
    private fun call(name: String) = ParsedToolCall("read-test", name, JSONObject())

    @Test fun searchThenReadReturnsActualBodyToNextCompletion() = runBlocking {
        var completions = 0
        val readNames = mutableListOf<String>()
        val result = ReadOnlyContextLoop.run(AiCompletion("", listOf(call(LocalEntryReader.SEARCH))), read = {
            readNames += it.name
            if (it.name == LocalEntryReader.SEARCH) "entry_id=journal-7" else "日记原文：教室里有十七个人"
        }, complete = { context, _ ->
            completions++
            if (completions == 1) {
                assertTrue(context.contains("entry_id=journal-7"))
                AiCompletion("", listOf(call(LocalEntryReader.READ)))
            } else {
                assertTrue(context.contains("教室里有十七个人"))
                AiCompletion("读到了真实日记", emptyList())
            }
        })
        assertEquals(listOf(LocalEntryReader.SEARCH, LocalEntryReader.READ), readNames)
        assertEquals(2, completions)
        assertEquals("读到了真实日记", result.text)
    }

    @Test fun repeatedReadsAreBoundedAndNewestResultsReplaceOldExcerpts() = runBlocking {
        var count = 0
        val enabled = mutableListOf<Boolean>()
        val request = AiCompletion("", listOf(call(LocalEntryReader.READ)))
        ReadOnlyContextLoop.run(request, maxContextCharacters = 1200, read = { "page-${++count}:" + "x".repeat(3000) }, complete = { context, allow ->
            assertTrue(context.length <= 1200)
            assertTrue(context.contains("page-$count:"))
            if (count > 1) assertFalse(context.contains("page-${count - 1}:"))
            enabled += allow
            request
        })
        assertEquals(4, count)
        assertEquals(listOf(true, true, true, false), enabled)
    }

    @Test fun diaryReadsCanBeEnabledWithoutAnyWriteTools() {
        val tools = OpenAiCompatibleClient().toolDefinitions(false, false, false, true)
        val names = (0 until tools.length()).map { tools.getJSONObject(it).getJSONObject("function").getString("name") }.toSet()
        assertEquals(LocalEntryReader.TOOL_NAMES, names)
        assertEquals(0, OpenAiCompatibleClient().toolDefinitions(false, false, false, false).length())
        assertThrows(IllegalArgumentException::class.java) {
            AppSettings().toPrimaryRuntimeConfig().copy(agentId = "other-role", canUseLocalTools = false, canReadLocalEntries = true).validated()
        }
    }

    @Test fun userBudgetLimitsHistoryEvenForLargeDeepSeekModels() {
        val budget = AiContextBudget()
        assertEquals(12000, budget.total)
        assertEquals(budget.total, budget.history + budget.memories + budget.references)
        val config = AppSettings().toPrimaryRuntimeConfig()
        val history = (0..40).map { ConversationMessage("m$it", PRIMARY_CONVERSATION_ID, SenderKind.USER, null,
            "message-$it " + "x".repeat(1000), LocalDateTime.of(2026,9,9,12,0).plusMinutes(it.toLong())) }
        val messages = OpenAiCompatibleClient().buildAgentMessages(config, history, emptyMap(), "测试用户")
        val text = messages.toString()
        assertTrue(text.contains("message-40"))
        assertFalse(text.contains("message-0 "))
        val userContentLength = (0 until messages.length()).map { messages.getJSONObject(it) }
            .filter { it.getString("role") == "user" }.sumOf { it.getString("content").length }
        assertTrue(userContentLength <= budget.history)
    }

    @Test fun longAiDraftCannotEvictJournalNotesIdeasOrCalendar() {
        val text = LocalContextBudget.compose(entries = listOf("id=draft\n" + "草稿".repeat(20000)),
            journals = listOf("id=journal\n真实日记"), notes = listOf("id=note\n随手记"), ideas = listOf("id=idea\n灵感"),
            states = emptyList(), events = listOf("id=calendar\n行程"), maxCharacters = 6000)
        listOf("id=journal", "id=note", "id=idea", "id=calendar").forEach { assertTrue(text.contains(it)) }
        assertTrue(text.length <= 6000)
    }
}
