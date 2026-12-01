package com.jingjing.xinyu.ui.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.jingjing.xinyu.domain.chat.ChatTraceKind
import com.jingjing.xinyu.domain.chat.ChatTraceEvent
import com.jingjing.xinyu.data.settings.CompanionMode
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.ChatReplyPreferences
import com.jingjing.xinyu.domain.chat.ChatReplyPreferencesCodec
import com.jingjing.xinyu.domain.chat.DEFAULT_GROUP_REPLY_CHARACTERS
import com.jingjing.xinyu.domain.chat.Conversation
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.ConversationMessagePresentation
import com.jingjing.xinyu.domain.chat.ConversationScrollAction
import com.jingjing.xinyu.domain.chat.ConversationScrollPolicy
import com.jingjing.xinyu.domain.chat.ConversationTimelinePolicy
import com.jingjing.xinyu.domain.chat.ConversationType
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.LocalFileImage
import com.jingjing.xinyu.ui.components.MarkdownText
import com.jingjing.xinyu.ui.components.GroupAvatar
import com.jingjing.xinyu.ui.components.ProfileAvatar
import kotlin.math.absoluteValue

@Composable
fun ConversationScreen(
    conversationId: String,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenWallpapers: () -> Unit = {},
) {
    val actions by viewModel.aiActions.collectAsStateWithLifecycle()
    var showActions by rememberSaveable { mutableStateOf(false) }
    val allConversations by viewModel.conversations.collectAsStateWithLifecycle()
    val allAgents by viewModel.agents.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val replyPreferences = remember(settings.chatReplyPreferencesJson) {
        ChatReplyPreferencesCodec.decode(settings.chatReplyPreferencesJson)
    }
    val replyingIds by viewModel.replyingConversationIds.collectAsStateWithLifecycle()
    val diagnostics by viewModel.chatDiagnostics.collectAsStateWithLifecycle()
    var windowSize by rememberSaveable(conversationId) { mutableStateOf(100) }
    val window by remember(conversationId, windowSize) { viewModel.conversationWindow(conversationId, windowSize) }
        .collectAsStateWithLifecycle(initialValue = com.jingjing.xinyu.data.ConversationWindow())
    val messages = window.messages
    val memberIds by remember(conversationId) { viewModel.observeConversationMemberIds(conversationId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val conversation = allConversations.firstOrNull { it.id == conversationId }
    val agentMap = allAgents.associateBy { it.id }
    val replying = conversationId in replyingIds
    var input by rememberSaveable(conversationId, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    var pendingImages by rememberSaveable(conversationId) { mutableStateOf(emptyList<String>()) }
    val listState = rememberLazyListState()
    var initialPositioned by remember(conversationId) { mutableStateOf(false) }
    var previousMessageCount by remember(conversationId) { mutableStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var nextProactiveAt by remember(conversationId) { mutableStateOf<LocalDateTime?>(null) }
    var showMentionPicker by rememberSaveable { mutableStateOf(false) }
    var confirmDisband by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { if (pendingImages.size < 4) viewModel.copyImage(it, "chat") { path -> pendingImages = (pendingImages + path).take(4) } }
    }

    LaunchedEffect(conversationId) { viewModel.markConversationRead(conversationId) }
    LaunchedEffect(showSettings, conversation, settings.proactiveMinimumIntervalMinutes, settings.adaptiveProactiveEnabled) {
        if (showSettings && conversation != null) nextProactiveAt = viewModel.estimatedNextProactiveAt(conversation)
    }
    var lastMessageId by remember(conversationId) { mutableStateOf<String?>(null) }
    LaunchedEffect(messages.size, messages.lastOrNull()?.id) {
        val newest = messages.lastOrNull()?.id ?: return@LaunchedEffect
        if (lastMessageId == newest) {
            previousMessageCount = messages.size
            return@LaunchedEffect
        }
        lastMessageId = newest
        val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        when (
            ConversationScrollPolicy.decide(
                initialPositioned = initialPositioned,
                previousMessageCount = previousMessageCount,
                newMessageCount = messages.size,
                lastVisibleItemIndex = lastVisibleIndex,
            )
        ) {
            ConversationScrollAction.JUMP_TO_LATEST -> listState.scrollToItem(messages.lastIndex)
            ConversationScrollAction.FOLLOW_LATEST -> listState.animateScrollToItem(messages.lastIndex)
            ConversationScrollAction.NONE -> Unit
        }
        if (messages.isNotEmpty()) {
            initialPositioned = true
            previousMessageCount = messages.size
        }
        viewModel.markConversationRead(conversationId)
    }

    if (conversation == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("会话不存在或正在载入……") }
        return
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val selection = conversation.backgroundKey
        com.jingjing.xinyu.ui.components.WallpaperCanvas(selection, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().imePadding()) {
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .9f)) {
                Row(Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                    if (conversation.type == ConversationType.GROUP) {
                        GroupAvatar(
                            members = memberIds.mapNotNull(agentMap::get),
                            contentDescription = "${conversation.title}群头像",
                            modifier = Modifier.size(38.dp),
                            userName = settings.userName,
                            userAvatarPath = settings.userAvatarPath,
                        )
                        Spacer(Modifier.size(9.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(conversation.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                replying && conversation.type == ConversationType.DIRECT -> "对方正在输入中……"
                                replying -> "群成员正在输入中……"
                                conversation.type == ConversationType.GROUP -> "群聊 · ${memberIds.size} 位成员"
                                else -> "私聊"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onOpenWallpapers) { Text("壁纸") }
                    TextButton(onClick = { showActions = true }) { Text("操作") }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Filled.Settings, "会话设置") }
                }
            }
            if (window.hasEarlier && listState.firstVisibleItemIndex < 2) {
                TextButton(onClick = { windowSize = messages.size + 100 }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("查看更早的消息")
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                    Column {
                        if (
                            ConversationTimelinePolicy.shouldShowTimeSeparator(
                                previous = messages.getOrNull(index - 1)?.createdAt,
                                current = message.createdAt,
                            )
                        ) {
                            ConversationTimeSeparator(message.createdAt)
                            Spacer(Modifier.height(10.dp))
                        }
                        val action = actions.firstOrNull { "ai-action-${it.id}" == message.id }
                        ConversationBubble(
                            message, agentMap, conversation, settings.userName, settings.userAvatarPath,
                            actionUndone = action?.undoneAt != null,
                            onUndo = action?.takeIf { it.undoneAt == null }?.let { { viewModel.undoAiAction(it.id) } },
                        )
                    }
                }
            }
            if (!replying && messages.lastOrNull()?.senderKind == SenderKind.USER) {
                TextButton(onClick = { viewModel.sendConversationMessage(conversationId, "", retryOnly = true, retryMessageId = messages.lastOrNull()?.id) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("继续回复")
                }
            }
            if (pendingImages.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingImages.forEach { path ->
                        Box(Modifier.size(58.dp)) {
                            LocalFileImage(path, "待发送图片", Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)))
                            Text("×", Modifier.align(Alignment.TopEnd).background(MaterialTheme.colorScheme.surface, CircleShape).clickable { pendingImages = pendingImages - path }.padding(horizontal = 5.dp))
                        }
                    }
                }
            }
            if (showMentionPicker && conversation.type == ConversationType.GROUP) {
                Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .96f), tonalElevation = 2.dp) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        memberIds.mapNotNull(agentMap::get).forEach { member ->
                            TextButton(onClick = {
                                val mention = "@${member.name} "
                                if (!input.text.contains(mention)) {
                                    val start = input.selection.min.coerceIn(0, input.text.length)
                                    val end = input.selection.max.coerceIn(start, input.text.length)
                                    val prefix = if (start > 0 && !input.text[start - 1].isWhitespace()) " " else ""
                                    val inserted = prefix + mention
                                    val updated = input.text.replaceRange(start, end, inserted)
                                    input = TextFieldValue(updated, TextRange(start + inserted.length))
                                }
                                showMentionPicker = false
                            }) { Text("@${member.name}") }
                        }
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .9f)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.Bottom) {
                    IconButton(enabled = pendingImages.size < 4, onClick = { picker.launch("image/*") }) { Icon(Icons.Filled.Add, "发送图片") }
                    if (conversation.type == ConversationType.GROUP) {
                        TextButton(onClick = { showMentionPicker = !showMentionPicker }) { Text("@") }
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("说点什么……") },
                        maxLines = 5,
                        shape = RoundedCornerShape(20.dp),
                        trailingIcon = {
                            IconButton(
                                enabled = input.text.isNotBlank() || pendingImages.isNotEmpty(),
                                onClick = {
                                    val text = input.text
                                    val images = pendingImages.toList()
                                    viewModel.sendConversationMessage(conversationId, text, images) {
                                        input = TextFieldValue("")
                                        pendingImages = emptyList()
                                    }
                                },
                            ) { Icon(Icons.AutoMirrored.Filled.Send, "发送") }
                        },
                    )
                }
            }
        }
    }
    if (showActions) {
        AlertDialog(
            onDismissRequest = { showActions = false },
            title = { Text("AI 操作记录") },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("回看各会话的本地修改。已有后续编辑的内容会受到保护。", style = MaterialTheme.typography.bodySmall)
                    if (actions.isEmpty()) Text("还没有操作记录")
                    actions.forEach { action ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(action.reason, style = MaterialTheme.typography.bodyMedium)
                                Text(action.createdAt.toString().replace('T', ' ').take(16), style = MaterialTheme.typography.labelSmall)
                                if (action.undoneAt == null) TextButton(onClick = { viewModel.undoAiAction(action.id) }) { Text("撤销这次修改") }
                                else Text("已撤销", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showActions = false }) { Text("完成") } },
        )
    }
    if (showSettings) {
        ConversationSettingsDialog(
            conversation = conversation,
            allAgents = allAgents,
            initialMemberIds = memberIds,
            replyPreferences = replyPreferences,
            replying = replying,
            automaticEnabled = settings.proactiveChatEnabled && settings.companionMode != CompanionMode.QUIET,
            nextProactiveAt = nextProactiveAt,
            onTryNow = { viewModel.tryProactiveNow(conversationId) },
            onShowDiagnostics = { showDiagnostics = true },
            onDismiss = { showSettings = false },
            onSave = { updated, updatedMembers, replyLimits ->
                viewModel.updateConversation(updated, updatedMembers)
                if (updated.type == ConversationType.GROUP) {
                    viewModel.saveGroupReplyLimits(updated.id, replyLimits)
                }
                showSettings = false
            },
            onDisband = if (conversation.type == ConversationType.GROUP) {
                { showSettings = false; confirmDisband = true }
            } else null,
        )
    }
    if (showDiagnostics) {
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            title = { Text(stringResource(R.string.proactive_diagnostics)) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.proactive_diagnostics_hint), style = MaterialTheme.typography.bodySmall)
                    val recent = diagnostics[conversationId].orEmpty()
                    if (recent.isEmpty()) Text(stringResource(R.string.proactive_diagnostics_empty))
                    recent.asReversed().forEach { event ->
                        Text(traceDescription(event), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDiagnostics = false }) { Text("完成") } },
        )
    }
    if (confirmDisband) {
        AlertDialog(
            onDismissRequest = { confirmDisband = false },
            title = { Text("解散“${conversation.title}”？") },
            text = { Text("群内消息、成员关系和自主会话记录会被删除，此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.disbandConversation(conversation.id) { onBack() }
                    confirmDisband = false
                }) { Text("解散群聊", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDisband = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ConversationTimeSeparator(createdAt: java.time.LocalDateTime) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp)) {
            Text(
                text = ConversationTimelinePolicy.formatTimeSeparator(createdAt),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConversationBubble(
    message: ConversationMessage,
    agents: Map<String, AgentProfile>,
    conversation: Conversation,
    userName: String,
    userAvatarPath: String,
    actionUndone: Boolean = false,
    onUndo: (() -> Unit)? = null,
) {
    if (message.senderKind == SenderKind.SYSTEM) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Surface(
                modifier = Modifier.widthIn(max = 320.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .88f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(17.dp),
                    )
                    Column {
                        Text("App 回执", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        MarkdownText(message.text, compact = true)
                        if (actionUndone) Text("已撤销", style = MaterialTheme.typography.labelMedium)
                        else if (onUndo != null) TextButton(onClick = onUndo) { Text("撤销这次修改") }
                    }
                }
            }
        }
        return
    }
    val fromUser = message.senderKind == SenderKind.USER
    val agent = message.senderId?.let(agents::get)
    val agentName = agent?.name ?: if (message.senderId != null) "已删除角色" else "雾笺"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!fromUser) {
            ProfileAvatar(
                imagePath = agent?.avatarPath.orEmpty(), fallbackText = if (agent == null) "删" else agentName,
                fallbackDrawable = if (agent?.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                contentDescription = "${agentName}头像", modifier = Modifier.size(38.dp),
            )
            Spacer(Modifier.size(7.dp))
        }
        Surface(
            modifier = Modifier.widthIn(max = 300.dp),
            color = if (fromUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .96f) else MaterialTheme.colorScheme.surface.copy(alpha = .96f),
            shape = RoundedCornerShape(18.dp, 18.dp, if (fromUser) 18.dp else 5.dp, if (fromUser) 5.dp else 18.dp),
            shadowElevation = 1.dp,
        ) {
            Column(Modifier.padding(12.dp)) {
                if (!fromUser && conversation.type == ConversationType.GROUP) {
                    Text(agentName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                }
                message.attachmentPaths.forEach { path ->
                    LocalFileImage(path, "聊天图片", Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(13.dp)))
                    Spacer(Modifier.height(7.dp))
                }
                val displayText = if (message.senderKind == SenderKind.AGENT) {
                    ConversationMessagePresentation.stripContextMetadata(message.text)
                } else {
                    message.text
                }
                if (displayText.isNotBlank()) {
                    MarkdownText(displayText)
                }
            }
        }
        if (fromUser) {
            Spacer(Modifier.size(7.dp))
            ProfileAvatar(userAvatarPath, userName, "用户头像", Modifier.size(38.dp))
        }
    }
}

@Composable
private fun ConversationSettingsDialog(
    conversation: Conversation,
    allAgents: List<AgentProfile>,
    initialMemberIds: List<String>,
    replyPreferences: ChatReplyPreferences,
    replying: Boolean,
    automaticEnabled: Boolean,
    nextProactiveAt: LocalDateTime?,
    onTryNow: () -> Unit,
    onShowDiagnostics: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Conversation, List<String>, Map<String, Int>) -> Unit,
    onDisband: (() -> Unit)?,
) {
    var title by rememberSaveable { mutableStateOf(conversation.title) }
    var memberIds by remember(initialMemberIds) { mutableStateOf(initialMemberIds.toSet()) }
    var proactive by rememberSaveable { mutableStateOf(conversation.proactiveEnabled) }
    var hours by rememberSaveable { mutableStateOf((conversation.minimumSilenceMinutes / 60).toString()) }
    var budget by rememberSaveable { mutableStateOf(conversation.maxAutonomousMessages.toString()) }
    val replyLimitTexts = remember(conversation.id, initialMemberIds, replyPreferences) {
        mutableStateMapOf<String, String>().apply {
            initialMemberIds.forEach { agentId ->
                put(agentId, replyPreferences.groupLimit(conversation.id, agentId).toString())
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("会话设置") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("聊天背景可在会话顶部的“壁纸”中预览和选择。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (conversation.type == ConversationType.GROUP) {
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("群聊名称") }, singleLine = true)
                    Text("群成员", style = MaterialTheme.typography.labelLarge)
                    allAgents.forEach { agent ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                memberIds = if (agent.id in memberIds) {
                                    memberIds - agent.id
                                } else {
                                    replyLimitTexts.putIfAbsent(agent.id, DEFAULT_GROUP_REPLY_CHARACTERS.toString())
                                    memberIds + agent.id
                                }
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(agent.id in memberIds, onCheckedChange = null)
                            ProfileAvatar(
                                agent.avatarPath,
                                agent.name,
                                "${agent.name}头像",
                                Modifier.size(32.dp),
                                if (agent.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(agent.name)
                        }
                    }
                    Text("群内最长回复字数", style = MaterialTheme.typography.labelLarge)
                    allAgents.filter { it.id in memberIds }.forEach { agent ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ProfileAvatar(
                                agent.avatarPath,
                                agent.name,
                                "${agent.name}头像",
                                Modifier.size(30.dp),
                                if (agent.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(agent.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            OutlinedTextField(
                                value = replyLimitTexts[agent.id] ?: DEFAULT_GROUP_REPLY_CHARACTERS.toString(),
                                onValueChange = { replyLimitTexts[agent.id] = it.filter(Char::isDigit).take(4) },
                                modifier = Modifier.weight(.72f),
                                label = { Text("字数") },
                                singleLine = true,
                            )
                        }
                    }
                    Text("每位角色可在这个总字数内连发多条短消息。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.group_first_pass_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("允许主动聊天")
                        Text(
                            if (conversation.type == ConversationType.GROUP) "到时间后由群成员决定是否开启话题" else "到时间后由对方决定是否来找你",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Switch(proactive, { proactive = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(hours, { hours = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("最短/小时") })
                    if (conversation.type == ConversationType.GROUP) {
                        OutlinedTextField(budget, { budget = it.filter(Char::isDigit) }, Modifier.weight(1f), label = { Text("上限/条") })
                    }
                }
                Text("需同时开启总设置中的主动聊天；最短间隔不少于 2 小时。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!automaticEnabled || !conversation.proactiveEnabled) {
                    Text(stringResource(R.string.proactive_switch_off), style = MaterialTheme.typography.bodySmall)
                } else if (nextProactiveAt != null) {
                    Text(stringResource(R.string.proactive_next_at, nextProactiveAt.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.proactive_next_hint), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.proactive_try_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onTryNow, enabled = !replying) {
                        Text(stringResource(if (replying) R.string.proactive_try_running else R.string.proactive_try_now))
                    }
                    TextButton(onClick = onShowDiagnostics) { Text(stringResource(R.string.proactive_diagnostics)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    conversation.copy(
                        title = title.trim().ifBlank { conversation.title },
                        proactiveEnabled = proactive,
                        minimumSilenceMinutes = (hours.toIntOrNull() ?: 2).coerceAtLeast(2) * 60,
                        maxAutonomousMessages = (budget.toIntOrNull() ?: 10).coerceIn(1, 20),
                    ),
                    if (conversation.type == ConversationType.GROUP) memberIds.toList() else initialMemberIds,
                    memberIds.associateWith { agentId ->
                        replyLimitTexts[agentId]?.toIntOrNull() ?: DEFAULT_GROUP_REPLY_CHARACTERS
                    },
                )
            }, enabled = conversation.type != ConversationType.GROUP || memberIds.isNotEmpty()) { Text("保存") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDisband != null) {
                    TextButton(onClick = onDisband) { Text("解散群聊", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun traceDescription(event: ChatTraceEvent): String {
    val description = stringResource(when (event.kind) {
        ChatTraceKind.STARTED -> R.string.trace_started
        ChatTraceKind.REPLY -> R.string.trace_reply
        ChatTraceKind.PASS -> R.string.trace_pass
        ChatTraceKind.END -> R.string.trace_end
        ChatTraceKind.MISSING_KEY -> R.string.trace_missing_key
        ChatTraceKind.REQUEST_FAILED -> R.string.trace_failed
        ChatTraceKind.FINISHED -> R.string.trace_finished
        ChatTraceKind.CANCELLED -> R.string.trace_cancelled
        ChatTraceKind.DISABLED -> R.string.trace_disabled
        ChatTraceKind.QUIET_HOURS -> R.string.trace_quiet
        ChatTraceKind.NETWORK -> R.string.trace_network
        ChatTraceKind.CHARGING -> R.string.trace_charging
        ChatTraceKind.COOLDOWN -> R.string.trace_cooldown
        ChatTraceKind.BUSY -> R.string.trace_busy
    }, event.count)
    return listOf(event.at.format(DateTimeFormatter.ofPattern("HH:mm:ss")), event.agentName, description).filter(String::isNotBlank).joinToString(" · ")
}

private fun chatBackground(key: String): Int = when (key.hashCode().absoluteValue % 4) {
    0 -> R.drawable.wujian_chat_01_dawn
    1 -> R.drawable.wujian_chat_02_day
    2 -> R.drawable.wujian_chat_03_dusk
    else -> R.drawable.wujian_chat_04_night
}
