package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentTurnParserTest {
    @Test
    fun `recognizes pass and end sentinels`() {
        assertEquals(AgentTurnDecision.PASS, AgentTurnParser.parse(" <PASS> ", "井井").decision)
        assertEquals(AgentTurnDecision.END, AgentTurnParser.parse("END", "井井").decision)
    }

    @Test
    fun `detects user mention in ordinary reply`() {
        val result = AgentTurnParser.parse("@井井 晚些记得看看日程呀", "井井")
        assertEquals(AgentTurnDecision.REPLY, result.decision)
        assertTrue(result.mentionsUser)
    }

    @Test fun `isolated markers tolerate whitespace case and terminal punctuation`() {
        listOf("< PASS >。", "pass!", "\n<\nPaSs\n>\n", "<PASS>…").forEach {
            assertEquals(it, AgentTurnDecision.PASS, AgentTurnParser.parse(it, "井井").decision)
            assertEquals("", AgentTurnParser.parse(it, "井井").text)
        }
        listOf("< END >。", "end！", "<\nEND\n>\n.").forEach {
            assertEquals(it, AgentTurnDecision.END, AgentTurnParser.parse(it, "井井").decision)
        }
    }

    @Test fun `text containing a marker remains ordinary speech`() {
        listOf("PASS 这个词怎么用", "<END> 还有一句", "weekEND", "<PASS>[[MSG]]你好").forEach {
            val parsed = AgentTurnParser.parse(it, "井井")
            assertEquals(AgentTurnDecision.REPLY, parsed.decision)
            assertEquals(it, parsed.text)
        }
    }
}
