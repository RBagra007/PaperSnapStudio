package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V12FeaturesTest {

    @Test
    fun businessCardParser_extractsFieldsAndBuildsVCard() {
        val sample = """
            Raman Mehta
            Senior Engineer
            Acme Technologies Pvt. Ltd.
            +91 98765 43210
            raman@example.com
            www.example.com
            42 MG Road, Jaipur 302001
        """.trimIndent()
        val card = BusinessCardParser.parse(sample)
        assertEquals("Raman Mehta", card.name)
        assertTrue(card.jobTitle.contains("Engineer"))
        assertTrue(card.company.contains("Technologies"))
        assertEquals(1, card.phones.size)
        assertEquals(listOf("raman@example.com"), card.emails)
        assertEquals("www.example.com", card.website)
        assertTrue(card.address.contains("Jaipur"))

        val vcard = BusinessCardParser.toVCard(card)
        assertTrue(vcard.contains("BEGIN:VCARD"))
        assertTrue(vcard.contains("FN:Raman Mehta"))
        assertTrue(vcard.contains("EMAIL;TYPE=INTERNET:raman@example.com"))
        assertTrue(vcard.contains("URL:https://www.example.com"))
        assertTrue(vcard.contains("END:VCARD"))
    }

    @Test
    fun passportPhotoLayoutEngine_computesGridAndRespectsMaxCopies() {
        val full = PassportPhotoLayoutEngine.computeSheet(
            preset = PassportPhotoPreset.INDIA_EU,
            sheet = PassportSheetSize.PHOTO_4X6,
            dpi = 300
        )
        assertTrue(full.cols >= 2)
        assertTrue(full.rows >= 2)
        assertEquals(full.cols * full.rows, full.cells.size)

        val capped = PassportPhotoLayoutEngine.computeSheet(
            preset = PassportPhotoPreset.INDIA_EU,
            sheet = PassportSheetSize.PHOTO_4X6,
            dpi = 300,
            maxCopies = 4
        )
        assertEquals(4, capped.cells.size)
    }

    @Test
    fun pageCleanupProcessor_removesSkinTonePixelsOnlyInBorders() {
        val w = 40
        val h = 40
        val paper = 0xFFFFFFFF.toInt()
        val skin = 0xFFD9A077.toInt()
        val pixels = IntArray(w * h) { paper }
        // Place skin-tone patch on left border and in the center
        for (y in 10 until 20) {
            pixels[y * w + 1] = skin
            pixels[y * w + 20] = skin
        }
        val (cleaned, replaced) = PageCleanupProcessor.removeBorderFingers(pixels, w, h)
        assertTrue(replaced >= 10)
        assertEquals(paper, cleaned[12 * w + 1])
        // Center pixel untouched
        assertEquals(skin, cleaned[12 * w + 20])
    }

    @Test
    fun proofCollageEngine_computesValidSlotsForAllLayouts() {
        CollageLayout.entries.forEach { layout ->
            val slots = ProofCollageEngine.computeSlots(itemCount = 4, layout = layout)
            assertTrue(slots.isNotEmpty())
            slots.forEach { s ->
                assertTrue(s.width > 0 && s.height > 0)
                assertTrue(s.left >= 0 && s.top >= 0)
            }
        }
    }

    @Test
    fun textDiffEngine_reportsAddedRemovedAndUnchanged() {
        val res = TextDiffEngine.diffLines(
            leftText = "Line 1\nOld line\nLine 3",
            rightText = "Line 1\nNew line\nLine 3\nLine 4"
        )
        assertEquals(2, res.unchangedCount)
        assertEquals(1, res.removedCount)
        assertEquals(2, res.addedCount)
    }

    @Test
    fun qrPayloadBuilder_formatsWifiUpiUrlAndVCard() {
        assertEquals("https://papersnap.app", QrPayloadBuilder.buildUrl("papersnap.app"))
        val wifi = QrPayloadBuilder.buildWifi("Home;Net", "pass:123", "WPA")
        assertTrue(wifi.startsWith("WIFI:T:WPA;S:Home\\;Net;P:pass\\:123;"))
        val upi = QrPayloadBuilder.buildUpi("raman@upi", "Raman Mehta", "150.50", "Bill")
        assertTrue(upi.startsWith("upi://pay?pa=raman%40upi"))
        assertTrue(upi.contains("&am=150.50"))
        assertTrue(upi.contains("&cu=INR"))
        val vc = QrPayloadBuilder.buildVCard("Raman", "9876543210")
        assertTrue(vc.contains("BEGIN:VCARD"))
    }

    @Test
    fun smartClassifier_detectsIdBillMedicalReceiptAndNotes() {
        val id = SmartClassifier.classify("Government of India UIDAI Aadhaar Number 1234")
        assertNotNull(id)
        assertEquals("ids", id?.suggestedFolderId)
        assertTrue(id?.suggestVaultLock == true)

        val bill = SmartClassifier.classify("TAX INVOICE GSTIN 08ABCDE1234F1Z5 Amount Due 500")
        assertEquals("bills", bill?.suggestedFolderId)

        val med = SmartClassifier.classify("Hospital Prescription Dr. Sharma Patient Name")
        assertEquals("Medical", med?.suggestedTag)

        val rcpt = SmartClassifier.classify("Cash Memo Grand Total 240.00 Paid via UPI")
        assertEquals("receipts", rcpt?.suggestedFolderId)

        val notes = SmartClassifier.classify("Lecture Notes Chapter 4 Assignment")
        assertEquals("notes", notes?.suggestedFolderId)

        assertNull(SmartClassifier.classify("   "))
    }

    @Test
    fun duplicatePageDetector_catchesExactAndNearDuplicates() {
        val pages = listOf(
            DocumentPage(1L, "P1", "1.jpg", pageHash = "abcdef0123456789"),
            DocumentPage(2L, "P2", "2.jpg", pageHash = "1111111111111111"),
            DocumentPage(3L, "P3", "3.jpg", pageHash = "abcdef0123456789"),
            DocumentPage(4L, "P4", "4.jpg", pageHash = "abcdef0123456788")
        )
        val dups = DuplicatePageDetector.findDuplicates(pages)
        assertEquals(2, dups.size)
        assertEquals(3L, dups[0].duplicatePageId)
        assertEquals(4L, dups[1].duplicatePageId)
    }

    @Test
    fun expenseAnalytics_summarizesTotalsGstAndCsv() {
        val docs = listOf(
            SavedDocument(
                id = "d1",
                title = "Power Bill",
                folderId = "bills",
                pages = listOf(
                    DocumentPage(1L, "P1", "1.jpg", text = "Power Corp\nCGST: 45.00\nSGST: 45.00\nGrand Total: 590.00")
                )
            ),
            SavedDocument(
                id = "d2",
                title = "Office Receipt",
                folderId = "receipts",
                pages = listOf(
                    DocumentPage(2L, "P1", "2.jpg", text = "Stationery Mart\nGST: 18.00\nTotal: 118.00")
                )
            ),
            SavedDocument(
                id = "d3",
                title = "Locked Doc",
                isLocked = true,
                pages = listOf(
                    DocumentPage(3L, "P1", "3.jpg", text = "Total: 9999.00")
                )
            )
        )
        val summary = ExpenseAnalytics.summarize(docs)
        assertEquals(2, summary.entries.size)
        assertEquals(708.0, summary.grandTotal, 0.01)
        assertEquals(108.0, summary.totalGst, 0.01)
        val csv = ExpenseAnalytics.toCsv(summary)
        assertTrue(csv.contains("Month,Title,Vendor,Amount,GST"))
        assertTrue(csv.contains("708.00"))
    }

    @Test
    fun documentTextExporter_buildsPlainTextAndMarkdownWithBookmarks() {
        val pages = listOf(
            DocumentPage(1L, "Scan 1", "1.jpg", text = "Hello world", bookmarkTitle = "Cover"),
            DocumentPage(2L, "Scan 2", "2.jpg", text = "")
        )
        val txt = DocumentTextExporter.toPlainText("My Doc", pages)
        assertTrue(txt.contains("My Doc"))
        assertTrue(txt.contains("Hello world"))
        assertTrue(txt.contains("(No OCR text yet)"))

        val md = DocumentTextExporter.toMarkdown("My Doc", pages)
        assertTrue(md.contains("# My Doc"))
        assertTrue(md.contains("## Page 1 — Cover"))
        assertTrue(md.contains("## Page 2 — Scan 2"))
    }

    @Test
    fun pdfGenerator_writesOutlinesBookmarkTreeWhenEnabled() {
        val tinyJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
        val items = listOf(
            PdfPageImage(tinyJpeg, 100, 140, "", "Invoice Cover"),
            PdfPageImage(tinyJpeg, 100, 140, "", "Line Items")
        )
        val bytes = PdfGenerator.generate(
            items = items,
            settings = PdfExportSettings(addBookmarks = true)
        )
        val pdfText = String(bytes, Charsets.ISO_8859_1)
        assertTrue(pdfText.contains("/Type /Outlines"))
        assertTrue(pdfText.contains("/Count 2"))
        assertTrue(pdfText.contains("/Title (Invoice Cover)"))
        assertTrue(pdfText.contains("/Title (Line Items)"))
        assertTrue(pdfText.contains("/PageMode /UseOutlines"))

        val noBookmarks = PdfGenerator.generate(
            items = items,
            settings = PdfExportSettings(addBookmarks = false)
        )
        val noBmText = String(noBookmarks, Charsets.ISO_8859_1)
        assertFalse(noBmText.contains("/Type /Outlines"))
    }

    @Test
    fun documentLibraryCodec_roundTripsAllV12Fields() {
        val settings = AppSettings(
            smartAutoClassify = false,
            formFullName = "Raman Mehta",
            formPhone = "9876543210",
            formEmail = "mehta.raman1991@gmail.com",
            formAddress = "Jaipur, India",
            formGstin = "08AAAAA0000A1Z5"
        )
        val decodedSettings = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertEquals(settings, decodedSettings)

        val doc = SavedDocument(
            id = "doc-1",
            title = "Tax Pack",
            voiceMemoFileName = "memo_123.m4a",
            pdfSettings = PdfExportSettings(
                watermarkSignatureId = "sig_logo",
                watermarkPosition = WatermarkPosition.TILED,
                watermarkOpacity = 0.42f,
                watermarkAngleDeg = -18f,
                addBookmarks = true
            ),
            pages = listOf(
                DocumentPage(
                    id = 1L,
                    name = "Scan 1",
                    fileName = "1.jpg",
                    bookmarkTitle = "Form 16"
                )
            )
        )
        val encodedLib = DocumentLibraryCodec.encodeLibrary(DocumentLibrarySnapshot(listOf(doc), "doc-1"))
        val decodedLib = DocumentLibraryCodec.decodeLibrary(encodedLib)
        val roundDoc = decodedLib.documents.single()
        assertEquals("memo_123.m4a", roundDoc.voiceMemoFileName)
        assertEquals("Form 16", roundDoc.pages.single().bookmarkTitle)
        assertEquals("sig_logo", roundDoc.pdfSettings.watermarkSignatureId)
        assertEquals(WatermarkPosition.TILED, roundDoc.pdfSettings.watermarkPosition)
        assertEquals(0.42f, roundDoc.pdfSettings.watermarkOpacity, 0.01f)
        assertEquals(-18f, roundDoc.pdfSettings.watermarkAngleDeg, 0.01f)
        assertTrue(roundDoc.pdfSettings.addBookmarks)
    }
}
