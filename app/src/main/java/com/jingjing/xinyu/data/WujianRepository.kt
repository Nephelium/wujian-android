package com.jingjing.xinyu.data

import androidx.room.withTransaction
import com.jingjing.xinyu.data.local.AttachmentEntity
import com.jingjing.xinyu.data.local.AiActionLogEntity
import com.jingjing.xinyu.data.local.ConversationMemberEntity
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.local.toDomain
import com.jingjing.xinyu.data.local.toEntity
import com.jingjing.xinyu.data.local.toConversationDomain
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.AgentRole
import com.jingjing.xinyu.domain.chat.AutonomousSession
import com.jingjing.xinyu.domain.chat.Conversation
import com.jingjing.xinyu.domain.chat.ConversationMemoryRecall
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.ConversationType
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.AgentMemory
import com.jingjing.xinyu.domain.model.AiActionRecord
import com.jingjing.xinyu.domain.model.ChatMessage
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import com.jingjing.xinyu.domain.model.localImagePaths
import com.jingjing.xinyu.domain.model.Speaker
import com.jingjing.xinyu.domain.time.journalWindow
import com.jingjing.xinyu.domain.time.logicalDate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class ConversationWindow(val messages: List<ConversationMessage> = emptyList(), val hasEarlier: Boolean = false)

const val WEEKLY_JOURNAL_TAG = "AI 周记"

class WujianRepository(val database: WujianDatabase) {
    suspend fun <T> inTransaction(block: suspend () -> T): T = database.withTransaction { block() }
    private val entryDao = database.entryDao()
    private val stateDao = database.dailyStateDao()
    private val calendarDao = database.calendarItemDao()
    private val chatDao = database.chatMessageDao()
    private val attachmentDao = database.attachmentDao()
    private val actionDao = database.aiActionLogDao()
    private val agentDao = database.agentDao()
    private val memoryDao = database.agentMemoryDao()
    private val conversationDao = database.conversationDao()
    private val memberDao = database.conversationMemberDao()
    private val sessionDao = database.autonomousSessionDao()

    val entries: Flow<List<Entry>> = entryDao.observeAll().map { values -> values.map { it.toDomain() } }
    val dailyStates: Flow<List<DailyState>> = stateDao.observeAll().map { values -> values.map { it.toDomain() } }
    val calendarItems: Flow<List<CalendarItem>> = calendarDao.observeAll().map { values -> values.map { it.toDomain() } }
    val aiActions: Flow<List<AiActionRecord>> = actionDao.observeAll().map { values -> values.map { it.toDomain() } }
    val agents: Flow<List<AgentProfile>> = agentDao.observeAll().map { values -> values.map { it.toDomain() } }
    val conversations: Flow<List<Conversation>> = conversationDao.observeAll().map { values -> values.map { it.toDomain() } }
    val unreadChatCount: Flow<Int> = chatDao.observeUnreadCount()
    val unreadMentionCount: Flow<Int> = chatDao.observeUnreadMentionCount()

    fun observeEntry(id: String): Flow<Entry?> = entryDao.observeById(id).map { it?.toDomain() }
    fun observeEntriesForDate(date: LocalDate): Flow<List<Entry>> =
        entryDao.observeByDate(date.toString()).map { values -> values.map { it.toDomain() } }

    suspend fun getEntry(id: String): Entry? = entryDao.getById(id)?.toDomain()

    suspend fun entryCount(): Int = entryDao.count()

    suspend fun getNextCalendarItem(now: LocalDateTime): CalendarItem? = calendarDao.getAll()
        .asSequence()
        .map { it.toDomain() }
        .filter { !it.isCompleted && !it.startsAt.isBefore(now) }
        .minByOrNull { it.startsAt }

    /** Daily AI journal draft for [date]; weekly drafts filed on the same Sunday are not counted. */
    suspend fun getAiJournalDraft(date: LocalDate): Entry? = entryDao.getAiJournalDrafts(date.toString())
        .map { it.toDomain() }
        .firstOrNull { WEEKLY_JOURNAL_TAG !in it.tags }

