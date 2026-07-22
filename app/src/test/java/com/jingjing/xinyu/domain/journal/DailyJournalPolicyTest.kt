package com.jingjing.xinyu.domain.journal

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyJournalPolicyTest {

    @Test
    fun `next journal becomes eligible at five`() {
        val result = nextPendingJournalDate(
            now = LocalDateTime.of(2026, 7, 18, 5, 0),
            lastCompletedDate = LocalDate.of(2026, 7, 16),
        )

        assertEquals(LocalDate.of(2026, 7, 17), result)
    }

    @Test
    fun `nothing is generated before current logical day closes`() {
        val result = nextPendingJournalDate(
            now = LocalDateTime.of(2026, 7, 18, 4, 59),
            lastCompletedDate = LocalDate.of(2026, 7, 16),
        )

        assertNull(result)
    }

    @Test
    fun `missed days are generated oldest first`() {
        val result = nextPendingJournalDate(
            now = LocalDateTime.of(2026, 7, 20, 8, 30),
            lastCompletedDate = LocalDate.of(2026, 7, 16),
        )

        assertEquals(LocalDate.of(2026, 7, 17), result)
    }
}
