package com.jingjing.xinyu.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.data.DemoContent
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.ui.components.MetricLine
import com.jingjing.xinyu.ui.components.PageHeader
import com.jingjing.xinyu.ui.components.SectionLabel
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.Moon
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseDust
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.Sage
import com.jingjing.xinyu.ui.theme.SageMist
import com.jingjing.xinyu.ui.theme.SkyMist
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen() {
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val selectedState = DemoContent.stateFor(selectedDate)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        PageHeader(
            title = "日历",
            subtitle = "不是完成了多少，而是怎样度过了这些日子。",
        )
        Spacer(Modifier.height(22.dp))

        SoftCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = PaperWhite,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                    Text("‹", style = MaterialTheme.typography.headlineMedium)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        visibleMonth.format(DateTimeFormatter.ofPattern("yyyy年 M月")),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "21 天有记录  ·  05:00 换日",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                    Text("›", style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(Modifier.height(16.dp))
            WeekHeader()
            Spacer(Modifier.height(8.dp))
            MonthGrid(
                month = visibleMonth,
                selectedDate = selectedDate,
                onSelect = { selectedDate = it },
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(RoseDust, "低落")
                Spacer(Modifier.size(14.dp))
                LegendDot(LavenderMist, "平静")
                Spacer(Modifier.size(14.dp))
                LegendDot(Sage, "舒展")
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel(
            text = selectedDate.format(DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.SIMPLIFIED_CHINESE)),
            action = if (selectedState?.source?.name == "AI_INFERRED") "AI 推断" else "混合记录",
        )
        Spacer(Modifier.height(12.dp))

        if (selectedState != null) {
            StateDetailCard(selectedState)
        } else {
            SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = PaperWhite) {
                Text("这一天还没有留下状态。", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "空白也可以是生活的一部分。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel(text = "当天的片段", action = "2 条")
        Spacer(Modifier.height(12.dp))
        SoftCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = PaperWhite,
        ) {
            StatusPill(text = "AI 日记草稿", color = LavenderMist)
            Spacer(Modifier.height(12.dp))
            Text("雨停以后，空气里有一点甜", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(7.dp))
            Text(
                "今天没有完成所有计划，但你对自己的语气比以前温柔了一点。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        SoftCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = PaperWhite,
        ) {
            StatusPill(text = "15:00 · 日程", color = SkyMist)
            Spacer(Modifier.height(12.dp))
            Text("整理声学分析图", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(5.dp))
            Text(
                "已完成 · 比预计多花了四十分钟",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun WeekHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach { day ->
            Text(
                text = day,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDate: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val leadingEmpty = month.atDay(1).dayOfWeek.value - 1
    val dates = buildList<LocalDate?> {
        repeat(leadingEmpty) { add(null) }
        for (day in 1..month.lengthOfMonth()) add(month.atDay(day))
        while (size % 7 != 0) add(null)
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        dates.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f)) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                state = DemoContent.stateFor(date),
                                selected = date == selectedDate,
                                onClick = { onSelect(date) },
                            )
                        } else {
                            Spacer(Modifier.aspectRatio(1f))
                        }
                    }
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
    onClick: () -> Unit,
) {
    val stateColor = when {
        state == null -> MaterialTheme.colorScheme.background
        state.mood <= -2 -> RoseMist.copy(alpha = 0.8f)
        state.mood <= 0 -> LavenderMist.copy(alpha = 0.78f)
        state.mood <= 2 -> SageMist.copy(alpha = 0.86f)
        else -> Sage.copy(alpha = 0.28f)
    }
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .background(if (selected) InkBlue else stateColor)
            .then(
                if (selected) Modifier.border(1.dp, Moon, shape)
                else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected || date == LocalDate.now()) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) PaperWhite else MaterialTheme.colorScheme.onSurface,
        )
        if (state != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(width = 12.dp, height = 2.dp)
                    .background(if (selected) Moon else Sage, CircleShape),
            )
        }
    }
}

@Composable
private fun StateDetailCard(state: DailyState) {
    SoftCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = PaperWhite,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("薄雾转晴", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "心情 ${if (state.mood >= 0) "+" else ""}${state.mood} / 3",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("◌", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(18.dp))
        MetricLine("精力", state.energy, color = Sage)
        Spacer(Modifier.height(13.dp))
        MetricLine("压力", state.stress, color = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.height(13.dp))
        MetricLine("社交意愿", state.social, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(13.dp))
        MetricLine("睡眠", state.sleep, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Spacer(Modifier.size(5.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
