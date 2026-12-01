package com.jingjing.xinyu.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jingjing.xinyu.R
import com.jingjing.xinyu.data.settings.*
import com.jingjing.xinyu.domain.chat.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime
import java.util.Base64
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class VisionInputTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun contentProviderImportSurvivesLossOfOriginalUri() = runBlocking {
        val resolver = context.contentResolver
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "wujian-qa-${UUID.randomUUID()}.png")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
        }
        val uri = requireNotNull(resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        val store = com.jingjing.xinyu.data.AttachmentStore(context)
        val copies = mutableListOf<File>()
        var originalRemoved = false
        try {
            context.resources.openRawResource(R.drawable.wallpaper_mist_lake).use { input ->
                requireNotNull(resolver.openOutputStream(uri)).use { input.copyTo(it) }
            }
            val chat = store.copyFromUri(uri, "qa-chat").also { copies += File(it.path) }
            val wallpaper = store.copyWallpaperFromUri(uri).also { copies += File(it.path) }
            assertEquals("image/jpeg", wallpaper.mimeType)
            // Delete only this test's own provider row; private copies must remain readable.
            resolver.delete(uri, null, null)
            originalRemoved = true
            assertNotNull(ChatImageEncoder.dataUrl(chat.path, true))
            val bitmap = BitmapFactory.decodeFile(wallpaper.path)
            assertNotNull(bitmap)
            assertTrue(maxOf(bitmap.width, bitmap.height) <= 2048)
            bitmap.recycle()
        } finally {
            if (!originalRemoved) resolver.delete(uri, null, null)
            copies.forEach { it.delete() }
        }
    }

    @Test fun orientationSizeAndMissingImageAreHandled() {
        val file = File(context.cacheDir, "vision-${UUID.randomUUID()}.jpg")
        val bitmap = Bitmap.createBitmap(2400, 1200, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFFABCDEF.toInt())
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()); saveAttributes() }
        val url = ChatImageEncoder.dataUrl(file.path, true)!!
        assertTrue(url.startsWith("data:image/jpeg;base64,"))
        val data = Base64.getDecoder().decode(url.substringAfter(','))
        val decoded = BitmapFactory.decodeByteArray(data, 0, data.size)
        assertTrue(decoded.height > decoded.width)
        assertTrue(decoded.height <= 1600)
        assertTrue(data.size < 4 * 1024 * 1024)
        decoded.recycle()
        assertNull(ChatImageEncoder.dataUrl("${file.path}.missing", false))
        assertThrows(IllegalStateException::class.java) { ChatImageEncoder.dataUrl("${file.path}.missing", true) }
    }

    /** Optional live check reads a runtime-only key; nothing sensitive is compiled or printed. */
    @Test fun liveV41VisionThroughActualAndroidTransport() = runBlocking {
        org.junit.Assume.assumeTrue("需要显式提供在线测试参数", InstrumentationRegistry.getArguments().getString("liveVision") == "true")
        val keyFile = File(context.filesDir, "qa-runtime-deepseek.txt")
        try {
            val key = ApiKeyImport.deepSeekKey(keyFile.readText())
            val image = File(context.cacheDir, "qa-mist-lake.png")
            context.resources.openRawResource(R.drawable.wallpaper_mist_lake).use { input -> image.outputStream().use { input.copyTo(it) } }
            val history = listOf(ConversationMessage("qa-vision", PRIMARY_CONVERSATION_ID, SenderKind.USER, null,
                "用一句中文客观描述这张图片。", LocalDateTime.now(), listOf(image.path), userParticipated = true))
            val config = AgentRuntimeConfig(PRIMARY_AGENT_ID, "秋叶", AiProvider.DEEPSEEK, AiProvider.DEEPSEEK.defaultBaseUrl,
                DEEPSEEK_DEFAULT_MODEL, "请仅描述实际可见的图像。", false, false, false)
            val result = OpenAiCompatibleClient().completeAgent(config, key, history, emptyMap(), "测试用户")
            assertTrue(result.text.isNotBlank())
            assertTrue(result.text, listOf("湖", "山", "水", "雾").any(result.text::contains))
            File(context.filesDir, "qa-live-vision.json").writeText(JSONObject()
                .put("modelRequested", config.model).put("response", result.text)
                .put("promptTokens", result.usage.promptTokens).put("cachedTokens", result.usage.cachedTokens).toString(2))
        } finally { keyFile.delete() }
    }
}
