package com.papersnap.studio.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class AdvancedFeaturesTest {

    @Test
    fun securityLock_hashesAndVerifiesPinAndTrashExpiry() {
        assertTrue(SecurityLock.isValidPin("1234"))
        assertFalse(SecurityLock.isValidPin("12a4"))
        assertFalse(SecurityLock.isValidPin("123"))

        val stored = SecurityLock.hashPin("4829")
        assertFalse(stored.contains("4829"))
        assertTrue(SecurityLock.verifyPin("4829", stored))
        assertFalse(SecurityLock.verifyPin("0000", stored))

        val now = 1_700_000_000_000L
        val oldDoc = SavedDocument("old", "Old", deletedAtMillis = now - 31L * 86_400_000L)
        val recentDoc = SavedDocument("new", "New", deletedAtMillis = now - 5L * 86_400_000L)
        val expired = SecurityLock.findExpiredTrashedDocs(listOf(oldDoc, recentDoc), retentionDays = 30, nowMillis = now)
        assertEquals(listOf("old"), expired.map { it.id })
        assertEquals(25, SecurityLock.daysUntilTrashPurge(recentDoc.deletedAtMillis!!, 30, now))
    }

    @Test
    fun pdfEncryption_encryptsStreamsAndVerifiesPassword() {
        val seed = ByteArray(16) { it.toByte() }
        val ctx = PdfEncryption.createContext("secret123", seedId = seed)
        assertTrue(ctx.encryptDict.contains("/V 2 /R 3 /Length 128"))

        val oHex = Regex("/O <([0-9A-F]+)>").find(ctx.encryptDict)!!.groupValues[1]
        val uHex = Regex("/U <([0-9A-F]+)>").find(ctx.encryptDict)!!.groupValues[1]
        val oBytes = SecurityLock.hexToBytes(oHex)
        val uBytes = SecurityLock.hexToBytes(uHex)
        assertTrue(PdfEncryption.verifyUserPassword("secret123", oBytes, uBytes, seed))
        assertFalse(PdfEncryption.verifyUserPassword("wrongpass", oBytes, uBytes, seed))

        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)
        val pdfBytes = PdfGenerator.generate(
            items = listOf(PdfPageImage(fakeJpeg, 100, 120, "CONFIDENTIAL TEXT")),
            settings = PdfExportSettings(headerText = "Header", footerText = "Footer", watermarkText = "FOR KYC ONLY"),
            userPassword = "mypwd"
        )
        val ascii = pdfBytes.toString(Charsets.ISO_8859_1)
        assertTrue(ascii.contains("/Encrypt "))
        assertTrue(ascii.contains("/ID [<"))
        // Content stream text must be encrypted, not plaintext
        assertFalse(ascii.contains("CONFIDENTIAL TEXT"))
    }

    @Test
    fun pdfGenerator_unencryptedIncludesHeaderFooterAndWatermark() {
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2)
        val pdfBytes = PdfGenerator.generate(
            items = listOf(PdfPageImage(fakeJpeg, 100, 120, "")),
            settings = PdfExportSettings(headerText = "My Header", footerText = "My Footer", watermarkText = "COPY ONLY", addDateStamp = true)
        )
        val ascii = pdfBytes.toString(Charsets.ISO_8859_1)
        assertFalse(ascii.contains("/Encrypt "))
        assertTrue(ascii.contains("My Header"))
        assertTrue(ascii.contains("My Footer"))
        assertTrue(ascii.contains("COPY ONLY"))
    }

    @Test
    fun backupCrypto_roundTripsAndRejectsWrongPassword() {
        val payload = "PaperSnap encrypted library payload 12345".toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(payload, "raman-2026")
        assertNotEquals(payload.toList(), encrypted.toList())
        val decrypted = BackupCrypto.decrypt(encrypted, "raman-2026")
        assertArrayEquals(payload, decrypted)

        try {
            BackupCrypto.decrypt(encrypted, "wrong-pw")
            fail("Expected decryption failure for wrong password")
        } catch (_: Exception) {
            // Expected GCM auth tag failure
        }
    }

    @Test
    fun receiptExtractor_parsesInrTotalDateInvoiceAndCsv() {
        val sample = """
            Fresh Mart Supermarket
            Tax Invoice
            Invoice No: INV-2026-44
            Date: 27/12/2026
            Milk   60.00
            Bread  45.00
            Grand Total: ₹1,245.50
        """.trimIndent()
        val r = ReceiptExtractor.extract(sample)
        assertEquals("Fresh Mart Supermarket", r.vendor)
        assertEquals("27/12/2026", r.date)
        assertEquals("INV-2026-44", r.invoiceNumber)
        assertEquals("INR", r.currency)
        assertEquals("1,245.50", r.totalAmount)

        val csv = ReceiptExtractor.toCsv(listOf(r))
        assertTrue(csv.contains("Vendor,Date,Invoice,Currency,Total"))
        assertTrue(csv.contains("\"1,245.50\""))
    }

    @Test
    fun ooxmlExporter_producesValidDocxAndXlsxZipEntries() {
        val docx = OoxmlExporter.exportDocx("My Scan", listOf("Page 1" to "Hello <World> & हिंदी"))
        val docxEntries = zipEntryNames(docx)
        assertTrue(docxEntries.contains("[Content_Types].xml"))
        assertTrue(docxEntries.contains("word/document.xml"))

        val rows = OoxmlExporter.textToTableRows(listOf("Bill 1" to "Item A  100\nItem B  250"))
        assertTrue(rows.size >= 3)
        val xlsx = OoxmlExporter.exportXlsx("Expenses", rows)
        val xlsxEntries = zipEntryNames(xlsx)
        assertTrue(xlsxEntries.contains("xl/workbook.xml"))
        assertTrue(xlsxEntries.contains("xl/worksheets/sheet1.xml"))
    }

    @Test
    fun markupAndLibraryV3Codec_roundTripsTagsPinVaultAndSignatures() {
        val sig = SavedSignature(
            id = "sig1",
            name = "Raman",
            colorArgb = 0xFF0F2C59L,
            strokes = listOf(listOf(NormPoint(0.1f, 0.2f), NormPoint(0.8f, 0.7f)))
        )
        val decodedSigs = MarkupCodec.decodeSignatures(MarkupCodec.encodeSignatures(listOf(sig)))
        assertEquals(1, decodedSigs.size)
        assertEquals("sig1", decodedSigs[0].id)
        assertEquals(2, decodedSigs[0].strokes[0].size)

        val doc1 = SavedDocument(
            id = "d1",
            title = "Aadhaar",
            isLocked = true,
            tags = listOf("IDs", "KYC"),
            pages = listOf(
                DocumentPage(
                    id = 1L,
                    name = "Front",
                    fileName = "a.jpg",
                    sharpness = 35,
                    antiGlare = true,
                    annotations = listOf(PageAnnotation("ann1", AnnotationType.REDACT_BLUR, left = 0.2f, top = 0.5f, right = 0.6f, bottom = 0.6f))
                )
            )
        )
        val doc2 = SavedDocument(id = "d2", title = "Electricity Bill", isPinned = true, tags = listOf("Bills"))
        val doc3 = SavedDocument(id = "d3", title = "Notes", updatedAtMillis = Long.MAX_VALUE / 2)

        val encoded = DocumentLibraryCodec.encodeLibrary(DocumentLibrarySnapshot(listOf(doc1, doc2, doc3), "d2"))
        val decoded = DocumentLibraryCodec.decodeLibrary(encoded)
        assertEquals(3, decoded.documents.size)
        assertTrue(decoded.documents[0].isLocked)
        assertTrue(decoded.documents[0].pages[0].antiGlare)
        assertEquals(AnnotationType.REDACT_BLUR, decoded.documents[0].pages[0].annotations[0].type)

        // Vault doc hidden from All filter
        val allDocs = DocumentLibraryCodec.filterAndSort(decoded.documents, "", DocumentSortOrder.RECENT, LibraryFilter.All)
        assertEquals(listOf("d2", "d3"), allDocs.map { it.id }) // pinned doc2 stays on top!
        val vaultDocs = DocumentLibraryCodec.filterAndSort(decoded.documents, "", DocumentSortOrder.RECENT, LibraryFilter.Vault)
        assertEquals(listOf("d1"), vaultDocs.map { it.id })
        val billDocs = DocumentLibraryCodec.filterAndSort(decoded.documents, "", DocumentSortOrder.RECENT, LibraryFilter.Tag("Bills"))
        assertEquals(listOf("d2"), billDocs.map { it.id })
    }

    @Test
    fun geometryAndFilters_bookSplitHashGlareAndSharpness() {
        val w = 100; val h = 60
        val spread = IntArray(w * h) { 0xFFEEEEEE.toInt() }
        // Dark spine crease at x = 46
        for (y in 0 until h) {
            spread[y * w + 46] = 0xFF222222.toInt()
            spread[y * w + 47] = 0xFF222222.toInt()
        }
        val splitX = GeometryProcessor.findBookSpineSplitX(spread, w, h)
        assertTrue(splitX in 45..48)

        val h1 = GeometryProcessor.computeAverageHash(spread, w, h)
        val h2 = GeometryProcessor.computeAverageHash(spread, w, h)
        assertEquals(0, GeometryProcessor.hashHammingDistance(h1, h2))

        val brightPatch = IntArray(16) { 0xFFFCFCFC.toInt() }
        val deglared = ImageFilterMath.applyGlareReductionPixels(brightPatch, 4, 4)
        assertTrue((deglared[0] and 0xFF) < 252)

        val edge = IntArray(9) { if (it == 4) 0xFFCCCCCC.toInt() else 0xFF666666.toInt() }
        val sharp = ImageFilterMath.applySharpnessPixels(edge, 3, 3, 80)
        assertTrue((sharp[4] and 0xFF) > 0xCC)
    }

    @Test
    fun appSettings_roundTripsPhoneLockWithoutCustomPin() {
        val phoneLockOnly = AppSettings(
            appLockEnabled = true,
            appPinHash = null,
            useDeviceCredential = true,
            useBiometricLock = true
        )
        val encoded = DocumentLibraryCodec.encodeSettings(phoneLockOnly)
        val decoded = DocumentLibraryCodec.decodeSettings(encoded)
        assertTrue(decoded.appLockEnabled)
        assertTrue(decoded.useDeviceCredential)
        assertEquals(null, decoded.appPinHash)

        // App lock with neither custom PIN nor device credential must stay disabled
        val invalid = DocumentLibraryCodec.encodeSettings(
            AppSettings(appLockEnabled = true, appPinHash = null, useDeviceCredential = false)
        )
        assertFalse(DocumentLibraryCodec.decodeSettings(invalid).appLockEnabled)
    }

    @Test
    fun selectiveExport_filtersExcludedPagesAndComputesSelection() {
        val pages = listOf(
            DocumentPage(id = 10L, name = "Page 1", fileName = "1.jpg"),
            DocumentPage(id = 20L, name = "Page 2", fileName = "2.jpg"),
            DocumentPage(id = 30L, name = "Page 3", fileName = "3.jpg")
        )
        assertEquals(listOf(10L, 20L, 30L), DocumentLibraryCodec.filterExportablePages(pages, emptySet()).map { it.id })
        val excluded = DocumentLibraryCodec.computeExcludedForSelection(pages, setOf(10L, 30L))
        assertEquals(setOf(20L), excluded)
        assertEquals(listOf(10L, 30L), DocumentLibraryCodec.filterExportablePages(pages, excluded).map { it.id })
        assertTrue(DocumentLibraryCodec.filterExportablePages(pages, setOf(10L, 20L, 30L)).isEmpty())
    }

    @Test
    fun ocrLanguage_roundTripsAllSixModesAndAutoChoosesScript() {
        assertEquals(OcrLanguage.AUTO, OcrLanguage.fromWire("auto"))
        assertEquals(OcrLanguage.LATIN, OcrLanguage.fromWire("latin"))
        assertEquals(OcrLanguage.DEVANAGARI, OcrLanguage.fromWire("devanagari"))
        assertEquals(OcrLanguage.CHINESE, OcrLanguage.fromWire("chinese"))
        assertEquals(OcrLanguage.JAPANESE, OcrLanguage.fromWire("japanese"))
        assertEquals(OcrLanguage.KOREAN, OcrLanguage.fromWire("korean"))
        assertEquals(OcrLanguage.LATIN, OcrLanguage.fromWire("unknown_script"))
        assertEquals(6, OcrLanguage.entries.size)

        // Pure English keeps Latin output
        assertEquals("Invoice 12345", OcrTextHelper.chooseAutoOcrText("Invoice 12345", "Invoice 123"))
        // Hindi / bilingual with clear Devanagari picks Devanagari result
        assertEquals("नाम: रमन मेहता", OcrTextHelper.chooseAutoOcrText("Naam Raman", "नाम: रमन मेहता"))
        // Empty fallback
        assertEquals("Only Latin", OcrTextHelper.chooseAutoOcrText("Only Latin", "   "))
        assertEquals("केवल हिंदी", OcrTextHelper.chooseAutoOcrText("", "केवल हिंदी"))
    }

    @Test
    fun exportFormat_hasValidExtensionsMimeTypesAndMultiFileFlags() {
        assertEquals(10, ExportFormat.entries.size)
        assertEquals(".pdf", ExportFormat.PDF.extensionLabel)
        assertEquals("application/pdf", ExportFormat.LOCKED_PDF.mimeType)
        assertTrue(ExportFormat.JPEG.supportsMultiFile)
        assertTrue(ExportFormat.PNG.supportsMultiFile)
        assertFalse(ExportFormat.PDF.supportsMultiFile)
        assertFalse(ExportFormat.LONG_IMAGE.supportsMultiFile)
        assertEquals(".docx", ExportFormat.DOCX.extensionLabel)
        assertEquals(".xlsx", ExportFormat.XLSX.extensionLabel)
        assertEquals("text/csv", ExportFormat.CSV.mimeType)
        assertEquals(".txt", ExportFormat.TXT.extensionLabel)
        assertEquals("text/plain", ExportFormat.TXT.mimeType)
        assertEquals(".md", ExportFormat.MD.extensionLabel)
        assertEquals("text/markdown", ExportFormat.MD.mimeType)
    }

    @Test
    fun qrTextLogFormatter_formatsEntriesAndCountsDeterministically() {
        val ist = java.util.TimeZone.getTimeZone("Asia/Kolkata")
        val ts = 1_766_900_000_000L // deterministic epoch
        val urlEntry = QrTextLogFormatter.formatEntry(
            typeLabel = "URL",
            value = "https://papersnap.app",
            displayValue = "https://papersnap.app",
            timestampMillis = ts,
            timeZone = ist,
            locale = java.util.Locale.ENGLISH
        )
        assertTrue(urlEntry.contains("| URL ==="))
        assertTrue(urlEntry.contains("https://papersnap.app"))
        assertFalse(urlEntry.contains("Raw: "))

        val wifiEntry = QrTextLogFormatter.formatEntry(
            typeLabel = "Wi-Fi",
            value = "WIFI:S:HomeNet;T:WPA;P:pass123;;",
            displayValue = "Wi-Fi: HomeNet\nPass: pass123",
            timestampMillis = ts,
            timeZone = ist,
            locale = java.util.Locale.ENGLISH
        )
        assertTrue(wifiEntry.contains("| Wi-Fi ==="))
        assertTrue(wifiEntry.contains("Wi-Fi: HomeNet\nPass: pass123"))
        assertTrue(wifiEntry.contains("Raw: WIFI:S:HomeNet;T:WPA;P:pass123;;"))

        val combined = urlEntry + wifiEntry
        assertEquals(2, QrTextLogFormatter.countEntries(combined))
        assertEquals(0, QrTextLogFormatter.countEntries(""))
    }

    @Test
    fun efficiencyFeatures_titleSuggesterQrSearchDedupAndExportPreset() {
        // Smart title suggestion skips URLs/noise and picks meaningful heading
        val ocrSample = """
            https://example.com
            12345
            Apollo Pharmacy Invoice
            Date: 28/12/2026
        """.trimIndent()
        assertEquals("Apollo Pharmacy Invoice", OcrTitleSuggester.suggest(ocrSample))
        assertEquals(null, OcrTitleSuggester.suggest("123 456\n---"))

        // Duplicate QR check & search filter
        val e1 = QrTextLogFormatter.formatEntry("URL", "https://one.example", timestampMillis = 1_766_900_000_000L)
        val e2 = QrTextLogFormatter.formatEntry(
            "Wi-Fi",
            "WIFI:S:Office;T:WPA;P:secret;;",
            "Wi-Fi: Office\nPass: secret",
            timestampMillis = 1_766_900_060_000L
        )
        val log = e1 + e2
        assertTrue(QrTextLogFormatter.containsValue(log, "https://one.example"))
        assertTrue(QrTextLogFormatter.containsValue(log, "WIFI:S:Office;T:WPA;P:secret;;"))
        assertFalse(QrTextLogFormatter.containsValue(log, "https://two.example"))
        val filtered = QrTextLogFormatter.filterEntries(log, "office")
        assertTrue(filtered.contains("Office"))
        assertFalse(filtered.contains("one.example"))

        // Export format persistence & presets
        val saved = AppSettings(lastExportFormat = ExportFormat.DOCX)
        val decoded = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(saved))
        assertEquals(ExportFormat.DOCX, decoded.lastExportFormat)
        assertEquals(ExportFormat.PDF, ExportFormat.fromWire("unknown"))
        assertEquals(200, ExportPreset.GOVT_200KB.targetMaxSizeKb)
    }

    @Test
    fun signatureBackgroundRemover_removesShadowedPaperRecolorsAndAutoCropsInk() {
        val w = 80
        val h = 50
        // Simulate uneven shadow across paper: left=170, right=245
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            val shade = 170 + (x * 75) / w
            (0xFF shl 24) or (shade shl 16) or (shade shl 8) or shade
        }
        // Draw crisp blue signature stroke in a small box (x in 22..52, y in 18..26)
        for (x in 22..52) {
            val y = 20 + ((x - 22) % 5)
            pixels[y * w + x] = 0xFF0F2C7FL.toInt()
            pixels[(y + 1) * w + x] = 0xFF0F2C7FL.toInt()
        }

        val cleanedOriginal = SignatureBackgroundRemover.removeBackground(
            pixels = pixels,
            width = w,
            height = h,
            sensitivity = 55,
            inkColorArgb = null
        )
        assertFalse(cleanedOriginal.isEmpty)
        assertTrue("Expected auto-crop width < $w, got ${cleanedOriginal.width}", cleanedOriginal.width < w)
        assertTrue("Expected auto-crop height < $h, got ${cleanedOriginal.height}", cleanedOriginal.height < h)
        // Corner of cropped bounding box should be transparent paper background
        val cornerAlpha = (cleanedOriginal.pixels[0] ushr 24) and 0xFF
        assertEquals(0, cornerAlpha)
        // Must contain solid opaque ink pixels
        val opaqueInkCount = cleanedOriginal.pixels.count { ((it ushr 24) and 0xFF) > 180 }
        assertTrue("Expected opaque ink pixels, got $opaqueInkCount", opaqueInkCount > 20)

        // Verify ink recoloring option
        val cleanedBlack = SignatureBackgroundRemover.removeBackground(
            pixels = pixels,
            width = w,
            height = h,
            sensitivity = 55,
            inkColorArgb = SignatureInkColor.BLACK.argb
        )
        assertFalse(cleanedBlack.isEmpty)
        val sampleOpaque = cleanedBlack.pixels.first { ((it ushr 24) and 0xFF) > 200 }
        assertEquals(0x111827, sampleOpaque and 0xFFFFFF)

        // Blank paper returns isEmpty = true
        val blankPaper = IntArray(40 * 30) { 0xFFECECECL.toInt() }
        assertTrue(SignatureBackgroundRemover.removeBackground(blankPaper, 40, 30, 55, null).isEmpty)
    }

    @Test
    fun savedSignatureImageAndDefaultSaveFolder_roundTripInCodecs() {
        val uploaded = SavedSignature(
            id = "sig-img",
            name = "Digital Raman",
            imageFileName = "sig_abc123.png"
        )
        val vector = SavedSignature(
            id = "sig-vec",
            name = "Drawn",
            strokes = listOf(listOf(NormPoint(0.1f, 0.2f), NormPoint(0.5f, 0.6f)))
        )
        val decodedSigs = MarkupCodec.decodeSignatures(MarkupCodec.encodeSignatures(listOf(uploaded, vector)))
        assertEquals(2, decodedSigs.size)
        assertEquals("sig_abc123.png", decodedSigs[0].imageFileName)
        assertEquals(null, decodedSigs[1].imageFileName)

        // Legacy signature JSON without imageFileName field must decode cleanly
        val legacy = MarkupCodec.decodeSignatures("""[{"id":"old","name":"Old","strokes":[]}]""")
        assertEquals(1, legacy.size)
        assertEquals(null, legacy[0].imageFileName)

        // Default save folder URI + label persistence
        val settings = AppSettings(
            defaultSaveFolderUri = "content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FPaperSnap",
            defaultSaveFolderLabel = "Documents/PaperSnap"
        )
        val decodedSettings = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertEquals(settings.defaultSaveFolderUri, decodedSettings.defaultSaveFolderUri)
        assertEquals("Documents/PaperSnap", decodedSettings.defaultSaveFolderLabel)

        // If URI is null, label must also decode as null (Always ask mode)
        val cleared = DocumentLibraryCodec.decodeSettings("""{"defaultSaveFolderUri":null,"defaultSaveFolderLabel":"Old"}""")
        assertEquals(null, cleared.defaultSaveFolderUri)
        assertEquals(null, cleared.defaultSaveFolderLabel)

        // Folder label formatting
        assertEquals("Documents/PaperSnap", DocumentLibraryCodec.formatTreeFolderLabel("primary:Documents/PaperSnap"))
        assertEquals("Internal Storage", DocumentLibraryCodec.formatTreeFolderLabel("primary:"))
        assertEquals("Scans (1234-ABCD)", DocumentLibraryCodec.formatTreeFolderLabel("1234-ABCD:Scans"))
    }

    @Test
    fun parsePageRangeIndices_handlesRangesDuplicatesAndBounds() {
        assertEquals(listOf(0, 1, 2, 4), DocumentLibraryCodec.parsePageRangeIndices("1-3, 5, 2, 99, 0", 6))
        assertEquals(listOf(1, 2, 3), DocumentLibraryCodec.parsePageRangeIndices("4-2", 6))
        assertTrue(DocumentLibraryCodec.parsePageRangeIndices("abc, 0, 10", 5).isEmpty())
        assertTrue(DocumentLibraryCodec.parsePageRangeIndices("1-3", 0).isEmpty())
    }

    @Test
    fun signatureKind_roundTripsAndDefaultsLegacyToSignature() {
        val stamp = SavedSignature(
            id = "st1",
            name = "ABC Corp Stamp",
            imageFileName = "sig_stamp.png",
            kind = SignatureKind.STAMP
        )
        val sign = SavedSignature(
            id = "sg1",
            name = "Raman",
            imageFileName = "sig_raman.png",
            kind = SignatureKind.SIGNATURE
        )
        val decoded = MarkupCodec.decodeSignatures(MarkupCodec.encodeSignatures(listOf(stamp, sign)))
        assertEquals(2, decoded.size)
        assertEquals(SignatureKind.STAMP, decoded[0].kind)
        assertEquals(SignatureKind.SIGNATURE, decoded[1].kind)

        val legacy = MarkupCodec.decodeSignatures("""[{"id":"old","name":"Legacy","strokes":[]}]""")
        assertEquals(SignatureKind.SIGNATURE, legacy[0].kind)
    }

    @Test
    fun expiryReminderHelper_computesBadgesTriggersAndBackupOverdue() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val now = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 28, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val expired = now - 3L * 86_400_000L
        val today = now
        val in5d = now + 5L * 86_400_000L
        val in20d = now + 20L * 86_400_000L
        val in45d = now + 45L * 86_400_000L

        assertEquals(ExpiryUrgency.EXPIRED, ExpiryReminderHelper.computeStatus(expired, now, utc).urgency)
        assertEquals("Expired 3d", ExpiryReminderHelper.computeStatus(expired, now, utc).badgeText)
        assertEquals(ExpiryUrgency.SOON_7D, ExpiryReminderHelper.computeStatus(today, now, utc).urgency)
        assertEquals("Expires today", ExpiryReminderHelper.computeStatus(today, now, utc).badgeText)
        assertEquals(ExpiryUrgency.SOON_7D, ExpiryReminderHelper.computeStatus(in5d, now, utc).urgency)
        assertEquals("5d left", ExpiryReminderHelper.computeStatus(in5d, now, utc).badgeText)
        assertEquals(ExpiryUrgency.UPCOMING_30D, ExpiryReminderHelper.computeStatus(in20d, now, utc).urgency)
        assertEquals(ExpiryUrgency.OK, ExpiryReminderHelper.computeStatus(in45d, now, utc).urgency)

        // All three triggers (30d, 7d, 0d) should be returned when expiry is 45 days away
        val triggers = ExpiryReminderHelper.computeReminderTriggerTimes(in45d, now, utc)
        assertEquals(listOf(30, 7, 0), triggers.map { it.first })
        // Only 7d and 0d remain when expiry is 20 days away
        val nearTriggers = ExpiryReminderHelper.computeReminderTriggerTimes(in20d, now, utc)
        assertEquals(listOf(7, 0), nearTriggers.map { it.first })

        // Scheduled backup overdue detection
        assertFalse(ExpiryReminderHelper.isBackupOverdue(AppSettings(backupReminderDays = 0, lastBackupMillis = 0L), now))
        assertTrue(ExpiryReminderHelper.isBackupOverdue(AppSettings(backupReminderDays = 7, lastBackupMillis = 0L), now))
        assertFalse(ExpiryReminderHelper.isBackupOverdue(AppSettings(backupReminderDays = 7, lastBackupMillis = now - 3L * 86_400_000L), now))
        assertTrue(ExpiryReminderHelper.isBackupOverdue(AppSettings(backupReminderDays = 7, lastBackupMillis = now - 8L * 86_400_000L), now))

        // Codec persistence for expiryDateMillis + backup reminder settings
        val doc = SavedDocument(id = "exp1", title = "Passport", expiryDateMillis = in45d)
        val decodedLib = DocumentLibraryCodec.decodeLibrary(DocumentLibraryCodec.encodeLibrary(DocumentLibrarySnapshot(listOf(doc), "exp1")))
        assertEquals(in45d, decodedLib.documents[0].expiryDateMillis)

        val settings = AppSettings(backupReminderDays = 30, lastBackupMillis = now)
        val decodedSet = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertEquals(30, decodedSet.backupReminderDays)
        assertEquals(now, decodedSet.lastBackupMillis)
    }

    @Test
    fun signatureDetailsAndDefaultIds_roundTripInCodecs() {
        val sign = SavedSignature(
            id = "sg-def",
            name = "Raman Mehta",
            imageFileName = "sig_raman.png",
            kind = SignatureKind.SIGNATURE,
            details = "Director · +91-98XXX-XXXXX"
        )
        val stamp = SavedSignature(
            id = "st-def",
            name = "ABC Pvt Ltd",
            imageFileName = "sig_stamp.png",
            kind = SignatureKind.STAMP,
            details = "GSTIN: 07AABCU9603R1ZM"
        )
        val decodedSigs = MarkupCodec.decodeSignatures(MarkupCodec.encodeSignatures(listOf(sign, stamp)))
        assertEquals("Director · +91-98XXX-XXXXX", decodedSigs[0].details)
        assertEquals("GSTIN: 07AABCU9603R1ZM", decodedSigs[1].details)

        // Legacy signatures without details field default to empty string
        val legacy = MarkupCodec.decodeSignatures("""[{"id":"old","name":"Old","strokes":[]}]""")
        assertEquals("", legacy[0].details)

        // Default signature/stamp IDs round-trip in AppSettings
        val settings = AppSettings(defaultSignatureId = "sg-def", defaultStampId = "st-def")
        val decodedSettings = DocumentLibraryCodec.decodeSettings(DocumentLibraryCodec.encodeSettings(settings))
        assertEquals("sg-def", decodedSettings.defaultSignatureId)
        assertEquals("st-def", decodedSettings.defaultStampId)

        val cleared = DocumentLibraryCodec.decodeSettings("""{"defaultSignatureId":null,"defaultStampId":""}""")
        assertEquals(null, cleared.defaultSignatureId)
        assertEquals(null, cleared.defaultStampId)
    }

    private fun zipEntryNames(bytes: ByteArray): Set<String> {
        val names = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                names.add(e.name)
                e = zis.nextEntry
            }
        }
        return names
    }
}
