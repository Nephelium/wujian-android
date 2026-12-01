package com.jingjing.xinyu.domain.journal

import com.jingjing.xinyu.data.settings.DEEPSEEK_DEFAULT_MODEL
import com.jingjing.xinyu.data.settings.JournalFrequency
import com.jingjing.xinyu.data.settings.LEGACY_DEEPSEEK_V41_MODEL
import com.jingjing.xinyu.data.settings.migrateLegacyModel
import com.jingjing.xinyu.domain.time.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class JournalScheduleTest {
    @Test fun weekClosesAtFiveOnMonday() {
        // 2026-11-09 is a Monday.
        val beforeClose = JournalSchedulePolicy.lastClosedWeek(LocalDateTime.of(2026, 11, 9, 4, 59))
        assertEquals(JournalPeriod(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1)), beforeClose)
        val afterClose = JournalSchedulePolicy.lastClosedWeek(LocalDateTime.of(2026, 11, 9, 5, 0))
        assertEquals(JournalPeriod(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8)), afterClose)
        assertTrue(afterClose.isWeekly)
        assertEquals("11月2日–11月8日 · AI 周记草稿", afterClose.title())
    }

    @Test fun midWeekStillPointsAtPreviousWeek() {
        val period = JournalSchedulePolicy.lastClosedWeek(LocalDateTime.of(2026, 11, 12, 22, 0))
        assertEquals(LocalDate.of(2026, 11, 2), period.start)
        assertEquals(LocalDate.of(2026, 11, 8), period.end)
    }

    @Test fun dailyBackfillCoversOnlyClosedRecentDaysOldestFirst() {
        val periods = JournalSchedulePolicy.dailyCandidates(LocalDateTime.of(2026, 11, 4, 3, 0))
        assertEquals(JournalSchedulePolicy.DAILY_BACKFILL_DAYS, periods.size)
        assertEquals(LocalDate.of(2026, 10, 27), periods.first().start)
        // At 03:00 the logical day is still 11-03, so 11-02 is the newest closed day.
        assertEquals(LocalDate.of(2026, 11, 2), periods.last().end)
        assertTrue(periods.none { it.isWeekly })
        assertEquals("11月2日 · AI 日记草稿", periods.last().title())
    }

    @Test fun legacySwitchMigratesToFrequency() {
        assertEquals(JournalFrequency.DAILY, JournalFrequency.fromStored(null, null))
        assertEquals(JournalFrequency.DAILY, JournalFrequency.fromStored(null, true))
        assertEquals(JournalFrequency.OFF, JournalFrequency.fromStored(null, false))
        assertEquals(JournalFrequency.WEEKLY, JournalFrequency.fromStored("WEEKLY", true))
        assertEquals(JournalFrequency.DAILY, JournalFrequency.fromStored("UNKNOWN", null))
    }

    @Test fun onlyTheExpiredDefaultModelIsMigrated() {
        assertEquals(DEEPSEEK_DEFAULT_MODEL, migrateLegacyModel(LEGACY_DEEPSEEK_V41_MODEL))
        assertEquals("deepseek-v4-pro", migrateLegacyModel("deepseek-v4-pro"))
        assertEquals("my-custom-model", migrateLegacyModel("my-custom-model"))
    }

    @Test fun quietHoursHandleMidnightAndMalformedValues() {
        assertTrue(QuietHours.isQuiet(true, LocalTime.of(2, 0), "23:00", "07:00"))
        assertFalse(QuietHours.isQuiet(true, LocalTime.of(12, 0), "23:00", "07:00"))
        assertFalse(QuietHours.isQuiet(false, LocalTime.of(2, 0), "23:00", "07:00"))
        assertTrue("malformed values fall back to 01:00–11:00", QuietHours.isQuiet(true, LocalTime.of(3, 0), "bad", "也不对"))
        assertTrue("equal ends mean the whole day", QuietHours.isQuiet(true, LocalTime.NOON, "08:00", "08:00"))
    }
}
