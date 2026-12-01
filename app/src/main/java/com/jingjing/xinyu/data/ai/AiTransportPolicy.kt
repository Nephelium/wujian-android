package com.jingjing.xinyu.data.ai

import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.SenderKind
import java.util.Locale

internal enum class ImageInputCapability {
    SUPPORTED,
    UNSUPPORTED,
    UNKNOWN,
}

internal object AiTransportPolicy {
    const val LATEST_IMAGE_UNAVAILABLE_NOTE: String =
        "[附件状态：用户在最新消息中发送了图片，但当前模型无法读取图像。必须坦诚说明看不到图片，不得猜测画面内容；可以请用户用文字描述。]"
    const val ARCHIVED_IMAGE_UNAVAILABLE_NOTE: String =
        "[附件状态：这条历史消息曾附有图片，但本轮没有提供图像内容。除非用户当前正在追问该图，否则不要反复提及。]"

    fun imageInputCapability(baseUrl: String, model: String): ImageInputCapability {
        if (!isOfficialDeepSeek(baseUrl)) return ImageInputCapability.UNKNOWN
        return when (model.lowercase(Locale.ROOT)) {
            // deepseek-flash is V4.1 Flash with native vision; the vision-exp alias routes there too.
            com.jingjing.xinyu.data.settings.DEEPSEEK_DEFAULT_MODEL,
            com.jingjing.xinyu.data.settings.LEGACY_DEEPSEEK_V41_MODEL,
            "deepseek-v4-flash-vision-exp" -> ImageInputCapability.SUPPORTED
            "deepseek-chat", "deepseek-reasoner", "deepseek-v4-pro" -> ImageInputCapability.UNSUPPORTED
            else -> ImageInputCapability.UNKNOWN
        }
    }

    fun isOfficialDeepSeek(baseUrl: String): Boolean = runCatching {
        java.net.URI(baseUrl).host.equals("api.deepseek.com", ignoreCase = true)
    }.getOrDefault(false)

    fun apiRole(message: ConversationMessage): String = when (message.senderKind) {
        SenderKind.USER -> "user"
        SenderKind.AGENT -> "assistant"
        SenderKind.SYSTEM -> "system"
    }

    fun provenancePrefix(
        message: ConversationMessage,
        currentAgentId: String,
        currentAgentName: String,
        userName: String,
        agentNames: Map<String, String>,
    ): String {
        val source = when {
            message.senderKind == SenderKind.USER -> "SOURCE=REAL_USER | speaker=$userName"
            message.senderKind == SenderKind.SYSTEM -> "SOURCE=APP_SYSTEM | NOT_USER"
            message.senderId == currentAgentId -> "SOURCE=SELF_HISTORY | speaker=$currentAgentName | NOT_USER"
            else -> {
                val name = message.senderId?.let(agentNames::get).orEmpty().ifBlank { "其他AI" }
                "SOURCE=OTHER_AI | speaker=$name | NOT_USER"
            }
        }
        return "[${message.createdAt} | $source] "
    }

    fun shouldRetryWithoutImages(statusCode: Int, detail: String): Boolean {
        if (statusCode !in setOf(400, 415, 422)) return false
        val normalized = detail.lowercase(Locale.ROOT)
        return listOf(
            "image_url",
            "image input",
            "image content",
            "vision",
            "multimodal",
            "content must be a string",
            "content should be a string",
            "invalid content type",
            "unsupported content type",
            "图片",
            "图像",
        ).any(normalized::contains)
    }
}
