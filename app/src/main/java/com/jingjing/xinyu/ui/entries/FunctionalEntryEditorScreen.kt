package com.jingjing.xinyu.ui.entries

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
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
import com.jingjing.xinyu.domain.model.addTableColumn
import com.jingjing.xinyu.domain.model.addTableRow
import com.jingjing.xinyu.domain.model.clearColor
import com.jingjing.xinyu.domain.model.insertDividerAfter
import com.jingjing.xinyu.domain.model.insertTableAfter
import com.jingjing.xinyu.domain.model.removeDivider
import com.jingjing.xinyu.domain.model.removeTableColumn
import com.jingjing.xinyu.domain.model.removeTableRow
import com.jingjing.xinyu.domain.model.restyleSelection
import com.jingjing.xinyu.domain.model.toggleMark
import com.jingjing.xinyu.domain.model.trimMarksToText
import com.jingjing.xinyu.domain.model.withEditedText
import com.jingjing.xinyu.domain.model.updateTableCell
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.components.LocalFileImage
import com.jingjing.xinyu.ui.components.StatusPill
import com.jingjing.xinyu.ui.home.CalendarItemEditorDialog
import com.jingjing.xinyu.ui.theme.LavenderMist
import com.jingjing.xinyu.ui.theme.MoonMist
import com.jingjing.xinyu.ui.theme.RoseMist
import com.jingjing.xinyu.ui.theme.SageMist
import java.time.format.DateTimeFormatter

private val EntryKindStateSaver = Saver<EntryKind, String>(
    save = { kind -> kind.name },
    restore = { value -> runCatching { EntryKind.valueOf(value) }.getOrDefault(EntryKind.JOURNAL) },
)

