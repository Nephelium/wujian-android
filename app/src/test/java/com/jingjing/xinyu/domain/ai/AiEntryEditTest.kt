package com.jingjing.xinyu.domain.ai

import com.jingjing.xinyu.domain.model.BlockType
import com.jingjing.xinyu.domain.model.DocumentBlock
import com.jingjing.xinyu.domain.model.InlineMark
import com.jingjing.xinyu.domain.model.InlineMarkType
import com.jingjing.xinyu.domain.model.RichDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class AiEntryEditTest {
    private val legacyBody = RichDocument.fromPlainText("第一段\n第二段")

    @Test fun titleOnlyEditKeepsBodyOfRecordWithEmptyPlainTextIndex() {
        // Older records can have an empty plainText column; that must not be read as "new body = empty".
        val result = AiEntryEdit.apply("旧标题", legacyBody, requestedTitle = "新标题", requestedPlainText = null)
        assertEquals("新标题", result.title)
        assertSame(legacyBody, result.document)
        assertEquals("第一段\n第二段", result.document.plainText())
    }

    @Test fun explicitBodyReplacesPlainDocument() {
        val result = AiEntryEdit.apply("标题", legacyBody, requestedTitle = null, requestedPlainText = "改写后的正文")
        assertEquals("改写后的正文", result.document.plainText())
    }

    @Test fun richDocumentRejectsBodyEditButAllowsTitleEdit() {
        val rich = RichDocument(blocks = listOf(
            DocumentBlock(type = BlockType.HEADING, text = "小标题"),
            DocumentBlock(text = "加粗", marks = listOf(InlineMark(0, 2, InlineMarkType.BOLD))),
        ))
        assertThrows(IllegalArgumentException::class.java) {
            AiEntryEdit.apply("标题", rich, requestedTitle = null, requestedPlainText = "纯文本")
        }
        assertSame(rich, AiEntryEdit.apply("标题", rich, requestedTitle = "新标题", requestedPlainText = null).document)
    }

    @Test fun unchangedRequestIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AiEntryEdit.apply("标题", legacyBody, requestedTitle = "标题", requestedPlainText = "第一段\n第二段")
        }
    }

    @Test fun retrievalBudgetCanPageThroughLongerText() {
        val budget = AiContextBudget()
        assertEquals(budget.references - AiContextBudget.RETRIEVAL_RESERVE, budget.retrieved)
        assertEquals(4_200, budget.retrieved)
        assertEquals(1_800, AiContextBudget(6_000).retrieved)
    }
}
