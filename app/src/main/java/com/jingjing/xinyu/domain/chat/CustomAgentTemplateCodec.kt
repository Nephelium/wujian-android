package com.jingjing.xinyu.domain.chat

import org.json.JSONArray
import org.json.JSONObject

data class CustomAgentTemplate(
    val id: String,
    val title: String,
    val defaultName: String,
    val personaPrompt: String,
)

object CustomAgentTemplateCodec {
    fun encode(values: List<CustomAgentTemplate>): String = JSONArray().apply {
        values.forEach { value ->
            put(
                JSONObject()
                    .put("id", value.id)
                    .put("title", value.title)
                    .put("defaultName", value.defaultName)
                    .put("personaPrompt", value.personaPrompt),
            )
        }
    }.toString()

    fun decode(value: String): List<CustomAgentTemplate> = runCatching {
        val array = JSONArray(value.ifBlank { "[]" })
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val title = item.optString("title").trim()
                val name = item.optString("defaultName").trim()
                val prompt = item.optString("personaPrompt").trim()
                if (id.isNotBlank() && title.isNotBlank() && prompt.isNotBlank()) {
                    add(CustomAgentTemplate(id, title, name.ifBlank { title }, prompt))
                }
            }
        }
    }.getOrDefault(emptyList())
}
