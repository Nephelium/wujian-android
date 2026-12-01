package com.jingjing.xinyu.domain.ai

import com.jingjing.xinyu.domain.model.RichDocument
import com.jingjing.xinyu.domain.model.withAiPlainText

data class AiEntryEditResult(
    val title: String,
    val document: RichDocument,
)

/**
 * Applies an AI `update_entry` request to a stored record.
 *
 * The saved document is the source of truth. The plain-text index column may be empty for records
 * written by older versions, so it must never stand in for an omitted body: a title-only request
 * keeps the document instance untouched.
 */
object AiEntryEdit {
    fun apply(
        oldTitle: String,
        oldDocument: RichDocument,
        requestedTitle: String?,
        requestedPlainText: String?,
    ): AiEntryEditResult {
        val title = requestedTitle ?: oldTitle
        val document = if (requestedPlainText == null) oldDocument else oldDocument.withAiPlainText(requestedPlainText)
        require(title != oldTitle || document != oldDocument) { "没有实际修改内容" }
        return AiEntryEditResult(title, document)
    }
}