    /** Weekly AI journal draft filed on the week's last logical day. */
    suspend fun getWeeklyJournalDraft(weekEnd: LocalDate): Entry? = entryDao.getAiJournalDrafts(weekEnd.toString())
        .map { it.toDomain() }
        .firstOrNull { WEEKLY_JOURNAL_TAG in it.tags }

    /**
     * Counts what the user personally added in the logical-day range: non-draft records, self-reported
     * daily states and messages sent in chats. Zero means a journal would only rehash old material.
     */
    suspend fun journalMaterialCount(from: LocalDate, to: LocalDate): Int {
        val start = journalWindow(from).startInclusive.toString()
        val end = journalWindow(to).endExclusive.toString()
        return entryDao.countUserEntries(from.toString(), to.toString()) +
            stateDao.countUserStates(from.toString(), to.toString()) +
            chatDao.countUserMessagesBetween(start, end, PRIMARY_AGENT_ID)
    }
    suspend fun getDailyState(date: LocalDate): DailyState? = stateDao.getByDate(date.toString())?.toDomain()

    suspend fun seedShowcaseIfMissing() {
        if (entryDao.getById(DemoContent.showcaseEntry.id) != null) return
        entryDao.upsert(DemoContent.showcaseEntry.toEntity().copy(origin = "DEMO"))
    }

    suspend fun ensurePrimarySocialGraph(settings: AppSettings) {
        val now = LocalDateTime.now()
        database.withTransaction {
            val existingAgent = agentDao.getById(PRIMARY_AGENT_ID)?.toDomain()
            agentDao.upsert(
                AgentProfile(
                    id = PRIMARY_AGENT_ID,
                    name = settings.companionName.ifBlank { "秋叶" },
                    avatarPath = settings.companionAvatarPath,
                    provider = settings.provider,
                    baseUrl = settings.baseUrl,
                    model = settings.model,
                    personaPrompt = settings.systemPrompt,
                    role = AgentRole.PRIMARY,
                    enabled = true,
                    createdAt = existingAgent?.createdAt ?: now,
                    updatedAt = now,
                ).toEntity(),
            )
            val existingConversation = conversationDao.getById(PRIMARY_CONVERSATION_ID)?.toDomain()
            val latestMessageAt = chatDao.getRecent(PRIMARY_CONVERSATION_ID, 1)
                .firstOrNull()
                ?.createdAt
                ?.let(LocalDateTime::parse)
            conversationDao.upsert(
                (existingConversation ?: Conversation(
                    id = PRIMARY_CONVERSATION_ID,
                    type = ConversationType.DIRECT,
                    title = settings.companionName.ifBlank { "秋叶" },
                    backgroundKey = "global",
                    proactiveEnabled = false,
                    minimumSilenceMinutes = settings.proactiveMinimumIntervalMinutes.coerceAtLeast(120),
                    maxAutonomousMessages = settings.proactiveMaxMessages.coerceIn(1, 20),
                    lastActivityAt = latestMessageAt ?: now,
                    nextProactiveAt = now.plusYears(10),
                    createdAt = now,
                    isPinned = true,
                )).copy(
                    title = settings.companionName.ifBlank { "秋叶" },
                    lastActivityAt = maxOf(existingConversation?.lastActivityAt ?: now, latestMessageAt ?: now),
                    isPinned = true,
                ).toEntity(),
            )
            memberDao.upsert(
                ConversationMemberEntity(
                    conversationId = PRIMARY_CONVERSATION_ID,
                    agentId = PRIMARY_AGENT_ID,
                    sortOrder = 0,
                    joinedAt = existingAgent?.createdAt?.toString() ?: now.toString(),
                ),
            )
        }
    }

