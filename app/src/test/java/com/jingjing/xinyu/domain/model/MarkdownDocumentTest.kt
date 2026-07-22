package com.jingjing.xinyu.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownDocumentTest {
    @Test
    fun `parser recognizes common AI markdown blocks`() {
        val blocks = parseMarkdown("# 标题\n\n- **日记**：今天\n> 引用\n```\nval x = 1\n```")

        assertEquals(
            listOf(MarkdownBlockKind.HEADING_1, MarkdownBlockKind.BULLET, MarkdownBlockKind.QUOTE, MarkdownBlockKind.CODE),
            blocks.map { it.kind },
        )
        assertEquals("val x = 1", blocks.last().text)
    }

    @Test
    fun `inline parser hides markers and keeps emphasis`() {
        val inline = parseMarkdownInline("普通 **加粗** 和 `code`")

        assertEquals("普通 加粗 和 code", inline.joinToString("") { it.text })
        assertEquals(MarkdownInlineKind.BOLD, inline.first { it.text == "加粗" }.kind)
        assertEquals(MarkdownInlineKind.CODE, inline.first { it.text == "code" }.kind)
    }

    @Test
    fun `unknown syntax stays visible as text`() {
        assertEquals("[链接](https://example.com)", parseMarkdown("[链接](https://example.com)").single().text)
    }

    @Test
    fun `parser recognizes table and horizontal rule`() {
        val blocks = parseMarkdown("| 完成 | 未完成 |\n| --- | --- |\n| A | B |\n\n---")

        assertEquals(listOf(MarkdownBlockKind.TABLE, MarkdownBlockKind.HORIZONTAL_RULE), blocks.map { it.kind })
        assertEquals(listOf(listOf("完成", "未完成"), listOf("A", "B")), blocks.first().tableRows)
    }

    @Test
    fun `inline parser renders strikethrough and safe color span`() {
        val inline = parseMarkdownInline("~~删掉~~ <span style=\"color:#d4a574\">暖棕</span>")

        assertEquals(MarkdownInlineKind.STRIKETHROUGH, inline.first { it.text == "删掉" }.kind)
        assertEquals("#D4A574", inline.first { it.text == "暖棕" }.colorHex)
    }

    @Test
    fun `parenthesized actions receive a distinct inline kind`() {
        val inline = parseMarkdownInline("（轻轻点头）然后继续说 (smiles)")

        assertEquals(2, inline.count { it.kind == MarkdownInlineKind.ACTION })
        assertEquals("（轻轻点头）", inline.first().text)
    }
}
