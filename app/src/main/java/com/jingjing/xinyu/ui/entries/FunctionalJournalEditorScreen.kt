package com.jingjing.xinyu.ui.entries

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.domain.model.BlockType
import com.jingjing.xinyu.domain.model.DocumentBlock
import com.jingjing.xinyu.domain.model.EntryKind
import com.jingjing.xinyu.domain.model.InlineMark
import com.jingjing.xinyu.domain.model.InlineMarkType
import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.model.RichDocumentCodec
import com.jingjing.xinyu.domain.model.addColor
import com.jingjing.xinyu.domain.model.addFontScale
import com.jingjing.xinyu.domain.model.toggleMark
import com.jingjing.xinyu.domain.model.trimMarksToText
import com.jingjing.xinyu.domain.model.withEditedText
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.LocalFileImage
import com.jingjing.xinyu.ui.theme.InkBlue
import com.jingjing.xinyu.ui.theme.Paper
import com.jingjing.xinyu.ui.theme.PaperWhite
import com.jingjing.xinyu.ui.theme.RoseDust
import java.util.UUID

@Composable
fun FunctionalJournalEditorScreen(
    entryId: String?,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val entryFlow = remember(entryId) { entryId?.let(viewModel::observeEntry) }
    val existing by entryFlow?.collectAsStateWithLifecycle(initialValue = null)
        ?: remember { mutableStateOf(null) }
    var title by remember(entryId) { mutableStateOf("") }
    var document by remember(entryId) { mutableStateOf(RichDocument()) }
    var activeBlockId by remember(entryId) { mutableStateOf<String?>(null) }
    var initialized by remember(entryId) { mutableStateOf(false) }
    val textValues = remember(entryId) { mutableStateMapOf<String, TextFieldValue>() }

    LaunchedEffect(entryId, existing) {
        if (!initialized && (entryId == null || existing != null)) {
            val loaded = existing
            title = loaded?.title.orEmpty()
            document = RichDocumentCodec.decode(loaded?.documentJson.orEmpty(), loaded?.plainText.orEmpty())
            textValues.clear()
            document.blocks.filter { it.type.isText() }.forEach { block ->
                textValues[block.id] = TextFieldValue(block.text)
            }
            activeBlockId = document.blocks.firstOrNull { it.type.isText() }?.id
            initialized = true
        }
    }

    fun updateBlock(id: String, transform: (DocumentBlock) -> DocumentBlock) {
        document = document.copy(blocks = document.blocks.map { if (it.id == id) transform(it) else it })
    }

    fun selectedRange(): IntRange? {
        val value = activeBlockId?.let(textValues::get) ?: return null
        if (!value.selection.collapsed) {
            val start = minOf(value.selection.start, value.selection.end)
            val endExclusive = maxOf(value.selection.start, value.selection.end)
            return start until endExclusive
        }
        return currentWordOrLine(value.text, value.selection.start)
    }

    fun applyInline(transform: (DocumentBlock, Int, Int) -> DocumentBlock) {
        val id = activeBlockId ?: return
        val range = selectedRange()
        if (range == null || range.isEmpty()) {
            viewModel.report("请先选择文字，或把光标放在一个词中")
            return
        }
        updateBlock(id) { block -> transform(block, range.first, range.last + 1) }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            viewModel.copyImage(it, "journal") { path ->
                val image = DocumentBlock(type = BlockType.IMAGE, imagePath = path)
                document = document.copy(blocks = document.blocks + image + DocumentBlock())
                textValues[document.blocks.last().id] = TextFieldValue("")
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Paper).imePadding()) {
        Surface(color = PaperWhite, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                Column(Modifier.weight(1f)) {
                    Text(if (entryId == null) "新日记" else "编辑日记", style = MaterialTheme.typography.titleMedium)
                    Text("格式只作用于当前块或所选文字", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = {
                    val synchronized = document.copy(blocks = document.blocks.map { block ->
                        textValues[block.id]?.let { block.copy(text = it.text).trimMarksToText() } ?: block
                    })
                    viewModel.saveEntry(entryId, existing?.kind ?: EntryKind.JOURNAL, title, synchronized) { onBack() }
                }) { Text("保存") }
            }
        }

        FormatToolbar(
            onType = { type -> activeBlockId?.let { id -> updateBlock(id) { it.copy(type = type) } } },
            onBold = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.BOLD) } },
            onItalic = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.ITALIC) } },
            onUnderline = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.UNDERLINE) } },
            onStrike = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.STRIKETHROUGH) } },
            onSmall = { applyInline { block, start, end -> block.addFontScale(start, end, 0.86f) } },
            onLarge = { applyInline { block, start, end -> block.addFontScale(start, end, 1.28f) } },
            onBlue = { applyInline { block, start, end -> block.addColor(start, end, 0xFF747BA8) } },
            onRose = { applyInline { block, start, end -> block.addColor(start, end, 0xFFC28FA4) } },
            onDivider = {
                document = document.copy(blocks = document.blocks + DocumentBlock(type = BlockType.DIVIDER) + DocumentBlock())
                val last = document.blocks.last()
                textValues[last.id] = TextFieldValue("")
                activeBlockId = last.id
            },
            onImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        )

        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("给今天一个题目") },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    shape = RoundedCornerShape(16.dp),
                )
            }
            items(document.blocks.size, key = { document.blocks[it].id }) { index ->
                val block = document.blocks[index]
                when (block.type) {
                    BlockType.IMAGE -> {
                        Column {
                            block.imagePath?.let { path ->
                                LocalFileImage(
                                    path = path,
                                    contentDescription = "日记插图",
                                    modifier = Modifier.fillMaxWidth().height(220.dp).background(PaperWhite, RoundedCornerShape(18.dp)),
                                )
                            }
                            OutlinedTextField(
                                value = block.caption,
                                onValueChange = { caption -> updateBlock(block.id) { it.copy(caption = caption) } },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("图片说明（可选）") },
                                singleLine = true,
                            )
                        }
                    }
                    BlockType.DIVIDER -> Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)))
                    else -> {
                        RichTextBlock(
                            block = block,
                            value = textValues[block.id] ?: TextFieldValue(block.text),
                            active = activeBlockId == block.id,
                            onChange = { value ->
                                textValues[block.id] = value
                                activeBlockId = block.id
                                updateBlock(block.id) { it.withEditedText(value.text) }
                            },
                            onFocus = { activeBlockId = block.id },
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        val block = DocumentBlock()
                        document = document.copy(blocks = document.blocks + block)
                        textValues[block.id] = TextFieldValue("")
                        activeBlockId = block.id
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.size(7.dp))
                    Text("添加一段")
                }
            }
            item { Spacer(Modifier.height(36.dp)) }
        }
    }
}

