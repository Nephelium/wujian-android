package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomAgentTemplateCodecTest {
    @Test
    fun `custom templates survive settings json round trip`() {
        val source = listOf(CustomAgentTemplate("custom-1", "海边来信", "潮生", "你叫潮生。\n保持诚实。"))

        assertEquals(source, CustomAgentTemplateCodec.decode(CustomAgentTemplateCodec.encode(source)))
    }

    @Test
    fun `invalid json does not break settings`() {
        assertTrue(CustomAgentTemplateCodec.decode("not-json").isEmpty())
    }
}
