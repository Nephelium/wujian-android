package com.jingjing.xinyu.ui.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.domain.model.ChatMessage
import com.jingjing.xinyu.domain.model.MessageStatus
import com.jingjing.xinyu.domain.model.Speaker
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.LocalFileImage
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.components.rememberTimeAwareArtwork
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.Paper
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.SageMist

@Composable
fun FunctionalCompanionScreen(viewModel: AppViewModel, onOpenSettings: () -> Unit) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val actions by viewModel.aiActions.collectAsStateWithLifecycle()
    val replying by viewModel.isAiReplying.collectAsStateWithLifecycle()
    val apiKey by viewModel.apiKey.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val pendingImages = remember { mutableStateListOf<String>() }
    val listState = rememberLazyListState()
    val headerArtwork = rememberTimeAwareArtwork("companion-functional-header")
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.copyImage(it, "chat") { path -> pendingImages += path } }
    }

    LaunchedEffect(messages.size, replying) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex + if (actions.isNotEmpty()) 1 else 0)
    }

    Column(Modifier.fillMaxSize().background(Paper).imePadding()) {
        Box(Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 14.dp, vertical = 8.dp).clip(RoundedCornerShape(24.dp))) {
            Image(painterResource(headerArtwork.drawableRes), "陪伴页插画", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(PaperWhite.copy(alpha = 0.96f), PaperWhite.copy(alpha = 0.7f), PaperWhite.copy(alpha = 0.08f)))))
            Row(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                if (settings.companionAvatarPath.isNotBlank()) {
                    LocalFileImage(settings.companionAvatarPath, "陪伴者头像", Modifier.size(48.dp).clip(CircleShape))
                } else {
                    Image(
                        painter = painterResource(R.drawable.avatar_qiuye),
                        contentDescription = "秋叶头像",
                        modifier = Modifier.size(48.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(settings.companionName, style = MaterialTheme.typography.titleLarge)
                    Text("可以读取本地记录，但写入只能经过受控工具", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StatusPill(if (replying) "正在想" else "克制陪伴", color = PaperWhite.copy(alpha = 0.92f))
            }
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(9.dp).clickable(onClick = headerArtwork.showNext),
                color = PaperWhite.copy(alpha = 0.9f),
                shape = RoundedCornerShape(11.dp),
            ) { Text("${headerArtwork.period.label} · 换一张", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall) }
        }

        if (apiKey.isBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable(onClick = onOpenSettings),
                color = RoseMist,
                shape = RoundedCornerShape(14.dp),
            ) { Text("尚未配置 API Key，点这里前往设置。", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.labelLarge) }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(messages, key = { it.id }) { ChatBubble(it) }
            actions.firstOrNull { it.undoneAt == null }?.let { action ->
                item(key = "action-${action.id}") {
                    Surface(color = SageMist, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("✓ 本地操作 · 已执行", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(5.dp))
                            Text(action.reason, style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { viewModel.undoAiAction(action.id) }) { Text("撤销") }
                        }
                    }
                }
            }
            if (replying) item(key = "replying") { Text("${settings.companionName}正在组织语言……", color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
                        Text("×", modifier = Modifier.align(Alignment.TopEnd).background(PaperWhite, CircleShape).clickable { pendingImages.remove(path) }.padding(horizontal = 5.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Filled.Add, contentDescription = "添加图片")
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("和${settings.companionName}说点什么……") },
                maxLines = 5,
                shape = RoundedCornerShape(18.dp, 18.dp, 7.dp, 18.dp),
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

@Composable
private fun ChatBubble(message: ChatMessage) {
    val fromUser = message.speaker == Speaker.USER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.86f),
            color = if (fromUser) InkBlue else PaperWhite,
            contentColor = if (fromUser) PaperWhite else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(22.dp, 22.dp, if (fromUser) 22.dp else 7.dp, if (fromUser) 7.dp else 22.dp),
        ) {
            Column(Modifier.padding(13.dp)) {
                message.attachmentPaths.forEach { path ->
                    LocalFileImage(path, "聊天图片", Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(13.dp)))
                    Spacer(Modifier.height(8.dp))
                }
                if (message.text.isNotBlank()) Text(message.text, style = MaterialTheme.typography.bodyLarge)
                if (message.status == MessageStatus.FAILED) {
                    Spacer(Modifier.height(5.dp))
                    Text("发送失败，内容仍保存在本机", style = MaterialTheme.typography.labelSmall, color = if (fromUser) PaperWhite.copy(alpha = 0.8f) else MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
