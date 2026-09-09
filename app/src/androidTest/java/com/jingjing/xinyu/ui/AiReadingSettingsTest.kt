package com.jingjing.xinyu.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.jingjing.xinyu.MainActivity
import com.jingjing.xinyu.WujianApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File

class AiReadingSettingsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun contextBudgetCanBeSavedAndSurvivesRecreation() {
        val settings = (compose.activity.application as WujianApplication).container.settingsRepository
        val original = runBlocking { settings.settings.first() }
        try {
            compose.waitUntil(10000) { compose.onAllNodesWithContentDescription("设置").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("设置").performClick()
            compose.mainClock.advanceTimeBy(700)
            compose.onNodeWithText("丰富").performScrollTo().performClick()
            compose.onNodeWithText("保存读取设置").performScrollTo().performClick()
            compose.waitUntil(5000) { runBlocking { settings.settings.first().aiContextCharacters == 24000 } }
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("每轮参考文字 · 24000 字符").performScrollTo().assertExists()
            compose.onNodeWithText("保存读取设置").performScrollTo()
            compose.mainClock.advanceTimeBy(700)
            compose.waitForIdle()
            val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            File(compose.activity.filesDir, "qa-reading-settings.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        } finally { runBlocking { settings.replace(original) } }
    }
}
