package com.jingjing.xinyu.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.jingjing.xinyu.MainActivity
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.settings.ThemePreference
import com.jingjing.xinyu.domain.model.DailyState
import com.jingjing.xinyu.domain.model.StateSource
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import com.jingjing.xinyu.domain.time.logicalDate

class PaperlightJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val container get() = (compose.activity.application as WujianApplication).container
    private fun screenshot(name: String) {
        compose.mainClock.advanceTimeBy(700)
        compose.waitForIdle()
        val folder = File(compose.activity.filesDir, "qa-ui").apply { mkdirs() }
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        File(folder, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun tab(name: String) = compose.onAllNodesWithText(name, useUnmergedTree = true).onLast().performClick()

    @Test fun selectedDateAndEditedEventSurviveCalendarDialogRecreation() {
        val selected = logicalDate(LocalDateTime.now()).withDayOfMonth(15)
        val title = "calendar-" + UUID.randomUUID()
        tab("日历")
        compose.onNodeWithContentDescription("${selected.monthValue}月15日，", substring = true).performScrollTo().performClick()
        compose.onNodeWithContentDescription("新建日程").performScrollTo().performClick()
        compose.onNodeWithText(selected.toString()).assertExists()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(title)
        compose.onNodeWithText("保存").performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithText("添加接下来").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText("日程已保存").fetchSemanticsNodes().isEmpty() &&
                compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        val id = runBlocking { container.repository.calendarItems.first().single { it.title == title }.id }
        compose.onNodeWithText(title).performScrollTo().performClick()
        compose.onNodeWithText("修改接下来").assertExists()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("$title-updated")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("修改接下来").assertExists()
        compose.onNodeWithText("保存").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("$title-updated").fetchSemanticsNodes().isNotEmpty() &&
            compose.onAllNodesWithText("修改接下来").fetchSemanticsNodes().isEmpty() }
        val event = runBlocking { container.repository.calendarItems.first().single { it.title.startsWith(title) } }
        assertEquals(id, event.id)
        assertEquals(selected, event.startsAt.toLocalDate())
    }

    @Test fun settingsDraftSurvivesWallpaperNavigationAndCanBeDiscarded() {
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNode(hasText("你的称呼") and hasSetTextAction()).performScrollTo().performTextReplacement("草稿测试")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("挑一页风景 →").performScrollTo().performClick()
        Espresso.pressBack()
        compose.onNodeWithText("草稿测试").performScrollTo().assertExists()
        Espresso.pressBack()
        compose.onNodeWithText("放弃修改").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNode(hasText("你的称呼") and hasSetTextAction()).performScrollTo()
        compose.onNodeWithText("草稿测试").assertDoesNotExist()
    }

    @Test fun largeDraftRoundTripsThroughSmallSavedState() {
        val directory = compose.activity.filesDir
        val id = UUID.randomUUID().toString()
        val recovery = com.jingjing.xinyu.ui.entries.EditorRecovery(directory, id) { fail(it) }
        val body = "较长的中文草稿".repeat(80000)
        val marker = requireNotNull(recovery.save("document", body))
        assertTrue(marker.length < 100)
        assertEquals(body, com.jingjing.xinyu.ui.entries.EditorRecovery(directory, id) { fail(it) }.restore("document", marker))
        assertEquals("小标题", recovery.save("title", "小标题"))
        recovery.clear()
    }

    @Test fun galleryEmptySearchCanReturnToAllEntries() {
        tab("记录")
        compose.onNodeWithText("小画廊").performClick().assertIsSelected()
        compose.onNode(hasText("备忘") and isSelectable()).performClick().assertIsSelected()
        compose.onNode(hasSetTextAction()).performTextInput(UUID.randomUUID().toString())
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("清除筛选条件").performClick()
        compose.onNodeWithText("全部").assertIsSelected()
        compose.onNodeWithText("小画廊").assertIsSelected()
        compose.onNodeWithText("没有符合当前条件的记录").assertDoesNotExist()
    }

    @Test fun navigationThemesWallpaperAndDraftRecreation() {
        val original = runBlocking { container.settingsRepository.settings.first() }
        runBlocking {
            container.settingsRepository.update { it.copy(themePreference = ThemePreference.LIGHT) }
            val today = LocalDate.now()
            (1..today.dayOfMonth).forEach { day ->
                container.repository.saveDailyState(DailyState(today.withDayOfMonth(day), (day % 7) - 3, day % 6, (day + 2) % 6,
                    (day + 3) % 6, 3, StateSource.SELF, note = "界面验证用样例"))
            }
        }
        try {
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("设置").fetchSemanticsNodes().isNotEmpty() }
            screenshot("home-light")
            compose.onNodeWithText("界面验证用样例").performScrollTo()
            screenshot("inner-weather-light")
            compose.onNodeWithContentDescription("设置").performScrollTo()
            tab("日历"); screenshot("calendar-light")
            tab("记录"); screenshot("entries-light")
            compose.onNodeWithContentDescription("新建记录").performClick()
            compose.onAllNodesWithText("日记", useUnmergedTree = true).onLast().performClick()
            compose.onNodeWithText("给这条记录一个题目").performTextInput("未保存的纸笺")
            compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("旋转和退出都应保留的正文")
            Espresso.closeSoftKeyboard()
            screenshot("editor-light")
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("未保存的纸笺").assertExists()
            compose.onNodeWithText("旋转和退出都应保留的正文").assertExists()
            compose.onNodeWithContentDescription("返回").performClick()
            compose.onNodeWithText("这页还有未保存的文字").assertExists()
            screenshot("editor-unsaved-dialog")
            compose.onNodeWithText("保存并返回").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithContentDescription("新建记录").fetchSemanticsNodes().isNotEmpty() }
            runBlocking { assertTrue(container.repository.entries.first().any { it.title == "未保存的纸笺" && it.plainText.contains("旋转和退出都应保留的正文") }) }
            compose.waitUntil(10000) { compose.onAllNodesWithText("记录已保存").fetchSemanticsNodes().isEmpty() }
            tab("陪伴"); screenshot("companion-light")
            compose.waitUntil(5000) { compose.onAllNodesWithContentDescription("打开会话：秋叶").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("打开会话：秋叶").performClick()
            screenshot("after-open-conversation")
            compose.waitUntil(5000) { compose.onAllNodesWithText("壁纸").fetchSemanticsNodes().isNotEmpty() }
            screenshot("conversation-light")
            compose.onNodeWithText("壁纸").performClick()
            screenshot("wallpaper-light")
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("雾起时", substring = true))
            compose.onNodeWithText("雾起时", substring = true).performClick()
            compose.onNodeWithText("设为当前会话壁纸").performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("壁纸").fetchSemanticsNodes().isNotEmpty() }
            runBlocking { container.settingsRepository.update { it.copy(themePreference = ThemePreference.DARK) } }
            compose.waitUntil(5000) {
                !androidx.core.view.WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars
            }
            compose.waitUntil(10000) { compose.onAllNodesWithText("风景已更新").fetchSemanticsNodes().isEmpty() }
            screenshot("conversation-dark")
            compose.onNodeWithContentDescription("返回").performClick()
            tab("日历"); screenshot("calendar-dark")
            tab("此刻"); screenshot("home-dark")
            compose.onNodeWithText("界面验证用样例").performScrollTo()
            screenshot("inner-weather-dark")
            compose.onNodeWithContentDescription("设置").performScrollTo()
            compose.onNodeWithContentDescription("设置").performClick()
            screenshot("settings-dark")
        } finally { runBlocking { container.settingsRepository.replace(original) } }
    }
}
