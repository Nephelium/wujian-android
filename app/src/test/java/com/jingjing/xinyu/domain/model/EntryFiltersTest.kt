package com.jingjing.xinyu.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class EntryFiltersTest {
    private val entries = listOf(
        Entry("july-note", EntryKind.NOTE, "七月备忘", "声学图", LocalDate.of(2026, 7, 3), LocalDateTime.of(2026, 7, 3, 12, 0)),
        Entry("june-journal", EntryKind.JOURNAL, "六月日记", "散步", LocalDate.of(2026, 6, 28), LocalDateTime.of(2026, 6, 28, 12, 0)),
        Entry("july-idea", EntryKind.IDEA, "窗的构思", "玻璃", LocalDate.of(2026, 7, 8), LocalDateTime.of(2026, 7, 8, 12, 0)),
    )

    @Test
    fun `month and kind filters combine`() {
        assertEquals(listOf("july-note"), filterEntries(entries, kind = EntryKind.NOTE, month = YearMonth.of(2026, 7)).map { it.id })
    }

    @Test
    fun `available months are unique and newest first`() {
        assertEquals(listOf(YearMonth.of(2026, 7), YearMonth.of(2026, 6)), availableEntryMonths(entries))
    }
}
