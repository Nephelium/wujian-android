package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.WujianRepository
import com.jingjing.xinyu.data.local.AiActionLogEntity
import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.AgentMemory
import com.jingjing.xinyu.domain.model.AgentMemoryCategory
import com.jingjing.xinyu.domain.model.AgentMemorySource
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import com.jingjing.xinyu.domain.ai.AiEntryEdit
import kotlinx.coroutines.CancellationException
import com.jingjing.xinyu.domain.model.StateSource
import org.json.JSONObject
import org.json.JSONArray
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import java.time.LocalDate
import java.util.UUID

data class ToolExecution(
    val logId: String?,
    val success: Boolean,
    val message: String,
)

class AiToolExecutor(private val repository: WujianRepository) {
    suspend fun execute(call: ParsedToolCall, callerAgentId: String): ToolExecution = runCatching {
        call.argumentError?.let { problem -> error("${call.name} 未执行：$problem") }
        repository.inTransaction {
        when (call.name) {
            "save_agent_memory" -> saveAgentMemory(call, callerAgentId)
            else -> {
                require(callerAgentId == PRIMARY_AGENT_ID) { "只有秋叶可以修改日记、备忘、日程或每日状态" }
                executePrimaryTool(call)
            }
        }
        }
    }.getOrElse { error ->
        if (error is CancellationException) throw error
        ToolExecution(logId = null, success = false, message = error.message ?: "工具执行失败")
    }

    private suspend fun executePrimaryTool(call: ParsedToolCall): ToolExecution =
        when (call.name) {
            "create_entry" -> createEntry(call)
            "update_entry" -> updateEntry(call)
            "create_calendar_event" -> createCalendarEvent(call)
            "create_calendar_events" -> createCalendarEvents(call)
            "save_daily_state" -> saveDailyState(call)
            else -> error("不支持的工具：${call.name}")
        }

    suspend fun undo(logId: String): ToolExecution = runCatching {
        repository.inTransaction {
            val log = requireNotNull(repository.getActionLog(logId)) { "找不到这条操作记录" }
            require(log.undoneAt == null) { "这条操作已经撤销" }
            val conflict = "内容已有后续修改或已删除，为保留新内容，本次未撤销"
            when (log.toolName) {
                "create_entry", "update_entry" -> {
                    val current = requireNotNull(log.targetId?.let { repository.getEntry(it) }) { conflict }
                    require(encodeEntry(current) == log.afterJson) { conflict }
                    if (log.toolName == "create_entry") repository.deleteEntry(current.id)
                    else {
                        val before = decodeEntry(requireNotNull(log.beforeJson))
                        repository.saveEntry(
                            id = current.id, kind = before.kind, title = before.title,
                            document = RichDocumentCodec.decode(before.documentJson, before.plainText),
                            isAiDraft = before.isAiDraft, editedByUser = false, expectedRevision = current.revision,
                        )
                    }
                }
                "create_calendar_event" -> {
                    val current = requireNotNull(log.targetId?.let { repository.getCalendarItem(it) }) { conflict }
                    require(encodeCalendar(current) == log.afterJson) { conflict }
                    repository.deleteCalendarItem(current.id)
                }
                "create_calendar_events" -> {
                    val snapshots = JSONArray(requireNotNull(log.afterJson))
                    val ids = (0 until snapshots.length()).map { index ->
                        val snapshot = snapshots.optJSONObject(index)
                            ?: error("旧版批量操作缺少完整快照，请在日历中逐项检查")
                        val current = requireNotNull(repository.getCalendarItem(snapshot.getString("id"))) { conflict }
                        require(encodeCalendar(current) == snapshot.toString()) { conflict }
                        current.id
                    }
                    ids.forEach { repository.deleteCalendarItem(it) }
                }
                "save_agent_memory" -> {
                    val current = requireNotNull(log.targetId?.let { repository.getAgentMemory(it) }) { conflict }
                    require(encodeAgentMemory(current) == log.afterJson) { conflict }
                    if (log.beforeJson == null) repository.deleteAgentMemory(current.id)
                    else repository.saveAgentMemory(decodeAgentMemory(log.beforeJson))
                }
                "save_daily_state" -> {
                    val date = LocalDate.parse(requireNotNull(log.targetId))
                    val current = requireNotNull(repository.getDailyState(date)) { conflict }
                    require(encodeDailyState(current) == log.afterJson) { conflict }
                    if (log.beforeJson == null) repository.deleteDailyState(date)
                    else repository.saveDailyState(decodeDailyState(log.beforeJson))
                }
                else -> error("这类操作暂不支持撤销")
            }
            repository.saveActionLog(log.copy(status = "UNDONE", undoneAt = LocalDateTime.now().toString()))
            ToolExecution(log.id, true, "已撤销：${log.reason}")
        }
    }.getOrElse {
        if (it is CancellationException) throw it
        ToolExecution(logId, false, "撤销失败：${it.message.orEmpty()}")
    }

