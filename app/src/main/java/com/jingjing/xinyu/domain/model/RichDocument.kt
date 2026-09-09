package com.jingjing.xinyu.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class BlockType {
    BODY,
    TITLE,
    HEADING,
    QUOTE,
    CHECKLIST,
    DIVIDER,
    IMAGE,
    TABLE,
}

enum class InlineMarkType {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
}

data class InlineMark(
    val start: Int,
    val end: Int,
    val type: InlineMarkType? = null,
    val colorArgb: Long? = null,
    val fontScale: Float? = null,
) {
    init {
        require(start >= 0)
        require(end > start)
    }
}

data class DocumentBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: BlockType = BlockType.BODY,
    val text: String = "",
    val checked: Boolean = false,
    val imagePath: String? = null,
    val caption: String = "",
    val imageWidthFraction: Float = 1f,
    val marks: List<InlineMark> = emptyList(),
    val tableRows: List<List<String>> = emptyList(),
)

data class RichDocument(
    val version: Int = 2,
    val blocks: List<DocumentBlock> = listOf(DocumentBlock()),
) {
    fun plainText(): String = blocks.mapNotNull { block ->
        when (block.type) {
            BlockType.IMAGE -> null
            BlockType.DIVIDER -> null
            BlockType.TABLE -> block.tableRows.joinToString("\n") { row -> row.joinToString("\t") }
            else -> block.text
        }
    }.joinToString("\n").trim()

    companion object {
        fun fromPlainText(text: String): RichDocument {
            val lines = text.split('\n')
            return RichDocument(
                blocks = lines.map { DocumentBlock(text = it) }.ifEmpty { listOf(DocumentBlock()) },
            )
        }
    }
}

fun RichDocument.localImagePaths(): List<String> = blocks.mapNotNull { block ->
    block.imagePath?.takeUnless { it.startsWith("drawable://") }
}.distinct()

/** A plain-text tool may never silently remove rich content. Title-only edits keep this instance. */
fun RichDocument.withAiPlainText(text: String): RichDocument {
    if (text == plainText()) return this
    require(blocks.all { it.type == BlockType.BODY && it.marks.isEmpty() && it.imagePath == null }) {
        "这条记录包含富文本、图片或表格；请在编辑器中修改正文，AI 可以安全修改标题"
    }
    return RichDocument.fromPlainText(text)
}

object RichDocumentCodec {
    fun encode(document: RichDocument): String = JSONObject().apply {
        put("version", maxOf(2, document.version))
        put("blocks", JSONArray().apply {
            document.blocks.forEach { block ->
                put(JSONObject().apply {
                    put("id", block.id)
                    put("type", block.type.name)
                    put("text", block.text)
                    put("checked", block.checked)
                    put("imagePath", block.imagePath ?: JSONObject.NULL)
                    put("caption", block.caption)
                    put("imageWidthFraction", block.imageWidthFraction.toDouble())
                    put("tableRows", JSONArray().apply {
                        block.tableRows.forEach { row -> put(JSONArray(row)) }
                    })
                    put("marks", JSONArray().apply {
                        block.marks.forEach { mark ->
                            put(JSONObject().apply {
                                put("start", mark.start)
                                put("end", mark.end)
                                put("type", mark.type?.name ?: JSONObject.NULL)
                                put("colorArgb", mark.colorArgb ?: JSONObject.NULL)
                                put("fontScale", mark.fontScale?.toDouble() ?: JSONObject.NULL)
                            })
                        }
                    })
                })
            }
        })
    }.toString()

    fun decode(value: String, fallbackText: String = ""): RichDocument {
        if (value.isBlank()) return RichDocument.fromPlainText(fallbackText)
        return runCatching {
            val root = JSONObject(value)
            val blocksJson = root.getJSONArray("blocks")
            val blocks = buildList {
                for (index in 0 until blocksJson.length()) {
                    val source = blocksJson.getJSONObject(index)
                    val marksJson = source.optJSONArray("marks") ?: JSONArray()
                    val tableJson = source.optJSONArray("tableRows") ?: JSONArray()
                    val text = source.optString("text")
                    val blockType = runCatching { BlockType.valueOf(source.optString("type")) }.getOrDefault(BlockType.BODY)
                    val marks = buildList {
                        for (markIndex in 0 until marksJson.length()) {
                            val mark = marksJson.getJSONObject(markIndex)
                            val start = mark.optInt("start")
                            val end = mark.optInt("end")
                            if (start >= 0 && end in (start + 1)..text.length) {
                                add(
                                    InlineMark(
                                        start = start,
                                        end = end,
                                        type = if (mark.isNull("type")) null else mark.optString("type")
                                            .takeIf { it.isNotBlank() }
                                            ?.let(InlineMarkType::valueOf),
                                        colorArgb = if (mark.isNull("colorArgb")) null else mark.getLong("colorArgb"),
                                        fontScale = if (mark.isNull("fontScale")) null else mark.getDouble("fontScale").toFloat(),
                                    ),
                                )
                            }
                        }
                    }
                    add(
                        DocumentBlock(
                            id = source.optString("id").ifBlank { UUID.randomUUID().toString() },
                            type = blockType,
                            text = text,
                            checked = source.optBoolean("checked"),
                            imagePath = if (source.isNull("imagePath")) null else source.optString("imagePath"),
                            caption = source.optString("caption"),
                            imageWidthFraction = source.optDouble("imageWidthFraction", 1.0).toFloat().coerceIn(0.45f, 1f),
                            marks = marks,
                            tableRows = if (blockType == BlockType.TABLE) {
                                buildList {
                                    for (rowIndex in 0 until tableJson.length()) {
                                        val row = tableJson.optJSONArray(rowIndex) ?: continue
                                        add(List(row.length()) { columnIndex -> row.optString(columnIndex) })
                                    }
                                }.normalizeTable()
                            } else emptyList(),
                        ),
                    )
                }
            }
            RichDocument(
                version = root.optInt("version", 1),
                blocks = blocks.ifEmpty { listOf(DocumentBlock()) },
            )
        }.getOrElse { RichDocument.fromPlainText(fallbackText) }
    }
}

