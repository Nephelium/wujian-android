package com.jingjing.xinyu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class ArtworkPeriodTest {
    @Test
    fun `artwork periods follow five am personal day`() {
        assertEquals(ArtworkPeriod.NIGHT, periodFor(LocalTime.of(4, 59)))
        assertEquals(ArtworkPeriod.DAWN, periodFor(LocalTime.of(5, 0)))
        assertEquals(ArtworkPeriod.DAWN, periodFor(LocalTime.of(9, 59)))
        assertEquals(ArtworkPeriod.DAY, periodFor(LocalTime.of(10, 0)))
        assertEquals(ArtworkPeriod.DUSK, periodFor(LocalTime.of(17, 0)))
        assertEquals(ArtworkPeriod.NIGHT, periodFor(LocalTime.of(21, 0)))
    }
}
