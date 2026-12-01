package com.jingjing.xinyu.domain.ai

/** Input records are ordered by relevance. Never cut a record ID or let one section evict another. */
object LocalContextBudget {
    fun compose(entries: List<String>, states: List<String>, events: List<String>, maxCharacters: Int, journals: List<String> = emptyList(), notes: List<String> = emptyList(), ideas: List<String> = emptyList()): String {
        if (maxCharacters < 64) return ""
        val sections = listOf("已保存日记（非 AI 草稿）" to journals, "随手记与备忘" to notes, "灵感" to ideas, "其他记录与 AI 草稿（不可直接当作事实）" to entries, "每日状态" to states, "日历" to events)
        val weights = listOf(0.30, 0.15, 0.10, 0.10, 0.10, 0.25)
        val activeWeight = sections.indices.filter { sections[it].second.isNotEmpty() }.sumOf { weights[it] }
        if (activeWeight == 0.0) return ""
        return buildString {
            sections.forEachIndexed { index, (title, records) ->
                if (records.isEmpty()) return@forEachIndexed
                val budget = (maxCharacters * weights[index] / activeWeight).toInt()
                val header = "[$title]\n"
                val omission = "（另有内容未纳入，请勿据此推断不存在）\n"
                var remaining = budget - header.length - omission.length
                val included = StringBuilder()
                var omitted = false
                for (recordIndex in records.indices) {
                    if (remaining <= 0) {
                        omitted = true
                        break
                    }
                    val record = records[recordIndex]
                    if (record.length + 1 <= remaining) {
                        included.appendLine(record)
                        remaining -= record.length + 1
                    } else {
                        // Keep the highest-priority record's complete metadata and an explicit excerpt.
                        val headerEnd = record.indexOf('\n')
                        if (included.isEmpty() && headerEnd >= 0 && headerEnd + 24 < remaining) {
                            included.append(record.take(remaining - 12)).append("…（正文节选）\n")
                            remaining = 0
                        }
                        omitted = true
                    }
                }
                if (budget >= header.length + omission.length) {
                    append(header)
                    append(included)
                    if (omitted) append(omission)
                }
            }
        }
    }
}
