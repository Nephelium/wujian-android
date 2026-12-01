package com.jingjing.xinyu.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class Migration1To2Test {
    @Test
    fun migrationPreservesLegacyChatAndCreatesPrimaryConversation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "migration-${UUID.randomUUID()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(databaseName)
                .callback(LegacyV1Callback)
                .build(),
        )
        helper.writableDatabase.apply {
            execSQL(
                "INSERT INTO chat_messages (id,speaker,text,createdAt,attachmentPathsJson,status) " +
                    "VALUES ('legacy-message','COMPANION','旧聊天仍然在','2026-07-18T23:00:00','[]','SENT')",
            )
        }
        helper.close()

        val migrated = Room.databaseBuilder(context, WujianDatabase::class.java, databaseName)
            .addMigrations(WujianDatabase.MIGRATION_1_2, WujianDatabase.MIGRATION_2_3, WujianDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        val message = migrated.chatMessageDao().getById("legacy-message")
        assertNotNull(message)
        assertEquals(PRIMARY_CONVERSATION_ID, message?.conversationId)
        assertEquals("AGENT", message?.senderKind)
        assertEquals(PRIMARY_AGENT_ID, message?.agentId)
        assertNotNull(migrated.agentDao().getById(PRIMARY_AGENT_ID))
        assertNotNull(migrated.conversationDao().getById(PRIMARY_CONVERSATION_ID))
        assertEquals(1, migrated.entryDao().count())
        migrated.close()
    }

    private object LegacyV1Callback : SupportSQLiteOpenHelper.Callback(1) {
        override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS entries (id TEXT NOT NULL PRIMARY KEY, kind TEXT NOT NULL, title TEXT NOT NULL, documentJson TEXT NOT NULL, plainText TEXT NOT NULL, logicalDate TEXT NOT NULL, updatedAt TEXT NOT NULL, tagsJson TEXT NOT NULL, revision INTEGER NOT NULL, isAiDraft INTEGER NOT NULL, attachmentPathsJson TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_logicalDate ON entries(logicalDate)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_updatedAt ON entries(updatedAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS daily_states (date TEXT NOT NULL PRIMARY KEY, mood INTEGER NOT NULL, energy INTEGER NOT NULL, stress INTEGER NOT NULL, social INTEGER NOT NULL, sleep INTEGER NOT NULL, source TEXT NOT NULL, confidence REAL, note TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS calendar_items (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, startsAt TEXT NOT NULL, durationMinutes INTEGER NOT NULL, accent INTEGER NOT NULL, isCompleted INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_items_startsAt ON calendar_items(startsAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS chat_messages (id TEXT NOT NULL PRIMARY KEY, speaker TEXT NOT NULL, text TEXT NOT NULL, createdAt TEXT NOT NULL, attachmentPathsJson TEXT NOT NULL, status TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_createdAt ON chat_messages(createdAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS attachments (id TEXT NOT NULL PRIMARY KEY, ownerType TEXT NOT NULL, ownerId TEXT NOT NULL, localPath TEXT NOT NULL, mimeType TEXT NOT NULL, displayName TEXT NOT NULL, createdAt TEXT NOT NULL, sortOrder INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_ownerType_ownerId ON attachments(ownerType,ownerId)")
            db.execSQL("CREATE TABLE IF NOT EXISTS ai_action_logs (id TEXT NOT NULL PRIMARY KEY, callId TEXT NOT NULL, toolName TEXT NOT NULL, reason TEXT NOT NULL, targetId TEXT, beforeJson TEXT, afterJson TEXT, status TEXT NOT NULL, createdAt TEXT NOT NULL, undoneAt TEXT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_action_logs_createdAt ON ai_action_logs(createdAt)")
            db.execSQL("INSERT INTO entries (id,kind,title,documentJson,plainText,logicalDate,updatedAt,tagsJson,revision,isAiDraft,attachmentPathsJson) VALUES ('legacy-entry','NOTE','旧记录','','还在','2026-07-18','2026-07-18T23:00:00','[]',0,0,'[]')")
        }

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}
