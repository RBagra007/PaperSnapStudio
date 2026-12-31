package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentLibraryTest {

    private fun sampleDocs(): List<SavedDocument> = listOf(
        SavedDocument(
            id = "doc-1",
            title = "Electricity Bill",
            pages = listOf(
                DocumentPage(
                    id = 1,
                    name = "Front",
                    fileName = "p1.jpg",
                    filter = EnhancementFilter.WHITEPAPER,
                    bwThreshold = 160,
                    text = "Amount due 1250 INR",
                    originalFileName = "orig_p1.jpg",
                    cropApplied = true
                ),
                DocumentPage(id = 2, name = "Back", fileName = "p2.jpg", text = "Payment instructions")
            ),
            selectedPageId = 1,
            nextPageId = 3,
            pdfSettings = PdfExportSettings(
                fileName = "electricity-bill",
                paperSize = PaperSize.LETTER,
                pagesPerSheet = PagesPerSheet.TWO,
                addTextLayer = true
            ),
            createdAtMillis = 1_000L,
            updatedAtMillis = 5_000L,
            folderId = "bills",
            isFavorite = true
        ),
        SavedDocument(
            id = "doc-2",
            title = "Aadhaar Card Copy",
            pages = listOf(DocumentPage(id = 1, name = "ID Front", fileName = "p3.jpg")),
            selectedPageId = 1,
            nextPageId = 2,
            createdAtMillis = 2_000L,
            updatedAtMillis = 9_000L,
            folderId = "ids",
            deletedAtMillis = 12_000L // In Trash
        ),
        SavedDocument(
            id = "doc-3",
            title = "College Notes",
            pages = listOf(
                DocumentPage(id = 1, name = "Ch 1", fileName = "p4.jpg", text = "Thermodynamics"),
                DocumentPage(id = 2, name = "Ch 2", fileName = "p5.jpg", text = "Entropy"),
                DocumentPage(id = 3, name = "Ch 3", fileName = "p6.jpg", text = "Carnot cycle")
            ),
            selectedPageId = 2,
            nextPageId = 4,
            createdAtMillis = 3_000L,
            updatedAtMillis = 3_000L,
            folderId = "notes"
        )
    )

    @Test
    fun encodeDecode_roundTripsV2LibraryWithFoldersAndCropBackup() {
        val folders = listOf(DocumentFolder("bills", "Bills", 0xFF146B57), DocumentFolder("ids", "IDs", 0xFF1D4ED8))
        val snapshot = DocumentLibrarySnapshot(sampleDocs(), activeDocumentId = "doc-1", folders = folders)
        val json = DocumentLibraryCodec.encodeLibrary(snapshot)

        val decoded = DocumentLibraryCodec.decodeLibrary(json, pageFileExists = { it != "p2.jpg" }, pdfFileExists = { false })
        assertEquals(2, decoded.folders.size)
        assertEquals(3, decoded.documents.size)
        assertEquals("doc-1", decoded.activeDocumentId)

        val first = decoded.documents[0]
        assertTrue(first.isFavorite)
        assertEquals("bills", first.folderId)
        assertEquals(EnhancementFilter.WHITEPAPER, first.pages[0].filter)
        assertEquals(160, first.pages[0].bwThreshold)
        assertEquals("orig_p1.jpg", first.pages[0].originalFileName)
        assertEquals(PagesPerSheet.TWO, first.pdfSettings.pagesPerSheet)
        assertEquals(1, first.pages.size) // p2 pruned
        assertNull(first.lastExportedPdfPath)
    }

    @Test
    fun filterAndSort_handlesFoldersFavoritesTrashAndOcrSearch() {
        val docs = sampleDocs()

        // Default All excludes trashed doc-2
        assertEquals(
            listOf("doc-1", "doc-3"),
            DocumentLibraryCodec.filterAndSort(docs, "", DocumentSortOrder.RECENT, LibraryFilter.All).map { it.id }
        )
        assertEquals(
            listOf("doc-1"),
            DocumentLibraryCodec.filterAndSort(docs, "", DocumentSortOrder.RECENT, LibraryFilter.Favorites).map { it.id }
        )
        assertEquals(
            listOf("doc-2"),
            DocumentLibraryCodec.filterAndSort(docs, "", DocumentSortOrder.RECENT, LibraryFilter.Trash).map { it.id }
        )
        assertEquals(
            listOf("doc-3"),
            DocumentLibraryCodec.filterAndSort(docs, "carnot", DocumentSortOrder.RECENT, LibraryFilter.Folder("notes")).map { it.id }
        )
    }

    @Test
    fun settingsCodec_roundTripsAllFields() {
        val s = AppSettings(
            themeMode = ThemeMode.DARK,
            defaultFilter = EnhancementFilter.WHITEPAPER,
            autoCaptureEnabled = true,
            promptCropAfterCapture = false,
            magnifierSensitivity = 0.55f,
            namingDatePattern = "yyyy-MM-dd HH-mm"
        )
        val decoded = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(s))
        assertEquals(s, decoded)
    }

    @Test
    fun formatTimestamp_returnsHumanReadableRelativeStrings() {
        val now = 1_766_637_600_000L
        assertEquals("Just now", DocumentLibraryCodec.formatTimestamp(now - 10_000L, now))
        assertEquals("5m ago", DocumentLibraryCodec.formatTimestamp(now - 300_000L, now))
    }

    @Test
    fun filterAndSort_whenAllDocumentsLockedInVault_returnsAllInVaultAndNoneInAll() {
        val allLocked = sampleDocs().filterNot { it.isTrashed }.map { it.copy(isLocked = true) }

        assertTrue(DocumentLibraryCodec.filterAndSort(allLocked, "", DocumentSortOrder.RECENT, LibraryFilter.All).isEmpty())
        assertTrue(DocumentLibraryCodec.filterAndSort(allLocked, "", DocumentSortOrder.RECENT, LibraryFilter.Favorites).isEmpty())
        assertTrue(DocumentLibraryCodec.filterAndSort(allLocked, "", DocumentSortOrder.RECENT, LibraryFilter.Folder("bills")).isEmpty())
        assertTrue(DocumentLibraryCodec.filterAndSort(allLocked, "", DocumentSortOrder.RECENT, LibraryFilter.Trash).isEmpty())

        val vaultDocs = DocumentLibraryCodec.filterAndSort(allLocked, "", DocumentSortOrder.RECENT, LibraryFilter.Vault)
        assertEquals(listOf("doc-1", "doc-3"), vaultDocs.map { it.id })

        val vaultSearch = DocumentLibraryCodec.filterAndSort(allLocked, "carnot", DocumentSortOrder.RECENT, LibraryFilter.Vault)
        assertEquals(listOf("doc-3"), vaultSearch.map { it.id })
    }

    @Test
    fun encodeDecode_whenAllDocumentsLockedInVault_preservesVaultDocsAndClearsActiveId() {
        val allLocked = sampleDocs().filterNot { it.isTrashed }.map { it.copy(isLocked = true) }
        val json = DocumentLibraryCodec.encodeLibrary(DocumentLibrarySnapshot(allLocked, activeDocumentId = "doc-1"))
        val decoded = DocumentLibraryCodec.decodeLibrary(json, pageFileExists = { true }, pdfFileExists = { false })

        assertNull(decoded.activeDocumentId)
        assertEquals(2, decoded.documents.size)
        assertTrue(decoded.documents.all { it.isLocked && !it.isTrashed })
        assertEquals(
            listOf("doc-1", "doc-3"),
            DocumentLibraryCodec.filterAndSort(decoded.documents, "", DocumentSortOrder.RECENT, LibraryFilter.Vault).map { it.id }
        )
    }
}
