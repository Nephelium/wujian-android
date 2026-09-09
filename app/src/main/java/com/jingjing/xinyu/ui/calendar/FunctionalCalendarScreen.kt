package com.jingjing.xinyu.ui.calendar

import androidx.compose.foundation.Canvas
import com.jingjing.xinyu.ui.components.MoodPebble
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.CalendarItem
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.time.logicalDate
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.MetricLine
import com.jingjing.xinyu.ui.components.PageHeader
import com.jingjing.xinyu.ui.components.SectionLabel
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.Moon
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.RoseDust
import com.jingjing.xinyu.ui.theme.Sage
import com.jingjing.xinyu.ui.theme.SageMist
import com.jingjing.xinyu.ui.theme.SkyMist
import com.jingjing.xinyu.ui.home.CalendarItemEditorDialog
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun FunctionalCalendarScreen(viewModel: AppViewModel) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val states by viewModel.dailyStates.collectAsStateWithLifecycle()
    val events by viewModel.calendarItems.collectAsStateWithLifecycle()
    var selectedDate by rememberSaveable { mutableStateOf(logicalDate(LocalDateTime.now())) }
    var visibleMonth by rememberSaveable { mutableStateOf(YearMonth.from(selectedDate)) }
    var showEventEditor by rememberSaveable { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarItem?>(null) }
    var pendingDeleteEvent by remember { mutableStateOf<CalendarItem?>(null) }
    val stateMap = states.associateBy { it.date }
    val selectedState = stateMap[selectedDate]
    val selectedEntries = entries.filter { it.logicalDate == selectedDate }
    val selectedEvents = events.filter { it.startsAt.toLocalDate() == selectedDate }
    val journalDates = entries.asSequence().filter { it.kind == EntryKind.JOURNAL }.map { it.logicalDate }.toSet()
    val eventDates = events.asSequence().map { it.startsAt.toLocalDate() }.toSet()

    if (showEventEditor) {
        CalendarItemEditorDialog(
            initial = editingEvent,
            onDismiss = { showEventEditor = false; editingEvent = null },
            onSave = { item ->
                viewModel.saveCalendarItem(item) {
                    selectedDate = item.startsAt.toLocalDate()
                    visibleMonth = YearMonth.from(selectedDate)
                    showEventEditor = false
                    editingEvent = null
                }
            },
            onDelete = editingEvent?.let { event ->
                {
                    showEventEditor = false
                    editingEvent = null
                    pendingDeleteEvent = event
                }
            },
        )
    }
    pendingDeleteEvent?.let { event ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEvent = null },
            title = { Text("删除这条日程？") },
            text = { Text("“${event.title}”会从日历和桌面小组件中移除，此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCalendarItem(event.id) { pendingDeleteEvent = null }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteEvent = null }) { Text("保留") } },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Transparent).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        PageHeader(
            title = "日历",
            subtitle = "每一天，都有自己的天气",
            trailing = {
                IconButton(onClick = { editingEvent = null; showEventEditor = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "新建日程")
                }
            },
        )
        Spacer(Modifier.height(18.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
                Text(visibleMonth.format(DateTimeFormatter.ofPattern("yyyy年 M月")), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) { Text("›", style = MaterialTheme.typography.headlineMedium) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${states.count { YearMonth.from(it.date) == visibleMonth }} 天留下了心情", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { selectedDate = logicalDate(LocalDateTime.now()); visibleMonth = YearMonth.from(selectedDate) }) { Text("回到今天") }
            }
            WeekHeader()
            Spacer(Modifier.height(8.dp))
            MonthGrid(
                month = visibleMonth,
                selectedDate = selectedDate,
                states = stateMap,
                journalDates = journalDates,
                eventDates = eventDates,
                onSelect = { selectedDate = it },
            )
            Spacer(Modifier.height(12.dp))
            HeatLegend()
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(
            text = selectedDate.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.SIMPLIFIED_CHINESE)),
            action = if (selectedState == null) "未记录状态" else "已记录状态",
        )
        Spacer(Modifier.height(12.dp))
        selectedState?.let { StateCard(it) } ?: SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("这一天没有状态记录。", style = MaterialTheme.typography.titleMedium)
            Text("空白不会被虚构的数据填满。", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(text = "当天的片段", action = "${selectedEntries.size + selectedEvents.size} 条")
        Spacer(Modifier.height(12.dp))
        if (selectedEntries.isEmpty() && selectedEvents.isEmpty()) {
            SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) { Text("这一天暂时没有日记、备忘录或日程。") }
        }
        selectedEntries.forEach { entry ->
            SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
                StatusPill(
                    if (entry.kind == EntryKind.JOURNAL) "日记" else "记录",
                    color = if (entry.isAiDraft) LavenderMist else SageMist,
                )
                Spacer(Modifier.height(9.dp))
                Text(entry.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(5.dp))
                Text(entry.plainText, maxLines = 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
        }
        selectedEvents.forEach { event ->
            SoftCard(Modifier.fillMaxWidth().clickable { editingEvent = event; showEventEditor = true }, MaterialTheme.colorScheme.surface) {
                StatusPill(event.startsAt.format(DateTimeFormatter.ofPattern("HH:mm · 日程")), color = SkyMist)
                Spacer(Modifier.height(9.dp))
                Text(event.title, style = MaterialTheme.typography.titleMedium)
                Text(if (event.isCompleted) "已完成" else "尚未完成", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(26.dp))
    }
}

@Composable
private fun WeekHeader() {
    Row(Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach { day ->
            Text(day, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    states: Map<LocalDate, DailyState>,
    journalDates: Set<LocalDate>,
    eventDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
) {
    val leading = month.atDay(1).dayOfWeek.value - 1
    val dates = buildList<LocalDate?> {
        repeat(leading) { add(null) }
        repeat(month.lengthOfMonth()) { add(month.atDay(it + 1)) }
        while (size % 7 != 0) add(null)
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        dates.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                week.forEach { date ->
                    if (date == null) Spacer(Modifier.weight(1f).height(62.dp))
                    else DayCell(
                        date = date,
                        state = states[date],
                        selected = date == selectedDate,
                        hasJournal = date in journalDates,
                        hasEvent = date in eventDates,
                        onClick = { onSelect(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    state: DailyState?,
    selected: Boolean,
    hasJournal: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = date == logicalDate(LocalDateTime.now())
    val colors = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        modifier = modifier.height(62.dp).semantics(mergeDescendants = true) {
            contentDescription = "${date.monthValue}月${date.dayOfMonth}日，" +
                (state?.mood?.label() ?: "没有状态记录") +
                (if (hasJournal) "，有日记" else "") + (if (hasEvent) "，有日程" else "")
        }.clickable(onClick = onClick),
        color = if (selected) colors.primaryContainer.copy(alpha = .8f) else Color.Transparent,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.fillMaxSize().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween) {
            Text(date.dayOfMonth.toString(), color = if (selected || today) colors.primary else colors.onSurface,
                style = MaterialTheme.typography.labelLarge, fontWeight = if (selected || today) FontWeight.Bold else FontWeight.Normal)
            if (state != null) MoodPebble(state.mood, Modifier.size(28.dp))
            else Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(3.dp).background(colors.outlineVariant, androidx.compose.foundation.shape.CircleShape))
            }
            Row(Modifier.height(5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (hasJournal) Box(Modifier.size(4.dp).background(Sage, androidx.compose.foundation.shape.CircleShape))
                if (hasEvent) Box(Modifier.size(4.dp).background(colors.primary, androidx.compose.foundation.shape.CircleShape))
                if (today && !hasJournal && !hasEvent) Box(Modifier.size(4.dp).background(colors.primary, androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

@Composable
private fun StateCard(state: DailyState) {
    com.jingjing.xinyu.ui.components.InnerWeatherCard(state, Modifier.fillMaxWidth())
}

@Composable
private fun HeatLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(-3 to "低落", 0 to "平静", 3 to "明亮").forEach { (mood, name) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MoodPebble(mood, Modifier.size(18.dp))
                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("小圆点标记日记与日程 · 轻点日期看完整状态", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

private fun Int.label(): String = when (coerceIn(-3, 3)) {
    -3 -> "想被轻轻接住"
    -2 -> "有些低落"
    -1 -> "薄雾停留"
    0 -> "平静如常"
    1 -> "一点晴意"
    2 -> "心里放晴"
    else -> "明亮舒展"
}
