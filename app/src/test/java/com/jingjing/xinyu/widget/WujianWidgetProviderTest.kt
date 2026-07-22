package com.jingjing.xinyu.widget

import com.jingjing.xinyu.domain.model.CalendarItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class WujianWidgetProviderTest {
    private val now = LocalDateTime.of(2026, 7, 19, 14, 0)

    @Test
    fun `widget labels tomorrow schedule compactly`() {
        val item = CalendarItem(
            id = "event",
            title = "整理声学分析图",
            startsAt = LocalDateTime.of(2026, 7, 20, 15, 0),
            accent = 0xFF747BA8,
        )

        assertEquals("明天 15:00 · 整理声学分析图", formatWidgetSchedule(item, now))
    }

    @Test
    fun `widget has a calm empty state`() {
        assertEquals("接下来没有日程", formatWidgetSchedule(null, now))
    }

    @Test
    fun `three or fewer schedules keep completed items visible`() {
        val items = listOf(
            schedule("done", 15, true),
            schedule("next", 16, false),
            schedule("later", 17, false),
        )

        assertEquals(listOf("done", "next", "later"), selectWidgetSchedules(items, now.toLocalDate()).map { it.id })
    }

    @Test
    fun `more than three schedules skip completed items and show next unfinished`() {
        val items = listOf(
            schedule("done", 15, true),
            schedule("first", 16, false),
            schedule("second", 17, false),
            schedule("third", 18, false),
            schedule("fourth", 19, false),
        )

        assertEquals(listOf("first", "second", "third"), selectWidgetSchedules(items, now.toLocalDate()).map { it.id })
    }

    @Test
    fun `compact provider becomes expanded when resized to four columns`() {
        assertEquals(false, shouldUseExpandedWidgetLayout(compactProvider = true, minWidthDp = 180))
        assertEquals(true, shouldUseExpandedWidgetLayout(compactProvider = true, minWidthDp = 250))
        assertEquals(true, shouldUseExpandedWidgetLayout(compactProvider = false, minWidthDp = 180))
    }

    private fun schedule(id: String, hour: Int, completed: Boolean) = CalendarItem(
        id = id,
        title = id,
        startsAt = now.withHour(hour),
        accent = 0xFF747BA8,
        isCompleted = completed,
    )
}
