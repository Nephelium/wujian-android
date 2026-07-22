package com.jingjing.xinyu.ui.entries

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.data.DemoContent
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.ui.components.PageHeader
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.Moon
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.format.DateTimeFormatter

@Composable
fun EntriesScreen(onOpenEditor: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("全部") }
    val filters = listOf("全部", "日记", "随手记", "灵感")
    val visibleEntries = DemoContent.entries.filter { entry ->
        val matchesQuery = query.isBlank() || entry.title.contains(query, ignoreCase = true) ||
            entry.plainText.contains(query, ignoreCase = true)
        val matchesFilter = when (selectedFilter) {
            "日记" -> entry.kind == EntryKind.JOURNAL
            "随手记" -> entry.kind == EntryKind.NOTE
            "灵感" -> entry.kind == EntryKind.IDEA
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenEditor,
                shape = RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp),
                containerColor = InkBlue,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新建记录", tint = Moon)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(Modifier.height(18.dp))
                PageHeader(
                    title = "记录",
                    subtitle = "把散落的念头，慢慢放回这里。",
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "${DemoContent.entries.size} 枚生活切片  ·  3 种记录方式",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索写过的句子、人物或心情") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PaperWhite,
                        unfocusedContainerColor = PaperWhite,
                        focusedBorderColor = Moon,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    ),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filters.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter) },
                            shape = RoundedCornerShape(9.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = InkBlue,
                                selectedLabelColor = PaperWhite,
                                containerColor = MaterialTheme.colorScheme.background,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedFilter == filter,
                                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.62f),
                                selectedBorderColor = InkBlue,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            items(visibleEntries, key = { it.id }) { entry ->
                EntryCard(entry = entry, onClick = onOpenEditor)
            }

            if (visibleEntries.isEmpty()) {
                item {
                    Text(
                        text = "没有找到相似的记录。也许换一种说法试试？",
                        modifier = Modifier.padding(vertical = 48.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
    }
}

@Composable
private fun EntryCard(entry: Entry, onClick: () -> Unit) {
    val (label, color) = when (entry.kind) {
        EntryKind.JOURNAL -> "日记" to RoseMist
        EntryKind.NOTE -> "随手记" to SageMist
        EntryKind.IDEA -> "灵感" to LavenderMist
        EntryKind.WISH -> "愿望" to LavenderMist
    }
    SoftCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        containerColor = PaperWhite,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(text = label, color = color)
            Text(
                text = entry.logicalDate.format(DateTimeFormatter.ofPattern("M月d日")),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = entry.plainText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (entry.tags.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = entry.tags.joinToString("   ") { "#$it" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