    private suspend fun createEntry(call: ParsedToolCall): ToolExecution {
        val args = call.arguments
        val kind = EntryKind.valueOf(args.getString("kind"))
        val title = args.getString("title").trim()
        val plainText = args.getString("plain_text").trim()
        require(title.isNotBlank() || plainText.isNotBlank()) { "标题和正文不能同时为空" }
        val created = repository.saveEntry(
            id = null,
            kind = kind,
            title = title,
            document = RichDocument.fromPlainText(plainText),
            isAiDraft = kind == EntryKind.JOURNAL, editedByUser = false,
        )
        val log = newLog(call, created.id, before = null, after = encodeEntry(created))
        repository.saveActionLog(log)
        return ToolExecution(log.id, true, "已新建“${created.title}”，可以撤销")
    }

    private suspend fun updateEntry(call: ParsedToolCall): ToolExecution {
        val args = call.arguments
        val id = args.getString("entry_id")
        val expectedRevision = args.getInt("expected_revision")
        val old = repository.getEntry(id) ?: error("记录不存在：$id")
        require(old.revision == expectedRevision) { "记录已被修改，请重新读取后再试" }
        val edit = AiEntryEdit.apply(
            oldTitle = old.title,
            oldDocument = RichDocumentCodec.decode(old.documentJson, old.plainText),
            requestedTitle = args.optionalString("title"),
            requestedPlainText = args.optionalString("plain_text"),
        )
        val updated = repository.saveEntry(
            id = old.id,
            kind = old.kind,
            title = edit.title,
            document = edit.document,
            expectedRevision = expectedRevision,
            isAiDraft = old.isAiDraft, editedByUser = false,
        )
        val log = newLog(call, old.id, encodeEntry(old), encodeEntry(updated))
        repository.saveActionLog(log)
        return ToolExecution(log.id, true, "已修改“${updated.title}”，可以撤销")
    }

    private suspend fun createCalendarEvent(call: ParsedToolCall): ToolExecution {
        val args = call.arguments
        val title = args.getString("title").trim()
        val startsAt = LocalDateTime.parse(args.getString("starts_at"))
        val duration = args.getInt("duration_minutes")
        require(title.isNotBlank()) { "日程标题不能为空" }
        require(startsAt.year in 2000..2100) { "日程年份不合理：${startsAt.year}" }
        require(duration in 1..1440) { "日程时长必须在 1 到 1440 分钟之间" }
        val item = CalendarItem(
            id = UUID.randomUUID().toString(),
            title = title,
            startsAt = startsAt,
            durationMinutes = duration,
            accent = 0xFF747BA8,
        )
        repository.saveCalendarItem(item)
        val persisted = requireNotNull(repository.getCalendarItem(item.id)) { "日程保存后回读失败" }
        require(persisted == item) { "日程保存结果与请求不一致" }
        val log = newLog(call, persisted.id, before = null, after = encodeCalendar(persisted))
        repository.saveActionLog(log)
        return ToolExecution(log.id, true, "App 已验证写入：${formatCalendar(persisted)}；可以撤销")
    }