fun DocumentBlock.toggleMark(start: Int, end: Int, type: InlineMarkType): DocumentBlock {
    if (start !in 0 until text.length || end !in 1..text.length || end <= start) return this
    val exact = marks.firstOrNull { it.start == start && it.end == end && it.type == type }
    return if (exact != null) {
        copy(marks = marks - exact)
    } else {
        copy(marks = marks + InlineMark(start, end, type = type))
    }
}

fun DocumentBlock.addFontScale(start: Int, end: Int, scale: Float): DocumentBlock {
    if (start !in 0 until text.length || end !in 1..text.length || end <= start) return this
    return copy(marks = marks + InlineMark(start, end, fontScale = scale.coerceIn(0.75f, 2f)))
}

fun DocumentBlock.addColor(start: Int, end: Int, colorArgb: Long): DocumentBlock {
    if (start !in 0 until text.length || end !in 1..text.length || end <= start) return this
    val cleared = clearColor(start, end)
    return cleared.copy(marks = cleared.marks + InlineMark(start, end, colorArgb = colorArgb))
}

fun DocumentBlock.clearColor(start: Int, end: Int): DocumentBlock {
    if (start !in 0 until text.length || end !in 1..text.length || end <= start) return this
    val next = marks.flatMap { mark ->
        if (mark.colorArgb == null || mark.end <= start || mark.start >= end) return@flatMap listOf(mark)
        buildList {
            if (mark.start < start) add(mark.copy(end = start))
            if (mark.end > end) add(mark.copy(start = end))
        }
    }
    return copy(marks = next)
}

fun RichDocument.restyleSelection(blockId: String, start: Int, end: Int, type: BlockType): RichDocument {
    val blockIndex = blocks.indexOfFirst { it.id == blockId }
    if (blockIndex < 0) return this
    val block = blocks[blockIndex]
    if (block.type in setOf(BlockType.IMAGE, BlockType.DIVIDER, BlockType.TABLE) || block.text.isEmpty()) return this
    val safeStart = minOf(start, end).coerceIn(0, block.text.length)
    val safeEnd = maxOf(start, end).coerceIn(0, block.text.length)
    val target = if (safeStart == safeEnd) currentLineBounds(block.text, safeStart) else safeStart until safeEnd
    if (target.isEmpty()) return this
    var beforeEnd = target.first
    var afterStart = target.last + 1
    if (beforeEnd > 0 && block.text[beforeEnd - 1] == '\n') beforeEnd--
    if (afterStart < block.text.length && block.text[afterStart] == '\n') afterStart++
    val replacement = buildList {
        if (beforeEnd > 0) add(block.slice(0, beforeEnd, UUID.randomUUID().toString()))
        add(block.slice(target.first, target.last + 1, block.id).copy(type = type))
        if (afterStart < block.text.length) add(block.slice(afterStart, block.text.length, UUID.randomUUID().toString()))
    }
    return copy(blocks = blocks.take(blockIndex) + replacement + blocks.drop(blockIndex + 1))
}

fun RichDocument.insertDividerAfter(blockId: String?): RichDocument {
    val anchorIndex = blocks.indexOfFirst { it.id == blockId }
    val insertionIndex = if (anchorIndex >= 0) anchorIndex + 1 else blocks.size
    val next = blocks.toMutableList().apply {
        add(insertionIndex, DocumentBlock(type = BlockType.DIVIDER))
    }
    return copy(blocks = next)
}

fun RichDocument.removeDivider(dividerId: String): RichDocument {
    val divider = blocks.firstOrNull { it.id == dividerId } ?: return this
    if (divider.type != BlockType.DIVIDER) return this
    return copy(blocks = blocks.filterNot { it.id == dividerId }.ifEmpty { listOf(DocumentBlock()) })
}

