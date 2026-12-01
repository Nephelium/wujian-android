package com.jingjing.xinyu.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class OrphanFilePolicyTest {
    private val now = 10L * 24 * 60 * 60 * 1000
    private val old = now - OrphanFilePolicy.GRACE_PERIOD_MILLIS - 1
    private val fresh = now - 60_000

    @Test fun onlyOldUnreferencedFilesAreOrphans() {
        val files = listOf(
            StoredFile("/data/files/attachments/journal/a.jpg", 10, old),
            StoredFile("/data/files/attachments/journal/b.jpg", 20, old),
            StoredFile("/data/files/attachments/journal/draft.jpg", 30, fresh),
        )
        val orphans = OrphanFilePolicy.orphans(files, setOf("/data/files/attachments/journal/a.jpg"), now)
        assertEquals(listOf("/data/files/attachments/journal/b.jpg"), orphans.map { it.path })
    }

    @Test fun referencesAreComparedAfterNormalisation() {
        val files = listOf(StoredFile("/data/files/attachments/x/../journal/a.jpg", 10, old))
        assertEquals(emptyList<StoredFile>(), OrphanFilePolicy.orphans(files, setOf("/data/files/attachments/journal/a.jpg"), now))
    }

    @Test fun referencesAreFoundInDocumentsArraysAndUndoSnapshots() {
        val document = RichDocumentCodec.encode(RichDocument(blocks = listOf(
            DocumentBlock(text = "正文"),
            DocumentBlock(type = BlockType.IMAGE, imagePath = "/img/in-doc.jpg"),
            DocumentBlock(type = BlockType.IMAGE, imagePath = "drawable://bundled"),
        )))
        assertEquals(listOf("/img/in-doc.jpg"), OrphanFilePolicy.pathsFromDocument(document))
        assertEquals(listOf("/img/a.jpg", "/img/b.jpg"), OrphanFilePolicy.pathsFromJsonArray("[\"/img/a.jpg\",\"/img/b.jpg\"]"))
        assertEquals(emptyList<String>(), OrphanFilePolicy.pathsFromJsonArray("not json"))
        val snapshot = org.json.JSONObject().put("documentJson", document).toString()
        assertEquals(listOf("/img/in-doc.jpg"), OrphanFilePolicy.pathsFromActionSnapshot(snapshot))
    }
}
