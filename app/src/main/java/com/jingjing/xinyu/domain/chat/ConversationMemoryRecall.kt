package com.jingjing.xinyu.domain.chat

import kotlin.math.ln

data class ConversationRecallWindow(
    val conversationId: String,
    val messages: List<ConversationMessage>,
    val relevance: Double,
)

/**
 * Selects old conversation windows without changing the database schema.
 *
 * Chinese text is searched with overlapping 2–4 character terms, while Latin
 * text is searched by words. The scorer discounts terms that occur in nearly
 * every message and returns the matching message together with neighbouring
 * turns so the model never receives an isolated quotation as "memory".
 */
object ConversationMemoryRecall {
    private val ignoredTerms = setOf(
        "什么", "怎么", "可以", "那个", "这个", "我们", "你们", "他们", "之前", "以前",
        "记得", "聊过", "事情", "时候", "关于", "一下", "还是", "有没有", "是不是", "然后",
        "已经", "现在", "觉得", "知道", "的话", "一个", "一些", "这样", "那样",
    )

    fun selectWindows(
        messages: List<ConversationMessage>,
        query: String,
        excludedMessageIds: Set<String> = emptySet(),
        radius: Int = 5,
        maxWindows: Int = 8,
    ): List<ConversationRecallWindow> {
        if (query.isBlank() || messages.isEmpty() || maxWindows <= 0) return emptyList()
        val terms = searchTerms(query)
        if (terms.isEmpty()) return emptyList()
        val searchable = messages.filterNot { it.id in excludedMessageIds || it.text.isBlank() }
        if (searchable.isEmpty()) return emptyList()
        val normalizedTexts = searchable.associate { it.id to normalize(it.text) }
        val documentFrequency = terms.associateWith { term ->
            normalizedTexts.values.count { term in it }.coerceAtLeast(1)
        }
        val normalizedQuery = normalize(query)
        val scored = searchable.mapNotNull { message ->
            val text = normalizedTexts.getValue(message.id)
            var score = if (normalizedQuery.length >= 4 && normalizedQuery in text) 80.0 else 0.0
            terms.forEach { term ->
                val occurrences = text.windowed(term.length, 1, partialWindows = false).count { it == term }
                if (occurrences > 0) {
                    val inverseFrequency = ln((searchable.size + 1.0) / (documentFrequency.getValue(term) + 1.0)) + 1.0
                    score += occurrences.coerceAtMost(3) * term.length * inverseFrequency
                }
            }
            message.takeIf { score > 0.0 }?.let { ScoredMessage(it, score) }
        }.sortedWith(compareByDescending<ScoredMessage> { it.score }.thenByDescending { it.message.createdAt })

        val grouped = messages.groupBy { it.conversationId }
            .mapValues { (_, values) -> values.sortedBy { it.createdAt } }
        val occupiedIds = mutableSetOf<String>()
        return buildList {
            scored.forEach { anchor ->
                if (size >= maxWindows) return@forEach
                val conversation = grouped[anchor.message.conversationId].orEmpty()
                val anchorIndex = conversation.indexOfFirst { it.id == anchor.message.id }
                if (anchorIndex < 0) return@forEach
                val start = (anchorIndex - radius.coerceAtLeast(0)).coerceAtLeast(0)
                val end = (anchorIndex + radius.coerceAtLeast(0)).coerceAtMost(conversation.lastIndex)
                val window = conversation.subList(start, end + 1)
                    .filterNot { it.id in excludedMessageIds }
                if (window.isEmpty() || window.any { it.id in occupiedIds }) return@forEach
                occupiedIds += window.map { it.id }
                add(ConversationRecallWindow(anchor.message.conversationId, window, anchor.score))
            }
        }
    }

    internal fun searchTerms(query: String): Set<String> {
        val normalized = normalize(query)
        val latin = Regex("[a-z0-9][a-z0-9_\\-]{1,}").findAll(normalized).map { it.value }
        val chinese = Regex("[\\u4e00-\\u9fff]+").findAll(normalized).flatMap { match ->
            val value = match.value
            sequence {
                if (value.length in 2..12) yield(value)
                for (length in 2..4) {
                    if (value.length >= length) yieldAll(value.windowed(length, 1).asSequence())
                }
            }
        }
        return (latin + chinese)
            .filterNot { it in ignoredTerms }
            .distinct()
            .take(96)
            .toSet()
    }

    private fun normalize(value: String): String = value
        .lowercase()
        .replace(Regex("\\s+"), "")
        .replace(Regex("[^a-z0-9_\\-\\u4e00-\\u9fff]"), "")

    private data class ScoredMessage(val message: ConversationMessage, val score: Double)
}
