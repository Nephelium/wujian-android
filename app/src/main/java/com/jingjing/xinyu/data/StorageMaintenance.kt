package com.jingjing.xinyu.data

import android.content.Context
import com.jingjing.xinyu.data.local.WujianDatabase
import com.jingjing.xinyu.data.settings.SettingsRepository
import com.jingjing.xinyu.data.settings.WallpaperPreferencesCodec
import com.jingjing.xinyu.domain.model.OrphanFilePolicy
import com.jingjing.xinyu.domain.model.StoredFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

data class OrphanScan(val files: List<StoredFile>) {
    val totalBytes: Long get() = files.sumOf { it.sizeBytes }
}

/** Finds and removes images under `files/attachments` that nothing in the app refers to any more. */
class StorageMaintenance(
    private val context: Context,
    private val database: WujianDatabase,
    private val settingsRepository: SettingsRepository,
) {
    private val root: File get() = File(context.filesDir, "attachments")

    suspend fun scan(nowMillis: Long = System.currentTimeMillis()): OrphanScan = withContext(Dispatchers.IO) {
        OrphanScan(OrphanFilePolicy.orphans(listFiles(), referencedPaths(), nowMillis))
    }

    /** Re-checks references at deletion time so anything saved after the scan is kept. */
    suspend fun delete(scan: OrphanScan, nowMillis: Long = System.currentTimeMillis()): Int = withContext(Dispatchers.IO) {
        val stillOrphaned = OrphanFilePolicy.orphans(scan.files, referencedPaths(), nowMillis)
        val rootPath = root.canonicalPath + File.separator
        var deleted = 0
        stillOrphaned.forEach { stored ->
            val file = File(stored.path)
            if (file.canonicalPath.startsWith(rootPath) && file.isFile && file.delete()) deleted++
        }
        root.walkBottomUp().filter { it.isDirectory && it != root && it.list().isNullOrEmpty() }.forEach { it.delete() }
        deleted
    }

    private fun listFiles(): List<StoredFile> = root.walkTopDown()
        .filter { it.isFile }
        .map { StoredFile(it.absolutePath, it.length(), it.lastModified()) }
        .toList()

    private suspend fun referencedPaths(): Set<String> {
        val settings = settingsRepository.settings.first()
        return buildSet {
            database.attachmentDao().getAll().forEach { add(it.localPath) }
            database.entryDao().getAll().forEach { entry ->
                addAll(OrphanFilePolicy.pathsFromJsonArray(entry.attachmentPathsJson))
                addAll(OrphanFilePolicy.pathsFromDocument(entry.documentJson))
            }
            database.chatMessageDao().getAll().forEach { addAll(OrphanFilePolicy.pathsFromJsonArray(it.attachmentPathsJson)) }
            database.agentDao().getAll().forEach { add(it.avatarPath) }
            database.aiActionLogDao().getAll().forEach { log ->
                addAll(OrphanFilePolicy.pathsFromActionSnapshot(log.beforeJson))
                addAll(OrphanFilePolicy.pathsFromActionSnapshot(log.afterJson))
            }
            add(settings.userAvatarPath)
            add(settings.companionAvatarPath)
            WallpaperPreferencesCodec.decode(settings.wallpaperPreferencesJson).library.forEach { add(it.path) }
        }.filterTo(HashSet()) { it.isNotBlank() }
    }
}
