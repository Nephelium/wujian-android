package com.jingjing.xinyu.domain.time

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicalDayTest {

    @Test
    fun `times before five belong to previous logical day`() {
        val actual = logicalDate(LocalDateTime.of(2026, 7, 18, 4, 59))

        assertEquals(LocalDate.of(2026, 7, 17), actual)
    }

    @Test
    fun `five o'clock starts a new logical day`() {
        val actual = logicalDate(LocalDateTime.of(2026, 7, 18, 5, 0))

        assertEquals(LocalDate.of(2026, 7, 18), actual)
    }

    @Test
    fun `journal window runs from five to five`() {
        val window = journalWindow(LocalDate.of(2026, 7, 17))

        assertEquals(LocalDateTime.of(2026, 7, 17, 5, 0), window.startInclusive)
        assertEquals(LocalDateTime.of(2026, 7, 18, 5, 0), window.endExclusive)
    }
}
