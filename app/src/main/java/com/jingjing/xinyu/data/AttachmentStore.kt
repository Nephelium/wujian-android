package com.jingjing.xinyu.data

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class SavedAttachment(
    val path: String,
    val mimeType: String,
    val displayName: String,
)

class AttachmentStore(private val context: Context) {
    suspend fun copyFromUri(uri: Uri, group: String): SavedAttachment = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        require(mimeType.startsWith("image/")) { "只支持图片附件" }
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
        val safeGroup = group.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val folder = File(context.filesDir, "attachments/$safeGroup").apply { mkdirs() }
        val target = File(folder, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri).use { source ->
            requireNotNull(source) { "无法读取所选图片" }
            target.outputStream().use { destination -> source.copyTo(destination) }
        }
        SavedAttachment(
            path = target.absolutePath,
            mimeType = mimeType,
            displayName = target.name,
        )
    }
}