    suspend fun seedIfEmpty(userName: String = "井井") {
        if (entryDao.count() > 0) return
        database.withTransaction {
            DemoContent.entries.forEach { entry ->
                val document = RichDocument.fromPlainText(entry.plainText)
                entryDao.upsert(
                    entry.copy(documentJson = RichDocumentCodec.encode(document)).toEntity().copy(origin = "DEMO"),
                )
            }
            stateDao.upsert(DemoContent.todayState.toEntity())
            calendarDao.upsert(DemoContent.nextEvent.toEntity())
            val now = LocalDateTime.now()
            chatDao.upsert(
                ChatMessage(
                    id = "welcome-companion",
                    speaker = Speaker.COMPANION,
                    text = "你好，${userName.ifBlank { "你" }}。你可以把今天的感受告诉我，也可以让我帮你整理记录。",
                    createdAt = now.minusMinutes(2),
                ).toEntity(),
            )
        }
    }

    suspend fun saveQuickNote(text: String): Entry {
        val now = LocalDateTime.now()
        val document = RichDocument.fromPlainText(text.trim())
        val entry = Entry(
            id = UUID.randomUUID().toString(),
            kind = EntryKind.NOTE,
            title = text.trim().lineSequence().firstOrNull()?.take(28).orEmpty().ifBlank { "此刻" },
            plainText = document.plainText(),
            documentJson = RichDocumentCodec.encode(document),
            logicalDate = logicalDate(now),
            updatedAt = now,
            tags = listOf("随手记"),
        )
        entryDao.upsert(entry.toEntity())
        return entry
    }

    suspend fun saveEntry(
        id: String?,
        kind: EntryKind,
        title: String,
        document: RichDocument,
        isAiDraft: Boolean = false,
        expectedRevision: Int? = null,
        editedByUser: Boolean = true,
    ): Entry = database.withTransaction {
        val now = LocalDateTime.now()
        val oldEntity = id?.let { entryDao.getById(it) }
        val old = oldEntity?.toDomain()
        require(id == null || old != null) { "记录已被删除，请另存为新记录" }
        require(expectedRevision == null || old?.revision == expectedRevision) {
            "记录已被修改，请保留当前草稿并重新读取后再保存"
        }
        val attachments = document.localImagePaths()
        val origin = if (editedByUser && !isAiDraft) "USER" else oldEntity?.origin ?: "AI"
        val entry = Entry(
            origin = origin,
            id = old?.id ?: UUID.randomUUID().toString(),
            kind = kind,
            title = title.trim().ifBlank { "未命名记录" },
            plainText = document.plainText(),
            documentJson = RichDocumentCodec.encode(document),
            logicalDate = old?.logicalDate ?: logicalDate(now),
            updatedAt = now,
            tags = old?.tags.orEmpty(),
            revision = (old?.revision ?: -1) + 1,
            isAiDraft = isAiDraft,
            attachmentPaths = attachments,
        )
        database.withTransaction {
            entryDao.upsert(entry.toEntity())
            attachmentDao.deleteForOwner("ENTRY", entry.id)
            attachments.forEachIndexed { index, path ->
                attachmentDao.upsert(
                    AttachmentEntity(
                        id = UUID.randomUUID().toString(),
                        ownerType = "ENTRY",
                        ownerId = entry.id,
                        localPath = path,
                        mimeType = "image/*",
                        displayName = path.substringAfterLast('/').substringAfterLast('\\'),
                        createdAt = now.toString(),
                        sortOrder = index,
                    ),
                )
            }
        }
        entry
    }

