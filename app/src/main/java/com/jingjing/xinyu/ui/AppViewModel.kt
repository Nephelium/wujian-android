package com.jingjing.xinyu.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jingjing.xinyu.AppContainer
import com.jingjing.xinyu.data.settings.AiProvider
import com.jingjing.xinyu.data.backup.BackupCandidate
import com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec
import com.jingjing.xinyu.data.settings.UserWallpaper
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.AgentMemory
import com.jingjing.xinyu.domain.model.AgentMemoryCategory
import com.jingjing.xinyu.domain.model.AgentMemorySource
import com.jingjing.xinyu.domain.model.AiActionRecord
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.AgentPromptTemplates
import com.jingjing.xinyu.domain.chat.Conversation
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.ChatReplyPreferencesCodec
import com.jingjing.xinyu.domain.chat.CustomAgentTemplate
import com.jingjing.xinyu.domain.chat.CustomAgentTemplateCodec
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.jingjing.xinyu.data.OrphanScan
import com.jingjing.xinyu.data.settings.ApiKeyState
import java.time.LocalDateTime
import java.util.UUID
import com.jingjing.xinyu.widget.WujianWidgetProvider

class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository

    val entries: StateFlow<List<Entry>> = repository.entries.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val dailyStates: StateFlow<List<DailyState>> = repository.dailyStates.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val calendarItems: StateFlow<List<CalendarItem>> = repository.calendarItems.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val aiActions: StateFlow<List<AiActionRecord>> = repository.aiActions.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val agents: StateFlow<List<AgentProfile>> = repository.agents.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val conversations: StateFlow<List<Conversation>> = repository.conversations.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList(),
    )
    val conversationSummaries = repository.database.chatMessageDao().observeSummaries()
        .map { summaries -> summaries.associateBy { it.conversationId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val unreadChatCount: StateFlow<Int> = repository.unreadChatCount.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), 0,
    )
    val unreadMentionCount: StateFlow<Int> = repository.unreadMentionCount.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), 0,
    )
    val persistedSettings = container.settingsRepository.settings
    val settings: StateFlow<AppSettings> = persistedSettings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )
    /** Ordinary settings and an explicitly edited credential survive navigation within this activity. */
    val settingsDraft = androidx.compose.runtime.mutableStateOf(AppSettings())
    val settingsDirty = androidx.compose.runtime.mutableStateOf(false)
    val pendingKey = androidx.compose.runtime.mutableStateOf<String?>(null)
    val privateLimitDraft = androidx.compose.runtime.mutableStateOf("")
    val savingSettings = MutableStateFlow(false)
    val apiKeyState = MutableStateFlow(ApiKeyState.MISSING)
    val isTestingConnection = MutableStateFlow(false)

    /** Conversations with a reply in progress, including replies started from the widget. */
    val replyingConversationIds: StateFlow<Set<String>> = container.conversationOrchestrator.activeConversationIds
    val chatDiagnostics = container.conversationOrchestrator.diagnostics.snapshots
    val isBackupBusy = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()
    private val conversationReplyJobs = mutableMapOf<String, Job>()
    private val conversationReplyTokens = mutableMapOf<String, String>()

    init {
        viewModelScope.launch { refreshPrimaryKey() }
        viewModelScope.launch {
            runCatching { container.seedInitialContent() }
                .onSuccess { WujianWidgetProvider.requestUpdate(container.application) }
                .onFailure { _events.emit("初始化本地数据失败：${it.message.orEmpty()}") }
        }
    }

    private suspend fun refreshPrimaryKey() {
        val baseUrl = container.settingsRepository.settings.first().baseUrl
        apiKeyState.value = container.secretStore.apiKeyState(PRIMARY_AGENT_ID, baseUrl)
    }

    fun observeEntry(id: String): Flow<Entry?> = repository.observeEntry(id)

    fun conversationWindow(id: String, size: Int) = repository.conversationWindow(id, size)

    fun observeConversationMemberIds(id: String): Flow<List<String>> =
        repository.observeConversationMemberIds(id)

    fun observeAgentMemories(agentId: String): Flow<List<AgentMemory>> =
        repository.observeAgentMemories(agentId)

    fun saveAgentMemory(
        agentId: String,
        memoryId: String?,
        content: String,
        category: AgentMemoryCategory,
        importance: Int,
        onSaved: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                val previous = memoryId?.let { repository.getAgentMemory(it) }
                require(previous == null || previous.agentId == agentId) { "记忆不属于当前角色" }
                val now = LocalDateTime.now()
                repository.saveAgentMemory(
                    AgentMemory(
                        id = previous?.id ?: "memory-${UUID.randomUUID()}",
                        agentId = agentId,
                        content = content.trim(),
                        category = category,
                        importance = importance.coerceIn(1, 5),
                        source = AgentMemorySource.USER,
                        createdAt = previous?.createdAt ?: now,
                        updatedAt = now,
                    ),
                )
            }.onSuccess {
                _events.emit("角色记忆已保存")
                onSaved?.invoke()
            }.onFailure { _events.emit("记忆保存失败：${it.message.orEmpty()}") }
        }
    }

    fun deleteAgentMemory(id: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { repository.deleteAgentMemory(id) }
                .onSuccess {
                    _events.emit("角色记忆已删除")
                    onDeleted?.invoke()
                }
                .onFailure { _events.emit("删除记忆失败：${it.message.orEmpty()}") }
        }
    }

    fun markConversationRead(id: String) {
        viewModelScope.launch { repository.markConversationRead(id) }
    }

    fun createAgent(
        name: String,
        avatarPath: String,
        provider: AiProvider,
        baseUrl: String,
        model: String,
        apiKey: String,
        personaPrompt: String = AgentPromptTemplates.selectable.first().personaPrompt,
        privateReplyLimit: Int = com.jingjing.xinyu.domain.chat.DEFAULT_PRIVATE_REPLY_CHARACTERS,
        onCreated: ((String) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                require(name.isNotBlank()) { "请填写角色名称" }
                require(baseUrl.startsWith("https://")) { "Base URL 必须使用 HTTPS" }
                require(model.isNotBlank()) { "请填写模型名称" }
                require(apiKey.isNotBlank()) { "请填写这个角色的 API Key" }
                val agent = repository.createAgent(name, avatarPath, provider, baseUrl, model, personaPrompt)
                container.secretStore.writeApiKey(agent.id, baseUrl, apiKey.trim())
                container.settingsRepository.update { current ->
                    val preferences = ChatReplyPreferencesCodec.decode(current.chatReplyPreferencesJson)
                        .withPrivateLimit(agent.id, privateReplyLimit)
                    current.copy(chatReplyPreferencesJson = ChatReplyPreferencesCodec.encode(preferences))
                }
                agent
            }.onSuccess {
                _events.emit("${it.name}已经住进雾笺")
                onCreated?.invoke("conversation-direct-${it.id}")
            }.onFailure { _events.emit("创建角色失败：${it.message.orEmpty()}") }
        }
    }

    fun updateAgent(value: AgentProfile, apiKey: String = "", onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                require(value.name.isNotBlank()) { "请填写角色名称" }
                require(value.baseUrl.startsWith("https://")) { "Base URL 必须使用 HTTPS" }
                require(value.model.isNotBlank()) { "请填写模型名称" }
                require(value.personaPrompt.isNotBlank()) { "人格提示词不能为空" }
                container.secretStore.prepare()
                repository.saveAgent(value.copy(name = value.name.trim(), updatedAt = LocalDateTime.now()))
                if (apiKey.isNotBlank()) container.secretStore.writeApiKey(value.id, value.baseUrl, apiKey.trim())
            }.onSuccess {
                _events.emit("${value.name}的设置已保存")
                onSaved?.invoke()
            }.onFailure { _events.emit("保存角色失败：${it.message.orEmpty()}") }
        }
    }

    fun deleteAgent(agentId: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching {
                require(agentId != com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID) { "秋叶不能删除" }
                val name = repository.getAgent(agentId)?.name ?: "这个角色"
                repository.deleteStandardAgent(agentId)
                container.secretStore.clearApiKey(agentId)
                container.settingsRepository.update { current ->
                    val preferences = ChatReplyPreferencesCodec.decode(current.chatReplyPreferencesJson).withoutAgent(agentId)
                    current.copy(chatReplyPreferencesJson = ChatReplyPreferencesCodec.encode(preferences))
                }
                name
            }.onSuccess { name ->
                _events.emit("已删除$name；群聊旧发言仍保留")
                onDeleted?.invoke()
            }.onFailure { _events.emit("删除角色失败：${it.message.orEmpty()}") }
        }
    }

    fun saveCustomAgentTemplate(title: String, defaultName: String, personaPrompt: String) {
        viewModelScope.launch {
            runCatching {
                require(title.isNotBlank()) { "请填写模板名称" }
                require(personaPrompt.isNotBlank()) { "人格提示词不能为空" }
                container.settingsRepository.update { current ->
                    val templates = CustomAgentTemplateCodec.decode(current.customAgentTemplatesJson)
                    val added = CustomAgentTemplate(
                        id = "custom-${UUID.randomUUID()}",
                        title = title.trim(),
                        defaultName = defaultName.trim().ifBlank { title.trim() },
                        personaPrompt = personaPrompt.trim(),
                    )
                    current.copy(customAgentTemplatesJson = CustomAgentTemplateCodec.encode(templates + added))
                }
            }.onSuccess { _events.emit("自定义模板已保存") }
                .onFailure { _events.emit("保存模板失败：${it.message.orEmpty()}") }
        }
    }

    fun createGroup(
        title: String,
        memberIds: List<String>,
        backgroundKey: String,
        proactiveEnabled: Boolean,
        minimumSilenceMinutes: Int,
        maxAutonomousMessages: Int,
        onCreated: ((String) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.createGroup(
                    title, memberIds, backgroundKey, proactiveEnabled,
                    minimumSilenceMinutes, maxAutonomousMessages,
                )
            }.onSuccess {
                _events.emit("群聊“${it.title}”已创建")
                onCreated?.invoke(it.id)
            }.onFailure { _events.emit("创建群聊失败：${it.message.orEmpty()}") }
        }
    }

    fun updateConversation(value: Conversation, memberIds: List<String>? = null) {
        viewModelScope.launch {
            runCatching {
                val members = memberIds ?: repository.getConversationAgents(value.id).map { it.id }
                repository.saveConversation(value, members)
            }.onSuccess { _events.emit("会话设置已保存") }
                .onFailure { _events.emit("保存失败：${it.message.orEmpty()}") }
        }
    }

    fun savePrivateReplyLimit(agentId: String, limit: Int) {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val preferences = ChatReplyPreferencesCodec.decode(current.chatReplyPreferencesJson)
                    .withPrivateLimit(agentId, limit)
                current.copy(chatReplyPreferencesJson = ChatReplyPreferencesCodec.encode(preferences))
            }
        }
    }

    fun saveGroupReplyLimits(conversationId: String, limits: Map<String, Int>) {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val preferences = ChatReplyPreferencesCodec.decode(current.chatReplyPreferencesJson)
                    .withGroupLimits(conversationId, limits)
                current.copy(chatReplyPreferencesJson = ChatReplyPreferencesCodec.encode(preferences))
            }
        }
    }

    fun disbandConversation(id: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { repository.deleteConversation(id) }
                .onSuccess {
                    _events.emit("群聊已解散")
                    onDeleted?.invoke()
                }
                .onFailure { _events.emit("解散群聊失败：${it.message.orEmpty()}") }
        }
    }

    fun sendConversationMessage(
        conversationId: String,
        text: String,
        attachmentPaths: List<String> = emptyList(),
        retryOnly: Boolean = false,
        retryMessageId: String? = null,
        onQueued: (() -> Unit)? = null,
    ) {
        if (!retryOnly && text.isBlank() && attachmentPaths.isEmpty()) return
        conversationReplyJobs.remove(conversationId)?.cancel()
        val token = UUID.randomUUID().toString()
        conversationReplyTokens[conversationId] = token
        conversationReplyJobs[conversationId] = viewModelScope.launch {
            try {
                val result = container.conversationOrchestrator.sendUserMessage(conversationId, text, attachmentPaths, onPersisted = onQueued, retryOnly = retryOnly, retryMessageId = retryMessageId)
                if (result.skippedAgentNames.isNotEmpty()) {
                    _events.emit("未配置密钥，已跳过：${result.skippedAgentNames.joinToString("、")}")
                }
                WujianWidgetProvider.requestUpdate(container.application)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _events.emit("回复未完成，可点“继续回复”重试：${error.message.orEmpty()}")
            } finally {
                if (conversationReplyTokens[conversationId] == token) {
                    conversationReplyTokens.remove(conversationId)
                    conversationReplyJobs.remove(conversationId)
                }
            }
        }
    }

    suspend fun estimatedNextProactiveAt(conversation: Conversation): LocalDateTime =
        container.conversationOrchestrator.estimatedNextProactiveAt(conversation)

    fun tryProactiveNow(conversationId: String) {
        if (conversationId in replyingConversationIds.value || conversationReplyJobs[conversationId]?.isActive == true) return
        val token = UUID.randomUUID().toString()
        conversationReplyTokens[conversationId] = token
        conversationReplyJobs[conversationId] = viewModelScope.launch {
            try {
                val count = container.conversationOrchestrator.tryProactiveNow(conversationId)
                WujianWidgetProvider.requestUpdate(container.application)
                _events.emit(container.application.getString(
                    if (count > 0) com.jingjing.xinyu.R.string.proactive_try_success else com.jingjing.xinyu.R.string.proactive_try_empty,
                    count,
                ))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                container.conversationOrchestrator.diagnostics.record(conversationId, com.jingjing.xinyu.domain.chat.ChatTraceKind.REQUEST_FAILED)
                _events.emit(container.application.getString(com.jingjing.xinyu.R.string.proactive_try_failed))
            } finally {
                if (conversationReplyTokens[conversationId] == token) {
                    conversationReplyTokens.remove(conversationId)
                    conversationReplyJobs.remove(conversationId)
                }
            }
        }
    }

    fun saveQuickNote(text: String, onSaved: (() -> Unit)? = null) {
        if (text.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.saveQuickNote(text) }
                .onSuccess {
                    _events.emit("已经放进随手记")
                    onSaved?.invoke()
                }
                .onFailure { _events.emit("保存失败：${it.message.orEmpty()}") }
        }
    }

    fun saveDailyState(value: DailyState) {
        viewModelScope.launch {
            runCatching { repository.saveDailyState(value) }
                .onSuccess { _events.emit("今天的状态已更新") }
                .onFailure { _events.emit("状态保存失败：${it.message.orEmpty()}") }
        }
    }

    fun saveEntry(
        id: String?,
        kind: EntryKind,
        title: String,
        document: RichDocument,
        expectedRevision: Int? = null,
        onFailure: (() -> Unit)? = null,
        onSaved: ((Entry) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            runCatching { repository.saveEntry(id, kind, title, document, expectedRevision = expectedRevision) }
                .onSuccess {
                    _events.emit("记录已保存")
                    WujianWidgetProvider.requestUpdate(container.application)
                    onSaved?.invoke(it)
                }
                .onFailure {
                    if (it is CancellationException) throw it
                    onFailure?.invoke()
                    _events.emit("记录保存失败：${it.message.orEmpty()}")
                }
        }
    }

    fun deleteEntry(id: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { repository.deleteEntry(id) }
                .onSuccess {
                    _events.emit("记录已删除")
                    onDeleted?.invoke()
                }
                .onFailure { _events.emit("删除失败：${it.message.orEmpty()}") }
        }
    }

    fun saveCalendarItem(value: CalendarItem, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { repository.saveCalendarItem(value) }
                .onSuccess {
                    WujianWidgetProvider.requestUpdate(container.application)
                    _events.emit("日程已保存")
                    onSaved?.invoke()
                }
                .onFailure { _events.emit("日程保存失败：${it.message.orEmpty()}") }
        }
    }

    fun deleteCalendarItem(id: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            runCatching { repository.deleteCalendarItem(id) }
                .onSuccess {
                    WujianWidgetProvider.requestUpdate(container.application)
                    _events.emit("日程已删除")
                    onDeleted?.invoke()
                }
                .onFailure { _events.emit("删除日程失败：${it.message.orEmpty()}") }
        }
    }

    /**
     * Saves the settings editor. JSON blobs owned by other screens (wallpapers, custom templates,
     * per-role reply limits) are taken from the current store so a stale draft cannot overwrite them;
     * only the primary role's private limit, which the editor exposes, is merged in.
     */
    fun saveSettings(updated: AppSettings, keyEdit: String?, onSaved: () -> Unit) {
        if (savingSettings.value) return
        savingSettings.value = true
        viewModelScope.launch {
            runCatching {
                container.secretStore.prepare()
                container.settingsRepository.update { current ->
                    val primaryLimit = ChatReplyPreferencesCodec.decode(updated.chatReplyPreferencesJson).privateLimit(PRIMARY_AGENT_ID)
                    val replyPreferences = ChatReplyPreferencesCodec.decode(current.chatReplyPreferencesJson)
                        .withPrivateLimit(PRIMARY_AGENT_ID, primaryLimit)
                    updated.copy(
                        wallpaperPreferencesJson = current.wallpaperPreferencesJson,
                        customAgentTemplatesJson = current.customAgentTemplatesJson,
                        chatReplyPreferencesJson = ChatReplyPreferencesCodec.encode(replyPreferences),
                    )
                }
                repository.ensurePrimarySocialGraph(container.settingsRepository.settings.first())
                if (keyEdit != null) {
                    try {
                        container.secretStore.writeApiKey(PRIMARY_AGENT_ID, updated.baseUrl, keyEdit.trim())
                    } catch (error: Exception) {
                        throw IllegalStateException("普通设置已写入，密钥保存失败，请重试", error)
                    }
                }
                refreshPrimaryKey()
            }.onSuccess {
                WujianWidgetProvider.requestUpdate(container.application)
                onSaved()
                _events.emit("设置已保存")
            }.onFailure { _events.emit("保存未完成：${it.message.orEmpty()}") }
            savingSettings.value = false
        }
    }

    fun readDeepSeekKeyFile(uri: Uri, onRead: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val key = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val stream = requireNotNull(container.application.contentResolver.openInputStream(uri)) { "无法读取文件" }
                    val text = stream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val buffer = CharArray(128 * 1024 + 1)
                        var size = 0
                        while (size < buffer.size) {
                            val count = reader.read(buffer, size, buffer.size - size)
                            if (count < 0) break
                            size += count
                        }
                        require(size < buffer.size) { "密钥文件过大" }
                        String(buffer, 0, size)
                    }
                    com.jingjing.xinyu.data.settings.ApiKeyImport.deepSeekKey(text)
                }
                onRead(key)
                _events.emit("已读取 DeepSeek 密钥，请保存 AI 设置")
            } catch (error: CancellationException) { throw error }
            catch (error: Exception) { _events.emit("导入失败：${error.message.orEmpty()}") }
        }
    }

    fun copyImage(uri: Uri, group: String, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { container.attachmentStore.copyFromUri(uri, group) }
                .onSuccess { onSaved(it.path) }
                .onFailure { _events.emit("图片导入失败：${it.message.orEmpty()}") }
        }
    }

    fun testAiConnection(settingsOverride: AppSettings, keyOverride: String?) {
        viewModelScope.launch {
            isTestingConnection.value = true
            runCatching { container.aiClient.testConnection(settingsOverride, keyOverride ?: container.secretStore.readApiKey(PRIMARY_AGENT_ID, settingsOverride.baseUrl)) }
                .onSuccess { _events.emit(it) }
                .onFailure { _events.emit("连接测试失败：${it.message.orEmpty()}") }
            isTestingConnection.value = false
        }
    }

    fun undoAiAction(logId: String) {
        viewModelScope.launch {
            val result = container.aiToolExecutor.undo(logId)
            WujianWidgetProvider.requestUpdate(container.application)
            _events.emit(result.message)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            isBackupBusy.value = true
            runCatching { container.backupManager.exportTo(uri) }
                .onSuccess { _events.emit(it.message) }
                .onFailure { _events.emit("备份导出失败：${it.message.orEmpty()}") }
            isBackupBusy.value = false
        }
    }

    fun inspectBackup(uri: Uri, onReady: (BackupCandidate) -> Unit) {
        viewModelScope.launch {
            isBackupBusy.value = true
            runCatching { container.backupManager.inspect(uri) }
                .onSuccess(onReady)
                .onFailure { _events.emit("备份校验失败：${it.message.orEmpty()}") }
            isBackupBusy.value = false
        }
    }

    fun discardBackupCandidate(candidate: BackupCandidate) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { container.backupManager.discard(candidate) } }
    }

    fun scanUnusedImages(onScanned: (OrphanScan) -> Unit) {
        viewModelScope.launch {
            isBackupBusy.value = true
            runCatching { container.storageMaintenance.scan() }
                .onSuccess { scan ->
                    if (scan.files.isEmpty()) _events.emit("没有需要清理的图片") else onScanned(scan)
                }
                .onFailure { _events.emit("扫描失败：${it.message.orEmpty()}") }
            isBackupBusy.value = false
        }
    }

    fun deleteUnusedImages(scan: OrphanScan) {
        viewModelScope.launch {
            isBackupBusy.value = true
            runCatching { container.storageMaintenance.delete(scan) }
                .onSuccess { count -> _events.emit("已清理 " + count + " 张未被引用的图片") }
                .onFailure { _events.emit("清理失败：${it.message.orEmpty()}") }
            isBackupBusy.value = false
        }
    }

    fun restoreBackup(candidate: BackupCandidate, onRestored: () -> Unit) {
        viewModelScope.launch {
            isBackupBusy.value = true
            runCatching { container.secretStore.prepare(); container.backupManager.restore(candidate) }
                .onSuccess { result ->
                    onRestored()
                    refreshPrimaryKey()
                    WujianWidgetProvider.refreshNow(container.application)
                    _events.emit(result.message + result.preRestoreBackupPath?.let { "；恢复前快照：$it" }.orEmpty())
                }
                .onFailure {
                    container.backupManager.discard(candidate)
                    _events.emit("恢复未完成：${it.message.orEmpty()}")
                }
            isBackupBusy.value = false
        }
    }

    fun importWallpaper(uri: Uri, onFinished: () -> Unit, onImported: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val image = container.attachmentStore.copyWallpaperFromUri(uri)
                val id = UUID.randomUUID().toString()
                container.settingsRepository.update { settings ->
                    val preferences = WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson)
                    settings.copy(wallpaperPreferencesJson = WallpaperPreferencesCodec.encode(preferences.copy(
                        library = preferences.library + UserWallpaper(id, "自己的风景 ${preferences.library.size + 1}", image.path),
                    )))
                }
                onImported("custom:$id")
                _events.emit("壁纸已放进自己的风景")
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _events.emit("导入失败：${error.message.orEmpty()}")
            } finally { onFinished() }
        }
    }

    fun applyWallpaper(key: String, veil: Int, target: String, conversationId: String?, onFinished: (Boolean) -> Unit) {
        viewModelScope.launch {
            runCatching {
                if (conversationId != null) {
                    val conversation = requireNotNull(repository.getConversation(conversationId)) { "会话不存在" }
                    val members = repository.getConversationAgents(conversationId).map { it.id }
                    repository.saveConversation(conversation.copy(backgroundKey = key), members)
                }
                container.settingsRepository.update { settings ->
                    val preferences = WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson)
                    settings.copy(wallpaperPreferencesJson = WallpaperPreferencesCodec.encode(preferences.copy(
                        globalKey = if (conversationId == null && target == "global") key else preferences.globalKey,
                        widgetKey = if (conversationId == null && target == "widget") key else preferences.widgetKey,
                        veilPercent = veil,
                    )))
                }
                WujianWidgetProvider.requestUpdate(container.application)
            }.onSuccess { onFinished(true); _events.emit("风景已更新") }
                .onFailure { if (it is CancellationException) throw it; onFinished(false); _events.emit("壁纸保存失败：${it.message.orEmpty()}") }
        }
    }

    fun report(message: String) {
        _events.tryEmit(message)
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(container) as T
        }
    }
}
