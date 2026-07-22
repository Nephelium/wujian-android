package com.jingjing.xinyu.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test
    fun `default companion is Qiuye`() {
        assertEquals("秋叶", AppSettings().companionName)
    }
}
