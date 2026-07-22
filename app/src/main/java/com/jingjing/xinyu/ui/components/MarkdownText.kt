package com.jingjing.xinyu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.domain.model.MarkdownBlock
import com.jingjing.xinyu.domain.model.MarkdownBlockKind
import com.jingjing.xinyu.domain.model.MarkdownInlineKind
import com.jingjing.xinyu.domain.model.parseMarkdown
import com.jingjing.xinyu.domain.model.parseMarkdownInline

@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    compact: Boolean = false,
) {
    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            parseMarkdown(text).forEach { block -> MarkdownBlockView(block, color, compact) }
        }
    }
}

@Composable
private fun MarkdownBlockView(block: MarkdownBlock, color: Color, compact: Boolean) {
    val annotated = markdownAnnotatedString(block.text, color)
    when (block.kind) {
        MarkdownBlockKind.HEADING_1 -> Text(annotated, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        MarkdownBlockKind.HEADING_2 -> Text(annotated, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        MarkdownBlockKind.HEADING_3 -> Text(annotated, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        MarkdownBlockKind.BULLET, MarkdownBlockKind.NUMBERED -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(block.prefix, modifier = Modifier.padding(end = 8.dp), color = color, fontWeight = FontWeight.SemiBold)
            Text(annotated, modifier = Modifier.weight(1f), style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge)
        }
        MarkdownBlockKind.QUOTE -> Row(Modifier.fillMaxWidth()) {
            Box(Modifier.padding(end = 10.dp).size(width = 3.dp, height = 34.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
            Text(annotated, modifier = Modifier.weight(1f), style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
        }
        MarkdownBlockKind.CODE -> Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Text(block.text, modifier = Modifier.padding(10.dp), color = color, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
        }
        MarkdownBlockKind.TABLE -> MarkdownTable(block.tableRows, color, compact)
        MarkdownBlockKind.HORIZONTAL_RULE -> HorizontalDivider(
            modifier = Modifier.padding(vertical = 5.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = .45f),
        )
        MarkdownBlockKind.PARAGRAPH -> Text(annotated, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun markdownAnnotatedString(text: String, fallbackColor: Color) = buildAnnotatedString {
    parseMarkdownInline(text).forEach { inline ->
        val start = length
        append(inline.text)
        val inlineColor = inline.colorHex?.toSafeComposeColor() ?: fallbackColor
        addStyle(
            when (inline.kind) {
                MarkdownInlineKind.NORMAL -> SpanStyle(color = inlineColor)
                MarkdownInlineKind.BOLD -> SpanStyle(color = inlineColor, fontWeight = FontWeight.Bold)
                MarkdownInlineKind.ITALIC -> SpanStyle(color = inlineColor, fontStyle = FontStyle.Italic)
                MarkdownInlineKind.CODE -> SpanStyle(color = inlineColor, fontFamily = FontFamily.Monospace, background = MaterialTheme.colorScheme.surfaceVariant)
                MarkdownInlineKind.STRIKETHROUGH -> SpanStyle(color = inlineColor, textDecoration = TextDecoration.LineThrough)
                MarkdownInlineKind.ACTION -> SpanStyle(color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
            },
            start,
            length,
        )
    }
}

@Composable
private fun MarkdownTable(rows: List<List<String>>, color: Color, compact: Boolean) {
    if (rows.isEmpty()) return
    val columns = rows.maxOf { it.size }.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        rows.forEachIndexed { rowIndex, row ->
            Row {
                repeat(columns) { columnIndex ->
                    Surface(
                        modifier = Modifier.width(132.dp),
                        color = if (rowIndex == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f) else MaterialTheme.colorScheme.surface.copy(alpha = .4f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = .55f)),
                    ) {
                        Text(
                            markdownAnnotatedString(row.getOrNull(columnIndex).orEmpty(), color),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

private fun String.toSafeComposeColor(): Color? = runCatching {
    Color(android.graphics.Color.parseColor(this))
}.getOrNull()