    suspend fun saveJournalDraftForDate(
        date: LocalDate,
        title: String,
        text: String,
        tags: List<String> = listOf("AI 草稿"),
    ): Entry {
        val now = LocalDateTime.now()
        val document = RichDocument.fromPlainText(text)
        val entry = Entry(
            id = UUID.randomUUID().toString(),
            kind = EntryKind.JOURNAL,
            title = title.trim().ifBlank { "${date} · AI 日记草稿" },
            plainText = document.plainText(),
            documentJson = RichDocumentCodec.encode(document),
            logicalDate = date,
            updatedAt = now,
            tags = tags,
            origin = "AI",
            isAiDraft = true,
        )
        database.withTransaction {
            val period = com.jingjing.xinyu.data.local.JournalPeriodEntity(date.toString(), WEEKLY_JOURNAL_TAG in tags)
            check(entryDao.markGenerated(period) != -1L) { "这个周期已经整理过" }
            entryDao.upsert(entry.toEntity().copy(origin = "AI"))
        }
        return entry
    }

    suspend fun saveDailyState(value: DailyState) = stateDao.upsert(value.toEntity())
    suspend fun deleteDailyState(date: LocalDate) = stateDao.deleteByDate(date.toString())

    suspend fun saveCalendarItem(value: CalendarItem) = calendarDao.upsert(value.toEntity())

    suspend fun saveCalendarItems(values: List<CalendarItem>) = database.withTransaction {
        calendarDao.upsertAll(values.map { it.toEntity() })
    }

    suspend fun getCalendarItem(id: String): CalendarItem? = calendarDao.getById(id)?.toDomain()

    fun observeAgentMemories(agentId: String): Flow<List<AgentMemory>> =
        memoryDao.observeForAgent(agentId).map { values -> values.map { it.toDomain() } }

    suspend fun getAgentMemories(agentId: String): List<AgentMemory> =
        memoryDao.getForAgent(agentId).map { it.toDomain() }

    suspend fun getAgentMemory(id: String): AgentMemory? = memoryDao.getById(id)?.toDomain()

    suspend fun saveAgentMemory(value: AgentMemory): AgentMemory {
        require(agentDao.getById(value.agentId) != null) { "角色不存在" }
        val normalized = value.copy(
            content = value.content.trim(),
            importance = value.importance.coerceIn(1, 5),
        )
        memoryDao.upsert(normalized.toEntity())
        return requireNotNull(memoryDao.getById(normalized.id)) { "记忆保存后回读失败" }.toDomain()
    }

    suspend fun deleteAgentMemory(id: String) = memoryDao.deleteById(id)

    suspend fun agentMemoryContext(agentId: String, maxCharacters: Int = 16_000): String {
        val content = buildString {
            memoryDao.getForAgent(agentId).forEach { memory ->
                appendLine(
                    "id=${memory.id} category=${memory.category} importance=${memory.importance} " +
                        "createdAt=${memory.createdAt} updatedAt=${memory.updatedAt}\n${memory.content}",
                )
            }
        }
        return if (content.length <= maxCharacters) content else content.take(maxCharacters)
    }

    suspend fun deleteEntry(id: String) = database.withTransaction {
        attachmentDao.deleteForOwner("ENTRY", id)
        entryDao.deleteById(id)
    }

    suspend fun deleteCalendarItem(id: String) = calendarDao.deleteById(id)

    fun conversationWindow(id: String, size: Int): Flow<ConversationWindow> = kotlinx.coroutines.flow.flow {
        val start = chatDao.windowStart(id, size.coerceAtLeast(1) - 1).orEmpty()
        val hasEarlier = start.isNotEmpty() && chatDao.hasEarlier(id, start)
        emitAll(chatDao.observeSince(id, start).map { rows -> ConversationWindow(rows.map { it.toConversationDomain() }, hasEarlier) })
    }

    fun observeConversationMessages(conversationId: String): Flow<List<ConversationMessage>> =
        chatDao.observeByConversation(conversationId)
            .map { values -> values.map { it.toConversationDomain() } }

    fun observeConversationMemberIds(conversationId: String): Flow<List<String>> =
        memberDao.observeForConversation(conversationId).map { values -> values.map { it.agentId } }

    suspend fun getAgent(id: String): AgentProfile? = agentDao.getById(id)?.toDomain()

    suspend fun getAllAgents(): List<AgentProfile> = agentDao.getAll().map { it.toDomain() }

