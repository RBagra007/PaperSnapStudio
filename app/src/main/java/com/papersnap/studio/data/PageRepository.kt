package com.papersnap.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.papersnap.studio.core.AnnotationType
import com.papersnap.studio.core.AppSettings
import com.papersnap.studio.core.BackupCrypto
import com.papersnap.studio.core.CollageLayout
import com.papersnap.studio.core.DocumentFolder
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.core.DocumentLibrarySnapshot
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.DocumentTextExporter
import com.papersnap.studio.core.EnhancementFilter
import com.papersnap.studio.core.ExportImageFormat
import com.papersnap.studio.core.ExportResult
import com.papersnap.studio.core.GeometryProcessor
import com.papersnap.studio.core.IdCardLayoutEngine
import com.papersnap.studio.core.IdCardSheetConfig
import com.papersnap.studio.core.IdCardSideMode
import com.papersnap.studio.core.ImageFilterMath
import com.papersnap.studio.core.MarkupCodec
import com.papersnap.studio.core.PageCleanupProcessor
import com.papersnap.studio.core.PassportBgTint
import com.papersnap.studio.core.PassportPhotoLayoutEngine
import com.papersnap.studio.core.PassportPhotoPreset
import com.papersnap.studio.core.PassportSheetSize
import com.papersnap.studio.core.PdfExportSettings
import com.papersnap.studio.core.PdfFilePageImage
import com.papersnap.studio.core.PdfGenerator
import com.papersnap.studio.core.PdfPageImage
import com.papersnap.studio.core.PointD
import com.papersnap.studio.core.PortablePageData
import com.papersnap.studio.core.ProjectJsonCodec
import com.papersnap.studio.core.ProofCollageEngine
import com.papersnap.studio.core.QrTextLogFormatter
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.core.SignatureBackgroundRemover
import com.papersnap.studio.core.StorageBreakdown
import com.papersnap.studio.core.WatermarkPosition
import com.papersnap.studio.core.sanitizeFileName
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class CropApplyResult(
    val originalFileName: String,
    val widthPx: Int,
    val heightPx: Int
)

class PageRepository(private val context: Context) {

    private val pagesDir = File(context.filesDir, "pages").apply { mkdirs() }
    private val signaturesDir = File(context.filesDir, "signatures").apply { mkdirs() }
    private val voiceMemosDir = File(context.filesDir, "voice_memos").apply { mkdirs() }
    private val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
    private val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
    private val tempPdfDir = File(context.cacheDir, "pdf_import").apply { mkdirs() }
    private val legacySessionFile = File(context.filesDir, "session.json")
    private val libraryFile = File(context.filesDir, "library.json")
    private val settingsFile = File(context.filesDir, "settings.json")
    private val signaturesFile = File(context.filesDir, "signatures.json")
    private val qrScansFile = File(context.filesDir, QrTextLogFormatter.LOG_FILE_NAME)

    private val maxThumbCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(4096)
    private val thumbCache = object : LruCache<String, Bitmap>(maxThumbCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val maxSigCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 32L).toInt().coerceIn(2048, 8192)
    private val signatureBitmapCache = object : LruCache<String, Bitmap>(maxSigCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun pageFile(fileName: String): File = File(pagesDir, fileName)
    fun signatureFile(fileName: String): File = File(signaturesDir, fileName)
    fun voiceMemoFile(fileName: String): File = File(voiceMemosDir, fileName)
    fun voiceMemosDirectory(): File = voiceMemosDir

    fun createTempCameraFile(): File =
        File(cameraDir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")

    fun fileProviderUri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    suspend fun loadSettings(): AppSettings = withContext(Dispatchers.IO) {
        if (!settingsFile.exists()) return@withContext AppSettings()
        DocumentLibraryCodec.decodeSettings(settingsFile.readText(Charsets.UTF_8))
    }

    suspend fun saveSettings(settings: AppSettings) = withContext(Dispatchers.IO) {
        runCatching {
            settingsFile.writeText(DocumentLibraryCodec.encodeSettings(settings), Charsets.UTF_8)
        }
    }

    suspend fun loadSignatures(): List<SavedSignature> = withContext(Dispatchers.IO) {
        if (!signaturesFile.exists()) return@withContext emptyList()
        MarkupCodec.decodeSignatures(signaturesFile.readText(Charsets.UTF_8))
    }

    suspend fun saveSignatures(signatures: List<SavedSignature>) = withContext(Dispatchers.IO) {
        runCatching {
            signaturesFile.writeText(MarkupCodec.encodeSignatures(signatures), Charsets.UTF_8)
        }
    }

    suspend fun decodeSignatureSourceFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            decodeNormalizedBitmap(bytes, maxSide = 1200)
        }.getOrNull()
    }

    suspend fun processSignatureBitmap(
        source: Bitmap,
        sensitivity: Int,
        inkColorArgb: Long?
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (source.isRecycled) return@withContext null
        val longest = max(source.width, source.height).coerceAtLeast(1)
        val working = if (longest > 900) {
            val scale = 900f / longest
            val tw = (source.width * scale).roundToInt().coerceAtLeast(1)
            val th = (source.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, tw, th, true)
        } else {
            source
        }
        val pixels = IntArray(working.width * working.height)
        working.getPixels(pixels, 0, working.width, 0, 0, working.width, working.height)
        val cleaned = SignatureBackgroundRemover.removeBackground(
            pixels = pixels,
            width = working.width,
            height = working.height,
            sensitivity = sensitivity,
            inkColorArgb = inkColorArgb
        )
        if (working !== source && !working.isRecycled) working.recycle()
        if (cleaned.isEmpty) return@withContext null
        Bitmap.createBitmap(cleaned.width, cleaned.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(cleaned.pixels, 0, cleaned.width, 0, 0, cleaned.width, cleaned.height)
        }
    }

    suspend fun saveUploadedSignatureImage(cleanedBitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "sig_${UUID.randomUUID()}.png"
            val target = signatureFile(fileName)
            FileOutputStream(target).use { out ->
                cleanedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            signatureBitmapCache.put(fileName, cleanedBitmap.copy(Bitmap.Config.ARGB_8888, false))
            fileName
        }.getOrNull()
    }

    /** Re-runs automatic background removal on an already saved uploaded signature or stamp PNG. */
    suspend fun recleanSignatureImage(fileName: String, sensitivity: Int = 64): Bitmap? = withContext(Dispatchers.IO) {
        val current = loadSignatureBitmapSync(fileName) ?: return@withContext null
        val cleaned = processSignatureBitmap(current, sensitivity = sensitivity, inkColorArgb = null)
            ?: return@withContext null
        runCatching {
            val target = signatureFile(fileName)
            FileOutputStream(target).use { out ->
                cleaned.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val copy = cleaned.copy(Bitmap.Config.ARGB_8888, false)
            signatureBitmapCache.put(fileName, copy)
            copy
        }.getOrNull()
    }

    fun loadSignatureBitmapSync(fileName: String): Bitmap? {
        signatureBitmapCache.get(fileName)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val file = signatureFile(fileName)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.also { bmp ->
                signatureBitmapCache.put(fileName, bmp)
            }
        }.getOrNull()
    }

    suspend fun loadSignatureBitmaps(signatures: List<SavedSignature>): Map<String, Bitmap> = withContext(Dispatchers.IO) {
        buildMap {
            for (sig in signatures) {
                val fn = sig.imageFileName ?: continue
                loadSignatureBitmapSync(fn)?.let { put(sig.id, it) }
            }
        }
    }

    private fun resolveSignatureBitmapsSync(signatures: Map<String, SavedSignature>): Map<String, Bitmap> {
        if (signatures.isEmpty()) return emptyMap()
        val out = mutableMapOf<String, Bitmap>()
        for ((id, sig) in signatures) {
            val fn = sig.imageFileName ?: continue
            loadSignatureBitmapSync(fn)?.let { out[id] = it }
        }
        return out
    }

    suspend fun deleteSignatureImage(fileName: String?) = withContext(Dispatchers.IO) {
        if (!fileName.isNullOrBlank()) {
            signatureBitmapCache.remove(fileName)
            signatureFile(fileName).delete()
        }
        thumbCache.evictAll()
    }

