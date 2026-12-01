package com.jingjing.xinyu.data.settings

import com.jingjing.xinyu.domain.chat.QIUYE_PERSONA_PROMPT

enum class AiProvider(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
) {
    OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1", DEEPSEEK_DEFAULT_MODEL),
    QWEN("通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
    CUSTOM("自定义兼容接口", "https://", ""),
}

enum class CompanionMode(val displayName: String, val guidance: String) {
    QUIET("安静", "少追问，不主动延伸话题，优先陪用户安静整理。"),
    RESTRAINED("克制", "温柔但不过度热情，回应具体，每天只做少量主动关心。"),
    WARM("温柔主动", "可以更自然地表达关心并提出一两个具体的后续问题。"),
}

/** How often the background task drafts an AI journal. */
enum class JournalFrequency(val displayName: String, val description: String) {
    OFF("关闭", "不自动生成日记草稿"),
    DAILY("每天", "次日 05:00 后为有新记录或聊天的日子各写一篇"),
    WEEKLY("每周", "周一 05:00 后为上一周写一篇周记"),
    ;

    companion object {
        fun fromStored(value: String?, legacyEnabled: Boolean?): JournalFrequency =
            value?.let { stored -> entries.firstOrNull { it.name == stored } }
                ?: if (legacyEnabled == false) OFF else DAILY
    }
}

enum class ThemePreference(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("始终浅色"),
    DARK("始终深夜"),
}

data class AppSettings(
    val userName: String = "井井",
    val userAvatarPath: String = "",
    val companionName: String = "秋叶",
    val companionAvatarPath: String = "",
    val companionMode: CompanionMode = CompanionMode.RESTRAINED,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val provider: AiProvider = AiProvider.DEEPSEEK,
    val baseUrl: String = AiProvider.DEEPSEEK.defaultBaseUrl,
    val model: String = AiProvider.DEEPSEEK.defaultModel,
    val careFrequency: Int = 2,
    val quietHoursEnabled: Boolean = true,
    val quietStart: String = "01:00",
    val quietEnd: String = "11:00",
    val journalFrequency: JournalFrequency = JournalFrequency.DAILY,
    val proactiveChatEnabled: Boolean = false,
    val adaptiveProactiveEnabled: Boolean = true,
    val proactiveMinimumIntervalMinutes: Int = 120,
    val proactiveMaxMessages: Int = 10,
    val proactiveWifiOnly: Boolean = false,
    val proactiveChargingOnly: Boolean = false,
    val chatRecallContextRadius: Int = 5,
    val aiContextCharacters: Int = 12_000,
    val aiRecentDays: Int = 14,
    val chatReplyPreferencesJson: String = "{}",
    val customAgentTemplatesJson: String = "[]",
    val wallpaperPreferencesJson: String = "{}",
    val systemPrompt: String = DEFAULT_COMPANION_PROMPT,
)

const val DEFAULT_COMPANION_PROMPT: String = QIUYE_PERSONA_PROMPT

/** DeepSeek's current V4.1 Flash API name (natively multimodal); see the DeepSeek change log, 2026-10-17. */
const val DEEPSEEK_DEFAULT_MODEL = "deepseek-flash"

/** Former default with a built-in expiry date; migrated once to [DEEPSEEK_DEFAULT_MODEL]. */
const val LEGACY_DEEPSEEK_V41_MODEL = "deepseek-v4.1-flash-expires-on-0910"

/** Only the app's own former default is replaced; a model name the user typed stays untouched. */
fun migrateLegacyModel(model: String): String =
    if (model.trim() == LEGACY_DEEPSEEK_V41_MODEL) DEEPSEEK_DEFAULT_MODEL else model
