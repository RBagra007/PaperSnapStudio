package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderManagementTest {

    @Test
    fun folderNameExists_ignoresCaseWhitespaceAndExcludedFolder() {
        val folders = DocumentLibraryCodec.defaultFolders()
        assertTrue(DocumentLibraryCodec.folderNameExists(folders, "  bills  "))
        assertTrue(DocumentLibraryCodec.folderNameExists(folders, "IDS"))
        assertFalse(DocumentLibraryCodec.folderNameExists(folders, "Bills", excludeFolderId = "bills"))
        assertFalse(DocumentLibraryCodec.folderNameExists(folders, "Tax"))
        assertFalse(DocumentLibraryCodec.folderNameExists(folders, "   "))
    }

    @Test
    fun updateFolder_renamesAndRecolorsWhileRejectingBlanksOrDuplicates() {
        val folders = DocumentLibraryCodec.defaultFolders()

        val updated = DocumentLibraryCodec.updateFolder(folders, "bills", "  Utility Bills ", 0xFF0F766E)
        assertNotNull(updated)
        assertEquals("Utility Bills", updated!!.first { it.id == "bills" }.name)
        assertEquals(0xFF0F766E, updated.first { it.id == "bills" }.colorHex)
        assertEquals(folders.map { it.id }, updated.map { it.id })

        // Same name (case/color update allowed on self)
        val recolored = DocumentLibraryCodec.updateFolder(folders, "ids", "IDs", 0xFF6D28D9)
        assertNotNull(recolored)
        assertEquals(0xFF6D28D9, recolored!!.first { it.id == "ids" }.colorHex)

        // Blank, missing ID, or colliding with another folder rejected
        assertNull(DocumentLibraryCodec.updateFolder(folders, "bills", "   ", 0xFF0F766E))
        assertNull(DocumentLibraryCodec.updateFolder(folders, "missing", "New", 0xFF0F766E))
        assertNull(DocumentLibraryCodec.updateFolder(folders, "bills", "notes", 0xFF0F766E))
    }

    @Test
    fun deleteFolder_removesFolderAndMovesDocsSafelyToUncategorized() {
        val folders = DocumentLibraryCodec.defaultFolders()
        val docs = listOf(
            SavedDocument(id = "d1", title = "Electric", folderId = "bills"),
            SavedDocument(id = "d2", title = "Water", folderId = "bills"),
            SavedDocument(id = "d3", title = "Passport", folderId = "ids"),
            SavedDocument(id = "d4", title = "Loose", folderId = null)
        )
        val (nextFolders, nextDocs, movedCount) = DocumentLibraryCodec.deleteFolder(folders, docs, "bills")

        assertEquals(2, movedCount)
        assertFalse(nextFolders.any { it.id == "bills" })
        assertEquals(3, nextFolders.size)
        assertNull(nextDocs.first { it.id == "d1" }.folderId)
        assertNull(nextDocs.first { it.id == "d2" }.folderId)
        assertEquals("ids", nextDocs.first { it.id == "d3" }.folderId)
        assertNull(nextDocs.first { it.id == "d4" }.folderId)
        assertEquals(4, nextDocs.size)
    }

    @Test
    fun codec_preservesEmptyAndEditedFolderListsAcrossRoundTrip() {
        val emptyJson = DocumentLibraryCodec.encodeLibrary(
            DocumentLibrarySnapshot(documents = emptyList(), activeDocumentId = null, folders = emptyList())
        )
        val emptyDecoded = DocumentLibraryCodec.decodeLibrary(emptyJson)
        assertTrue(emptyDecoded.folders.isEmpty())

        val renamed = listOf(DocumentFolder("ids", "Govt IDs", 0xFF6D28D9))
        val customJson = DocumentLibraryCodec.encodeLibrary(
            DocumentLibrarySnapshot(documents = emptyList(), activeDocumentId = null, folders = renamed)
        )
        val customDecoded = DocumentLibraryCodec.decodeLibrary(customJson)
        assertEquals(renamed, customDecoded.folders)
    }
}
