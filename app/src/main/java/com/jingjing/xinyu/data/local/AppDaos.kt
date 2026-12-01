package com.jingjing.xinyu.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT EXISTS(SELECT 1 FROM journal_periods WHERE endDate = :end AND weekly = :weekly)")
    suspend fun generated(end: String, weekly: Boolean): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun markGenerated(period: JournalPeriodEntity): Long

    @Query("SELECT * FROM journal_periods")
    suspend fun periods(): List<JournalPeriodEntity>

    @Query("DELETE FROM journal_periods")
    suspend fun clearPeriods()

    @Query("SELECT * FROM entries WHERE logicalDate BETWEEN :start AND :end AND origin != 'DEMO' ORDER BY logicalDate DESC, updatedAt DESC")
    suspend fun contextEntries(start: String, end: String): List<EntryEntity>

    @Query("SELECT count(*) FROM entries WHERE kind = 'JOURNAL' AND isAiDraft = 0 AND origin != 'DEMO'")
    suspend fun journalCount(): Int

    @Query("SELECT * FROM entries ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<EntryEntity?>

    @Query("SELECT * FROM entries WHERE logicalDate = :date ORDER BY updatedAt DESC")
    fun observeByDate(date: String): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE logicalDate = :date AND kind = 'JOURNAL' AND isAiDraft = 1")
    suspend fun getAiJournalDrafts(date: String): List<EntryEntity>

    @Query("SELECT COUNT(*) FROM entries WHERE origin = 'USER' AND isAiDraft = 0 AND logicalDate >= :fromDate AND logicalDate <= :toDate")
    suspend fun countUserEntries(fromDate: String, toDate: String): Int

    @Query("SELECT * FROM entries ORDER BY updatedAt DESC")
    suspend fun getAll(): List<EntryEntity>

    @Query("SELECT COUNT(*) FROM entries")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: EntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<EntryEntity>)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM entries")
    suspend fun deleteAll()
}

@Dao
interface DailyStateDao {
    @Query("SELECT * FROM daily_states WHERE date BETWEEN :start AND :end AND source != 'DEMO' ORDER BY date DESC")
    suspend fun between(start: String, end: String): List<DailyStateEntity>

    @Query("SELECT * FROM daily_states ORDER BY date DESC")
    fun observeAll(): Flow<List<DailyStateEntity>>

    @Query("SELECT * FROM daily_states WHERE date = :date LIMIT 1")
    fun observeByDate(date: String): Flow<DailyStateEntity?>

    @Query("SELECT * FROM daily_states WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): DailyStateEntity?

    @Query("SELECT COUNT(*) FROM daily_states WHERE source IN ('SELF','MIXED') AND date >= :fromDate AND date <= :toDate")
    suspend fun countUserStates(fromDate: String, toDate: String): Int

    @Query("SELECT * FROM daily_states ORDER BY date DESC")
    suspend fun getAll(): List<DailyStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: DailyStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<DailyStateEntity>)

    @Query("DELETE FROM daily_states")
    suspend fun deleteAll()

    @Query("DELETE FROM daily_states WHERE date = :date")
    suspend fun deleteByDate(date: String)
}

@Dao
interface CalendarItemDao {
    @Query("SELECT * FROM calendar_items WHERE startsAt >= :start AND startsAt < :end ORDER BY startsAt")
    suspend fun between(start: String, end: String): List<CalendarItemEntity>

    @Query("SELECT * FROM calendar_items ORDER BY startsAt ASC")
    fun observeAll(): Flow<List<CalendarItemEntity>>

    @Query("SELECT * FROM calendar_items ORDER BY startsAt ASC")
    suspend fun getAll(): List<CalendarItemEntity>

