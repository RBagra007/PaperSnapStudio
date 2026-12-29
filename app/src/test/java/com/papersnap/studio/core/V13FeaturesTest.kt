package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V13FeaturesTest {

    @Test
    fun accentTheme_roundTripsWireValuesAndFallsBackToEmerald() {
        AccentTheme.entries.forEach { theme ->
            assertEquals(theme, AccentTheme.fromWire(theme.wireValue))
        }
        assertEquals(AccentTheme.EMERALD, AccentTheme.fromWire("unknown"))
        assertEquals(AccentTheme.EMERALD, AccentTheme.fromWire(null))
        assertEquals(AccentTheme.ROSE, AccentTheme.fromWire("ROSE"))
    }

    @Test
    fun signatureSmoothing_preservesEndpointsAndSmoothsJaggedStroke() {
        val raw = listOf(
            NormPoint(0.10f, 0.50f),
            NormPoint(0.101f, 0.501f), // duplicate touch jitter
            NormPoint(0.30f, 0.20f),
            NormPoint(0.60f, 0.80f),
            NormPoint(0.90f, 0.45f)
        )
        val smoothed = SignatureSmoothing.smoothStroke(raw, minStep = 0.004f, segmentsPerCurve = 5)
        assertTrue(smoothed.size > raw.size)
        assertEquals(raw.first(), smoothed.first())
        assertEquals(raw.last(), smoothed.last())
        assertTrue(smoothed.all { it.x in 0f..1f && it.y in 0f..1f })

        val shortStroke = listOf(NormPoint(0.2f, 0.2f), NormPoint(0.8f, 0.8f))
        assertEquals(shortStroke, SignatureSmoothing.smoothStroke(shortStroke))
    }

    @Test
    fun tableGridDetector_detectsPipesSpacesAndAmountLines() {
        val pipeInput = """
            Item | Qty | Price
            Paper A4 | 2 | 500
            Ink Bottle | 1 | 350
        """.trimIndent()
        val pipeTable = TableGridDetector.detect(pipeInput)
        assertTrue(pipeTable.isTabular)
        assertEquals(listOf("Item", "Qty", "Price"), pipeTable.headers)
        assertEquals(2, pipeTable.rows.size)
        assertEquals("500", pipeTable.rows[0][2])

        val csv = TableGridDetector.toCsv(pipeTable)
        assertTrue(csv.contains("\"Item\",\"Qty\",\"Price\""))
        assertTrue(csv.contains("\"Ink Bottle\",\"1\",\"350\""))

        val amountInput = """
            Electricity Bill ₹1,250.50
            Water Charges Rs. 320
        """.trimIndent()
        val amtTable = TableGridDetector.detect(amountInput)
        assertTrue(amtTable.isTabular)
        assertEquals(2, amtTable.columnCount)

        val plainTable = TableGridDetector.detect("Just a single paragraph without columns.")
        assertFalse(plainTable.isTabular)
        assertEquals(listOf("Text"), plainTable.headers)
    }

    @Test
    fun bookletImpositionEngine_computesExactSaddleStitchSpreads() {
        assertTrue(BookletImpositionEngine.computeSpreads(0).isEmpty())

        // 8 pages -> 8,1 | 2,7 | 6,3 | 4,5 (0-based: 7,0,1,6,5,2,3,4)
        assertEquals(
            listOf(7, 0, 1, 6, 5, 2, 3, 4),
            BookletImpositionEngine.imposeList(8)
        )

        // 5 pages -> pads to 8 with nulls for 6,7,8
        assertEquals(
            listOf(null, 0, 1, null, null, 2, 3, 4),
            BookletImpositionEngine.imposeList(5)
        )

        val spreads4 = BookletImpositionEngine.computeSpreads(4)
        assertEquals(2, spreads4.size)
        assertFalse(spreads4[0].isBackSide)
        assertEquals(3, spreads4[0].leftPageIndex)
        assertEquals(0, spreads4[0].rightPageIndex)
        assertTrue(spreads4[1].isBackSide)
        assertEquals(1, spreads4[1].leftPageIndex)
        assertEquals(2, spreads4[1].rightPageIndex)
    }

    @Test
    fun icsCalendarExporter_includesOnlyUnrenewedExpiringDocsAndAlarms() {
        val now = 1_735_000_000_000L
        val docs = listOf(
            SavedDocument(
                id = "doc-active",
                title = "Passport; Raman, India",
                expiryDateMillis = now + 10L * 86_400_000L,
                tags = listOf("ID", "Travel")
            ),
            SavedDocument(
                id = "doc-renewed",
                title = "Old Insurance",
                expiryDateMillis = now + 5L * 86_400_000L,
                renewedAtMillis = now
            ),
            SavedDocument(
                id = "doc-trashed",
                title = "Deleted License",
                expiryDateMillis = now + 3L * 86_400_000L,
                deletedAtMillis = now
            ),
            SavedDocument(
                id = "doc-none",
                title = "Notes"
            )
        )
        val ics = IcsCalendarExporter.buildExpiryCalendar(docs, nowMillis = now)
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("UID:doc-active@papersnap.studio"))
        assertTrue(ics.contains("Expiry: Passport\\; Raman\\, India"))
        assertTrue(ics.contains("TRIGGER:-P7D"))
        assertTrue(ics.contains("TRIGGER:PT9H"))
        assertFalse(ics.contains("doc-renewed"))
        assertFalse(ics.contains("doc-trashed"))
        assertFalse(ics.contains("doc-none"))
    }

    @Test
    fun ocrTextCleaner_fixesIdsCurrencyHyphenationAndWhitespace() {
        val messy = """
            Auto-
            mobile  Invoice
            GSTIN: 27ABCDEO123F1Z5
            PAN: ABCDEI23OF
            IFSC: SBINO001234
            Total: ₹ l,2O0.5O



            Thank you.
        """.trimIndent()
        val cleaned = OcrTextCleaner.clean(messy)
        assertTrue(cleaned.contains("Automobile Invoice"))
        assertTrue(cleaned.contains("GSTIN: 27ABCDE0123F1Z5"))
        assertTrue(cleaned.contains("PAN: ABCDE1230F"))
        assertTrue(cleaned.contains("IFSC: SBIN0001234"))
        assertTrue(cleaned.contains("₹ 1,200.50"))
        assertFalse(cleaned.contains("\n\n\n"))
    }

    @Test
    fun backupRetentionHelper_prunesOldestAndIgnoresNonBackupFiles() {
        val files = listOf(
            BackupFileMeta("1", "PaperSnap-2026-01-01.papersnap.backup", 100L),
            BackupFileMeta("2", "PaperSnap-2026-01-02.papersnap.backup", 200L),
            BackupFileMeta("3", "PaperSnap-2026-01-03.papersnap.backup", 300L),
            BackupFileMeta("4", "PaperSnap-2026-01-04.papersnap.backup", 400L),
            BackupFileMeta("x", "notes.pdf", 10L)
        )
        assertTrue(BackupRetentionHelper.selectToPrune(files, keepCount = 0).isEmpty())
        assertTrue(BackupRetentionHelper.selectToPrune(files, keepCount = 4).isEmpty())

        val prune2 = BackupRetentionHelper.selectToPrune(files, keepCount = 2)
        assertEquals(listOf("2", "1"), prune2.map { it.id })
    }

    @Test
    fun documentLibraryCodec_roundTripsV13Fields() {
        val doc = SavedDocument(
            id = "v13-doc",
            title = "Booklet Notes",
            renewedAtMillis = 1_735_111_222_333L,
            pdfSettings = PdfExportSettings(
                darkReadingMode = true,
                bookletMode = true
            )
        )
        val json = DocumentLibraryCodec.encodeLibrary(
            DocumentLibrarySnapshot(
                documents = listOf(doc),
                activeDocumentId = doc.id,
                folders = emptyList()
            )
        )
        val decoded = DocumentLibraryCodec.decodeLibrary(json)
        val restored = decoded.documents.single()
        assertEquals(1_735_111_222_333L, restored.renewedAtMillis)
        assertTrue(restored.pdfSettings.darkReadingMode)
        assertTrue(restored.pdfSettings.bookletMode)

        val settings = AppSettings(
            accentTheme = AccentTheme.ROYAL_BLUE,
            autoBackupKeepCount = 5
        )
        val sJson = DocumentLibraryCodec.encodeSettings(settings)
        val sDecoded = DocumentLibraryCodec.decodeSettings(sJson)
        assertEquals(AccentTheme.ROYAL_BLUE, sDecoded.accentTheme)
        assertEquals(5, sDecoded.autoBackupKeepCount)
    }
}