fun RichDocument.insertTableAfter(blockId: String?, rows: Int, columns: Int): RichDocument {
    val safeRows = rows.coerceIn(1, 10)
    val safeColumns = columns.coerceIn(1, 8)
    val anchorIndex = blocks.indexOfFirst { it.id == blockId }
    val insertionIndex = if (anchorIndex >= 0) anchorIndex + 1 else blocks.size
    val table = DocumentBlock(
        type = BlockType.TABLE,
        tableRows = List(safeRows) { List(safeColumns) { "" } },
    )
    return copy(blocks = blocks.toMutableList().apply { add(insertionIndex, table) })
}

fun DocumentBlock.updateTableCell(row: Int, column: Int, value: String): DocumentBlock {
    if (type != BlockType.TABLE) return this
    val normalized = tableRows.normalizeTable()
    if (row !in normalized.indices || column !in normalized[row].indices) return this
    return copy(tableRows = normalized.mapIndexed { rowIndex, cells ->
        if (rowIndex == row) cells.mapIndexed { columnIndex, cell -> if (columnIndex == column) value else cell } else cells
    })
}

fun DocumentBlock.addTableRow(): DocumentBlock {
    if (type != BlockType.TABLE) return this
    val normalized = tableRows.normalizeTable()
    return copy(tableRows = normalized + listOf(List(normalized.first().size) { "" }))
}

fun DocumentBlock.addTableColumn(): DocumentBlock {
    if (type != BlockType.TABLE) return this
    return copy(tableRows = tableRows.normalizeTable().map { it + "" })
}

fun DocumentBlock.removeTableRow(): DocumentBlock {
    if (type != BlockType.TABLE) return this
    val normalized = tableRows.normalizeTable()
    return if (normalized.size <= 1) this else copy(tableRows = normalized.dropLast(1))
}

fun DocumentBlock.removeTableColumn(): DocumentBlock {
    if (type != BlockType.TABLE) return this
    val normalized = tableRows.normalizeTable()
    return if (normalized.first().size <= 1) this else copy(tableRows = normalized.map { it.dropLast(1) })
}

private fun List<List<String>>.normalizeTable(): List<List<String>> {
    if (isEmpty()) return listOf(listOf(""))
    val columns = maxOf(1, maxOf { it.size })
    return map { row -> List(columns) { index -> row.getOrNull(index).orEmpty() } }
}

private fun DocumentBlock.slice(start: Int, end: Int, newId: String): DocumentBlock {
    val nextMarks = marks.mapNotNull { mark ->
        val overlapStart = maxOf(mark.start, start)
        val overlapEnd = minOf(mark.end, end)
        if (overlapEnd <= overlapStart) null else mark.copy(start = overlapStart - start, end = overlapEnd - start)
    }
    return copy(id = newId, text = text.substring(start, end), marks = nextMarks)
}

private fun currentLineBounds(text: String, cursor: Int): IntRange {
    if (text.isEmpty()) return IntRange.EMPTY
    val position = cursor.coerceIn(0, text.length)
    val start = if (position == 0) 0 else text.lastIndexOf('\n', startIndex = position - 1).let { if (it < 0) 0 else it + 1 }
    val end = text.indexOf('\n', startIndex = position).let { if (it < 0) text.length else it }
    return if (end > start) start until end else IntRange.EMPTY
}

fun DocumentBlock.trimMarksToText(): DocumentBlock = copy(
    marks = marks.mapNotNull { mark ->
        val start = mark.start.coerceIn(0, text.length)
        val end = mark.end.coerceIn(0, text.length)
        if (end > start) mark.copy(start = start, end = end) else null
    },
)

fun DocumentBlock.withEditedText(newText: String): DocumentBlock {
    if (newText == text) return this
    var prefix = 0
    val sharedLength = minOf(text.length, newText.length)
    while (prefix < sharedLength && text[prefix] == newText[prefix]) prefix++
    var suffix = 0
    while (
        suffix < text.length - prefix &&
        suffix < newText.length - prefix &&
        text[text.lastIndex - suffix] == newText[newText.lastIndex - suffix]
    ) suffix++
    val oldChangedEnd = text.length - suffix
    val newChangedEnd = newText.length - suffix
    val delta = newChangedEnd - oldChangedEnd
    val shifted = marks.mapNotNull { mark ->
        when {
            mark.end <= prefix -> mark
            mark.start >= oldChangedEnd -> mark.copy(start = mark.start + delta, end = mark.end + delta)
            else -> {
                val start = minOf(mark.start, prefix).coerceIn(0, newText.length)
                val end = (mark.end + delta).coerceIn(start, newText.length)
                if (end > start) mark.copy(start = start, end = end) else null
            }
        }
    }
    return copy(text = newText, marks = shifted).trimMarksToText()
}
