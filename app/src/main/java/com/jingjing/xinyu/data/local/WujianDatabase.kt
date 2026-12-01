package com.jingjing.xinyu.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        EntryEntity::class,
        JournalPeriodEntity::class,
        DailyStateEntity::class,
        CalendarItemEntity::class,
        ChatMessageEntity::class,
        AttachmentEntity::class,
        AiActionLogEntity::class,
        AgentEntity::class,
        AgentMemoryEntity::class,
        ConversationEntity::class,
        ConversationMemberEntity::class,
        AutonomousSessionEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class WujianDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun dailyStateDao(): DailyStateDao
    abstract fun calendarItemDao(): CalendarItemDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun aiActionLogDao(): AiActionLogDao
    abstract fun agentDao(): AgentDao
    abstract fun agentMemoryDao(): AgentMemoryDao
    abstract fun conversationDao(): ConversationDao
    abstract fun conversationMemberDao(): ConversationMemberDao
    abstract fun autonomousSessionDao(): AutonomousSessionDao

    companion object {
        @Volatile
        private var instance: WujianDatabase? = null

        fun getInstance(context: Context): WujianDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                WujianDatabase::class.java,
                "wujian.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
                .also { instance = it }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE entries ADD COLUMN origin TEXT NOT NULL DEFAULT 'USER'")
                database.execSQL("CREATE TABLE journal_periods (endDate TEXT NOT NULL, weekly INTEGER NOT NULL, PRIMARY KEY(endDate, weekly))")
                inferLegacyJournalMetadata(database)
            }
        }

        /** v1–v3 databases and archives did not carry authorship or a separate generation ledger. */
        fun inferLegacyJournalMetadata(db: SupportSQLiteDatabase) {
            db.execSQL("""UPDATE entries SET origin = 'DEMO' WHERE revision = 0 AND id IN
                ('journal-today','note-research','idea-window','journal-week','journal-showcase-051')""")
            db.execSQL("""UPDATE entries SET origin = 'AI' WHERE isAiDraft = 1 OR
                (revision = 0 AND id IN (SELECT targetId FROM ai_action_logs WHERE toolName = 'create_entry'))""")
            db.execSQL("""INSERT OR IGNORE INTO journal_periods SELECT logicalDate,
                CASE WHEN tagsJson LIKE '%"AI 周记"%' THEN 1 ELSE 0 END FROM entries
                WHERE tagsJson LIKE '%"AI 周记"%' OR tagsJson LIKE '%"AI 草稿"%'""")
            db.execSQL("""UPDATE daily_states SET source = 'DEMO' WHERE source = 'MIXED'
                AND mood = 1 AND energy = 3 AND stress = 2 AND social = 2 AND sleep = 3
                AND abs(confidence - 0.78) < 0.0001 AND note = ''
                AND date IN (SELECT logicalDate FROM entries WHERE id IN ('journal-today','journal-showcase-051'))""")
        }

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agents` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `avatarPath` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `baseUrl` TEXT NOT NULL,
                        `model` TEXT NOT NULL,
                        `personaPrompt` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_agents_role` ON `agents` (`role`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_agents_updatedAt` ON `agents` (`updatedAt`)")

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `conversations` (
                        `id` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `backgroundKey` TEXT NOT NULL,
                        `proactiveEnabled` INTEGER NOT NULL,
                        `minimumSilenceMinutes` INTEGER NOT NULL,
                        `maxAutonomousMessages` INTEGER NOT NULL,
                        `lastActivityAt` TEXT NOT NULL,
                        `nextProactiveAt` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_type` ON `conversations` (`type`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_lastActivityAt` ON `conversations` (`lastActivityAt`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_conversations_nextProactiveAt` ON `conversations` (`nextProactiveAt`)")

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `conversation_members` (
                        `conversationId` TEXT NOT NULL,
                        `agentId` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `joinedAt` TEXT NOT NULL,
                        PRIMARY KEY(`conversationId`, `agentId`)
                    )
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_conversation_members_agentId` ON `conversation_members` (`agentId`)")

                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `autonomous_sessions` (
                        `id` TEXT NOT NULL,
                        `conversationId` TEXT NOT NULL,
                        `trigger` TEXT NOT NULL,
                        `maxMessages` INTEGER NOT NULL,
                        `usedMessages` INTEGER NOT NULL,
                        `consecutivePasses` INTEGER NOT NULL,
                        `userParticipated` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `startedAt` TEXT NOT NULL,
                        `endedAt` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_autonomous_sessions_conversationId` ON `autonomous_sessions` (`conversationId`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_autonomous_sessions_status` ON `autonomous_sessions` (`status`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_autonomous_sessions_startedAt` ON `autonomous_sessions` (`startedAt`)")

                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `conversationId` TEXT NOT NULL DEFAULT 'conversation-qiuye-main'")
                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `senderKind` TEXT NOT NULL DEFAULT 'USER'")
                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `agentId` TEXT DEFAULT NULL")
                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `sessionId` TEXT DEFAULT NULL")
                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `mentionsUser` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `readAt` TEXT DEFAULT NULL")
                database.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `userParticipated` INTEGER NOT NULL DEFAULT 0")
                database.execSQL(
                    """
                    UPDATE `chat_messages`
                    SET `senderKind` = CASE WHEN `speaker` = 'COMPANION' THEN 'AGENT' ELSE 'USER' END,
                        `agentId` = CASE WHEN `speaker` = 'COMPANION' THEN 'agent-qiuye' ELSE NULL END,
                        `userParticipated` = 1,
                        `readAt` = CASE WHEN `speaker` = 'COMPANION' THEN `createdAt` ELSE NULL END
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_conversationId_createdAt` ON `chat_messages` (`conversationId`, `createdAt`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_mentionsUser_readAt` ON `chat_messages` (`mentionsUser`, `readAt`)")

                val epoch = "1970-01-01T00:00:00"
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO `agents`
                    (`id`,`name`,`avatarPath`,`provider`,`baseUrl`,`model`,`personaPrompt`,`role`,`enabled`,`createdAt`,`updatedAt`)
                    VALUES ('agent-qiuye','秋叶','','OPENAI','https://api.openai.com/v1','gpt-4o-mini','','PRIMARY',1,'$epoch','$epoch')
                    """.trimIndent(),
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO `conversations`
                    (`id`,`type`,`title`,`backgroundKey`,`proactiveEnabled`,`minimumSilenceMinutes`,`maxAutonomousMessages`,`lastActivityAt`,`nextProactiveAt`,`createdAt`,`isPinned`)
                    VALUES ('conversation-qiuye-main','DIRECT','秋叶','chat-night-01',0,120,10,'$epoch','$epoch','$epoch',1)
                    """.trimIndent(),
                )
                database.execSQL(
                    """
                    INSERT OR IGNORE INTO `conversation_members`
                    (`conversationId`,`agentId`,`sortOrder`,`joinedAt`)
                    VALUES ('conversation-qiuye-main','agent-qiuye',0,'$epoch')
                    """.trimIndent(),
                )
                database.execSQL(
                    """
                    UPDATE `conversations`
                    SET `lastActivityAt` = COALESCE(
                        (SELECT MAX(`createdAt`) FROM `chat_messages` WHERE `conversationId` = 'conversation-qiuye-main'),
                        `lastActivityAt`
                    )
                    WHERE `id` = 'conversation-qiuye-main'
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `agent_memories` (
                        `id` TEXT NOT NULL,
                        `agentId` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `importance` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `updatedAt` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_memories_agentId` ON `agent_memories` (`agentId`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_agent_memories_updatedAt` ON `agent_memories` (`updatedAt`)")
            }
        }
    }
}
