package com.jingjing.xinyu.data

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

/** Run seed against the old APK, install -r the new APK, then run verify. No user device required. */
@RunWith(AndroidJUnit4::class)
class UpgradeSafetyTest {
    @Test fun nonEmptyUpgrade() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val phase = InstrumentationRegistry.getArguments().getString("upgradePhase") ?: org.junit.Assume.assumeTrue("需要非空升级测试阶段", false).let { return }
        val db = SQLiteDatabase.openDatabase(context.getDatabasePath("wujian.db").path, null, SQLiteDatabase.OPEN_READWRITE)
        val folder = File(context.filesDir, "qa-upgrade").apply { mkdirs() }
        val picture = File(folder, "kept-picture.png")
        val manifest = File(folder, "before.json")
        fun fingerprint(): JSONObject {
            val json = JSONObject()
            listOf("entries", "chat_messages", "daily_states", "calendar_items", "attachments").forEach { table ->
                val columns = if (table == "entries") "id,kind,title,documentJson,plainText,logicalDate,updatedAt,tagsJson,revision,isAiDraft,attachmentPathsJson"
                    else if (table == "daily_states") "date,mood,energy,stress,social,sleep,CASE source WHEN 'DEMO' THEN 'MIXED' ELSE source END,confidence,note"
                    else "*"
                db.rawQuery("SELECT $columns FROM $table ORDER BY 1", null).use { rows ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    while (rows.moveToNext()) repeat(rows.columnCount) { column ->
                        digest.update((rows.getString(column).orEmpty() + "\u0000").toByteArray())
                    }
                    json.put(table, JSONObject().put("count", rows.count).put("sha256", digest.digest().joinToString("") { "%02x".format(it) }))
                }
            }
            json.put("imageSha256", MessageDigest.getInstance("SHA-256").digest(picture.readBytes()).joinToString("") { "%02x".format(it) })
            return json
        }
        try {
            if (phase == "seed") {
                val bitmap = Bitmap.createBitmap(64, 96, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(0xFFBCD7E8.toInt())
                picture.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
                db.beginTransaction()
                try {
                    db.execSQL("INSERT OR IGNORE INTO entries (id,kind,title,documentJson,plainText,logicalDate,updatedAt,tagsJson,revision,isAiDraft,attachmentPathsJson) VALUES ('qa-upgrade-entry','JOURNAL','保存下来的旧日记',?,'正文不会消失','2026-09-08','2026-09-08T20:00:00','[]',7,0,?)", arrayOf(
                        "{\"version\":2,\"blocks\":[{\"id\":\"body\",\"type\":\"BODY\",\"text\":\"正文不会消失\"},{\"id\":\"image\",\"type\":\"IMAGE\",\"imagePath\":\"${picture.path}\"}]}", "[\"${picture.path}\"]"))
                    repeat(3) { index ->
                        db.execSQL("INSERT OR IGNORE INTO chat_messages (id,speaker,text,createdAt,attachmentPathsJson,status,conversationId,senderKind,agentId,sessionId,mentionsUser,readAt,userParticipated) VALUES (?, 'USER', ?, ?, ?, 'SENT','conversation-qiuye-main','USER',NULL,NULL,0,NULL,1)",
                            arrayOf("qa-upgrade-chat-$index", "升级前聊天 $index", "2026-09-08T20:0$index:00", if (index == 1) "[\"${picture.path}\"]" else "[]"))
                    }
                    db.execSQL("INSERT OR IGNORE INTO attachments (id,ownerType,ownerId,localPath,mimeType,displayName,createdAt,sortOrder) VALUES ('qa-upgrade-picture','ENTRY','qa-upgrade-entry',?,'image/png','kept-picture.png','2026-09-08T20:00:00',0)", arrayOf(picture.path))
                    db.setTransactionSuccessful()
                } finally { db.endTransaction() }
                manifest.writeText(fingerprint().toString(2))
            } else {
                assertTrue(manifest.isFile)
                val expected = JSONObject(manifest.readText())
                val actual = fingerprint()
                expected.keys().forEach { key -> assertEquals("Preservation: $key", expected.get(key).toString(), actual.get(key).toString()) }
                File(folder, "after.json").writeText(actual.toString(2))
            }
        } finally { db.close() }
    }
}
