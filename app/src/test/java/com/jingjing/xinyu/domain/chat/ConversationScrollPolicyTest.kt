package com.jingjing.xinyu.domain.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationScrollPolicyTest {
    @Test
    fun `first loaded history jumps directly to latest`() {
        assertEquals(
            ConversationScrollAction.JUMP_TO_LATEST,
            ConversationScrollPolicy.decide(false, 0, 120, -1),
        )
    }

    @Test
    fun `new message follows when user was near old bottom`() {
        assertEquals(
            ConversationScrollAction.FOLLOW_LATEST,
            ConversationScrollPolicy.decide(true, 100, 101, 98),
        )
    }

    @Test
    fun `new message does not steal position while reading older history`() {
        assertEquals(
            ConversationScrollAction.NONE,
            ConversationScrollPolicy.decide(true, 100, 101, 42),
        )
    }

    @Test
    fun `typing state or same sized history does not scroll`() {
        assertEquals(
            ConversationScrollAction.NONE,
            ConversationScrollPolicy.decide(true, 100, 100, 99),
        )
    }
}

