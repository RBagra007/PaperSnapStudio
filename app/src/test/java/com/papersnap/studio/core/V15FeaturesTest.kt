package com.papersnap.studio.core

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V15FeaturesTest {

    @Test
    fun handwritingPreprocessor_normalizesShadowAndDarkensInk() {
        val w = 48
        val h = 48
        val pixels = IntArray(w * h) { idx ->
            val y = idx / w
            val x = idx % w
            val bg = if (x < 24) 150 else 235
            val isInk = (y in 20..22 && x in 10..38)
            val v = if (isInk) (bg - 75).coerceAtLeast(10) else bg
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }

        val out = HandwritingOcrPreprocessor.enhancePixels(pixels, w, h)
        assertEquals(pixels.size, out.size)

        val shadowPaperOut = out[5 * w + 5] and 0xFF
        val brightPaperOut = out[5 * w + 40] and 0xFF
        assertTrue("Shadowed paper ($shadowPaperOut) should lift toward white", shadowPaperOut >= 230)
        assertTrue("Bright paper ($brightPaperOut) should stay white", brightPaperOut >= 245)

        val shadowInkOut = out[21 * w + 12] and 0xFF
        assertTrue("Ink ($shadowInkOut) should stay dark vs paper ($shadowPaperOut)", shadowInkOut < 110)
    }

    @Test
    fun handwritingPreprocessor_scoresCleanTextHigherThanNoise() {
        val clean = HandwritingOcrPreprocessor.scoreOcrText("Invoice No 2026\nTotal Rs 1,450.00\nPaid by UPI")
        val noisy = HandwritingOcrPreprocessor.scoreOcrText("@@@ ### ~~~ ^^^ ***")
        val empty = HandwritingOcrPreprocessor.scoreOcrText("   ")
        assertTrue(clean > noisy)
        assertTrue(clean > 28.0)
        assertEquals(0.0, empty, 0.001)
    }

    @Test
    fun exportPresets_hasElevenDistinctUsefulPresets() {
        val presets = ExportPreset.entries
        assertEquals(11, presets.size)
        assertEquals(presets.size, presets.map { it.label }.toSet().size)
        presets.forEach { preset ->
            assertTrue("${preset.name} quality out of range", preset.qualityPercent in 45..100)
        }
        assertEquals(100, ExportPreset.PORTAL_100KB.targetMaxSizeKb)
        assertEquals(500, ExportPreset.KYC_500KB.targetMaxSizeKb)
        assertTrue(ExportPreset.BOOKLET_PRINT.bookletMode)
        assertEquals(PageOrientation.LANDSCAPE, ExportPreset.BOOKLET_PRINT.orientation)
        assertTrue(ExportPreset.NIGHT_READER.darkReadingMode)
        assertEquals(true, ExportPreset.STUDY_NOTES.addBookmarks)
        assertEquals(true, ExportPreset.STUDY_NOTES.addTextLayer)
        assertEquals(96, ExportPreset.ARCHIVE_HQ.qualityPercent)
    }

    @Test
    fun markupCodec_roundTripsTransparentBgAndDefaultsFalseOnLegacyJson() {
        val ann = PageAnnotation(
            id = "t1",
            type = AnnotationType.TEXT_STAMP,
            colorArgb = 0xFFB42318L,
            left = 0.2f,
            top = 0.3f,
            right = 0.6f,
            bottom = 0.4f,
            text = "APPROVED",
            transparentBg = true
        )
        val encoded = MarkupCodec.encodeAnnotations(listOf(ann))
        val decoded = MarkupCodec.decodeAnnotations(encoded)
        assertEquals(1, decoded.size)
        assertTrue(decoded[0].transparentBg)
        assertEquals("APPROVED", decoded[0].text)

        val legacyJson = JSONArray("""[{"id":"old","type":"text_stamp","text":"OK"}]""")
        val legacyDecoded = MarkupCodec.decodeAnnotations(legacyJson)
        assertEquals(1, legacyDecoded.size)
        assertFalse(legacyDecoded[0].transparentBg)
    }

    @Test
    fun documentLibraryCodec_roundTripsOcrHandwritingModeAndDefaultsFalse() {
        val settings = AppSettings(ocrHandwritingMode = true, ocrLanguage = OcrLanguage.AUTO)
        val encoded = DocumentLibraryCodec.encodeSettings(settings)
        val decoded = DocumentLibraryCodec.decodeSettings(encoded)
        assertTrue(decoded.ocrHandwritingMode)
        assertEquals(OcrLanguage.AUTO, decoded.ocrLanguage)

        val legacyDecoded = DocumentLibraryCodec.decodeSettings("{}")
        assertFalse(legacyDecoded.ocrHandwritingMode)
    }
}
