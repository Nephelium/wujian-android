package com.jingjing.xinyu.widget

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.data.settings.ThemePreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import java.io.File

class WidgetComposerVisualTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun threeEntryPointsInBothThemesKeepDraftsOnRecreation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val settings = (context.applicationContext as WujianApplication).container.settingsRepository
        val original = runBlocking { settings.settings.first() }
        val folder = File(context.filesDir, "qa-widgets").apply { mkdirs() }
        try {
            for (dark in listOf(false, true)) for (mode in listOf("note", "event", "chat")) {
                runBlocking { settings.update { it.copy(themePreference = if (dark) ThemePreference.DARK else ThemePreference.LIGHT) } }
                ActivityScenario.launch<WidgetComposerActivity>(Intent(context, WidgetComposerActivity::class.java)
                    .putExtra(WidgetComposerActivity.EXTRA_MODE, mode)).use { scenario ->
                    compose.onNodeWithText("关闭").assertExists()
                    compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("小组件草稿验证")
                    scenario.recreate()
                    compose.onNodeWithText("小组件草稿验证").assertExists()
                    Espresso.closeSoftKeyboard()
                    compose.mainClock.advanceTimeBy(700)
                    compose.waitForIdle()
                    val bitmap = instrumentation.uiAutomation.takeScreenshot()
                    File(folder, "composer-$mode-${if (dark) "dark" else "light"}.png").outputStream()
                        .use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        } finally { runBlocking { settings.replace(original) } }
    }
}
