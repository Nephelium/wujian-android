package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AutonomyPolicyTest {
    @Test
    fun `primary identity and conversation ids never drift`() {
        assertTrue(PRIMARY_AGENT_ID == "agent-qiuye")
        assertTrue(PRIMARY_CONVERSATION_ID == "conversation-qiuye-main")
    }

    @Test
    fun `autonomous message budget is limited to one through twenty`() {
        assertTrue(AutonomyPolicy.isValidBudget(1))
        assertTrue(AutonomyPolicy.isValidBudget(10))
        assertTrue(AutonomyPolicy.isValidBudget(20))
        assertFalse(AutonomyPolicy.isValidBudget(0))
        assertFalse(AutonomyPolicy.isValidBudget(21))
    }

    @Test
    fun `conversation only becomes proactive candidate after configured silence`() {
        val lastActivity = LocalDateTime.of(2026, 7, 19, 10, 0)
        val nextProactiveAt = LocalDateTime.of(2026, 7, 19, 14, 0)
        assertFalse(
            AutonomyPolicy.canBecomeProactiveCandidate(
                enabled = true,
                lastActivityAt = lastActivity,
                nextProactiveAt = nextProactiveAt,
                minimumSilenceMinutes = 120,
                now = LocalDateTime.of(2026, 7, 19, 12, 0),
            ),
        )
        assertTrue(
            AutonomyPolicy.canBecomeProactiveCandidate(
                enabled = true,
                lastActivityAt = lastActivity,
                nextProactiveAt = nextProactiveAt,
                minimumSilenceMinutes = 120,
                now = LocalDateTime.of(2026, 7, 19, 14, 0),
            ),
        )
    }

    @Test
    fun `remaining three messages asks agents to close naturally`() {
        assertFalse(AutonomyPolicy.shouldRequestClosing(4))
        assertTrue(AutonomyPolicy.shouldRequestClosing(3))
        assertTrue(AutonomyPolicy.shouldRequestClosing(1))
    }

    @Test
    fun `budget exhausted or two consecutive passes stop a session`() {
        assertTrue(AutonomyPolicy.shouldStop(remainingMessages = 0, consecutivePasses = 0))
        assertTrue(AutonomyPolicy.shouldStop(remainingMessages = 5, consecutivePasses = 2))
        assertFalse(AutonomyPolicy.shouldStop(remainingMessages = 5, consecutivePasses = 1))
    }

    @Test
    fun `journal includes user messages and AI turns only when user participated`() {
        assertTrue(AutonomyPolicy.isJournalEligible(SenderKind.USER, userParticipated = false))
        assertTrue(AutonomyPolicy.isJournalEligible(SenderKind.AGENT, userParticipated = true))
        assertFalse(AutonomyPolicy.isJournalEligible(SenderKind.AGENT, userParticipated = false))
        assertFalse(AutonomyPolicy.isJournalEligible(SenderKind.SYSTEM, userParticipated = true))
    }
}
