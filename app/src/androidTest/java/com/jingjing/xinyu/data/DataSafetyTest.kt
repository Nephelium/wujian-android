package com.jingjing.xinyu.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jingjing.xinyu.data.ai.AiToolExecutor
import com.jingjing.xinyu.data.ai.ParsedToolCall
import com.jingjing.xinyu.data.backup.BackupManager
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.settings.*
import com.jingjing.xinyu.domain.chat.*
import com.jingjing.xinyu.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DataSafetyTest {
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
    @After fun finish() = runBlocking { settings.replace(originalSettings); db.close() }

    private fun picture(): File {
        val file = File(context.filesDir, "qa-image-${UUID.randomUUID()}.png")
        val bitmap = Bitmap.createBitmap(24, 32, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFFBCD2E8.toInt())
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }
    private fun rich(path: String) = RichDocument(blocks = listOf(
        DocumentBlock(type = BlockType.HEADING, text = "有格式的标题"),
        DocumentBlock(text = "重要文字", marks = listOf(InlineMark(0, 2, InlineMarkType.BOLD))),
        DocumentBlock(type = BlockType.IMAGE, imagePath = path, caption = "保留图片"),
        DocumentBlock(type = BlockType.TABLE, tableRows = listOf(listOf("A", "B"), listOf("1", "2"))),
    ))
    private fun titleCall(entry: Entry, title: String) = ParsedToolCall(UUID.randomUUID().toString(), "update_entry",
        JSONObject().put("entry_id", entry.id).put("expected_revision", entry.revision).put("title", title).put("reason", "测试标题修改"))

    @Test fun titleOnlyAiEditAndUndoKeepEveryRichBlock() = runBlocking {
        val document = rich(picture().path)
        val old = repo.saveEntry(null, EntryKind.JOURNAL, "原题", document)
        val tools = AiToolExecutor(repo)
        val result = tools.execute(titleCall(old, "新题"), PRIMARY_AGENT_ID)
        assertTrue(result.message, result.success)
        assertEquals(old.documentJson, repo.getEntry(old.id)!!.documentJson)
        assertEquals(old.attachmentPaths, repo.getEntry(old.id)!!.attachmentPaths)
        assertTrue(tools.undo(result.logId!!).success)
        assertEquals("原题", repo.getEntry(old.id)!!.title)
        assertEquals(old.documentJson, repo.getEntry(old.id)!!.documentJson)
    }
    @Test fun laterManualEditCannotBeDestroyedByUndo() = runBlocking {
        val old = repo.saveEntry(null, EntryKind.NOTE, "原题", RichDocument.fromPlainText("原文"))
        val tools = AiToolExecutor(repo)
        val result = tools.execute(titleCall(old, "AI 标题"), PRIMARY_AGENT_ID)
        repo.saveEntry(old.id, old.kind, "用户后改的标题", RichDocument.fromPlainText("用户后改的正文"))
        assertFalse(tools.undo(result.logId!!).success)
        assertEquals("用户后改的正文", repo.getEntry(old.id)!!.plainText)
    }
    @Test fun competingExpectedRevisionWritesOnlyHaveOneWinner() = runBlocking {
        val old = repo.saveEntry(null, EntryKind.NOTE, "原题", RichDocument.fromPlainText("原文"))
        val outcomes = coroutineScope { (1..2).map { index -> async(Dispatchers.Default) {
            runCatching { repo.saveEntry(old.id, old.kind, "写入 $index", RichDocument.fromPlainText("正文 $index"), expectedRevision = old.revision) }
        } }.awaitAll() }
        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(old.revision + 1, repo.getEntry(old.id)!!.revision)
    }
    @Test fun plainTextAiEditCannotFlattenARichDocument() = runBlocking {
        val old = repo.saveEntry(null, EntryKind.NOTE, "原题", rich(picture().path))
        val call = titleCall(old, "新题")
        call.arguments.put("plain_text", "丢失格式的正文")
        assertFalse(AiToolExecutor(repo).execute(call, PRIMARY_AGENT_ID).success)
        assertEquals(old, repo.getEntry(old.id))
        assertTrue(repo.aiActions.first().isEmpty())
    }
    @Test fun journalIncludesEarlyMorningInPreviousLogicalDay() = runBlocking {
        val date = java.time.LocalDate.of(2026, 9, 8)
        listOf(4 to "凌晨内容", 5 to "新日内容").forEach { (hour, text) ->
            repo.saveConversationMessage(ConversationMessage(UUID.randomUUID().toString(), PRIMARY_CONVERSATION_ID,
                SenderKind.USER, null, text, date.plusDays(1).atTime(hour, 30), userParticipated = true))
        }
        val text = repo.journalConversationContext(date, date, "井井")
        assertTrue(text.contains("凌晨内容"))
        assertFalse(text.contains("新日内容"))
    }
    @Test fun failedSettingsWriteRollsBackDatabaseAndRestoresPreviousSettings() = runBlocking {
        repo.saveEntry(null, EntryKind.NOTE, "备份里的旧内容", RichDocument.fromPlainText("before"))
        val normal = BackupManager(context, db, settings)
        val file = File(context.cacheDir, "backup-${UUID.randomUUID()}.zip")
        normal.exportTo(Uri.fromFile(file))
        val kept = repo.saveEntry(null, EntryKind.NOTE, "当前要保留的内容", RichDocument.fromPlainText("keep"))
        settings.update { it.copy(userName = "恢复前称呼", themePreference = ThemePreference.DARK) }
        var calls = 0
        val faulty = BackupManager(context, db, settings) { value ->
            settings.replace(value)
            if (calls++ == 0) error("injected settings failure")
        }
        val outcome = runCatching { faulty.restore(normal.inspect(Uri.fromFile(file))) }
        assertTrue(outcome.isFailure)
        assertEquals(kept, repo.getEntry(kept.id))
        assertEquals(2, repo.entryCount())
        assertEquals("恢复前称呼", settings.settings.first().userName)
        assertEquals(ThemePreference.DARK, settings.settings.first().themePreference)
    }
    @Test fun backupRoundTripPreservesChatRichAttachmentsWallpaperAndUndo() = runBlocking {
        val image = picture()
        val entry = repo.saveEntry(null, EntryKind.NOTE, "原题", rich(image.path))
        val result = AiToolExecutor(repo).execute(titleCall(entry, "备份标题"), PRIMARY_AGENT_ID)
        repo.saveConversationMessage(ConversationMessage("roundtrip-message", PRIMARY_CONVERSATION_ID,
            SenderKind.USER, null, "带图片的聊天", LocalDateTime.now(), listOf(image.path), userParticipated = true))
        settings.update { it.copy(aiContextCharacters = 24000, aiRecentDays = 30, wallpaperPreferencesJson = WallpaperPreferencesCodec.encode(WallpaperPreferences("custom:test", library = listOf(UserWallpaper("test", "测试壁纸", image.path))))) }
        val manager = BackupManager(context, db, settings)
        val file = File(context.cacheDir, "roundtrip-${UUID.randomUUID()}.zip")
        manager.exportTo(Uri.fromFile(file))
        settings.update { it.copy(aiContextCharacters = 6000, aiRecentDays = 3) }
        manager.restore(manager.inspect(Uri.fromFile(file)))
        assertEquals(24000, settings.settings.first().aiContextCharacters)
        assertEquals(30, settings.settings.first().aiRecentDays)
        val chat = repo.getConversationHistory(PRIMARY_CONVERSATION_ID).single()
        assertEquals("roundtrip-message", chat.id)
        assertEquals("带图片的聊天", chat.text)
        assertArrayEquals(image.readBytes(), File(chat.attachmentPaths.single()).readBytes())
        val wallpaper = WallpaperPreferencesCodec.decode(settings.settings.first().wallpaperPreferencesJson)
        assertEquals("custom:test", wallpaper.globalKey)
        assertArrayEquals(image.readBytes(), File(wallpaper.library.single().path).readBytes())
        val undo = AiToolExecutor(repo).undo(result.logId!!)
        assertTrue(undo.message, undo.success)
        assertEquals("原题", repo.getEntry(entry.id)!!.title)
        assertEquals(4, RichDocumentCodec.decode(repo.getEntry(entry.id)!!.documentJson).blocks.size)
    }
}
