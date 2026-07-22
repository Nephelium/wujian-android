package com.jingjing.xinyu.domain.time

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

const val LOGICAL_DAY_START_HOUR: Long = 5L

data class JournalWindow(
    val startInclusive: LocalDateTime,
    val endExclusive: LocalDateTime,
)

fun logicalDate(value: LocalDateTime): LocalDate =
    value.minusHours(LOGICAL_DAY_START_HOUR).toLocalDate()

fun journalWindow(date: LocalDate): JournalWindow {
    val start = LocalDateTime.of(date, LocalTime.of(LOGICAL_DAY_START_HOUR.toInt(), 0))
    return JournalWindow(
        startInclusive = start,
        endExclusive = start.plusDays(1),
    )
}