    suspend fun getConversation(id: String): Conversation? = conversationDao.getById(id)?.toDomain()

    suspend fun getAllConversations(): List<Conversation> = conversationDao.getAll().map { it.toDomain() }

    suspend fun getConversationAgents(conversationId: String): List<AgentProfile> {
        val agentsById = agentDao.getAll().associateBy { it.id }
        return memberDao.getForConversation(conversationId)
            .mapNotNull { member -> agentsById[member.agentId]?.toDomain() }
    }

    suspend fun saveAgent(value: AgentProfile) {
        require(value.id != PRIMARY_AGENT_ID || value.role == AgentRole.PRIMARY) { "秋叶的主角色身份不能更改" }
        require(value.id == PRIMARY_AGENT_ID || value.role != AgentRole.PRIMARY) { "只能有一个主角色" }
        database.withTransaction {
            agentDao.upsert(value.toEntity())
            if (value.id != PRIMARY_AGENT_ID) {
                val directId = "conversation-direct-${value.id}"
                conversationDao.getById(directId)?.let { direct ->
                    conversationDao.upsert(direct.copy(title = value.name))
                }
            }
        }
    }

    suspend fun createAgent(
        name: String,
        avatarPath: String,
        provider: com.jingjing.xinyu.data.settings.AiProvider,
        baseUrl: String,
        model: String,
        personaPrompt: String,
    ): AgentProfile {
        val now = LocalDateTime.now()
        val agent = AgentProfile(
            id = "agent-${UUID.randomUUID()}",
            name = name.trim().ifBlank { "未命名角色" },
            avatarPath = avatarPath,
            provider = provider,
            baseUrl = baseUrl,
            model = model,
            personaPrompt = personaPrompt.trim(),
            role = AgentRole.STANDARD,
            enabled = true,
            createdAt = now,
            updatedAt = now,
        )
        val conversation = Conversation(
            id = "conversation-direct-${agent.id}",
            type = ConversationType.DIRECT,
            title = agent.name,
            backgroundKey = "chat-mist-01",
            proactiveEnabled = false,
            minimumSilenceMinutes = 120,
            maxAutonomousMessages = 10,
            lastActivityAt = now,
            nextProactiveAt = now.plusYears(10),
            createdAt = now,
        )
        database.withTransaction {
            agentDao.upsert(agent.toEntity())
            conversationDao.upsert(conversation.toEntity())
            memberDao.upsert(ConversationMemberEntity(conversation.id, agent.id, 0, now.toString()))
        }
        return agent
    }

    suspend fun saveConversation(value: Conversation, memberIds: List<String>) {
        require(value.id != PRIMARY_CONVERSATION_ID || memberIds == listOf(PRIMARY_AGENT_ID)) {
            "秋叶主私聊的成员不能更改"
        }
        require(memberIds.isNotEmpty()) { "会话至少需要一个角色" }
        val now = LocalDateTime.now().toString()
        database.withTransaction {
            conversationDao.upsert(value.toEntity())
            memberDao.deleteForConversation(value.id)
            memberIds.distinct().forEachIndexed { index, agentId ->
                require(agentDao.getById(agentId) != null) { "角色不存在：$agentId" }
                memberDao.upsert(ConversationMemberEntity(value.id, agentId, index, now))
            }
        }
    }

    suspend fun deleteConversation(conversationId: String) {
        require(conversationId != PRIMARY_CONVERSATION_ID) { "秋叶主私聊不能删除" }
        database.withTransaction {
            deleteConversationData(conversationId)
        }
    }

