package com.jingjing.xinyu.ui.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.model.AgentMemory
import com.jingjing.xinyu.domain.model.AgentMemoryCategory
import com.jingjing.xinyu.domain.model.AgentMemorySource
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.ProfileAvatar
import java.time.format.DateTimeFormatter

@Composable
fun AgentMemoryScreen(
    viewModel: AppViewModel,
    initialAgentId: String?,
    onBack: () -> Unit,
) {
    val agents by viewModel.agents.collectAsStateWithLifecycle()
    var selectedAgentId by rememberSaveable(initialAgentId) { mutableStateOf(initialAgentId.orEmpty()) }
    var editingMemory by remember { mutableStateOf<AgentMemory?>(null) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AgentMemory?>(null) }

    LaunchedEffect(agents, selectedAgentId) {
        if (agents.none { it.id == selectedAgentId }) {
            selectedAgentId = agents.firstOrNull { it.id == PRIMARY_AGENT_ID }?.id ?: agents.firstOrNull()?.id.orEmpty()
        }
    }
    val memories = if (selectedAgentId.isBlank()) {
        emptyList()
    } else {
        viewModel.observeAgentMemories(selectedAgentId).collectAsStateWithLifecycle(initialValue = emptyList()).value
    }
    val selectedAgent = agents.firstOrNull { it.id == selectedAgentId }

    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Transparent)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(Modifier.weight(1f)) {
                Text("角色记忆库", style = MaterialTheme.typography.titleLarge)
                Text(
                    "AI 只能写自己的记忆，你可以查看和修改全部内容",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { editingMemory = null; showEditor = true },
                enabled = selectedAgent != null,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新增记忆")
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            agents.forEach { agent ->
                FilterChip(
                    selected = agent.id == selectedAgentId,
                    onClick = { selectedAgentId = agent.id },
                    label = { Text(agent.name) },
                    leadingIcon = {
                        ProfileAvatar(
                            imagePath = agent.avatarPath,
                            fallbackText = agent.name,
                            contentDescription = "${agent.name}头像",
                            modifier = Modifier.size(24.dp),
                            fallbackDrawable = if (agent.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                        )
                    },
                )
            }
        }

        if (memories.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("${selectedAgent?.name ?: "这个角色"}还没有长期记忆", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "你可以手动写下重要事实、偏好和提醒；角色以后也会克制地补充真正值得记住的内容。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(memories, key = { it.id }) { memory ->
                    MemoryCard(
                        memory = memory,
                        onEdit = { editingMemory = memory; showEditor = true },
                        onDelete = { pendingDelete = memory },
                    )
                }
            }
        }
    }

    if (showEditor && selectedAgent != null) {
        MemoryEditorDialog(
            agentName = selectedAgent.name,
            initial = editingMemory,
            onDismiss = { showEditor = false; editingMemory = null },
            onSave = { content, category, importance ->
                viewModel.saveAgentMemory(
                    agentId = selectedAgent.id,
                    memoryId = editingMemory?.id,
                    content = content,
                    category = category,
                    importance = importance,
                ) {
                    showEditor = false
                    editingMemory = null
                }
            },
        )
    }

    pendingDelete?.let { memory ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这条记忆？") },
            text = { Text(memory.content) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAgentMemory(memory.id) { pendingDelete = null }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("保留") } },
        )
    }
}

@Composable
private fun MemoryCard(memory: AgentMemory, onEdit: () -> Unit, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp,
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Text(
                        memory.category.displayName,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("重要度 ${memory.importance}/5", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "编辑记忆", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除记忆", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
            Text(memory.content, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${if (memory.source == AgentMemorySource.USER) "你记录" else "角色记录"} · ${memory.updatedAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MemoryEditorDialog(
    agentName: String,
    initial: AgentMemory?,
    onDismiss: () -> Unit,
    onSave: (String, AgentMemoryCategory, Int) -> Unit,
) {
    var content by rememberSaveable(initial?.id) { mutableStateOf(initial?.content.orEmpty()) }
    var category by rememberSaveable(initial?.id) { mutableStateOf(initial?.category ?: AgentMemoryCategory.FACT) }
    var importance by rememberSaveable(initial?.id) { mutableStateOf((initial?.importance ?: 3).toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "给${agentName}写一条记忆" else "编辑${agentName}的记忆") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(2_000) },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    label = { Text("记忆正文") },
                    supportingText = { Text("${content.length}/2000") },
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AgentMemoryCategory.entries.forEach { value ->
                        FilterChip(
                            selected = category == value,
                            onClick = { category = value },
                            label = { Text(value.displayName) },
                        )
                    }
                }
                Text("重要度 ${importance.toInt()}/5", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = importance,
                    onValueChange = { importance = it },
                    valueRange = 1f..5f,
                    steps = 3,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(content.trim(), category, importance.toInt()) }, enabled = content.isNotBlank()) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private val AgentMemoryCategory.displayName: String
    get() = when (this) {
        AgentMemoryCategory.FACT -> "事实"
        AgentMemoryCategory.PREFERENCE -> "偏好"
        AgentMemoryCategory.REMINDER -> "提醒"
        AgentMemoryCategory.MOMENT -> "片段"
        AgentMemoryCategory.OTHER -> "其他"
    }
