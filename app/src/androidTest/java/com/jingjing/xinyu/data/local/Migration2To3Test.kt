package com.jingjing.xinyu.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class Migration2To3Test {
    @Test
    fun migrationPreservesExistingDataAndCreatesAgentMemoryTable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "migration-${UUID.randomUUID()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(databaseName)
                .callback(V2Callback)
                .build(),
        )
        helper.writableDatabase.execSQL(
            "INSERT INTO entries (id,kind,title,documentJson,plainText,logicalDate,updatedAt,tagsJson,revision,isAiDraft,attachmentPathsJson) " +
                "VALUES ('kept-entry','NOTE','迁移前记录','','仍然存在','2026-07-22','2026-07-22T12:00:00','[]',0,0,'[]')",
        )
        helper.close()

        val migrated = Room.databaseBuilder(context, WujianDatabase::class.java, databaseName)
            .addMigrations(WujianDatabase.MIGRATION_2_3, WujianDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        assertNotNull(migrated.entryDao().getById("kept-entry"))
        migrated.agentMemoryDao().upsert(
            AgentMemoryEntity(
                id = "memory-1",
                agentId = "agent-qiuye",
                content = "井井习惯晚睡",
                category = "PREFERENCE",
                importance = 4,
                source = "AGENT",
                createdAt = "2026-07-22T12:00:00",
                updatedAt = "2026-07-22T12:00:00",
            ),
        )
        assertEquals(1, migrated.agentMemoryDao().getForAgent("agent-qiuye").size)
        migrated.close()
    }

    private object V2Callback : SupportSQLiteOpenHelper.Callback(2) {
        override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS entries (id TEXT NOT NULL PRIMARY KEY, kind TEXT NOT NULL, title TEXT NOT NULL, documentJson TEXT NOT NULL, plainText TEXT NOT NULL, logicalDate TEXT NOT NULL, updatedAt TEXT NOT NULL, tagsJson TEXT NOT NULL, revision INTEGER NOT NULL, isAiDraft INTEGER NOT NULL, attachmentPathsJson TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_logicalDate ON entries(logicalDate)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_entries_updatedAt ON entries(updatedAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS daily_states (date TEXT NOT NULL PRIMARY KEY, mood INTEGER NOT NULL, energy INTEGER NOT NULL, stress INTEGER NOT NULL, social INTEGER NOT NULL, sleep INTEGER NOT NULL, source TEXT NOT NULL, confidence REAL, note TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS calendar_items (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, startsAt TEXT NOT NULL, durationMinutes INTEGER NOT NULL, accent INTEGER NOT NULL, isCompleted INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_calendar_items_startsAt ON calendar_items(startsAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS chat_messages (id TEXT NOT NULL PRIMARY KEY, speaker TEXT NOT NULL, text TEXT NOT NULL, createdAt TEXT NOT NULL, attachmentPathsJson TEXT NOT NULL, status TEXT NOT NULL, conversationId TEXT NOT NULL DEFAULT 'conversation-qiuye-main', senderKind TEXT NOT NULL DEFAULT 'USER', agentId TEXT DEFAULT NULL, sessionId TEXT DEFAULT NULL, mentionsUser INTEGER NOT NULL DEFAULT 0, readAt TEXT DEFAULT NULL, userParticipated INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_createdAt ON chat_messages(createdAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_conversationId_createdAt ON chat_messages(conversationId,createdAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_mentionsUser_readAt ON chat_messages(mentionsUser,readAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS attachments (id TEXT NOT NULL PRIMARY KEY, ownerType TEXT NOT NULL, ownerId TEXT NOT NULL, localPath TEXT NOT NULL, mimeType TEXT NOT NULL, displayName TEXT NOT NULL, createdAt TEXT NOT NULL, sortOrder INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_ownerType_ownerId ON attachments(ownerType,ownerId)")
            db.execSQL("CREATE TABLE IF NOT EXISTS ai_action_logs (id TEXT NOT NULL PRIMARY KEY, callId TEXT NOT NULL, toolName TEXT NOT NULL, reason TEXT NOT NULL, targetId TEXT, beforeJson TEXT, afterJson TEXT, status TEXT NOT NULL, createdAt TEXT NOT NULL, undoneAt TEXT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_action_logs_createdAt ON ai_action_logs(createdAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS agents (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, avatarPath TEXT NOT NULL, provider TEXT NOT NULL, baseUrl TEXT NOT NULL, model TEXT NOT NULL, personaPrompt TEXT NOT NULL, role TEXT NOT NULL, enabled INTEGER NOT NULL, createdAt TEXT NOT NULL, updatedAt TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_agents_role ON agents(role)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_agents_updatedAt ON agents(updatedAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS conversations (id TEXT NOT NULL PRIMARY KEY, type TEXT NOT NULL, title TEXT NOT NULL, backgroundKey TEXT NOT NULL, proactiveEnabled INTEGER NOT NULL, minimumSilenceMinutes INTEGER NOT NULL, maxAutonomousMessages INTEGER NOT NULL, lastActivityAt TEXT NOT NULL, nextProactiveAt TEXT NOT NULL, createdAt TEXT NOT NULL, isPinned INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_type ON conversations(type)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_lastActivityAt ON conversations(lastActivityAt)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversations_nextProactiveAt ON conversations(nextProactiveAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS conversation_members (conversationId TEXT NOT NULL, agentId TEXT NOT NULL, sortOrder INTEGER NOT NULL, joinedAt TEXT NOT NULL, PRIMARY KEY(conversationId,agentId))")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_conversation_members_agentId ON conversation_members(agentId)")
            db.execSQL("CREATE TABLE IF NOT EXISTS autonomous_sessions (id TEXT NOT NULL PRIMARY KEY, conversationId TEXT NOT NULL, trigger TEXT NOT NULL, maxMessages INTEGER NOT NULL, usedMessages INTEGER NOT NULL, consecutivePasses INTEGER NOT NULL, userParticipated INTEGER NOT NULL, status TEXT NOT NULL, startedAt TEXT NOT NULL, endedAt TEXT)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_autonomous_sessions_conversationId ON autonomous_sessions(conversationId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_autonomous_sessions_status ON autonomous_sessions(status)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_autonomous_sessions_startedAt ON autonomous_sessions(startedAt)")
        }

        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }
}
