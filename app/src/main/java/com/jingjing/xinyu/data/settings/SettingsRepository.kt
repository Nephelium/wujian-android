package com.jingjing.xinyu.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.wujianSettingsDataStore by preferencesDataStore(name = "wujian_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val userName = stringPreferencesKey("user_name")
        val userAvatarPath = stringPreferencesKey("user_avatar_path")
        val companionName = stringPreferencesKey("companion_name")
        val companionAvatarPath = stringPreferencesKey("companion_avatar_path")
        val companionMode = stringPreferencesKey("companion_mode")
        val themePreference = stringPreferencesKey("theme_preference")
        val provider = stringPreferencesKey("ai_provider")
        val baseUrl = stringPreferencesKey("ai_base_url")
        val model = stringPreferencesKey("ai_model")
        val careFrequency = intPreferencesKey("care_frequency")
        val quietHoursEnabled = booleanPreferencesKey("quiet_hours_enabled")
        val quietStart = stringPreferencesKey("quiet_start")
        val quietEnd = stringPreferencesKey("quiet_end")
        val journalGenerationEnabled = booleanPreferencesKey("journal_generation_enabled")
        val journalFrequency = stringPreferencesKey("journal_frequency")
        val adaptiveProactiveEnabled = booleanPreferencesKey("adaptive_proactive_enabled")
        val proactiveChatEnabled = booleanPreferencesKey("proactive_chat_enabled")
        val proactiveMinimumIntervalMinutes = intPreferencesKey("proactive_minimum_interval_minutes")
        val proactiveMaxMessages = intPreferencesKey("proactive_max_messages")
        val proactiveWifiOnly = booleanPreferencesKey("proactive_wifi_only")
        val proactiveChargingOnly = booleanPreferencesKey("proactive_charging_only")
        val chatRecallContextRadius = intPreferencesKey("chat_recall_context_radius")
        val aiContextCharacters = intPreferencesKey("ai_context_characters")
        val aiRecentDays = intPreferencesKey("ai_recent_days")
        val chatReplyPreferencesJson = stringPreferencesKey("chat_reply_preferences_json")
        val customAgentTemplatesJson = stringPreferencesKey("custom_agent_templates_json")
        val wallpaperPreferencesJson = stringPreferencesKey("wallpaper_preferences_json")
        val systemPrompt = stringPreferencesKey("system_prompt")
    }

    val settings: Flow<AppSettings> = context.wujianSettingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error
        }
        .map(::fromPreferences)

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.wujianSettingsDataStore.edit { preferences ->
            val updated = transform(fromPreferences(preferences))
            preferences[Keys.userName] = updated.userName
            preferences[Keys.userAvatarPath] = updated.userAvatarPath
            preferences[Keys.companionName] = updated.companionName
            preferences[Keys.companionAvatarPath] = updated.companionAvatarPath
            preferences[Keys.companionMode] = updated.companionMode.name
            preferences[Keys.themePreference] = updated.themePreference.name
            preferences[Keys.provider] = updated.provider.name
            preferences[Keys.baseUrl] = updated.baseUrl
            preferences[Keys.model] = updated.model
            preferences[Keys.careFrequency] = updated.careFrequency.coerceIn(0, 3)
            preferences[Keys.quietHoursEnabled] = updated.quietHoursEnabled
            preferences[Keys.quietStart] = updated.quietStart
            preferences[Keys.quietEnd] = updated.quietEnd
            preferences[Keys.journalFrequency] = updated.journalFrequency.name
            // Kept so an older build installed over this one still reads a sensible on/off value.
            preferences[Keys.journalGenerationEnabled] = updated.journalFrequency != JournalFrequency.OFF
            preferences[Keys.proactiveChatEnabled] = updated.proactiveChatEnabled
            preferences[Keys.adaptiveProactiveEnabled] = updated.adaptiveProactiveEnabled
            preferences[Keys.proactiveMinimumIntervalMinutes] = updated.proactiveMinimumIntervalMinutes.coerceAtLeast(120)
            preferences[Keys.proactiveMaxMessages] = updated.proactiveMaxMessages.coerceIn(1, 20)
            preferences[Keys.proactiveWifiOnly] = updated.proactiveWifiOnly
            preferences[Keys.proactiveChargingOnly] = updated.proactiveChargingOnly
            preferences[Keys.chatRecallContextRadius] = updated.chatRecallContextRadius.coerceIn(2, 12)
            preferences[Keys.aiContextCharacters] = updated.aiContextCharacters.coerceIn(6_000, 60_000)
            preferences[Keys.aiRecentDays] = updated.aiRecentDays.coerceIn(3, 60)
            preferences[Keys.chatReplyPreferencesJson] = updated.chatReplyPreferencesJson
            preferences[Keys.customAgentTemplatesJson] = updated.customAgentTemplatesJson
            preferences[Keys.wallpaperPreferencesJson] = updated.wallpaperPreferencesJson
            preferences[Keys.systemPrompt] = updated.systemPrompt
        }
    }

    suspend fun replace(settings: AppSettings) = update { settings }

    private fun fromPreferences(preferences: Preferences): AppSettings {
        val provider = preferences[Keys.provider]
            ?.let { runCatching { AiProvider.valueOf(it) }.getOrNull() }
            ?: AiProvider.DEEPSEEK
        return AppSettings(
            userName = preferences[Keys.userName] ?: "井井",
            userAvatarPath = preferences[Keys.userAvatarPath].orEmpty(),
            companionName = preferences[Keys.companionName]
                ?.takeUnless { it == "岚" }
                ?: "秋叶",
            companionAvatarPath = preferences[Keys.companionAvatarPath].orEmpty(),
            companionMode = preferences[Keys.companionMode]
                ?.let { runCatching { CompanionMode.valueOf(it) }.getOrNull() }
                ?: CompanionMode.RESTRAINED,
            themePreference = preferences[Keys.themePreference]
                ?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.SYSTEM,
            provider = provider,
            baseUrl = preferences[Keys.baseUrl] ?: provider.defaultBaseUrl,
            model = preferences[Keys.model] ?: provider.defaultModel,
            careFrequency = preferences[Keys.careFrequency] ?: 2,
            quietHoursEnabled = preferences[Keys.quietHoursEnabled] ?: true,
            quietStart = preferences[Keys.quietStart] ?: "01:00",
            quietEnd = preferences[Keys.quietEnd] ?: "11:00",
            journalFrequency = JournalFrequency.fromStored(preferences[Keys.journalFrequency], preferences[Keys.journalGenerationEnabled]),
            proactiveChatEnabled = preferences[Keys.proactiveChatEnabled] ?: false,
            adaptiveProactiveEnabled = preferences[Keys.adaptiveProactiveEnabled] ?: true,
            proactiveMinimumIntervalMinutes = (preferences[Keys.proactiveMinimumIntervalMinutes] ?: 120).coerceAtLeast(120),
            proactiveMaxMessages = (preferences[Keys.proactiveMaxMessages] ?: 10).coerceIn(1, 20),
            proactiveWifiOnly = preferences[Keys.proactiveWifiOnly] ?: false,
            proactiveChargingOnly = preferences[Keys.proactiveChargingOnly] ?: false,
            chatRecallContextRadius = (preferences[Keys.chatRecallContextRadius] ?: 5).coerceIn(2, 12),
            aiContextCharacters = (preferences[Keys.aiContextCharacters] ?: 12_000).coerceIn(6_000, 60_000),
            aiRecentDays = (preferences[Keys.aiRecentDays] ?: 14).coerceIn(3, 60),
            chatReplyPreferencesJson = preferences[Keys.chatReplyPreferencesJson] ?: "{}",
            customAgentTemplatesJson = preferences[Keys.customAgentTemplatesJson] ?: "[]",
            wallpaperPreferencesJson = preferences[Keys.wallpaperPreferencesJson] ?: "{}",
            systemPrompt = preferences[Keys.systemPrompt] ?: DEFAULT_COMPANION_PROMPT,
        )
    }
}
