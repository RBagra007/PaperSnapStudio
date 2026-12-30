package com.papersnap.studio.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

class V16FeaturesTest {

    @Test
    fun autoWhiteBalance_neutralizesYellowBulbCast() {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h) { idx ->
            val y = idx / w
            val x = idx % w
            if (y in 12..14 && x in 6..26) {
                (0xFF shl 24) or (45 shl 16) or (40 shl 8) or 30
            } else {
                // Warm yellow-tinted paper (R=245, G=225, B=165)
                (0xFF shl 24) or (245 shl 16) or (225 shl 8) or 165
            }
        }
        val out = AutoWhiteBalanceProcessor.applyWhiteBalancePixels(pixels, w, h)
        val p = out[4 * w + 4]
        val r = (p ushr 16) and 0xFF
        val g = (p ushr 8) and 0xFF
        val b = p and 0xFF
        assertTrue("Expected R($r)-B($b) gap to shrink drastically from 80", abs(r - b) < 25)
        assertTrue("Ink should remain darker than paper", (out[13 * w + 10] and 0xFF) < b - 80)
    }

    @Test
    fun pdfSplitPlanner_detectsBlankDividerAndSplitsByBookmarks() {
        val w = 40
        val h = 40
        val blank = IntArray(w * h) { (0xFF shl 24) or (248 shl 16) or (248 shl 8) or 246 }
        val textPage = IntArray(w * h) { idx ->
            val y = idx / w
            val x = idx % w
            if (y % 5 == 0 && x in 6..34) (0xFF shl 24) or (25 shl 16) or (25 shl 8) or 25
            else (0xFF shl 24) or (250 shl 16) or (250 shl 8) or 250
        }
        assertTrue(PdfSplitPlanner.isBlankPage(blank, w, h))
        assertFalse(PdfSplitPlanner.isBlankPage(textPage, w, h))

        val blankChunks = PdfSplitPlanner.planByBlankPages("Batch", 5, setOf(2))
        assertEquals(2, blankChunks.size)
        assertEquals(listOf(0, 1), blankChunks[0].pageIndices)
        assertEquals(listOf(3, 4), blankChunks[1].pageIndices)

        val pages = listOf(
            DocumentPage(1, "P1", "a.jpg", bookmarkTitle = "Invoice A"),
            DocumentPage(2, "P2", "b.jpg"),
            DocumentPage(3, "P3", "c.jpg", bookmarkTitle = "Receipt B")
        )
        val bmChunks = PdfSplitPlanner.planByBookmarks("Bundle", pages)
        assertEquals(2, bmChunks.size)
        assertEquals("Invoice A", bmChunks[0].title)
        assertEquals("Receipt B", bmChunks[1].title)
        assertEquals(listOf(0, 1), bmChunks[0].pageIndices)
        assertEquals(listOf(2), bmChunks[1].pageIndices)
    }

    @Test
    fun qrInventoryExporter_groupsDuplicatesAndBuildsCsvAndXlsx() {
        val log = buildString {
            append(QrTextLogFormatter.formatEntry("URL", "https://example.com/a,1", "Item \"A\"", 1000L))
            append(QrTextLogFormatter.formatEntry("URL", "https://example.com/a,1", "Item \"A\"", 2000L))
            append(QrTextLogFormatter.formatEntry("Barcode", "8901234567890", "8901234567890", 3000L))
        }
        val grouped = QrInventoryExporter.parseEntries(log, groupDuplicates = true)
        assertEquals(2, grouped.size)
        assertEquals(2, grouped[0].count)
        assertEquals(1, grouped[1].count)

        val csv = QrInventoryExporter.toCsv(grouped, includeCount = true)
        assertTrue(csv.contains("\"Item \"\"A\"\"\""))
        assertTrue(csv.contains("8901234567890"))

        val xlsx = QrInventoryExporter.toXlsxBytes(grouped, includeCount = true)
        assertTrue(xlsx.size > 100)
        assertEquals('P'.code.toByte(), xlsx[0])
        assertEquals('K'.code.toByte(), xlsx[1])
    }

    @Test
    fun pageDiffAnalyzer_detectsIdenticalAndAlteredRegions() {
        val w = 48
        val h = 64
        val base = IntArray(w * h) { (0xFF shl 24) or (240 shl 16) or (240 shl 8) or 240 }
        val same = PageDiffAnalyzer.analyze(base, w, h, base.copyOf(), w, h)
        assertEquals(0.0, same.changedPercent, 0.001)
        assertEquals(100.0, same.similarityPercent, 0.001)

        val altered = base.copyOf()
        for (y in 0 until 32) {
            for (x in 0 until 24) {
                altered[y * w + x] = (0xFF shl 24) or (15 shl 16) or (15 shl 8) or 15
            }
        }
        val diff = PageDiffAnalyzer.analyze(base, w, h, altered, w, h)
        assertTrue("Expected ~25% changed, got ${diff.changedPercent}", diff.changedPercent in 20.0..30.0)
        assertTrue(diff.changedCells[0])
        assertFalse(diff.changedCells[diff.changedCells.lastIndex])
    }

    @Test
    fun securityLockTimeout_andExpiryHelpers_behaveCorrectly() {
        assertTrue(SecurityLock.shouldLockOnResume(1000L, 1000L, AppLockTimeout.IMMEDIATE))
        assertFalse(SecurityLock.shouldLockOnResume(1000L, 30_000L, AppLockTimeout.ONE_MIN))
        assertTrue(SecurityLock.shouldLockOnResume(1000L, 61_000L, AppLockTimeout.ONE_MIN))
        assertFalse(SecurityLock.shouldLockOnResume(null, 999_999L, AppLockTimeout.IMMEDIATE))

        val tz = TimeZone.getTimeZone("UTC")
        val baseCal = Calendar.getInstance(tz).apply { set(2026, Calendar.JANUARY, 10, 9, 0, 0) }
        val snoozed = ExpiryReminderHelper.snoozeByDays(baseCal.timeInMillis, 7, baseCal.timeInMillis, tz)
        assertEquals(7, ExpiryReminderHelper.daysUntilExpiry(snoozed, baseCal.timeInMillis, tz))

        val nextYr = ExpiryReminderHelper.advanceOneYear(baseCal.timeInMillis, tz)
        val check = Calendar.getInstance(tz).apply { timeInMillis = nextYr }
        assertEquals(2027, check.get(Calendar.YEAR))
    }

    @Test
    fun documentLibraryCodec_roundTripsV16Fields() {
        val tpl = FormFillTemplate(
            id = "tpl1",
            name = "KYC Pack",
            annotations = listOf(
                PageAnnotation("a1", AnnotationType.TEXT_STAMP, text = "FOR KYC ONLY", transparentBg = true)
            )
        )
        val settings = AppSettings(
            cropSensitivity = 78,
            appLockTimeout = AppLockTimeout.FIVE_MIN,
            formTemplates = listOf(tpl)
        )
        val decodedSettings = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertEquals(78, decodedSettings.cropSensitivity)
        assertEquals(AppLockTimeout.FIVE_MIN, decodedSettings.appLockTimeout)
        assertEquals(1, decodedSettings.formTemplates.size)
        assertEquals("KYC Pack", decodedSettings.formTemplates[0].name)
        assertTrue(decodedSettings.formTemplates[0].annotations[0].transparentBg)

        val doc = SavedDocument(
            id = "d1",
            title = "Insurance",
            pages = listOf(DocumentPage(1L, "P1", "p1.jpg", autoWhiteBalance = true)),
            repeatYearly = true
        )
        val libJson = DocumentLibraryCodec.encodeLibrary(DocumentLibrarySnapshot(listOf(doc), "d1"))
        val decodedLib = DocumentLibraryCodec.decodeLibrary(libJson)
        assertTrue(decodedLib.documents[0].repeatYearly)
        assertTrue(decodedLib.documents[0].pages[0].autoWhiteBalance)
        assertEquals(StampShape.DOUBLE_RECT, StampShape.fromWire("double_rect"))
    }

    @Test
    fun geometryDetector_acceptsSensitivityBounds() {
        val w = 80
        val h = 100
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if (x in 12..68 && y in 14..86) (0xFF shl 24) or (240 shl 16) or (240 shl 8) or 240
            else (0xFF shl 24) or (60 shl 16) or (60 shl 8) or 60
        }
        val low = GeometryProcessor.detectDocumentQuad(pixels, w, h, sensitivity = 0)
        val mid = GeometryProcessor.detectDocumentQuad(pixels, w, h, sensitivity = 50)
        val high = GeometryProcessor.detectDocumentQuad(pixels, w, h, sensitivity = 100)
        assertEquals(4, low.quad.size)
        assertEquals(4, mid.quad.size)
        assertEquals(4, high.quad.size)
    }
}