    suspend fun loadLibrary(): DocumentLibrarySnapshot = withContext(Dispatchers.IO) {
        if (libraryFile.exists()) {
            return@withContext runCatching {
                DocumentLibraryCodec.decodeLibrary(
                    jsonText = libraryFile.readText(Charsets.UTF_8),
                    pageFileExists = { pageFile(it).exists() },
                    pdfFileExists = { File(it).exists() }
                )
            }.getOrElse {
                DocumentLibrarySnapshot(emptyList(), null)
            }
        }

        if (legacySessionFile.exists()) {
            val migrated = runCatching {
                val root = JSONObject(legacySessionFile.readText(Charsets.UTF_8))
                val arr = root.optJSONArray("pages") ?: JSONArray()
                val pages = DocumentLibraryCodec.decodePages(arr) { pageFile(it).exists() }
                if (pages.isEmpty()) {
                    DocumentLibrarySnapshot(emptyList(), null)
                } else {
                    val now = System.currentTimeMillis()
                    val title = pages.first().name.ifBlank { DocumentLibraryCodec.defaultScanTitle(now) }
                    val rawSel = if (root.has("selectedPageId") && !root.isNull("selectedPageId")) {
                        root.optLong("selectedPageId")
                    } else {
                        null
                    }
                    val sel = rawSel?.takeIf { sid -> pages.any { it.id == sid } } ?: pages.first().id
                    val nextId = max(root.optLong("nextId", 1L), (pages.maxOfOrNull { it.id } ?: 0L) + 1L)
                    val doc = SavedDocument(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        pages = pages,
                        selectedPageId = sel,
                        nextPageId = nextId,
                        pdfSettings = PdfExportSettings(fileName = sanitizeFileName(title)),
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                    DocumentLibrarySnapshot(listOf(doc), doc.id)
                }
            }.getOrElse {
                DocumentLibrarySnapshot(emptyList(), null)
            }
            if (migrated.documents.isNotEmpty()) {
                saveLibrary(migrated.documents, migrated.activeDocumentId, migrated.folders)
            }
            return@withContext migrated
        }

        DocumentLibrarySnapshot(emptyList(), null)
    }

    suspend fun saveLibrary(
        documents: List<SavedDocument>,
        activeDocumentId: String?,
        folders: List<DocumentFolder>
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val json = DocumentLibraryCodec.encodeLibrary(
                DocumentLibrarySnapshot(documents, activeDocumentId, folders)
            )
            val tmp = File(context.filesDir, "library.json.tmp")
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(libraryFile)) {
                libraryFile.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        pageId: Long,
        fallbackName: String,
        defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL
    ): DocumentPage? = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: fallbackName
            val cleanName = displayName.substringBeforeLast('.').ifBlank { fallbackName }
            val tempBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            val bitmap = decodeNormalizedBitmap(tempBytes, maxSide = 2400) ?: return@runCatching null
            val hash = computeBitmapHash(bitmap)
            val fileName = saveBitmapToNewPage(bitmap)
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()
            DocumentPage(
                id = pageId,
                name = cleanName,
                fileName = fileName,
                filter = defaultFilter,
                widthPx = w,
                heightPx = h,
                pageHash = hash
            )
        }.getOrNull()
    }

    suspend fun importFromFile(
        file: File,
        pageId: Long,
        displayName: String,
        defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL
    ): DocumentPage? = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || file.length() == 0L) return@runCatching null
            val bytes = file.readBytes()
            val bitmap = decodeNormalizedBitmap(bytes, maxSide = 2400) ?: return@runCatching null
            val hash = computeBitmapHash(bitmap)
            val fileName = saveBitmapToNewPage(bitmap)
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()
            file.delete()
            DocumentPage(
                id = pageId,
                name = displayName,
                fileName = fileName,
                filter = defaultFilter,
                widthPx = w,
                heightPx = h,
                pageHash = hash
            )
        }.getOrNull()
    }

    /**
     * Imports each page of an existing PDF using Android's built-in PdfRenderer.
     */
    suspend fun importPdfFromStream(
        inputStream: InputStream,
        startPageId: Long,
        baseName: String,
        defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL
    ): List<DocumentPage> = withContext(Dispatchers.IO) {
        val tempFile = File(tempPdfDir, "import_${System.currentTimeMillis()}.pdf")
        try {
            FileOutputStream(tempFile).use { inputStream.copyTo(it) }
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { pdf ->
                    val maxPages = pdf.pageCount.coerceAtMost(40)
                    buildList {
                        var nextId = startPageId
                        for (i in 0 until maxPages) {
                            val page = pdf.openPage(i)
                            try {
                                val longest = max(page.width, page.height).coerceAtLeast(1)
                                val scale = (1800f / longest).coerceIn(1f, 3f)
                                val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                                val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val fileName = saveBitmapToNewPage(bmp)
                                bmp.recycle()
                                add(
                                    DocumentPage(
                                        id = nextId++,
                                        name = "$baseName - Page ${i + 1}",
                                        fileName = fileName,
                                        filter = defaultFilter,
                                        widthPx = w,
                                        heightPx = h
                                    )
                                )
                            } finally {
                                page.close()
                            }
                        }
                    }
                }
            }
        } finally {
            tempFile.delete()
        }
    }

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBoxInit() {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    suspend fun copyStreamToTempPdf(inputStream: InputStream): File = withContext(Dispatchers.IO) {
        val tempFile = File(tempPdfDir, "extract_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.pdf")
        FileOutputStream(tempFile).use { inputStream.copyTo(it) }
        tempFile
    }

    fun deleteTempPdf(file: File?) {
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }

    /** Returns true if Android's PdfRenderer rejects the PDF due to password encryption. */
    suspend fun isPdfPasswordProtected(pdfFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { false }
            }
        } catch (_: SecurityException) {
            true
        }
    }

    /**
     * Decrypts a password-protected PDF (RC4/AES-128/AES-256) using PDFBox Android into an
     * unencrypted temp PDF so native PdfRenderer can preview, reorder, rotate, and extract pages.
     * Throws [IllegalArgumentException] on wrong password.
     */
    suspend fun unlockPdfToTempFile(sourcePdf: File, password: String): File = withContext(Dispatchers.IO) {
        ensurePdfBoxInit()
        val unlockedFile = File(tempPdfDir, "unlocked_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.pdf")
        try {
            PDDocument.load(sourcePdf, password).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                doc.save(unlockedFile)
            }
            unlockedFile
        } catch (_: InvalidPasswordException) {
            unlockedFile.delete()
            throw IllegalArgumentException("Incorrect PDF password")
        } catch (e: Exception) {
            unlockedFile.delete()
            throw e
        }
    }

    suspend fun getPdfPageCount(pdfFile: File): Int = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { it.pageCount }
        }
    }

    suspend fun renderPdfPageThumbnail(
        pdfFile: File,
        pageIndex: Int,
        maxSide: Int = 340
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pageIndex < 0) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { pdf ->
                    if (pageIndex >= pdf.pageCount) return@use null
                    val page = pdf.openPage(pageIndex)
                    try {
                        val longest = max(page.width, page.height).coerceAtLeast(1)
                        val scale = (maxSide.toFloat() / longest).coerceIn(0.1f, 2f)
                        val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    } finally {
                        page.close()
                    }
                }
            }
        }.getOrNull()
    }

    suspend fun importPdfFromTempFile(
        pdfFile: File,
        startPageId: Long,
        baseName: String,
        defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL
    ): List<DocumentPage> = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                val maxPages = pdf.pageCount.coerceAtMost(60)
                val pairs = (0 until maxPages).map { it to 0 }
                importPdfPagesSubset(pdfFile, pairs, startPageId, baseName, defaultFilter)
            }
        }
    }

    suspend fun importPdfPagesSubset(
        pdfFile: File,
        selectedPages: List<Pair<Int, Int>>,
        startPageId: Long,
        baseName: String,
        defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL
    ): List<DocumentPage> = withContext(Dispatchers.IO) {
        require(selectedPages.isNotEmpty()) { "Select at least 1 page" }
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                val valid = selectedPages.filter { it.first in 0 until pdf.pageCount }
                buildList {
                    var nextId = startPageId
                    for ((idx, rotDeg) in valid) {
                        val page = pdf.openPage(idx)
                        try {
                            val longest = max(page.width, page.height).coerceAtLeast(1)
                            val scale = (1800f / longest).coerceIn(1f, 3f)
                            val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                            val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                            val rawBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            rawBmp.eraseColor(Color.WHITE)
                            page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val bmp = rotateBitmapIfNeeded(rawBmp, rotDeg)
                            if (bmp !== rawBmp) rawBmp.recycle()
                            val fileName = saveBitmapToNewPage(bmp)
                            val fw = bmp.width
                            val fh = bmp.height
                            bmp.recycle()
                            add(
                                DocumentPage(
                                    id = nextId++,
                                    name = "$baseName - Page ${idx + 1}",
                                    fileName = fileName,
                                    filter = defaultFilter,
                                    widthPx = fw,
                                    heightPx = fh
                                )
                            )
                        } finally {
                            page.close()
                        }
                    }
                }
            }
        }
    }

    /**
     * Extracts selected `(0-based pageIndex, rotationDeg)` entries in exact chosen order
     * from a source PDF into a brand-new PDF file ready to save or share.
     */
    suspend fun exportPdfPagesSubset(
        pdfFile: File,
        selectedPages: List<Pair<Int, Int>>,
        outputBaseName: String,
        qualityPercent: Int = 90
    ): File = withContext(Dispatchers.IO) {
        require(selectedPages.isNotEmpty()) { "Select at least 1 page" }
        val images = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                val valid = selectedPages.filter { it.first in 0 until pdf.pageCount }
                require(valid.isNotEmpty()) { "No valid pages selected" }
                valid.map { (idx, rotDeg) ->
                    val page = pdf.openPage(idx)
                    try {
                        val longest = max(page.width, page.height).coerceAtLeast(1)
                        val scale = (2000f / longest).coerceIn(1f, 3f)
                        val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val rawBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        rawBmp.eraseColor(Color.WHITE)
                        page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val bmp = rotateBitmapIfNeeded(rawBmp, rotDeg)
                        if (bmp !== rawBmp) rawBmp.recycle()
                        val jpeg = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, qualityPercent.coerceIn(50, 100), jpeg)
                        val fw = bmp.width
                        val fh = bmp.height
                        bmp.recycle()
                        PdfPageImage(jpegBytes = jpeg.toByteArray(), width = fw, height = fh, text = "")
                    } finally {
                        page.close()
                    }
                }
            }
        }
        val cleanName = sanitizeFileName(outputBaseName).ifBlank { "extracted-pages" }
        val settings = PdfExportSettings(
            fileName = cleanName,
            paperSize = com.papersnap.studio.core.PaperSize.FIT_IMAGE,
            margin = com.papersnap.studio.core.PageMargin.NONE,
            addPageNumbers = false,
            qualityPercent = qualityPercent
        )
        val pdfBytes = PdfGenerator.generate(images, settings)
        val outDir = File(exportsDir, "extracted").apply { mkdirs() }
        val outFile = File(outDir, "$cleanName.pdf")
        outFile.writeBytes(pdfBytes)
        outFile
    }

    /**
     * Merges pages from multiple external PDF streams in order into DocumentPage entries
     * (capped at [maxTotalPages] to protect memory on mobile devices).
     */
    suspend fun mergeMultiplePdfStreams(
        items: List<Pair<String, InputStream>>,
        defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL,
        maxTotalPages: Int = 80
    ): Pair<List<DocumentPage>, Boolean> = withContext(Dispatchers.IO) {
        var nextId = 1L
        var truncated = false
        val pages = mutableListOf<DocumentPage>()
        for ((rawName, stream) in items) {
            if (pages.size >= maxTotalPages) {
                truncated = true
                runCatching { stream.close() }
                continue
            }
            val cleanName = rawName.substringBeforeLast('.').ifBlank { "PDF" }
            val tempFile = File(tempPdfDir, "merge_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.pdf")
            try {
                FileOutputStream(tempFile).use { stream.copyTo(it) }
                runCatching { stream.close() }
                try {
                    ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                        PdfRenderer(descriptor).use { pdf ->
                            for (i in 0 until pdf.pageCount) {
                                if (pages.size >= maxTotalPages) {
                                    truncated = true
                                    break
                                }
                                val page = pdf.openPage(i)
                                try {
                                    val longest = max(page.width, page.height).coerceAtLeast(1)
                                    val scale = (1800f / longest).coerceIn(1f, 3f)
                                    val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                                    val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val fileName = saveBitmapToNewPage(bmp)
                                    bmp.recycle()
                                    pages.add(
                                        DocumentPage(
                                            id = nextId++,
                                            name = "$cleanName - p${i + 1}",
                                            fileName = fileName,
                                            filter = defaultFilter,
                                            widthPx = w,
                                            heightPx = h
                                        )
                                    )
                                } finally {
                                    page.close()
                                }
                            }
                        }
                    }
                } catch (_: SecurityException) {
                    throw IllegalArgumentException("\"$cleanName\" is password-protected. Unlock it via Extract PDF first.")
                }
            } finally {
                tempFile.delete()
            }
        }
        pages to truncated
    }

    suspend fun createSamplePage(pageId: Long): DocumentPage = withContext(Dispatchers.IO) {
        val w = 800
        val h = 1100
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.parseColor("#FAFCFB")
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        paint.color = Color.parseColor("#17372D")
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 40f
        canvas.drawText("SAMPLE DOCUMENT", 65f, 100f, paint)

        paint.color = Color.parseColor("#146B57")
        paint.strokeWidth = 6f
        canvas.drawLine(65f, 126f, 735f, 126f, paint)

        paint.color = Color.parseColor("#172923")
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        paint.textSize = 28f
        canvas.drawText("Meeting Notes — Q4 Studio Review", 65f, 192f, paint)

        paint.color = Color.parseColor("#31423B")
        paint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        paint.textSize = 21f
        val lines = listOf(
            "1. Finalize mobile scanning and tilted 4-corner crop flow.",
            "2. Confirm offline PDF export with selectable text layer.",
            "3. Verify project JSON compatibility with web studio."
        )
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, 65f, 255f + idx * 42f, paint)
        }

        paint.color = Color.parseColor("#BBC7C1")
        for (i in 0 until 9) {
            val top = 420f + i * 54f
            val rowWidth = 500f + (i % 3) * 65f
            canvas.drawRoundRect(RectF(65f, top, 65f + rowWidth, top + 10f), 5f, 5f, paint)
        }

        paint.color = Color.parseColor("#65736C")
        paint.textSize = 18f
        canvas.drawText("Sample page — add your own photo or camera scan", 65f, 995f, paint)

        val fileName = saveBitmapToNewPage(bitmap)
        bitmap.recycle()

        DocumentPage(
            id = pageId,
            name = "Sample document",
            fileName = fileName,
            widthPx = w,
            heightPx = h
        )
    }

    suspend fun loadDisplayBitmap(page: DocumentPage, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "${page.fileName}@${page.revision}:$maxSide"
        thumbCache.get(key)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        val file = pageFile(page.fileName)
        if (!file.exists()) return@withContext null
        val bmp = decodeDownsampled(file, maxSide, preferRgb565 = maxSide <= 720) ?: return@withContext null
        if (maxSide <= 1200) {
            thumbCache.put(key, bmp)
        }
        bmp
    }

    /**
     * Loads a cached pixel-processed preview bitmap for `Whitepaper`, `Whiteboard`, `B&W`,
     * anti-glare, sharpness, or vector annotations so Compose UI matches PDF export identically.
     */
    suspend fun loadPixelFilteredPreview(
        page: DocumentPage,
        maxSide: Int,
        signatures: Map<String, SavedSignature> = emptyMap()
    ): Bitmap? = withContext(Dispatchers.IO) {
        val needsPixels = ImageFilterMath.requiresPixelProcessing(page.filter) ||
            page.antiGlare || page.sharpness > 0 || page.annotations.isNotEmpty() || page.saturation != 100
        if (!needsPixels) {
            return@withContext loadDisplayBitmap(page, maxSide)
        }
        val sigBitmaps = if (page.annotations.any { it.type == AnnotationType.SIGNATURE }) {
            resolveSignatureBitmapsSync(signatures)
        } else {
            emptyMap()
        }
        val sigHash = if (page.annotations.isEmpty()) 0 else page.annotations.hashCode() xor signatures.keys.hashCode() xor sigBitmaps.keys.hashCode()
        val key = "${page.fileName}@${page.revision}:${page.filter.wireValue}:${page.contrast}:${page.bright}:${page.saturation}:${page.sharpness}:${page.antiGlare}:${page.bwThreshold}:$sigHash:$maxSide"
        thumbCache.get(key)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        val raw = loadDisplayBitmap(page, maxSide) ?: return@withContext null
        val enhanced = processPagePixelsAndMatrix(raw, page)
        val out = if (page.annotations.isNotEmpty()) {
            val mutable = if (enhanced.isMutable && enhanced !== raw) enhanced else enhanced.copy(Bitmap.Config.ARGB_8888, true)
            AnnotationRenderer.drawAnnotations(mutable, page.annotations, signatures, sigBitmaps)
            mutable
        } else {
            enhanced
        }
        if (maxSide <= 1200) {
            thumbCache.put(key, out)
        }
        out
    }

    /**
     * Loads the crop source bitmap — prefers the uncropped `originalFileName` backup
     * so re-cropping is non-destructive and always shows full photo borders.
     */
    suspend fun loadCropSourceBitmap(page: DocumentPage, maxSide: Int = 2200): Bitmap? = withContext(Dispatchers.IO) {
        val sourceFile = page.originalFileName?.let { pageFile(it) }?.takeIf { it.exists() }
            ?: pageFile(page.fileName)
        if (!sourceFile.exists()) return@withContext null
        val raw = decodeDownsampled(sourceFile, maxSide) ?: return@withContext null
        rotateBitmapIfNeeded(raw, page.rot)
    }

    suspend fun loadRotatedBitmap(page: DocumentPage, maxSide: Int): Bitmap? = withContext(Dispatchers.IO) {
        val file = pageFile(page.fileName)
        if (!file.exists()) return@withContext null
        val raw = decodeDownsampled(file, maxSide) ?: return@withContext null
        rotateBitmapIfNeeded(raw, page.rot)
    }

    suspend fun loadEnhancedBitmap(
        page: DocumentPage,
        maxSide: Int,
        signatures: Map<String, SavedSignature> = emptyMap(),
        watermarkText: String = "",
        watermarkLogo: Bitmap? = null,
        watermarkPosition: WatermarkPosition = WatermarkPosition.DIAGONAL,
        watermarkOpacity: Float = 0.25f,
        watermarkAngleDeg: Float = -32f,
        darkReadingMode: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        val rotated = loadRotatedBitmap(page, maxSide) ?: return@withContext null
        val processed = processPagePixelsAndMatrix(rotated, page)
        val hasLogo = watermarkLogo != null && !watermarkLogo.isRecycled
        val needsDraw = page.annotations.isNotEmpty() || watermarkText.isNotBlank() || hasLogo || darkReadingMode
        val finalBmp = if (needsDraw) {
            val mutable = if (processed.isMutable) processed else processed.copy(Bitmap.Config.ARGB_8888, true).also {
                if (processed !== rotated) processed.recycle()
            }
            val sigBitmaps = if (page.annotations.any { it.type == AnnotationType.SIGNATURE }) {
                resolveSignatureBitmapsSync(signatures)
            } else {
                emptyMap()
            }
            AnnotationRenderer.drawAnnotations(mutable, page.annotations, signatures, sigBitmaps)
            if (darkReadingMode) {
                AnnotationRenderer.invertForDarkReading(mutable)
            }
            if (watermarkText.isNotBlank() || hasLogo) {
                AnnotationRenderer.drawWatermark(
                    target = mutable,
                    watermarkText = watermarkText,
                    logoBitmap = watermarkLogo,
                    position = watermarkPosition,
                    opacity = watermarkOpacity,
                    angleDeg = watermarkAngleDeg
                )
            }
            mutable
        } else {
            processed
        }
        if (finalBmp !== rotated && processed !== rotated && !processed.isRecycled && processed !== finalBmp) {
            processed.recycle()
        }
        if (finalBmp !== rotated) rotated.recycle()
        finalBmp
    }

    /**
     * Applies non-destructive perspective crop: preserves original uncropped JPEG in
     * `originalFileName` on first crop so the user can re-crop or revert later.
     */
    suspend fun applyPerspectiveCrop(
        page: DocumentPage,
        sourceBitmap: Bitmap,
        quadInSourceSpace: List<PointD>
    ): CropApplyResult = withContext(Dispatchers.IO) {
        val backupName = page.originalFileName?.takeIf { pageFile(it).exists() } ?: run {
            val newBackup = "orig_${UUID.randomUUID()}.jpg"
            pageFile(page.fileName).copyTo(pageFile(newBackup), overwrite = true)
            newBackup
        }

        val srcW = sourceBitmap.width
        val srcH = sourceBitmap.height
        val srcPixels = IntArray(srcW * srcH)
        sourceBitmap.getPixels(srcPixels, 0, srcW, 0, 0, srcW, srcH)

        val warped = GeometryProcessor.perspectiveWarpPixels(
            srcPixels = srcPixels,
            srcWidth = srcW,
            srcHeight = srcH,
            quad = quadInSourceSpace,
            maxSide = 2200
        )

        val outBitmap = Bitmap.createBitmap(warped.pixels, warped.width, warped.height, Bitmap.Config.ARGB_8888)
        FileOutputStream(pageFile(page.fileName)).use { stream ->
            outBitmap.compress(Bitmap.CompressFormat.JPEG, 94, stream)
        }
        outBitmap.recycle()
        evictCacheFor(page.fileName)
        CropApplyResult(
            originalFileName = backupName,
            widthPx = warped.width,
            heightPx = warped.height
        )
    }

    suspend fun revertCrop(page: DocumentPage): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        val backupName = page.originalFileName ?: return@withContext null
        val backupFile = pageFile(backupName)
        if (!backupFile.exists()) return@withContext null
        backupFile.copyTo(pageFile(page.fileName), overwrite = true)
        evictCacheFor(page.fileName)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(pageFile(page.fileName).absolutePath, bounds)
        bounds.outWidth to bounds.outHeight
    }

    /**
     * Composes 1-sided or 2-sided ID card photos onto a crisp white A4 print sheet
     * using [IdCardLayoutEngine] for accurate ISO ID-1 sizing and spacing.
     */
    suspend fun composeIdCardSheetBitmap(
        frontPage: DocumentPage,
        backPage: DocumentPage?,
        config: IdCardSheetConfig,
        sheetWidth: Int = IdCardLayoutEngine.DEFAULT_SHEET_WIDTH_PX,
        sheetHeight: Int = IdCardLayoutEngine.DEFAULT_SHEET_HEIGHT_PX
    ): Bitmap = withContext(Dispatchers.IO) {
        val out = Bitmap.createBitmap(sheetWidth, sheetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val useTwoSides = backPage != null && config.sideMode == IdCardSideMode.TWO_SIDE
        val layout = IdCardLayoutEngine.computeSheetLayout(
            hasBack = useTwoSides,
            config = config,
            sheetWidth = sheetWidth,
            sheetHeight = sheetHeight
        )

        val maxCardSide = (max(layout.frontSlot.width, layout.frontSlot.height) * 1.2f).roundToInt().coerceIn(500, 1800)
        val scaleFactor = sheetWidth.toFloat() / IdCardLayoutEngine.DEFAULT_SHEET_WIDTH_PX

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9AA9A3")
            style = Paint.Style.STROKE
            strokeWidth = (2.4f * scaleFactor).coerceAtLeast(1.2f)
            pathEffect = DashPathEffect(floatArrayOf(12f * scaleFactor, 9f * scaleFactor), 0f)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#62736C")
            textSize = (24f * scaleFactor).coerceAtLeast(12f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        suspend fun drawCard(page: DocumentPage, slot: com.papersnap.studio.core.CardRect, label: String) {
            val filteredPage = page.copy(filter = config.filter)
            val cardBmp = loadEnhancedBitmap(filteredPage, maxSide = maxCardSide) ?: return
            val fit = IdCardLayoutEngine.fitInsideSlot(cardBmp.width, cardBmp.height, slot)
            val dst = RectF(fit.left, fit.top, fit.right, fit.bottom)
            canvas.drawBitmap(cardBmp, null, dst, drawPaint)
            cardBmp.recycle()

            if (config.showCutBorder) {
                val pad = (6f * scaleFactor).coerceAtLeast(2f)
                val borderRect = RectF(slot.left - pad, slot.top - pad, slot.right + pad, slot.bottom + pad)
                val cr = (14f * scaleFactor).coerceAtLeast(4f)
                canvas.drawRoundRect(borderRect, cr, cr, borderPaint)
            }
            if (config.showSideLabels) {
                val labelY = slot.top - (18f * scaleFactor).coerceAtLeast(8f)
                canvas.drawText(label, slot.left + slot.width / 2f, labelY, labelPaint)
            }
        }

        drawCard(frontPage, layout.frontSlot, "FRONT")
        if (useTwoSides && layout.backSlot != null) {
            drawCard(backPage, layout.backSlot, "BACK")
        }
        out
    }

    suspend fun saveComposedIdCardPage(
        frontPage: DocumentPage,
        backPage: DocumentPage?,
        config: IdCardSheetConfig,
        pageId: Long,
        name: String
    ): DocumentPage = withContext(Dispatchers.IO) {
        val sheet = composeIdCardSheetBitmap(frontPage, backPage, config)
        val fileName = saveBitmapToNewPage(sheet)
        val w = sheet.width
        val h = sheet.height
        sheet.recycle()
        DocumentPage(
            id = pageId,
            name = name,
            fileName = fileName,
            widthPx = w,
            heightPx = h
        )
    }

    /**
     * Splits a 2-page book spread along the detected darkest vertical spine gutter into Left & Right pages.
     */
    suspend fun splitBookSpreadPage(
        page: DocumentPage,
        leftId: Long,
        rightId: Long
    ): Pair<DocumentPage, DocumentPage>? = withContext(Dispatchers.IO) {
        val rotated = loadRotatedBitmap(page, maxSide = 2200) ?: return@withContext null
        val w = rotated.width
        val h = rotated.height
        if (w < 60 || h < 40) {
            rotated.recycle()
            return@withContext null
        }
        val pixels = IntArray(w * h)
        rotated.getPixels(pixels, 0, w, 0, 0, w, h)
        val splitX = GeometryProcessor.findBookSpineSplitX(pixels, w, h).coerceIn((w * 0.35).toInt(), (w * 0.65).toInt())

        val leftBmp = Bitmap.createBitmap(rotated, 0, 0, splitX, h)
        val rightBmp = Bitmap.createBitmap(rotated, splitX, 0, w - splitX, h)
        rotated.recycle()

        val leftFile = saveBitmapToNewPage(leftBmp)
        val rightFile = saveBitmapToNewPage(rightBmp)
        val leftHash = computeBitmapHash(leftBmp)
        val rightHash = computeBitmapHash(rightBmp)
        val lw = leftBmp.width; val lh = leftBmp.height
        val rw = rightBmp.width; val rh = rightBmp.height
        leftBmp.recycle()
        rightBmp.recycle()

        val leftPage = page.copy(
            id = leftId,
            name = "${page.name} (L)",
            fileName = leftFile,
            rot = 0,
            widthPx = lw,
            heightPx = lh,
            revision = 0,
            originalFileName = null,
            cropApplied = false,
            annotations = emptyList(),
            pageHash = leftHash
        )
        val rightPage = page.copy(
            id = rightId,
            name = "${page.name} (R)",
            fileName = rightFile,
            rot = 0,
            widthPx = rw,
            heightPx = rh,
            revision = 0,
            originalFileName = null,
            cropApplied = false,
            annotations = emptyList(),
            pageHash = rightHash
        )
        leftPage to rightPage
    }

    /** Copies a page's backing JPEG (+ optional original backup) safely for Duplicate or Move-to-Document. */
    suspend fun copyPageForDuplicateOrMove(page: DocumentPage, newId: Long, newName: String = page.name): DocumentPage =
        withContext(Dispatchers.IO) {
            val newFile = "${UUID.randomUUID()}.jpg"
            val src = pageFile(page.fileName)
            if (src.exists()) src.copyTo(pageFile(newFile), overwrite = true)
            val newOrig = page.originalFileName?.takeIf { pageFile(it).exists() }?.let { orig ->
                val copied = "orig_${UUID.randomUUID()}.jpg"
                pageFile(orig).copyTo(pageFile(copied), overwrite = true)
                copied
            }
            page.copy(id = newId, name = newName, fileName = newFile, originalFileName = newOrig)
        }

    suspend fun deletePageFiles(page: DocumentPage) = withContext(Dispatchers.IO) {
        evictCacheFor(page.fileName)
        pageFile(page.fileName).delete()
        page.originalFileName?.let {
            evictCacheFor(it)
            pageFile(it).delete()
        }
    }

    suspend fun deleteDocumentFiles(doc: SavedDocument) = withContext(Dispatchers.IO) {
        doc.pages.forEach { page ->
            evictCacheFor(page.fileName)
            pageFile(page.fileName).delete()
            page.originalFileName?.let { pageFile(it).delete() }
        }
        doc.voiceMemoFileName?.let { voiceMemoFile(it).delete() }
        File(exportsDir, sanitizeFileName(doc.id)).deleteRecursively()
        doc.lastExportedPdfPath?.let { File(it).delete() }
    }

    suspend fun clearAllPages(pages: List<DocumentPage>) = withContext(Dispatchers.IO) {
        pages.forEach { page ->
            evictCacheFor(page.fileName)
            pageFile(page.fileName).delete()
            page.originalFileName?.let { pageFile(it).delete() }
        }
    }

    suspend fun exportPdf(
        pages: List<DocumentPage>,
        settings: PdfExportSettings,
        documentId: String = "default",
        signatures: Map<String, SavedSignature> = emptyMap(),
        userPassword: String? = null
    ): ExportResult = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "No pages to export" }
        val watermarkLogo = settings.watermarkSignatureId?.let { id ->
            signatures[id]?.imageFileName?.let { loadSignatureBitmapSync(it) }
        }
        val cleanWm = settings.watermarkText.trim()
        val nonAsciiWatermark = cleanWm.isNotEmpty() && !cleanWm.all { it.code in 0x20..0x7E }
        val bakeWatermarkOnBitmap = watermarkLogo != null ||
            nonAsciiWatermark ||
            (cleanWm.isNotEmpty() && settings.watermarkPosition != WatermarkPosition.DIAGONAL) ||
            (cleanWm.isNotEmpty() && settings.watermarkOpacity != 0.25f) ||
            (cleanWm.isNotEmpty() && settings.watermarkAngleDeg != -32f)
        val bitmapWatermarkText = if (bakeWatermarkOnBitmap) cleanWm else ""
        val basePdfSettings = if (bakeWatermarkOnBitmap) {
            settings.copy(watermarkText = "")
        } else {
            settings
        }
        val pdfSettingsForWriter = if (settings.bookletMode) {
            basePdfSettings.copy(
                pagesPerSheet = com.papersnap.studio.core.PagesPerSheet.TWO,
                orientation = com.papersnap.studio.core.PageOrientation.LANDSCAPE,
                paperSize = com.papersnap.studio.core.PaperSize.A4,
                addBookmarks = false
            )
        } else {
            basePdfSettings
        }
        val bookletSlots: List<Int?>? = if (settings.bookletMode) {
            com.papersnap.studio.core.BookletImpositionEngine.imposeList(pages.size)
        } else {
            null
        }

        val targetBytes = if (settings.targetMaxSizeKb > 0) settings.targetMaxSizeKb.toLong() * 1024L else 0L
        val finalName = "${sanitizeFileName(settings.fileName)}.pdf"
        val docExportDir = File(exportsDir, sanitizeFileName(documentId)).apply { mkdirs() }
        val outFile = File(docExportDir, finalName)
        val stageDir = File(exportsDir, "stage_${UUID.randomUUID()}").apply { mkdirs() }

        val attempts: List<Pair<Int, Int>> = if (targetBytes > 0L) {
            listOf(
                2000 to settings.qualityPercent.coerceIn(45, 92),
                1600 to 72,
                1400 to 60,
                1200 to 50,
                1000 to 42,
                840 to 34,
                700 to 26
            )
        } else {
            listOf(2200 to settings.qualityPercent.coerceIn(45, 100))
        }

        var sheetCountOut = PdfGenerator.sheetCountFor(pages.size, pdfSettingsForWriter.pagesPerSheet)
        try {
            var writtenSize = 0L
            for ((maxSide, quality) in attempts) {
                val renderedCache = arrayOfNulls<File>(pages.size)
                val renderedSizes = Array(pages.size) { 800 to 1100 }
                val vectorStampsCache = Array<List<com.papersnap.studio.core.PdfVectorStamp>>(pages.size) { emptyList() }
                val vectorStrokesCache = Array<List<com.papersnap.studio.core.PdfVectorStroke>>(pages.size) { emptyList() }
                val fileItems = ArrayList<PdfFilePageImage>()
                var blankTmp: File? = null
                try {
                    pages.forEachIndexed { idx, page ->
                        val rasterPage = if (!settings.darkReadingMode && page.annotations.isNotEmpty()) {
                            val vStamps = mutableListOf<com.papersnap.studio.core.PdfVectorStamp>()
                            val vStrokes = mutableListOf<com.papersnap.studio.core.PdfVectorStroke>()
                            val remaining = mutableListOf<com.papersnap.studio.core.PageAnnotation>()
                            for (ann in page.annotations) {
                                when {
                                    ann.type == com.papersnap.studio.core.AnnotationType.TEXT_STAMP &&
                                        PdfGenerator.isAsciiPrintable(ann.text.trim()) -> {
                                        vStamps.add(
                                            com.papersnap.studio.core.PdfVectorStamp(
                                                text = ann.text.trim(),
                                                left = ann.left,
                                                top = ann.top,
                                                right = ann.right,
                                                bottom = ann.bottom,
                                                colorArgb = ann.colorArgb,
                                                transparentBg = ann.transparentBg
                                            )
                                        )
                                    }
                                    ann.type == com.papersnap.studio.core.AnnotationType.PEN &&
                                        ann.alpha >= 0.99f && ann.points.size >= 2 -> {
                                        vStrokes.add(
                                            com.papersnap.studio.core.PdfVectorStroke(
                                                colorArgb = ann.colorArgb,
                                                strokeWidthNorm = ann.strokeWidthNorm,
                                                points = ann.points
                                            )
                                        )
                                    }
                                    ann.type == com.papersnap.studio.core.AnnotationType.SIGNATURE -> {
                                        val sig = ann.signatureId?.let { signatures[it] }
                                        if (sig != null && sig.imageFileName == null && sig.strokes.isNotEmpty()) {
                                            val l = minOf(ann.left, ann.right)
                                            val t = minOf(ann.top, ann.bottom)
                                            val bw = (maxOf(ann.left, ann.right) - l).coerceAtLeast(0.01f)
                                            val bh = (maxOf(ann.top, ann.bottom) - t).coerceAtLeast(0.01f)
                                            val swNorm = (minOf(bw, bh) * 0.045f).coerceIn(0.002f, 0.012f)
                                            sig.strokes.forEach { rawStroke ->
                                                val smooth = com.papersnap.studio.core.SignatureSmoothing.smoothStroke(rawStroke)
                                                if (smooth.size >= 2) {
                                                    vStrokes.add(
                                                        com.papersnap.studio.core.PdfVectorStroke(
                                                            colorArgb = sig.colorArgb,
                                                            strokeWidthNorm = swNorm,
                                                            points = smooth.map { p ->
                                                                com.papersnap.studio.core.NormPoint(l + p.x * bw, t + p.y * bh)
                                                            }
                                                        )
                                                    )
                                                }
                                            }
                                        } else {
                                            remaining.add(ann)
                                        }
                                    }
                                    else -> remaining.add(ann)
                                }
                            }
                            vectorStampsCache[idx] = vStamps
                            vectorStrokesCache[idx] = vStrokes
                            page.copy(annotations = remaining)
                        } else {
                            page
                        }
                        val enhanced = loadEnhancedBitmap(
                            page = rasterPage,
                            maxSide = maxSide,
                            signatures = signatures,
                            watermarkText = bitmapWatermarkText,
                            watermarkLogo = watermarkLogo,
                            watermarkPosition = settings.watermarkPosition,
                            watermarkOpacity = settings.watermarkOpacity,
                            watermarkAngleDeg = settings.watermarkAngleDeg,
                            darkReadingMode = settings.darkReadingMode
                        ) ?: throw IllegalStateException("Could not read ${page.name}")
                        val pageTmp = File(stageDir, "p_$idx.jpg")
                        // Fresh JPEG re-encode automatically strips EXIF camera/GPS metadata
                        pageTmp.outputStream().buffered().use { out ->
                            enhanced.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        }
                        renderedCache[idx] = pageTmp
                        renderedSizes[idx] = enhanced.width to enhanced.height
                        enhanced.recycle()
                    }
                    if (bookletSlots != null) {
                        val refSize = renderedSizes.firstOrNull() ?: (800 to 1100)
                        for ((slotPos, pageIdx) in bookletSlots.withIndex()) {
                            if (pageIdx == null) {
                                val blank = blankTmp ?: File(stageDir, "blank.jpg").also { bf ->
                                    val bmp = Bitmap.createBitmap(refSize.first.coerceAtLeast(64), refSize.second.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(if (settings.darkReadingMode) Color.rgb(20, 25, 29) else Color.WHITE)
                                    bf.outputStream().buffered().use { bmp.compress(Bitmap.CompressFormat.JPEG, 70, it) }
                                    bmp.recycle()
                                    blankTmp = bf
                                }
                                fileItems.add(PdfFilePageImage(blank, refSize.first, refSize.second, "", ""))
                            } else {
                                val f = renderedCache[pageIdx] ?: continue
                                val sz = renderedSizes[pageIdx]
                                fileItems.add(
                                    PdfFilePageImage(
                                        jpegFile = f,
                                        width = sz.first,
                                        height = sz.second,
                                        text = pages[pageIdx].text,
                                        bookmarkTitle = "Slot ${slotPos + 1}",
                                        vectorStamps = vectorStampsCache[pageIdx],
                                        vectorStrokes = vectorStrokesCache[pageIdx]
                                    )
                                )
                            }
                        }
                    } else {
                        pages.forEachIndexed { idx, page ->
                            val f = renderedCache[idx] ?: return@forEachIndexed
                            val sz = renderedSizes[idx]
                            fileItems.add(
                                PdfFilePageImage(
                                    jpegFile = f,
                                    width = sz.first,
                                    height = sz.second,
                                    text = page.text,
                                    bookmarkTitle = page.bookmarkTitle.ifBlank { page.name },
                                    vectorStamps = vectorStampsCache[idx],
                                    vectorStrokes = vectorStrokesCache[idx]
                                )
                            )
                        }
                    }
                    sheetCountOut = PdfGenerator.sheetCountFor(fileItems.size, pdfSettingsForWriter.pagesPerSheet)
                    writtenSize = outFile.outputStream().buffered().use { pdfOut ->
                        PdfGenerator.generateToStream(
                            items = fileItems,
                            settings = pdfSettingsForWriter,
                            outputStream = pdfOut,
                            userPassword = userPassword
                        )
                    }
                } finally {
                    renderedCache.forEach { it?.delete() }
                    blankTmp?.delete()
                }
                if (targetBytes == 0L || writtenSize <= targetBytes) {
                    break
                }
            }
        } finally {
            stageDir.deleteRecursively()
        }

        ExportResult(
            fileName = finalName,
            absolutePath = outFile.absolutePath,
            pageCount = sheetCountOut,
            sizeBytes = outFile.length(),
            isEncrypted = !userPassword.isNullOrEmpty()
        )
    }

    /**
     * Exports all pages of a document as individual JPEG or PNG images (EXIF stripped) ready for sharing.
     */
    suspend fun exportPagesAsImages(
        pages: List<DocumentPage>,
        format: ExportImageFormat,
        qualityPercent: Int,
        baseName: String,
        documentId: String,
        signatures: Map<String, SavedSignature> = emptyMap(),
        watermarkText: String = ""
    ): List<File> = withContext(Dispatchers.IO) {
        val outDir = File(exportsDir, "${sanitizeFileName(documentId)}_images").apply {
            deleteRecursively()
            mkdirs()
        }
        val compressFmt = if (format == ExportImageFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val cleanBase = sanitizeFileName(baseName)
        pages.mapIndexed { idx, page ->
            val bmp = loadEnhancedBitmap(page, maxSide = 2200, signatures = signatures, watermarkText = watermarkText)
                ?: throw IllegalStateException("Could not render ${page.name}")
            val file = File(outDir, "${cleanBase}_page_${idx + 1}.${format.extension}")
            FileOutputStream(file).use { out ->
                bmp.compress(compressFmt, qualityPercent.coerceIn(45, 100), out)
            }
            bmp.recycle()
            file
        }
    }

    /** Stitches all pages vertically into one long scrolling image for WhatsApp/messaging sharing. */
    suspend fun exportLongScrollingImage(
        pages: List<DocumentPage>,
        baseName: String,
        documentId: String,
        signatures: Map<String, SavedSignature> = emptyMap(),
        watermarkText: String = ""
    ): File = withContext(Dispatchers.IO) {
        require(pages.isNotEmpty()) { "No pages to stitch" }
        val targetWidth = 1080
        val gap = 22
        val scaledBitmaps = mutableListOf<Bitmap>()
        var totalHeight = gap
        try {
            for (page in pages) {
                val bmp = loadEnhancedBitmap(page, maxSide = 1400, signatures = signatures, watermarkText = watermarkText) ?: continue
                val ratio = (targetWidth - 32).toFloat() / bmp.width.coerceAtLeast(1)
                val dw = (targetWidth - 32)
                val dh = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bmp, dw, dh, true)
                if (scaled !== bmp) bmp.recycle()
                scaledBitmaps.add(scaled)
                totalHeight += dh + gap
            }
            require(scaledBitmaps.isNotEmpty()) { "No readable pages" }
            // Cap total height to protect memory on huge documents
            val clampedH = totalHeight.coerceAtMost(14_000)
            val canvasBmp = Bitmap.createBitmap(targetWidth, clampedH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(canvasBmp)
            canvas.drawColor(Color.parseColor("#E9EEEB"))
            var y = gap.toFloat()
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            for (sb in scaledBitmaps) {
                if (y + sb.height > clampedH) break
                canvas.drawBitmap(sb, 16f, y, paint)
                y += sb.height + gap
            }
            val outDir = File(exportsDir, "${sanitizeFileName(documentId)}_long").apply { mkdirs() }
            val outFile = File(outDir, "${sanitizeFileName(baseName)}_long.jpg")
            FileOutputStream(outFile).use { out ->
                canvasBmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            canvasBmp.recycle()
            outFile
        } finally {
            scaledBitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    suspend fun exportBytesToCache(fileName: String, bytes: ByteArray): File = withContext(Dispatchers.IO) {
        val outDir = File(exportsDir, "docs").apply { mkdirs() }
        val file = File(outDir, fileName)
        file.writeBytes(bytes)
        file
    }

    suspend fun createEncryptedBackupToCacheFile(password: String, fileName: String): File = withContext(Dispatchers.IO) {
        val outDir = File(exportsDir, "backups").apply { mkdirs() }
        val file = File(outDir, fileName)
        file.outputStream().buffered().use { out ->
            createEncryptedBackupToStream(password, out)
        }
        file
    }

    /** Creates a streaming AES-256-GCM (`PSB2`) password-encrypted backup archive of the entire local library. */
    suspend fun createEncryptedBackupToStream(password: String, outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val tempZip = File(exportsDir, "backup_stage_${UUID.randomUUID()}.zip")
        try {
            ZipOutputStream(tempZip.outputStream().buffered()).use { zos ->
                fun addFileIfExists(entryName: String, file: File) {
                    if (!file.exists()) return
                    zos.putNextEntry(ZipEntry(entryName))
                    file.inputStream().buffered().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
                addFileIfExists("library.json", libraryFile)
                addFileIfExists("settings.json", settingsFile)
                addFileIfExists("signatures.json", signaturesFile)
                addFileIfExists(QrTextLogFormatter.LOG_FILE_NAME, qrScansFile)
                pagesDir.listFiles()?.forEach { pageFile ->
                    if (pageFile.isFile) {
                        addFileIfExists("pages/${pageFile.name}", pageFile)
                    }
                }
                signaturesDir.listFiles()?.forEach { sigFile ->
                    if (sigFile.isFile) {
                        addFileIfExists("signatures/${sigFile.name}", sigFile)
                    }
                }
                voiceMemosDir.listFiles()?.forEach { memoFile ->
                    if (memoFile.isFile) {
                        addFileIfExists("voice_memos/${memoFile.name}", memoFile)
                    }
                }
            }
            tempZip.inputStream().buffered().use { zipIn ->
                BackupCrypto.encryptStream(zipIn, password, outputStream.buffered())
            }
        } finally {
            tempZip.delete()
        }
    }

    /** Decrypts and restores a `PSB2` (streaming) or legacy `PSB1` encrypted backup with zip-slip safety. */
    suspend fun restoreEncryptedBackupFromStream(inputStream: InputStream, password: String): Int = withContext(Dispatchers.IO) {
        val tempZip = File(exportsDir, "restore_stage_${UUID.randomUUID()}.zip")
        val canonicalPagesRoot = pagesDir.canonicalPath
        val canonicalSigsRoot = signaturesDir.canonicalPath
        val canonicalMemosRoot = voiceMemosDir.canonicalPath
        var restoredEntries = 0
        try {
            tempZip.outputStream().buffered().use { zipOut ->
                BackupCrypto.decryptStream(inputStream.buffered(), password, zipOut)
            }
            ZipInputStream(tempZip.inputStream().buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    when {
                        name == "library.json" -> libraryFile.outputStream().use { zis.copyTo(it) }
                        name == "settings.json" -> settingsFile.outputStream().use { zis.copyTo(it) }
                        name == "signatures.json" -> signaturesFile.outputStream().use { zis.copyTo(it) }
                        name == QrTextLogFormatter.LOG_FILE_NAME -> qrScansFile.outputStream().use { zis.copyTo(it) }
                        name.startsWith("pages/") && !entry.isDirectory -> {
                            val fileName = name.removePrefix("pages/").substringAfterLast('/')
                            if (fileName.isNotBlank()) {
                                val target = File(pagesDir, fileName)
                                if (target.canonicalPath.startsWith(canonicalPagesRoot)) {
                                    target.outputStream().buffered().use { zis.copyTo(it) }
                                    restoredEntries++
                                }
                            }
                        }
                        name.startsWith("signatures/") && !entry.isDirectory -> {
                            val fileName = name.removePrefix("signatures/").substringAfterLast('/')
                            if (fileName.isNotBlank()) {
                                val target = File(signaturesDir, fileName)
                                if (target.canonicalPath.startsWith(canonicalSigsRoot)) {
                                    target.outputStream().buffered().use { zis.copyTo(it) }
                                }
                            }
                        }
                        name.startsWith("voice_memos/") && !entry.isDirectory -> {
                            val fileName = name.removePrefix("voice_memos/").substringAfterLast('/')
                            if (fileName.isNotBlank()) {
                                val target = File(voiceMemosDir, fileName)
                                if (target.canonicalPath.startsWith(canonicalMemosRoot)) {
                                    target.outputStream().buffered().use { zis.copyTo(it) }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } finally {
            tempZip.delete()
        }
        thumbCache.evictAll()
        signatureBitmapCache.evictAll()
        restoredEntries
    }

    /** Computes local storage usage broken down by active scans, original backups, signatures, temp caches, and Trash. */
    suspend fun analyzeStorage(documents: List<SavedDocument>): StorageBreakdown = withContext(Dispatchers.IO) {
        val originalNames = mutableSetOf<String>()
        val trashedFileNames = mutableSetOf<String>()
        var trashDocs = 0
        documents.forEach { doc ->
            if (doc.isTrashed) trashDocs++
            doc.pages.forEach { page ->
                page.originalFileName?.takeIf { it.isNotBlank() && it != page.fileName }?.let { orig ->
                    originalNames.add(orig)
                    if (doc.isTrashed) trashedFileNames.add(orig)
                }
                if (doc.isTrashed) trashedFileNames.add(page.fileName)
            }
        }

        var scanBytes = 0L
        var origBytes = 0L
        var origCount = 0
        var trashBytes = 0L
        pagesDir.listFiles()?.forEach { f ->
            if (!f.isFile) return@forEach
            val len = f.length()
            if (f.name in trashedFileNames) trashBytes += len
            if (f.name in originalNames) {
                origBytes += len
                origCount++
            } else {
                scanBytes += len
            }
        }

        val sigBytes = signaturesDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        val tempBytes = directorySize(tempPdfDir) + directorySize(cameraDir) + directorySize(exportsDir)

        StorageBreakdown(
            scanBytes = scanBytes,
            originalBackupBytes = origBytes,
            signatureBytes = sigBytes,
            tempBytes = tempBytes,
            trashBytes = trashBytes,
            originalBackupCount = origCount,
            trashDocCount = trashDocs
        )
    }

    /** Removes cached temp PDFs, camera captures, and staged exports. Returns bytes reclaimed. */
    suspend fun cleanupTempFiles(): Long = withContext(Dispatchers.IO) {
        val freed = directorySize(tempPdfDir) + directorySize(cameraDir) + directorySize(exportsDir)
        listOf(tempPdfDir, cameraDir, exportsDir).forEach { dir ->
            dir.listFiles()?.forEach { it.deleteRecursively() }
        }
        freed
    }

    /** Removes pre-crop original backup JPEGs while preserving active cropped pages. */
    suspend fun cleanupOriginalBackups(documents: List<SavedDocument>): Pair<List<SavedDocument>, Long> =
        withContext(Dispatchers.IO) {
            var freed = 0L
            val activeFileNames = documents.flatMap { it.pages }.map { it.fileName }.toSet()
            val updatedDocs = documents.map { doc ->
                val updatedPages = doc.pages.map { page ->
                    val orig = page.originalFileName
                    if (orig != null && orig != page.fileName && orig !in activeFileNames) {
                        val file = pageFile(orig)
                        if (file.exists()) {
                            freed += file.length()
                            file.delete()
                        }
                        page.copy(originalFileName = null)
                    } else {
                        page
                    }
                }
                doc.copy(pages = updatedPages)
            }
            updatedDocs to freed
        }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun printPdfFile(activityContext: Context, absolutePath: String, jobName: String) {
        val file = File(absolutePath)
        if (!file.exists()) return
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                runCatching {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination!!.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure { err ->
                    callback?.onWriteFailed(err.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    suspend fun copyFileToStream(absolutePath: String, outputStream: OutputStream) = withContext(Dispatchers.IO) {
        File(absolutePath).inputStream().use { input ->
            input.copyTo(outputStream)
        }
    }

    suspend fun exportProjectJson(pages: List<DocumentPage>, outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val portable = pages.mapNotNull { page ->
            val file = pageFile(page.fileName)
            if (!file.exists()) return@mapNotNull null
            val bytes = file.readBytes()
            val dataUri = ProjectJsonCodec.toJpegDataUri(bytes) {
                Base64.encodeToString(it, Base64.NO_WRAP)
            }
            PortablePageData(
                name = page.name,
                dataUri = dataUri,
                rot = page.rot,
                filter = page.filter,
                contrast = page.contrast,
                bright = page.bright,
                text = page.text
            )
        }
        val json = ProjectJsonCodec.encodeProject(portable)
        outputStream.write(json.toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    suspend fun importProjectJson(inputStream: InputStream, startId: Long): List<DocumentPage> = withContext(Dispatchers.IO) {
        val text = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val portablePages = ProjectJsonCodec.decodeProject(text)
        var nextId = startId
        portablePages.mapNotNull { entry ->
            val parsed = ProjectJsonCodec.parseDataUri(entry.dataUri) { encoded ->
                Base64.decode(encoded, Base64.DEFAULT)
            } ?: return@mapNotNull null
            val bitmap = decodeNormalizedBitmap(parsed.bytes, maxSide = 2400) ?: return@mapNotNull null
            val fileName = saveBitmapToNewPage(bitmap)
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()
            DocumentPage(
                id = nextId++,
                name = entry.name,
                fileName = fileName,
                rot = entry.rot,
                filter = entry.filter,
                contrast = entry.contrast,
                bright = entry.bright,
                text = entry.text,
                widthPx = w,
                heightPx = h
            )
        }
    }

    private fun saveBitmapToNewPage(bitmap: Bitmap): String {
        val fileName = "${UUID.randomUUID()}.jpg"
        FileOutputStream(pageFile(fileName)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        return fileName
    }

    private fun evictCacheFor(fileName: String) {
        val snapshot = thumbCache.snapshot().keys.filter { it.startsWith("$fileName@") }
        snapshot.forEach { thumbCache.remove(it) }
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun decodeNormalizedBitmap(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
        }
        var bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null

        val exifRot = runCatching {
            ExifInterface(bytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (exifRot) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }
        if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            bitmap = rotated
        }

        val longest = max(bitmap.width, bitmap.height)
        if (longest > maxSide) {
            val scale = maxSide.toFloat() / longest
            val resized = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
            if (resized !== bitmap) bitmap.recycle()
            bitmap = resized
        }
        return bitmap
    }

    private fun decodeDownsampled(file: File, maxSide: Int, preferRgb565: Boolean = false): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            if (preferRgb565) {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun rotateBitmapIfNeeded(src: Bitmap, degrees: Int): Bitmap {
        val norm = ProjectJsonCodec.normalizeRotation(degrees)
        if (norm == 0) return src
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (rotated !== src) src.recycle()
        return rotated
    }

    private fun processPagePixelsAndMatrix(src: Bitmap, page: DocumentPage): Bitmap {
        var current = src
        var owned = false

        if (ImageFilterMath.requiresPixelProcessing(page.filter) || page.autoWhiteBalance || page.antiGlare || page.sharpness > 0) {
            val w = current.width
            val h = current.height
            var pixels = IntArray(w * h)
            current.getPixels(pixels, 0, w, 0, 0, w, h)
            if (page.autoWhiteBalance) {
                pixels = com.papersnap.studio.core.AutoWhiteBalanceProcessor.applyWhiteBalancePixels(pixels, w, h)
            }
            if (page.antiGlare) {
                pixels = ImageFilterMath.applyGlareReductionPixels(pixels, w, h)
            }
            pixels = when (page.filter) {
                EnhancementFilter.WHITEPAPER -> ImageFilterMath.applyWhitepaperPixels(pixels, w, h, page.contrast, page.bright, whiteboardBoost = false)
                EnhancementFilter.WHITEBOARD -> ImageFilterMath.applyWhitepaperPixels(pixels, w, h, page.contrast, page.bright, whiteboardBoost = true)
                EnhancementFilter.BW -> ImageFilterMath.applyThresholdBwPixels(pixels, w, h, page.bwThreshold, page.contrast, page.bright)
                else -> pixels
            }
            if (page.sharpness > 0) {
                pixels = ImageFilterMath.applySharpnessPixels(pixels, w, h, page.sharpness)
            }
            val next = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
            if (owned && current !== src) current.recycle()
            current = next
            owned = true
            // For non-pixel filters (e.g. ORIGINAL/GRAY/COLOR) that only had antiGlare/sharpness, still apply matrix
            if (!ImageFilterMath.requiresPixelProcessing(page.filter)) {
                val filtered = applyColorMatrix(current, page.filter, page.contrast, page.bright, page.saturation)
                if (filtered !== current) {
                    if (owned) current.recycle()
                    current = filtered
                    owned = true
                }
            }
            return current
        }

        return applyColorMatrix(src, page.filter, page.contrast, page.bright, page.saturation)
    }

    suspend fun appendQrScanToTextFile(
        typeLabel: String,
        value: String,
        displayValue: String
    ): String = withContext(Dispatchers.IO) {
        val entry = QrTextLogFormatter.formatEntry(
            typeLabel = typeLabel,
            value = value,
            displayValue = displayValue
        )
        qrScansFile.appendText(entry, Charsets.UTF_8)
        qrScansFile.readText(Charsets.UTF_8)
    }

    suspend fun appendQrScanIfNew(
        typeLabel: String,
        value: String,
        displayValue: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val existing = if (qrScansFile.exists()) qrScansFile.readText(Charsets.UTF_8) else ""
        if (QrTextLogFormatter.containsValue(existing, value)) {
            return@withContext false to existing
        }
        val entry = QrTextLogFormatter.formatEntry(
            typeLabel = typeLabel,
            value = value,
            displayValue = displayValue
        )
        qrScansFile.appendText(entry, Charsets.UTF_8)
        true to qrScansFile.readText(Charsets.UTF_8)
    }

    suspend fun readQrScansTextFile(): String = withContext(Dispatchers.IO) {
        if (qrScansFile.exists()) qrScansFile.readText(Charsets.UTF_8) else ""
    }

    suspend fun clearQrScansTextFile() = withContext(Dispatchers.IO) {
        if (qrScansFile.exists()) qrScansFile.delete()
    }

    suspend fun exportQrScansTextToCache(): File = withContext(Dispatchers.IO) {
        val content = if (qrScansFile.exists()) qrScansFile.readText(Charsets.UTF_8) else ""
        exportBytesToCache(QrTextLogFormatter.LOG_FILE_NAME, content.toByteArray(Charsets.UTF_8))
    }

    suspend fun composePassportSheet(
        page: DocumentPage,
        preset: PassportPhotoPreset,
        sheetSize: PassportSheetSize,
        bgTint: PassportBgTint,
        maxCopies: Int,
        signatures: Map<String, SavedSignature> = emptyMap(),
        fileNameBase: String = "passport-sheet"
    ): ExportResult = withContext(Dispatchers.IO) {
        val plan = PassportPhotoLayoutEngine.computeSheet(
            preset = preset,
            sheet = sheetSize,
            dpi = 300,
            maxCopies = maxCopies
        )
        val raw = loadEnhancedBitmap(page, maxSide = 1200, signatures = signatures)
            ?: throw IllegalStateException("Could not load source photo")
        val photoBmp = if (bgTint.argb != null) {
            val w = raw.width
            val h = raw.height
            val pixels = IntArray(w * h)
            raw.getPixels(pixels, 0, w, 0, 0, w, h)
            val tinted = PassportPhotoLayoutEngine.applyEdgeBackdropTint(pixels, w, h, bgTint.argb)
            val out = Bitmap.createBitmap(tinted, w, h, Bitmap.Config.ARGB_8888)
            raw.recycle()
            out
        } else {
            raw
        }

        val sheetBmp = Bitmap.createBitmap(plan.sheetWidthPx, plan.sheetHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheetBmp)
        canvas.drawColor(Color.WHITE)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5D0")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (cell in plan.cells) {
            // Center-crop photo to match exact passport aspect ratio without stretching
            val srcAspect = photoBmp.width.toFloat() / photoBmp.height.coerceAtLeast(1).toFloat()
            val dstAspect = cell.width.toFloat() / cell.height.coerceAtLeast(1).toFloat()
            val srcRect = if (srcAspect > dstAspect) {
                val cw = (photoBmp.height * dstAspect).roundToInt().coerceIn(1, photoBmp.width)
                val sx = (photoBmp.width - cw) / 2
                android.graphics.Rect(sx, 0, sx + cw, photoBmp.height)
            } else {
                val ch = (photoBmp.width / dstAspect).roundToInt().coerceIn(1, photoBmp.height)
                val sy = (photoBmp.height - ch) / 2
                android.graphics.Rect(0, sy, photoBmp.width, sy + ch)
            }
            val dstRect = RectF(cell.left.toFloat(), cell.top.toFloat(), (cell.left + cell.width).toFloat(), (cell.top + cell.height).toFloat())
            canvas.drawBitmap(photoBmp, srcRect, dstRect, drawPaint)
            canvas.drawRect(dstRect, borderPaint)
        }
        photoBmp.recycle()

        val jpegBytes = ByteArrayOutputStream().use { bos ->
            sheetBmp.compress(Bitmap.CompressFormat.JPEG, 94, bos)
            bos.toByteArray()
        }
        val sw = sheetBmp.width
        val sh = sheetBmp.height
        sheetBmp.recycle()

        val cleanName = "${sanitizeFileName(fileNameBase)}.pdf"
        val pdfBytes = PdfGenerator.generate(
            items = listOf(PdfPageImage(jpegBytes, sw, sh, "", "Passport Sheet")),
            settings = PdfExportSettings(
                fileName = sanitizeFileName(fileNameBase),
                paperSize = if (sheetSize == PassportSheetSize.A4) com.papersnap.studio.core.PaperSize.A4 else com.papersnap.studio.core.PaperSize.FIT_IMAGE,
                margin = com.papersnap.studio.core.PageMargin.NONE,
                addPageNumbers = false,
                addBookmarks = false
            )
        )
        val outDir = File(exportsDir, "passport").apply { mkdirs() }
        val outFile = File(outDir, cleanName)
        outFile.writeBytes(pdfBytes)
        ExportResult(
            fileName = cleanName,
            absolutePath = outFile.absolutePath,
            pageCount = 1,
            sizeBytes = outFile.length()
        )
    }

    suspend fun composeProofCollage(
        pages: List<DocumentPage>,
        layout: CollageLayout,
        pageId: Long,
        name: String,
        showLabels: Boolean = true,
        signatures: Map<String, SavedSignature> = emptyMap()
    ): DocumentPage = withContext(Dispatchers.IO) {
        val sheetW = 1654
        val sheetH = 2339
        val out = Bitmap.createBitmap(sheetW, sheetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val slots = ProofCollageEngine.computeSlots(pages.size, layout, sheetW, sheetH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B6C5BF")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475852")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        slots.forEachIndexed { idx, slot ->
            val page = pages.getOrNull(idx) ?: return@forEachIndexed
            val bmp = loadEnhancedBitmap(page, maxSide = 1400, signatures = signatures) ?: return@forEachIndexed
            val labelReserve = if (showLabels) 34f else 0f
            val availH = (slot.height - labelReserve).coerceAtLeast(10f)
            val scale = minOf(slot.width.toFloat() / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
            val dw = bmp.width * scale
            val dh = bmp.height * scale
            val dx = slot.left + (slot.width - dw) / 2f
            val dy = slot.top + (availH - dh) / 2f
            val dst = RectF(dx, dy, dx + dw, dy + dh)
            canvas.drawBitmap(bmp, null, dst, paint)
            canvas.drawRect(dst, borderPaint)
            if (showLabels) {
                canvas.drawText(page.name.take(36), slot.left + slot.width / 2f, slot.top + slot.height - 6f, labelPaint)
            }
            bmp.recycle()
        }
        val fileName = saveBitmapToNewPage(out)
        val hash = computeBitmapHash(out)
        out.recycle()
        DocumentPage(
            id = pageId,
            name = name,
            fileName = fileName,
            widthPx = sheetW,
            heightPx = sheetH,
            pageHash = hash
        )
    }

    suspend fun compressExistingPdf(
        sourcePdf: File,
        targetMaxSizeKb: Int,
        outputBaseName: String,
        password: String? = null
    ): ExportResult = withContext(Dispatchers.IO) {
        val workingPdf = if (!password.isNullOrEmpty() || isPdfPasswordProtected(sourcePdf)) {
            unlockPdfToTempFile(sourcePdf, password.orEmpty())
        } else {
            sourcePdf
        }
        val stageDir = File(exportsDir, "compress_${UUID.randomUUID()}").apply { mkdirs() }
        val cleanName = "${sanitizeFileName(outputBaseName)}_compressed.pdf"
        val outDir = File(exportsDir, "compressed").apply { mkdirs() }
        val outFile = File(outDir, cleanName)
        val targetBytes = targetMaxSizeKb.coerceAtLeast(50).toLong() * 1024L
        val attempts = listOf(1800 to 78, 1500 to 62, 1250 to 50, 1000 to 38, 820 to 28, 660 to 22)
        var pageCount = 0
        try {
            ParcelFileDescriptor.open(workingPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { pdf ->
                    pageCount = pdf.pageCount
                    for ((maxSide, quality) in attempts) {
                        val fileItems = ArrayList<PdfFilePageImage>(pageCount)
                        try {
                            for (i in 0 until pageCount) {
                                val page = pdf.openPage(i)
                                try {
                                    val longest = max(page.width, page.height).coerceAtLeast(1)
                                    val scale = (maxSide.toFloat() / longest).coerceIn(0.4f, 2.5f)
                                    val w = (page.width * scale).roundToInt().coerceAtLeast(1)
                                    val h = (page.height * scale).roundToInt().coerceAtLeast(1)
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val tmp = File(stageDir, "cp_$i.jpg")
                                    tmp.outputStream().buffered().use { out ->
                                        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                                    }
                                    bmp.recycle()
                                    fileItems.add(PdfFilePageImage(tmp, w, h, "", "Page ${i + 1}"))
                                } finally {
                                    page.close()
                                }
                            }
                            val written = outFile.outputStream().buffered().use { out ->
                                PdfGenerator.generateToStream(
                                    items = fileItems,
                                    settings = PdfExportSettings(
                                        fileName = sanitizeFileName(outputBaseName),
                                        paperSize = com.papersnap.studio.core.PaperSize.FIT_IMAGE,
                                        margin = com.papersnap.studio.core.PageMargin.NONE,
                                        addPageNumbers = false,
                                        addBookmarks = pageCount >= 2
                                    ),
                                    outputStream = out
                                )
                            }
                            if (written <= targetBytes) break
                        } finally {
                            fileItems.forEach { it.jpegFile.delete() }
                        }
                    }
                }
            }
        } finally {
            stageDir.deleteRecursively()
            if (workingPdf !== sourcePdf) deleteTempPdf(workingPdf)
        }
        ExportResult(
            fileName = cleanName,
            absolutePath = outFile.absolutePath,
            pageCount = pageCount,
            sizeBytes = outFile.length()
        )
    }

    suspend fun extractTextFromPdfPages(pdfFile: File, password: String? = null): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensurePdfBoxInit()
            val doc = if (!password.isNullOrEmpty()) PDDocument.load(pdfFile, password) else PDDocument.load(pdfFile)
            doc.use { pd ->
                val stripper = PDFTextStripper()
                (1..pd.numberOfPages).map { p ->
                    stripper.startPage = p
                    stripper.endPage = p
                    stripper.getText(pd).trim()
                }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun applyFingerRemovalToPage(page: DocumentPage): CropApplyResult? = withContext(Dispatchers.IO) {
        val raw = loadRotatedBitmap(page, maxSide = 2200) ?: return@withContext null
        val backupName = ensureOriginalBackup(page)
        val w = raw.width
        val h = raw.height
        val pixels = IntArray(w * h)
        raw.getPixels(pixels, 0, w, 0, 0, w, h)
        val (cleaned, replaced) = PageCleanupProcessor.removeBorderFingers(pixels, w, h)
        raw.recycle()
        if (replaced == 0) return@withContext CropApplyResult(backupName, w, h)
        val outBmp = Bitmap.createBitmap(cleaned, w, h, Bitmap.Config.ARGB_8888)
        FileOutputStream(pageFile(page.fileName)).use { outBmp.compress(Bitmap.CompressFormat.JPEG, 94, it) }
        outBmp.recycle()
        evictCacheFor(page.fileName)
        CropApplyResult(backupName, w, h)
    }

    suspend fun applyBookDewarpToPage(page: DocumentPage): CropApplyResult? = withContext(Dispatchers.IO) {
        val raw = loadRotatedBitmap(page, maxSide = 2200) ?: return@withContext null
        val backupName = ensureOriginalBackup(page)
        val w = raw.width
        val h = raw.height
        val pixels = IntArray(w * h)
        raw.getPixels(pixels, 0, w, 0, 0, w, h)
        val dewarped = PageCleanupProcessor.dewarpBookCurvature(pixels, w, h)
        raw.recycle()
        val outBmp = Bitmap.createBitmap(dewarped, w, h, Bitmap.Config.ARGB_8888)
        FileOutputStream(pageFile(page.fileName)).use { outBmp.compress(Bitmap.CompressFormat.JPEG, 94, it) }
        outBmp.recycle()
        evictCacheFor(page.fileName)
        CropApplyResult(backupName, w, h)
    }

    private fun ensureOriginalBackup(page: DocumentPage): String {
        return page.originalFileName?.takeIf { pageFile(it).exists() } ?: run {
            val newBackup = "orig_${UUID.randomUUID()}.jpg"
            pageFile(page.fileName).copyTo(pageFile(newBackup), overwrite = true)
            newBackup
        }
    }

    suspend fun exportDocumentTextFile(docTitle: String, pages: List<DocumentPage>, asMarkdown: Boolean): File =
        withContext(Dispatchers.IO) {
            val content = if (asMarkdown) {
                DocumentTextExporter.toMarkdown(docTitle, pages)
            } else {
                DocumentTextExporter.toPlainText(docTitle, pages)
            }
            val ext = if (asMarkdown) "md" else "txt"
            exportBytesToCache("${sanitizeFileName(docTitle)}.$ext", content.toByteArray(Charsets.UTF_8))
        }

    suspend fun exportPlainTextCacheFile(fileName: String, content: String): File =
        exportBytesToCache(fileName, content.toByteArray(Charsets.UTF_8))

    suspend fun exportBinaryCacheFile(fileName: String, bytes: ByteArray): File =
        exportBytesToCache(fileName, bytes)

    suspend fun exportBitmapPngToCache(fileName: String, bitmap: Bitmap): File = withContext(Dispatchers.IO) {
        val outDir = File(exportsDir, "qr").apply { mkdirs() }
        val file = File(outDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file
    }

    suspend fun saveGeneratedQrAsStamp(bitmap: Bitmap): String? = saveUploadedSignatureImage(bitmap)

    suspend fun deleteVoiceMemoFile(fileName: String?) = withContext(Dispatchers.IO) {
        if (!fileName.isNullOrBlank()) {
            runCatching { voiceMemoFile(fileName).delete() }
        }
    }

    /**
     * Non-destructively shaves percentage-based margins off each given page.
     * Backs up originals so users can always revert via Revert to Original.
     */
    suspend fun trimMarginsOnPages(
        pages: List<DocumentPage>,
        topPct: Int,
        bottomPct: Int,
        leftPct: Int,
        rightPct: Int
    ): List<Pair<Long, CropApplyResult>> = withContext(Dispatchers.IO) {
        val tF = topPct.coerceIn(0, 30) / 100f
        val bF = bottomPct.coerceIn(0, 30) / 100f
        val lF = leftPct.coerceIn(0, 30) / 100f
        val rF = rightPct.coerceIn(0, 30) / 100f
        val results = mutableListOf<Pair<Long, CropApplyResult>>()
        for (page in pages) {
            val raw = loadRotatedBitmap(page, maxSide = 2200) ?: continue
            val backupName = ensureOriginalBackup(page)
            val l = (raw.width * lF).toInt().coerceIn(0, raw.width - 10)
            val t = (raw.height * tF).toInt().coerceIn(0, raw.height - 10)
            val cw = (raw.width - l - (raw.width * rF).toInt()).coerceAtLeast(10).coerceAtMost(raw.width - l)
            val ch = (raw.height - t - (raw.height * bF).toInt()).coerceAtLeast(10).coerceAtMost(raw.height - t)
            val cropped = if (l == 0 && t == 0 && cw == raw.width && ch == raw.height) {
                raw
            } else {
                Bitmap.createBitmap(raw, l, t, cw, ch).also {
                    if (it !== raw) raw.recycle()
                }
            }
            FileOutputStream(pageFile(page.fileName)).use {
                cropped.compress(Bitmap.CompressFormat.JPEG, 94, it)
            }
            val rw = cropped.width
            val rh = cropped.height
            cropped.recycle()
            evictCacheFor(page.fileName)
            results += page.id to CropApplyResult(backupName, rw, rh)
        }
        results
    }

    /**
     * Exports a saved signature (photo-cleaned bitmap or Bezier-smoothed strokes)
     * as a transparent ARGB_8888 PNG suitable for Word/PDF/design apps.
     */
    suspend fun exportSignatureAsTransparentPng(
        sig: SavedSignature,
        sizePx: Int = 900
    ): File = withContext(Dispatchers.IO) {
        val outDir = File(exportsDir, "signatures").apply { mkdirs() }
        val file = File(outDir, "${sanitizeFileName(sig.name)}_signature.png")
        val uploaded = sig.imageFileName?.let { loadSignatureBitmapSync(it) }
        val outBmp = if (uploaded != null && !uploaded.isRecycled) {
            uploaded.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            val w = sizePx.coerceIn(300, 2000)
            val h = (w * 0.42f).toInt().coerceAtLeast(160)
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                val canvas = Canvas(bmp)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = sig.colorArgb.toInt()
                    strokeWidth = (h * 0.048f).coerceIn(3f, 18f)
                }
                val path = android.graphics.Path()
                val padX = w * 0.05f
                val padY = h * 0.08f
                val drawW = w - padX * 2f
                val drawH = h - padY * 2f
                for (rawStroke in sig.strokes) {
                    val stroke = com.papersnap.studio.core.SignatureSmoothing.smoothStroke(rawStroke)
                    if (stroke.size < 2) continue
                    path.reset()
                    path.moveTo(padX + stroke[0].x * drawW, padY + stroke[0].y * drawH)
                    for (i in 1 until stroke.size) {
                        path.lineTo(padX + stroke[i].x * drawW, padY + stroke[i].y * drawH)
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }
        FileOutputStream(file).use { out ->
            outBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        outBmp.recycle()
        file
    }

    /**
     * Detects tabular columns from document OCR text and writes an RFC 4180 CSV file.
     */
    suspend fun exportStructuredTableCsv(
        docTitle: String,
        pages: List<DocumentPage>
    ): File = withContext(Dispatchers.IO) {
        val combined = pages.mapNotNull { it.text.takeIf(String::isNotBlank) }.joinToString("\n")
        val table = com.papersnap.studio.core.TableGridDetector.detect(combined)
        val csv = com.papersnap.studio.core.TableGridDetector.toCsv(table)
        exportBytesToCache("${sanitizeFileName(docTitle)}_table.csv", csv.toByteArray(Charsets.UTF_8))
    }

    private fun computeBitmapHash(bitmap: Bitmap): String {
        val sampleW = 32
        val sampleH = 32
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleW, sampleH, true)
        val pixels = IntArray(sampleW * sampleH)
        scaled.getPixels(pixels, 0, sampleW, 0, 0, sampleW, sampleH)
        if (scaled !== bitmap) scaled.recycle()
        return GeometryProcessor.computeAverageHash(pixels, sampleW, sampleH)
    }

    private fun applyColorMatrix(
        src: Bitmap,
        filter: EnhancementFilter,
        contrast: Int,
        bright: Int,
        saturation: Int = 100
    ): Bitmap {
        if (filter == EnhancementFilter.ORIGINAL && contrast == 100 && bright == 100 && saturation == 100) {
            return src
        }
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                ColorMatrix(ImageFilterMath.buildColorMatrix(filter, contrast, bright, saturation))
            )
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun computeInSampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        val longest = max(width, height)
        while (longest / sample > maxSide * 2) {
            sample *= 2
        }
        return sample
    }

    private val ocrBoxesFile get() = File(pagesDir.parentFile ?: pagesDir, "ocr_boxes.json")
    private val snapshotsDir get() = File(pagesDir.parentFile ?: pagesDir, "snapshots").apply { mkdirs() }
    private val snapshotsIndexFile get() = File(pagesDir.parentFile ?: pagesDir, "page_snapshots.json")

    suspend fun loadPersistedOcrBoxes(): Map<Long, List<OcrLineBox>> = withContext(Dispatchers.IO) {
        if (!ocrBoxesFile.exists()) return@withContext emptyMap()
        val decoded = runCatching {
            com.papersnap.studio.core.OcrBoxCodec.decode(ocrBoxesFile.readText(Charsets.UTF_8))
        }.getOrDefault(emptyMap())
        decoded.mapValues { (_, list) ->
            list.map { b -> OcrLineBox(b.text, b.left, b.top, b.right, b.bottom) }
        }
    }

    suspend fun savePersistedOcrBoxes(byPage: Map<Long, List<OcrLineBox>>) = withContext(Dispatchers.IO) {
        runCatching {
            val encodedMap = byPage.mapValues { (_, list) ->
                list.map { b ->
                    com.papersnap.studio.core.PersistedOcrBox(b.left, b.top, b.right, b.bottom, b.text)
                }
            }
            ocrBoxesFile.writeText(com.papersnap.studio.core.OcrBoxCodec.encode(encodedMap), Charsets.UTF_8)
        }
    }

    suspend fun loadPageSnapshots(): List<com.papersnap.studio.core.PageSnapshotInfo> = withContext(Dispatchers.IO) {
        if (!snapshotsIndexFile.exists()) return@withContext emptyList()
        runCatching {
            com.papersnap.studio.core.PageSnapshotCodec.decode(snapshotsIndexFile.readText(Charsets.UTF_8))
                .filter { File(snapshotsDir, it.fileName).exists() }
        }.getOrDefault(emptyList())
    }

    suspend fun recordPageSnapshot(
        page: DocumentPage,
        label: String
    ): List<com.papersnap.studio.core.PageSnapshotInfo> = withContext(Dispatchers.IO) {
        val src = File(pagesDir, page.fileName)
        if (!src.exists()) return@withContext loadPageSnapshots()
        val existing = loadPageSnapshots().toMutableList()
        val snapId = UUID.randomUUID().toString()
        val snapFileName = "snap_${page.id}_${System.currentTimeMillis()}_${snapId.take(6)}.jpg"
        runCatching {
            src.copyTo(File(snapshotsDir, snapFileName), overwrite = true)
            existing.add(
                0,
                com.papersnap.studio.core.PageSnapshotInfo(
                    id = snapId,
                    pageId = page.id,
                    fileName = snapFileName,
                    label = label,
                    savedAtMillis = System.currentTimeMillis()
                )
            )
            // Keep at most MAX_SNAPSHOTS_PER_PAGE per page id
            val forPage = existing.filter { it.pageId == page.id }
            if (forPage.size > com.papersnap.studio.core.PageSnapshotCodec.MAX_SNAPSHOTS_PER_PAGE) {
                val overflow = forPage.drop(com.papersnap.studio.core.PageSnapshotCodec.MAX_SNAPSHOTS_PER_PAGE)
                overflow.forEach { old ->
                    runCatching { File(snapshotsDir, old.fileName).delete() }
                    existing.removeAll { it.id == old.id }
                }
            }
            snapshotsIndexFile.writeText(com.papersnap.studio.core.PageSnapshotCodec.encode(existing), Charsets.UTF_8)
        }
        existing
    }

    suspend fun restorePageSnapshot(
        page: DocumentPage,
        snapshot: com.papersnap.studio.core.PageSnapshotInfo
    ): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        val snapFile = File(snapshotsDir, snapshot.fileName)
        val dst = File(pagesDir, page.fileName)
        if (!snapFile.exists()) return@withContext null
        runCatching {
            snapFile.copyTo(dst, overwrite = true)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(dst.absolutePath, opts)
            evictCacheFor(page.fileName)
            opts.outWidth.coerceAtLeast(1) to opts.outHeight.coerceAtLeast(1)
        }.getOrNull()
    }

    /** Estimates fine tilt and deskews the underlying page image if |angle| >= 0.7°. */
    suspend fun deskewPageFile(page: DocumentPage): Triple<Float, Int, Int>? = withContext(Dispatchers.IO) {
        val src = loadRotatedBitmap(page, maxSide = 2200) ?: return@withContext null
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val angleDeg = com.papersnap.studio.core.DeskewEstimator.estimateCorrectionAngleDeg(pixels, w, h)
        if (angleDeg == 0f) {
            src.recycle()
            return@withContext Triple(0f, w, h)
        }
        // Save automatic snapshot before overwriting page file
        recordPageSnapshot(page, "Before deskew")
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val matrix = Matrix().apply {
            postTranslate(-w / 2f, -h / 2f)
            postRotate(angleDeg)
            postTranslate(w / 2f, h / 2f)
        }
        canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        src.recycle()
        val dst = File(pagesDir, page.fileName)
        FileOutputStream(dst).use { out.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        out.recycle()
        evictCacheFor(page.fileName)
        Triple(angleDeg, w, h)
    }

    suspend fun exportZipBundle(
        docTitle: String,
        docId: String,
        pages: List<DocumentPage>,
        settings: PdfExportSettings,
        signatures: Map<String, SavedSignature>
    ): File = withContext(Dispatchers.IO) {
        val safeTitle = sanitizeFileName(docTitle.ifBlank { settings.fileName })
        val pdfExport = exportPdf(pages, settings, docId, signatures)
        val fileEntries = mutableListOf(
            com.papersnap.studio.core.BundleZipExporter.FileEntry("${safeTitle}.pdf", File(pdfExport.absolutePath))
        )
        val memoryEntries = mutableListOf<com.papersnap.studio.core.BundleZipExporter.MemoryEntry>()

        val combinedText = pages.mapIndexedNotNull { idx, p ->
            p.text.trim().takeIf { it.isNotEmpty() }?.let { "--- Page ${idx + 1}: ${p.name} ---\n$it" }
        }.joinToString("\n\n")
        if (combinedText.isNotBlank()) {
            memoryEntries.add(
                com.papersnap.studio.core.BundleZipExporter.MemoryEntry(
                    "${safeTitle}_ocr.txt",
                    combinedText.toByteArray(Charsets.UTF_8)
                )
            )
        }

        val tmpImages = mutableListOf<File>()
        try {
            pages.forEachIndexed { idx, p ->
                val bmp = loadEnhancedBitmap(p, maxSide = 1600, signatures = signatures) ?: return@forEachIndexed
                val imgFile = File(exportsDir, "zip_tmp_${idx}_${UUID.randomUUID()}.jpg")
                FileOutputStream(imgFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 86, it) }
                bmp.recycle()
                tmpImages.add(imgFile)
                fileEntries.add(
                    com.papersnap.studio.core.BundleZipExporter.FileEntry(
                        "images/page_${(idx + 1).toString().padStart(2, '0')}.jpg",
                        imgFile
                    )
                )
            }
            val zipBytes = com.papersnap.studio.core.BundleZipExporter.buildZip(fileEntries, memoryEntries)
            exportBytesToCache("${safeTitle}_bundle.zip", zipBytes)
        } finally {
            tmpImages.forEach { runCatching { it.delete() } }
        }
    }
}
