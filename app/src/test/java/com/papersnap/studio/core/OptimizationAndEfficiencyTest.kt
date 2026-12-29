package com.papersnap.studio.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class OptimizationAndEfficiencyTest {

    @Test
    fun backupCrypto_psb2StreamRoundTripsMultiChunkPayload() {
        val original = ByteArray(150_000) { (it * 31 % 251).toByte() }
        val encryptedOut = ByteArrayOutputStream()
        BackupCrypto.encryptStream(
            inputStream = ByteArrayInputStream(original),
            password = "strong-password-123",
            outputStream = encryptedOut,
            chunkSize = 16 * 1024
        )
        val encryptedBytes = encryptedOut.toByteArray()
        assertEquals("PSB2", String(encryptedBytes.copyOf(4), Charsets.US_ASCII))

        val decryptedOut = ByteArrayOutputStream()
        BackupCrypto.decryptStream(
            inputStream = ByteArrayInputStream(encryptedBytes),
            password = "strong-password-123",
            outputStream = decryptedOut
        )
        assertArrayEquals(original, decryptedOut.toByteArray())
    }

    @Test
    fun backupCrypto_decryptStreamReadsLegacyPsb1Archive() {
        val payload = "legacy backup contents 12345".toByteArray(Charsets.UTF_8)
        val legacyEnvelope = BackupCrypto.encrypt(payload, "legacyPass!")
        val decryptedOut = ByteArrayOutputStream()
        BackupCrypto.decryptStream(
            inputStream = ByteArrayInputStream(legacyEnvelope),
            password = "legacyPass!",
            outputStream = decryptedOut
        )
        assertArrayEquals(payload, decryptedOut.toByteArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun backupCrypto_psb2RejectsTruncatedStream() {
        val payload = ByteArray(40_000) { (it % 127).toByte() }
        val encryptedOut = ByteArrayOutputStream()
        BackupCrypto.encryptStream(ByteArrayInputStream(payload), "pass1234", encryptedOut, chunkSize = 8192)
        val truncated = encryptedOut.toByteArray().copyOf(encryptedOut.size() / 2)
        BackupCrypto.decryptStream(ByteArrayInputStream(truncated), "pass1234", ByteArrayOutputStream())
    }

    @Test
    fun pdfGenerator_generateToStreamProducesValidPlainAndEncryptedPdf() {
        val tempJpeg = Files.createTempFile("papersnap_test_", ".jpg").toFile()
        try {
            // Minimal dummy JPEG header+body bytes for structural DCTDecode embedding
            val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0xFF.toByte(), 0xD9.toByte())
            tempJpeg.writeBytes(fakeJpeg)

            val plainOut = ByteArrayOutputStream()
            val plainSize = PdfGenerator.generateToStream(
                items = listOf(PdfFilePageImage(tempJpeg, 400, 600, "Invoice INV-99")),
                settings = PdfExportSettings(fileName = "stream-test", addTextLayer = true, addPageNumbers = true),
                outputStream = plainOut
            )
            val plainBytes = plainOut.toByteArray()
            assertEquals(plainBytes.size.toLong(), plainSize)
            val plainText = String(plainBytes, Charsets.ISO_8859_1)
            assertTrue(plainText.startsWith("%PDF-1.4"))
            assertTrue(plainText.contains("Invoice INV-99"))
            assertTrue(plainText.contains("xref"))
            assertTrue(plainText.endsWith("%%EOF"))

            val encOut = ByteArrayOutputStream()
            val encSize = PdfGenerator.generateToStream(
                items = listOf(PdfFilePageImage(tempJpeg, 400, 600, "Secret")),
                settings = PdfExportSettings(fileName = "enc-stream"),
                outputStream = encOut,
                userPassword = "open-sesame"
            )
            val encBytes = encOut.toByteArray()
            assertEquals(encBytes.size.toLong(), encSize)
            val encText = String(encBytes, Charsets.ISO_8859_1)
            assertTrue(encText.contains("/Encrypt 4 0 R"))
            assertTrue(encText.contains("/Filter /Standard /V 2 /R 3"))
            assertFalse(encText.contains("Secret"))
        } finally {
            tempJpeg.delete()
        }
    }

    @Test
    fun documentNamingHelper_expandsTemplatesAndExtractsOcrRefAndDate() {
        val ocr = "ACME Power Ltd\nInvoice No: INV-2026/88\nBill Date: 15/11/2026\nAmount: 1200"
        assertEquals("INV-2026-88", DocumentNamingHelper.extractReferenceNumber(ocr))
        assertEquals("2026-11-15", DocumentNamingHelper.extractDateHint(ocr))

        val name = DocumentNamingHelper.formatFileName(
            template = DocumentNamingHelper.BILL_REF_TEMPLATE,
            title = "Scan 15 Nov",
            category = "Bills",
            ocrText = ocr,
            sequenceNumber = 4
        )
        assertEquals("Bills_INV-2026-88_2026-11-15", name)
    }

    @Test
    fun privacyDetector_detectsSensitiveValuesAndMasksPreviews() {
        val sample = "Name: Raman\nAadhaar: 2345 6789 0123\nPAN: ABCDE1234F\nPhone: +91 98765 43210\nEmail: raman.mehta@example.com"
        val findings = PrivacyDetector.scanText(sample)
        val kinds = findings.map { it.kind }.toSet()
        assertTrue(PrivacyFindingKind.AADHAAR_LIKE in kinds)
        assertTrue(PrivacyFindingKind.PAN_LIKE in kinds)
        assertTrue(PrivacyFindingKind.PHONE in kinds)
        assertTrue(PrivacyFindingKind.EMAIL in kinds)

        val aadhaar = findings.first { it.kind == PrivacyFindingKind.AADHAAR_LIKE }
        assertEquals("XXXX-XXXX-0123", aadhaar.maskedPreview)
        assertTrue(PrivacyDetector.containsSensitiveValue("2345-6789-0123", findings))

        val snippet = PrivacyDetector.extractSnippet(sample, "ABCDE1234F", radiusChars = 12)
        assertNotNull(snippet)
        assertTrue(snippet!!.contains("ABCDE1234F"))
    }

    @Test
    fun geometryWorkspace_producesConsistentQuadAcrossRepeatedFrames() {
        val w = 120
        val h = 160
        val luma = ByteArray(w * h) { 30 }
        for (y in 20 until 140) {
            for (x in 18 until 102) {
                luma[y * w + x] = 225.toByte()
            }
        }
        val workspace = GeometryProcessor.QuadDetectionWorkspace()
        val fresh = GeometryProcessor.detectDocumentQuadFromLuma(luma, w, h, workspace = null)
        val run1 = GeometryProcessor.detectDocumentQuadFromLuma(luma, w, h, workspace = workspace)
        val run2 = GeometryProcessor.detectDocumentQuadFromLuma(luma, w, h, workspace = workspace)
        assertEquals(fresh.foundDocument, run1.foundDocument)
        assertEquals(run1.foundDocument, run2.foundDocument)
        assertEquals(run1.confidence, run2.confidence, 0.0001f)
        for (i in 0..3) {
            assertEquals(run1.quad[i].x, run2.quad[i].x, 0.01)
            assertEquals(run1.quad[i].y, run2.quad[i].y, 0.01)
        }
    }

    @Test
    fun settingsCodec_roundTripsProfileNamingAndQuickFolder() {
        val original = AppSettings(
            activeScanProfile = ScanProfile.GOVT_PORTAL,
            namingTemplate = DocumentNamingHelper.CATEGORY_DATE_TEMPLATE,
            quickScanFolderId = "ids"
        )
        val decoded = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(original))
        assertEquals(ScanProfile.GOVT_PORTAL, decoded.activeScanProfile)
        assertEquals(DocumentNamingHelper.CATEGORY_DATE_TEMPLATE, decoded.namingTemplate)
        assertEquals("ids", decoded.quickScanFolderId)

        // Legacy settings JSON without new fields stays backward compatible
        val legacy = DocumentLibraryCodec.decodeSettings("""{"themeMode":"dark"}""")
        assertEquals(ScanProfile.GENERAL, legacy.activeScanProfile)
        assertEquals(DocumentNamingHelper.DEFAULT_TEMPLATE, legacy.namingTemplate)
        assertEquals(null, legacy.quickScanFolderId)
    }

    @Test
    fun pdfEncryption_streamEncryptorMatchesOneShotRc4() {
        val ctx = PdfEncryption.createContext("secret", seedId = ByteArray(16) { it.toByte() })
        val data = ByteArray(90_000) { (it * 17 % 256).toByte() }
        val oneShot = PdfEncryption.encryptObjectData(ctx, objectId = 7, data = data)

        val streamEnc = PdfEncryption.createStreamEncryptor(ctx, objectId = 7)
        val out = ByteArray(data.size)
        val inChunk = ByteArray(4096)
        val outChunk = ByteArray(4096)
        var offset = 0
        while (offset < data.size) {
            val len = minOf(inChunk.size, data.size - offset)
            System.arraycopy(data, offset, inChunk, 0, len)
            streamEnc.transform(inChunk, len, outChunk)
            System.arraycopy(outChunk, 0, out, offset, len)
            offset += len
        }
        assertArrayEquals(oneShot, out)
    }

    @Test
    fun backupFileNaming_formatsPresetsCustomAndSanitizes() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        // 2026-12-29T10:15:30Z
        val fixedMillis = 1798539330000L
        assertEquals(
            "papersnap_backup_2026-12-29_10-15-30.papersnap.backup",
            BackupFileNaming.formatBackupFileName(BackupFileNaming.DEFAULT_TEMPLATE, fixedMillis, utc)
        )
        assertEquals(
            "PaperSnap_2026-12-29_101530.papersnap.backup",
            BackupFileNaming.formatBackupFileName(BackupFileNaming.DATE_TIME_TEMPLATE, fixedMillis, utc)
        )
        assertEquals(
            "backup_20261229_101530.papersnap.backup",
            BackupFileNaming.formatBackupFileName(BackupFileNaming.COMPACT_TEMPLATE, fixedMillis, utc)
        )
        assertEquals(
            "Office-Docs_2026-12-29_101530.papersnap.backup",
            BackupFileNaming.formatBackupFileName("Office:Docs_{date}_{time}.papersnap.backup", fixedMillis, utc)
        )
        assertEquals(
            "papersnap_backup_2026-12-29_10-15-30.papersnap.backup",
            BackupFileNaming.formatBackupFileName("   ", fixedMillis, utc)
        )
    }

    @Test
    fun autoBackupSettings_roundTripAndComputeInterval() {
        val settings = AppSettings(
            backupFileNameTemplate = "MyVault_{date}_{time}",
            autoBackupEnabled = true,
            autoBackupDays = 1,
            backupReminderDays = 0,
            lastBackupMillis = 1000L
        )
        val decoded = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertEquals("MyVault_{date}_{time}", decoded.backupFileNameTemplate)
        assertTrue(decoded.autoBackupEnabled)
        assertEquals(1, decoded.autoBackupDays)
        assertEquals(1, ExpiryReminderHelper.effectiveBackupIntervalDays(decoded))
        assertTrue(ExpiryReminderHelper.isBackupOverdue(decoded, nowMillis = 1000L + 86_400_000L))
        assertFalse(ExpiryReminderHelper.isBackupOverdue(decoded, nowMillis = 1000L + 3_600_000L))

        val legacy = DocumentLibraryCodec.decodeSettings("""{"themeMode":"light"}""")
        assertEquals(BackupFileNaming.DEFAULT_TEMPLATE, legacy.backupFileNameTemplate)
        assertFalse(legacy.autoBackupEnabled)
        assertEquals(7, legacy.autoBackupDays)
    }
}
