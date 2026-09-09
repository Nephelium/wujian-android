package com.jingjing.xinyu.data.ai

internal object ReadOnlyContextLoop {
    val toolNames = LocalEntryReader.TOOL_NAMES + "search_chat_history"

    suspend fun run(
        initial: AiCompletion,
        maxContextCharacters: Int = 12_000,
        read: suspend (ParsedToolCall) -> String,
        complete: suspend (context: String, allowMoreReads: Boolean) -> AiCompletion,
    ): AiCompletion {
        var current = initial
        val budget = maxContextCharacters.coerceAtLeast(1200)
        val results = ArrayDeque<String>()
        repeat(4) { round ->
            val calls = current.toolCalls.filter { it.name in toolNames }.take(3)
            if (calls.isEmpty()) return current
            for (call in calls) {
                val heading = "\n[只读工具 ${call.name}，参数 ${call.arguments.toString().take(500)}]\n"
                val result = read(call)
                val room = (budget - heading.length - 150).coerceAtLeast(0)
                val text = heading + result.take(room) + if (result.length > room) "\n（工具结果因本轮额度截断，不能声称已读取全文）" else ""
                while (results.isNotEmpty() && results.sumOf { it.length } + text.length > budget - 100) results.removeFirst()
                results.addLast(text)
            }
            val allowMore = round < 3
            current = complete(results.joinToString("") + if (allowMore) "" else
                "\n本轮只读查询额度已用尽，请根据实际读取部分作答；缺少信息应明确说明，不得猜测。", allowMore)
        }
        return current
    }
}