    suspend fun deleteStandardAgent(agentId: String) {
        require(agentId != PRIMARY_AGENT_ID) { "秋叶不能删除" }
        database.withTransaction {
            val agent = requireNotNull(agentDao.getById(agentId)) { "角色不存在" }
            require(agent.role != AgentRole.PRIMARY.name) { "主角色不能删除" }
            val memberships = memberDao.getForAgent(agentId)
            memberships.forEach { membership ->
                val conversation = conversationDao.getById(membership.conversationId) ?: return@forEach
                val remainingMembers = memberDao.getForConversation(conversation.id).filterNot { it.agentId == agentId }
                when {
                    conversation.type == ConversationType.DIRECT.name -> deleteConversationData(conversation.id)
                    remainingMembers.isEmpty() -> deleteConversationData(conversation.id)
                    else -> memberDao.deleteForAgentInConversation(conversation.id, agentId)
                }
            }
            memberDao.deleteForAgent(agentId)
            memoryDao.deleteForAgent(agentId)
            agentDao.deleteStandardById(agentId)
        }
    }

    private suspend fun deleteConversationData(conversationId: String) {
        chatDao.getByConversation(conversationId).forEach { message ->
            attachmentDao.deleteForOwner("CHAT", message.id)
        }
        chatDao.deleteByConversation(conversationId)
        sessionDao.deleteByConversation(conversationId)
        memberDao.deleteForConversation(conversationId)
        conversationDao.deleteNonPrimaryById(conversationId)
    }

    suspend fun createGroup(
        title: String,
        memberIds: List<String>,
        backgroundKey: String,
        proactiveEnabled: Boolean,
        minimumSilenceMinutes: Int,
        maxAutonomousMessages: Int,
    ): Conversation {
        val now = LocalDateTime.now()
        val conversation = Conversation(
            id = "conversation-group-${UUID.randomUUID()}",
            type = ConversationType.GROUP,
            title = title.trim().ifBlank { "新的群聊" },
            backgroundKey = backgroundKey,
            proactiveEnabled = proactiveEnabled,
            minimumSilenceMinutes = minimumSilenceMinutes.coerceAtLeast(120),
            maxAutonomousMessages = maxAutonomousMessages.coerceIn(1, 20),
            lastActivityAt = now,
            nextProactiveAt = now.plusMinutes(minimumSilenceMinutes.coerceAtLeast(120).toLong()),
            createdAt = now,
        )
        saveConversation(conversation, memberIds)
        return conversation
    }

    suspend fun saveConversationMessage(value: ConversationMessage) {
        require(conversationDao.getById(value.conversationId) != null) { "会话不存在" }
        if (value.senderKind == SenderKind.AGENT) {
            require(value.senderId != null && agentDao.getById(value.senderId) != null) { "发送角色不存在" }
            require(memberDao.getForConversation(value.conversationId).any { it.agentId == value.senderId }) {
                "角色不在当前会话中"
            }
        }
        database.withTransaction {
            chatDao.upsert(value.toEntity())
            conversationDao.getById(value.conversationId)?.let { current ->
                val next = value.createdAt
                    .plusMinutes(current.minimumSilenceMinutes.coerceAtLeast(120).toLong())
                    .toString()
                conversationDao.updateActivity(current.id, value.createdAt.toString(), next)
            }
            val now = value.createdAt.toString()
            value.attachmentPaths.forEachIndexed { index, path ->
                attachmentDao.upsert(
                    AttachmentEntity(
                        id = UUID.randomUUID().toString(),
                        ownerType = "CHAT",
                        ownerId = value.id,
                        localPath = path,
                        mimeType = "image/*",
                        displayName = path.substringAfterLast('/').substringAfterLast('\\'),
                        createdAt = now,
                        sortOrder = index,
                    ),
                )
            }
        }
    }

    suspend fun getConversationHistory(conversationId: String, limit: Int = 180): List<ConversationMessage> =
        chatDao.getRecent(conversationId, limit)
            .asReversed()
            .map { it.toConversationDomain() }