    private suspend fun createCalendarEvents(call: ParsedToolCall): ToolExecution {
        val eventsJson = call.arguments.getJSONArray("events")
        require(eventsJson.length() in 2..30) { "批量日程数量必须在 2 到 30 条之间" }
        val items = buildList {
            for (index in 0 until eventsJson.length()) {
                val source = eventsJson.getJSONObject(index)
                val title = source.getString("title").trim()
                val startsAt = LocalDateTime.parse(source.getString("starts_at"))
                val duration = source.getInt("duration_minutes")
                require(title.isNotBlank()) { "第 ${index + 1} 条日程标题不能为空" }
                require(startsAt.year in 2000..2100) { "第 ${index + 1} 条日程年份不合理：${startsAt.year}" }
                require(duration in 1..1440) { "第 ${index + 1} 条日程时长必须在 1 到 1440 分钟之间" }
                add(
                    CalendarItem(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        startsAt = startsAt,
                        durationMinutes = duration,
                        accent = 0xFF747BA8,
                    ),
                )
            }
        }
        repository.saveCalendarItems(items)
        val persisted = items.map { item ->
            requireNotNull(repository.getCalendarItem(item.id)) { "“${item.title}”保存后回读失败" }
        }
        require(persisted == items) { "批量日程保存结果与请求不一致" }
        val log = newLog(
            call = call,
            targetId = null,
            before = null,
            after = JSONArray(persisted.map { JSONObject(encodeCalendar(it)) }).toString(),
        )
        repository.saveActionLog(log)
        val range = persisted.minOf { it.startsAt }.toLocalDate().let { first ->
            val last = persisted.maxOf { it.startsAt }.toLocalDate()
            if (first == last) first.toString() else "$first 至 $last"
        }
        return ToolExecution(
            log.id,
            true,
            "App 已验证批量写入 ${persisted.size} 条日程（$range）：${persisted.joinToString("、") { it.title }}；可以撤销",
        )
    }

    private suspend fun saveAgentMemory(call: ParsedToolCall, callerAgentId: String): ToolExecution {
        val args = call.arguments
        val memoryId = args.optString("memory_id").trim().takeIf { it.isNotBlank() }
        val previous = memoryId?.let { id ->
            requireNotNull(repository.getAgentMemory(id)) { "要修改的记忆不存在" }.also { memory ->
                require(memory.agentId == callerAgentId) { "不能读取或修改其他角色的记忆" }
            }
        }
        val content = args.getString("content").trim()
        require(content.isNotBlank()) { "记忆正文不能为空" }
        require(content.length <= 2_000) { "单条记忆不能超过 2000 字" }
        val now = LocalDateTime.now()
        val memory = AgentMemory(
            id = previous?.id ?: "memory-${UUID.randomUUID()}",
            agentId = callerAgentId,
            content = content,
            category = AgentMemoryCategory.valueOf(args.getString("category")),
            importance = args.getInt("importance").coerceIn(1, 5),
            source = AgentMemorySource.AGENT,
            createdAt = previous?.createdAt ?: now,
            updatedAt = now,
        )
        val persisted = repository.saveAgentMemory(memory)
        require(persisted.agentId == callerAgentId) { "记忆归属校验失败" }
        val log = newLog(call, persisted.id, previous?.let(::encodeAgentMemory), encodeAgentMemory(persisted))
        repository.saveActionLog(log)
        return ToolExecution(log.id, true, "App 已验证${if (previous == null) "记住" else "更新记忆"}：${persisted.content.take(80)}")
    }

    private suspend fun saveDailyState(call: ParsedToolCall): ToolExecution {
        val args = call.arguments
        val date = LocalDate.parse(args.getString("date"))
        require(date.year in 2000..2100) { "日期年份不合理：${date.year}" }
        val mood = args.getInt("mood")
        val energy = args.getInt("energy")
        val stress = args.getInt("stress")
        val social = args.getInt("social")
        require(mood in -3..3) { "心情必须在 -3 到 3 之间" }
        require(energy in 0..5 && stress in 0..5 && social in 0..5) { "精力、压力和社交意愿必须在 0 到 5 之间" }
        val old = repository.getDailyState(date)
        val state = DailyState(
            date = date,
            mood = mood,
            energy = energy,
            stress = stress,
            social = social,
            sleep = old?.sleep ?: 3,
            source = StateSource.AI_INFERRED,
            confidence = 0.65f,
            note = args.optString("note").trim(),
        )
        repository.saveDailyState(state)
        val log = newLog(call, date.toString(), old?.let(::encodeDailyState), encodeDailyState(state))
        repository.saveActionLog(log)
        return ToolExecution(log.id, true, "已记录 ${date} 的心情与状态，可以撤销或在主页调整")
    }

