package com.jingjing.xinyu.ui.settings

import com.jingjing.xinyu.BuildConfig
import com.jingjing.xinyu.data.OrphanScan
import com.jingjing.xinyu.data.settings.ApiKeyState
import com.jingjing.xinyu.data.settings.JournalFrequency
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.backup.BackupCandidate
import com.jingjing.xinyu.data.settings.AiProvider
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.data.settings.CompanionMode
import com.jingjing.xinyu.data.settings.DEFAULT_COMPANION_PROMPT
import com.jingjing.xinyu.data.settings.ThemePreference
import com.jingjing.xinyu.domain.chat.ChatReplyPreferencesCodec
import com.jingjing.xinyu.domain.chat.DEFAULT_PRIVATE_REPLY_CHARACTERS
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.LocalFileImage
import com.jingjing.xinyu.ui.components.SectionLabel
import com.jingjing.xinyu.ui.components.SoftCard
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.MoonMist
import com.jingjing.xinyu.ui.theme.RoseMist
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun FunctionalSettingsScreen(viewModel: AppViewModel, onBack: () -> Unit, onOpenWallpapers: () -> Unit = {}) {
    val loaded by viewModel.persistedSettings.collectAsStateWithLifecycle(initialValue = null)
    val stored = loaded ?: return
    val aiBusy by viewModel.isTestingConnection.collectAsStateWithLifecycle()
    val apiKeyState by viewModel.apiKeyState.collectAsStateWithLifecycle()
    val backupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
    var draft by viewModel.settingsDraft
    var pendingKey by viewModel.pendingKey
    var dirty by viewModel.settingsDirty
    var qiuyePrivateReplyLimit by viewModel.privateLimitDraft
    val saving by viewModel.savingSettings.collectAsStateWithLifecycle()
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    fun leave() {
        if (dirty) confirmExit = true else onBack()
    }
    fun save(after: () -> Unit = {}) {
        val submitted = draft
        val key = pendingKey
        if (!validateSettings(viewModel, submitted)) return
        viewModel.saveSettings(submitted.copy(userName = submitted.userName.trim().ifBlank { "井井" },
            companionName = submitted.companionName.trim().ifBlank { "秋叶" }), key) {
            if (draft == submitted && pendingKey == key) {
                dirty = false
                pendingKey = null
                after()
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = dirty) { leave() }
    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("保存设置修改？") },
        confirmButton = { TextButton(enabled = !saving, onClick = { confirmExit = false; save(onBack) }) { Text("保存并返回") } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmExit = false }) { Text("继续编辑") }
                TextButton(enabled = !saving, onClick = { dirty = false; pendingKey = null; confirmExit = false; onBack() }) { Text("放弃修改") }
            }
        },
    )
    var restoreCandidate by remember { mutableStateOf<BackupCandidate?>(null) }
    var orphanScan by remember { mutableStateOf<OrphanScan?>(null) }

    LaunchedEffect(stored, dirty) {
        if (!dirty) {
            draft = stored
            qiuyePrivateReplyLimit = ChatReplyPreferencesCodec.decode(stored.chatReplyPreferencesJson)
                .privateLimit(PRIMARY_AGENT_ID)
                .toString()
        }
    }


    val keyFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.readDeepSeekKeyFile(it) { key ->
            pendingKey = key
            draft = draft.copy(provider = AiProvider.DEEPSEEK, baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl, model = AiProvider.DEEPSEEK.defaultModel)
            dirty = true
        } }
    }

    val companionAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            viewModel.copyImage(it, "avatar") { path ->
                draft = draft.copy(companionAvatarPath = path)
                dirty = true
            }
        }
    }
    val userAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            viewModel.copyImage(it, "avatar") { path ->
                draft = draft.copy(userAvatarPath = path)
                dirty = true
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.inspectBackup(it) { candidate -> restoreCandidate = candidate } }
    }

    restoreCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = {
                viewModel.discardBackupCandidate(candidate)
                restoreCandidate = null
            },
            title = { Text("覆盖当前数据？") },
            text = {
                Text(
                    "备份包含 ${candidate.preview.entries} 条记录、${candidate.preview.states} 天状态、" +
                        "${candidate.preview.calendarItems} 个日程、${candidate.preview.chatMessages} 条消息、" +
                        "${candidate.preview.agents} 个角色、${candidate.preview.conversations} 个会话和 ${candidate.preview.attachments} 个附件。\n\n" +
                        "继续后会先生成恢复前快照，再覆盖当前内容。密钥只对原 HTTPS 服务有效。恢复后服务来源不同的角色需重新填写密钥。" +
                            candidate.preview.changedServices.joinToString("\n", prefix = if (candidate.preview.changedServices.isEmpty()) "" else "\n\n服务变更\n"),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.restoreBackup(candidate) {
                        dirty = false
                        pendingKey = null
                    }
                    restoreCandidate = null
                }) { Text("生成快照并恢复") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.discardBackupCandidate(candidate)
                    restoreCandidate = null
                }) { Text("取消") }
            },
        )
    }

    orphanScan?.let { scan ->
        AlertDialog(
            onDismissRequest = { orphanScan = null },
            title = { Text("清理未引用的图片？") },
            text = {
                Text(
                    "找到 ${scan.files.size} 张已不被任何记录、聊天、头像、壁纸或撤销记录使用的图片，" +
                        "共 ${formatBytes(scan.totalBytes)}。只包含 3 天前的文件；删除前会再次核对引用。删除后无法恢复。",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteUnusedImages(scan)
                    orphanScan = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { orphanScan = null }) { Text("取消") } },
        )
    }

    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Transparent).verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::leave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
            Column(Modifier.weight(1f)) {
                Text("设置", style = MaterialTheme.typography.headlineMedium)
                Text("所有参数都保存在本机", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (dirty) StatusPill("未保存", color = MoonMist)
        }
        Spacer(Modifier.height(18.dp))

        SoftCard(Modifier.fillMaxWidth().clickable(onClick = onOpenWallpapers), MaterialTheme.colorScheme.primaryContainer) {
            Text("雾光 · 壁纸与外观", style = MaterialTheme.typography.titleLarge)
            Text("内置画廊、自己的照片与桌面小组件", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onOpenWallpapers) { Text("挑一页风景 →") }
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("陪伴者")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (draft.userAvatarPath.isNotBlank()) {
                    LocalFileImage(draft.userAvatarPath, "用户头像", Modifier.size(56.dp).clip(CircleShape))
                } else {
                    Surface(Modifier.size(56.dp), shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Text(draft.userName.trim().take(1).ifBlank { "我" }, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("你的头像", style = MaterialTheme.typography.titleMedium)
                    Text("显示在聊天气泡右侧", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { userAvatarPicker.launch("image/*") }) { Text("换头像") }
                    if (draft.userAvatarPath.isNotBlank()) {
                        TextButton(onClick = { draft = draft.copy(userAvatarPath = ""); dirty = true }) { Text("恢复默认") }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (draft.companionAvatarPath.isNotBlank()) {
                    LocalFileImage(draft.companionAvatarPath, "陪伴者头像", Modifier.size(64.dp).clip(CircleShape))
                } else {
                    Image(
                        painter = painterResource(R.drawable.avatar_qiuye),
                        contentDescription = "秋叶默认头像",
                        modifier = Modifier.size(64.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("头像与名称", style = MaterialTheme.typography.titleMedium)
                    Text("可以随时替换，不影响聊天记录", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { companionAvatarPicker.launch("image/*") }) { Text("换头像") }
                    if (draft.companionAvatarPath.isNotBlank()) {
                        TextButton(onClick = { draft = draft.copy(companionAvatarPath = ""); dirty = true }) { Text("恢复默认") }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(draft.userName, { draft = draft.copy(userName = it); dirty = true }, label = { Text("你的称呼") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(draft.companionName, { draft = draft.copy(companionName = it); dirty = true }, label = { Text("AI 的名字") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("AI 提供商")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                AiProvider.entries.forEach { provider ->
                    Surface(
                        modifier = Modifier.clickable {
                            draft = draft.copy(provider = provider, baseUrl = provider.defaultBaseUrl, model = provider.defaultModel)
                            dirty = true
                        },
                        color = if (draft.provider == provider) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (draft.provider == provider) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                    ) { Text(provider.displayName, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(draft.baseUrl, { draft = draft.copy(baseUrl = it); dirty = true }, label = { Text("Base URL（HTTPS）") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(draft.model, { draft = draft.copy(model = it); dirty = true }, label = { Text("模型名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                pendingKey.orEmpty(),
                { pendingKey = it; dirty = true },
                label = { Text("API Key") },
                supportingText = {
                    if (apiKeyState == ApiKeyState.UNREADABLE && pendingKey.isNullOrBlank()) {
                        Text("已保存的密钥无法在本机解密（常见于换机或系统恢复），请重新填写", color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(when {
                            pendingKey == "" -> "保存后清除密钥"
                            pendingKey != null -> "保存后用于当前服务"
                            draft.baseUrl != stored.baseUrl || apiKeyState == ApiKeyState.DIFFERENT_SERVICE -> "切换服务来源后需填写对应密钥"
                            apiKeyState == ApiKeyState.AVAILABLE -> "此服务已有密钥，留空保留"
                            else -> "使用 Android Keystore 加密，不进入备份"
                        })
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(10.dp))
            if (apiKeyState != ApiKeyState.MISSING) TextButton(onClick = { pendingKey = ""; dirty = true }) { Text("清除已保存的密钥") }
            TextButton(onClick = { keyFilePicker.launch(arrayOf("text/plain", "application/octet-stream")) }) { Text("从密钥文本导入 DeepSeek") }
            if (draft.provider == AiProvider.DEEPSEEK) {
                TextButton(onClick = {
                    draft = draft.copy(baseUrl = AiProvider.DEEPSEEK.defaultBaseUrl, model = AiProvider.DEEPSEEK.defaultModel)
                    dirty = true
                }) { Text("使用 deepseek-flash · 支持图片") }
                Text("deepseek-flash 是 DeepSeek 官方当前的 V4.1 Flash 名称，会跟随官方更新。旧的 expires-on-0910 名称已自动替换，你自填的其他模型名不会被改动。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !saving, onClick = { save() }) { Text("保存 AI 设置") }
                TextButton(enabled = !aiBusy, onClick = {
                    if (validateSettings(viewModel, draft)) viewModel.testAiConnection(draft, pendingKey)
                }) { Text(if (aiBusy) "测试中…" else "测试连接") }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("AI 读取与费用")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("每轮参考文字 · ${draft.aiContextCharacters} 字符", style = MaterialTheme.typography.titleMedium)
            Slider(value = draft.aiContextCharacters.toFloat(), onValueChange = {
                draft = draft.copy(aiContextCharacters = (kotlin.math.round(it / 2000f).toInt() * 2000).coerceIn(6_000, 60_000)); dirty = true
            }, valueRange = 6000f..60000f, steps = 26)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6000 to "节省", 12000 to "均衡", 24000 to "丰富").forEach { (amount, label) ->
                    FilterChip(selected = draft.aiContextCharacters == amount,
                        onClick = { draft = draft.copy(aiContextCharacters = amount); dirty = true }, label = { Text(label) })
                }
            }
            Text("默认 12,000 字符。聊天和自动日记共用此预算，按需挑选历史、日记、行程、随手记与灵感。调小会减少每次带入的内容，旧记录仍可检索。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text("优先参考最近 ${draft.aiRecentDays} 天", style = MaterialTheme.typography.titleMedium)
            Slider(value = draft.aiRecentDays.toFloat(), onValueChange = {
                draft = draft.copy(aiRecentDays = kotlin.math.round(it).toInt().coerceIn(3, 60)); dirty = true
            }, valueRange = 3f..60f, steps = 56)
            Text("这是文字预算，并非收费 token 上限。人格与工具说明、图片、最新一条很长的输入，以及额外检索调用仍会产生费用。AI 只应根据实际读到的内容作答。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(enabled = !saving, onClick = { save() }) { Text("保存读取设置") }
        }
        Spacer(Modifier.height(22.dp))
        SectionLabel("AI 长期记忆")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("历史检索命中前后各 ${draft.chatRecallContextRadius} 条消息", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = draft.chatRecallContextRadius.toFloat(),
                onValueChange = {
                    draft = draft.copy(chatRecallContextRadius = it.toInt().coerceIn(2, 12))
                    dirty = true
                },
                valueRange = 2f..12f,
                steps = 9,
            )
            Text(
                "默认前后各 5 条。数值越大，旧话题的语境越完整，但每次检索消耗的输入 token 与响应时间也会增加。每个角色只能检索自己当前仍在其中的会话。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = qiuyePrivateReplyLimit,
                onValueChange = { value ->
                    qiuyePrivateReplyLimit = value.filter(Char::isDigit).take(4)
                    value.toIntOrNull()?.let { parsed ->
                        val preferences = ChatReplyPreferencesCodec.decode(draft.chatReplyPreferencesJson)
                            .withPrivateLimit(PRIMARY_AGENT_ID, parsed)
                        draft = draft.copy(chatReplyPreferencesJson = ChatReplyPreferencesCodec.encode(preferences))
                        dirty = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("秋叶私聊最长回复字数") },
                supportingText = { Text("范围 40–4000；超过一条气泡时会自然拆开发送") },
                singleLine = true,
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("陪伴的距离")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("陪伴模式", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                CompanionMode.entries.forEach { mode ->
                    Surface(
                        modifier = Modifier.clickable { draft = draft.copy(companionMode = mode); dirty = true },
                        color = if (draft.companionMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (draft.companionMode == mode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                    ) { Text(mode.displayName, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                }
            }
            Text(draft.companionMode.guidance, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text("每天记录提醒上限 ${draft.careFrequency} 次", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = draft.careFrequency.toFloat(),
                onValueChange = { draft = draft.copy(careFrequency = it.toInt()); dirty = true },
                valueRange = 0f..3f,
                steps = 2,
            )
            SettingSwitch("安静时段", "这段时间不主动发消息", draft.quietHoursEnabled) { draft = draft.copy(quietHoursEnabled = it); dirty = true }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(draft.quietStart, { draft = draft.copy(quietStart = it); dirty = true }, label = { Text("开始") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(draft.quietEnd, { draft = draft.copy(quietEnd = it); dirty = true }, label = { Text("结束") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            Spacer(Modifier.height(12.dp))
            SettingSwitch(
                "允许 AI 主动开场",
                "默认关闭；仅限单独开启主动聊天的会话，安静模式不主动开场",
                draft.proactiveChatEnabled,
            ) { draft = draft.copy(proactiveChatEnabled = it); dirty = true }
            SettingSwitch("跟随聊天节奏", "常聊时更亲近，数日未见或未回应时放慢；AI 发言不会增加活跃度", draft.adaptiveProactiveEnabled) {
                draft = draft.copy(adaptiveProactiveEnabled = it); dirty = true
            }
            SettingSwitch("仅在 Wi-Fi 下主动开场", "使用移动数据时不发起主动聊天", draft.proactiveWifiOnly) {
                draft = draft.copy(proactiveWifiOnly = it); dirty = true
            }
            SettingSwitch("仅在充电时主动开场", "未充电时不发起主动聊天", draft.proactiveChargingOnly) {
                draft = draft.copy(proactiveChargingOnly = it); dirty = true
            }
            Text("主动开场最短间隔 ${draft.proactiveMinimumIntervalMinutes / 60} 小时", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = (draft.proactiveMinimumIntervalMinutes / 60f).coerceIn(2f, 48f),
                onValueChange = { draft = draft.copy(proactiveMinimumIntervalMinutes = it.toInt().coerceAtLeast(2) * 60); dirty = true },
                valueRange = 2f..48f,
                steps = 45,
            )
            Text("每次无人参与时最多 ${draft.proactiveMaxMessages} 条 AI 消息", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = draft.proactiveMaxMessages.toFloat(),
                onValueChange = { draft = draft.copy(proactiveMaxMessages = it.toInt().coerceIn(1, 20)); dirty = true },
                valueRange = 1f..20f,
                steps = 18,
            )
            Text(
                "达到时间只是获得开场资格，不保证一定打扰；连续三次没有角色接话会提前结束，结束前最多再有一条收束消息。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("日记")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("AI 日记频率", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                JournalFrequency.entries.forEach { frequency ->
                    Surface(
                        modifier = Modifier.clickable { draft = draft.copy(journalFrequency = frequency); dirty = true },
                        color = if (draft.journalFrequency == frequency) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (draft.journalFrequency == frequency) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                    ) { Text(frequency.displayName, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(draft.journalFrequency.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "这段时间里你没有写记录、没有填状态、也没有聊天时，就不生成，避免反复改写旧内容。草稿单独保存，不覆盖你的日记。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("AI 人格提示词", action = "可查看、修改与重置")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("固定的工具安全协议不会被这段文字覆盖。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft.systemPrompt,
                onValueChange = { draft = draft.copy(systemPrompt = it); dirty = true },
                modifier = Modifier.fillMaxWidth(),
                minLines = 10,
                label = { Text("人格与表达规则") },
            )
            TextButton(onClick = { draft = draft.copy(systemPrompt = DEFAULT_COMPANION_PROMPT); dirty = true }) { Text("恢复默认提示词") }
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("外观")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("主题模式", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ThemePreference.entries.forEach { preference ->
                    Surface(
                        modifier = Modifier.clickable { draft = draft.copy(themePreference = preference); dirty = true },
                        color = if (draft.themePreference == preference) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (draft.themePreference == preference) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                    ) { Text(preference.displayName, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("保存后立即切换；跟随系统会在夜间自动使用深夜配色。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(22.dp))
        SectionLabel("备份与恢复")
        Spacer(Modifier.height(10.dp))
        SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.surface) {
            Text("备份包含记录、状态、日历、聊天、非敏感设置和图片。文件本身含私人内容，请妥善保存。", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !backupBusy,
                    onClick = { exportLauncher.launch("Wujian-${LocalDate.now()}.wujian-backup") },
                ) { Text("导出完整备份") }
                TextButton(
                    enabled = !backupBusy,
                    onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                ) { Text("恢复备份") }
            }
            if (backupBusy) Text("正在校验或写入，请不要关闭 App……", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            TextButton(enabled = !backupBusy, onClick = { viewModel.scanUnusedImages { orphanScan = it } }) { Text("清理未引用的图片") }
            Text("删除记录或多次恢复后可能留下不再使用的图片，扫描后会先告诉你数量和大小。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(22.dp))
        Button(
            enabled = !saving,
            onClick = { save() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("保存全部设置") }
        Spacer(Modifier.height(18.dp))
        Text("雾笺 · Wujian ${BuildConfig.VERSION_NAME}", modifier = Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
    }
}

private fun validateSettings(viewModel: AppViewModel, draft: AppSettings): Boolean {
    if (com.jingjing.xinyu.data.settings.serviceOrigin(draft.baseUrl) == null) {
        viewModel.report("Base URL 必须以 https:// 开头")
        return false
    }
    if (draft.model.isBlank()) {
        viewModel.report("模型名称不能为空")
        return false
    }
    if (runCatching { LocalTime.parse(draft.quietStart); LocalTime.parse(draft.quietEnd) }.isFailure) {
        viewModel.report("安静时段请使用 HH:mm，例如 01:00")
        return false
    }
    if (draft.systemPrompt.isBlank()) {
        viewModel.report("人格提示词不能为空")
        return false
    }
    return true
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, onCheckedChange = onChange)
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
