package com.jingjing.xinyu.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.ui.components.SectionLabel
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.MoonMist
import com.jingjing.xinyu.ui.theme.Paper
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.SageMist

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var careFrequency by rememberSaveable { mutableFloatStateOf(2f) }
    var quietHours by rememberSaveable { mutableStateOf(true) }
    var journalGeneration by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text("设置", style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(20.dp))

        SectionLabel(text = "陪伴的距离")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = PaperWhite) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("每天主动关心", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "由你决定靠近一点，还是留出更多安静。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(text = "${careFrequency.toInt()} 次", color = MoonMist)
            }
            Spacer(Modifier.height(12.dp))
            Slider(
                value = careFrequency,
                onValueChange = { careFrequency = it },
                valueRange = 0f..3f,
                steps = 2,
            )
            Text(
                when (careFrequency.toInt()) {
                    0 -> "只有打开 App 时才说话"
                    1 -> "每天一次，通常在傍晚"
                    2 -> "每天一至两次，保持克制"
                    else -> "每天最多三次，更像亲密伙伴"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingSwitch(
                title = "安静时段",
                subtitle = "01:00—11:00 不主动发消息",
                checked = quietHours,
                onCheckedChange = { quietHours = it },
            )
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel(text = "一天如何结束")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = PaperWhite) {
            SettingSwitch(
                title = "每日生成日记草稿",
                subtitle = "在次日 05:00 后整理前一个逻辑日",
                checked = journalGeneration,
                onCheckedChange = { journalGeneration = it },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "个人日界线", value = "05:00")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "生成失败时", value = "联网后补写")
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel(text = "AI 与记忆")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = PaperWhite) {
            SettingRow(title = "AI 提供商", value = "尚未连接")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "API Key", value = "在本机填写")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "长期记忆", value = "128 个片段")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "AI 操作历史", value = "可查看与撤销")
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel(text = "外观与文字")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = PaperWhite) {
            SettingRow(title = "纸张主题", value = "暮色信笺")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "正文字体", value = "系统宋体")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "字号与行距", value = "舒展")
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel(text = "数据")
        Spacer(Modifier.height(12.dp))
        SoftCard(modifier = Modifier.fillMaxWidth(), containerColor = PaperWhite) {
            SettingRow(title = "导出全部记录", value = "Markdown + JSON")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "附件完整性", value = "正常")
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            SettingRow(title = "本地备份", value = "尚未设置")
        }

        Spacer(Modifier.height(28.dp))
        Text(
            "雾笺 · Wujian 0.3.0",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingRow(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { }
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            "$value  ›",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
