package com.jingjing.xinyu.data

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jingjing.xinyu.data.ai.AiToolExecutor
import com.jingjing.xinyu.data.ai.ParsedToolCall
import com.jingjing.xinyu.data.backup.BackupManager
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.local.toEntity
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.data.settings.SettingsRepository
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import com.jingjing.xinyu.domain.model.StateSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/** Regression tests for the 2026-11-04 code review (ADR 0022). */
@RunWith(AndroidJUnit4::class)
class ReviewFixesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: WujianDatabase
    private lateinit var repo: WujianRepository
    private lateinit var settings: SettingsRepository
    private lateinit var originalSettings: AppSettings

    @Before fun setup() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, WujianDatabase::class.java).build()
        repo = WujianRepository(db)
        settings = SettingsRepository(context)
        originalSettings = settings.settings.first()
        settings.replace(AppSettings())
        repo.ensurePrimarySocialGraph(AppSettings())
    }

    @After fun finish() = runBlocking {
        settings.replace(originalSettings)
        db.close()
    }

    @Test fun examplesAndModelNotesDoNotStartAJournalAndEditedPeriodsStayClosed() = runBlocking {
        repo.seedIfEmpty()
        repo.seedShowcaseIfMissing()
        val today = DemoContent.showcaseEntry.logicalDate
        assertEquals(0, repo.journalMaterialCount(today.minusDays(7), today))
        repo.saveEntry(null, EntryKind.NOTE, "工具备忘", RichDocument.fromPlainText("自动内容"), editedByUser = false)
        assertEquals(0, repo.journalMaterialCount(today.minusDays(7), today))
        val draft = repo.saveJournalDraftForDate(today, "初稿", "第一版")
        repo.saveEntry(draft.id, EntryKind.IDEA, "修订", RichDocument.fromPlainText("修订内容"))
        assertTrue(db.entryDao().generated(today.toString(), false))
        assertFalse(db.entryDao().generated(today.toString(), true))
        repo.deleteEntry(draft.id)
        assertTrue(db.entryDao().generated(today.toString(), false))
        val archive = File(context.cacheDir, "period-${UUID.randomUUID()}.zip")
        val manager = BackupManager(context, db, settings)
        manager.exportTo(Uri.fromFile(archive))
        db.entryDao().clearPeriods()
        manager.restore(manager.inspect(Uri.fromFile(archive)))
        assertTrue(db.entryDao().generated(today.toString(), false))
    }

    @Test fun keyRequiresTheBoundServiceAfterConfigurationRestore() = runBlocking {
        val store = com.jingjing.xinyu.data.settings.SecretStore(context)
        val id = UUID.randomUUID().toString()
        try {
            store.writeApiKey(id, "https://first.invalid/v1", "synthetic-test-value")
            assertEquals("synthetic-test-value", store.readApiKey(id, "https://FIRST.invalid:443/another"))
            for (url in listOf("https://other.invalid/v1", "https://first.invalid:8443/v1", "http://first.invalid/v1")) {
                assertEquals("", store.readApiKey(id, url))
            }
        } finally { store.clearApiKey(id) }
    }

    @Test fun restoringChangedServicesRequiresNewKeysForBothRoles() = runBlocking {
        val namespace = UUID.randomUUID().toString()
        val privateContext = object : android.content.ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int) =
                context.getSharedPreferences("$namespace-$name", mode)
        }
        val store = com.jingjing.xinyu.data.settings.SecretStore(privateContext)
        val original = "https://local-fixture.invalid/v1"
        val incoming = "https://backup-fixture.invalid/v1"
        val custom = requireNotNull(repo.getAgent(PRIMARY_AGENT_ID)).copy(
            id = "custom-fixture", name = "测试角色", role = com.jingjing.xinyu.domain.chat.AgentRole.STANDARD,
        )
        suspend fun configure(url: String) {
            settings.replace(AppSettings().copy(baseUrl = url))
            repo.ensurePrimarySocialGraph(settings.settings.first())
            repo.saveAgent(custom.copy(baseUrl = url))
        }
        configure(incoming)
        val manager = BackupManager(context, db, settings)
        val archive = Uri.fromFile(File(context.cacheDir, "service-$namespace.zip"))
        manager.exportTo(archive)
        configure(original)
        val roles = listOf(PRIMARY_AGENT_ID, custom.id)
        for (id in roles) store.writeApiKey(id, original, "offline-fixture-$id")
        val candidate = manager.inspect(archive)
        assertEquals(2, candidate.preview.changedServices.size)
        manager.restore(candidate)
        assertEquals(incoming, settings.settings.first().baseUrl)
        for (id in roles) {
            val restored = requireNotNull(repo.getAgent(id)).baseUrl
            assertEquals(incoming, restored)
            assertEquals("", store.readApiKey(id, restored))
            assertEquals("offline-fixture-$id", store.readApiKey(id, original))
        }
    }

    @Test fun tenThousandMessagesUseASummaryAndABoundedInitialWindow(): Unit = runBlocking {
        val dao = db.chatMessageDao()
        val start = LocalDateTime.of(2026, 1, 1, 12, 0)
        val messages = (0 until 10_000).map { index ->
            com.jingjing.xinyu.data.local.ChatMessageEntity(
                id = "scale-$index", speaker = "COMPANION", text = "用于回归的合成消息 ".repeat(8) + index,
                createdAt = start.plusSeconds(index.toLong()).toString(), attachmentPathsJson = "[]", status = "SENT",
                senderKind = "AGENT", agentId = PRIMARY_AGENT_ID,
            )
        }
        dao.upsertAll(messages)
        val fullMs = kotlin.system.measureTimeMillis { assertEquals(10000, dao.getByConversation(PRIMARY_CONVERSATION_ID).size) }
        val summaryMs = kotlin.system.measureTimeMillis {
            val summary = dao.observeSummaries().first().single { it.conversationId == PRIMARY_CONVERSATION_ID }
            assertEquals(10000, summary.unread)
            assertEquals(messages.last().text.take(34), summary.preview)
        }
        val windowMs = kotlin.system.measureTimeMillis {
            val window = repo.conversationWindow(PRIMARY_CONVERSATION_ID, 100).first()
            assertTrue(window.hasEarlier)
            assertEquals(100, window.messages.size)
            assertEquals("scale-9900", window.messages.first().id)
            assertEquals("scale-9999", window.messages.last().id)
        }
        assertEquals("scale-9800", repo.conversationWindow(PRIMARY_CONVERSATION_ID, 200).first().messages.first().id)
        android.util.Log.i("WujianBench", "10000 messages: full=${fullMs}ms summary=${summaryMs}ms window=${windowMs}ms")
    }

    @Test fun invalidArchiveDoesNotLeaveCandidate() = runBlocking {
        val bad = File(context.cacheDir, "invalid-${UUID.randomUUID()}.zip").apply { writeText("invalid backup") }
        fun copies() = context.cacheDir.listFiles().orEmpty().filter { it.name.startsWith("restore-") }.map { it.name }.toSet()
        val before = copies()
        assertTrue(runCatching { BackupManager(context, db, settings).inspect(Uri.fromFile(bad)) }.isFailure)
        assertEquals(before, copies())
    }

    @Test fun titleOnlyEditKeepsBodyWhenPlainTextIndexIsEmpty() = runBlocking {
        val document = RichDocument.fromPlainText("旧版本留下的正文")
        val legacy = Entry(
            id = "legacy-${UUID.randomUUID()}", kind = EntryKind.JOURNAL, title = "旧标题",
            plainText = "", documentJson = RichDocumentCodec.encode(document),
            logicalDate = LocalDate.of(2026, 7, 1), updatedAt = LocalDateTime.of(2026, 7, 1, 21, 0),
        )
        db.entryDao().upsert(legacy.toEntity())
        val call = ParsedToolCall(
            "call-1", "update_entry",
            JSONObject().put("entry_id", legacy.id).put("expected_revision", legacy.revision).put("title", "新标题").put("reason", "测试"),
        )
        val result = AiToolExecutor(repo).execute(call, PRIMARY_AGENT_ID)
        assertTrue(result.message, result.success)
        val saved = repo.getEntry(legacy.id)!!
        assertEquals("新标题", saved.title)
        assertEquals("旧版本留下的正文", RichDocumentCodec.decode(saved.documentJson, saved.plainText).plainText())
    }

    @Test fun malformedToolArgumentsProduceAFailedReceiptWithoutWriting() = runBlocking {
        val call = ParsedToolCall("call-2", "create_entry", JSONObject(), argumentError = "工具参数不是合法的 JSON 对象")
        val result = AiToolExecutor(repo).execute(call, PRIMARY_AGENT_ID)
        assertFalse(result.success)
        assertEquals(0, repo.entryCount())
    }

    @Test fun backupSkipsMissingImageAndStillRestores() = runBlocking {
        val gone = File(context.filesDir, "attachments/qa/missing-${UUID.randomUUID()}.jpg")
        repo.saveConversationMessage(ConversationMessage("missing-image", PRIMARY_CONVERSATION_ID,
            SenderKind.USER, null, "图片已被清理", LocalDateTime.now(), listOf(gone.path), userParticipated = true))
        val note = repo.saveEntry(null, EntryKind.NOTE, "要恢复的记录", RichDocument.fromPlainText("正文"))
        val manager = BackupManager(context, db, settings)
        val file = File(context.cacheDir, "missing-${UUID.randomUUID()}.zip")
        val exported = manager.exportTo(Uri.fromFile(file))
        assertTrue(exported.message, exported.message.contains("未能包含"))
        repo.deleteEntry(note.id)
        val candidate = manager.inspect(Uri.fromFile(file))
        manager.restore(candidate)
        assertEquals("要恢复的记录", repo.getEntry(note.id)!!.title)
        assertFalse("cached candidate is removed after restore", File(candidate.localPath).exists())
    }

    @Test fun journalMaterialCountsOnlyWhatTheUserAdded() = runBlocking {
        val day = LocalDate.of(2026, 10, 20)
        assertEquals(0, repo.journalMaterialCount(day, day))
        repo.saveJournalDraftForDate(day, "AI 草稿", "AI 写的内容")
        assertEquals("AI drafts are not new material", 0, repo.journalMaterialCount(day, day))
        repo.saveDailyState(DailyState(day, 1, 3, 2, 3, 3, StateSource.AI_INFERRED))
        assertEquals("AI-inferred states are not new material", 0, repo.journalMaterialCount(day, day))
        repo.saveConversationMessage(ConversationMessage(UUID.randomUUID().toString(), PRIMARY_CONVERSATION_ID,
            SenderKind.USER, null, "凌晨还属于前一天", day.plusDays(1).atTime(4, 30), userParticipated = true))
        assertEquals(1, repo.journalMaterialCount(day, day))
        assertEquals(0, repo.journalMaterialCount(day.plusDays(1), day.plusDays(1)))
    }

    @Test fun weeklyAndDailyDraftsDoNotShadowEachOther() = runBlocking {
        val sunday = LocalDate.of(2026, 11, 8)
        repo.saveJournalDraftForDate(sunday, "周记", "一周", tags = listOf(WEEKLY_JOURNAL_TAG))
        assertNull(repo.getAiJournalDraft(sunday))
        assertNotNull(repo.getWeeklyJournalDraft(sunday))
        repo.saveJournalDraftForDate(sunday, "日记", "一天")
        assertEquals("日记", repo.getAiJournalDraft(sunday)!!.title)
    }
}
