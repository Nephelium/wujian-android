package com.jingjing.xinyu.ui.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.settings.AiProvider
import com.jingjing.xinyu.domain.chat.AgentPromptTemplates
import com.jingjing.xinyu.domain.chat.AgentPromptTemplate
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.CustomAgentTemplateCodec
import com.jingjing.xinyu.domain.chat.ChatReplyPreferencesCodec
import com.jingjing.xinyu.domain.chat.DEFAULT_PRIVATE_REPLY_CHARACTERS
import com.jingjing.xinyu.domain.chat.ConversationType
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.ProfileAvatar
import com.jingjing.xinyu.ui.components.GroupAvatar
import java.time.format.DateTimeFormatter

@Composable
fun CompanionHubScreen(
    viewModel: AppViewModel,
    onOpenConversation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMemories: (String?) -> Unit,
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val agents by viewModel.agents.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unread by viewModel.unreadChatCount.collectAsStateWithLifecycle()
    val mentions by viewModel.unreadMentionCount.collectAsStateWithLifecycle()
    var showCreateAgent by rememberSaveable { mutableStateOf(false) }
    var showCreateGroup by rememberSaveable { mutableStateOf(false) }
    var editingAgent by remember { mutableStateOf<AgentProfile?>(null) }

    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Transparent),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 18.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.jingjing.xinyu.ui.components.PageHeader("陪伴", "有话慢慢说，有人轻轻听")
                    Text(
                        when {
                            mentions > 0 -> "有 $mentions 条消息在叫你"
                            unread > 0 -> "$unread 条新消息，慢慢看就好"
                            else -> "从一个熟悉的名字，开始今天的对话"
                        },
                        color = if (mentions > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        AssistChip(
                            onClick = { showCreateAgent = true },
                            label = { Text("创建角色") },
                            leadingIcon = { Icon(Icons.Filled.Add, null) },
                            modifier = Modifier.weight(1f),
                        )
                        AssistChip(
                            onClick = { showCreateGroup = true },
                            label = { Text("创建群聊") },
                            leadingIcon = { Icon(Icons.Filled.Add, null) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AssistChip(
                        onClick = { onOpenMemories(null) },
                        label = { Text("查看角色记忆库") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("角色", style = MaterialTheme.typography.titleMedium)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        agents.forEach { agent ->
                            Surface(
                                modifier = Modifier.clickable {
                                    if (agent.id == PRIMARY_AGENT_ID) onOpenSettings() else editingAgent = agent
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .58f),
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    ProfileAvatar(
                                        agent.avatarPath,
                                        agent.name,
                                        "${agent.name}头像",
                                        Modifier.size(44.dp),
                                        if (agent.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                                    )
                                    Text(agent.name, style = MaterialTheme.typography.labelLarge)
                                    Text(if (agent.id == PRIMARY_AGENT_ID) "设置" else "编辑", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            items(conversations, key = { it.id }) { conversation ->
                val conversationMessages by viewModel.observeConversationMessages(conversation.id)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val latest = conversationMessages.lastOrNull()
                val unreadHere = conversationMessages.count { it.senderKind == SenderKind.AGENT && it.readAt == null }
                val mentionsHere = conversationMessages.count { it.mentionsUser && it.readAt == null }
                val directAgent = if (conversation.type == ConversationType.DIRECT) {
                    if (conversation.id.endsWith(PRIMARY_AGENT_ID) || conversation.isPinned) agents.firstOrNull { it.id == PRIMARY_AGENT_ID }
                    else agents.firstOrNull { conversation.id.endsWith(it.id) }
                } else null
                val memberIds by viewModel.observeConversationMemberIds(conversation.id)
                    .collectAsStateWithLifecycle(initialValue = emptyList())
                val groupMembers = memberIds.mapNotNull { id -> agents.firstOrNull { it.id == id } }
                Surface(
                    onClick = { onOpenConversation(conversation.id) },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "打开会话：${conversation.title}" },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (directAgent != null) {
                            ProfileAvatar(
                                imagePath = directAgent.avatarPath,
                                fallbackText = directAgent.name,
                                fallbackDrawable = if (directAgent.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                                contentDescription = "${directAgent.name}头像",
                                modifier = Modifier.size(52.dp),
                            )
                        } else {
                            GroupAvatar(
                                members = groupMembers,
                                contentDescription = "${conversation.title}群头像",
                                modifier = Modifier.size(52.dp),
                                userName = settings.userName,
                                userAvatarPath = settings.userAvatarPath,
                            )
                        }
                        Spacer(Modifier.size(13.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(conversation.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                if (mentionsHere > 0) {
                                    Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                                        Text("@$mentionsHere", Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Spacer(Modifier.size(5.dp))
                                } else if (unreadHere > 0) {
                                    Surface(color = MaterialTheme.colorScheme.error, shape = CircleShape) {
                                        Text(unreadHere.toString(), Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.onError, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Spacer(Modifier.size(5.dp))
                                }
                                Text(conversation.lastActivityAt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                latest?.let { message ->
                                    val speaker = when (message.senderKind) {
                                        SenderKind.USER -> "我"
                                        SenderKind.SYSTEM -> "App"
                                        SenderKind.AGENT -> agents.firstOrNull { it.id == message.senderId }?.name ?: "已删除角色"
                                    }
                                    "$speaker：${message.text.take(34)}"
                                } ?: if (conversation.type == ConversationType.GROUP) {
                                    if (conversation.proactiveEnabled) "群聊 · 可在沉默后克制地主动说话" else "群聊 · 主动聊天已关闭"
                                } else if (directAgent?.id == PRIMARY_AGENT_ID) {
                                    if (conversation.proactiveEnabled) "秋叶主窗口 · 可主动来找你" else "秋叶主窗口 · 小组件也会发送到这里"
                                } else if (conversation.proactiveEnabled) "私聊 · 可主动来找你" else "私聊 · 主动聊天已关闭",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateAgent) {
        AgentEditorDialog(viewModel, initial = null, onDismiss = { showCreateAgent = false }, onOpenMemories = onOpenMemories) { id ->
            showCreateAgent = false
            onOpenConversation(id)
        }
    }
    editingAgent?.let { agent ->
        AgentEditorDialog(
            viewModel = viewModel,
            initial = agent,
            onDismiss = { editingAgent = null },
            onOpenMemories = { agentId -> editingAgent = null; onOpenMemories(agentId) },
            onCreated = { editingAgent = null },
        )
    }
    if (showCreateGroup) {
        CreateGroupDialog(viewModel, onDismiss = { showCreateGroup = false }) { id ->
            showCreateGroup = false
            onOpenConversation(id)
        }
    }
}

@Composable
private fun AgentEditorDialog(
    viewModel: AppViewModel,
    initial: AgentProfile?,
    onDismiss: () -> Unit,
    onOpenMemories: (String?) -> Unit,
    onCreated: (String) -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val customTemplates = remember(settings.customAgentTemplatesJson) {
        CustomAgentTemplateCodec.decode(settings.customAgentTemplatesJson).map { value ->
            AgentPromptTemplate(value.id, value.defaultName, value.title, "自己保存的人格模板", value.personaPrompt)
        }
    }
    val templates = AgentPromptTemplates.selectable + customTemplates
    val replyPreferences = remember(settings.chatReplyPreferencesJson) {
        ChatReplyPreferencesCodec.decode(settings.chatReplyPreferencesJson)
    }
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var avatarPath by rememberSaveable(initial?.id) { mutableStateOf(initial?.avatarPath.orEmpty()) }
    var provider by rememberSaveable(initial?.id) { mutableStateOf(initial?.provider ?: AiProvider.DEEPSEEK) }
    var baseUrl by rememberSaveable(initial?.id) { mutableStateOf(initial?.baseUrl ?: provider.defaultBaseUrl) }
    var model by rememberSaveable(initial?.id) { mutableStateOf(initial?.model ?: provider.defaultModel) }
    var key by rememberSaveable(initial?.id) { mutableStateOf("") }
    var selectedTemplateId by rememberSaveable(initial?.id) { mutableStateOf<String?>(null) }
    var prompt by rememberSaveable(initial?.id) { mutableStateOf(initial?.personaPrompt ?: AgentPromptTemplates.selectable.first().personaPrompt) }
    var enabled by rememberSaveable(initial?.id) { mutableStateOf(initial?.enabled ?: true) }
    var privateReplyLimit by rememberSaveable(initial?.id) {
        mutableStateOf((initial?.id?.let(replyPreferences::privateLimit) ?: DEFAULT_PRIVATE_REPLY_CHARACTERS).toString())
    }
    var showSaveTemplate by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(initial?.id) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.copyImage(it, "avatars") { avatarPath = it } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "创建一个独立角色" else "编辑${initial.name}") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(avatarPath, name.ifBlank { "新" }, "角色头像", Modifier.size(52.dp))
                        Spacer(Modifier.size(10.dp))
                        TextButton(onClick = { picker.launch("image/*") }) { Text("选择头像") }
                    }
                }
                item { OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("名称") }, singleLine = true) }
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiProvider.entries.forEach { item ->
                            FilterChip(
                                selected = provider == item,
                                onClick = { provider = item; baseUrl = item.defaultBaseUrl; model = item.defaultModel },
                                label = { Text(item.displayName) },
                            )
                        }
                    }
                }
                item { OutlinedTextField(baseUrl, { baseUrl = it }, Modifier.fillMaxWidth(), label = { Text("Base URL") }, singleLine = true) }
                item { OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("模型") }, singleLine = true) }
                item {
                    OutlinedTextField(
                        key,
                        { key = it },
                        Modifier.fillMaxWidth(),
                        label = { Text(if (initial == null) "独立 API Key（加密保存在本机）" else "新 API Key（留空则保持不变）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
                if (initial != null) {
                    item {
                        TextButton(onClick = { onOpenMemories(initial.id) }) {
                            Text("查看并编辑${initial.name}的记忆")
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("启用角色")
                                Text("停用后不会参与私聊或群聊回复", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(enabled, { enabled = it })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = privateReplyLimit,
                        onValueChange = { privateReplyLimit = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("私聊最长回复字数") },
                        supportingText = { Text("范围 40–4000；私聊允许拆成多条连续消息") },
                        singleLine = true,
                    )
                }
                item { Text("人格模板", style = MaterialTheme.typography.labelLarge) }
                item {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        templates.forEach { template ->
                            FilterChip(
                                selected = selectedTemplateId == template.id,
                                onClick = {
                                    selectedTemplateId = template.id
                                    prompt = template.personaPrompt
                                    if (name.isBlank()) name = template.defaultName
                                },
                                label = { Text(template.title) },
                            )
                        }
                    }
                }
                item { OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth().height(180.dp), label = { Text("人格提示词") }) }
                item {
                    TextButton(onClick = { showSaveTemplate = true }, enabled = prompt.isNotBlank()) {
                        Text("将当前人格保存为模板")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (initial == null) {
                    viewModel.createAgent(
                        name, avatarPath, provider, baseUrl, model, key, prompt,
                        privateReplyLimit.toIntOrNull() ?: DEFAULT_PRIVATE_REPLY_CHARACTERS,
                        onCreated,
                    )
                } else {
                    viewModel.savePrivateReplyLimit(
                        initial.id,
                        privateReplyLimit.toIntOrNull() ?: DEFAULT_PRIVATE_REPLY_CHARACTERS,
                    )
                    viewModel.updateAgent(
                        initial.copy(
                            name = name,
                            avatarPath = avatarPath,
                            provider = provider,
                            baseUrl = baseUrl,
                            model = model,
                            personaPrompt = prompt,
                            enabled = enabled,
                        ),
                        apiKey = key,
                    ) { onCreated("conversation-direct-${initial.id}") }
                }
            }) { Text(if (initial == null) "创建" else "保存") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initial != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("删除角色", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除“${initial.name}”？") },
            text = { Text("该角色的私聊、API Key 与群成员关系会被删除；群聊中的历史发言仍会保留，并标记为“已删除角色”。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAgent(initial.id) { onDismiss() }
                    confirmDelete = false
                }) { Text("删除角色", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
    if (showSaveTemplate) {
        SaveTemplateDialog(
            initialName = name,
            onDismiss = { showSaveTemplate = false },
            onSave = { title, defaultName ->
                viewModel.saveCustomAgentTemplate(title, defaultName, prompt)
                showSaveTemplate = false
            },
        )
    }
}

@Composable
private fun SaveTemplateDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var defaultName by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("保存自定义模板") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("模板名称") }, singleLine = true)
                OutlinedTextField(defaultName, { defaultName = it }, Modifier.fillMaxWidth(), label = { Text("默认角色名") }, singleLine = true)
            }
        },
        confirmButton = { Button(onClick = { onSave(title, defaultName) }, enabled = title.isNotBlank()) { Text("保存模板") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun CreateGroupDialog(viewModel: AppViewModel, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val agents by viewModel.agents.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf(PRIMARY_AGENT_ID)) }
    var proactive by rememberSaveable { mutableStateOf(false) }
    var minHours by rememberSaveable { mutableStateOf((settings.proactiveMinimumIntervalMinutes / 60).coerceAtLeast(2).toString()) }
    var budget by rememberSaveable { mutableStateOf(settings.proactiveMaxMessages.coerceIn(1, 20).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("创建群聊") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                item { OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("群聊名称") }) }
                item { Text("邀请角色", style = MaterialTheme.typography.labelLarge) }
                items(agents, key = { it.id }) { agent ->
                    Row(Modifier.fillMaxWidth().clickable { selected = if (agent.id in selected) selected - agent.id else selected + agent.id }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(agent.id in selected, onCheckedChange = null)
                        ProfileAvatar(agent.avatarPath, agent.name, "${agent.name}头像", Modifier.size(34.dp), if (agent.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null)
                        Spacer(Modifier.size(8.dp)); Text(agent.name)
                        if (agent.id == PRIMARY_AGENT_ID) Text(" · 唯一可整理本地内容", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("允许 AI 主动聊天"); Text("全局开关与本群开关需同时开启", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(proactive, { proactive = it })
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(minHours, { minHours = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("最短间隔/小时") })
                        OutlinedTextField(budget, { budget = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("最多 AI 消息") })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selected.isNotEmpty(),
                onClick = {
                    viewModel.createGroup(
                        title, selected.toList(), "chat-mist-01", proactive,
                        (minHours.toIntOrNull() ?: 2).coerceAtLeast(2) * 60,
                        (budget.toIntOrNull() ?: 10).coerceIn(1, 20), onCreated,
                    )
                },
            ) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
