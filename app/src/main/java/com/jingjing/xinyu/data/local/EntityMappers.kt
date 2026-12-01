package com.jingjing.xinyu.data.local

import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.AgentMemory
import com.jingjing.xinyu.domain.model.AgentMemoryCategory
import com.jingjing.xinyu.domain.model.AgentMemorySource
import com.jingjing.xinyu.domain.model.AiActionRecord
import com.jingjing.xinyu.domain.model.ChatMessage
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.MessageStatus
import com.jingjing.xinyu.domain.model.Speaker
import com.jingjing.xinyu.domain.model.StateSource
import com.jingjing.xinyu.data.settings.AiProvider
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.AgentRole
import com.jingjing.xinyu.domain.chat.AutonomousSession
import com.jingjing.xinyu.domain.chat.AutonomousSessionStatus
import com.jingjing.xinyu.domain.chat.AutonomousTrigger
import com.jingjing.xinyu.domain.chat.Conversation
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.ConversationType
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.SenderKind
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalDateTime

private fun List<String>.toJson(): String = JSONArray(this).toString()

private fun String.fromJsonList(): List<String> = runCatching {
    val array = JSONArray(this)
    buildList {
        for (index in 0 until array.length()) add(array.getString(index))
    }
}.getOrDefault(emptyList())

fun EntryEntity.toDomain(): Entry = Entry(
    id = id,
    kind = runCatching { EntryKind.valueOf(kind) }.getOrDefault(EntryKind.NOTE),
    title = title,
    plainText = plainText,
    logicalDate = LocalDate.parse(logicalDate),
    updatedAt = LocalDateTime.parse(updatedAt),
    tags = tagsJson.fromJsonList(),
    origin = origin,
    revision = revision,
    isAiDraft = isAiDraft,
    documentJson = documentJson,
    attachmentPaths = attachmentPathsJson.fromJsonList(),
)

fun Entry.toEntity(): EntryEntity = EntryEntity(
    id = id,
    kind = kind.name,
    title = title,
    documentJson = documentJson,
    plainText = plainText,
    logicalDate = logicalDate.toString(),
    updatedAt = updatedAt.toString(),
    tagsJson = tags.toJson(),
    origin = origin,
    revision = revision,
    isAiDraft = isAiDraft,
    attachmentPathsJson = attachmentPaths.toJson(),
)

fun DailyStateEntity.toDomain(): DailyState = DailyState(
    date = LocalDate.parse(date),
    mood = mood,
    energy = energy,
    stress = stress,
    social = social,
    sleep = sleep,
    source = runCatching { StateSource.valueOf(source) }.getOrDefault(StateSource.SELF),
    confidence = confidence,
    note = note,
)

fun DailyState.toEntity(): DailyStateEntity = DailyStateEntity(
    date = date.toString(),
    mood = mood,
    energy = energy,
    stress = stress,
    social = social,
    sleep = sleep,
    source = source.name,
    confidence = confidence,
    note = note,
)

fun CalendarItemEntity.toDomain(): CalendarItem = CalendarItem(
    id = id,
    title = title,
    startsAt = LocalDateTime.parse(startsAt),
    accent = accent,
    durationMinutes = durationMinutes,
    isCompleted = isCompleted,
)

fun CalendarItem.toEntity(): CalendarItemEntity = CalendarItemEntity(
    id = id,
    title = title,
    startsAt = startsAt.toString(),
    durationMinutes = durationMinutes,
    accent = accent,
    isCompleted = isCompleted,
)

fun AgentMemoryEntity.toDomain(): AgentMemory = AgentMemory(
    id = id,
    agentId = agentId,
    content = content,
    category = runCatching { AgentMemoryCategory.valueOf(category) }.getOrDefault(AgentMemoryCategory.OTHER),
    importance = importance.coerceIn(1, 5),
    source = runCatching { AgentMemorySource.valueOf(source) }.getOrDefault(AgentMemorySource.AGENT),
    createdAt = LocalDateTime.parse(createdAt),
    updatedAt = LocalDateTime.parse(updatedAt),
)

fun AgentMemory.toEntity(): AgentMemoryEntity = AgentMemoryEntity(
    id = id,
    agentId = agentId,
    content = content,
    category = category.name,
    importance = importance,
    source = source.name,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
)

fun ChatMessageEntity.toDomain(): ChatMessage = ChatMessage(
    id = id,
    speaker = runCatching { Speaker.valueOf(speaker) }.getOrDefault(Speaker.USER),
    text = text,
    createdAt = LocalDateTime.parse(createdAt),
    attachmentPaths = attachmentPathsJson.fromJsonList(),
    status = runCatching { MessageStatus.valueOf(status) }.getOrDefault(MessageStatus.SENT),
)

fun ChatMessage.toEntity(): ChatMessageEntity = ChatMessageEntity(
    id = id,
    speaker = speaker.name,
    text = text,
    createdAt = createdAt.toString(),
    attachmentPathsJson = attachmentPaths.toJson(),
    status = status.name,
    conversationId = PRIMARY_CONVERSATION_ID,
    senderKind = if (speaker == Speaker.USER) SenderKind.USER.name else SenderKind.AGENT.name,
    agentId = if (speaker == Speaker.COMPANION) PRIMARY_AGENT_ID else null,
    userParticipated = true,
)