    @Query("SELECT * FROM calendar_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CalendarItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: CalendarItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<CalendarItemEntity>)

    @Query("DELETE FROM calendar_items")
    suspend fun deleteAll()

    @Query("DELETE FROM calendar_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

data class ConversationSummary(
    val conversationId: String,
    val senderKind: String,
    val agentId: String?,
    val preview: String,
    val unread: Int,
    val mentions: Int,
)

@Dao
interface ChatMessageDao {
    @Query("SELECT createdAt FROM chat_messages WHERE conversationId = :id ORDER BY createdAt DESC LIMIT 1 OFFSET :offset")
    suspend fun windowStart(id: String, offset: Int): String?

    @Query("SELECT * FROM chat_messages WHERE conversationId = :id AND createdAt >= :start ORDER BY createdAt, rowid")
    fun observeSince(id: String, start: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM chat_messages WHERE conversationId = :id AND createdAt < :start)")
    suspend fun hasEarlier(id: String, start: String): Boolean

    @Query("""
        SELECT last.conversationId, last.senderKind, last.agentId, substr(last.text, 1, 34) AS preview,
            (SELECT count(*) FROM chat_messages m WHERE m.conversationId = c.id AND m.senderKind = 'AGENT' AND m.readAt IS NULL) AS unread,
            (SELECT count(*) FROM chat_messages m WHERE m.conversationId = c.id AND m.mentionsUser = 1 AND m.readAt IS NULL) AS mentions
        FROM conversations c JOIN chat_messages last ON last.rowid = (
            SELECT m.rowid FROM chat_messages m WHERE m.conversationId = c.id ORDER BY m.createdAt DESC, m.rowid DESC LIMIT 1
        )
    """)
    fun observeSummaries(): Flow<List<ConversationSummary>>

    @Query("SELECT MAX(createdAt) FROM chat_messages WHERE conversationId = :conversationId AND senderKind = 'USER'")
    suspend fun lastUserAt(conversationId: String): String?

    @Query("SELECT COUNT(*) FROM chat_messages WHERE conversationId = :conversationId AND senderKind = 'USER' AND createdAt >= :since")
    suspend fun recentUserCount(conversationId: String, since: String): Int

    @Query("SELECT COUNT(DISTINCT substr(createdAt, 1, 10)) FROM chat_messages WHERE conversationId = :conversationId AND senderKind = 'USER' AND createdAt >= :since")
    suspend fun recentUserDays(conversationId: String, since: String): Int

    @Query("SELECT MAX(createdAt) FROM chat_messages WHERE conversationId = :conversationId AND senderKind = 'AGENT' AND userParticipated = 0")
    suspend fun lastAutonomousAt(conversationId: String): String?

    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    suspend fun getAll(): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeByConversation(conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getByConversation(conversationId: String): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt DESC, rowid DESC LIMIT :limit")
    suspend fun getRecent(conversationId: String, limit: Int): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE conversationId IN (:conversationIds) ORDER BY createdAt ASC")
    suspend fun getForConversations(conversationIds: List<String>): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId AND createdAt >= :startInclusive AND createdAt < :endExclusive ORDER BY createdAt ASC")
    suspend fun getBetween(conversationId: String, startInclusive: String, endExclusive: String): List<ChatMessageEntity>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE senderKind = 'USER' AND conversationId IN (SELECT conversationId FROM conversation_members WHERE agentId = :agentId) AND createdAt >= :startInclusive AND createdAt < :endExclusive")
    suspend fun countUserMessagesBetween(startInclusive: String, endExclusive: String, agentId: String): Int

    @Query("SELECT * FROM chat_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ChatMessageEntity?

    @Query("SELECT COUNT(*) FROM chat_messages WHERE senderKind = 'AGENT' AND readAt IS NULL")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE mentionsUser = 1 AND readAt IS NULL")
    fun observeUnreadMentionCount(): Flow<Int>

    @Query("UPDATE chat_messages SET readAt = :readAt WHERE conversationId = :conversationId AND senderKind = 'AGENT' AND readAt IS NULL")
    suspend fun markConversationRead(conversationId: String, readAt: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId")
    suspend fun deleteByConversation(conversationId: String)
}

@Dao
interface AgentDao {
    @Query("SELECT * FROM agents ORDER BY CASE WHEN role = 'PRIMARY' THEN 0 ELSE 1 END, updatedAt DESC")
    fun observeAll(): Flow<List<AgentEntity>>

    @Query("SELECT * FROM agents ORDER BY CASE WHEN role = 'PRIMARY' THEN 0 ELSE 1 END, updatedAt DESC")
    suspend fun getAll(): List<AgentEntity>

    @Query("SELECT * FROM agents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AgentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: AgentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<AgentEntity>)

    @Query("DELETE FROM agents WHERE id = :id AND role != 'PRIMARY'")
    suspend fun deleteStandardById(id: String)

    @Query("DELETE FROM agents WHERE role != 'PRIMARY'")
    suspend fun deleteAllStandard()
}

@Dao
interface AgentMemoryDao {
    @Query("SELECT * FROM agent_memories WHERE agentId = :agentId ORDER BY importance DESC, updatedAt DESC, id ASC")
    fun observeForAgent(agentId: String): Flow<List<AgentMemoryEntity>>

    @Query("SELECT * FROM agent_memories WHERE agentId = :agentId ORDER BY importance DESC, updatedAt DESC, id ASC")
    suspend fun getForAgent(agentId: String): List<AgentMemoryEntity>

    @Query("SELECT * FROM agent_memories ORDER BY agentId ASC, importance DESC, updatedAt DESC, id ASC")
    suspend fun getAll(): List<AgentMemoryEntity>

    @Query("SELECT * FROM agent_memories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AgentMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: AgentMemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<AgentMemoryEntity>)

    @Query("DELETE FROM agent_memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM agent_memories WHERE agentId = :agentId")
    suspend fun deleteForAgent(agentId: String)

    @Query("DELETE FROM agent_memories")
    suspend fun deleteAll()
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, lastActivityAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY isPinned DESC, lastActivityAt DESC")
    suspend fun getAll(): List<ConversationEntity>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE proactiveEnabled = 1 AND nextProactiveAt <= :now ORDER BY nextProactiveAt ASC")
    suspend fun getProactiveCandidates(now: String): List<ConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: ConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<ConversationEntity>)

    @Query("UPDATE conversations SET lastActivityAt = :activityAt, nextProactiveAt = :nextProactiveAt WHERE id = :id")
    suspend fun updateActivity(id: String, activityAt: String, nextProactiveAt: String)

    @Query("UPDATE conversations SET nextProactiveAt = :nextProactiveAt WHERE id = :id")
    suspend fun updateNextProactiveAt(id: String, nextProactiveAt: String)

    @Query("DELETE FROM conversations WHERE id = :id AND id != 'conversation-qiuye-main'")
    suspend fun deleteNonPrimaryById(id: String)

    @Query("DELETE FROM conversations WHERE id != 'conversation-qiuye-main'")
    suspend fun deleteAllNonPrimary()
}

@Dao
interface ConversationMemberDao {
    @Query("SELECT * FROM conversation_members WHERE conversationId = :conversationId ORDER BY sortOrder ASC")
    fun observeForConversation(conversationId: String): Flow<List<ConversationMemberEntity>>

    @Query("SELECT * FROM conversation_members WHERE conversationId = :conversationId ORDER BY sortOrder ASC")
    suspend fun getForConversation(conversationId: String): List<ConversationMemberEntity>

    @Query("SELECT * FROM conversation_members WHERE agentId = :agentId")
    suspend fun getForAgent(agentId: String): List<ConversationMemberEntity>

    @Query("SELECT * FROM conversation_members")
    suspend fun getAll(): List<ConversationMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: ConversationMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<ConversationMemberEntity>)

    @Query("DELETE FROM conversation_members WHERE conversationId = :conversationId")
    suspend fun deleteForConversation(conversationId: String)

    @Query("DELETE FROM conversation_members WHERE agentId = :agentId")
    suspend fun deleteForAgent(agentId: String)

    @Query("DELETE FROM conversation_members WHERE conversationId = :conversationId AND agentId = :agentId")
    suspend fun deleteForAgentInConversation(conversationId: String, agentId: String)

    @Query("DELETE FROM conversation_members")
    suspend fun deleteAll()
}

@Dao
interface AutonomousSessionDao {
    @Query("SELECT * FROM autonomous_sessions ORDER BY startedAt DESC")
    suspend fun getAll(): List<AutonomousSessionEntity>

    @Query("SELECT * FROM autonomous_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AutonomousSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: AutonomousSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<AutonomousSessionEntity>)

    @Query("DELETE FROM autonomous_sessions")
    suspend fun deleteAll()

    @Query("DELETE FROM autonomous_sessions WHERE conversationId = :conversationId")
    suspend fun deleteByConversation(conversationId: String)

    @Query("UPDATE autonomous_sessions SET status = 'FINISHED', endedAt = :endedAt WHERE status = 'RUNNING' AND startedAt < :startedBefore")
    suspend fun finishStale(startedBefore: String, endedAt: String)

    @Query("DELETE FROM autonomous_sessions WHERE status != 'RUNNING' AND startedAt < :startedBefore")
    suspend fun deleteFinishedBefore(startedBefore: String)
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments ORDER BY createdAt ASC")
    suspend fun getAll(): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY sortOrder ASC")
    suspend fun getForOwner(ownerType: String, ownerId: String): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun deleteForOwner(ownerType: String, ownerId: String)

    @Query("DELETE FROM attachments")
    suspend fun deleteAll()
}

@Dao
interface AiActionLogDao {
    @Query("SELECT * FROM ai_action_logs ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AiActionLogEntity>>

    @Query("SELECT * FROM ai_action_logs ORDER BY createdAt DESC")
    suspend fun getAll(): List<AiActionLogEntity>

    @Query("SELECT * FROM ai_action_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiActionLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: AiActionLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(values: List<AiActionLogEntity>)

    @Query("DELETE FROM ai_action_logs")
    suspend fun deleteAll()
}
