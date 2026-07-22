package com.jingjing.xinyu.domain.journal

import com.jingjing.xinyu.domain.time.logicalDate
import java.time.LocalDate
import java.time.LocalDateTime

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
