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
}