@Composable
private fun FormatToolbar(
    onType: (BlockType) -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onStrike: () -> Unit,
    onSmall: () -> Unit,
    onLarge: () -> Unit,
    onBlue: () -> Unit,
    onRose: () -> Unit,
    onDivider: () -> Unit,
    onImage: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(PaperWhite).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ToolButton("正文") { onType(BlockType.BODY) }
        ToolButton("标题") { onType(BlockType.TITLE) }
        ToolButton("小标题") { onType(BlockType.HEADING) }
        ToolButton("引用") { onType(BlockType.QUOTE) }
        ToolButton("清单") { onType(BlockType.CHECKLIST) }
        ToolButton("B", FontWeight.Bold, onBold)
        ToolButton("I", FontWeight.Normal, onItalic)
        ToolButton("U", FontWeight.Normal, onUnderline)
        ToolButton("S", FontWeight.Normal, onStrike)
        ToolButton("小字", onClick = onSmall)
        ToolButton("大字", onClick = onLarge)
        ToolButton("雾蓝", onClick = onBlue)
        ToolButton("玫瑰", onClick = onRose)
        ToolButton("分隔线", onClick = onDivider)
        Surface(
            modifier = Modifier.size(48.dp).clickable(onClick = onImage),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
        ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, contentDescription = "添加图片") } }
    }
}

