package com.jingjing.xinyu.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.jingjing.xinyu.data.local.AiActionLogEntity
import com.jingjing.xinyu.data.local.AgentEntity
import com.jingjing.xinyu.data.local.AgentMemoryEntity
import com.jingjing.xinyu.data.local.AttachmentEntity
import com.jingjing.xinyu.data.local.AutonomousSessionEntity
import com.jingjing.xinyu.data.local.CalendarItemEntity
import com.jingjing.xinyu.data.local.ChatMessageEntity
import com.jingjing.xinyu.data.local.ConversationEntity
import com.jingjing.xinyu.data.local.ConversationMemberEntity
import com.jingjing.xinyu.data.local.DailyStateEntity
import com.jingjing.xinyu.data.local.EntryEntity
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec
import com.jingjing.xinyu.data.settings.AiProvider
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.data.settings.SettingsRepository
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CancellationException
import com.jingjing.xinyu.data.local.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class BackupPreview(
    val createdAt: String,
    val entries: Int,
    val states: Int,
    val calendarItems: Int,
    val chatMessages: Int,
    val attachments: Int,
    val agents: Int = 1,
    val conversations: Int = 1,
    val agentMemories: Int = 0,
    val changedServices: List<String> = emptyList(),
)

data class BackupCandidate(
    val localPath: String,
    val preview: BackupPreview,
)

data class BackupResult(
    val message: String,
    val preRestoreBackupPath: String? = null,
)

