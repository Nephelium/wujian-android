package com.jingjing.xinyu.ui.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.StateSource
import com.jingjing.xinyu.domain.time.logicalDate
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.MetricLine
import com.jingjing.xinyu.ui.components.MoodHalo
import com.jingjing.xinyu.ui.components.PageHeader
import com.jingjing.xinyu.ui.components.ProfileAvatar
import com.jingjing.xinyu.ui.components.SectionLabel
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.components.rememberTimeAwareArtwork
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.Sage
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun FunctionalHomeScreen(
    viewModel: AppViewModel,
    onOpenSettings: () -> Unit,
    onOpenCompanion: () -> Unit,
    onWriteJournal: () -> Unit,
    onOpenEntry: (String, EntryKind) -> Unit,
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val states by viewModel.dailyStates.collectAsStateWithLifecycle()
    val events by viewModel.calendarItems.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unreadMessages by viewModel.unreadChatCount.collectAsStateWithLifecycle()
    val unreadMentions by viewModel.unreadMentionCount.collectAsStateWithLifecycle()
    val today = logicalDate(LocalDateTime.now())
    val todayState = states.firstOrNull { it.date == today }
    var quickNote by rememberSaveable { mutableStateOf("") }
    var showStateEditor by rememberSaveable { mutableStateOf(false) }
    var showEventEditor by rememberSaveable { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarItem?>(null) }
    val futureEvents = events.filter { !it.startsAt.toLocalDate().isBefore(today) }.sortedBy(CalendarItem::startsAt)
    val upcomingEvents = if (futureEvents.size <= 3) futureEvents else futureEvents.filterNot(CalendarItem::isCompleted).take(3)
    val heroArtwork = rememberTimeAwareArtwork("home-functional-hero")
    val greeting = when (LocalTime.now().hour) {
        in 5..10 -> "早上好"
        in 11..17 -> "下午好"
        else -> "晚上好"
    }

    if (showStateEditor) {
        DailyStateEditorDialog(
            initial = todayState,
            date = today,
            onDismiss = { showStateEditor = false },
            onSave = {
                viewModel.saveDailyState(it)
                showStateEditor = false
            },
        )
    }
    if (showEventEditor) {
        CalendarItemEditorDialog(
            initial = editingEvent,
            onDismiss = { showEventEditor = false; editingEvent = null },
            onSave = { item -> viewModel.saveCalendarItem(item) { showEventEditor = false } },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        PageHeader(
            title = "$greeting，${settings.userName}",
            subtitle = today.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.SIMPLIFIED_CHINESE)) + "  ·  今天也可以慢一点",
            trailing = {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "设置", tint = InkBlue)
                }
            },
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(218.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenCompanion),
        ) {
            Image(
                painter = painterResource(heroArtwork.drawableRes),
                contentDescription = "雾笺陪伴插画",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clickable(onClick = heroArtwork.showNext),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("${heroArtwork.period.label} · 换一张", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(17.dp),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        imagePath = settings.companionAvatarPath,
                        fallbackText = settings.companionName,
                        fallbackDrawable = R.drawable.avatar_qiuye,
                        contentDescription = "秋叶头像",
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.size(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                unreadMentions > 0 -> "${settings.companionName}在叫你 · $unreadMentions 条提及"
                                unreadMessages > 0 -> "${settings.companionName}这里有 $unreadMessages 条新消息"
                                else -> "${settings.companionName}在这里"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (unreadMentions > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(if (unreadMessages > 0) "点开看看，不着急回复  →" else "继续昨天的话，或只是安静待一会儿  →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "留下一点此刻")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface) {
            OutlinedTextField(
                value = quickNote,
                onValueChange = { quickNote = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                placeholder = { Text("一句话、一个念头，或者只是一个词……") },
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("会保存到随手记，重启后仍在", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    enabled = quickNote.isNotBlank(),
                    onClick = { viewModel.saveQuickNote(quickNote) { quickNote = "" } },
                    shape = RoundedCornerShape(10.dp),
                ) { Text("收好") }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "今天的内心天气", action = "点按修改")
        Spacer(Modifier.height(12.dp))
        SoftCard(
            modifier = Modifier.fillMaxWidth().clickable { showStateEditor = true },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            if (todayState == null) {
                Text("还没有记录今天的状态", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("点这里留下心情、精力、压力与社交意愿。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MoodHalo(symbol = moodSymbol(todayState.mood), modifier = Modifier.size(62.dp))
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(moodLabel(todayState.mood), style = MaterialTheme.typography.titleLarge)
                        Text("心情 ${todayState.mood.asSigned()} / 3", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill("自己记录", color = SageMist)
                }
                Spacer(Modifier.height(16.dp))
                MetricLine("精力", todayState.energy, color = Sage)
                Spacer(Modifier.height(11.dp))
                MetricLine("压力", todayState.stress, color = MaterialTheme.colorScheme.tertiary)
                Spacer(Modifier.height(11.dp))
                MetricLine("社交意愿", todayState.social, color = MaterialTheme.colorScheme.primary)
                if (todayState.note.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(todayState.note, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "最近留下的", action = "${entries.size} 条")
        Spacer(Modifier.height(12.dp))
        entries.firstOrNull()?.let { entry ->
            SoftCard(
                modifier = Modifier.fillMaxWidth().clickable { onOpenEntry(entry.id, entry.kind) },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Text(entry.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(entry.plainText, maxLines = 3, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } ?: SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface) {
            Text("第一条记录会从这里开始。")
        }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(text = "接下来", modifier = Modifier.weight(1f))
            TextButton(onClick = { editingEvent = null; showEventEditor = true }) { Text("＋ 添加") }
        }
        Spacer(Modifier.height(12.dp))
        if (upcomingEvents.isNotEmpty()) {
            SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface) {
                upcomingEvents.forEach { event ->
                    Row(
                        Modifier.fillMaxWidth().clickable { editingEvent = event; showEventEditor = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = event.isCompleted,
                            onCheckedChange = { checked -> viewModel.saveCalendarItem(event.copy(isCompleted = checked)) },
                        )
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(
                                event.title,
                                style = MaterialTheme.typography.titleMedium,
                                textDecoration = if (event.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                            )
                            Text(event.startsAt.format(DateTimeFormatter.ofPattern("M月d日 HH:mm")), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else SoftCard(modifier = Modifier.fillMaxWidth().clickable { editingEvent = null; showEventEditor = true }, containerColor = MaterialTheme.colorScheme.surface) {
            Text("添加一项接下来", style = MaterialTheme.typography.titleMedium)
            Text("可以写明天要做的事，也可以安排更远的日期。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(18.dp))
        TextButton(onClick = onWriteJournal, modifier = Modifier.align(Alignment.End)) { Text("写一篇日记 →") }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun DailyStateEditorDialog(
    initial: DailyState?,
    date: LocalDate,
    onDismiss: () -> Unit,
    onSave: (DailyState) -> Unit,
) {
    var mood by rememberSaveable { mutableFloatStateOf((initial?.mood ?: 0).toFloat()) }
    var energy by rememberSaveable { mutableFloatStateOf((initial?.energy ?: 3).toFloat()) }
    var stress by rememberSaveable { mutableFloatStateOf((initial?.stress ?: 2).toFloat()) }
    var social by rememberSaveable { mutableFloatStateOf((initial?.social ?: 2).toFloat()) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记录内心天气") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                StateSlider("心情", mood, -3f..3f) { mood = it }
                StateSlider("精力", energy, 0f..5f) { energy = it }
                StateSlider("压力", stress, 0f..5f) { stress = it }
                StateSlider("社交意愿", social, 0f..5f) { social = it }
                OutlinedTextField(note, { note = it }, label = { Text("今天的一句话") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    DailyState(
                        date = date,
                        mood = metricStepValue(mood), energy = metricStepValue(energy), stress = metricStepValue(stress),
                        social = metricStepValue(social), sleep = initial?.sleep ?: 3, source = StateSource.SELF, note = note.trim(),
                    ),
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
fun CalendarItemEditorDialog(
    initial: CalendarItem?,
    onDismiss: () -> Unit,
    onSave: (CalendarItem) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val defaultTime = LocalDateTime.now().plusDays(1).withHour(15).withMinute(0).withSecond(0).withNano(0)
    var title by rememberSaveable(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var dateText by rememberSaveable(initial?.id) { mutableStateOf((initial?.startsAt ?: defaultTime).toLocalDate().toString()) }
    var timeText by rememberSaveable(initial?.id) { mutableStateOf((initial?.startsAt ?: defaultTime).toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"))) }
    var completed by rememberSaveable(initial?.id) { mutableStateOf(initial?.isCompleted ?: false) }
    var error by rememberSaveable(initial?.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加接下来" else "修改接下来") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("事项") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(dateText, { dateText = it }, modifier = Modifier.weight(1.15f), label = { Text("日期") }, supportingText = { Text("YYYY-MM-DD") }, singleLine = true)
                    OutlinedTextField(timeText, { timeText = it }, modifier = Modifier.weight(0.85f), label = { Text("时间") }, supportingText = { Text("HH:mm") }, singleLine = true)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("已完成", modifier = Modifier.weight(1f))
                    Switch(completed, onCheckedChange = { completed = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = runCatching { LocalDate.parse(dateText.trim()).atTime(LocalTime.parse(timeText.trim())) }.getOrNull()
                when {
                    title.isBlank() -> error = "事项不能为空"
                    parsed == null -> error = "日期或时间格式不正确"
                    else -> onSave(
                        CalendarItem(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            title = title.trim(),
                            startsAt = parsed,
                            accent = initial?.accent ?: 0xFF747BA8,
                            durationMinutes = initial?.durationMinutes ?: 60,
                            isCompleted = completed,
                        ),
                    )
                }
            }) { Text("保存") }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initial != null && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("删除日程", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun StateSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text("$label  ${metricStepValue(value)}", style = MaterialTheme.typography.labelLarge)
    Slider(
        value = value,
        onValueChange = { onChange(metricStepValue(it).toFloat()) },
        valueRange = range,
        steps = metricStepValue(range.endInclusive - range.start) - 1,
    )
}

internal fun metricStepValue(value: Float): Int = value.roundToInt()

private fun Int.asSigned(): String = if (this > 0) "+$this" else toString()
private fun moodSymbol(value: Int): String = when {
    value <= -2 -> "☂"
    value <= 0 -> "◌"
    else -> "☀"
}
private fun moodLabel(value: Int): String = when {
    value <= -2 -> "有些低沉"
    value <= 0 -> "薄雾停留"
    value <= 2 -> "薄雾转晴"
    else -> "明亮舒展"
}
