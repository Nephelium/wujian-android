package com.jingjing.xinyu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.jingjing.xinyu.data.ai.*
import com.jingjing.xinyu.data.local.*
import com.jingjing.xinyu.data.settings.*
import com.jingjing.xinyu.domain.chat.*
import com.jingjing.xinyu.domain.model.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class DiaryAccessTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: WujianDatabase
    private lateinit var repo: WujianRepository
    private val day = LocalDate.of(2026,9,8)
    @Before fun setup() { db = Room.inMemoryDatabaseBuilder(context, WujianDatabase::class.java).build(); repo = WujianRepository(db) }
    @After fun finish() { db.close() }
    private suspend fun entry(id: String, kind: EntryKind, title: String, body: String, date: LocalDate = day, draft: Boolean = false): Entry {
        val doc = RichDocument(blocks = listOf(DocumentBlock(type = BlockType.HEADING, text = title), DocumentBlock(text = body)))
        val record = Entry(id, kind, title, "", date, date.atTime(20,0), revision = 3, isAiDraft = draft, documentJson = RichDocumentCodec.encode(doc))
        // Reproduce legacy records whose plain-text index is empty but the rich document is intact.
        db.entryDao().upsert(record.toEntity())
        return record
    }
    private fun call(name: String, args: JSONObject) = ParsedToolCall("qa-read", name, args)

    @Test fun savedDiaryRemainsVisibleAmongManyNewDraftsAndQueriesDoNotWrite() = runBlocking {
        val old = entry("manual", EntryKind.JOURNAL, "星桥教室", "今天星桥教室里有十七个人。")
        repeat(16) { entry("draft-$it", EntryKind.JOURNAL, "AI 草稿 $it", "猜测".repeat(6000), day.plusDays(1), true) }
        val before = db.entryDao().getAll()
        val automatic = repo.contextForAi(6000, day.plusDays(1), 14)
        assertTrue(automatic.contains("今天星桥教室里有十七个人"))
        val reader = LocalEntryReader(repo)
        val found = JSONObject(reader.execute(call(LocalEntryReader.SEARCH, JSONObject().put("kind", "JOURNAL").put("is_ai_draft", false).put("query", "十七")), PRIMARY_AGENT_ID))
        assertEquals(1, found.getInt("total_matches"))
        assertEquals(old.id, found.getJSONArray("entries").getJSONObject(0).getString("entry_id"))
        val text = JSONObject(reader.execute(call(LocalEntryReader.READ, JSONObject().put("entry_id", old.id)), PRIMARY_AGENT_ID))
        assertTrue(text.getString("plain_text").contains("十七个人"))
        assertEquals(before, db.entryDao().getAll())
        assertTrue(db.aiActionLogDao().getAll().isEmpty())
    }

    @Test fun dateFiltersPaginationAndReadPermissionsUseActualSavedData() = runBlocking {
        val record = entry("long", EntryKind.JOURNAL, "较久以前的日记", "abcdef".repeat(2500), day.minusDays(80))
        entry("note", EntryKind.NOTE, "近期随手记", "记得给兰花浇水")
        val reader = LocalEntryReader(repo)
        val found = JSONObject(reader.execute(call(LocalEntryReader.SEARCH, JSONObject().put("kind", "JOURNAL").put("date_from", day.minusDays(80).toString()).put("date_to", day.minusDays(80).toString())), PRIMARY_AGENT_ID))
        assertEquals(1, found.getInt("total_matches"))
        val first = JSONObject(reader.execute(call(LocalEntryReader.READ, JSONObject().put("entry_id", record.id).put("limit", 1000)), PRIMARY_AGENT_ID))
        val second = JSONObject(reader.execute(call(LocalEntryReader.READ, JSONObject().put("entry_id", record.id).put("offset", first.getInt("next_offset")).put("limit", 1000)), PRIMARY_AGENT_ID))
        assertEquals(record.readableBody().take(2000), first.getString("plain_text") + second.getString("plain_text"))
        assertTrue(first.getBoolean("has_more"))
        assertFalse(JSONObject(reader.execute(call(LocalEntryReader.READ, JSONObject().put("entry_id", record.id)), "other-agent")).getBoolean("success"))
        assertFalse(JSONObject(reader.execute(call(LocalEntryReader.READ, JSONObject().put("entry_id", "missing")), PRIMARY_AGENT_ID)).getBoolean("success"))
        val later = day.plusDays(55)
        repo.saveCalendarItem(CalendarItem("distant-event", "远期的声音展览", later.atTime(10,0), 0xFF747BA8))
        val beforeEvents = db.calendarItemDao().getAll()
        assertFalse(repo.contextForAi(6000, day, 14).contains("远期的声音展览"))
        val events = JSONObject(reader.execute(call(LocalEntryReader.CALENDAR,
            JSONObject().put("query", "声音展览").put("date_from", later.toString()).put("date_to", later.toString())), PRIMARY_AGENT_ID))
        assertEquals(1, events.getInt("total_matches"))
        assertEquals("distant-event", events.getJSONArray("events").getJSONObject(0).getString("id"))
        assertEquals(beforeEvents, db.calendarItemDao().getAll())
    }

    private suspend fun dailyFixtures() {
        entry("daily-manual", EntryKind.JOURNAL, "星桥教室", "今天在星桥教室参加读书会，共十七个人。")
        entry("daily-note", EntryKind.NOTE, "随手记", "收到了朋友寄来的蓝色明信片。")
        entry("daily-idea", EntryKind.IDEA, "灵感", "想到把雨声和诗句做成声音书签。")
        repo.saveCalendarItem(CalendarItem("reading", "读书会", day.atTime(15,0), 0xFF747BA8))
        repo.saveCalendarItem(CalendarItem("future", "未来周末去看海的计划", day.plusDays(3).atTime(10,0), 0xFF747BA8))
    }

    @Test fun dailyContextUsesAllFourCategoriesAndRespectsManualBudgetWithoutChat() = runBlocking {
        dailyFixtures()
        val generator = DailyJournalGenerator(repo, OpenAiCompatibleClient())
        for (budget in listOf(6000,12000,24000)) {
            val text = generator.referenceContext(AppSettings(aiContextCharacters = budget), day, budget)
            assertTrue(text.length <= budget)
            listOf("十七个人", "蓝色明信片", "声音书签", "读书会", "未来周末去看海的计划").forEach { assertTrue(text.contains(it)) }
        }
    }

    @Test fun settingsPersistUserSelectedBudgetAndLookback() = runBlocking {
        val settings = SettingsRepository(context)
        val original = settings.settings.first()
        try {
            settings.update { it.copy(aiContextCharacters = 24000, aiRecentDays = 30) }
            val saved = SettingsRepository(context).settings.first()
            assertEquals(24000, saved.aiContextCharacters); assertEquals(30, saved.aiRecentDays)
        } finally { settings.replace(original) }
    }

    @Test fun liveDailyJournalUsesSavedDiaryNotesIdeasAndSchedule() = runBlocking {
        org.junit.Assume.assumeTrue("需要显式提供在线测试参数", InstrumentationRegistry.getArguments().getString("liveDiary") == "true")
        val keyFile = File(context.filesDir, "qa-runtime-deepseek.txt")
        try {
            dailyFixtures()
            val key = ApiKeyImport.deepSeekKey(keyFile.readText())
            val completion = DailyJournalGenerator(repo, OpenAiCompatibleClient()).generate(AppSettings(), key, day)
            val answer = completion.text
            assertTrue(answer, (answer.contains("十七") || answer.contains("17")) && answer.contains("明信片") && answer.contains("书签"))
            assertTrue(db.aiActionLogDao().getAll().isEmpty())
            entry("old-private-journal", EntryKind.JOURNAL, "旧日的桐桥教室", "桐桥教室当天来了二十三个人。", day.minusDays(80))
            val client = OpenAiCompatibleClient()
            val config = AppSettings().toPrimaryRuntimeConfig().copy(systemPrompt = PromptComposer.LOCAL_RECORD_READING_RULES,
                canUseLocalTools = false, canUseAgentMemoryTools = false, canSearchChatHistory = false)
            val history = listOf(
                ConversationMessage("denial", PRIMARY_CONVERSATION_ID, SenderKind.AGENT, PRIMARY_AGENT_ID, "看不到你自己写的日记，只能看到 AI 草稿。", day.atTime(18,0)),
                ConversationMessage("question", PRIMARY_CONVERSATION_ID, SenderKind.USER, null, "请查找较久以前的《旧日的桐桥教室》这篇日记，告诉我那天来了多少人。不要猜。", day.atTime(18,1)))
            val calls = mutableListOf<String>()
            suspend fun chat(reads: String, more: Boolean) = client.completeAgent(config.copy(canReadLocalEntries = more), key, history, emptyMap(), "测试用户",
                localContext = repo.contextForAi(4000, day, 14), runtimeContext = reads)
            val reply = ReadOnlyContextLoop.run(chat("", true), maxContextCharacters = 3000, read = {
                calls += it.name
                LocalEntryReader(repo).execute(it, PRIMARY_AGENT_ID, 2600)
            }, complete = ::chat)
            assertTrue(calls.isNotEmpty())
            assertTrue(reply.text, reply.text.contains("二十三") || reply.text.contains("23"))
            File(context.filesDir, "qa-diary-live.json").writeText(JSONObject().put("model", DEEPSEEK_DEFAULT_MODEL).put("referenceBudget", 12000)
                .put("text", answer).put("promptTokens", completion.usage.promptTokens).put("cachedTokens", completion.usage.cachedTokens)
                .put("oldDiaryReply", reply.text).put("readTools", org.json.JSONArray(calls)).toString(2))
        } finally { keyFile.delete() }
    }
}