class BackupManager(
    private val context: Context,
    private val database: WujianDatabase,
    private val settingsRepository: SettingsRepository,
    private val settingsWriter: suspend (AppSettings) -> Unit = { settingsRepository.replace(it) },
) {
    suspend fun exportTo(uri: Uri): BackupResult = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(uri, "w")
            ?: error("无法打开备份目标")
        val missing = output.use { stream -> writeBackup(ZipOutputStream(stream)) }
        val note = if (missing.isEmpty()) "" else
            "；${missing.size} 个图片文件已不在本机，未能包含：${missing.take(5).joinToString("、")}${if (missing.size > 5) " 等" else ""}"
        BackupResult("完整备份已导出；API Key 未包含在内$note")
    }

    /** Deletes the cached copy made by [inspect] when the user cancels a restore. */
    fun discard(candidate: BackupCandidate) {
        deleteCachedCandidate(candidate)
    }

    private fun deleteCachedCandidate(candidate: BackupCandidate) {
        val file = File(candidate.localPath)
        if (file.parentFile?.canonicalPath == context.cacheDir.canonicalPath && file.name.startsWith("restore-")) file.delete()
    }

    suspend fun inspect(uri: Uri): BackupCandidate = withContext(Dispatchers.IO) {
        val target = File(context.cacheDir, "restore-${UUID.randomUUID()}.wujian-backup")
        try {
            val descriptor = requireNotNull(context.contentResolver.openAssetFileDescriptor(uri, "r")) { "无法读取备份文件" }
            descriptor.use {
                require(it.length < 0 || it.length < context.cacheDir.usableSpace) { "本机剩余空间不足以暂存这份备份" }
                it.createInputStream().use { source ->
                    target.outputStream().use { destination -> source.copyTo(destination) }
                }
            }
            BackupCandidate(target.absolutePath, validateAndPreview(target))
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    suspend fun restore(candidate: BackupCandidate): BackupResult = withContext(Dispatchers.IO) {
        val file = File(candidate.localPath)
        val preview = validateAndPreview(file)
        require(preview == candidate.preview) { "备份文件在确认期间发生了变化" }

        val preRestoreFolder = File(context.filesDir, "backups").apply { mkdirs() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")) + "-${UUID.randomUUID().toString().take(8)}"
        val preRestore = File(preRestoreFolder, "pre-restore-$stamp.wujian-backup")
        // A missing image must not block the safety snapshot; it is recorded in the snapshot manifest.
        FileOutputStream(preRestore).use { writeBackup(ZipOutputStream(it)) }

        ZipFile(file).use { zip ->
            val data = JSONObject(zip.getInputStream(requireNotNull(zip.getEntry(DATA_FILE))).bufferedReader().readText())
            val restoredFolder = File(context.filesDir, "attachments/restored-$stamp").apply { mkdirs() }
            val pathMap = mutableMapOf<String, String>()
            val attachmentManifest = data.optJSONArray("attachmentFiles") ?: JSONArray()
            for (index in 0 until attachmentManifest.length()) {
                val item = attachmentManifest.getJSONObject(index)
                val archiveName = item.getString("archiveName")
                val sourcePath = item.getString("originalPath")
                val zipEntry = zip.getEntry(archiveName) ?: continue
                val target = File(restoredFolder, File(archiveName).name)
                zip.getInputStream(zipEntry).use { input -> target.outputStream().use { output -> input.copyTo(output) } }
                pathMap[sourcePath] = target.absolutePath
            }

            val entries = data.getJSONArray("entries").mapObjects(::entryFromJson).map { entity ->
                val document = RichDocumentCodec.decode(entity.documentJson, entity.plainText)
                val remapped = document.copy(
                    blocks = document.blocks.map { block -> block.copy(imagePath = block.imagePath?.let { pathMap[it] ?: it }) },
                )
                entity.copy(
                    documentJson = RichDocumentCodec.encode(remapped),
                    attachmentPathsJson = remapPathArray(entity.attachmentPathsJson, pathMap),
                )
            }
            val states = data.getJSONArray("dailyStates").mapObjects(::stateFromJson)
            val calendar = data.getJSONArray("calendarItems").mapObjects(::calendarFromJson)
            val chats = data.getJSONArray("chatMessages").mapObjects(::chatFromJson).map { entity ->
                entity.copy(attachmentPathsJson = remapPathArray(entity.attachmentPathsJson, pathMap))
            }
            val agents = (data.optJSONArray("agents") ?: JSONArray()).mapObjects(::agentFromJson).map { entity ->
                entity.copy(avatarPath = pathMap[entity.avatarPath] ?: entity.avatarPath)
            }
            val conversations = (data.optJSONArray("conversations") ?: JSONArray()).mapObjects(::conversationFromJson)
            val members = (data.optJSONArray("conversationMembers") ?: JSONArray()).mapObjects(::memberFromJson)
            val sessions = (data.optJSONArray("autonomousSessions") ?: JSONArray()).mapObjects(::sessionFromJson)
            val attachments = data.getJSONArray("attachments").mapObjects(::attachmentFromJson).mapNotNull { entity ->
                val path = pathMap[entity.localPath] ?: return@mapNotNull null
                entity.copy(localPath = path)
            }
            val actions = data.getJSONArray("aiActions").mapObjects(::actionFromJson).map { action ->
                action.copy(beforeJson = remapSnapshot(action.beforeJson, pathMap), afterJson = remapSnapshot(action.afterJson, pathMap))
            }
            val memories = (data.optJSONArray("agentMemories") ?: JSONArray()).mapObjects(::agentMemoryFromJson)

            val previousSettings = settingsRepository.settings.first()
            val settingsJson = JSONObject(zip.getInputStream(requireNotNull(zip.getEntry(SETTINGS_FILE))).bufferedReader().readText())
            val parsedSettings = settingsFromJson(settingsJson)
            val restoredSettings = parsedSettings.copy(
                userAvatarPath = pathMap[parsedSettings.userAvatarPath] ?: parsedSettings.userAvatarPath,
                companionAvatarPath = pathMap[parsedSettings.companionAvatarPath] ?: parsedSettings.companionAvatarPath,
                wallpaperPreferencesJson = WallpaperPreferencesCodec.remap(parsedSettings.wallpaperPreferencesJson, pathMap),
            )
            var settingsAttempted = false
            try {
                withContext(NonCancellable) {
                    database.withTransaction {
                        database.attachmentDao().deleteAll()
                        database.aiActionLogDao().deleteAll()
                        database.autonomousSessionDao().deleteAll()
                        database.conversationMemberDao().deleteAll()
                        database.conversationDao().deleteAllNonPrimary()
                        database.agentMemoryDao().deleteAll()
                        database.agentDao().deleteAllStandard()
                        database.chatMessageDao().deleteAll()
                        database.calendarItemDao().deleteAll()
                        database.dailyStateDao().deleteAll()
                        database.entryDao().deleteAll()
                        database.entryDao().upsertAll(entries)
                        database.dailyStateDao().upsertAll(states)
                        database.calendarItemDao().upsertAll(calendar)
                        database.chatMessageDao().upsertAll(chats)
                        if (agents.isNotEmpty()) database.agentDao().upsertAll(agents)
                        if (conversations.isNotEmpty()) database.conversationDao().upsertAll(conversations)
                        if (members.isNotEmpty()) {
                            database.conversationMemberDao().upsertAll(members)
                        } else {
                            database.conversationMemberDao().upsert(
                                ConversationMemberEntity(
                                    conversationId = PRIMARY_CONVERSATION_ID,
                                    agentId = PRIMARY_AGENT_ID,
                                    sortOrder = 0,
                                    joinedAt = LocalDateTime.now().toString(),
                                ),
                            )
                        }
                        if (sessions.isNotEmpty()) database.autonomousSessionDao().upsertAll(sessions)
                        database.attachmentDao().upsertAll(attachments)
                        database.aiActionLogDao().upsertAll(actions)
                        if (memories.isNotEmpty()) database.agentMemoryDao().upsertAll(memories)
                        database.entryDao().clearPeriods()
                        val periods = data.optJSONArray("journalPeriods")
                        if (periods == null) WujianDatabase.inferLegacyJournalMetadata(database.openHelper.writableDatabase)
                        else periods.mapObjects {
                            com.jingjing.xinyu.data.local.JournalPeriodEntity(java.time.LocalDate.parse(it.getString("end")).toString(), it.getBoolean("weekly"))
                        }.forEach { database.entryDao().markGenerated(it) }
                        settingsAttempted = true
                        settingsWriter(restoredSettings)
                    }
                }
            } catch (error: Throwable) {
                val compensation = if (settingsAttempted) withContext(NonCancellable) {
                    runCatching { settingsWriter(previousSettings) }
                } else Result.success(Unit)
                val state = if (compensation.isSuccess) "数据库已回滚，设置已保留"
                    else "数据库已回滚，但设置恢复失败；请使用恢复前快照"
                throw IllegalStateException("$state；恢复前快照：${preRestore.absolutePath}；${error.message.orEmpty()}", error)
            }
        }
        deleteCachedCandidate(candidate)
        pruneSnapshots(preRestoreFolder, keep = KEEP_PRE_RESTORE_SNAPSHOTS)
        BackupResult(
            message = "已恢复 ${preview.entries} 条记录、${preview.attachments} 个附件；密钥仅用于原来绑定的服务",
            preRestoreBackupPath = preRestore.absolutePath,
        )
    }

    private fun pruneSnapshots(folder: File, keep: Int) {
        folder.listFiles { file -> file.isFile && file.name.startsWith("pre-restore-") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(keep)
            ?.forEach { it.delete() }
    }

    /**
     * Writes a complete archive and returns the display names of files that were referenced but no
     * longer exist. Those rows stay in data.json; restore drops attachment rows without a file.
     */
    private suspend fun writeBackup(zip: ZipOutputStream): List<String> {
        val snapshot = database.withTransaction {
            Snapshot(
                entries = database.entryDao().getAll(),
                periods = database.entryDao().periods(),
                states = database.dailyStateDao().getAll(),
                calendar = database.calendarItemDao().getAll(),
                chats = database.chatMessageDao().getAll(),
                agents = database.agentDao().getAll(),
                conversations = database.conversationDao().getAll(),
                members = database.conversationMemberDao().getAll(),
                sessions = database.autonomousSessionDao().getAll(),
                attachments = database.attachmentDao().getAll(),
                actions = database.aiActionLogDao().getAll(),
                memories = database.agentMemoryDao().getAll(),
            )
        }
        val settings = settingsRepository.settings.first()
        val missingFiles = mutableListOf<String>()
        val attachmentFiles = snapshot.attachments.mapNotNull { entity ->
            val file = File(entity.localPath)
            if (!file.isFile) {
                missingFiles += entity.displayName
                return@mapNotNull null
            }
            val archiveName = "attachments/${entity.id}-${file.name}"
            AttachmentFile(entity.localPath, archiveName, file)
        }.distinctBy { it.originalPath }.toMutableList().apply {
            listOf(
                "user-avatar" to settings.userAvatarPath,
                "companion-avatar" to settings.companionAvatarPath,
            ).plus(snapshot.agents.map { "agent-${it.id}" to it.avatarPath }).forEach { (label, path) ->
                val avatar = File(path).takeIf { path.isNotBlank() && it.isFile }
                if (avatar != null && none { it.originalPath == avatar.absolutePath }) {
                    add(AttachmentFile(avatar.absolutePath, "attachments/$label-${avatar.name}", avatar))
                }
            }
        }
        WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson).library.forEach { wallpaper ->
            val file = File(wallpaper.path)
            if (!file.isFile) {
                missingFiles += "壁纸 ${wallpaper.name}"
                return@forEach
            }
            if (attachmentFiles.none { it.originalPath == wallpaper.path }) {
                attachmentFiles.add(AttachmentFile(wallpaper.path, "attachments/wallpaper-${wallpaper.id}-${file.name}", file))
            }
        }
        snapshot.actions.forEachIndexed { actionIndex, action ->
            listOfNotNull(action.beforeJson, action.afterJson).forEachIndexed { snapshotIndex, value ->
                val json = runCatching { JSONObject(value) }.getOrNull()
                val documentJson = json?.optString("documentJson").orEmpty()
                if (documentJson.isNotBlank()) {
                    RichDocumentCodec.decode(documentJson).blocks.mapNotNull { it.imagePath }.forEachIndexed { imageIndex, path ->
                        val file = File(path)
                        if (file.isFile && attachmentFiles.none { it.originalPath == path }) {
                            attachmentFiles.add(AttachmentFile(path, "attachments/undo-$actionIndex-$snapshotIndex-$imageIndex-${file.name}", file))
                        }
                    }
                }
            }
        }
        val dataBytes = snapshot.toJson(attachmentFiles).toString().toByteArray(Charsets.UTF_8)
        val settingsBytes = settingsToJson(settings).toString().toByteArray(Charsets.UTF_8)
        val fileDescriptors = buildList {
            add(FileDescriptor(DATA_FILE, dataBytes.size.toLong(), sha256(dataBytes)))
            add(FileDescriptor(SETTINGS_FILE, settingsBytes.size.toLong(), sha256(settingsBytes)))
            attachmentFiles.forEach { add(FileDescriptor(it.archiveName, it.file.length(), sha256(it.file))) }
        }
        val manifest = JSONObject()
            .put("formatVersion", FORMAT_VERSION)
            .put("createdAt", LocalDateTime.now().toString())
            .put("appVersion", com.jingjing.xinyu.BuildConfig.VERSION_NAME)
            .put("apiKeyIncluded", false)
            .put("missingFiles", JSONArray(missingFiles))
            .put("files", JSONArray().apply {
                fileDescriptors.forEach { descriptor ->
                    put(JSONObject().put("name", descriptor.name).put("size", descriptor.size).put("sha256", descriptor.sha256))
                }
            })
        zip.use { archive ->
            archive.putBytes(MANIFEST_FILE, manifest.toString(2).toByteArray(Charsets.UTF_8))
            archive.putBytes(DATA_FILE, dataBytes)
            archive.putBytes(SETTINGS_FILE, settingsBytes)
            attachmentFiles.forEach { item ->
                archive.putNextEntry(ZipEntry(item.archiveName))
                item.file.inputStream().use { it.copyTo(archive) }
                archive.closeEntry()
            }
        }
        return missingFiles
    }

    private suspend fun validateAndPreview(file: File): BackupPreview {
        require(file.isFile) { "备份文件不存在" }
        ZipFile(file).use { zip ->
            val manifestEntry = zip.getEntry(MANIFEST_FILE) ?: error("缺少备份清单")
            val manifest = JSONObject(zip.getInputStream(manifestEntry).bufferedReader().readText())
            require(manifest.optInt("formatVersion") in 1..FORMAT_VERSION) { "不支持的备份版本" }
            require(!manifest.optBoolean("apiKeyIncluded")) { "备份格式异常" }
            val files = manifest.getJSONArray("files")
            val names = (0 until files.length()).map { files.getJSONObject(it).getString("name") }
            require(names.distinct().size == names.size && DATA_FILE in names && SETTINGS_FILE in names) { "备份清单缺少必要文件或存在重复文件" }
            for (index in 0 until files.length()) {
                val descriptor = files.getJSONObject(index)
                val entry = zip.getEntry(descriptor.getString("name")) ?: error("备份缺少 ${descriptor.getString("name")}")
                require(entry.size == descriptor.getLong("size")) { "文件大小校验失败：${entry.name}" }
                val hash = zip.getInputStream(entry).use(::sha256)
                require(hash == descriptor.getString("sha256")) { "文件校验失败：${entry.name}" }
            }
            val data = JSONObject(zip.getInputStream(requireNotNull(zip.getEntry(DATA_FILE))).bufferedReader().readText())
            // Hashes prove byte integrity; domain validation must also finish before any replacement.
            data.getJSONArray("entries").mapObjects(::entryFromJson).forEach { it.toDomain() }
            data.getJSONArray("dailyStates").mapObjects(::stateFromJson).forEach { it.toDomain() }
            data.getJSONArray("calendarItems").mapObjects(::calendarFromJson).forEach { it.toDomain() }
            data.getJSONArray("chatMessages").mapObjects(::chatFromJson).forEach { it.toDomain() }
            data.getJSONArray("attachments").mapObjects(::attachmentFromJson)
            data.getJSONArray("aiActions").mapObjects(::actionFromJson)
            (data.optJSONArray("agents") ?: JSONArray()).mapObjects(::agentFromJson).forEach { it.toDomain() }
            (data.optJSONArray("conversations") ?: JSONArray()).mapObjects(::conversationFromJson).forEach { it.toDomain() }
            (data.optJSONArray("agentMemories") ?: JSONArray()).mapObjects(::agentMemoryFromJson).forEach { it.toDomain() }
            val attachmentFiles = data.getJSONArray("attachmentFiles")
            for (index in 0 until attachmentFiles.length()) {
                require(attachmentFiles.getJSONObject(index).getString("archiveName") in names) { "附件未纳入校验清单" }
            }
            val incoming = settingsFromJson(JSONObject(zip.getInputStream(requireNotNull(zip.getEntry(SETTINGS_FILE))).bufferedReader().readText()))
            val existingAgents = database.agentDao().getAll().associateBy { it.id }
            val changes = mutableListOf<String>()
            fun compare(name: String, old: String?, new: String) {
                if (old == null) return
                val from = com.jingjing.xinyu.data.settings.serviceOrigin(old)
                val to = com.jingjing.xinyu.data.settings.serviceOrigin(new)
                if (from != to) changes += "$name：${from ?: "未配置"} → ${to ?: "未配置"}"
            }
            compare(incoming.companionName, settingsRepository.settings.first().baseUrl, incoming.baseUrl)
            (data.optJSONArray("agents") ?: JSONArray()).mapObjects(::agentFromJson).filter { it.id != PRIMARY_AGENT_ID }
                .forEach { compare(it.name, existingAgents[it.id]?.baseUrl, it.baseUrl) }
            return BackupPreview(
                changedServices = changes,
                createdAt = manifest.getString("createdAt"),
                entries = data.getJSONArray("entries").length(),
                states = data.getJSONArray("dailyStates").length(),
                calendarItems = data.getJSONArray("calendarItems").length(),
                chatMessages = data.getJSONArray("chatMessages").length(),
                attachments = data.getJSONArray("attachmentFiles").length(),
                agents = data.optJSONArray("agents")?.length() ?: 1,
                conversations = data.optJSONArray("conversations")?.length() ?: 1,
                agentMemories = data.optJSONArray("agentMemories")?.length() ?: 0,
            )
        }
    }

    private data class Snapshot(
        val entries: List<EntryEntity>,
        val periods: List<com.jingjing.xinyu.data.local.JournalPeriodEntity>,
        val states: List<DailyStateEntity>,
        val calendar: List<CalendarItemEntity>,
        val chats: List<ChatMessageEntity>,
        val agents: List<AgentEntity>,
        val conversations: List<ConversationEntity>,
        val members: List<ConversationMemberEntity>,
        val sessions: List<AutonomousSessionEntity>,
        val attachments: List<AttachmentEntity>,
        val actions: List<AiActionLogEntity>,
        val memories: List<AgentMemoryEntity>,
    ) {
        fun toJson(files: List<AttachmentFile>): JSONObject = JSONObject()
            .put("journalPeriods", JSONArray().apply {
                periods.forEach { put(JSONObject().put("end", it.endDate).put("weekly", it.weekly)) }
            })
            .put("entries", JSONArray().apply { entries.forEach { put(it.toJson()) } })
            .put("dailyStates", JSONArray().apply { states.forEach { put(it.toJson()) } })
            .put("calendarItems", JSONArray().apply { calendar.forEach { put(it.toJson()) } })
            .put("chatMessages", JSONArray().apply { chats.forEach { put(it.toJson()) } })
            .put("agents", JSONArray().apply { agents.forEach { put(it.toJson()) } })
            .put("conversations", JSONArray().apply { conversations.forEach { put(it.toJson()) } })
            .put("conversationMembers", JSONArray().apply { members.forEach { put(it.toJson()) } })
            .put("autonomousSessions", JSONArray().apply { sessions.forEach { put(it.toJson()) } })
            .put("attachments", JSONArray().apply { attachments.forEach { put(it.toJson()) } })
            .put("aiActions", JSONArray().apply { actions.forEach { put(it.toJson()) } })
            .put("agentMemories", JSONArray().apply { memories.forEach { put(it.toJson()) } })
            .put("attachmentFiles", JSONArray().apply {
                files.forEach { put(JSONObject().put("originalPath", it.originalPath).put("archiveName", it.archiveName)) }
            })
    }

    private data class AttachmentFile(val originalPath: String, val archiveName: String, val file: File)
    private data class FileDescriptor(val name: String, val size: Long, val sha256: String)

    private companion object {
        const val FORMAT_VERSION = 4
        const val MANIFEST_FILE = "manifest.json"
        const val DATA_FILE = "data.json"
        const val SETTINGS_FILE = "settings.json"
        const val KEEP_PRE_RESTORE_SNAPSHOTS = 3
    }
}

private fun ZipOutputStream.putBytes(name: String, bytes: ByteArray) {
    putNextEntry(ZipEntry(name))
    write(bytes)
    closeEntry()
}

private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
    .digest(bytes).joinToString("") { "%02x".format(it) }

private fun sha256(file: File): String = file.inputStream().use(::sha256)

private fun sha256(input: java.io.InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        digest.update(buffer, 0, count)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private inline fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> = buildList {
    for (index in 0 until length()) add(transform(getJSONObject(index)))
}

private fun EntryEntity.toJson() = JSONObject().put("id", id).put("kind", kind).put("title", title).put("documentJson", documentJson).put("plainText", plainText).put("logicalDate", logicalDate).put("updatedAt", updatedAt).put("origin", origin).put("tagsJson", tagsJson).put("revision", revision).put("isAiDraft", isAiDraft).put("attachmentPathsJson", attachmentPathsJson)
private fun entryFromJson(o: JSONObject) = EntryEntity(o.getString("id"), o.getString("kind"), o.getString("title"), o.getString("documentJson"), o.getString("plainText"), o.getString("logicalDate"), o.getString("updatedAt"), o.getString("tagsJson"), o.getInt("revision"), o.getBoolean("isAiDraft"), o.getString("attachmentPathsJson"), o.optString("origin", "USER"))
private fun DailyStateEntity.toJson() = JSONObject().put("date", date).put("mood", mood).put("energy", energy).put("stress", stress).put("social", social).put("sleep", sleep).put("source", source).put("confidence", confidence ?: JSONObject.NULL).put("note", note)
private fun stateFromJson(o: JSONObject) = DailyStateEntity(o.getString("date"), o.getInt("mood"), o.getInt("energy"), o.getInt("stress"), o.getInt("social"), o.getInt("sleep"), o.getString("source"), if (o.isNull("confidence")) null else o.getDouble("confidence").toFloat(), o.optString("note"))
private fun CalendarItemEntity.toJson() = JSONObject().put("id", id).put("title", title).put("startsAt", startsAt).put("durationMinutes", durationMinutes).put("accent", accent).put("isCompleted", isCompleted)
private fun calendarFromJson(o: JSONObject) = CalendarItemEntity(o.getString("id"), o.getString("title"), o.getString("startsAt"), o.getInt("durationMinutes"), o.getLong("accent"), o.getBoolean("isCompleted"))
private fun ChatMessageEntity.toJson() = JSONObject()
    .put("id", id).put("speaker", speaker).put("text", text).put("createdAt", createdAt)
    .put("attachmentPathsJson", attachmentPathsJson).put("status", status)
    .put("conversationId", conversationId).put("senderKind", senderKind)
    .put("agentId", agentId ?: JSONObject.NULL).put("sessionId", sessionId ?: JSONObject.NULL)
    .put("mentionsUser", mentionsUser).put("readAt", readAt ?: JSONObject.NULL)
    .put("userParticipated", userParticipated)

private fun chatFromJson(o: JSONObject): ChatMessageEntity {
    val speaker = o.getString("speaker")
    val isLegacyCompanion = speaker == "COMPANION"
    return ChatMessageEntity(
        id = o.getString("id"),
        speaker = speaker,
        text = o.getString("text"),
        createdAt = o.getString("createdAt"),
        attachmentPathsJson = o.getString("attachmentPathsJson"),
        status = o.getString("status"),
        conversationId = o.optString("conversationId", PRIMARY_CONVERSATION_ID),
        senderKind = o.optString("senderKind", if (isLegacyCompanion) "AGENT" else "USER"),
        agentId = when {
            o.has("agentId") && !o.isNull("agentId") -> o.getString("agentId")
            isLegacyCompanion -> PRIMARY_AGENT_ID
            else -> null
        },
        sessionId = if (o.has("sessionId") && !o.isNull("sessionId")) o.getString("sessionId") else null,
        mentionsUser = o.optBoolean("mentionsUser", false),
        readAt = if (o.has("readAt") && !o.isNull("readAt")) o.getString("readAt") else null,
        userParticipated = o.optBoolean("userParticipated", true),
    )
}
private fun AgentEntity.toJson() = JSONObject()
    .put("id", id).put("name", name).put("avatarPath", avatarPath).put("provider", provider)
    .put("baseUrl", baseUrl).put("model", model).put("personaPrompt", personaPrompt).put("role", role)
    .put("enabled", enabled).put("createdAt", createdAt).put("updatedAt", updatedAt)
private fun agentFromJson(o: JSONObject) = AgentEntity(
    id = o.getString("id"), name = o.getString("name"), avatarPath = o.optString("avatarPath"),
    provider = o.getString("provider"), baseUrl = o.getString("baseUrl"), model = o.getString("model"),
    personaPrompt = o.getString("personaPrompt"), role = o.getString("role"), enabled = o.optBoolean("enabled", true),
    createdAt = o.getString("createdAt"), updatedAt = o.getString("updatedAt"),
)
private fun ConversationEntity.toJson() = JSONObject()
    .put("id", id).put("type", type).put("title", title).put("backgroundKey", backgroundKey)
    .put("proactiveEnabled", proactiveEnabled).put("minimumSilenceMinutes", minimumSilenceMinutes)
    .put("maxAutonomousMessages", maxAutonomousMessages).put("lastActivityAt", lastActivityAt)
    .put("nextProactiveAt", nextProactiveAt).put("createdAt", createdAt).put("isPinned", isPinned)
private fun conversationFromJson(o: JSONObject) = ConversationEntity(
    id = o.getString("id"), type = o.getString("type"), title = o.getString("title"),
    backgroundKey = o.optString("backgroundKey", "mist-1"), proactiveEnabled = o.optBoolean("proactiveEnabled", false),
    minimumSilenceMinutes = o.optInt("minimumSilenceMinutes", 120).coerceAtLeast(120),
    maxAutonomousMessages = o.optInt("maxAutonomousMessages", 10).coerceIn(1, 20),
    lastActivityAt = o.getString("lastActivityAt"), nextProactiveAt = o.optString("nextProactiveAt", o.getString("lastActivityAt")),
    createdAt = o.getString("createdAt"), isPinned = o.optBoolean("isPinned", false),
)
private fun ConversationMemberEntity.toJson() = JSONObject()
    .put("conversationId", conversationId).put("agentId", agentId).put("sortOrder", sortOrder).put("joinedAt", joinedAt)
private fun memberFromJson(o: JSONObject) = ConversationMemberEntity(
    conversationId = o.getString("conversationId"), agentId = o.getString("agentId"),
    sortOrder = o.optInt("sortOrder", 0), joinedAt = o.getString("joinedAt"),
)
private fun AutonomousSessionEntity.toJson() = JSONObject()
    .put("id", id).put("conversationId", conversationId).put("trigger", trigger).put("maxMessages", maxMessages)
    .put("usedMessages", usedMessages).put("consecutivePasses", consecutivePasses)
    .put("userParticipated", userParticipated).put("status", status).put("startedAt", startedAt)
    .put("endedAt", endedAt ?: JSONObject.NULL)
private fun sessionFromJson(o: JSONObject) = AutonomousSessionEntity(
    id = o.getString("id"), conversationId = o.getString("conversationId"), trigger = o.getString("trigger"),
    maxMessages = o.getInt("maxMessages").coerceIn(1, 20), usedMessages = o.optInt("usedMessages", 0),
    consecutivePasses = o.optInt("consecutivePasses", 0), userParticipated = o.optBoolean("userParticipated", false),
    status = o.getString("status"), startedAt = o.getString("startedAt"),
    endedAt = if (o.has("endedAt") && !o.isNull("endedAt")) o.getString("endedAt") else null,
)
private fun AttachmentEntity.toJson() = JSONObject().put("id", id).put("ownerType", ownerType).put("ownerId", ownerId).put("localPath", localPath).put("mimeType", mimeType).put("displayName", displayName).put("createdAt", createdAt).put("sortOrder", sortOrder)
private fun attachmentFromJson(o: JSONObject) = AttachmentEntity(o.getString("id"), o.getString("ownerType"), o.getString("ownerId"), o.getString("localPath"), o.getString("mimeType"), o.getString("displayName"), o.getString("createdAt"), o.getInt("sortOrder"))
private fun AiActionLogEntity.toJson() = JSONObject().put("id", id).put("callId", callId).put("toolName", toolName).put("reason", reason).put("targetId", targetId ?: JSONObject.NULL).put("beforeJson", beforeJson ?: JSONObject.NULL).put("afterJson", afterJson ?: JSONObject.NULL).put("status", status).put("createdAt", createdAt).put("undoneAt", undoneAt ?: JSONObject.NULL)
private fun actionFromJson(o: JSONObject) = AiActionLogEntity(o.getString("id"), o.getString("callId"), o.getString("toolName"), o.getString("reason"), if (o.isNull("targetId")) null else o.getString("targetId"), if (o.isNull("beforeJson")) null else o.getString("beforeJson"), if (o.isNull("afterJson")) null else o.getString("afterJson"), o.getString("status"), o.getString("createdAt"), if (o.isNull("undoneAt")) null else o.getString("undoneAt"))
private fun AgentMemoryEntity.toJson() = JSONObject()
    .put("id", id).put("agentId", agentId).put("content", content).put("category", category)
    .put("importance", importance).put("source", source).put("createdAt", createdAt).put("updatedAt", updatedAt)
private fun agentMemoryFromJson(o: JSONObject) = AgentMemoryEntity(
    id = o.getString("id"), agentId = o.getString("agentId"), content = o.getString("content"),
    category = o.optString("category", "OTHER"), importance = o.optInt("importance", 3).coerceIn(1, 5),
    source = o.optString("source", "AGENT"), createdAt = o.getString("createdAt"), updatedAt = o.getString("updatedAt"),
)

private fun settingsToJson(value: AppSettings): JSONObject = JSONObject()
    .put("userName", value.userName).put("userAvatarPath", value.userAvatarPath)
    .put("companionName", value.companionName).put("companionAvatarPath", value.companionAvatarPath).put("companionMode", value.companionMode.name)
    .put("themePreference", value.themePreference.name)
    .put("provider", value.provider.name).put("baseUrl", value.baseUrl).put("model", value.model)
    .put("careFrequency", value.careFrequency).put("quietHoursEnabled", value.quietHoursEnabled)
    .put("quietStart", value.quietStart).put("quietEnd", value.quietEnd)
    .put("journalFrequency", value.journalFrequency.name)
    .put("journalGenerationEnabled", value.journalFrequency != com.jingjing.xinyu.data.settings.JournalFrequency.OFF)
    .put("proactiveChatEnabled", value.proactiveChatEnabled)
    .put("adaptiveProactiveEnabled", value.adaptiveProactiveEnabled)
    .put("wallpaperPreferencesJson", value.wallpaperPreferencesJson)
    .put("proactiveMinimumIntervalMinutes", value.proactiveMinimumIntervalMinutes)
    .put("proactiveMaxMessages", value.proactiveMaxMessages)
    .put("chatRecallContextRadius", value.chatRecallContextRadius)
    .put("aiContextCharacters", value.aiContextCharacters)
    .put("aiRecentDays", value.aiRecentDays)
    .put("chatReplyPreferencesJson", value.chatReplyPreferencesJson)
    .put("proactiveWifiOnly", value.proactiveWifiOnly).put("proactiveChargingOnly", value.proactiveChargingOnly)
    .put("customAgentTemplatesJson", value.customAgentTemplatesJson)
    .put("systemPrompt", value.systemPrompt)

private fun settingsFromJson(o: JSONObject): AppSettings = AppSettings(
    userName = o.optString("userName", "井井"), userAvatarPath = o.optString("userAvatarPath"),
    companionName = o.optString("companionName", "秋叶"), companionAvatarPath = o.optString("companionAvatarPath"),
    companionMode = runCatching { com.jingjing.xinyu.data.settings.CompanionMode.valueOf(o.optString("companionMode")) }.getOrDefault(com.jingjing.xinyu.data.settings.CompanionMode.RESTRAINED),
    themePreference = runCatching { com.jingjing.xinyu.data.settings.ThemePreference.valueOf(o.optString("themePreference")) }.getOrDefault(com.jingjing.xinyu.data.settings.ThemePreference.SYSTEM),
    provider = runCatching { AiProvider.valueOf(o.optString("provider")) }.getOrDefault(AiProvider.OPENAI),
    baseUrl = o.optString("baseUrl", AiProvider.OPENAI.defaultBaseUrl), model = o.optString("model", AiProvider.OPENAI.defaultModel),
    careFrequency = o.optInt("careFrequency", 2), quietHoursEnabled = o.optBoolean("quietHoursEnabled", true),
    quietStart = o.optString("quietStart", "01:00"), quietEnd = o.optString("quietEnd", "11:00"),
    journalFrequency = com.jingjing.xinyu.data.settings.JournalFrequency.fromStored(
        o.optString("journalFrequency").takeIf(String::isNotBlank),
        if (o.has("journalGenerationEnabled")) o.optBoolean("journalGenerationEnabled", true) else null,
    ),
    proactiveChatEnabled = o.optBoolean("proactiveChatEnabled", false),
    adaptiveProactiveEnabled = o.optBoolean("adaptiveProactiveEnabled", true),
    wallpaperPreferencesJson = o.optString("wallpaperPreferencesJson", "{}"),
    proactiveMinimumIntervalMinutes = o.optInt("proactiveMinimumIntervalMinutes", 120).coerceAtLeast(120),
    proactiveMaxMessages = o.optInt("proactiveMaxMessages", 10).coerceIn(1, 20),
    chatRecallContextRadius = o.optInt("chatRecallContextRadius", 5).coerceIn(2, 12),
    aiContextCharacters = o.optInt("aiContextCharacters", 12_000).coerceIn(6_000, 60_000),
    aiRecentDays = o.optInt("aiRecentDays", 14).coerceIn(3, 60),
    chatReplyPreferencesJson = o.optString("chatReplyPreferencesJson", "{}"),
    proactiveWifiOnly = o.optBoolean("proactiveWifiOnly", false),
    proactiveChargingOnly = o.optBoolean("proactiveChargingOnly", false),
    customAgentTemplatesJson = o.optString("customAgentTemplatesJson", "[]"),
    systemPrompt = o.optString("systemPrompt", com.jingjing.xinyu.data.settings.DEFAULT_COMPANION_PROMPT),
)

private fun remapPathArray(value: String, pathMap: Map<String, String>): String {
    val source = runCatching { JSONArray(value) }.getOrDefault(JSONArray())
    return JSONArray().apply {
        for (index in 0 until source.length()) {
            val old = source.getString(index)
            put(pathMap[old] ?: old)
        }
    }.toString()
}

private fun remapSnapshot(value: String?, paths: Map<String, String>): String? {
    if (value == null) return null
    val source = runCatching { JSONObject(value) }.getOrNull() ?: return value
    if (source.has("documentJson")) {
        val document = RichDocumentCodec.decode(source.getString("documentJson"), source.optString("plainText"))
        source.put("documentJson", RichDocumentCodec.encode(document.copy(
            blocks = document.blocks.map { it.copy(imagePath = it.imagePath?.let { path -> paths[path] ?: path }) },
        )))
    }
    return source.toString()
}
