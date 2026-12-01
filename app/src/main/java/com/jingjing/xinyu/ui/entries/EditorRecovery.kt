package com.jingjing.xinyu.ui.entries

import android.util.AtomicFile
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** SavedState holds small text inline and only a marker for large values. Each editor owns its files. */
internal class EditorRecovery(files: File, id: String, private val report: (String) -> Unit) {
    private val folder = File(files, "editor-recovery")
    private val session = UUID.fromString(id)
    private val marker = "wujian-draft/$session/"

    private fun storage(field: String) = AtomicFile(File(folder, "$session-$field"))

    fun save(field: String, value: String): String? {
        if (value.length <= 8_192 && !value.startsWith(marker)) return value
        val file = storage(field)
        return try {
            folder.mkdirs()
            val stream = file.startWrite()
            try {
                stream.write(value.toByteArray(Charsets.UTF_8))
                file.finishWrite(stream)
            } catch (error: Exception) {
                file.failWrite(stream)
                throw error
            }
            marker + field
        } catch (error: java.io.IOException) {
            report("设备无法写入长文草稿，请留在编辑页并释放空间")
            if (file.baseFile.isFile) marker + field else null
        }
    }

    fun restore(field: String, saved: String): String? {
        if (saved != marker + field) return saved
        return try {
            storage(field).readFully().toString(Charsets.UTF_8)
        } catch (error: java.io.IOException) {
            report("无法读取本机编辑草稿，请检查存储空间")
            null
        }
    }

    fun fingerprint(value: String): String = android.util.Base64.encodeToString(
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)), android.util.Base64.NO_WRAP,
    )

    fun clear() {
        storage("document").delete()
        storage("title").delete()
    }
}