    suspend fun chatEngagement(conversationId: String, now: LocalDateTime): com.jingjing.xinyu.domain.chat.ChatEngagement = database.withTransaction {
        val since = now.minusDays(7).toString()
        com.jingjing.xinyu.domain.chat.ChatEngagement(
            chatDao.lastUserAt(conversationId)?.let(LocalDateTime::parse),
            chatDao.recentUserCount(conversationId, since),
            chatDao.recentUserDays(conversationId, since),
            chatDao.lastAutonomousAt(conversationId)?.let(LocalDateTime::parse),
        )
    }

    suspend fun markConversationRead(conversationId: String) =
        chatDao.markConversationRead(conversationId, LocalDateTime.now().toString())

    suspend fun getProactiveCandidates(now: LocalDateTime): List<Conversation> =
        conversationDao.getProactiveCandidates(now.toString()).map { it.toDomain() }

    suspend fun scheduleNextProactive(conversationId: String, nextAt: LocalDateTime) =
        conversationDao.updateNextProactiveAt(conversationId, nextAt.toString())

    suspend fun saveAutonomousSession(value: AutonomousSession) = sessionDao.upsert(value.toEntity())

    /** Closes sessions left RUNNING by a killed process and prunes old bookkeeping rows. */
    suspend fun pruneAutonomousSessions(now: LocalDateTime) {
        sessionDao.finishStale(startedBefore = now.minusHours(6).toString(), endedAt = now.toString())
        sessionDao.deleteFinishedBefore(startedBefore = now.minusDays(30).toString())
    }

    suspend fun recallAgentConversationContext(
        agentId: String,
        query: String,
        currentConversationId: String,
        userName: String,
        maxCharacters: Int = 36_000,
        maxWindows: Int = 10,
        contextRadius: Int = 5,
    ): String {
        if (query.isBlank() || maxCharacters <= 0) return ""
        val allowedConversationIds = memberDao.getForAgent(agentId)
            .map { it.conversationId }
            .toSet()
        if (allowedConversationIds.isEmpty()) return ""
        val allMessages = chatDao.getForConversations(allowedConversationIds.toList())
            .map { it.toConversationDomain() }
        val recentIds = chatDao.getRecent(currentConversationId, 180).map { it.id }.toSet()
        val windows = ConversationMemoryRecall.selectWindows(
            messages = allMessages,
            query = query,
            excludedMessageIds = recentIds,
            radius = contextRadius.coerceIn(2, 12),
            maxWindows = maxWindows,
        )
        if (windows.isEmpty()) return ""
        val conversations = conversationDao.getAll().associateBy { it.id }
        val agents = agentDao.getAll().associateBy { it.id }
        return buildString {
            windows.forEachIndexed { index, window ->
                if (length >= maxCharacters) return@forEachIndexed
                val block = buildString {
                    val title = conversations[window.conversationId]?.title ?: "会话"
                    appendLine("[历史相关片段 ${index + 1} · $title]")
                    window.messages.forEach { message ->
                        val speaker = when (message.senderKind) {
                            SenderKind.USER -> userName
                            SenderKind.AGENT -> message.senderId?.let { agents[it]?.name } ?: "角色"
                            SenderKind.SYSTEM -> "App"
                        }
                        appendLine("${message.createdAt} $speaker：${message.text}")
                    }
                }
                val remaining = maxCharacters - length
                append(block.take(remaining))
            }
        }
    }

