package com.jingjing.xinyu.ui.entries

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.R
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.components.rememberRandomArtwork
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.InkSoft
import com.jingjing.xinyu.ui.theme.Moon
import com.jingjing.xinyu.ui.theme.Paper
import com.jingjing.xinyu.ui.theme.PaperWarm
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun JournalEditorScreen(onBack: () -> Unit) {
    val editorArtwork = rememberRandomArtwork("journal-editor-cover")
    var title by rememberSaveable { mutableStateOf("雨停以后，空气里有一点甜") }
    var body by rememberSaveable {
        mutableStateOf(
            "晚上从图书馆出来时，地面还映着树影。\n\n" +
                "论文没有按计划写完，但我似乎没有以前那么责怪自己了。风吹过的时候，我忽然觉得，慢一点也没有关系。",
        )
    }
    var selectedStyle by rememberSaveable { mutableStateOf("正文") }
    var saved by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LavenderMist)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("写日记", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    if (saved) "已自动保存" else "正在保存……",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSoft,
                )
            }
            TextButton(
                onClick = {
                    saved = true
                    onBack()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = InkBlue),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(5.dp))
                Text("完成")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Paper)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("正文", "标题", "引用").forEach { style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { selectedStyle = style },
                    label = { Text(style) },
                    shape = RoundedCornerShape(8.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = InkBlue,
                        selectedLabelColor = PaperWhite,
                        containerColor = PaperWhite,
                    ),
                )
            }
            EditorTool("B", FontWeight.Bold)
            EditorTool("I", FontWeight.Medium, italic = true)
            IconButton(
                onClick = { },
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "插入图片", modifier = Modifier.size(19.dp))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(26.dp, 7.dp, 26.dp, 26.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                tonalElevation = 1.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy年 M月d日")),
                            color = SageMist,
                        )
                        Spacer(Modifier.size(8.dp))
                        StatusPill(text = "薄雾转晴", color = RoseMist)
                    }
                    Spacer(Modifier.height(20.dp))
                    TextField(
                        value = title,
                        onValueChange = {
                            title = it
                            saved = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Serif),
                        placeholder = { Text("给今天起一个名字") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    Image(
                        painter = painterResource(editorArtwork),
                        contentDescription = "雾笺随机日记封面插画",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(20.dp, 5.dp, 20.dp, 20.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(18.dp))
                    TextField(
                        value = body,
                        onValueChange = {
                            body = it
                            saved = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = if (selectedStyle == "正文") FontFamily.Serif else FontFamily.Default,
                            fontStyle = if (selectedStyle == "引用") FontStyle.Italic else FontStyle.Normal,
                        ),
                        placeholder = { Text("可以只写下一句话……") },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "AI 草稿会保留来源，并且永远不会覆盖你亲手写下的内容。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun EditorTool(
    label: String,
    weight: FontWeight,
    italic: Boolean = false,
) {
    IconButton(
        onClick = { },
        modifier = Modifier
            .size(40.dp)
                    .background(PaperWhite, RoundedCornerShape(8.dp)),
    ) {
        Text(
            text = label,
            fontWeight = weight,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        )
    }
}
