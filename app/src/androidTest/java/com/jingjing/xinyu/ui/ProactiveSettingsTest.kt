package com.jingjing.xinyu.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.jingjing.xinyu.MainActivity
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.settings.ThemePreference
import com.jingjing.xinyu.domain.chat.ChatTraceKind
import com.jingjing.xinyu.domain.chat.PRIMARY_CONVERSATION_ID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File
import android.app.Notification
import android.content.Intent
import com.jingjing.xinyu.domain.chat.*
import com.jingjing.xinyu.worker.ProactiveChatNotifier
import java.time.LocalDateTime
import java.util.UUID
import org.junit.Assert.*

class ProactiveSettingsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun diagnosticsAndTryButtonRemainReadableAcrossThemesAndRecreation() {
        val container = (compose.activity.application as WujianApplication).container
        val original = runBlocking { container.settingsRepository.settings.first() }
        try {
            runBlocking { container.settingsRepository.update { it.copy(themePreference = ThemePreference.LIGHT) } }
            compose.waitUntil(10000) { compose.onAllNodesWithText("陪伴").fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodesWithText("陪伴").onLast().performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithContentDescription("打开会话：秋叶").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("打开会话：秋叶").performClick()
            compose.onNodeWithContentDescription("会话设置").performClick()
            compose.onNodeWithText("现在试一次").performScrollTo().assertIsEnabled()
            screenshot("proactive-settings-light")
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("现在试一次").performScrollTo().assertExists()
            container.conversationOrchestrator.diagnostics.record(PRIMARY_CONVERSATION_ID, ChatTraceKind.END, "栖迟")
            container.conversationOrchestrator.diagnostics.record(PRIMARY_CONVERSATION_ID, ChatTraceKind.REPLY, "栗子", 2)
            compose.onNodeWithText("最近调度记录").performClick()
            compose.onNodeWithText("本角色退出本轮", substring = true).assertExists()
            compose.onNodeWithText("发言 2 条", substring = true).assertExists()
            screenshot("proactive-diagnostics-light")
            runBlocking { container.settingsRepository.update { it.copy(themePreference = ThemePreference.DARK) } }
            compose.waitForIdle()
            screenshot("proactive-diagnostics-dark")
        } finally { runBlocking { container.settingsRepository.replace(original) } }
    }

    @Test fun privateNotificationOpensItsOwnGroupWithExistingActivity() {
        val activity = compose.activity
        val scenarioIntent = Intent(activity.intent)
        val container = (activity.application as WujianApplication).container
        compose.waitUntil(10000) { compose.onAllNodesWithText("陪伴").fetchSemanticsNodes().isNotEmpty() }
        val now = LocalDateTime.now()
        val conversation = Conversation("notification-${UUID.randomUUID()}", ConversationType.GROUP,
            "通知定位验收", "", false, 120, 6, now, now.plusHours(2), now)
        runBlocking { container.repository.saveConversation(conversation, listOf(PRIMARY_AGENT_ID)) }
        val message = ConversationMessage("notice", conversation.id, SenderKind.AGENT, PRIMARY_AGENT_ID,
            "仅用于通知预览的离线文字", now)
        val notification = ProactiveChatNotifier.buildNotification(compose.activity, conversation, message)
        assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)
        assertEquals(message.text, notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertFalse(notification.publicVersion.extras.toString().contains(message.text))
        try {
            notification.contentIntent.send()
            compose.waitUntil(5000) { compose.onAllNodesWithText(conversation.title).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("会话设置").performClick()
            compose.onNodeWithText("现在试一次").performScrollTo().assertIsEnabled()
            screenshot("notification-current")
        } finally {
            // MainActivity correctly calls setIntent in onNewIntent. ActivityScenario matches its
            // launch intent when tracking destruction, so restore that fixture after assertions.
            InstrumentationRegistry.getInstrumentation().runOnMainSync { activity.intent = scenarioIntent }
        }
    }

    private fun screenshot(name: String) {
        compose.mainClock.advanceTimeBy(700)
        compose.waitForIdle()
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val folder = File(compose.activity.filesDir, "qa-ui").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