    /**
     * Chats with real user participation inside the logical-day range, for journal drafting.
     * Only the primary agent's conversations are read, matching its permission boundary.
     */
    suspend fun journalConversationContext(
        from: LocalDate,
        to: LocalDate,
        userName: String,
        maxCharacters: Int = 30_000,
    ): String {
        val start = journalWindow(from).startInclusive.toString()
        val end = journalWindow(to).endExclusive.toString()
        val conversationIds = memberDao.getForAgent(PRIMARY_AGENT_ID).map { it.conversationId }.toSet()
        val conversations = conversationDao.getAll().associateBy { it.id }
        val agents = agentDao.getAll().associateBy { it.id }
        val content = buildString {
            conversationIds.forEach { conversationId ->
                val eligible = chatDao.getBetween(conversationId, start, end).filter { entity ->
                    when (entity.senderKind) {
                        SenderKind.USER.name -> true
                        SenderKind.AGENT.name -> entity.userParticipated
                        else -> false
                    }
                }
                if (eligible.isEmpty()) return@forEach
                appendLine("[${conversations[conversationId]?.title ?: "会话"}]")
                eligible.forEach { message ->
                    val speaker = if (message.senderKind == SenderKind.USER.name) userName
                    else message.agentId?.let { agents[it]?.name } ?: "角色"
                    val time = message.createdAt.take(16).replace('T', ' ')
                    appendLine("$time $speaker：${message.text}")
                }
            }
        }
        return if (content.length <= maxCharacters) content else content.takeLast(maxCharacters)
    }

    suspend fun saveActionLog(value: AiActionLogEntity) = actionDao.upsert(value)

    suspend fun getActionLog(id: String): AiActionLogEntity? = actionDao.getById(id)

    suspend fun contextForAi(maxCharacters: Int = 12_000, referenceDate: LocalDate = logicalDate(LocalDateTime.now()), recentDays: Int = 14): String {
        val from = referenceDate.minusDays(recentDays.coerceIn(3, 60).toLong() - 1)
        val entries = entryDao.contextEntries(from.toString(), referenceDate.toString()).map { it.toDomain() }
        val journals = entries.filter { it.kind == EntryKind.JOURNAL && !it.isAiDraft }
        val notes = entries.filter { it.kind == EntryKind.NOTE }
        val ideas = entries.filter { it.kind == EntryKind.IDEA }
        val otherEntries = entries.filter { it.kind == EntryKind.WISH || (it.kind == EntryKind.JOURNAL && it.isAiDraft) }
        val states = stateDao.between(from.toString(), referenceDate.toString())
        val events = calendarDao.between(from.atStartOfDay().toString(), referenceDate.plusDays(8).atStartOfDay().toString())
        val now = referenceDate.atTime(12, 0)
        val inventory = "[本地记录读取范围] 全库已保存日记（非 AI 草稿）=${entryDao.journalCount()}；全部记录=${entryDao.count()}。下方为 $from 至 $referenceDate 的有限节选，日程另含未来七天计划；计划不表示实际发生。用 search_local_entries/read_local_entry/search_calendar 可查全库，不可据节选声称无权限。\n"
        fun record(entry: Entry) = "id=${entry.id} rev=${entry.revision} date=${entry.logicalDate} kind=${entry.kind} origin=${entry.origin} is_ai_draft=${entry.isAiDraft} title=${entry.title.take(300)}\n${RichDocumentCodec.decode(entry.documentJson, entry.plainText).plainText()}"
        // The section budget usually fits only the first few records. Defer rich-text decoding until requested.
        fun records(values: List<Entry>) = object : AbstractList<String>() {
            override val size get() = values.size
            override fun get(index: Int) = record(values[index])
        }
        if (maxCharacters < inventory.length + 64) return inventory.take(maxCharacters.coerceAtLeast(0))
        return inventory + com.jingjing.xinyu.domain.ai.LocalContextBudget.compose(
            entries = records(otherEntries),
            journals = records(journals),
            notes = records(notes),
            ideas = records(ideas),
            states = states.map { "date=${it.date} mood=${it.mood} energy=${it.energy} stress=${it.stress} social=${it.social} note=${it.note}" },
            events = events.sortedWith(compareBy<com.jingjing.xinyu.data.local.CalendarItemEntity> {
                it.isCompleted || it.startsAt < now.toString()
            }.thenBy { kotlin.math.abs(java.time.Duration.between(now, LocalDateTime.parse(it.startsAt)).toMinutes()) })
                .map { "id=${it.id} startsAt=${it.startsAt} title=${it.title} completed=${it.isCompleted}" },
            maxCharacters = maxCharacters - inventory.length,
        )
    }
}
