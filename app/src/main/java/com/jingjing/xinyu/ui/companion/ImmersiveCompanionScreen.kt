package com.jingjing.xinyu.ui.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.domain.model.ChatMessage
import com.jingjing.xinyu.domain.model.MessageStatus
import com.jingjing.xinyu.domain.model.Speaker
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.LocalFileImage
import com.jingjing.xinyu.ui.components.MarkdownText
import com.jingjing.xinyu.ui.components.ProfileAvatar
import com.jingjing.xinyu.ui.components.rememberTimeAwareArtwork
import kotlinx.coroutines.delay

@Composable
fun ImmersiveCompanionScreen(viewModel: AppViewModel, onOpenSettings: () -> Unit) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val actions by viewModel.aiActions.collectAsStateWithLifecycle()
    val replying by viewModel.isAiReplying.collectAsStateWithLifecycle()
    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val pendingImages = remember { mutableStateListOf<String>() }
    val listState = rememberLazyListState()
    val period = rememberTimeAwareArtwork("chat-background-clock").period
    val background = when (period) {
        com.jingjing.xinyu.ui.components.ArtworkPeriod.DAWN -> R.drawable.wujian_chat_01_dawn
        com.jingjing.xinyu.ui.components.ArtworkPeriod.DAY -> R.drawable.wujian_chat_02_day
        com.jingjing.xinyu.ui.components.ArtworkPeriod.DUSK -> R.drawable.wujian_chat_03_dusk
        com.jingjing.xinyu.ui.components.ArtworkPeriod.NIGHT -> R.drawable.wujian_chat_04_night
    }
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.35f
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.copyImage(it, "chat") { path -> pendingImages += path } }
    }

    LaunchedEffect(messages.size, actions.size, replying) {
        delay(80)
        val target = listState.layoutInfo.totalItemsCount - 1
        if (target >= 0) listState.animateScrollToItem(target)
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(painterResource(background), "聊天背景", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize().background(
                if (darkTheme) MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
            ),
        )

        Column(Modifier.fillMaxSize().imePadding()) {
            Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(settings.companionName, style = MaterialTheme.typography.titleMedium)
                    if (replying) Text("正在组织语言……", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "设置") }
            }

            if (apiKey.isBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp).clickable(onClick = onOpenSettings),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("尚未配置 API Key，消息仍会保存在本机。点这里前往设置。", modifier = Modifier.padding(11.dp), style = MaterialTheme.typography.labelMedium) }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
            ) {
                items(messages, key = { it.id }) { message -> AvatarChatBubble(message, settings) }
                actions.firstOrNull { it.undoneAt == null }?.let { action ->
                    item(key = "action-${action.id}") {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f), shape = RoundedCornerShape(17.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 44.dp)) {
                            Column(Modifier.padding(13.dp)) {
                                Text("✓ 本地操作 · 已执行", style = MaterialTheme.typography.labelLarge)
                                Text(action.reason, style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { viewModel.undoAiAction(action.id) }) { Text("撤销") }
                            }
                        }
                    }
                }
                if (replying) item(key = "replying") { ReplyingBubble(settings) }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                AssistChip(onClick = { input = "帮我收束今天，并生成一份日记草稿" }, label = { Text("收束今天") })
                AssistChip(onClick = { input = "根据我的记录，帮我安排明天" }, label = { Text("安排明天") })
            }
            if (pendingImages.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pendingImages.forEach { path ->
                        Box(Modifier.size(58.dp)) {
                            LocalFileImage(path, "待发送图片", Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)))
                            Text("×", modifier = Modifier.align(Alignment.TopEnd).background(MaterialTheme.colorScheme.surface, CircleShape).clickable { pendingImages.remove(path) }.padding(horizontal = 5.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { imagePicker.launch("image/*") }) { Icon(Icons.Filled.Add, contentDescription = "添加图片") }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("和${settings.companionName}说点什么……") },
                    maxLines = 5,
                    shape = RoundedCornerShape(19.dp),
                    trailingIcon = {
                        IconButton(
                            enabled = !replying && (input.isNotBlank() || pendingImages.isNotEmpty()),
                            onClick = {
                                val queuedText = input
                                val queuedImages = pendingImages.toList()
                                viewModel.sendChat(queuedText, queuedImages) {
                                    input = ""
                                    pendingImages.clear()
                                }
                            },
                        ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送") }
                    },
                )
            }
        }
    }
}

@Composable
private fun AvatarChatBubble(message: ChatMessage, settings: AppSettings) {
    val fromUser = message.speaker == Speaker.USER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Top) {
        if (!fromUser) {
            ProfileAvatar(
                imagePath = settings.companionAvatarPath,
                fallbackText = settings.companionName,
                fallbackDrawable = R.drawable.avatar_qiuye,
                contentDescription = "${settings.companionName}头像",
                modifier = Modifier.size(38.dp),
            )
            Spacer(Modifier.size(8.dp))
        }
        Surface(
            modifier = Modifier.fillMaxWidth(if (fromUser) 0.82f else 0.9f),
            color = if (fromUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.96f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(18.dp, 18.dp, if (fromUser) 18.dp else 5.dp, if (fromUser) 5.dp else 18.dp),
            shadowElevation = 1.dp,
        ) {
            Column(Modifier.padding(12.dp)) {
                message.attachmentPaths.forEach { path ->
                    LocalFileImage(path, "聊天图片", Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(13.dp)))
                    Spacer(Modifier.height(8.dp))
                }
                if (message.text.isNotBlank()) {
                    if (fromUser) Text(message.text, style = MaterialTheme.typography.bodyLarge)
                    else MarkdownText(message.text)
                }
                if (message.status == MessageStatus.FAILED) {
                    Spacer(Modifier.height(5.dp))
                    Text("发送失败，内容仍保存在本机", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (fromUser) {
            Spacer(Modifier.size(8.dp))
            ProfileAvatar(
                imagePath = settings.userAvatarPath,
                fallbackText = settings.userName,
                contentDescription = "用户头像",
                modifier = Modifier.size(38.dp),
            )
        }
    }
}

@Composable
private fun ReplyingBubble(settings: AppSettings) {
    Row(verticalAlignment = Alignment.Top) {
        ProfileAvatar(
            imagePath = settings.companionAvatarPath,
            fallbackText = settings.companionName,
            fallbackDrawable = R.drawable.avatar_qiuye,
            contentDescription = "${settings.companionName}头像",
            modifier = Modifier.size(38.dp),
        )
        Spacer(Modifier.size(8.dp))
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f), shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 5.dp)) {
            Text("正在组织语言……", modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
