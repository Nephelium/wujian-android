package com.jingjing.xinyu.domain.chat

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class AdaptiveProactivePolicyTest {
    private val now = LocalDateTime.of(2026, 9, 9, 14, 0)
    private fun engagement(hoursAway: Long, messages: Int = 20, days: Int = 4) = ChatEngagement(now.minusHours(hoursAway), messages, days, null)
    @Test fun frequentRealChatIsFasterThanOccasionalChat() {
        assertEquals(240L, AdaptiveProactivePolicy.intervalMinutes(engagement(2), now, 120, true))
        assertEquals(720L, AdaptiveProactivePolicy.intervalMinutes(engagement(2, 2, 1), now, 120, true))
    }
    @Test fun daysAwaySlowDownAndAiMessagesCannotRestoreEngagement() {
        assertEquals(2880L, AdaptiveProactivePolicy.intervalMinutes(engagement(80).copy(lastAutonomousAt = now.minusHours(1)), now, 120, true))
        assertEquals(10080L, AdaptiveProactivePolicy.intervalMinutes(engagement(190), now, 120, true))
    }
    @Test fun unansweredOpeningsAndUserMinimumAreRespected() {
        assertEquals(1440L, AdaptiveProactivePolicy.intervalMinutes(engagement(2).copy(lastAutonomousAt = now.minusHours(1)), now, 120, true))
        assertEquals(2880L, AdaptiveProactivePolicy.intervalMinutes(engagement(2), now, 2880, true))
        assertEquals(180L, AdaptiveProactivePolicy.intervalMinutes(engagement(190), now, 180, false))
    }
    @Test fun noRealUserDoesNotCreateAnUnsolicitedFirstConversation() {
        val empty = ChatEngagement(null, 0, 0, now.minusDays(10))
        assertTrue(AdaptiveProactivePolicy.eligibleAt(empty, now, 120, true) > now)
    }
}
