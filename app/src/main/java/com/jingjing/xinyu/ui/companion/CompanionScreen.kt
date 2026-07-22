package com.jingjing.xinyu.ui.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.DemoContent
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.components.rememberRandomArtwork
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.Moon
import com.jingjing.xinyu.ui.theme.MoonMist
import com.jingjing.xinyu.ui.theme.Paper
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.Sage
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.format.DateTimeFormatter

private data class Bubble(val fromUser: Boolean, val text: String)

@Composable
fun CompanionScreen() {
    var input by rememberSaveable { mutableStateOf("") }
    val headerArtwork = rememberRandomArtwork("companion-header")
    val messages = remember {
        mutableStateListOf(
            Bubble(false, "晚上好，井井。今天的你似乎比昨天轻松一点。是发生了什么，还是只是终于允许自己喘口气了？"),
            Bubble(true, "可能是下午那张图终于做出来了，虽然还是有点粗糙。"),
            Bubble(false, "我记得你前天还担心分组方式不够清楚。能把它做到现在这样，已经跨过了最难的那一段。要不要把这件事收进今天的日记？"),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(154.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(24.dp)),
        ) {
            Image(
                painter = painterResource(headerArtwork),
                contentDescription = "雾笺随机陪伴插画",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(PaperWhite.copy(alpha = 0.96f), PaperWhite.copy(alpha = 0.76f), PaperWhite.copy(alpha = 0.08f)),
                        ),
                    ),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(LavenderMist, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("☾", style = MaterialTheme.typography.titleLarge, color = InkBlue)
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("秋叶", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.size(8.dp))
                        Box(
                            Modifier
                                .size(7.dp)
                                .background(InkBlue, CircleShape),
                        )
                    }
                    Text(
                        "在 128 个片段里，慢慢认识你",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(text = "克制陪伴", color = PaperWhite.copy(alpha = 0.9f))
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                MemoryReferenceCard()
            }
            itemsIndexed(messages) { _, message ->
                ChatBubble(message)
            }
            item {
                ToolActionCard()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistChip(onClick = { input = "帮我收束今天" }, label = { Text("收束今天") }, shape = RoundedCornerShape(9.dp))
            AssistChip(onClick = { input = "你想起了什么？" }, label = { Text("想起什么") }, shape = RoundedCornerShape(9.dp))
            AssistChip(onClick = { input = "帮我安排明天" }, label = { Text("安排明天") }, shape = RoundedCornerShape(9.dp))
        }

        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            placeholder = { Text("和秋叶说点什么……") },
            trailingIcon = {
                IconButton(
                    onClick = {
                        val message = input.trim()
                        if (message.isNotEmpty()) {
                            messages += Bubble(true, message)
                            messages += Bubble(
                                false,
                                "我听见了。这个原型还没有连接真实 API，但未来我会结合你的全部记录回应，并通过受控工具替你修改本地内容。",
                            )
                            input = ""
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送")
                }
            },
            shape = RoundedCornerShape(16.dp, 16.dp, 6.dp, 16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PaperWhite,
                unfocusedContainerColor = PaperWhite,
                focusedBorderColor = Moon,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
            ),
        )
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MemoryReferenceCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PaperWhite,
        shape = RoundedCornerShape(20.dp, 6.dp, 20.dp, 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "此刻想起的一段记忆",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "“${DemoContent.memory.excerpt}”",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                DemoContent.memory.date.format(DateTimeFormatter.ofPattern("yyyy年M月d日")),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChatBubble(message: Bubble) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.86f),
            color = if (message.fromUser) InkBlue else PaperWhite,
            contentColor = if (message.fromUser) PaperWhite else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 24.dp,
                topEnd = 24.dp,
                bottomStart = if (message.fromUser) 24.dp else 7.dp,
                bottomEnd = if (message.fromUser) 7.dp else 24.dp,
            ),
        ) {
            Text(
                message.text,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun ToolActionCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PaperWhite,
        shape = RoundedCornerShape(20.dp, 6.dp, 20.dp, 20.dp),
        border = BorderStroke(1.dp, Sage.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✓", color = Sage, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                Text("本地操作 · 已执行", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(9.dp))
            Text("已把“整理声学分析图”加入明天下午 15:00。", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(9.dp))
            Text("撤销", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