@Composable
private fun ToolButton(text: String, weight: FontWeight = FontWeight.Normal, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.height(48.dp).clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
    ) { Box(Modifier.padding(horizontal = 13.dp), contentAlignment = Alignment.Center) { Text(text, fontWeight = weight) } }
}

@Composable
private fun RichTextBlock(
    block: DocumentBlock,
    value: TextFieldValue,
    active: Boolean,
    onChange: (TextFieldValue) -> Unit,
    onFocus: () -> Unit,
) {
    val background = if (active) PaperWhite else PaperWhite.copy(alpha = 0.72f)
    Surface(
        color = background,
        shape = RoundedCornerShape(if (block.type == BlockType.QUOTE) 8.dp else 16.dp),
        border = if (block.type == BlockType.QUOTE) BorderStroke(2.dp, InkBlue.copy(alpha = 0.55f)) else null,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
            if (block.type == BlockType.CHECKLIST) Text(if (block.checked) "☑" else "☐", modifier = Modifier.padding(end = 8.dp))
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.weight(1f).onFocusChanged { if (it.isFocused) onFocus() },
                textStyle = block.textStyle().copy(color = MaterialTheme.colorScheme.onSurface),
                visualTransformation = MarkVisualTransformation(block.marks),
                keyboardActions = KeyboardActions(),
                decorationBox = { inner ->
                    Box {
                        if (value.text.isEmpty()) Text("写下这一段……", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), style = block.textStyle())
                        inner()
                    }
                },
            )
        }
    }
}

private class MarkVisualTransformation(private val marks: List<InlineMark>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val builder = AnnotatedString.Builder(text)
        marks.forEach { mark ->
            val start = mark.start.coerceIn(0, text.length)
            val end = mark.end.coerceIn(start, text.length)
            if (end > start) {
                builder.addStyle(
                    SpanStyle(
                        fontWeight = if (mark.type == InlineMarkType.BOLD) FontWeight.Bold else null,
                        fontStyle = if (mark.type == InlineMarkType.ITALIC) FontStyle.Italic else null,
                        textDecoration = when (mark.type) {
                            InlineMarkType.UNDERLINE -> TextDecoration.Underline
                            InlineMarkType.STRIKETHROUGH -> TextDecoration.LineThrough
                            else -> null
                        },
                        color = mark.colorArgb?.let(::Color) ?: Color.Unspecified,
                        fontSize = mark.fontScale?.em ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                    ),
                    start,
                    end,
                )
            }
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

@Composable
private fun DocumentBlock.textStyle(): TextStyle = when (type) {
    BlockType.TITLE -> MaterialTheme.typography.headlineSmall
    BlockType.HEADING -> MaterialTheme.typography.titleLarge
    BlockType.QUOTE -> MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)
    else -> MaterialTheme.typography.bodyLarge
}

private fun BlockType.isText(): Boolean = this !in setOf(BlockType.IMAGE, BlockType.DIVIDER)

private fun currentWordOrLine(text: String, cursor: Int): IntRange? {
    if (text.isEmpty()) return null
    val position = cursor.coerceIn(0, text.length)
    val probe = if (position == text.length) position - 1 else position
    if (probe < 0) return null
    if (!text[probe].isWhitespace()) {
        var start = probe
        var end = probe + 1
        while (start > 0 && !text[start - 1].isWhitespace()) start--
        while (end < text.length && !text[end].isWhitespace()) end++
        return start until end
    }
    val lineStart = text.lastIndexOf('\n', startIndex = (position - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val lineEnd = text.indexOf('\n', startIndex = position).let { if (it < 0) text.length else it }
    return if (lineEnd > lineStart) lineStart until lineEnd else null
}