@Composable
fun FunctionalEntryEditorScreen(
    entryId: String?,
    initialKind: EntryKind,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val draftId = rememberSaveable(entryId) { java.util.UUID.randomUUID().toString() }
    val draftStore = remember(draftId) { EditorRecovery(context.filesDir, draftId, viewModel::report) }
    val documentSaver = remember(draftStore) {
        Saver<RichDocument, String>(
            save = { draftStore.save("document", RichDocumentCodec.encode(it)) },
            restore = { draftStore.restore("document", it)?.let { json -> RichDocumentCodec.decode(json) } },
        )
    }
    val titleSaver = remember(draftStore) {
        Saver<String, String>(save = { draftStore.save("title", it) }, restore = { draftStore.restore("title", it) })
    }
    fun closePage() {
        draftStore.clear()
        onBack()
    }
    val entryFlow = remember(entryId) { entryId?.let(viewModel::observeEntry) }
    val existing by entryFlow?.collectAsStateWithLifecycle(initialValue = null) ?: remember { mutableStateOf(null) }
    var title by rememberSaveable(entryId, stateSaver = titleSaver) { mutableStateOf("") }
    var kind by rememberSaveable(entryId, stateSaver = EntryKindStateSaver) { mutableStateOf(initialKind) }
    var document by rememberSaveable(entryId, stateSaver = documentSaver) { mutableStateOf(RichDocument()) }
    var activeBlockId by rememberSaveable(entryId) { mutableStateOf<String?>(null) }
    var baselineTitle by rememberSaveable(entryId) { mutableStateOf("") }
    var baselineKind by rememberSaveable(entryId, stateSaver = EntryKindStateSaver) { mutableStateOf(initialKind) }
    var baselineDocument by rememberSaveable(entryId) { mutableStateOf("") }
    var expectedRevision by rememberSaveable(entryId) { mutableStateOf<Int?>(null) }
    var confirmLeave by rememberSaveable(entryId) { mutableStateOf(false) }
    var saving by remember(entryId) { mutableStateOf(false) }
    var initialized by rememberSaveable(entryId) { mutableStateOf(false) }
    var editing by rememberSaveable(entryId) { mutableStateOf(entryId == null) }
    var showTableDialog by rememberSaveable(entryId) { mutableStateOf(false) }
    var showCalendarDialog by rememberSaveable(entryId) { mutableStateOf(false) }
    val textValues = remember(entryId) { mutableStateMapOf<String, TextFieldValue>() }

    fun loadDocument(source: RichDocument) {
        document = source
        textValues.clear()
        source.blocks.filter(DocumentBlock::isText).forEach { block -> textValues[block.id] = TextFieldValue(block.text) }
        activeBlockId = source.blocks.firstOrNull(DocumentBlock::isText)?.id
    }

    LaunchedEffect(entryId, existing) {
        if (initialized && textValues.isEmpty()) {
            document.blocks.filter(DocumentBlock::isText).forEach { block ->
                val selection = if (block.id == activeBlockId) TextRange(block.text.length) else TextRange.Zero
                textValues[block.id] = TextFieldValue(block.text, selection)
            }
            if (activeBlockId !in textValues.keys) {
                activeBlockId = document.blocks.firstOrNull(DocumentBlock::isText)?.id
            }
        }
        if (!initialized && (entryId == null || existing != null)) {
            val loaded = existing
            title = loaded?.title.orEmpty()
            kind = loaded?.kind ?: initialKind
            loadDocument(RichDocumentCodec.decode(loaded?.documentJson.orEmpty(), loaded?.plainText.orEmpty()))
            baselineTitle = draftStore.fingerprint(title)
            baselineKind = kind
            baselineDocument = draftStore.fingerprint(RichDocumentCodec.encode(document))
            expectedRevision = loaded?.revision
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
            val end = maxOf(value.selection.start, value.selection.end)
            return start until end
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

    fun applyBlockType(type: BlockType) {
        val id = activeBlockId ?: return
        val value = textValues[id] ?: return
        val updated = document.restyleSelection(id, value.selection.start, value.selection.end, type)
        document = updated
        textValues.clear()
        updated.blocks.filter(DocumentBlock::isText).forEach { block ->
            textValues[block.id] = TextFieldValue(block.text, if (block.id == id) TextRange(block.text.length) else TextRange.Zero)
        }
        activeBlockId = id
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            viewModel.copyImage(it, "journal") { path ->
                val image = DocumentBlock(type = BlockType.IMAGE, imagePath = path, imageWidthFraction = 1f)
                val body = DocumentBlock()
                val activeIndex = document.blocks.indexOfFirst { block -> block.id == activeBlockId }
                val insertion = if (activeIndex < 0) document.blocks.size else activeIndex + 1
                val next = document.blocks.toMutableList().apply {
                    add(insertion, image)
                    add(insertion + 1, body)
                }
                document = document.copy(blocks = next)
                textValues[body.id] = TextFieldValue("")
                activeBlockId = body.id
            }
        }
    }

    fun synchronizedDocument(): RichDocument = document.copy(
        blocks = document.blocks.map { block -> textValues[block.id]?.let { block.copy(text = it.text).trimMarksToText() } ?: block },
    )

    fun leaveEditor() {
        confirmLeave = false
        if (entryId == null) closePage()
        else {
            val loaded = existing
            title = loaded?.title.orEmpty()
            kind = loaded?.kind ?: initialKind
            loadDocument(RichDocumentCodec.decode(loaded?.documentJson.orEmpty(), loaded?.plainText.orEmpty()))
            baselineTitle = draftStore.fingerprint(title)
            baselineKind = kind
            baselineDocument = draftStore.fingerprint(RichDocumentCodec.encode(document))
            expectedRevision = loaded?.revision
            editing = false
        }
    }

    fun requestLeave() {
        if (saving) return
        if (!editing) closePage()
        else if (draftStore.fingerprint(title) != baselineTitle || kind != baselineKind ||
            draftStore.fingerprint(RichDocumentCodec.encode(synchronizedDocument())) != baselineDocument) confirmLeave = true
        else leaveEditor()
    }

    fun saveDocument() {
        if (saving || !initialized) return
        saving = true
        val savedDocument = synchronizedDocument()
        viewModel.saveEntry(
            entryId, kind, title, savedDocument,
            expectedRevision = expectedRevision,
            onFailure = { saving = false },
        ) { saved ->
            saving = false
            confirmLeave = false
            title = saved.title
            document = savedDocument
            expectedRevision = saved.revision
            baselineTitle = draftStore.fingerprint(title)
            baselineKind = kind
            baselineDocument = draftStore.fingerprint(RichDocumentCodec.encode(document))
            if (entryId == null) closePage() else editing = false
        }
    }

    BackHandler { requestLeave() }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { if (!saving) confirmLeave = false },
            title = { Text("这页还有未保存的文字") },
            text = { Text("保存后再离开，或继续写。放弃修改会恢复到上次保存的内容。") },
            confirmButton = { TextButton(onClick = { saveDocument() }, enabled = !saving) { Text(if (saving) "正在保存…" else "保存并返回") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { leaveEditor() }, enabled = !saving) { Text("放弃修改") }
                    TextButton(onClick = { confirmLeave = false }, enabled = !saving) { Text("继续编辑") }
                }
            },
        )
    }

    if (showTableDialog) {
        TableSizeDialog(
            onDismiss = { showTableDialog = false },
            onInsert = { rows, columns ->
                document = document.insertTableAfter(activeBlockId, rows, columns)
                showTableDialog = false
            },
        )
    }
    if (showCalendarDialog) {
        CalendarItemEditorDialog(
            initial = null,
            onDismiss = { showCalendarDialog = false },
            onSave = { item -> viewModel.saveCalendarItem(item) { showCalendarDialog = false } },
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 0.dp) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { requestLeave() }, enabled = !saving) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Column(Modifier.weight(1f)) {
                    Text(if (editing) "${if (entryId == null) "新建" else "编辑"}${kind.displayName()}" else kind.displayName(), style = MaterialTheme.typography.titleMedium)
                    Text(if (editing) "写下今天，也留一点空白" else "一页留下来的时光", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showCalendarDialog = true }) {
                    Icon(Icons.Filled.DateRange, contentDescription = "添加日程")
                }
                if (editing) {
                    TextButton(onClick = { saveDocument() }, enabled = !saving && initialized) {
                        Text(if (saving) "保存中…" else "保存")
                    }
                } else {
                    TextButton(onClick = { editing = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("编辑")
                    }
                }
            }
        }

        if (editing) {
            EntryFormatToolbar(
                onType = ::applyBlockType,
                onBold = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.BOLD) } },
                onItalic = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.ITALIC) } },
                onUnderline = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.UNDERLINE) } },
                onStrike = { applyInline { block, start, end -> block.toggleMark(start, end, InlineMarkType.STRIKETHROUGH) } },
                onSmall = { applyInline { block, start, end -> block.addFontScale(start, end, 0.86f) } },
                onLarge = { applyInline { block, start, end -> block.addFontScale(start, end, 1.28f) } },
                onColor = { argb ->
                    applyInline { block, start, end -> if (argb == null) block.clearColor(start, end) else block.addColor(start, end, argb) }
                },
                onDivider = {
                    document = document.insertDividerAfter(activeBlockId)
                },
                onTable = { showTableDialog = true },
                onImage = { imagePicker.launch("image/*") },
            )
            EditorBody(
                title = title,
                onTitleChange = { title = it },
                kind = kind,
                onKindChange = { kind = it },
                document = document,
                textValues = textValues,
                activeBlockId = activeBlockId,
                onActive = { activeBlockId = it },
                onBlockChange = { id, value ->
                    textValues[id] = value
                    activeBlockId = id
                    updateBlock(id) { it.withEditedText(value.text) }
                },
                onUpdateBlock = ::updateBlock,
                onAddBlock = {
                    val block = DocumentBlock()
                    document = document.copy(blocks = document.blocks + block)
                    textValues[block.id] = TextFieldValue("")
                    activeBlockId = block.id
                },
                onRemoveBlock = { id ->
                    val nextDocument = if (document.blocks.any { it.id == id && it.type == BlockType.DIVIDER }) {
                        document.removeDivider(id)
                    } else {
                        document.copy(blocks = document.blocks.filterNot { it.id == id }.ifEmpty { listOf(DocumentBlock()) })
                    }
                    val next = nextDocument.blocks
                    document = nextDocument
                    textValues.remove(id)
                    next.filter(DocumentBlock::isText).forEach { block -> textValues.putIfAbsent(block.id, TextFieldValue(block.text)) }
                    activeBlockId = next.firstOrNull(DocumentBlock::isText)?.id
                },
            )
        } else {
            EntryPreview(title = title, kind = kind, updatedAt = existing?.updatedAt?.format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")), document = document)
        }
    }
}

