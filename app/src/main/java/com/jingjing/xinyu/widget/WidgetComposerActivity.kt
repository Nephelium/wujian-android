package com.jingjing.xinyu.widget

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.ui.theme.XinyuTheme
import com.jingjing.xinyu.ui.components.MarkdownText
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID

class WidgetComposerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDimAmount(.48f)
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_NOTE
        val container = (application as WujianApplication).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            XinyuTheme(settings.themePreference) {
                WidgetComposerSheet(
                    mode = mode,
                    wallpaperPreferences = com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson),
                    companionName = settings.companionName,
                    userName = settings.userName,
                    loadHistory = {
                        val names = container.repository.getAllAgents().associate { it.id to it.name }
                        container.repository.getConversationHistory(PRIMARY_CONVERSATION_ID, 8).map { message ->
                            val speaker = when (message.senderKind) {
                                SenderKind.USER -> settings.userName
                                SenderKind.AGENT -> message.senderId?.let(names::get) ?: settings.companionName
                                SenderKind.SYSTEM -> "雾笺"
                            }
                            WidgetChatLine(speaker = speaker, text = message.text, fromUser = message.senderKind == SenderKind.USER)
                        }
                    },
                    onDismiss = ::finishAndRemoveTask,
                    onSaveNote = { text ->
                        container.repository.saveQuickNote(text)
                        WujianWidgetProvider.refreshNow(this@WidgetComposerActivity.applicationContext)
                    },
                    onSaveEvent = { title, date, time ->
                        container.repository.saveCalendarItem(
                            CalendarItem(
                                id = UUID.randomUUID().toString(),
                                title = title,
                                startsAt = date.atTime(time),
                                accent = 0xFF747BA8,
                                durationMinutes = 60,
                                isCompleted = false,
                            ),
                        )
                        WujianWidgetProvider.refreshNow(this@WidgetComposerActivity.applicationContext)
                    },
                    onSendChat = { text ->
                        // The reply runs in the application scope: closing this sheet only stops waiting,
                        // it does not cancel the request or lose the companion's answer.
                        val appContext = this@WidgetComposerActivity.applicationContext
                        container.applicationScope.async {
                            try {
                                container.conversationOrchestrator.sendUserMessage(PRIMARY_CONVERSATION_ID, text)
                            } finally {
                                runCatching { WujianWidgetProvider.refreshNow(appContext) }
                            }
                        }.await()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "widget_composer_mode"
        const val MODE_NOTE = "note"
        const val MODE_CHAT = "chat"
        const val MODE_EVENT = "event"
    }
}

@Composable
private fun WidgetComposerSheet(
    mode: String,
    wallpaperPreferences: com.jingjing.xinyu.data.settings.WallpaperPreferences,
    companionName: String,
    userName: String,
    loadHistory: suspend () -> List<WidgetChatLine>,
    onDismiss: () -> Unit,
    onSaveNote: suspend (String) -> Unit,
    onSaveEvent: suspend (String, LocalDate, LocalTime) -> Unit,
    onSendChat: suspend (String) -> Unit,
) {
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var history by remember { mutableStateOf(emptyList<WidgetChatLine>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var timeText by rememberSaveable {
        mutableStateOf(LocalDateTime.now().plusHours(1).withMinute(0).format(DateTimeFormatter.ofPattern("HH:mm")))
    }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(mode) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(mode) {
        if (mode == WidgetComposerActivity.MODE_CHAT) history = loadHistory()
    }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .3f)).clickable(onClick = onDismiss).imePadding().padding(14.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().clickable(enabled = false) {},
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                com.jingjing.xinyu.ui.components.WallpaperCanvas(
                    selection = wallpaperPreferences.widgetKey, preferences = wallpaperPreferences,
                    modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)), veil = .3f,
                ) {
                    Text("雾笺 · 此刻", Modifier.padding(14.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (mode) {
                                WidgetComposerActivity.MODE_CHAT -> "和${companionName.ifBlank { "秋叶" }}说话"
                                WidgetComposerActivity.MODE_EVENT -> "新建日程"
                                else -> "留下一点此刻"
                            },
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            when (mode) {
                                WidgetComposerActivity.MODE_CHAT -> "发送到秋叶的主私聊"
                                WidgetComposerActivity.MODE_EVENT -> "保存后立即出现在桌面小组件"
                                else -> "直接保存为随手记"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                if (mode == WidgetComposerActivity.MODE_CHAT && history.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().height(150.dp).verticalScroll(rememberScrollState()).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f), RoundedCornerShape(16.dp)).padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        history.forEach { line ->
                            Text(
                                line.speaker,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (line.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            )
                            MarkdownText(line.text, color = MaterialTheme.colorScheme.onSurfaceVariant, compact = true)
                        }
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; error = "" },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    minLines = when (mode) { WidgetComposerActivity.MODE_CHAT -> 2; WidgetComposerActivity.MODE_EVENT -> 1; else -> 3 },
                    maxLines = 6,
                    placeholder = { Text(when (mode) { WidgetComposerActivity.MODE_CHAT -> "说点什么……"; WidgetComposerActivity.MODE_EVENT -> "日程标题"; else -> "一句话、一个念头……" }) },
                    shape = RoundedCornerShape(18.dp),
                    trailingIcon = if (mode == WidgetComposerActivity.MODE_CHAT) {
                        {
                            IconButton(enabled = input.text.isNotBlank() && !busy, onClick = {
                                val outgoing = input.text.trim()
                                input = TextFieldValue("")
                                history = history + WidgetChatLine(userName, outgoing, fromUser = true)
                                busy = true
                                scope.launch {
                                    runCatching { onSendChat(outgoing) }
                                        .onSuccess { history = loadHistory() }
                                        .onFailure { error = it.message.orEmpty() }
                                    busy = false
                                }
                            }) { Icon(Icons.AutoMirrored.Filled.Send, "发送") }
                        }
                    } else null,
                )
                if (mode == WidgetComposerActivity.MODE_EVENT) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(dateText, { dateText = it; error = "" }, Modifier.weight(1.15f), label = { Text("日期") }, supportingText = { Text("YYYY-MM-DD") }, singleLine = true)
                        OutlinedTextField(timeText, { timeText = it; error = "" }, Modifier.weight(.85f), label = { Text("时间") }, supportingText = { Text("HH:mm") }, singleLine = true)
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (mode == WidgetComposerActivity.MODE_NOTE) {
                    Button(
                        enabled = input.text.isNotBlank() && !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                runCatching { onSaveNote(input.text.trim()) }
                                    .onSuccess { onDismiss() }
                                    .onFailure { error = it.message.orEmpty(); busy = false }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "保存中……" else "收好") }
                } else if (mode == WidgetComposerActivity.MODE_EVENT) {
                    Button(
                        enabled = input.text.isNotBlank() && !busy,
                        onClick = {
                            val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
                            val time = runCatching { LocalTime.parse(timeText.trim()) }.getOrNull()
                            if (date == null || time == null) {
                                error = "请按 YYYY-MM-DD 和 HH:mm 填写日期时间"
                            } else {
                                busy = true
                                scope.launch {
                                    runCatching { onSaveEvent(input.text.trim(), date, time) }
                                        .onSuccess { onDismiss() }
                                        .onFailure { error = it.message.orEmpty(); busy = false }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (busy) "保存中……" else "保存日程") }
                } else if (busy) {
                    Text("${companionName.ifBlank { "秋叶" }}正在组织语言……", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

private data class WidgetChatLine(
    val speaker: String,
    val text: String,
    val fromUser: Boolean,
)
