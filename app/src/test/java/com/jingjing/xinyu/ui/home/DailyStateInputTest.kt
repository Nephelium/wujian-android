package com.jingjing.xinyu.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyStateInputTest {
    @Test
    fun `negative mood step rounds to minus one instead of truncating to zero`() {
        assertEquals(-1, metricStepValue(-0.99999994f))
        assertEquals(-1, metricStepValue(-1.0000001f))
    }

    @Test
    fun `all mood steps preserve their integer value`() {
        (-3..3).forEach { step ->
            assertEquals(step, metricStepValue(step.toFloat()))
        }
    }
}
