package com.jingjing.xinyu.domain.model

enum class MarkdownBlockKind { PARAGRAPH, HEADING_1, HEADING_2, HEADING_3, BULLET, NUMBERED, QUOTE, CODE, TABLE, HORIZONTAL_RULE }
enum class MarkdownInlineKind { NORMAL, BOLD, ITALIC, CODE, STRIKETHROUGH, ACTION }

data class MarkdownInline(
    val text: String,
    val kind: MarkdownInlineKind = MarkdownInlineKind.NORMAL,
    val colorHex: String? = null,
)
data class MarkdownBlock(
    val kind: MarkdownBlockKind,
    val text: String,
    val prefix: String = "",
    val tableRows: List<List<String>> = emptyList(),
)

fun parseMarkdown(source: String): List<MarkdownBlock> {
    if (source.isBlank()) return emptyList()
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraph = mutableListOf<String>()
    val code = mutableListOf<String>()
    var inCode = false
    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MarkdownBlock(MarkdownBlockKind.PARAGRAPH, paragraph.joinToString("\n"))
            paragraph.clear()
        }
    }
    val lines = source.replace("\r\n", "\n").split('\n')
    var lineIndex = 0
    while (lineIndex < lines.size) {
        val line = lines[lineIndex]
        if (line.trimStart().startsWith("```")) {
            if (inCode) {
                blocks += MarkdownBlock(MarkdownBlockKind.CODE, code.joinToString("\n"))
                code.clear()
                inCode = false
            } else {
                flushParagraph()
                inCode = true
            }
            lineIndex++
            continue
        }
        if (inCode) {
            code += line
            lineIndex++
            continue
        }
        val trimmed = line.trim()
        if (trimmed.isEmpty()) {
            flushParagraph()
            lineIndex++
            continue
        }
        if (looksLikeTableRow(trimmed) && lineIndex + 1 < lines.size && isTableSeparator(lines[lineIndex + 1])) {
            flushParagraph()
            val rows = mutableListOf(parseTableRow(trimmed))
            lineIndex += 2
            while (lineIndex < lines.size && looksLikeTableRow(lines[lineIndex].trim())) {
                rows += parseTableRow(lines[lineIndex].trim())
                lineIndex++
            }
            blocks += MarkdownBlock(
                kind = MarkdownBlockKind.TABLE,
                text = rows.joinToString("\n") { it.joinToString(" | ") },
                tableRows = rows,
            )
            continue
        }
        val block = when {
            HORIZONTAL_RULE_REGEX.matches(trimmed) -> MarkdownBlock(MarkdownBlockKind.HORIZONTAL_RULE, "")
            trimmed.startsWith("### ") -> MarkdownBlock(MarkdownBlockKind.HEADING_3, trimmed.removePrefix("### "))
            trimmed.startsWith("## ") -> MarkdownBlock(MarkdownBlockKind.HEADING_2, trimmed.removePrefix("## "))
            trimmed.startsWith("# ") -> MarkdownBlock(MarkdownBlockKind.HEADING_1, trimmed.removePrefix("# "))
            trimmed.startsWith("> ") -> MarkdownBlock(MarkdownBlockKind.QUOTE, trimmed.removePrefix("> "))
            BULLET_REGEX.containsMatchIn(trimmed) -> MarkdownBlock(MarkdownBlockKind.BULLET, trimmed.replaceFirst(BULLET_REGEX, ""), "•")
            NUMBER_REGEX.containsMatchIn(trimmed) -> {
                val prefix = NUMBER_REGEX.find(trimmed)?.value?.trim().orEmpty()
                MarkdownBlock(MarkdownBlockKind.NUMBERED, trimmed.replaceFirst(NUMBER_REGEX, ""), prefix)
            }
            else -> null
        }
        if (block == null) paragraph += line.trimEnd() else {
            flushParagraph()
            blocks += block
        }
        lineIndex++
    }
    flushParagraph()
    if (code.isNotEmpty()) blocks += MarkdownBlock(MarkdownBlockKind.CODE, code.joinToString("\n"))
    return blocks
}

fun parseMarkdownInline(text: String): List<MarkdownInline> {
    if (text.isEmpty()) return emptyList()
    val result = mutableListOf<MarkdownInline>()
    var index = 0
    fun appendNormal(value: String) {
        if (value.isEmpty()) return
        val last = result.lastOrNull()
        if (last?.kind == MarkdownInlineKind.NORMAL) result[result.lastIndex] = last.copy(text = last.text + value)
        else result += MarkdownInline(value)
    }
    while (index < text.length) {
        val actionClose = when (text[index]) {
            '（' -> text.indexOf('）', index + 1)
            '(' -> text.indexOf(')', index + 1)
            else -> -1
        }
        if (actionClose > index + 1) {
            result += MarkdownInline(text.substring(index, actionClose + 1), MarkdownInlineKind.ACTION)
            index = actionClose + 1
            continue
        }
        val colorOpen = COLOR_SPAN_OPEN.find(text, index)?.takeIf { it.range.first == index }
        if (colorOpen != null) {
            val close = COLOR_SPAN_CLOSE.find(text, colorOpen.range.last + 1)
            if (close != null) {
                result += MarkdownInline(
                    text = text.substring(colorOpen.range.last + 1, close.range.first),
                    colorHex = colorOpen.groupValues[1].uppercase(),
                )
                index = close.range.last + 1
                continue
            }
        }
        val marker = when {
            text.startsWith("~~", index) -> "~~" to MarkdownInlineKind.STRIKETHROUGH
            text.startsWith("**", index) -> "**" to MarkdownInlineKind.BOLD
            text.startsWith("__", index) -> "__" to MarkdownInlineKind.BOLD
            text[index] == '`' -> "`" to MarkdownInlineKind.CODE
            text[index] == '*' -> "*" to MarkdownInlineKind.ITALIC
            text[index] == '_' -> "_" to MarkdownInlineKind.ITALIC
            else -> null
        }
        if (marker == null) {
            appendNormal(text[index].toString())
            index++
            continue
        }
        val (token, kind) = marker
        val close = text.indexOf(token, index + token.length)
        if (close <= index + token.length) {
            appendNormal(token)
            index += token.length
        } else {
            result += MarkdownInline(text.substring(index + token.length, close), kind)
            index = close + token.length
        }
    }
    return result
}

private val BULLET_REGEX = Regex("^[-+*]\\s+")
private val NUMBER_REGEX = Regex("^\\d+[.)]\\s+")
private val HORIZONTAL_RULE_REGEX = Regex("^(?:-{3,}|\\*{3,}|_{3,})$")
private val TABLE_SEPARATOR_CELL = Regex("^:?-{3,}:?$")
private val COLOR_SPAN_OPEN = Regex("<span\\s+style\\s*=\\s*[\"']\\s*color\\s*:\\s*(#[0-9a-fA-F]{6}|#[0-9a-fA-F]{8})\\s*;?\\s*[\"']\\s*>", RegexOption.IGNORE_CASE)
private val COLOR_SPAN_CLOSE = Regex("</span\\s*>", RegexOption.IGNORE_CASE)

private fun looksLikeTableRow(line: String): Boolean = line.count { it == '|' } >= 2

private fun parseTableRow(line: String): List<String> = line
    .trim()
    .removePrefix("|")
    .removeSuffix("|")
    .split('|')
    .map { it.trim() }

private fun isTableSeparator(line: String): Boolean {
    val cells = parseTableRow(line)
    return cells.isNotEmpty() && cells.all(TABLE_SEPARATOR_CELL::matches)
}