@Composable
private fun EditorBody(
    title: String,
    onTitleChange: (String) -> Unit,
    kind: EntryKind,
    onKindChange: (EntryKind) -> Unit,
    document: RichDocument,
    textValues: Map<String, TextFieldValue>,
    activeBlockId: String?,
    onActive: (String) -> Unit,
    onBlockChange: (String, TextFieldValue) -> Unit,
    onUpdateBlock: (String, (DocumentBlock) -> DocumentBlock) -> Unit,
    onAddBlock: () -> Unit,
    onRemoveBlock: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("给这条记录一个题目") },
                textStyle = MaterialTheme.typography.headlineSmall,
                shape = RoundedCornerShape(16.dp),
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("记录种类", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    listOf(EntryKind.JOURNAL, EntryKind.NOTE, EntryKind.IDEA).forEach { option ->
                        Surface(
                            modifier = Modifier.clickable { onKindChange(option) },
                            color = if (kind == option) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (kind == option) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(option.displayName(), modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        itemsIndexed(document.blocks, key = { _, block -> block.id }) { index, block ->
            when (block.type) {
                BlockType.IMAGE -> ImageEditorBlock(block, onUpdateBlock, onRemoveBlock)
                BlockType.DIVIDER -> DividerEditorBlock(block, onRemoveBlock)
                BlockType.TABLE -> TableEditorBlock(block, onUpdateBlock, onRemoveBlock)
                else -> EntryRichTextBlock(
                    block = block,
                    value = textValues[block.id] ?: TextFieldValue(block.text),
                    active = activeBlockId == block.id,
                    emphasized = index == 0,
                    onChange = { onBlockChange(block.id, it) },
                    onFocus = { onActive(block.id) },
                )
            }
        }
        item {
            Button(onClick = onAddBlock, modifier = Modifier.fillMaxWidth()) { Text("添加一段") }
        }
        item { Spacer(Modifier.height(36.dp)) }
    }
}

@Composable
private fun DividerEditorBlock(block: DocumentBlock, onRemoveBlock: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)))
        TextButton(onClick = { onRemoveBlock(block.id) }) {
            Text("删除分隔线", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ImageEditorBlock(
    block: DocumentBlock,
    onUpdateBlock: (String, (DocumentBlock) -> DocumentBlock) -> Unit,
    onRemoveBlock: (String) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            block.imagePath?.let { path ->
                LocalFileImage(path, "日记插图", Modifier.fillMaxWidth(block.imageWidthFraction).height(220.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(15.dp)))
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("小" to 0.55f, "中" to 0.78f, "满宽" to 1f).forEach { (label, width) ->
                    Surface(
                        modifier = Modifier.clickable { onUpdateBlock(block.id) { it.copy(imageWidthFraction = width) } },
                        color = if (block.imageWidthFraction == width) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (block.imageWidthFraction == width) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(11.dp),
                    ) { Text(label, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium) }
                }
                TextButton(onClick = { onRemoveBlock(block.id) }) { Text("移除") }
            }
        }
    }
}

