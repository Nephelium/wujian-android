package com.jingjing.xinyu.ui.calendar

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
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        PageHeader(
            title = "日历",
            subtitle = "状态、日记和日程都按真实日期回到自己的位置",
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
            Spacer(Modifier.height(12.dp))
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
                    if (date == null) Spacer(Modifier.weight(1f).aspectRatio(1f))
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
    androidx.compose.material3.Surface(
        modifier = modifier.aspectRatio(1f).clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.34f)),
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
            if (hasJournal) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "有日记",
                    tint = Sage,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(9.dp),
                )
            }
            if (hasEvent) {
                Icon(
                    Icons.Filled.DateRange,
                    contentDescription = "有日程",
                    tint = InkBlue,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(9.dp),
                )
            }
            Text(
                date.dayOfMonth.toString(),
                modifier = Modifier.align(Alignment.TopCenter).offset(y = (-2).dp),
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected || date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
            )
            if (state != null) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(2.dp)),
                ) {
                    HeatStrip((state.mood.coerceIn(-3, 3) + 3) / 6f, Moon)
                    HeatStrip(state.energy.coerceIn(0, 5) / 5f, Sage)
                    HeatStrip(state.stress.coerceIn(0, 5) / 5f, RoseDust)
                    HeatStrip(state.social.coerceIn(0, 5) / 5f, InkBlue)
                }
            }
        }
    }
}

@Composable
private fun StateCard(state: DailyState) {
    SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
        Text(state.mood.label(), style = MaterialTheme.typography.titleLarge)
        Text("心情 ${if (state.mood > 0) "+" else ""}${state.mood} / 3", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(15.dp))
        MetricLine("精力", state.energy, color = Sage)
        Spacer(Modifier.height(10.dp))
        MetricLine("压力", state.stress, color = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(10.dp))
        MetricLine("社交意愿", state.social, color = MaterialTheme.colorScheme.primary)
        if (state.note.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(state.note, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun HeatStrip(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val boundedFraction = fraction.coerceIn(0f, 1f)
    Box(
        modifier.height(3.dp).fillMaxWidth()
            .background(MaterialTheme.colorScheme.outline.copy(alpha = .16f)),
    ) {
        if (boundedFraction > 0f) {
            Box(
                Modifier.fillMaxWidth(boundedFraction).height(3.dp)
                    .background(color.copy(alpha = .58f + boundedFraction * .42f)),
            )
        }
    }
}

@Composable
private fun HeatLegend() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("心情" to Moon, "精力" to Sage, "压力" to RoseDust, "社交" to InkBlue).forEach { (label, color) ->
            Row(Modifier.padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 14.dp, height = 5.dp).background(color, RoundedCornerShape(3.dp)))
                Spacer(Modifier.size(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun Int.label(): String = when {
    this <= -2 -> "有些低沉"
    this <= 0 -> "薄雾停留"
    this <= 2 -> "薄雾转晴"
    else -> "明亮舒展"
}
