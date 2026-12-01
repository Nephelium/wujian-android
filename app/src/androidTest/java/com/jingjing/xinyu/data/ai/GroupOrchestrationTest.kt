package com.jingjing.xinyu.data.ai

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jingjing.xinyu.data.WujianRepository
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.settings.*
import com.jingjing.xinyu.domain.chat.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.util.UUID

/** Real Room + prompts + orchestration, with an offline model. No keys are read or written. */
@RunWith(AndroidJUnit4::class)
class GroupOrchestrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: WujianDatabase
    private lateinit var repo: WujianRepository
    private lateinit var settings: SettingsRepository
    private lateinit var originalSettings: AppSettings
    private val now = LocalDateTime.now()
    private val members = (1..4).map { index ->
        AgentProfile("offline-$index", "成员$index", provider = AiProvider.DEEPSEEK,
            baseUrl = "https://offline.invalid", model = "offline", personaPrompt = "简短参与讨论",
            createdAt = now, updatedAt = now)
    }
    private lateinit var group: Conversation

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, WujianDatabase::class.java).build()
        repo = WujianRepository(db)
        settings = SettingsRepository(context)
        originalSettings = settings.settings.first()
        settings.replace(AppSettings(proactiveChatEnabled = false))
        members.forEach { repo.saveAgent(it) }
        group = Conversation("test-${UUID.randomUUID()}", ConversationType.GROUP, "离线群聊", "", false,
            120, 6, now.minusDays(10), now.minusDays(1), now.minusDays(10))
        repo.saveConversation(group, members.map { it.id })
    }

    @After fun finish() = runBlocking {
        settings.replace(originalSettings)
        db.close()
    }

    private data class Request(val agentId: String, val history: List<ConversationMessage>, val runtime: String)
    private fun orchestrator(complete: suspend (Request) -> AiCompletion): ConversationOrchestrator {
        val fake = object : AgentCompletionClient {
            override suspend fun completeAgent(config: AgentRuntimeConfig, apiKey: String,
                history: List<ConversationMessage>, agentNames: Map<String, String>, userName: String,
                localContext: String, conversationContext: String, runtimeContext: String): AiCompletion {
                assertEquals("offline-placeholder", apiKey)
                return complete(Request(config.agentId, history, runtimeContext))
            }
        }
        return ConversationOrchestrator(repo, settings, SecretStore(context), fake, AiToolExecutor(repo)) { "offline-placeholder" }
    }
    private fun text(value: String) = AiCompletion(value, emptyList())

    @Test fun retryUsesPersistedMentionAndPrivateGroupDoesNotCountForPrimaryJournal() = runBlocking {
        val called = mutableListOf<String>()
        val engine = orchestrator { request ->
            called += request.agentId
            if (called.size == 1) error("offline failure")
            text("回答点名")
        }
        assertTrue(runCatching { engine.sendUserMessage(group.id, "@成员2 你怎么看") }.isFailure)
        val user = repo.getConversationHistory(group.id).single()
        engine.sendUserMessage(group.id, "", retryOnly = true, retryMessageId = user.id)
        assertEquals(listOf(members[1].id, members[1].id), called)
        assertEquals(1, repo.getConversationHistory(group.id).count { it.senderKind == SenderKind.USER })
        assertEquals(0, repo.journalMaterialCount(now.toLocalDate().minusDays(1), now.toLocalDate()))
        val summary = db.chatMessageDao().observeSummaries().first().single { it.conversationId == group.id }
        assertEquals(members[1].id, summary.agentId)
    }

    @Test fun endFromFirstRoleStillLetsAllOtherRolesReply() = runBlocking {
        val seen = mutableListOf<Request>()
        val engine = orchestrator { request ->
            seen += request
            text(when {
                seen.size == 1 -> "< END >。"
                seen.size <= 4 -> "不同角度 ${seen.size}[[MSG]]还有半句"
                else -> "< PASS >。"
            })
        }
        val result = withTimeout(30000) { engine.sendUserMessage(group.id, "大家各自怎么看") }
        assertEquals(3, result.replyCount)
        assertEquals(members.map { it.id }.toSet(), seen.take(4).map { it.agentId }.toSet())
        assertTrue(seen[3].history.any { it.senderKind == SenderKind.AGENT })
        val replies = repo.getConversationHistory(group.id).filter { it.senderKind == SenderKind.AGENT }
        assertEquals(3, replies.size)
        assertTrue(replies.all { it.text.contains("还有半句") })
        assertFalse(replies.any { it.text.contains("< END") || it.text.contains("< PASS") })
        assertTrue(engine.diagnostics.snapshots.value[group.id]!!.any { it.kind == ChatTraceKind.END })
    }

    @Test fun exhaustedBudgetGetsOnlyOneOptionalClosingMessage() = runBlocking {
        group = group.copy(maxAutonomousMessages = 1)
        repo.saveConversation(group, members.map { it.id })
        var requests = 0
        val engine = orchestrator { request ->
            requests++
            text(if (request.runtime.contains("额外的收束位")) "就把这个话题放在这里。" else "一条[[MSG]]两条[[MSG]]三条")
        }
        val result = withTimeout(15000) { engine.sendUserMessage(group.id, "聊聊") }
        assertEquals(2, result.replyCount)
        assertEquals(2, requests)
        assertEquals(2, repo.getConversationHistory(group.id).count { it.senderKind == SenderKind.AGENT })
    }

    @Test fun allPassingMembersStopWithoutForcedClosingOrRandomRetries() = runBlocking {
        val seen = mutableSetOf<String>()
        val engine = orchestrator { request -> seen += request.agentId; text("<PASS>。") }
        assertEquals(0, engine.sendUserMessage(group.id, "大家好").replyCount)
        assertEquals(4, seen.size)
        assertEquals(4, engine.diagnostics.snapshots.value[group.id]!!.count { it.kind == ChatTraceKind.PASS })
    }

    @Test fun explicitMentionStillRequestsOnlyNamedMember() = runBlocking {
        val seen = mutableListOf<String>()
        val engine = orchestrator { request -> seen += request.agentId; text("接到了") }
        engine.sendUserMessage(group.id, "@成员2你怎么看")
        assertEquals(listOf("offline-2"), seen)
    }

    @Test fun manualOpeningWorksWithAutomaticSwitchOffAndKeepsItOff() = runBlocking {
        val seen = mutableListOf<Request>()
        val engine = orchestrator { request ->
            seen += request
            text(if (seen.size == 1) "一个词换个语气，就像换了颜色。" else "<END>")
        }
        assertEquals(1, withTimeout(15000) { engine.tryProactiveNow(group.id) })
        assertTrue(seen.first().runtime.contains("本次可选话题方向"))
        assertTrue(seen.first().runtime.contains("不输出 PASS 或 END"))
        assertFalse(settings.settings.first().proactiveChatEnabled)
        assertFalse(repo.getConversation(group.id)!!.proactiveEnabled)
        assertTrue(repo.getConversationHistory(group.id).all { it.senderKind != SenderKind.USER && !it.userParticipated })
    }

    @Test fun newUserMessageCancelsProactiveRequestBeforeItCanPersistAReply() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val engine = orchestrator { request ->
            if (request.runtime.contains("本次由你负责开场")) {
                started.complete(Unit)
                try { awaitCancellation() } finally { cancelled.complete(Unit) }
            }
            text("<PASS>")
        }
        val proactive = async { engine.tryProactiveNow(group.id) }
        withTimeout(5000) { started.await() }
        withTimeout(10000) { engine.sendUserMessage(group.id, "先听这句新消息") }
        withTimeout(3000) { cancelled.await(); proactive.await() }
        val history = repo.getConversationHistory(group.id)
        assertEquals(1, history.size)
        assertEquals("先听这句新消息", history.single().text)
        assertTrue(engine.activeConversationIds.value.isEmpty())
    }

    @Test fun failedFirstRoleDoesNotPreventOthersFromSpeaking() = runBlocking {
        var calls = 0
        val engine = orchestrator {
            calls++
            if (calls == 1) error("offline failure")
            text(if (calls == 2) "这位还有话说" else "<END>")
        }
        assertEquals(1, withTimeout(15000) { engine.sendUserMessage(group.id, "继续") }.replyCount)
        assertTrue(engine.diagnostics.snapshots.value[group.id]!!.any { it.kind == ChatTraceKind.REQUEST_FAILED })
    }

    @Test fun automaticGenerationHonorsSwitchThenCallsNotificationHookOncePerConversation() = runBlocking {
        group = group.copy(proactiveEnabled = true)
        repo.saveConversation(group, members.map { it.id })
        repo.saveConversationMessage(ConversationMessage("earlier-user", group.id, SenderKind.USER, null,
            "此前的聊天", now.minusDays(2), userParticipated = true))
        repo.scheduleNextProactive(group.id, now.minusDays(1))
        var calls = 0
        var notices = 0
        val engine = orchestrator { calls++; text(if (calls == 1) "来聊一句词语的颜色。" else "<END>") }
        assertEquals(0, engine.runDueAutonomous(now) { notices++ })
        assertEquals(0, calls)
        assertEquals(0, notices)
        settings.update { it.copy(proactiveChatEnabled = true, quietHoursEnabled = false, adaptiveProactiveEnabled = false) }
        assertEquals(1, withTimeout(15000) { engine.runDueAutonomous(now) { notices++ } })
        assertEquals(1, notices)
        assertEquals(4, calls)
        assertFalse(repo.getConversationHistory(group.id).last().userParticipated)
    }
}
