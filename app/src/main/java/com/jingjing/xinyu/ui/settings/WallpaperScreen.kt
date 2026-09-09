package com.jingjing.xinyu.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.WallpaperCanvas
import com.jingjing.xinyu.ui.components.WallpaperImage
import com.jingjing.xinyu.ui.components.wallpaperCatalog
import kotlin.math.roundToInt

@Composable
fun WallpaperScreen(viewModel: AppViewModel, conversationId: String?, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val preferences = remember(settings.wallpaperPreferencesJson) { WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson) }
    val conversation = conversations.firstOrNull { it.id == conversationId }
    var targetWidget by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var veil by rememberSaveable { mutableStateOf<Int?>(null) }
    var importing by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    val currentKey = selected ?: when {
        conversationId != null -> conversation?.backgroundKey ?: "global"
        targetWidget -> preferences.widgetKey
        else -> preferences.globalKey
    }
    val previewPreferences = preferences.copy(veilPercent = veil ?: preferences.veilPercent)
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            importing = true
            viewModel.importWallpaper(uri, onFinished = { importing = false }) { selected = it }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
            Column(Modifier.weight(1f)) {
                Text("挑一页风景", style = MaterialTheme.typography.titleLarge)
                Text(conversation?.title?.let { "$it · 专属壁纸" } ?: "壁纸与桌面小组件", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item {
                if (conversationId == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!targetWidget, { targetWidget = false; selected = null }, label = { Text("应用与聊天") })
                    FilterChip(targetWidget, { targetWidget = true; selected = null }, label = { Text("桌面小组件") })
                }
                WallpaperCanvas(currentKey, previewPreferences, modifier = Modifier.fillMaxWidth().height(if (targetWidget) 170.dp else 260.dp).clip(RoundedCornerShape(28.dp))) {
                    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(if (targetWidget) "雾笺  ·  此刻" else "风景在这里，文字也清晰", style = MaterialTheme.typography.titleMedium)
                        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .94f), shape = RoundedCornerShape(18.dp)) {
                            Text(if (targetWidget) "记一笔    ＋ 日程    ✦ 陪伴" else "把今天的片刻，轻轻放在这里。", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("文字保护 · ${previewPreferences.veilPercent}%", style = MaterialTheme.typography.labelLarge)
                Slider(previewPreferences.veilPercent.toFloat(), { veil = it.roundToInt() }, valueRange = 35f..90f)
                Text("增加遮罩可让照片上的文字更清楚；深色模式会自动加强保护。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selected = if (conversationId != null || targetWidget) "global" else "auto" }, modifier = Modifier.weight(1f)) {
                        Text(if (conversationId != null || targetWidget) "跟随全局" else "随时段变化")
                    }
                    Button(onClick = { importer.launch("image/*") }, enabled = !importing, modifier = Modifier.weight(1f)) { Text(if (importing) "导入中…" else "从相册导入") }
                }
            }
            item {
                Text("雾光画廊", style = MaterialTheme.typography.titleLarge)
                Text("清晨、白日、晚潮与月色", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(wallpaperCatalog.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { artwork ->
                        WallpaperTile(artwork.key, artwork.title, artwork.subtitle, currentKey == artwork.key, Modifier.weight(1f)) { selected = artwork.key }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (preferences.library.isNotEmpty()) {
                item { Text("自己的风景", style = MaterialTheme.typography.titleLarge) }
                items(preferences.library.chunked(2)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { wallpaper ->
                            val key = "custom:${wallpaper.id}"
                            WallpaperTile(key, wallpaper.name, "已保存在本机", currentKey == key, Modifier.weight(1f)) { selected = key }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item { Text("导入图片会随完整备份保存。更换壁纸不会修改聊天或记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = {
                    applying = true
                    viewModel.applyWallpaper(currentKey, veil ?: preferences.veilPercent, if (targetWidget) "widget" else "global", conversationId) { success ->
                        applying = false
                        if (success) onBack()
                    }
                }, enabled = !applying && !importing && (conversationId == null || conversation != null),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 48.dp),
            ) { Text(if (applying) "应用中…" else if (conversationId != null) "设为当前会话壁纸" else if (targetWidget) "应用到桌面小组件" else "设为全局壁纸") }
        }
    }
}

@Composable
private fun WallpaperTile(key: String, title: String, subtitle: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier.clickable(onClick = onClick), shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            WallpaperImage(key, modifier = Modifier.fillMaxWidth().aspectRatio(.85f))
            Column(Modifier.padding(12.dp)) {
                Text(if (selected) "✓ $title" else title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
