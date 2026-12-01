package com.jingjing.xinyu.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StoredFile(val path: String, val sizeBytes: Long, val lastModifiedMillis: Long)

/**
 * Decides which app-private images are no longer referenced anywhere. Only files older than the
 * grace period qualify, so images picked into an unsaved editor draft are left alone.
 */
object OrphanFilePolicy {
    const val GRACE_PERIOD_MILLIS: Long = 72L * 60 * 60 * 1000

    fun orphans(files: List<StoredFile>, referencedPaths: Set<String>, nowMillis: Long): List<StoredFile> {
        val referenced = referencedPaths.mapTo(HashSet()) { normalize(it) }
        return files.filter { file ->
            nowMillis - file.lastModifiedMillis >= GRACE_PERIOD_MILLIS && normalize(file.path) !in referenced
        }
    }

    fun normalize(path: String): String = File(path).absoluteFile.normalize().path

    /** Paths stored as a JSON string array (entry and chat attachment columns). */
    fun pathsFromJsonArray(value: String?): List<String> = runCatching {
        val array = JSONArray(value.orEmpty())
        (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
    }.getOrDefault(emptyList())

    /** Image paths inside a rich document JSON. */
    fun pathsFromDocument(documentJson: String?): List<String> =
        if (documentJson.isNullOrBlank()) emptyList() else RichDocumentCodec.decode(documentJson).localImagePaths()

    /** Image paths inside an undo snapshot (`ai_action_logs.beforeJson/afterJson`). */
    fun pathsFromActionSnapshot(snapshot: String?): List<String> {
        if (snapshot.isNullOrBlank()) return emptyList()
        val json = runCatching { JSONObject(snapshot) }.getOrNull() ?: return emptyList()
        return pathsFromDocument(json.optString("documentJson"))
    }
}
