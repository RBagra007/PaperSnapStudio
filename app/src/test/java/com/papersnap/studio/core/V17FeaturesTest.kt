package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class V17FeaturesTest {

    @Test
    fun ocrBoxCodec_roundTripsBoxesAndHandlesEmptyJson() {
        val sample = mapOf(
            10L to listOf(
                PersistedOcrBox(0.1f, 0.2f, 0.8f, 0.28f, "Total Rs 450"),
                PersistedOcrBox(0.1f, 0.3f, 0.6f, 0.36f, "Paid")
            )
        )
        val encoded = OcrBoxCodec.encode(sample)
        val decoded = OcrBoxCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals(2, decoded[10L]?.size)
        assertEquals("Total Rs 450", decoded[10L]?.get(0)?.text)
        assertTrue(OcrBoxCodec.decode("").isEmpty())
        assertTrue(OcrBoxCodec.decode("not json").isEmpty())
    }

    @Test
    fun pdfSizeEstimator_scalesByFilterQualityAndTargetCap() {
        val pagesColor = listOf(
            DocumentPage(1L, "P1", "a.jpg", filter = EnhancementFilter.COLOR, widthPx = 1200, heightPx = 1600),
            DocumentPage(2L, "P2", "b.jpg", filter = EnhancementFilter.COLOR, widthPx = 1200, heightPx = 1600)
        )
        val pagesBw = pagesColor.map { it.copy(filter = EnhancementFilter.BW) }

        val hi = PdfSizeEstimator.estimateKb(pagesColor, PdfExportSettings(qualityPercent = 96))
        val lo = PdfSizeEstimator.estimateKb(pagesColor, PdfExportSettings(qualityPercent = 50))
        val bw = PdfSizeEstimator.estimateKb(pagesBw, PdfExportSettings(qualityPercent = 96))
        val capped = PdfSizeEstimator.estimateKb(pagesColor, PdfExportSettings(targetMaxSizeKb = 200))

        assertTrue("High quality ($hi) should exceed low quality ($lo)", hi > lo)
        assertTrue("Color ($hi) should exceed B&W ($bw)", hi > bw)
        assertEquals(200, capped)
        assertEquals("Target ≤ 200 KB", PdfSizeEstimator.formatEstimate(pagesColor, PdfExportSettings(targetMaxSizeKb = 200)))
    }

    @Test
    fun deskewEstimator_handlesStraightAndTiltedTextLines() {
        val w = 160
        val h = 160

        fun buildTextImage(tiltDeg: Double): IntArray {
            val out = IntArray(w * h) { (0xFF shl 24) or (250 shl 16) or (250 shl 8) or 250 }
            val rad = Math.toRadians(tiltDeg)
            val c = cos(rad)
            val s = sin(rad)
            for (lineY in -50..50 step 14) {
                for (lx in -55..55) {
                    val px = (lx * c - lineY * s + w / 2).roundToInt()
                    val py = (lx * s + lineY * c + h / 2).roundToInt()
                    if (px in 2 until w - 2 && py in 2 until h - 2) {
                        out[py * w + px] = (0xFF shl 24) or (20 shl 16) or (20 shl 8) or 20
                        out[(py + 1) * w + px] = (0xFF shl 24) or (20 shl 16) or (20 shl 8) or 20
                    }
                }
            }
            return out
        }

        val straight = DeskewEstimator.estimateCorrectionAngleDeg(buildTextImage(0.0), w, h)
        assertEquals(0f, straight, 0.01f)

        val tilted = DeskewEstimator.estimateCorrectionAngleDeg(buildTextImage(6.0), w, h)
        // Rotating clockwise by ~ -6° levels out lines drawn tilted +6°
        assertTrue("Expected correction near -6°, got $tilted", tilted < -2.0f && abs(tilted + 6f) <= 3.5f)
    }

    @Test
    fun bundleZipExporter_packsUniqueEntriesAndReadsBack() {
        val zipBytes = BundleZipExporter.buildZip(
            memoryEntries = listOf(
                BundleZipExporter.MemoryEntry("doc.txt", "hello".toByteArray()),
                BundleZipExporter.MemoryEntry("doc.txt", "world".toByteArray())
            )
        )
        assertEquals('P'.code.toByte(), zipBytes[0])
        assertEquals('K'.code.toByte(), zipBytes[1])
        val names = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                names.add(entry.name)
                zis.closeEntry()
            }
        }
        assertEquals(listOf("doc.txt", "doc_2.txt"), names)
    }

    @Test
    fun pageSnapshotCodec_folderNaming_andSettings_roundTripCleanly() {
        val snaps = listOf(
            PageSnapshotInfo("s1", 42L, "snap_1.jpg", "Before deskew", 123456L)
        )
        val decodedSnaps = PageSnapshotCodec.decode(PageSnapshotCodec.encode(snaps))
        assertEquals(1, decodedSnaps.size)
        assertEquals("Before deskew", decodedSnaps[0].label)

        val resolvedOverride = DocumentNamingHelper.resolveTemplateForFolder(
            folderId = "bills",
            folderTemplates = mapOf("bills" to "BILL_{date}_{title}"),
            defaultTemplate = "{title}"
        )
        val resolvedFallback = DocumentNamingHelper.resolveTemplateForFolder(
            folderId = "notes",
            folderTemplates = mapOf("bills" to "BILL_{date}_{title}"),
            defaultTemplate = "{title}"
        )
        assertEquals("BILL_{date}_{title}", resolvedOverride)
        assertEquals("{title}", resolvedFallback)

        val settings = AppSettings(
            blockScreenshots = true,
            folderNamingTemplates = mapOf("bills" to "BILL_{date}", "ids" to "ID_{title}")
        )
        val decoded = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertTrue(decoded.blockScreenshots)
        assertEquals("BILL_{date}", decoded.folderNamingTemplates["bills"])
        assertEquals("ID_{title}", decoded.folderNamingTemplates["ids"])
    }

    @Test
    fun pdfGenerator_emitsVectorStampAndStrokeCommandsForAsciiOnly() {
        assertTrue(PdfGenerator.isAsciiPrintable("APPROVED 2026"))
        assertFalse(PdfGenerator.isAsciiPrintable("✓"))
        assertFalse(PdfGenerator.isAsciiPrintable("बिल"))

        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
        val pdfBytes = PdfGenerator.generate(
            items = listOf(
                PdfPageImage(
                    jpegBytes = fakeJpeg,
                    width = 400,
                    height = 600,
                    text = "",
                    vectorStamps = listOf(
                        PdfVectorStamp("APPROVED", 0.2f, 0.3f, 0.6f, 0.4f, 0xFFB42318L, transparentBg = false)
                    ),
                    vectorStrokes = listOf(
                        PdfVectorStroke(0xFF0F2C59L, 0.008f, listOf(NormPoint(0.1f, 0.1f), NormPoint(0.5f, 0.2f)))
                    )
                )
            ),
            settings = PdfExportSettings()
        )
        val content = pdfBytes.toString(Charsets.ISO_8859_1)
        assertTrue("Expected vector stamp text in PDF stream", content.contains("(APPROVED) Tj"))
        assertTrue("Expected vector stroke operator in PDF stream", content.contains("1 J 1 j"))
    }
}
