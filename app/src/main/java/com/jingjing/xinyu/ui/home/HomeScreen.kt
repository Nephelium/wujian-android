package com.jingjing.xinyu.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.DemoContent
import com.jingjing.xinyu.ui.components.MetricLine
import com.jingjing.xinyu.ui.components.MoodHalo
import com.jingjing.xinyu.ui.components.PageHeader
import com.jingjing.xinyu.ui.components.SectionLabel
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.components.rememberRandomArtwork
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.Moon
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.Sage
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.LocalTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenCompanion: () -> Unit,
    onWriteJournal: () -> Unit,
) {
    var quickNote by rememberSaveable { mutableStateOf("") }
    var noteSaved by rememberSaveable { mutableStateOf(false) }
    val heroArtwork = rememberRandomArtwork("home-hero")
    val memoryArtwork = rememberRandomArtwork("home-memory")
    val greeting = when (LocalTime.now().hour) {
        in 5..10 -> "早上好"
        in 11..17 -> "下午好"
        else -> "晚上好"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        PageHeader(
            title = "$greeting，井井",
            subtitle = LocalDate.now().format(
                DateTimeFormatter.ofPattern("M月d日 · EEEE", Locale.SIMPLIFIED_CHINESE),
            ) + "  ·  今天也可以慢一点",
            trailing = {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(44.dp)
                        .background(LavenderMist, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "设置",
                        tint = InkBlue,
                    )
                }
            },
        )
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = onOpenCompanion),
        ) {
            Image(
                painter = painterResource(heroArtwork),
                contentDescription = "雾笺随机水彩插画",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                color = PaperWhite.copy(alpha = 0.92f),
                shape = RoundedCornerShape(17.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MoodHalo(symbol = "☾", modifier = Modifier.size(40.dp))
                    Spacer(Modifier.size(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "秋叶在这里",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "想继续昨天的话，或只是安静待一会儿  →",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "留下一点此刻")
        Spacer(Modifier.height(12.dp))
        SoftCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = PaperWhite,
        ) {
            OutlinedTextField(
                value = quickNote,
                onValueChange = {
                    quickNote = it
                    noteSaved = false
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("一句话、一个念头，或者只是一个词……") },
                minLines = 2,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedBorderColor = InkBlue,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                ),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (noteSaved) "已经悄悄收好了" else "会先放进随手记",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (noteSaved) Sage else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        if (quickNote.isNotBlank()) {
                            noteSaved = true
                            quickNote = ""
                        }
                    },
                    enabled = quickNote.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = ButtonDefaults.ContentPadding,
                ) {
                    Text("收好")
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "今天的内心天气", action = "AI 推断 · 可修改")
        Spacer(Modifier.height(12.dp))
        SoftCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = PaperWhite,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.tertiaryContainer,
                                    MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            ),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("薄雾\n转晴", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("情绪温和，精力正在回来", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "这只是今天的纵向记录，不是对你的评价。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            MetricLine(label = "精力", value = DemoContent.todayState.energy, color = Sage)
            Spacer(Modifier.height(13.dp))
            MetricLine(label = "压力", value = DemoContent.todayState.stress, color = MaterialTheme.colorScheme.tertiary)
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "接下来", action = "明天")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = DemoContent.nextEvent.startsAt.format(DateTimeFormatter.ofPattern("HH:mm")),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("周日", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.size(18.dp))
                Box(
                    Modifier
                        .size(width = 2.dp, height = 46.dp)
                        .background(Sage, CircleShape),
                )
                Spacer(Modifier.size(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(DemoContent.nextEvent.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("AI 从研究备忘中整理", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        SectionLabel(text = "旧日回声", action = "一年前的今天")
        Spacer(Modifier.height(12.dp))
        SoftCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onWriteJournal),
            containerColor = PaperWhite,
        ) {
            Image(
                painter = painterResource(memoryArtwork),
                contentDescription = "随机的旧日回声插画",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(18.dp, 5.dp, 18.dp, 18.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "“${DemoContent.memory.excerpt}”",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Normal,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "有些话会在合适的时候，再一次找到你。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}
