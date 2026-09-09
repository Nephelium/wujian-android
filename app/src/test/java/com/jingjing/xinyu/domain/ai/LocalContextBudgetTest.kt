package com.jingjing.xinyu.domain.ai

import org.junit.Assert.*
import org.junit.Test

class LocalContextBudgetTest {
    @Test fun currentRecordsSurviveAndWholeIdentifiersRemainReadable() {
        val records = (1..50).map { "id=$it rev=1 date=2026-09-09\n" + "记录".repeat(30) }
        val text = LocalContextBudget.compose(records, listOf("mood=1"), listOf("id=event startsAt=2026-09-10"), 500)
        assertTrue(text.contains("id=1 rev=1"))
        assertFalse(text.contains("id=50 rev=1"))
        assertTrue(text.contains("mood=1"))
        assertTrue(text.contains("id=event"))
        assertTrue(text.length <= 500)
    }
    @Test fun oversizedNewestRecordHasAnExplicitExcerptInsteadOfDisappearing() {
        val text = LocalContextBudget.compose(listOf("id=newest rev=8\n" + "a".repeat(5000), "id=old rev=1\nold"), emptyList(), emptyList(), 300)
        assertTrue(text.contains("id=newest rev=8"))
        assertTrue(text.contains("正文节选"))
        assertTrue(text.length <= 300)
    }
}