    private fun newLog(call: ParsedToolCall, targetId: String?, before: String?, after: String?): AiActionLogEntity =
        AiActionLogEntity(
            id = UUID.randomUUID().toString(),
            callId = call.callId,
            toolName = call.name,
            reason = call.arguments.optString("reason", "AI 应用户要求执行"),
            targetId = targetId,
            beforeJson = before,
            afterJson = after,
            status = "EXECUTED",
            createdAt = LocalDateTime.now().toString(),
            undoneAt = null,
        )

    private fun encodeEntry(entry: Entry): String = JSONObject()
        .put("id", entry.id)
        .put("kind", entry.kind.name)
        .put("title", entry.title)
        .put("plainText", entry.plainText)
        .put("documentJson", entry.documentJson)
        .put("logicalDate", entry.logicalDate.toString())
        .put("revision", entry.revision)
        .put("isAiDraft", entry.isAiDraft)
        .toString()

    private fun decodeEntry(value: String): Entry {
        val source = JSONObject(value)
        return Entry(
            id = source.getString("id"),
            kind = EntryKind.valueOf(source.getString("kind")),
            title = source.getString("title"),
            plainText = source.getString("plainText"),
            documentJson = source.optString("documentJson"),
            logicalDate = java.time.LocalDate.parse(source.getString("logicalDate")),
            updatedAt = LocalDateTime.now(),
            revision = source.optInt("revision"),
            isAiDraft = source.optBoolean("isAiDraft"),
        )
    }

    private fun encodeCalendar(item: CalendarItem): String = JSONObject()
        .put("id", item.id)
        .put("title", item.title)
        .put("startsAt", item.startsAt.toString())
        .put("durationMinutes", item.durationMinutes)
        .put("isCompleted", item.isCompleted)
        .put("accent", item.accent)
        .toString()

    private fun formatCalendar(item: CalendarItem): String =
        "${item.startsAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))} · ${item.title}"

    private fun encodeAgentMemory(memory: AgentMemory): String = JSONObject()
        .put("id", memory.id)
        .put("agentId", memory.agentId)
        .put("content", memory.content)
        .put("category", memory.category.name)
        .put("importance", memory.importance)
        .put("source", memory.source.name)
        .put("createdAt", memory.createdAt.toString())
        .put("updatedAt", memory.updatedAt.toString())
        .toString()

    private fun decodeAgentMemory(value: String): AgentMemory {
        val source = JSONObject(value)
        return AgentMemory(
            id = source.getString("id"),
            agentId = source.getString("agentId"),
            content = source.getString("content"),
            category = AgentMemoryCategory.valueOf(source.getString("category")),
            importance = source.getInt("importance"),
            source = AgentMemorySource.valueOf(source.getString("source")),
            createdAt = LocalDateTime.parse(source.getString("createdAt")),
            updatedAt = LocalDateTime.parse(source.getString("updatedAt")),
        )
    }

    private fun encodeDailyState(state: DailyState): String = JSONObject()
        .put("date", state.date.toString())
        .put("mood", state.mood)
        .put("energy", state.energy)
        .put("stress", state.stress)
        .put("social", state.social)
        .put("sleep", state.sleep)
        .put("source", state.source.name)
        .put("confidence", state.confidence)
        .put("note", state.note)
        .toString()

    private fun decodeDailyState(value: String): DailyState {
        val source = JSONObject(value)
        return DailyState(
            date = LocalDate.parse(source.getString("date")),
            mood = source.getInt("mood"),
            energy = source.getInt("energy"),
            stress = source.getInt("stress"),
            social = source.getInt("social"),
            sleep = source.optInt("sleep", 3),
            source = StateSource.valueOf(source.getString("source")),
            confidence = if (source.isNull("confidence")) null else source.getDouble("confidence").toFloat(),
            note = source.optString("note"),
        )
    }
}

private fun JSONObject.optionalString(name: String): String? =
    if (has(name) && !isNull(name)) getString(name) else null
