package com.jingjing.xinyu

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.jingjing.xinyu.data.AttachmentStore
import com.jingjing.xinyu.data.WujianRepository
import com.jingjing.xinyu.data.ai.AiToolExecutor
import com.jingjing.xinyu.data.ai.OpenAiCompatibleClient
import com.jingjing.xinyu.data.ai.ConversationOrchestrator
import com.jingjing.xinyu.data.backup.BackupManager
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.settings.SecretStore
import com.jingjing.xinyu.data.settings.SettingsRepository
import com.jingjing.xinyu.worker.BackgroundScheduler
import kotlinx.coroutines.flow.first
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.AgentPromptTemplates
import com.jingjing.xinyu.domain.bootstrap.BootstrapPolicy
import java.time.LocalDateTime

class WujianApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CARE_CHANNEL_ID,
            "雾笺的克制陪伴",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "按设置每天主动关心一到三次，并尊重安静时段" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        BackgroundScheduler.schedule(this)
    }

    companion object {
        const val CARE_CHANNEL_ID = "wujian-care"
    }
}

class AppContainer(val application: Application) {
    val database: WujianDatabase = WujianDatabase.getInstance(application)
    val repository = WujianRepository(database)
    val settingsRepository = SettingsRepository(application)
    val secretStore = SecretStore(application)
    val attachmentStore = AttachmentStore(application)
    val aiClient = OpenAiCompatibleClient()
    val aiToolExecutor = AiToolExecutor(repository)
    val conversationOrchestrator = ConversationOrchestrator(repository, settingsRepository, secretStore, aiClient, aiToolExecutor)
    val backupManager = BackupManager(application, database, settingsRepository)

    private val bootstrapPreferences = application.getSharedPreferences("wujian-bootstrap", android.content.Context.MODE_PRIVATE)

    suspend fun seedInitialContent() {
        val initialSeedCompleted = bootstrapPreferences.getBoolean(INITIAL_SEED_COMPLETED, false)
        val legacyShowcaseCompleted = bootstrapPreferences.getBoolean(LEGACY_SHOWCASE_COMPLETED, false)
        if (
            BootstrapPolicy.shouldSeedDemoContent(
                initialSeedCompleted = initialSeedCompleted,
                legacyShowcaseCompleted = legacyShowcaseCompleted,
                entryCount = repository.entryCount(),
            )
        ) {
            repository.seedIfEmpty()
        }
        if (!initialSeedCompleted) {
            bootstrapPreferences.edit().putBoolean(INITIAL_SEED_COMPLETED, true).apply()
        }
        repository.ensurePrimarySocialGraph(settingsRepository.settings.first())
        if (!bootstrapPreferences.getBoolean(STANDARD_PERSONAS_067_COMPLETED, false)) {
            repository.getAllAgents().forEach { agent ->
                AgentPromptTemplates.replacementForExisting(agent)?.let { replacement ->
                    repository.saveAgent(agent.copy(personaPrompt = replacement, updatedAt = LocalDateTime.now()))
                }
            }
            bootstrapPreferences.edit().putBoolean(STANDARD_PERSONAS_067_COMPLETED, true).apply()
        }
        if (!bootstrapPreferences.getBoolean("unread-v2-baseline", false)) {
            repository.markConversationRead(PRIMARY_CONVERSATION_ID)
            bootstrapPreferences.edit().putBoolean("unread-v2-baseline", true).apply()
        }
        if (!bootstrapPreferences.getBoolean(LEGACY_SHOWCASE_COMPLETED, false)) {
            repository.seedShowcaseIfMissing()
            bootstrapPreferences.edit().putBoolean(LEGACY_SHOWCASE_COMPLETED, true).apply()
        }
    }

    private companion object {
        const val INITIAL_SEED_COMPLETED = "initial-seed-v3-completed"
        const val LEGACY_SHOWCASE_COMPLETED = "showcase-051-installed"
        const val STANDARD_PERSONAS_067_COMPLETED = "standard-personas-067-completed"
    }
}
