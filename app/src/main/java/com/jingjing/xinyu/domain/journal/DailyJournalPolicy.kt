package com.jingjing.xinyu.domain.journal

import com.jingjing.xinyu.domain.time.logicalDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * Returns the oldest closed logical day that still needs a journal draft.
 * A logical day closes at 05:00 local time.
 */
fun nextPendingJournalDate(
    now: LocalDateTime,
    lastCompletedDate: LocalDate?,
): LocalDate? {
    val latestClosedDate = logicalDate(now).minusDays(1)
    val candidate = lastCompletedDate?.plusDays(1) ?: latestClosedDate
    return candidate.takeIf { !it.isAfter(latestClosedDate) }
}

/** An inclusive range of logical days covered by one AI journal draft. */
data class JournalPeriod(val start: LocalDate, val end: LocalDate) {
    init {
        require(!end.isBefore(start)) { "journal period end must not precede start" }
    }

    val isWeekly: Boolean get() = start != end

    fun title(): String {
        val format = DateTimeFormatter.ofPattern("M月d日")
        return if (isWeekly) "${start.format(format)}–${end.format(format)} · AI 周记草稿"
        else "${start.format(format)} · AI 日记草稿"
    }
}

object JournalSchedulePolicy {
    /** Missed days older than this are not back-filled; a stale week of drafts helps nobody. */
    const val DAILY_BACKFILL_DAYS = 7

    /** Closed logical days that may still need a daily draft, oldest first. */
    fun dailyCandidates(now: LocalDateTime): List<JournalPeriod> {
        val today = logicalDate(now)
        return (DAILY_BACKFILL_DAYS downTo 1).map { offset -> today.minusDays(offset.toLong()).let { JournalPeriod(it, it) } }
    }

    /**
     * The most recent fully closed Monday–Sunday logical week. The week closes at 05:00 on the
     * following Monday, so Monday 04:59 still points at the week before.
     */
    fun lastClosedWeek(now: LocalDateTime): JournalPeriod {
        val currentMonday = logicalDate(now).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val start = currentMonday.minusWeeks(1)
        return JournalPeriod(start, start.plusDays(6))
    }
}
