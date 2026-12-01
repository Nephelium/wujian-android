package com.jingjing.xinyu.domain.chat

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GroupTurnSchedulerTest {
    private val ids = listOf("a", "b", "c", "d", "e")

    @Test fun `one END cannot silence the other members`() {
        val schedule = GroupTurnScheduler(ids, Random(2))
        val first = schedule.next()!!
        schedule.record(first, AgentTurnDecision.END)
        val visited = mutableListOf(first)
        repeat(4) {
            val next = schedule.next(setOf(first))!!
            visited += next
            schedule.record(next, AgentTurnDecision.PASS)
        }
        assertEquals(ids.toSet(), visited.toSet())
        assertEquals(5, visited.size)
        assertNull(schedule.next())
    }

    @Test fun `first reply followed by three passes still reaches fifth member`() {
        val schedule = GroupTurnScheduler(ids, Random(3))
        schedule.record(schedule.next()!!, AgentTurnDecision.REPLY)
        repeat(3) { schedule.record(schedule.next()!!, AgentTurnDecision.PASS) }
        assertNotNull(schedule.next())
    }

    @Test fun `new reply lets earlier passing members rejoin but END stays retired`() {
        val schedule = GroupTurnScheduler(ids.take(3), Random(4))
        val retired = schedule.next()!!
        schedule.record(retired, AgentTurnDecision.END)
        val passing = schedule.next()!!
        schedule.record(passing, AgentTurnDecision.PASS)
        val speaker = schedule.next()!!
        schedule.record(speaker, AgentTurnDecision.REPLY)
        assertEquals(passing, schedule.next(setOf(retired)))
        schedule.record(passing, AgentTurnDecision.PASS)
        assertNull(schedule.next())
    }

    @Test fun `mentions cannot bypass unvisited members during first pass`() {
        val schedule = GroupTurnScheduler(ids, Random(1))
        val first = schedule.next()!!
        schedule.record(first, AgentTurnDecision.REPLY)
        val rest = List(4) {
            schedule.next(setOf(first))!!.also { schedule.record(it, AgentTurnDecision.REPLY) }
        }
        assertFalse(rest.contains(first))
        assertEquals(4, rest.distinct().size)
    }

    @Test fun `single speaker never loops to answer itself`() {
        val schedule = GroupTurnScheduler(listOf("solo"))
        schedule.record(schedule.next()!!, AgentTurnDecision.REPLY)
        assertNull(schedule.next())
    }

    @Test fun `missing roles retire without consuming the remaining first pass`() {
        val schedule = GroupTurnScheduler(ids, Random(7))
        val missing = schedule.next()!!
        schedule.retire(missing)
        assertEquals(4, List(4) { schedule.next()!! }.distinct().size)
        assertFalse(schedule.activeAgentIds.contains(missing))
    }
}
