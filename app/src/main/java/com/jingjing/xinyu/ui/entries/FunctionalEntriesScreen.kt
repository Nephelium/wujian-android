package com.jingjing.xinyu.ui.entries

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.domain.model.Entry
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.availableEntryMonths
import com.jingjing.xinyu.domain.model.filterEntries
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.PageHeader
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.MoonMist
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.format.DateTimeFormatter
import java.time.YearMonth

@Composable
fun FunctionalEntriesScreen(
    viewModel: AppViewModel,
    onOpenEditor: (String?, EntryKind?) -> Unit,
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf<EntryKind?>(null) }
    var monthKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var compactView by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Entry?>(null) }
    val availableMonths = availableEntryMonths(entries)
    val filtered = filterEntries(entries, query, kind, monthKey?.let(YearMonth::parse))

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("删除这条记录？") },
            text = { Text("《${candidate.title}》将从本机记录中删除。备份文件不会受到影响。") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteEntry(candidate.id) { deleteCandidate = null } }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("取消") } },
        )
    }
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("新建什么？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    CreateKindRow("日记", "完整记录一天或一段经历", LavenderMist) { showCreateDialog = false; onOpenEditor(null, EntryKind.JOURNAL) }
                    CreateKindRow("备忘", "保存需要记住或稍后处理的内容", SageMist) { showCreateDialog = false; onOpenEditor(null, EntryKind.NOTE) }
                    CreateKindRow("灵感", "收下突然出现的想法与线索", MoonMist) { showCreateDialog = false; onOpenEditor(null, EntryKind.IDEA) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("取消") } },
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            PageHeader(title = "记录", subtitle = "每一条都会留在本机，也会出现在它所属的那一天")
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索标题或正文") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterPill("全部", kind == null) { kind = null }
                FilterPill("日记", kind == EntryKind.JOURNAL) { kind = EntryKind.JOURNAL }
                FilterPill("备忘", kind == EntryKind.NOTE) { kind = EntryKind.NOTE }
                FilterPill("灵感", kind == EntryKind.IDEA) { kind = EntryKind.IDEA }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FilterPill("全部年月", monthKey == null) { monthKey = null }
                availableMonths.forEach { month ->
                    FilterPill(month.format(DateTimeFormatter.ofPattern("yyyy年M月")), monthKey == month.toString()) { monthKey = month.toString() }
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilterPill("卡片", !compactView) { compactView = false }
                Spacer(Modifier.size(7.dp))
                FilterPill("超小缩略图", compactView) { compactView = true }
            }
        }

        if (compactView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (filtered.isEmpty()) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("没有找到记录。可以从右下角写一篇新的。", modifier = Modifier.padding(20.dp))
                        }
                    }
                }
                gridItems(filtered, key = { it.id }) { entry ->
                    CompactEntryCard(entry = entry, onClick = { onOpenEditor(entry.id, entry.kind) })
                }
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(86.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("没有找到记录。可以从右下角写一篇新的。", modifier = Modifier.padding(20.dp))
                        }
                    }
                }
                items(filtered, key = { it.id }) { entry ->
                    EntryCard(entry = entry, onClick = { onOpenEditor(entry.id, entry.kind) }, onDelete = { deleteCandidate = entry })
                }
                item { Spacer(Modifier.height(86.dp)) }
            }
        }
    }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.BottomEnd) {
        FloatingActionButton(onClick = { showCreateDialog = true }, containerColor = MaterialTheme.colorScheme.primary) {
            Icon(Icons.Filled.Add, contentDescription = "新建记录")
        }
    }
}

@Composable
private fun CompactEntryCard(entry: Entry, onClick: () -> Unit) {
    val tint = when (entry.kind) {
        EntryKind.JOURNAL -> LavenderMist
        EntryKind.NOTE -> SageMist
        EntryKind.IDEA -> MoonMist
        EntryKind.WISH -> RoseMist
    }
    Surface(
        modifier = Modifier.fillMaxWidth().height(122.dp).clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(horizontal = 11.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                entry.logicalDate.format(DateTimeFormatter.ofPattern("M月d日")),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(color = tint, shape = RoundedCornerShape(8.dp)) {
                Text(
                    entry.kind.displayName(),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = com.jingjing.xinyu.ui.theme.Ink,
                )
            }
            Text(
                entry.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(14.dp),
    ) { Text(text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium) }
}

@Composable
private fun EntryCard(entry: Entry, onClick: () -> Unit, onDelete: () -> Unit) {
    val tint = when (entry.kind) {
        EntryKind.JOURNAL -> LavenderMist
        EntryKind.NOTE -> SageMist
        EntryKind.IDEA -> MoonMist
        EntryKind.WISH -> RoseMist
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                StatusPill(entry.kind.displayName(), color = tint)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(entry.logicalDate.format(DateTimeFormatter.ofPattern("yyyy.MM.dd")), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(entry.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(7.dp))
            Text(entry.plainText.ifBlank { "这条记录还没有正文" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (entry.attachmentPaths.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Text("含 ${entry.attachmentPaths.size} 张图片", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CreateKindRow(title: String, subtitle: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), color = tint, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = com.jingjing.xinyu.ui.theme.Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = com.jingjing.xinyu.ui.theme.InkSoft)
        }
    }
}

private fun EntryKind.displayName(): String = when (this) {
    EntryKind.JOURNAL -> "日记"
    EntryKind.NOTE -> "备忘"
    EntryKind.IDEA -> "灵感"
    EntryKind.WISH -> "愿望"
}
