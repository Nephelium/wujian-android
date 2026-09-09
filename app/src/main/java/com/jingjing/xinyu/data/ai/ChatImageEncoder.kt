package com.jingjing.xinyu.data.ai

import android.graphics.Bitmap
import android.util.LruCache
import com.jingjing.xinyu.data.decodeSampledBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/** Request images are oriented JPEGs; originals remain intact for viewing and backups. */
internal object ChatImageEncoder {
    private val cache = object : LruCache<String, String>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: String) = value.length
    }

    fun dataUrl(path: String, required: Boolean): String? {
        val file = File(path)
        if (!file.isFile) {
            check(!required) { "图片文件已不可用，请重新选择图片；原消息仍保留在会话里" }
            return null
        }
        val key = "$path:${file.length()}:${file.lastModified()}"
        cache.get(key)?.let { return it }
        val bitmap = decodeSampledBitmap(path, 1600)
        if (bitmap == null) {
            check(!required) { "无法解码这张图片，请选择 JPEG、PNG 或 WebP 图片" }
            return null
        }
        return try {
            val output = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)) { "图片压缩失败" }
            check(output.size() <= 4 * 1024 * 1024) { "图片仍然过大，请裁剪后重试" }
            ("data:image/jpeg;base64," + Base64.getEncoder().encodeToString(output.toByteArray())).also { cache.put(key, it) }
        } finally {
            bitmap.recycle()
        }
    }
}
