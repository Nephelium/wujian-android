package com.jingjing.xinyu.domain.chat

import org.json.JSONObject

data class ChatReplyPreferences(
    val privateLimits: Map<String, Int> = emptyMap(),
    val groupLimits: Map<String, Map<String, Int>> = emptyMap(),
) {
    fun privateLimit(agentId: String): Int = privateLimits[agentId]
        ?.coerceIn(MIN_REPLY_CHARACTERS, MAX_REPLY_CHARACTERS)
        ?: DEFAULT_PRIVATE_REPLY_CHARACTERS

    fun groupLimit(conversationId: String, agentId: String): Int = groupLimits[conversationId]
        ?.get(agentId)
        ?.coerceIn(MIN_REPLY_CHARACTERS, MAX_REPLY_CHARACTERS)
        ?: DEFAULT_GROUP_REPLY_CHARACTERS

    fun withPrivateLimit(agentId: String, limit: Int): ChatReplyPreferences = copy(
        privateLimits = privateLimits + (agentId to limit.coerceIn(MIN_REPLY_CHARACTERS, MAX_REPLY_CHARACTERS)),
    )

    fun withGroupLimits(conversationId: String, limits: Map<String, Int>): ChatReplyPreferences = copy(
        groupLimits = groupLimits + (
            conversationId to limits.mapValues { (_, value) ->
                value.coerceIn(MIN_REPLY_CHARACTERS, MAX_REPLY_CHARACTERS)
            }
        ),
    )

    fun withoutAgent(agentId: String): ChatReplyPreferences = copy(
        privateLimits = privateLimits - agentId,
        groupLimits = groupLimits.mapValues { (_, limits) -> limits - agentId }.filterValues { it.isNotEmpty() },
    )
}

object ChatReplyPreferencesCodec {
    fun encode(value: ChatReplyPreferences): String = JSONObject().apply {
        put("private", JSONObject().apply {
            value.privateLimits.toSortedMap().forEach { (agentId, limit) -> put(agentId, limit) }
        })
        put("groups", JSONObject().apply {
            value.groupLimits.toSortedMap().forEach { (conversationId, limits) ->
                put(conversationId, JSONObject().apply {
                    limits.toSortedMap().forEach { (agentId, limit) -> put(agentId, limit) }
                })
            }
        })
    }.toString()

    fun decode(source: String): ChatReplyPreferences = runCatching {
        val root = JSONObject(source.ifBlank { "{}" })
        ChatReplyPreferences(
            privateLimits = root.optJSONObject("private").toIntMap(),
            groupLimits = root.optJSONObject("groups").toNestedIntMap(),
        )
    }.getOrDefault(ChatReplyPreferences())

    private fun JSONObject?.toIntMap(): Map<String, Int> = buildMap {
        val source = this@toIntMap ?: return@buildMap
        source.keys().forEach { key ->
            val value = source.optInt(key, -1)
            if (key.isNotBlank() && value > 0) put(key, value.coerceIn(MIN_REPLY_CHARACTERS, MAX_REPLY_CHARACTERS))
        }
    }

    private fun JSONObject?.toNestedIntMap(): Map<String, Map<String, Int>> = buildMap {
        val source = this@toNestedIntMap ?: return@buildMap
        source.keys().forEach { conversationId ->
            val values = source.optJSONObject(conversationId).toIntMap()
            if (conversationId.isNotBlank() && values.isNotEmpty()) put(conversationId, values)
        }
    }
}

object AgentMessageSplitter {
    const val MESSAGE_DELIMITER = "[[MSG]]"

    fun split(
        source: String,
        maxTotalCharacters: Int,
        conversationType: ConversationType,
    ): List<String> {
        val totalLimit = maxTotalCharacters.coerceIn(MIN_REPLY_CHARACTERS, MAX_REPLY_CHARACTERS)
        val normalized = ConversationMessagePresentation.stripContextMetadata(source)
        if (normalized.isEmpty()) return emptyList()
        val limited = truncateNaturally(normalized, totalLimit)
        val bubbleLimit = when (conversationType) {
            ConversationType.GROUP -> GROUP_BUBBLE_CHARACTERS.coerceAtMost(totalLimit)
            ConversationType.DIRECT -> PRIVATE_BUBBLE_CHARACTERS.coerceAtMost(totalLimit)
        }
        return limited
            .split(Regex("\\s*\\[\\[MSG\\]\\]\\s*|\\n\\s*\\n+"))
            .flatMap { splitLongPart(it.trim(), bubbleLimit) }
            .filter(String::isNotBlank)
            .take(MAX_BUBBLES_PER_TURN)
    }

    private fun splitLongPart(value: String, bubbleLimit: Int): List<String> {
        if (value.isBlank()) return emptyList()
        if (value.length <= bubbleLimit) return listOf(value)
        val sentences = value.split(Regex("(?<=[。！？!?；;])"))
        val result = mutableListOf<String>()
        var current = ""
        fun flush() {
            if (current.isNotBlank()) result += current.trim()
            current = ""
        }
        sentences.forEach { rawSentence ->
            var sentence = rawSentence.trim()
            if (sentence.isEmpty()) return@forEach
            if (sentence.length > bubbleLimit) {
                flush()
                while (sentence.length > bubbleLimit) {
                    result += sentence.take(bubbleLimit).trim()
                    sentence = sentence.drop(bubbleLimit).trimStart()
                }
                current = sentence
            } else if (current.isBlank()) {
                current = sentence
            } else if (current.length + sentence.length <= bubbleLimit) {
                current += sentence
            } else {
                flush()
                current = sentence
            }
        }
        flush()
        return result
    }

    private fun truncateNaturally(value: String, limit: Int): String {
        if (value.length <= limit) return value
        val candidate = value.take(limit)
        val minimumUsefulBoundary = (limit * 0.55f).toInt()
        val boundary = candidate.indexOfLast { it in "。！？!?；;\n" }
        return if (boundary >= minimumUsefulBoundary) {
            candidate.take(boundary + 1).trimEnd()
        } else {
            candidate.take((limit - 1).coerceAtLeast(1)).trimEnd() + "…"
        }
    }
}

const val DEFAULT_PRIVATE_REPLY_CHARACTERS = 1_000
const val DEFAULT_GROUP_REPLY_CHARACTERS = 240
const val MIN_REPLY_CHARACTERS = 40
const val MAX_REPLY_CHARACTERS = 4_000
private const val GROUP_BUBBLE_CHARACTERS = 90
private const val PRIVATE_BUBBLE_CHARACTERS = 260
private const val MAX_BUBBLES_PER_TURN = 20
