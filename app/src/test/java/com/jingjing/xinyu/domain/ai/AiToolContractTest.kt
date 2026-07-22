package com.jingjing.xinyu.domain.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AiToolContractTest {

    @Test
    fun `ordinary update is reversible without confirmation`() {
        val call = AiToolCall.UpdateEntry(
            callId = "call-1",
            entryId = "entry-1",
            expectedRevision = 3,
            changes = mapOf("title" to "新的标题"),
            reason = "用户要求修改标题",
        )

        assertFalse(call.requiresConfirmation)
        assertTrue(call.isReversible)
    }

    @Test
    fun `delete always requires confirmation`() {
        val call = AiToolCall.DeleteEntry(
            callId = "call-2",
            entryId = "entry-1",
            reason = "用户明确要求删除",
        )

        assertTrue(call.requiresConfirmation)
        assertTrue(call.isReversible)
    }

    @Test
    fun `update rejects an empty patch`() {
        assertThrows(IllegalArgumentException::class.java) {
            AiToolCall.UpdateEntry(
                callId = "call-3",
                entryId = "entry-1",
                expectedRevision = 3,
                changes = emptyMap(),
                reason = "无效修改",
            )
        }
    }

    @Test
    fun `daily state is reversible and validates metric ranges`() {
        val call = AiToolCall.SaveDailyState(
            callId = "call-state",
            date = LocalDate.of(2026, 7, 19),
            mood = 1,
            energy = 3,
            stress = 2,
            social = 2,
            reason = "用户要求根据今天的聊天保存状态",
        )

        assertFalse(call.requiresConfirmation)
        assertTrue(call.isReversible)
        assertThrows(IllegalArgumentException::class.java) {
            call.copy(energy = 8)
        }
    }
}