fun AgentEntity.toDomain(): AgentProfile = AgentProfile(
    id = id,
    name = name,
    avatarPath = avatarPath,
    provider = runCatching { AiProvider.valueOf(provider) }.getOrDefault(AiProvider.CUSTOM),
    baseUrl = baseUrl,
    model = model,
    personaPrompt = personaPrompt,
    role = runCatching { AgentRole.valueOf(role) }.getOrDefault(AgentRole.STANDARD),
    enabled = enabled,
    createdAt = LocalDateTime.parse(createdAt),
    updatedAt = LocalDateTime.parse(updatedAt),
)

fun AgentProfile.toEntity(): AgentEntity = AgentEntity(
    id = id,
    name = name,
    avatarPath = avatarPath,
    provider = provider.name,
    baseUrl = baseUrl,
    model = model,
    personaPrompt = personaPrompt,
    role = role.name,
    enabled = enabled,
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
)

fun ConversationEntity.toDomain(): Conversation = Conversation(
    id = id,
    type = runCatching { ConversationType.valueOf(type) }.getOrDefault(ConversationType.DIRECT),
    title = title,
    backgroundKey = backgroundKey,
    proactiveEnabled = proactiveEnabled,
    minimumSilenceMinutes = minimumSilenceMinutes.coerceAtLeast(120),
    maxAutonomousMessages = maxAutonomousMessages.coerceIn(1, 20),
    lastActivityAt = LocalDateTime.parse(lastActivityAt),
    nextProactiveAt = LocalDateTime.parse(nextProactiveAt),
    createdAt = LocalDateTime.parse(createdAt),
    isPinned = isPinned,
)

fun Conversation.toEntity(): ConversationEntity = ConversationEntity(
    id = id,
    type = type.name,
    title = title,
    backgroundKey = backgroundKey,
    proactiveEnabled = proactiveEnabled,
    minimumSilenceMinutes = minimumSilenceMinutes,
    maxAutonomousMessages = maxAutonomousMessages,
    lastActivityAt = lastActivityAt.toString(),
    nextProactiveAt = nextProactiveAt.toString(),
    createdAt = createdAt.toString(),
    isPinned = isPinned,
)

fun ChatMessageEntity.toConversationDomain(): ConversationMessage = ConversationMessage(
    id = id,
    conversationId = conversationId,
    senderKind = runCatching { SenderKind.valueOf(senderKind) }.getOrDefault(SenderKind.USER),
    senderId = agentId,
    text = text,
    createdAt = LocalDateTime.parse(createdAt),
    attachmentPaths = attachmentPathsJson.fromJsonList(),
    status = status,
    sessionId = sessionId,
    mentionsUser = mentionsUser,
    readAt = readAt?.let(LocalDateTime::parse),
    userParticipated = userParticipated,
)

fun ConversationMessage.toEntity(): ChatMessageEntity = ChatMessageEntity(
    id = id,
    speaker = if (senderKind == SenderKind.USER) Speaker.USER.name else Speaker.COMPANION.name,
    text = text,
    createdAt = createdAt.toString(),
    attachmentPathsJson = attachmentPaths.toJson(),
    status = status,
    conversationId = conversationId,
    senderKind = senderKind.name,
    agentId = senderId,
    sessionId = sessionId,
    mentionsUser = mentionsUser,
    readAt = readAt?.toString(),
    userParticipated = userParticipated,
)

fun AutonomousSessionEntity.toDomain(): AutonomousSession = AutonomousSession(
    id = id,
    conversationId = conversationId,
    trigger = runCatching { AutonomousTrigger.valueOf(trigger) }.getOrDefault(AutonomousTrigger.BACKGROUND),
    maxMessages = maxMessages,
    usedMessages = usedMessages,
    consecutivePasses = consecutivePasses,
    userParticipated = userParticipated,
    status = runCatching { AutonomousSessionStatus.valueOf(status) }.getOrDefault(AutonomousSessionStatus.FAILED),
    startedAt = LocalDateTime.parse(startedAt),
    endedAt = endedAt?.let(LocalDateTime::parse),
)

fun AutonomousSession.toEntity(): AutonomousSessionEntity = AutonomousSessionEntity(
    id = id,
    conversationId = conversationId,
    trigger = trigger.name,
    maxMessages = maxMessages,
    usedMessages = usedMessages,
    consecutivePasses = consecutivePasses,
    userParticipated = userParticipated,
    status = status.name,
    startedAt = startedAt.toString(),
    endedAt = endedAt?.toString(),
)

fun AiActionLogEntity.toDomain(): AiActionRecord = AiActionRecord(
    id = id,
    callId = callId,
    toolName = toolName,
    reason = reason,
    targetId = targetId,
    status = status,
    createdAt = LocalDateTime.parse(createdAt),
    undoneAt = undoneAt?.let(LocalDateTime::parse),
)
