package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.data.WujianRepository
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Reads app records only. It never mutates entries or creates an action receipt. */
class LocalEntryReader(private val repository: WujianRepository) {
    suspend fun execute(call: ParsedToolCall, callerAgentId: String, maxCharacters: Int = 12_000): String = try {
        require(callerAgentId == PRIMARY_AGENT_ID) { "当前角色没有本地记录读取权限" }
        call.argumentError?.let { problem -> error(problem) }
        when (call.name) {
            SEARCH -> search(call.arguments, maxCharacters)
            READ -> read(call.arguments, maxCharacters)
            CALENDAR -> calendar(call.arguments, maxCharacters)
            else -> error("不支持的只读工具")
        }.put("source", "APP_LOCAL_ENTRY").put("success", true).toString()
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        JSONObject().put("source", "APP_LOCAL_ENTRY").put("success", false)
            .put("error", error.message ?: "读取失败").toString()
    }

    private suspend fun search(args: JSONObject, maxCharacters: Int): JSONObject {
        val query = args.optString("query").trim().take(200)
        val kind = args.optString("kind").trim().takeIf { it.isNotEmpty() && it != "ALL" }?.let(EntryKind::valueOf)
        val from = args.optString("date_from").takeIf(String::isNotBlank)?.let(LocalDate::parse)
        val to = args.optString("date_to").takeIf(String::isNotBlank)?.let(LocalDate::parse)
        require(from == null || to == null || !from.isAfter(to)) { "日期范围起点不能晚于终点" }
        val aiDraft = if (args.has("is_ai_draft") && !args.isNull("is_ai_draft")) args.getBoolean("is_ai_draft") else null
        val offset = args.optInt("offset", 0).coerceAtLeast(0)
        val limit = minOf(args.optInt("limit", 6).coerceIn(1, 12), ((maxCharacters - 500) / 1000).coerceAtLeast(1))
        val terms = query.split(Regex("\\s+")).filter(String::isNotBlank).take(8)
        // Metadata filters run first; each remaining rich document is decoded once.
        var total = 0
        val page = mutableListOf<Pair<Entry, String>>()
        repository.entries.first().forEach { entry ->
            if (kind != null && entry.kind != kind || from != null && entry.logicalDate.isBefore(from) ||
                to != null && entry.logicalDate.isAfter(to) || aiDraft != null && entry.isAiDraft != aiDraft) return@forEach
            val body by lazy { entry.readableBody() }
            if (!terms.all { term -> entry.title.contains(term, true) || body.contains(term, true) }) return@forEach
            if (total >= offset && page.size < limit) page += entry to body
            total++
        }
        return JSONObject().put("query", query).put("total_matches", total).put("offset", offset)
            .put("next_offset", if (offset.toLong() + page.size < total) offset + page.size else JSONObject.NULL)
            .put("entries", JSONArray(page.map { (entry, body) ->
                val hit = terms.map { body.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull() ?: 0
                val start = (hit - 80).coerceAtLeast(0)
                entry.metadata().put("excerpt", body.drop(start).take(400)).put("excerpt_offset", start)
                    .put("total_characters", body.length).put("has_more", start > 0 || body.length > 400)
            }))
            .put("note", "结果来自本机已保存记录，空结果仅表示本次条件无匹配；需要正文请用 read_local_entry。")
    }

    private suspend fun read(args: JSONObject, maxCharacters: Int): JSONObject {
        val entry = requireNotNull(repository.getEntry(args.getString("entry_id"))) { "这条记录不存在或已删除" }
        val body = entry.readableBody()
        val offset = args.optInt("offset", 0)
        require(offset in 0..body.length) { "正文偏移超出范围，请从 0 开始读取" }
        val limit = minOf(args.optInt("limit", 6000).coerceIn(1, 8000), (maxCharacters - 1000).coerceAtLeast(100))
        val text = body.drop(offset).take(limit)
        val next = offset + text.length
        return entry.metadata().put("plain_text", text).put("offset", offset).put("total_characters", body.length)
            .put("next_offset", if (next < body.length) next else JSONObject.NULL).put("has_more", next < body.length)
            .put("attachment_count", entry.attachmentPaths.size)
            .put("note", "正文来自保存的富文档；图片本身的像素未在此文字工具中识别。is_ai_draft 表示草稿状态，不等同于作者身份。")
    }

    private fun Entry.metadata() = JSONObject().put("entry_id", id).put("revision", revision)
        .put("date", logicalDate.toString()).put("kind", kind.name).put("title", title.take(300))
        .put("is_ai_draft", isAiDraft).put("origin", origin)

    private suspend fun calendar(args: JSONObject, maxCharacters: Int): JSONObject {
        val query = args.optString("query").trim().take(200)
        val from = args.optString("date_from").takeIf(String::isNotBlank)?.let(LocalDate::parse)
        val to = args.optString("date_to").takeIf(String::isNotBlank)?.let(LocalDate::parse)
        require(from == null || to == null || !from.isAfter(to)) { "日期范围起点不能晚于终点" }
        val offset = args.optInt("offset", 0).coerceAtLeast(0)
        val limit = minOf(args.optInt("limit", 6).coerceIn(1, 12), ((maxCharacters - 300) / 600).coerceAtLeast(1))
        val matches = repository.calendarItems.first().filter {
            (from == null || !it.startsAt.toLocalDate().isBefore(from)) && (to == null || !it.startsAt.toLocalDate().isAfter(to)) && it.title.contains(query, ignoreCase = true)
        }
        val page = matches.drop(offset).take(limit)
        return JSONObject().put("total_matches", matches.size).put("offset", offset)
            .put("next_offset", if (offset.toLong() + page.size < matches.size) offset + page.size else JSONObject.NULL)
            .put("events", JSONArray(page.map { JSONObject().put("id", it.id).put("title", it.title.take(300))
                .put("starts_at", it.startsAt.toString()).put("duration_minutes", it.durationMinutes).put("is_completed", it.isCompleted) }))
    }

    companion object {
        const val SEARCH = "search_local_entries"
        const val READ = "read_local_entry"
        const val CALENDAR = "search_calendar"
        val TOOL_NAMES = setOf(SEARCH, READ, CALENDAR)
    }
}

internal fun Entry.readableBody(): String = RichDocumentCodec.decode(documentJson, plainText).plainText()
