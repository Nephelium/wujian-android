package com.jingjing.xinyu.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RichDocumentTest {
    @Test
    fun `saved state payload preserves an unsaved journal draft across recreation`() {
        val draft = RichDocument(
            blocks = listOf(
                DocumentBlock(
                    id = "body",
                    text = "这是旋转前尚未保存的正文",
                    marks = listOf(InlineMark(2, 6, type = InlineMarkType.BOLD)),
                ),
                DocumentBlock(
                    id = "table",
                    type = BlockType.TABLE,
                    tableRows = listOf(listOf("日期", "心情"), listOf("8月1日", "平静")),
                ),
                DocumentBlock(
                    id = "image",
                    type = BlockType.IMAGE,
                    imagePath = "C:/private/draft-image.jpg",
                    imageWidthFraction = 0.65f,
                ),
            ),
        )

        val savedStatePayload = RichDocumentCodec.encode(draft)
        val restored = RichDocumentCodec.decode(savedStatePayload)

        assertEquals(draft, restored)
    }

    @Test
    fun `codec keeps blocks images and inline marks`() {
        val document = RichDocument(
            blocks = listOf(
                DocumentBlock(
                    id = "paragraph-1",
                    type = BlockType.QUOTE,
                    text = "只让这一段变成引用",
                    marks = listOf(
                        InlineMark(2, 6, type = InlineMarkType.BOLD),
                        InlineMark(0, 2, colorArgb = 0xFF747BA8),
                    ),
                ),
                DocumentBlock(
                    id = "image-1",
                    type = BlockType.IMAGE,
                    imagePath = "C:/private/image.png",
                    caption = "雨后的窗",
                    imageWidthFraction = 0.78f,
                ),
            ),
        )

        val restored = RichDocumentCodec.decode(RichDocumentCodec.encode(document))

        assertEquals(document, restored)
        assertEquals("只让这一段变成引用", restored.plainText())
        assertEquals(0.78f, restored.blocks.last().imageWidthFraction)
    }

    @Test
    fun `bold mark only covers selected range`() {
        val original = DocumentBlock(text = "前面 只加粗这里 后面")

        val changed = original.toggleMark(3, 8, InlineMarkType.BOLD)

        assertEquals(1, changed.marks.size)
        assertEquals(3, changed.marks.single().start)
        assertEquals(8, changed.marks.single().end)
        assertEquals("只加粗这里", changed.text.substring(3, 8))
    }

    @Test
    fun `marks are trimmed when text becomes shorter`() {
        val changed = DocumentBlock(
            text = "短句",
            marks = listOf(InlineMark(0, 8, type = InlineMarkType.ITALIC)),
        ).trimMarksToText()

        assertEquals(2, changed.marks.single().end)
        assertTrue(changed.marks.single().end <= changed.text.length)
    }

    @Test
    fun `typing before a mark shifts its range without changing coverage`() {
        val original = DocumentBlock(
            text = "前面 后面",
            marks = listOf(InlineMark(3, 5, type = InlineMarkType.BOLD)),
        )

        val changed = original.withEditedText("新增 前面 后面")

        assertEquals("后面", changed.text.substring(changed.marks.single().start, changed.marks.single().end))
    }

    @Test
    fun `paragraph type applies only to selected text`() {
        val original = RichDocument(blocks = listOf(DocumentBlock(id = "p", text = "前面选中后面")))

        val changed = original.restyleSelection("p", 2, 4, BlockType.HEADING)

        assertEquals(listOf("前面", "选中", "后面"), changed.blocks.map { it.text })
        assertEquals(listOf(BlockType.BODY, BlockType.HEADING, BlockType.BODY), changed.blocks.map { it.type })
        assertEquals("p", changed.blocks[1].id)
    }

    @Test
    fun `collapsed selection styles current line only`() {
        val original = RichDocument(blocks = listOf(DocumentBlock(id = "p", text = "第一行\n第二行\n第三行")))

        val changed = original.restyleSelection("p", 6, 6, BlockType.QUOTE)

        assertEquals(listOf("第一行", "第二行", "第三行"), changed.blocks.map { it.text })
        assertEquals(BlockType.QUOTE, changed.blocks[1].type)
    }

    @Test
    fun `reset color preserves color outside selection`() {
        val original = DocumentBlock(text = "abcdef", marks = listOf(InlineMark(0, 6, colorArgb = 0xFF112233)))

        val changed = original.clearColor(2, 4)

        assertEquals(listOf(0 to 2, 4 to 6), changed.marks.map { it.start to it.end })
    }

    @Test
    fun `divider is inserted after active block without creating another text field`() {
        val original = RichDocument(
            blocks = listOf(
                DocumentBlock(id = "first", text = "第一段"),
                DocumentBlock(id = "second", text = "第二段"),
            ),
        )

        val changed = original.insertDividerAfter("first")

        assertEquals(listOf(BlockType.BODY, BlockType.DIVIDER, BlockType.BODY), changed.blocks.map { it.type })
        assertEquals(listOf("第一段", "", "第二段"), changed.blocks.map { it.text })
    }

    @Test
    fun `divider can be removed without changing text blocks`() {
        val divider = DocumentBlock(id = "divider", type = BlockType.DIVIDER)
        val original = RichDocument(
            blocks = listOf(
                DocumentBlock(id = "first", text = "第一段"),
                divider,
                DocumentBlock(id = "second", text = "第二段"),
            ),
        )

        val changed = original.removeDivider(divider.id)

        assertEquals(listOf("first", "second"), changed.blocks.map { it.id })
        assertEquals("第一段\n第二段", changed.plainText())
    }

    @Test
    fun `bundled illustrations are not indexed as local attachments`() {
        val document = RichDocument(
            blocks = listOf(
                DocumentBlock(type = BlockType.IMAGE, imagePath = "drawable://wujian_journal_showcase_01_campus"),
                DocumentBlock(type = BlockType.IMAGE, imagePath = "C:/private/imported.jpg"),
            ),
        )

        assertEquals(listOf("C:/private/imported.jpg"), document.localImagePaths())
    }

    @Test
    fun `codec keeps editable table cells and indexes their text`() {
        val document = RichDocument(
            blocks = listOf(
                DocumentBlock(type = BlockType.TABLE, tableRows = listOf(listOf("日期", "心情"), listOf("7月19日", "晴"))),
            ),
        )

        val restored = RichDocumentCodec.decode(RichDocumentCodec.encode(document))

        assertEquals(document, restored)
        assertEquals("日期\t心情\n7月19日\t晴", restored.plainText())
    }

    @Test
    fun `table supports adding rows columns and editing a cell`() {
        val table = DocumentBlock(type = BlockType.TABLE, tableRows = listOf(listOf("A")))

        val changed = table.addTableRow().addTableColumn().updateTableCell(1, 1, "D")

        assertEquals(listOf(listOf("A", ""), listOf("", "D")), changed.tableRows)
        assertEquals(1, changed.removeTableRow().tableRows.size)
        assertEquals(1, changed.removeTableColumn().tableRows.first().size)
    }

    @Test
    fun `version one document without table field still decodes`() {
        val oldJson = """{"version":1,"blocks":[{"id":"old","type":"BODY","text":"旧日记","checked":false,"imagePath":null,"caption":"","imageWidthFraction":1,"marks":[]}]}"""

        val restored = RichDocumentCodec.decode(oldJson)

        assertEquals("旧日记", restored.plainText())
        assertTrue(restored.blocks.single().tableRows.isEmpty())
    }
}
