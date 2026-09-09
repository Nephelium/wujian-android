package com.jingjing.xinyu.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jingjing.xinyu.data.settings.*
import com.jingjing.xinyu.domain.model.CalendarItem
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class WidgetVisualTest {
    @Test fun renderActualRemoteViewsAtBothSizesAndThemes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val folder = File(context.filesDir, "qa-widgets").apply { mkdirs() }
        val events = listOf(
            CalendarItem("qa-1", "读一点喜欢的书", LocalDateTime.now().withHour(17), durationMinutes = 30, accent = 0xFF586C94),
            CalendarItem("qa-2", "晚间散步", LocalDateTime.now().withHour(20), durationMinutes = 40, accent = 0xFF586C94),
        )
        for (dark in listOf(false, true)) for (expanded in listOf(false, true)) {
            val width = if (expanded) 340 else 164
            val height = if (expanded) 180 else 164
            val settings = AppSettings(themePreference = if (dark) ThemePreference.DARK else ThemePreference.LIGHT)
            val views = buildRemoteViews(context, 500, events, "秋叶", !expanded, expanded, width, height, settings)
            instrumentation.runOnMainSync {
                val view = views.apply(context, FrameLayout(context))
                val w = (width * context.resources.displayMetrics.density).toInt()
                val h = (height * context.resources.displayMetrics.density).toInt()
                view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, w, h)
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                File(folder, "widget-${if (expanded) "wide" else "compact"}-${if (dark) "dark" else "light"}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
        }
    }
}
