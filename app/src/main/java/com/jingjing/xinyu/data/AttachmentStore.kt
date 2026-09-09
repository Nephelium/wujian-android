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
    suspend fun copyWallpaperFromUri(uri: Uri): SavedAttachment = withContext(Dispatchers.IO) {
        val type = context.contentResolver.getType(uri).orEmpty()
        require(type.isBlank() || type.startsWith("image/")) { "请选择图片文件" }
        val folder = File(context.filesDir, "attachments/wallpapers").apply { mkdirs() }
        val source = File(folder, "import-${UUID.randomUUID()}.tmp")
        val target = File(folder, "${UUID.randomUUID()}.jpg")
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)) { "无法读取图片" }.use { input ->
                source.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 32L * 1024 * 1024) { "图片过大，请选择小于 32 MB 的图片" }
                        output.write(buffer, 0, count)
                    }
                }
            }
            val bitmap = requireNotNull(decodeSampledBitmap(source.absolutePath, 2048)) { "图片无法解码，请换一张图片" }
            try {
                target.outputStream().use { require(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it)) { "图片保存失败" } }
            } finally { bitmap.recycle() }
            SavedAttachment(target.absolutePath, "image/jpeg", target.name)
        } catch (error: Throwable) {
            target.delete()
            throw error
        } finally { source.delete() }
    }

    suspend fun copyFromUri(uri: Uri, group: String): SavedAttachment = withContext(Dispatchers.IO) {
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        require(mimeType.startsWith("image/")) { "只支持图片附件" }
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
        val safeGroup = group.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val folder = File(context.filesDir, "attachments/$safeGroup").apply { mkdirs() }
        val target = File(folder, "${UUID.randomUUID()}.$extension")
        context.contentResolver.openInputStream(uri).use { source ->
            requireNotNull(source) { "无法读取所选图片" }
            try {
                target.outputStream().use { destination ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 32L * 1024 * 1024) { "请选择小于 32 MB 的图片" }
                        destination.write(buffer, 0, count)
                    }
                }
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(target.absolutePath, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "图片无法解码，请选择 JPEG、PNG 或 WebP" }
            } catch (error: Throwable) {
                target.delete()
                throw error
            }
        }
        SavedAttachment(
            path = target.absolutePath,
            mimeType = mimeType,
            displayName = target.name,
        )
    }
}
