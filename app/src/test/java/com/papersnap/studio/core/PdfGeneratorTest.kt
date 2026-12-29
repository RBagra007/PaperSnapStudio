package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfGeneratorTest {

    private val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())

    @Test
    fun generate_producesValidPdfStructureAndExactXrefOffsets() {
        val pages = listOf(
            PdfPageImage(fakeJpeg, width = 800, height = 1100, text = "Hello (world) \\ test"),
            PdfPageImage(fakeJpeg, width = 1200, height = 800, text = "")
        )
        val settings = PdfExportSettings(
            paperSize = PaperSize.A4,
            orientation = PageOrientation.AUTO,
            margin = PageMargin.NORMAL,
            pagesPerSheet = PagesPerSheet.ONE,
            addPageNumbers = true,
            addTextLayer = true
        )
        val bytes = PdfGenerator.generate(pages, settings)
        val pdfText = bytes.toString(Charsets.ISO_8859_1)

        assertTrue(pdfText.startsWith("%PDF-1.4\n"))
        assertTrue(pdfText.endsWith("%%EOF"))
        assertTrue(pdfText.contains("/Count 2"))
        assertTrue(pdfText.contains("/MediaBox [0 0 595.28 841.89]"))
        assertTrue(pdfText.contains("/MediaBox [0 0 841.89 595.28]"))
        assertTrue(pdfText.contains("(1 / 2) Tj"))
        assertTrue(pdfText.contains("(Hello \\(world\\) \\\\ test) Tj"))
        assertTrue(pdfText.contains("3 Tr"))

        val xrefIdx = pdfText.indexOf("xref\n")
        val startXrefLine = pdfText.substringAfter("startxref\n").substringBefore("\n%%EOF").trim()
        assertEquals(xrefIdx, startXrefLine.toInt())

        val xrefSection = pdfText.substringAfter("xref\n").substringBefore("trailer\n").trim().lines()
        val objCount = xrefSection.first().substringAfter("0 ").trim().toInt()
        assertEquals(13, objCount) // 9 core/page objects + 1 Outlines root + 2 bookmark items + free entry 0
        for (objId in 1 until objCount) {
            val offset = xrefSection[objId + 1].substring(0, 10).toInt()
            assertEquals("$objId 0 obj\n", pdfText.substring(offset, offset + "$objId 0 obj\n".length))
        }
    }

    @Test
    fun generate_supportsTwoAndFourPagesPerSheet() {
        val pages = List(5) { idx -> PdfPageImage(fakeJpeg, width = 600, height = 800, text = "Page ${idx + 1}") }

        val twoUp = PdfGenerator.generate(pages, PdfExportSettings(pagesPerSheet = PagesPerSheet.TWO))
        val twoText = twoUp.toString(Charsets.ISO_8859_1)
        assertTrue(twoText.contains("/Count 3")) // 5 pages -> 3 sheets
        assertTrue(twoText.contains("/Im5 Do"))

        val fourUp = PdfGenerator.generate(pages, PdfExportSettings(pagesPerSheet = PagesPerSheet.FOUR))
        val fourText = fourUp.toString(Charsets.ISO_8859_1)
        assertTrue(fourText.contains("/Count 2")) // 5 pages -> 2 sheets
        assertEquals(2, PdfGenerator.sheetCountFor(5, PagesPerSheet.FOUR))
    }

    @Test
    fun generate_fitImageAndNoNumbersOmitPageLabels() {
        val pages = listOf(PdfPageImage(fakeJpeg, width = 400, height = 600, text = ""))
        val settings = PdfExportSettings(
            paperSize = PaperSize.FIT_IMAGE,
            margin = PageMargin.NONE,
            addPageNumbers = false,
            addTextLayer = false
        )
        val pdfText = PdfGenerator.generate(pages, settings).toString(Charsets.ISO_8859_1)
        assertTrue(pdfText.contains("/MediaBox [0 0 300 450]"))
        assertFalse(pdfText.contains("(1 / 1) Tj"))
        assertFalse(pdfText.contains("3 Tr"))
    }

    @Test
    fun escapePdfLiteral_escapesSpecialsAndReplacesNonAscii() {
        assertEquals("a\\(b\\)c\\\\d e", PdfGenerator.escapePdfLiteral("a(b)c\\d—e"))
    }

    @Test
    fun sanitizeFileName_cleansIllegalCharacters() {
        assertEquals("my-scan-2026", sanitizeFileName("my/scan: 2026"))
        assertEquals("papersnap", sanitizeFileName("   "))
    }
}