@Composable
private fun TableSizeDialog(
    onDismiss: () -> Unit,
    onInsert: (Int, Int) -> Unit,
) {
    var rows by remember { mutableStateOf(3) }
    var columns by remember { mutableStateOf(3) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("插入表格") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TableDimensionPicker("行数", rows, 1..10) { rows = it }
                TableDimensionPicker("列数", columns, 1..8) { columns = it }
                Text("插入后可以继续添加或删除行列。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(onClick = { onInsert(rows, columns) }) { Text("插入 ${rows}×${columns} 表格") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun TableDimensionPicker(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { onChange((value - 1).coerceAtLeast(range.first)) }, enabled = value > range.first) { Text("−") }
        Text(value.toString(), Modifier.width(36.dp), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { onChange((value + 1).coerceAtMost(range.last)) }, enabled = value < range.last) { Text("＋") }
    }
}

@Composable
private fun TableEditorBlock(
    block: DocumentBlock,
    onUpdateBlock: (String, (DocumentBlock) -> DocumentBlock) -> Unit,
    onRemoveBlock: (String) -> Unit,
) {
    val rows = block.tableRows.ifEmpty { listOf(listOf("")) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .5f)),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                rows.forEachIndexed { rowIndex, row ->
                    Row {
                        row.forEachIndexed { columnIndex, cell ->
                            OutlinedTextField(
                                value = cell,
                                onValueChange = { value ->
                                    onUpdateBlock(block.id) { it.updateTableCell(rowIndex, columnIndex, value) }
                                },
                                modifier = Modifier.width(132.dp),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                minLines = 1,
                                maxLines = 4,
                                placeholder = { Text(if (rowIndex == 0) "表头" else "内容") },
                                shape = RoundedCornerShape(0.dp),
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onUpdateBlock(block.id, DocumentBlock::addTableRow) }, enabled = rows.size < 10) { Text("＋行") }
                TextButton(onClick = { onUpdateBlock(block.id, DocumentBlock::addTableColumn) }, enabled = rows.first().size < 8) { Text("＋列") }
                TextButton(onClick = { onUpdateBlock(block.id, DocumentBlock::removeTableRow) }, enabled = rows.size > 1) { Text("−行") }
                TextButton(onClick = { onUpdateBlock(block.id, DocumentBlock::removeTableColumn) }, enabled = rows.first().size > 1) { Text("−列") }
                TextButton(onClick = { onRemoveBlock(block.id) }) { Text("删除表格", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun RichTablePreview(rows: List<List<String>>) {
    if (rows.isEmpty()) return
    val columns = rows.maxOf { it.size }.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        rows.forEachIndexed { rowIndex, row ->
            Row {
                repeat(columns) { columnIndex ->
                    Surface(
                        modifier = Modifier.width(132.dp),
                        color = if (rowIndex == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .48f) else Color.Transparent,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = .55f)),
                    ) {
                        Text(
                            row.getOrNull(columnIndex).orEmpty(),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryFormatToolbar(
    onType: (BlockType) -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onStrike: () -> Unit,
    onSmall: () -> Unit,
    onLarge: () -> Unit,
    onColor: (Long?) -> Unit,
    onDivider: () -> Unit,
    onTable: () -> Unit,
    onImage: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        listOf("正文" to BlockType.BODY, "标题" to BlockType.TITLE, "小标题" to BlockType.HEADING, "引用" to BlockType.QUOTE, "清单" to BlockType.CHECKLIST).forEach { (label, type) ->
            EditorToolButton(label) { onType(type) }
        }
        EditorToolButton("B", FontWeight.Bold, onBold)
        EditorToolButton("I", onClick = onItalic)
        EditorToolButton("U", onClick = onUnderline)
        EditorToolButton("S", onClick = onStrike)
        EditorToolButton("小字", onClick = onSmall)
        EditorToolButton("大字", onClick = onLarge)
        ColorToolButton(onColor)
        EditorToolButton("分隔线", onClick = onDivider)
        EditorToolButton("表格", onClick = onTable)
        Box(Modifier.size(48.dp).clickable(onClick = onImage), contentAlignment = Alignment.Center) {
            Surface(Modifier.size(36.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, contentDescription = "添加图片", modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun ColorToolButton(onColor: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        EditorToolButton("颜色") { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("恢复默认") }, onClick = { expanded = false; onColor(null) })
            TEXT_COLORS.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(18.dp).background(Color(option.argb), CircleShape))
                            Spacer(Modifier.size(10.dp))
                            Text(option.label)
                        }
                    },
                    onClick = { expanded = false; onColor(option.argb) },
                )
            }
        }
    }
}

private data class TextColorOption(val label: String, val argb: Long)
private val TEXT_COLORS = listOf(
    TextColorOption("墨灰", 0xFF3B3C4D),
    TextColorOption("雾蓝", 0xFF747BA8),
    TextColorOption("深蓝", 0xFF475A78),
    TextColorOption("梅紫", 0xFF8B7CAA),
    TextColorOption("玫瑰", 0xFFC06F8E),
    TextColorOption("松绿", 0xFF648B78),
    TextColorOption("琥珀", 0xFFAD7A3E),
    TextColorOption("砖红", 0xFFA65B55),
)

@Composable
private fun EditorToolButton(text: String, weight: FontWeight = FontWeight.Normal, onClick: () -> Unit) {
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(Modifier.height(36.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
            Box(Modifier.padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
                Text(text, fontWeight = weight, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun EntryRichTextBlock(
    block: DocumentBlock,
    value: TextFieldValue,
    active: Boolean,
    emphasized: Boolean,
    onChange: (TextFieldValue) -> Unit,
    onFocus: () -> Unit,
) {
    Surface(
        color = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(if (block.type == BlockType.QUOTE) 10.dp else 17.dp),
        border = BorderStroke(if (block.type == BlockType.QUOTE) 2.dp else 1.dp, if (block.type == BlockType.QUOTE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.Top) {
            if (block.type == BlockType.CHECKLIST) Text(if (block.checked) "☑" else "☐", modifier = Modifier.padding(end = 8.dp))
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.weight(1f).heightIn(min = if (emphasized) 160.dp else 72.dp).onFocusChanged { if (it.isFocused) onFocus() },
                textStyle = block.entryTextStyle().copy(color = MaterialTheme.colorScheme.onSurface),
                visualTransformation = EntryMarkTransformation(block.marks),
                decorationBox = { inner ->
                    Box {
                        if (value.text.isEmpty()) Text("写下这一段……", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f), style = block.entryTextStyle())
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun EntryPreview(title: String, kind: EntryKind, updatedAt: String?, document: RichDocument) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            StatusPill(kind.displayName(), color = kind.tint())
            Spacer(Modifier.height(12.dp))
            Text(title.ifBlank { "未命名记录" }, style = MaterialTheme.typography.headlineMedium)
            updatedAt?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(10.dp))
        }
        itemsIndexed(document.blocks, key = { _, block -> block.id }) { _, block -> PreviewBlock(block) }
        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
private fun PreviewBlock(block: DocumentBlock) {
    when (block.type) {
        BlockType.IMAGE -> block.imagePath?.let { path ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LocalFileImage(path, "日记插图", Modifier.fillMaxWidth(block.imageWidthFraction).height(230.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(17.dp)))
            }
        }
        BlockType.DIVIDER -> Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)))
        BlockType.TABLE -> RichTablePreview(block.tableRows)
        else -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            if (block.type == BlockType.QUOTE) Box(Modifier.padding(end = 12.dp).size(width = 3.dp, height = 42.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
            if (block.type == BlockType.CHECKLIST) Text(if (block.checked) "☑  " else "☐  ")
            Text(block.toAnnotatedString(), style = block.entryTextStyle(), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private class EntryMarkTransformation(private val marks: List<InlineMark>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText = TransformedText(text.withMarks(marks), OffsetMapping.Identity)
}

private fun AnnotatedString.withMarks(marks: List<InlineMark>): AnnotatedString {
    val source = this
    return buildAnnotatedString {
        append(source)
        marks.forEach { mark ->
            val start = mark.start.coerceIn(0, source.length)
            val end = mark.end.coerceIn(start, source.length)
            if (end > start) addStyle(mark.spanStyle(), start, end)
        }
    }
}

private fun DocumentBlock.toAnnotatedString(): AnnotatedString = AnnotatedString(text).withMarks(marks)

private fun InlineMark.spanStyle(): SpanStyle = SpanStyle(
    fontWeight = if (type == InlineMarkType.BOLD) FontWeight.Bold else null,
    fontStyle = if (type == InlineMarkType.ITALIC) FontStyle.Italic else null,
    textDecoration = when (type) {
        InlineMarkType.UNDERLINE -> TextDecoration.Underline
        InlineMarkType.STRIKETHROUGH -> TextDecoration.LineThrough
        else -> null
    },
    color = colorArgb?.let(::Color) ?: Color.Unspecified,
    fontSize = fontScale?.em ?: androidx.compose.ui.unit.TextUnit.Unspecified,
)

@Composable
private fun DocumentBlock.entryTextStyle(): TextStyle = when (type) {
    BlockType.TITLE -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold)
    BlockType.HEADING -> MaterialTheme.typography.titleLarge
    BlockType.QUOTE -> MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)
    else -> MaterialTheme.typography.bodyLarge
}

private fun DocumentBlock.isText(): Boolean = type !in setOf(BlockType.IMAGE, BlockType.DIVIDER, BlockType.TABLE)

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
    val lineStart = if (position == 0) 0 else text.lastIndexOf('\n', position - 1).let { if (it < 0) 0 else it + 1 }
    val lineEnd = text.indexOf('\n', position).let { if (it < 0) text.length else it }
    return if (lineEnd > lineStart) lineStart until lineEnd else null
}

private fun EntryKind.displayName(): String = when (this) {
    EntryKind.JOURNAL -> "日记"
    EntryKind.NOTE -> "备忘"
    EntryKind.IDEA -> "灵感"
    EntryKind.WISH -> "愿望"
}

private fun EntryKind.tint(): Color = when (this) {
    EntryKind.JOURNAL -> LavenderMist
    EntryKind.NOTE -> SageMist
    EntryKind.IDEA -> MoonMist
    EntryKind.WISH -> RoseMist
}
