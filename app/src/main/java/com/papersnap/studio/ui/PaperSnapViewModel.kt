package com.papersnap.studio.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.speech.tts.TextToSpeech
import com.papersnap.studio.core.AnnotationType
import com.papersnap.studio.core.AppSettings
import com.papersnap.studio.core.BackupFileNaming
import com.papersnap.studio.core.BusinessCardParser
import com.papersnap.studio.core.CollageLayout
import com.papersnap.studio.core.DocumentFolder
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.core.DocumentNamingHelper
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.DocumentSortOrder
import com.papersnap.studio.core.DuplicatePageDetector
import com.papersnap.studio.core.EnhancementFilter
import com.papersnap.studio.core.ExpenseAnalytics
import com.papersnap.studio.core.ExpenseSummary
import com.papersnap.studio.core.ExpiryReminderHelper
import com.papersnap.studio.core.ExportFormat
import com.papersnap.studio.core.ExportImageFormat
import com.papersnap.studio.core.ExportPreset
import com.papersnap.studio.core.ExportResult
import com.papersnap.studio.core.ExtractedReceipt
import com.papersnap.studio.core.GeometryProcessor
import com.papersnap.studio.core.IdCardLayoutEngine
import com.papersnap.studio.core.IdCardSheetConfig
import com.papersnap.studio.core.IdCardSideMode
import com.papersnap.studio.core.IcsCalendarExporter
import com.papersnap.studio.core.LibraryFilter
import com.papersnap.studio.core.OcrLanguage
import com.papersnap.studio.core.OcrTextCleaner
import com.papersnap.studio.core.OcrTextHelper
import com.papersnap.studio.core.OcrTitleSuggester
import com.papersnap.studio.core.OoxmlExporter
import com.papersnap.studio.core.PageAnnotation
import com.papersnap.studio.core.PageMargin
import com.papersnap.studio.core.PageOrientation
import com.papersnap.studio.core.PagesPerSheet
import com.papersnap.studio.core.PaperSize
import com.papersnap.studio.core.ParsedBusinessCard
import com.papersnap.studio.core.PassportBgTint
import com.papersnap.studio.core.PassportPhotoPreset
import com.papersnap.studio.core.PassportSheetSize
import com.papersnap.studio.core.PdfExportSettings
import com.papersnap.studio.core.PointD
import com.papersnap.studio.core.PrivacyDetector
import com.papersnap.studio.core.QuadDetectionResult
import com.papersnap.studio.core.QrTextLogFormatter
import com.papersnap.studio.core.ReceiptExtractor
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.core.ScanProfile
import com.papersnap.studio.core.SecurityLock
import com.papersnap.studio.core.SignatureKind
import com.papersnap.studio.core.SmartClassifier
import com.papersnap.studio.core.StorageBreakdown
import com.papersnap.studio.core.WatermarkPosition
import com.papersnap.studio.core.sanitizeFileName
import com.papersnap.studio.data.AutoBackupKeystore
import com.papersnap.studio.data.OcrEngine
import com.papersnap.studio.data.OcrLineBox
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.data.SafFolderWriter
import com.papersnap.studio.data.UpdateChecker
import com.papersnap.studio.data.VoiceMemoRecorder
import com.papersnap.studio.reminders.ReminderScheduler
import com.papersnap.studio.ui.components.CameraScanMode
import com.papersnap.studio.ui.components.ExportSheetMode
import com.papersnap.studio.widget.ExpenseWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID

enum class StudioTab {
    DOCS,
    PAGES,
    EDIT,
    EXPORT
}

data class CropDialogState(
    val page: DocumentPage,
    val bitmap: Bitmap,
    val quad: List<PointD>,
    val applying: Boolean = false,
    val queueIndex: Int = 0,
    val queueTotal: Int = 1,
    val pendingRotation: Int = 0
)

data class IdCardStudioState(
    val frontPage: DocumentPage,
    val backPage: DocumentPage?,
    val config: IdCardSheetConfig = IdCardSheetConfig(),
    val saving: Boolean = false
)

data class MarkupDialogState(
    val page: DocumentPage,
    val bitmap: Bitmap
)

enum class PdfPasswordTarget {
    OPEN_EXTRACTOR,
    IMPORT_DOC
}

data class PdfPasswordPromptState(
    val pdfFile: File,
    val displayTitle: String,
    val targetAction: PdfPasswordTarget,
    val errorMessage: String? = null
)

data class PdfExtractorState(
    val pdfFile: File,
    val displayTitle: String,
    val pageCount: Int,
    val wasUnlocked: Boolean = false
)

data class SharePdfRequest(
    val absolutePath: String,
    val fileName: String
)

data class ShareImagesRequest(
    val files: List<File>,
    val mimeType: String
)

data class SaveFileRequest(
    val file: File,
    val suggestedName: String,
    val mimeType: String
)

data class SaveMultipleFilesRequest(
    val files: List<File>,
    val mimeType: String
)

data class PrintPdfRequest(
    val absolutePath: String,
    val jobName: String
)

data class PdfCompressorState(
    val sourceFile: File,
    val displayName: String,
    val sourceSizeBytes: Long,
    val needsPassword: Boolean = false,
    val resultFile: File? = null,
    val resultFileName: String? = null,
    val resultSizeBytes: Long? = null,
    val compressing: Boolean = false
)

data class PaperSnapUiState(
    val documents: List<SavedDocument> = emptyList(),
    val folders: List<DocumentFolder> = DocumentLibraryCodec.defaultFolders(),
    val savedSignatures: List<SavedSignature> = emptyList(),
    val signatureBitmaps: Map<String, Bitmap> = emptyMap(),
    val pendingUploadedSignatureBitmap: Bitmap? = null,
    val pendingUploadSignatureKind: SignatureKind = SignatureKind.SIGNATURE,
    val libraryFilter: LibraryFilter = LibraryFilter.All,
    val activeDocumentId: String? = null,
    val searchQuery: String = "",
    val sortOrder: DocumentSortOrder = DocumentSortOrder.RECENT,
    val isGridView: Boolean = false,
    val appSettings: AppSettings = AppSettings(),
    val isAppUnlocked: Boolean = true,
    val isVaultUnlocked: Boolean = false,
    val showVaultAuthDialog: Boolean = false,
    val pages: List<DocumentPage> = emptyList(),
    val selectedPageId: Long? = null,
    val activeTab: StudioTab = StudioTab.DOCS,
    val pdfSettings: PdfExportSettings = PdfExportSettings(),
    val ocrBusy: Boolean = false,
    val ocrStatus: String = "Offline OCR ready (Auto EN+हिंदी, English, हिंदी, 中文, 日本語, 한국어).",
    val isSpeakingTts: Boolean = false,
    val canUndoPageEdit: Boolean = false,
    val canRedoPageEdit: Boolean = false,
    val exportBusy: Boolean = false,
    val exportStatus: String = "",
    val lastExport: ExportResult? = null,
    val exportSheetFormat: ExportFormat? = null,
    val exportSheetMode: ExportSheetMode = ExportSheetMode.EXPORT_OR_SHARE,
    val cropDialog: CropDialogState? = null,
    val markupDialog: MarkupDialogState? = null,
    val pdfPasswordPrompt: PdfPasswordPromptState? = null,
    val pdfExtractor: PdfExtractorState? = null,
    val pdfCompressor: PdfCompressorState? = null,
    val expiryTargetDoc: SavedDocument? = null,
    val idCardStudio: IdCardStudioState? = null,
    val extractedReceipt: ExtractedReceipt? = null,
    val businessCardDialog: ParsedBusinessCard? = null,
    val showPassportDialog: Boolean = false,
    val showCollageDialog: Boolean = false,
    val showDiffDialog: Boolean = false,
    val showQrGeneratorDialog: Boolean = false,
    val showExpenseDashboardDialog: Boolean = false,
    val showReorderDialog: Boolean = false,
    val showDocumentViewer: Boolean = false,
    val showComparePagesDialog: Boolean = false,
    val showSplitDocDialog: Boolean = false,
    val showVersionHistoryDialog: Boolean = false,
    val pageSnapshots: List<com.papersnap.studio.core.PageSnapshotInfo> = emptyList(),
    val lanTransferTarget: Pair<String, String>? = null,
    val showMarginTrimDialog: Boolean = false,
    val batchWatermarkTargetIds: Set<String>? = null,
    val showExpiryChecklistDialog: Boolean = false,
    val isRecordingVoiceMemo: Boolean = false,
    val isPlayingVoiceMemo: Boolean = false,
    val updateCheckStatus: String = "",
    val updateChecking: Boolean = false,
    val updateReleaseUrl: String? = null,
    val showInAppCamera: Boolean = false,
    val cameraScanMode: CameraScanMode = CameraScanMode.DOCUMENT,
    val cameraSessionCount: Int = 0,
    val cameraCreatesNewDoc: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showSignatureManager: Boolean = false,
    val showAboutDialog: Boolean = false,
    val showQrLogDialog: Boolean = false,
    val qrLogText: String = "",
    val showCreateFolderDialog: Boolean = false,
    val showManageFoldersDialog: Boolean = false,
    val editFolderTarget: DocumentFolder? = null,
    val showMergeDialog: Boolean = false,
    val preselectedMergeDocIds: Set<String> = emptySet(),
    val showSplitRangeDialog: Boolean = false,
    val showEmptyTrashConfirm: Boolean = false,
    val showClearConfirm: Boolean = false,
    val renameTargetDoc: SavedDocument? = null,
    val deleteTargetDoc: SavedDocument? = null,
    val moveFolderTargetDoc: SavedDocument? = null,
    val bulkMoveFolderTargetIds: Set<String>? = null,
    val tagsTargetDoc: SavedDocument? = null,
    val movePageTargetId: Long? = null,
    val bulkMovePageTargetIds: Set<Long>? = null,
    val excludedExportPageIds: Set<Long> = emptySet(),
    val sharePdfRequest: SharePdfRequest? = null,
    val shareImagesRequest: ShareImagesRequest? = null,
    val openPdfRequest: SharePdfRequest? = null,
    val lastPassportExport: ExportResult? = null,
    val saveFileRequest: SaveFileRequest? = null,
    val saveMultipleFilesRequest: SaveMultipleFilesRequest? = null,
    val printPdfRequest: PrintPdfRequest? = null,
    val showNotice: Boolean = true,
    val storageBreakdown: StorageBreakdown = StorageBreakdown(),
    val hasAutoBackupPassword: Boolean = false,
    val busyMessage: String? = null,
    val toastMessage: String? = null,
    val loaded: Boolean = false
) {
    val qrLogCount: Int
        get() = QrTextLogFormatter.countEntries(qrLogText)

    val suggestedTitleForActiveDoc: String?
        get() {
            val doc = activeDocument ?: return null
            if (!doc.title.startsWith("Scan ") && !doc.title.startsWith("Untitled")) return null
            val text = selectedPage?.text?.takeIf { it.isNotBlank() }
                ?: pages.firstOrNull { it.text.isNotBlank() }?.text
                ?: return null
            return OcrTitleSuggester.suggest(text)?.takeIf { !it.equals(doc.title, ignoreCase = true) }
        }

    val activeDocument: SavedDocument?
        get() = documents.firstOrNull { it.id == activeDocumentId }

    val filteredDocuments: List<SavedDocument>
        get() = DocumentLibraryCodec.filterAndSort(documents, searchQuery, sortOrder, libraryFilter)

    val liveDocumentsCount: Int
        get() = documents.count { !it.isTrashed && !it.isLocked }

    val vaultCount: Int
        get() = documents.count { !it.isTrashed && it.isLocked }

    val trashedDocumentsCount: Int
        get() = documents.count { it.isTrashed }

    val favoritesCount: Int
        get() = documents.count { !it.isTrashed && !it.isLocked && it.isFavorite }

    val totalPagesAcrossLibrary: Int
        get() = documents.filter { !it.isTrashed && !it.isLocked }.sumOf { it.pageCount }

    val selectedPage: DocumentPage?
        get() = pages.firstOrNull { it.id == selectedPageId }

    val selectedIndex: Int
        get() = pages.indexOfFirst { it.id == selectedPageId }

    val exportablePages: List<DocumentPage>
        get() = DocumentLibraryCodec.filterExportablePages(pages, excludedExportPageIds)

    val signaturesMap: Map<String, SavedSignature>
        get() = savedSignatures.associateBy { it.id }
}

class PaperSnapViewModel(application: Application) : AndroidViewModel(application) {

    val repository = PageRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(PaperSnapUiState())
    val uiState: StateFlow<PaperSnapUiState> = _uiState.asStateFlow()

    private var nextPageId = 1L
    private var saveJob: Job? = null
    private var sessionCapturedPageIds = mutableListOf<Long>()
    private var cropQueueIds: List<Long> = emptyList()
    private var cropQueuePos: Int = 0
    private val undoStacks = mutableMapOf<Long, ArrayDeque<DocumentPage>>()
    private val redoStacks = mutableMapOf<Long, ArrayDeque<DocumentPage>>()
    private val ocrLineBoxesByPage = mutableMapOf<Long, List<OcrLineBox>>()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingVaultFilter = false
    private var pendingShortcutDocId: String? = null
    private val voiceMemoRecorder = VoiceMemoRecorder(application.applicationContext)

    init {
        viewModelScope.launch {
            reloadFromRepository()
        }
    }

    private suspend fun reloadFromRepository() {
        val settings = repository.loadSettings()
        val signatures = repository.loadSignatures()
        val signatureBitmaps = repository.loadSignatureBitmaps(signatures)
        val snapshot = repository.loadLibrary()
        val savedQrLog = repository.readQrScansTextFile()

        // Auto-empty expired Trash items per retention setting
        val expired = SecurityLock.findExpiredTrashedDocs(snapshot.documents, settings.autoEmptyTrashDays)
        val remainingDocs = if (expired.isNotEmpty()) {
            expired.forEach { repository.deleteDocumentFiles(it) }
            val expiredIds = expired.map { it.id }.toSet()
            snapshot.documents.filterNot { it.id in expiredIds }
        } else {
            snapshot.documents
        }
        if (expired.isNotEmpty()) {
            repository.saveLibrary(remainingDocs, snapshot.activeDocumentId, snapshot.folders)
        }

        ReminderScheduler.rescheduleAll(getApplication(), remainingDocs, settings)

        val shortcutId = pendingShortcutDocId
        val activeDoc = remainingDocs.firstOrNull { it.id == shortcutId && !it.isTrashed && !it.isLocked }
            ?: remainingDocs.firstOrNull { it.id == snapshot.activeDocumentId && !it.isTrashed && !it.isLocked }
            ?: remainingDocs.firstOrNull { !it.isTrashed && !it.isLocked }
        if (shortcutId != null && activeDoc?.id == shortcutId) {
            pendingShortcutDocId = null
        }
        nextPageId = activeDoc?.nextPageId ?: 1L
        val lockedOnBoot = settings.isSecurityLockActive()
        val persistedOcr = repository.loadPersistedOcrBoxes()
        if (persistedOcr.isNotEmpty()) ocrLineBoxesByPage.putAll(persistedOcr)
        val loadedSnaps = repository.loadPageSnapshots()
        val hasAutoPw = AutoBackupKeystore.hasPassword(getApplication())
        _uiState.update {
            it.copy(
                appSettings = settings,
                savedSignatures = signatures,
                signatureBitmaps = signatureBitmaps,
                documents = remainingDocs,
                folders = snapshot.folders,
                activeDocumentId = activeDoc?.id,
                pages = activeDoc?.pages.orEmpty(),
                selectedPageId = activeDoc?.selectedPageId,
                excludedExportPageIds = emptySet(),
                pdfSettings = activeDoc?.pdfSettings ?: PdfExportSettings(),
                lastExport = activeDoc?.toExportResultOrNull(),
                qrLogText = savedQrLog,
                pageSnapshots = loadedSnaps,
                hasAutoBackupPassword = hasAutoPw,
                isAppUnlocked = !lockedOnBoot,
                activeTab = if (shortcutId != null && activeDoc?.id == shortcutId) StudioTab.PAGES else StudioTab.DOCS,
                loaded = true
            )
        }
        if (settings.autoBackupEnabled && hasAutoPw && ExpiryReminderHelper.isBackupOverdue(settings)) {
            runAutoBackupIfDue(force = false)
        }
        refreshExpenseWidget(remainingDocs)
    }

    private fun refreshExpenseWidget(documents: List<SavedDocument>) {
        val summary = ExpenseAnalytics.summarize(documents)
        val currentMonthKey = java.text.SimpleDateFormat("yyyy-MM", Locale.US).format(java.util.Date())
        val bucket = summary.monthlyBuckets.firstOrNull { it.monthKey == currentMonthKey }
        val monthLabel = java.text.SimpleDateFormat("MMM yyyy", Locale.US).format(java.util.Date())
        runCatching {
            ExpenseWidgetProvider.saveAndRefresh(
                context = getApplication(),
                monthLabel = monthLabel,
                totalAmount = bucket?.totalAmount ?: 0.0,
                gstAmount = bucket?.totalGst ?: 0.0,
                billCount = bucket?.count ?: 0
            )
        }
    }

    private fun AppSettings.isSecurityLockActive(): Boolean =
        appLockEnabled && (!appPinHash.isNullOrBlank() || useDeviceCredential)

    private fun AppSettings.isVaultLockActive(): Boolean =
        (vaultSeparateLockEnabled && (!vaultSecretHash.isNullOrBlank() || vaultUseDeviceCredential)) ||
            isSecurityLockActive()

    override fun onCleared() {
        super.onCleared()
        voiceMemoRecorder.release()
        runCatching { tts?.stop(); tts?.shutdown() }
    }

    private fun SavedDocument.toExportResultOrNull(): ExportResult? {
        val path = lastExportedPdfPath ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return ExportResult(
            fileName = file.name,
            absolutePath = file.absolutePath,
            pageCount = PdfGeneratorPageCount(pageCount, pdfSettings.pagesPerSheet),
            sizeBytes = lastExportedSizeBytes.takeIf { it > 0L } ?: file.length()
        )
    }

    private fun PdfGeneratorPageCount(pageCount: Int, perSheet: PagesPerSheet): Int =
        com.papersnap.studio.core.PdfGenerator.sheetCountFor(pageCount, perSheet)

    private fun scheduleLibrarySave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(350)
            val snap = _uiState.value
            repository.saveLibrary(snap.documents, snap.activeDocumentId, snap.folders)
            refreshExpenseWidget(snap.documents)
        }
    }

    fun flushLibrarySave() {
        val hadPending = saveJob?.isActive == true
        saveJob?.cancel()
        saveJob = null
        if (hadPending || _uiState.value.loaded) {
            val snap = _uiState.value
            viewModelScope.launch {
                repository.saveLibrary(snap.documents, snap.activeDocumentId, snap.folders)
            }
        }
    }

    private fun PaperSnapUiState.withActiveSynced(
        touchTimestamp: Boolean = true,
        clearExportedPdf: Boolean = false
    ): PaperSnapUiState {
        val id = activeDocumentId ?: return this
        val now = System.currentTimeMillis()
        val updatedDocs = documents.map { doc ->
            if (doc.id == id) {
                doc.copy(
                    pages = pages,
                    selectedPageId = selectedPageId,
                    nextPageId = nextPageId,
                    pdfSettings = pdfSettings,
                    updatedAtMillis = if (touchTimestamp) now else doc.updatedAtMillis,
                    lastExportedPdfPath = if (clearExportedPdf) null else lastExport?.absolutePath ?: doc.lastExportedPdfPath,
                    lastExportedSizeBytes = if (clearExportedPdf) 0L else lastExport?.sizeBytes ?: doc.lastExportedSizeBytes
                )
            } else {
                doc
            }
        }
        return copy(
            documents = updatedDocs,
            lastExport = if (clearExportedPdf) null else lastExport
        )
    }

    private fun buildNewDocument(title: String, now: Long): SavedDocument {
        val snap = _uiState.value
        val settings = snap.appSettings
        val profile = settings.activeScanProfile
        val viewFolderId = (snap.libraryFilter as? LibraryFilter.Folder)?.folderId
        val resolvedFolderId = (settings.quickScanFolderId ?: viewFolderId ?: profile.suggestedFolderId)
            ?.takeIf { fid -> snap.folders.any { it.id == fid } }
        val categoryLabel = resolvedFolderId
            ?.let { fid -> snap.folders.firstOrNull { it.id == fid }?.name }
            ?: profile.shortLabel
        val resolvedTemplate = DocumentNamingHelper.resolveTemplateForFolder(
            folderId = resolvedFolderId,
            folderTemplates = settings.folderNamingTemplates,
            defaultTemplate = settings.namingTemplate
        )
        val formattedFileName = DocumentNamingHelper.formatFileName(
            template = resolvedTemplate,
            title = title,
            category = categoryLabel,
            sequenceNumber = snap.documents.size + 1,
            nowMillis = now
        )
        val initialTags = listOfNotNull(profile.suggestedTag)
        return SavedDocument(
            id = UUID.randomUUID().toString(),
            title = title,
            pages = emptyList(),
            selectedPageId = null,
            nextPageId = 1L,
            pdfSettings = PdfExportSettings(
                fileName = formattedFileName,
                targetMaxSizeKb = profile.targetMaxSizeKb
            ),
            createdAtMillis = now,
            updatedAtMillis = now,
            folderId = resolvedFolderId,
            tags = initialTags
        )
    }

    private fun ensureActiveDocument(preferredTitle: String? = null): String {
        val currentId = _uiState.value.activeDocumentId
        if (currentId != null && _uiState.value.documents.any { it.id == currentId && !it.isTrashed }) {
            return currentId
        }
        val now = System.currentTimeMillis()
        val pattern = _uiState.value.appSettings.namingDatePattern
        val title = preferredTitle?.ifBlank { null } ?: DocumentLibraryCodec.defaultScanTitle(now, pattern)
        val doc = buildNewDocument(title, now)
        nextPageId = 1L
        _uiState.update { state ->
            state.copy(
                documents = listOf(doc) + state.documents,
                activeDocumentId = doc.id,
                pages = emptyList(),
                selectedPageId = null,
                excludedExportPageIds = emptySet(),
                pdfSettings = doc.pdfSettings,
                lastExport = null,
                exportStatus = ""
            )
        }
        return doc.id
    }

    private fun createNewActiveDocumentInternal(title: String): SavedDocument {
        val now = System.currentTimeMillis()
        val pattern = _uiState.value.appSettings.namingDatePattern
        val cleanTitle = title.trim().ifBlank { DocumentLibraryCodec.defaultScanTitle(now, pattern) }
        val doc = buildNewDocument(cleanTitle, now)
        nextPageId = 1L
        _uiState.update { state ->
            val synced = state.withActiveSynced(touchTimestamp = false)
            synced.copy(
                documents = listOf(doc) + synced.documents,
                activeDocumentId = doc.id,
                pages = emptyList(),
                selectedPageId = null,
                excludedExportPageIds = emptySet(),
                pdfSettings = doc.pdfSettings,
                lastExport = null,
                exportStatus = ""
            )
        }
        return doc
    }

    fun showToast(message: String) = _uiState.update { it.copy(toastMessage = message) }
    fun consumeToast() = _uiState.update { it.copy(toastMessage = null) }
    fun consumeSharePdfRequest() = _uiState.update { it.copy(sharePdfRequest = null) }
    fun consumeShareImagesRequest() = _uiState.update { it.copy(shareImagesRequest = null) }
    fun consumePrintPdfRequest() = _uiState.update { it.copy(printPdfRequest = null) }
    fun setTab(tab: StudioTab) = _uiState.update { it.copy(activeTab = tab) }
    fun dismissNotice() = _uiState.update { it.copy(showNotice = false) }

    // --- Settings ---

    fun openSettings() = _uiState.update { it.copy(showSettingsDialog = true) }
    fun dismissSettings() = _uiState.update { it.copy(showSettingsDialog = false) }
    fun openAbout() = _uiState.update { it.copy(showAboutDialog = true) }
    fun dismissAbout() = _uiState.update { it.copy(showAboutDialog = false) }

    fun updateAppSettings(settings: AppSettings) {
        val prev = _uiState.value.appSettings
        _uiState.update { it.copy(appSettings = settings) }
        viewModelScope.launch { repository.saveSettings(settings) }
        if (prev.backupReminderDays != settings.backupReminderDays ||
            prev.lastBackupMillis != settings.lastBackupMillis ||
            prev.autoBackupEnabled != settings.autoBackupEnabled ||
            prev.autoBackupDays != settings.autoBackupDays
        ) {
            ReminderScheduler.scheduleBackupReminder(getApplication(), settings)
        }
    }

    fun openExpiryDialog(doc: SavedDocument) {
        _uiState.update { it.copy(expiryTargetDoc = doc) }
    }

    fun dismissExpiryDialog() {
        _uiState.update { it.copy(expiryTargetDoc = null) }
    }

    fun saveDocumentExpiry(docId: String, expiryDateMillis: Long?) {
        var updatedDoc: SavedDocument? = null
        _uiState.update { state ->
            val updatedDocs = state.documents.map { doc ->
                if (doc.id == docId) {
                    doc.copy(expiryDateMillis = expiryDateMillis, updatedAtMillis = System.currentTimeMillis())
                        .also { updatedDoc = it }
                } else {
                    doc
                }
            }
            state.copy(
                documents = updatedDocs,
                expiryTargetDoc = null,
                toastMessage = if (expiryDateMillis != null) {
                    "Expiry reminder set for ${com.papersnap.studio.core.ExpiryReminderHelper.formatDate(expiryDateMillis)}"
                } else {
                    "Expiry reminder cleared"
                }
            )
        }
        updatedDoc?.let { doc ->
            if (doc.expiryDateMillis != null) {
                ReminderScheduler.scheduleDocumentExpiry(getApplication(), doc)
            } else {
                ReminderScheduler.cancelDocumentExpiry(getApplication(), doc.id)
            }
        }
        scheduleLibrarySave()
    }

    fun openDocumentFromShortcut(docId: String) {
        val snap = _uiState.value
        if (!snap.loaded) {
            pendingShortcutDocId = docId
            return
        }
        val doc = snap.documents.firstOrNull { it.id == docId && !it.isTrashed } ?: run {
            showToast("Shortcut document not found")
            return
        }
        if (doc.isLocked && !snap.isVaultUnlocked) {
            pendingShortcutDocId = docId
            _uiState.update { it.copy(showVaultAuthDialog = true) }
            return
        }
        openDocument(docId, StudioTab.PAGES)
    }

    fun setDefaultSaveFolder(uriString: String?, label: String?) {
        val next = _uiState.value.appSettings.copy(
            defaultSaveFolderUri = uriString,
            defaultSaveFolderLabel = label
        )
        _uiState.update {
            it.copy(
                appSettings = next,
                toastMessage = if (uriString == null) {
                    "Save location set to Always ask"
                } else {
                    "Default save folder: ${label ?: "Selected folder"}"
                }
            )
        }
        viewModelScope.launch { repository.saveSettings(next) }
    }

    // --- Library, Folders, Favorites, Trash ---

    fun updateSearchQuery(query: String) = _uiState.update { it.copy(searchQuery = query) }
    fun updateSortOrder(order: DocumentSortOrder) = _uiState.update { it.copy(sortOrder = order) }
    fun updateLibraryFilter(filter: LibraryFilter) = _uiState.update { it.copy(libraryFilter = filter) }
    fun toggleDocsViewMode() = _uiState.update { it.copy(isGridView = !it.isGridView) }

    fun openCreateFolderDialog() = _uiState.update { it.copy(showCreateFolderDialog = true) }
    fun dismissCreateFolderDialog() = _uiState.update { it.copy(showCreateFolderDialog = false) }
    fun openManageFoldersDialog() = _uiState.update { it.copy(showManageFoldersDialog = true) }
    fun dismissManageFoldersDialog() = _uiState.update { it.copy(showManageFoldersDialog = false) }
    fun openEditFolderDialog(folder: DocumentFolder) = _uiState.update { it.copy(editFolderTarget = folder) }
    fun dismissEditFolderDialog() = _uiState.update { it.copy(editFolderTarget = null) }

    fun createFolder(rawName: String, colorHex: Long) {
        val name = rawName.trim()
        if (name.isEmpty()) {
            showToast("Enter a folder name")
            return
        }
        if (DocumentLibraryCodec.folderNameExists(_uiState.value.folders, name)) {
            showToast("Folder \"$name\" already exists")
            return
        }
        val folder = DocumentFolder(UUID.randomUUID().toString().take(8), name, colorHex)
        _uiState.update {
            it.copy(
                folders = it.folders + folder,
                showCreateFolderDialog = false,
                libraryFilter = LibraryFilter.Folder(folder.id),
                toastMessage = "Folder \"$name\" created"
            )
        }
        scheduleLibrarySave()
    }

    fun updateFolder(folderId: String, rawName: String, colorHex: Long) {
        val name = rawName.trim()
        if (name.isEmpty()) {
            showToast("Enter a folder name")
            return
        }
        val updatedFolders = DocumentLibraryCodec.updateFolder(
            folders = _uiState.value.folders,
            folderId = folderId,
            rawName = name,
            colorHex = colorHex
        )
        if (updatedFolders == null) {
            showToast("A folder named \"$name\" already exists")
            return
        }
        _uiState.update {
            it.copy(
                folders = updatedFolders,
                editFolderTarget = null,
                toastMessage = "Folder updated: \"$name\""
            )
        }
        scheduleLibrarySave()
    }

    fun deleteFolder(folderId: String) {
        val snap = _uiState.value
        val target = snap.folders.firstOrNull { it.id == folderId } ?: return
        val (updatedFolders, updatedDocs, movedCount) = DocumentLibraryCodec.deleteFolder(
            folders = snap.folders,
            documents = snap.documents,
            folderId = folderId
        )
        val nextFilter = if (snap.libraryFilter == LibraryFilter.Folder(folderId)) {
            LibraryFilter.All
        } else {
            snap.libraryFilter
        }
        val clearQuickTarget = snap.appSettings.quickScanFolderId == folderId
        val nextSettings = if (clearQuickTarget) {
            snap.appSettings.copy(quickScanFolderId = null)
        } else {
            snap.appSettings
        }
        val note = if (movedCount > 0) " · $movedCount doc(s) moved to All" else ""
        _uiState.update {
            it.copy(
                folders = updatedFolders,
                documents = updatedDocs,
                libraryFilter = nextFilter,
                appSettings = nextSettings,
                editFolderTarget = if (it.editFolderTarget?.id == folderId) null else it.editFolderTarget,
                toastMessage = "Deleted folder \"${target.name}\"$note"
            )
        }
        if (clearQuickTarget) {
            viewModelScope.launch { repository.saveSettings(nextSettings) }
        }
        scheduleLibrarySave()
    }

    fun requestMoveToFolder(doc: SavedDocument) = _uiState.update { it.copy(moveFolderTargetDoc = doc) }
    fun dismissMoveToFolder() = _uiState.update { it.copy(moveFolderTargetDoc = null) }

    fun requestBulkMoveToFolder(docIds: Set<String>) {
        if (docIds.isNotEmpty()) _uiState.update { it.copy(bulkMoveFolderTargetIds = docIds) }
    }

    fun dismissBulkMoveToFolder() = _uiState.update { it.copy(bulkMoveFolderTargetIds = null) }

    fun bulkMoveDocsToFolder(docIds: Set<String>, folderId: String?) {
        if (docIds.isEmpty()) return
        _uiState.update { state ->
            val updated = state.documents.map {
                if (it.id in docIds) it.copy(folderId = folderId) else it
            }
            val label = folderId?.let { id -> state.folders.firstOrNull { it.id == id }?.name } ?: "No folder"
            state.copy(
                documents = updated,
                bulkMoveFolderTargetIds = null,
                toastMessage = "Moved ${docIds.size} doc(s) to $label"
            )
        }
        scheduleLibrarySave()
    }

    fun moveDocumentToFolder(docId: String, folderId: String?) {
        _uiState.update { state ->
            val updated = state.documents.map {
                if (it.id == docId) it.copy(folderId = folderId) else it
            }
            val label = folderId?.let { id -> state.folders.firstOrNull { it.id == id }?.name } ?: "No folder"
            state.copy(
                documents = updated,
                moveFolderTargetDoc = null,
                toastMessage = "Moved to $label"
            )
        }
        scheduleLibrarySave()
    }

    fun toggleFavorite(docId: String) {
        _uiState.update { state ->
            val updated = state.documents.map {
                if (it.id == docId) it.copy(isFavorite = !it.isFavorite) else it
            }
            state.copy(documents = updated)
        }
        scheduleLibrarySave()
    }

    fun openDocument(docId: String, targetTab: StudioTab = StudioTab.PAGES) {
        val snap = _uiState.value
        val doc = snap.documents.firstOrNull { it.id == docId } ?: return
        if (doc.isTrashed) {
            restoreDocument(docId)
            return
        }
        if (doc.isLocked && snap.appSettings.isVaultLockActive() && !snap.isVaultUnlocked) {
            pendingShortcutDocId = docId
            _uiState.update { it.copy(showVaultAuthDialog = true) }
            return
        }
        val synced = snap.withActiveSynced(touchTimestamp = false)
        nextPageId = doc.nextPageId
        _uiState.update {
            synced.copy(
                activeDocumentId = doc.id,
                pages = doc.pages,
                selectedPageId = doc.selectedPageId ?: doc.pages.firstOrNull()?.id,
                excludedExportPageIds = emptySet(),
                pdfSettings = doc.pdfSettings,
                lastExport = doc.toExportResultOrNull(),
                exportStatus = "",
                activeTab = targetTab
            )
        }
        scheduleLibrarySave()
    }

    fun requestRenameDocument(doc: SavedDocument) = _uiState.update { it.copy(renameTargetDoc = doc) }
    fun dismissRenameDialog() = _uiState.update { it.copy(renameTargetDoc = null) }

    fun confirmRenameDocument(docId: String, rawTitle: String) {
        val newTitle = rawTitle.trim().ifBlank { "Untitled scan" }
        _uiState.update { state ->
            val oldDoc = state.documents.firstOrNull { it.id == docId } ?: return@update state.copy(renameTargetDoc = null)
            val shouldSyncPdfName = oldDoc.pdfSettings.fileName == sanitizeFileName(oldDoc.title)
            val updatedPdfSettings = if (shouldSyncPdfName) {
                oldDoc.pdfSettings.copy(fileName = sanitizeFileName(newTitle))
            } else {
                oldDoc.pdfSettings
            }
            val now = System.currentTimeMillis()
            val updatedDocs = state.documents.map { doc ->
                if (doc.id == docId) {
                    doc.copy(title = newTitle, pdfSettings = updatedPdfSettings, updatedAtMillis = now)
                } else {
                    doc
                }
            }
            state.copy(
                documents = updatedDocs,
                pdfSettings = if (state.activeDocumentId == docId) updatedPdfSettings else state.pdfSettings,
                renameTargetDoc = null,
                toastMessage = "Document renamed"
            )
        }
        scheduleLibrarySave()
    }

    fun moveDocumentToTrash(docId: String) {
        bulkTrashDocuments(setOf(docId))
    }

    fun bulkTrashDocuments(docIds: Set<String>) {
        if (docIds.isEmpty()) return
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updated = state.documents.map {
                if (it.id in docIds) it.copy(deletedAtMillis = now) else it
            }
            val activeTrashed = state.activeDocumentId != null && state.activeDocumentId in docIds
            val msg = if (docIds.size == 1) "Moved to Trash" else "Moved ${docIds.size} doc(s) to Trash"
            if (activeTrashed) {
                val nextActive = updated.filter { !it.isTrashed && !it.isLocked }.maxByOrNull { it.updatedAtMillis }
                nextPageId = nextActive?.nextPageId ?: 1L
                state.copy(
                    documents = updated,
                    activeDocumentId = nextActive?.id,
                    pages = nextActive?.pages.orEmpty(),
                    selectedPageId = nextActive?.selectedPageId,
                    excludedExportPageIds = emptySet(),
                    pdfSettings = nextActive?.pdfSettings ?: PdfExportSettings(),
                    lastExport = nextActive?.toExportResultOrNull(),
                    activeTab = if (nextActive == null) StudioTab.DOCS else state.activeTab,
                    toastMessage = msg
                )
            } else {
                state.copy(documents = updated, toastMessage = msg)
            }
        }
        scheduleLibrarySave()
    }

    fun bulkRestoreDocuments(docIds: Set<String>) {
        if (docIds.isEmpty()) return
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updated = state.documents.map {
                if (it.id in docIds) it.copy(deletedAtMillis = null, updatedAtMillis = now) else it
            }
            state.copy(
                documents = updated,
                toastMessage = if (docIds.size == 1) "Document restored" else "Restored ${docIds.size} doc(s)"
            )
        }
        scheduleLibrarySave()
    }

    fun bulkDeleteDocumentsForever(docIds: Set<String>) {
        if (docIds.isEmpty()) return
        val targets = _uiState.value.documents.filter { it.id in docIds }
        if (targets.isEmpty()) return
        viewModelScope.launch { targets.forEach { repository.deleteDocumentFiles(it) } }
        _uiState.update { state ->
            val remaining = state.documents.filterNot { it.id in docIds }
            val activeDeleted = state.activeDocumentId != null && state.activeDocumentId in docIds
            val msg = if (targets.size == 1) "Deleted permanently" else "Deleted ${targets.size} doc(s) permanently"
            if (activeDeleted) {
                val nextActive = remaining.filter { !it.isTrashed && !it.isLocked }.maxByOrNull { it.updatedAtMillis }
                nextPageId = nextActive?.nextPageId ?: 1L
                state.copy(
                    documents = remaining,
                    activeDocumentId = nextActive?.id,
                    pages = nextActive?.pages.orEmpty(),
                    selectedPageId = nextActive?.selectedPageId,
                    excludedExportPageIds = emptySet(),
                    pdfSettings = nextActive?.pdfSettings ?: PdfExportSettings(),
                    lastExport = nextActive?.toExportResultOrNull(),
                    activeTab = if (nextActive == null) StudioTab.DOCS else state.activeTab,
                    toastMessage = msg
                )
            } else {
                state.copy(documents = remaining, toastMessage = msg)
            }
        }
        scheduleLibrarySave()
    }

    fun restoreDocument(docId: String) {
        _uiState.update { state ->
            val updated = state.documents.map {
                if (it.id == docId) it.copy(deletedAtMillis = null, updatedAtMillis = System.currentTimeMillis()) else it
            }
            state.copy(documents = updated, toastMessage = "Document restored")
        }
        scheduleLibrarySave()
    }

    fun requestDeleteDocument(doc: SavedDocument) = _uiState.update { it.copy(deleteTargetDoc = doc) }
    fun dismissDeleteDocumentDialog() = _uiState.update { it.copy(deleteTargetDoc = null) }

    fun confirmDeleteDocument() {
        val target = _uiState.value.deleteTargetDoc ?: return
        if (!target.isTrashed) {
            _uiState.update { it.copy(deleteTargetDoc = null) }
            moveDocumentToTrash(target.id)
            return
        }
        viewModelScope.launch { repository.deleteDocumentFiles(target) }
        _uiState.update { state ->
            val remaining = state.documents.filterNot { it.id == target.id }
            state.copy(
                documents = remaining,
                deleteTargetDoc = null,
                toastMessage = "Deleted permanently"
            )
        }
        scheduleLibrarySave()
    }

    fun requestEmptyTrash() {
        if (_uiState.value.trashedDocumentsCount > 0) {
            _uiState.update { it.copy(showEmptyTrashConfirm = true) }
        }
    }

    fun dismissEmptyTrashConfirm() = _uiState.update { it.copy(showEmptyTrashConfirm = false) }

    fun confirmEmptyTrash() {
        val trashed = _uiState.value.documents.filter { it.isTrashed }
        viewModelScope.launch { trashed.forEach { repository.deleteDocumentFiles(it) } }
        _uiState.update { state ->
            state.copy(
                documents = state.documents.filterNot { it.isTrashed },
                showEmptyTrashConfirm = false,
                toastMessage = "Trash emptied"
            )
        }
        scheduleLibrarySave()
    }

    fun shareDocumentPdf(doc: SavedDocument) {
        if (doc.pages.isEmpty()) {
            showToast("Add at least one page to share PDF")
            return
        }
        val existingPath = doc.lastExportedPdfPath
        if (existingPath != null && File(existingPath).exists()) {
            _uiState.update { it.copy(sharePdfRequest = SharePdfRequest(existingPath, File(existingPath).name)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Preparing PDF…") }
            runCatching { repository.exportPdf(doc.pages, doc.pdfSettings, doc.id) }
                .onSuccess { export ->
                    _uiState.update { state ->
                        val updatedDocs = state.documents.map { d ->
                            if (d.id == doc.id) {
                                d.copy(lastExportedPdfPath = export.absolutePath, lastExportedSizeBytes = export.sizeBytes)
                            } else {
                                d
                            }
                        }
                        state.copy(
                            documents = updatedDocs,
                            lastExport = if (state.activeDocumentId == doc.id) export else state.lastExport,
                            busyMessage = null,
                            sharePdfRequest = SharePdfRequest(export.absolutePath, export.fileName)
                        )
                    }
                    scheduleLibrarySave()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(busyMessage = null, toastMessage = "Could not export PDF: ${err.message ?: "error"}")
                    }
                }
        }
    }

    // --- Pages & Capture Actions ---

    fun selectPage(id: Long, navigateToEdit: Boolean = false) {
        _uiState.update { state ->
            state.copy(
                selectedPageId = id,
                activeTab = if (navigateToEdit) StudioTab.EDIT else state.activeTab
            ).withActiveSynced(touchTimestamp = false)
        }
        scheduleLibrarySave()
    }

    fun selectAdjacentPage(delta: Int) {
        val snap = _uiState.value
        val idx = snap.selectedIndex
        if (idx < 0) return
        val nextIdx = (idx + delta).coerceIn(0, snap.pages.lastIndex)
        if (nextIdx != idx) selectPage(snap.pages[nextIdx].id)
    }

    fun addPhotosFromUris(uris: List<Uri>, createNewDoc: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Importing photos…") }
            val settings = _uiState.value.appSettings
            if (createNewDoc) {
                createNewActiveDocumentInternal(
                    DocumentLibraryCodec.defaultScanTitle(System.currentTimeMillis(), settings.namingDatePattern)
                )
            } else {
                ensureActiveDocument()
            }
            val imported = mutableListOf<DocumentPage>()
            uris.forEach { uri ->
                val pageId = nextPageId++
                val page = repository.importFromUri(uri, pageId, "Scan $pageId", settings.defaultFilter)
                if (page != null) imported.add(page)
            }
            if (imported.isNotEmpty()) {
                _uiState.update { state ->
                    val shouldJumpToPages = createNewDoc || state.activeTab == StudioTab.DOCS
                    state.copy(
                        pages = state.pages + imported,
                        selectedPageId = imported.last().id,
                        activeTab = if (shouldJumpToPages) StudioTab.PAGES else state.activeTab,
                        busyMessage = null,
                        toastMessage = "${imported.size} page(s) added"
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                }
                scheduleLibrarySave()
            } else {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not load selected images") }
            }
        }
    }

    fun importPdfFromStream(inputStream: InputStream, rawTitle: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Checking PDF…") }
            val cleanTitle = rawTitle.substringBeforeLast('.').ifBlank {
                DocumentLibraryCodec.defaultScanTitle(System.currentTimeMillis(), _uiState.value.appSettings.namingDatePattern)
            }
            val defaultFilter = _uiState.value.appSettings.defaultFilter
            runCatching {
                val temp = repository.copyStreamToTempPdf(inputStream)
                runCatching { inputStream.close() }
                if (repository.isPdfPasswordProtected(temp)) {
                    _uiState.update {
                        it.copy(
                            busyMessage = null,
                            pdfPasswordPrompt = PdfPasswordPromptState(temp, cleanTitle, PdfPasswordTarget.IMPORT_DOC)
                        )
                    }
                    return@launch
                }
                val pages = repository.importPdfFromTempFile(temp, 1L, cleanTitle, defaultFilter)
                val embeddedTexts = repository.extractTextFromPdfPages(temp)
                val enrichedPages = pages.mapIndexed { idx, p ->
                    val pdfText = embeddedTexts.getOrNull(idx).orEmpty()
                    if (pdfText.isNotBlank()) p.copy(text = pdfText) else p
                }
                repository.deleteTempPdf(temp)
                enrichedPages
            }.onSuccess { imported ->
                if (imported.isEmpty()) {
                    _uiState.update { it.copy(busyMessage = null, toastMessage = "PDF has no readable pages") }
                } else {
                    createNewActiveDocumentInternal(cleanTitle)
                    nextPageId = (imported.maxOfOrNull { it.id } ?: 1L) + 1L
                    _uiState.update { state ->
                        state.copy(
                            pages = imported,
                            selectedPageId = imported.first().id,
                            activeTab = StudioTab.PAGES,
                            busyMessage = null,
                            toastMessage = "Imported ${imported.size} PDF page(s)"
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "PDF import failed: ${err.message ?: "unsupported PDF"}")
                }
            }
        }
    }

    fun mergeExternalPdfsFromUris(urisWithNames: List<Pair<Uri, String>>) {
        if (urisWithNames.isEmpty()) return
        if (urisWithNames.size == 1) {
            val (uri, name) = urisWithNames.first()
            val stream = getApplication<Application>().contentResolver.openInputStream(uri)
            if (stream != null) {
                showToast("Picked 1 PDF — importing it")
                importPdfFromStream(stream, name)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Merging ${urisWithNames.size} PDF files…") }
            val resolver = getApplication<Application>().contentResolver
            val defaultFilter = _uiState.value.appSettings.defaultFilter
            val res = runCatching {
                val items = urisWithNames.mapNotNull { (uri, name) ->
                    resolver.openInputStream(uri)?.let { name to it }
                }
                if (items.isEmpty()) return@runCatching emptyList<DocumentPage>() to false
                repository.mergeMultiplePdfStreams(items, defaultFilter = defaultFilter)
            }
            res.onSuccess { (pages, truncated) ->
                if (pages.isEmpty()) {
                    _uiState.update { it.copy(busyMessage = null, toastMessage = "Selected PDFs had no readable pages") }
                } else {
                    val firstTitle = urisWithNames.first().second.substringBeforeLast('.').ifBlank { "PDF" }
                    val mergedTitle = "$firstTitle + ${urisWithNames.size - 1} merged"
                    createNewActiveDocumentInternal(mergedTitle)
                    nextPageId = (pages.maxOfOrNull { it.id } ?: 1L) + 1L
                    _uiState.update { state ->
                        state.copy(
                            pages = pages,
                            selectedPageId = pages.first().id,
                            activeTab = StudioTab.PAGES,
                            busyMessage = null,
                            toastMessage = if (truncated) {
                                "Merged first ${pages.size} pages (device memory cap)"
                            } else {
                                "Merged ${urisWithNames.size} PDFs (${pages.size} pages)"
                            }
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "PDF merge failed: ${err.message ?: "unsupported PDF"}")
                }
            }
        }
    }

    fun openPdfExtractor(inputStream: InputStream, rawTitle: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Opening PDF pages…") }
            val prevFile = _uiState.value.pdfExtractor?.pdfFile
            runCatching {
                val temp = repository.copyStreamToTempPdf(inputStream)
                runCatching { inputStream.close() }
                if (repository.isPdfPasswordProtected(temp)) {
                    repository.deleteTempPdf(prevFile)
                    _uiState.update {
                        it.copy(
                            busyMessage = null,
                            pdfPasswordPrompt = PdfPasswordPromptState(temp, rawTitle, PdfPasswordTarget.OPEN_EXTRACTOR)
                        )
                    }
                    return@launch
                }
                val count = repository.getPdfPageCount(temp)
                if (count <= 0) {
                    repository.deleteTempPdf(temp)
                    error("PDF has no readable pages")
                }
                PdfExtractorState(temp, rawTitle, count, wasUnlocked = false)
            }.onSuccess { extractor ->
                repository.deleteTempPdf(prevFile)
                _uiState.update { it.copy(busyMessage = null, pdfExtractor = extractor) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Could not open PDF: ${err.message ?: "unsupported file"}")
                }
            }
        }
    }

    fun submitPdfPassword(password: String) {
        val prompt = _uiState.value.pdfPasswordPrompt ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Unlocking PDF…", pdfPasswordPrompt = prompt.copy(errorMessage = null)) }
            runCatching {
                repository.unlockPdfToTempFile(prompt.pdfFile, password)
            }.onSuccess { unlockedTemp ->
                repository.deleteTempPdf(prompt.pdfFile)
                when (prompt.targetAction) {
                    PdfPasswordTarget.OPEN_EXTRACTOR -> {
                        val count = runCatching { repository.getPdfPageCount(unlockedTemp) }.getOrDefault(0)
                        if (count <= 0) {
                            repository.deleteTempPdf(unlockedTemp)
                            _uiState.update {
                                it.copy(busyMessage = null, pdfPasswordPrompt = null, toastMessage = "Unlocked PDF has no readable pages")
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    busyMessage = null,
                                    pdfPasswordPrompt = null,
                                    pdfExtractor = PdfExtractorState(unlockedTemp, prompt.displayTitle, count, wasUnlocked = true),
                                    toastMessage = "PDF unlocked ($count page(s))"
                                )
                            }
                        }
                    }
                    PdfPasswordTarget.IMPORT_DOC -> {
                        val defaultFilter = _uiState.value.appSettings.defaultFilter
                        val pages = runCatching {
                            repository.importPdfFromTempFile(unlockedTemp, 1L, prompt.displayTitle, defaultFilter)
                        }.getOrElse { emptyList() }
                        repository.deleteTempPdf(unlockedTemp)
                        if (pages.isEmpty()) {
                            _uiState.update { it.copy(busyMessage = null, pdfPasswordPrompt = null, toastMessage = "Could not read unlocked PDF") }
                        } else {
                            createNewActiveDocumentInternal(prompt.displayTitle)
                            nextPageId = (pages.maxOfOrNull { it.id } ?: 1L) + 1L
                            _uiState.update { state ->
                                state.copy(
                                    pages = pages,
                                    selectedPageId = pages.first().id,
                                    activeTab = StudioTab.PAGES,
                                    pdfPasswordPrompt = null,
                                    busyMessage = null,
                                    toastMessage = "Unlocked & imported ${pages.size} page(s)"
                                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                            }
                            scheduleLibrarySave()
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        pdfPasswordPrompt = prompt.copy(errorMessage = err.message ?: "Incorrect password")
                    )
                }
            }
        }
    }

    fun dismissPdfPasswordPrompt() {
        val temp = _uiState.value.pdfPasswordPrompt?.pdfFile
        _uiState.update { it.copy(pdfPasswordPrompt = null) }
        repository.deleteTempPdf(temp)
    }

    fun dismissPdfExtractor() {
        val temp = _uiState.value.pdfExtractor?.pdfFile
        _uiState.update { it.copy(pdfExtractor = null) }
        repository.deleteTempPdf(temp)
    }

    fun extractPdfToNewPdf(selectedPages: List<Pair<Int, Int>>, outputBaseName: String) {
        val extractor = _uiState.value.pdfExtractor ?: return
        if (selectedPages.isEmpty()) {
            showToast("Select at least 1 page")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Creating new PDF (${selectedPages.size}p)…") }
            runCatching {
                repository.exportPdfPagesSubset(
                    pdfFile = extractor.pdfFile,
                    selectedPages = selectedPages,
                    outputBaseName = outputBaseName
                )
            }.onSuccess { outFile ->
                repository.deleteTempPdf(extractor.pdfFile)
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        pdfExtractor = null,
                        saveFileRequest = SaveFileRequest(outFile, outFile.name, "application/pdf"),
                        toastMessage = "Created ${outFile.name} (${selectedPages.size}p)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Extract failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun extractPdfToNewDocument(selectedPages: List<Pair<Int, Int>>, docTitle: String) {
        val extractor = _uiState.value.pdfExtractor ?: return
        if (selectedPages.isEmpty()) {
            showToast("Select at least 1 page")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Importing ${selectedPages.size} selected page(s)…") }
            val cleanTitle = docTitle.trim().ifBlank { extractor.displayTitle.substringBeforeLast('.').ifBlank { "Extracted PDF" } }
            val defaultFilter = _uiState.value.appSettings.defaultFilter
            runCatching {
                repository.importPdfPagesSubset(
                    pdfFile = extractor.pdfFile,
                    selectedPages = selectedPages,
                    startPageId = 1L,
                    baseName = cleanTitle,
                    defaultFilter = defaultFilter
                )
            }.onSuccess { pages ->
                repository.deleteTempPdf(extractor.pdfFile)
                if (pages.isEmpty()) {
                    _uiState.update { it.copy(busyMessage = null, pdfExtractor = null, toastMessage = "No pages could be imported") }
                } else {
                    createNewActiveDocumentInternal(cleanTitle)
                    nextPageId = (pages.maxOfOrNull { it.id } ?: 1L) + 1L
                    _uiState.update { state ->
                        state.copy(
                            pages = pages,
                            selectedPageId = pages.first().id,
                            activeTab = StudioTab.PAGES,
                            pdfExtractor = null,
                            busyMessage = null,
                            toastMessage = "Imported ${pages.size} selected page(s)"
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Extract failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun openInAppCamera(
        createNewDocument: Boolean = false,
        scanMode: CameraScanMode = CameraScanMode.DOCUMENT
    ) {
        sessionCapturedPageIds.clear()
        _uiState.update {
            it.copy(
                showInAppCamera = true,
                cameraScanMode = scanMode,
                cameraSessionCount = 0,
                cameraCreatesNewDoc = createNewDocument
            )
        }
    }

    fun onIdCardCaptured(frontFile: File, backFile: File?) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(showInAppCamera = false, busyMessage = "Preparing ID card…")
            }
            val frontPage = repository.importFromFile(frontFile, 900_001L, "ID Front", EnhancementFilter.ORIGINAL)
            val backPage = backFile?.let {
                repository.importFromFile(it, 900_002L, "ID Back", EnhancementFilter.ORIGINAL)
            }
            if (frontPage == null) {
                backPage?.let { repository.deletePageFiles(it) }
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not read ID card photo") }
                return@launch
            }
            val sideMode = if (backPage != null) IdCardSideMode.TWO_SIDE else IdCardSideMode.ONE_SIDE
            val config = IdCardSheetConfig(
                sideMode = sideMode,
                filter = EnhancementFilter.WHITEPAPER
            )
            _uiState.update {
                it.copy(
                    busyMessage = null,
                    idCardStudio = IdCardStudioState(frontPage, backPage, config)
                )
            }
            if (_uiState.value.appSettings.promptCropAfterCapture) {
                val queue = buildList {
                    add(frontPage.id)
                    if (backPage != null) add(backPage.id)
                }
                openCropQueue(queue, useIdCardDefaultQuad = true)
            }
        }
    }

    fun updateIdCardConfig(config: IdCardSheetConfig) {
        _uiState.update { state ->
            val studio = state.idCardStudio ?: return@update state
            state.copy(idCardStudio = studio.copy(config = config))
        }
    }

    fun recropIdCardSide(side: Int) {
        val studio = _uiState.value.idCardStudio ?: return
        val target = if (side == 1) studio.backPage ?: return else studio.frontPage
        cropQueueIds = listOf(target.id)
        cropQueuePos = 0
        openCropForPageId(target.id, autoDetect = true, queueIndex = 0, queueTotal = 1, useIdCardDefaultQuad = true)
    }

    fun saveIdCardDocument() {
        val studio = _uiState.value.idCardStudio ?: return
        if (studio.saving) return
        viewModelScope.launch {
            _uiState.update { it.copy(idCardStudio = studio.copy(saving = true)) }
            runCatching {
                val now = System.currentTimeMillis()
                val title = "ID Card ${DocumentLibraryCodec.defaultScanTitle(now, _uiState.value.appSettings.namingDatePattern).removePrefix("Scan ")}"
                val composedPage = repository.saveComposedIdCardPage(
                    frontPage = studio.frontPage,
                    backPage = studio.backPage,
                    config = studio.config,
                    pageId = 1L,
                    name = "$title (A4 Sheet)"
                )
                val finalPages = buildList {
                    add(composedPage)
                    if (studio.config.includeIndividualPages) {
                        add(studio.frontPage.copy(id = 2L, name = "ID Front", filter = studio.config.filter))
                        studio.backPage?.let {
                            if (studio.config.sideMode == IdCardSideMode.TWO_SIDE) {
                                add(it.copy(id = 3L, name = "ID Back", filter = studio.config.filter))
                            } else {
                                repository.deletePageFiles(it)
                            }
                        }
                    } else {
                        repository.deletePageFiles(studio.frontPage)
                        studio.backPage?.let { repository.deletePageFiles(it) }
                    }
                }
                val idsFolderId = _uiState.value.folders.firstOrNull { it.id == "ids" }?.id
                val doc = SavedDocument(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    pages = finalPages,
                    selectedPageId = composedPage.id,
                    nextPageId = (finalPages.maxOfOrNull { it.id } ?: 1L) + 1L,
                    pdfSettings = PdfExportSettings(fileName = sanitizeFileName(title)),
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    folderId = idsFolderId
                )
                doc
            }.onSuccess { doc ->
                nextPageId = doc.nextPageId
                _uiState.update { state ->
                    val synced = state.withActiveSynced(touchTimestamp = false)
                    synced.copy(
                        documents = listOf(doc) + synced.documents,
                        activeDocumentId = doc.id,
                        pages = doc.pages,
                        selectedPageId = doc.selectedPageId,
                        excludedExportPageIds = emptySet(),
                        pdfSettings = doc.pdfSettings,
                        lastExport = null,
                        exportStatus = "",
                        idCardStudio = null,
                        activeTab = StudioTab.PAGES,
                        toastMessage = "ID card sheet saved to IDs"
                    )
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        idCardStudio = state.idCardStudio?.copy(saving = false),
                        toastMessage = "Could not save ID card: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun discardIdCardStudio() {
        val studio = _uiState.value.idCardStudio ?: return
        viewModelScope.launch {
            repository.deletePageFiles(studio.frontPage)
            studio.backPage?.let { repository.deletePageFiles(it) }
        }
        _uiState.update { it.copy(idCardStudio = null) }
    }

    fun dismissInAppCamera() {
        val snap = _uiState.value
        val capturedIds = sessionCapturedPageIds.toList()
        sessionCapturedPageIds.clear()
        val count = capturedIds.size
        val shouldOpenPages = count > 0 && (snap.cameraCreatesNewDoc || snap.activeTab == StudioTab.DOCS)
        _uiState.update {
            it.copy(
                showInAppCamera = false,
                cameraScanMode = CameraScanMode.DOCUMENT,
                cameraSessionCount = 0,
                cameraCreatesNewDoc = false,
                activeTab = if (shouldOpenPages) StudioTab.PAGES else it.activeTab,
                toastMessage = if (count > 0 && !snap.appSettings.promptCropAfterCapture) "$count scan(s) added" else it.toastMessage
            )
        }
        if (count > 0 && snap.appSettings.promptCropAfterCapture) {
            openCropQueue(capturedIds)
        }
    }

    fun onCameraCapturedWithMode(file: File, mode: CameraScanMode, keepCameraOpen: Boolean = true) {
        if (mode == CameraScanMode.BOOK_SPLIT) {
            viewModelScope.launch {
                val settings = _uiState.value.appSettings
                if (_uiState.value.cameraCreatesNewDoc && _uiState.value.cameraSessionCount == 0) {
                    createNewActiveDocumentInternal("Book ${DocumentLibraryCodec.defaultScanTitle(System.currentTimeMillis(), settings.namingDatePattern)}")
                } else {
                    ensureActiveDocument()
                }
                val tempPage = repository.importFromFile(file, nextPageId++, "Spread", settings.defaultFilter) ?: run {
                    showToast("Could not read book spread")
                    return@launch
                }
                val pair = repository.splitBookSpreadPage(tempPage, nextPageId++, nextPageId++)
                if (pair != null) {
                    repository.deletePageFiles(tempPage)
                    if (_uiState.value.showInAppCamera) {
                        sessionCapturedPageIds.add(pair.first.id)
                        sessionCapturedPageIds.add(pair.second.id)
                    }
                    _uiState.update { state ->
                        state.copy(
                            pages = state.pages + listOf(pair.first, pair.second),
                            selectedPageId = pair.second.id,
                            cameraSessionCount = if (state.showInAppCamera) state.cameraSessionCount + 2 else 0,
                            toastMessage = "Book spread split into 2 pages"
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                } else {
                    onCameraCaptured(file, keepCameraOpen)
                }
            }
            return
        }
        val modeFilter = when (mode) {
            CameraScanMode.WHITEBOARD -> EnhancementFilter.WHITEBOARD
            CameraScanMode.RECEIPT -> EnhancementFilter.WHITEPAPER
            CameraScanMode.BUSINESS_CARD, CameraScanMode.PASSPORT -> EnhancementFilter.WHITEPAPER
            else -> _uiState.value.appSettings.defaultFilter
        }
        onCameraCaptured(file, keepCameraOpen = keepCameraOpen, overrideFilter = modeFilter)
    }

    fun onQrSavedToNotes(value: String) {
        saveQrToTextFile(typeLabel = "QR Code", value = value, displayValue = value)
    }

    fun saveQrToTextFile(typeLabel: String, value: String, displayValue: String) {
        if (value.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.appendQrScanIfNew(
                    typeLabel = typeLabel,
                    value = value,
                    displayValue = displayValue
                )
            }.onSuccess { (added, updated) ->
                _uiState.update {
                    it.copy(
                        qrLogText = updated,
                        toastMessage = if (added) {
                            "Saved QR details to ${QrTextLogFormatter.LOG_FILE_NAME}"
                        } else {
                            "Already saved in ${QrTextLogFormatter.LOG_FILE_NAME}"
                        }
                    )
                }
            }.onFailure {
                showToast("Could not save QR text file")
            }
        }
    }

    fun openQrLogDialog() {
        viewModelScope.launch {
            val content = repository.readQrScansTextFile()
            _uiState.update { it.copy(qrLogText = content, showQrLogDialog = true) }
        }
    }

    fun dismissQrLogDialog() {
        _uiState.update { it.copy(showQrLogDialog = false) }
    }

    fun saveQrLogToDevice() {
        if (_uiState.value.qrLogText.isBlank()) {
            showToast("No QR details saved yet")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.exportQrScansTextToCache()
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        saveFileRequest = SaveFileRequest(
                            file = file,
                            suggestedName = QrTextLogFormatter.LOG_FILE_NAME,
                            mimeType = "text/plain"
                        )
                    )
                }
            }.onFailure {
                showToast("Could not export QR text file")
            }
        }
    }

    fun shareQrLogFile() {
        if (_uiState.value.qrLogText.isBlank()) {
            showToast("No QR details saved yet")
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.exportQrScansTextToCache()
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(shareImagesRequest = ShareImagesRequest(listOf(file), "text/plain"))
                }
            }.onFailure {
                showToast("Could not share QR text file")
            }
        }
    }

    fun clearQrLog() {
        viewModelScope.launch {
            runCatching {
                repository.clearQrScansTextFile()
            }.onSuccess {
                _uiState.update { it.copy(qrLogText = "", toastMessage = "QR text file cleared") }
            }.onFailure {
                showToast("Could not clear QR text file")
            }
        }
    }

    fun onCameraCaptured(
        file: File,
        keepCameraOpen: Boolean = true,
        overrideFilter: EnhancementFilter? = null
    ) {
        viewModelScope.launch {
            if (!keepCameraOpen) _uiState.update { it.copy(busyMessage = "Processing scan…") }
            val settings = _uiState.value.appSettings
            val startNewDocNow = _uiState.value.cameraCreatesNewDoc && _uiState.value.cameraSessionCount == 0
            if (startNewDocNow) {
                createNewActiveDocumentInternal(
                    DocumentLibraryCodec.defaultScanTitle(System.currentTimeMillis(), settings.namingDatePattern)
                )
            } else {
                ensureActiveDocument()
            }
            val pageId = nextPageId++
            val chosenFilter = overrideFilter ?: settings.defaultFilter
            val page = repository.importFromFile(file, pageId, "Camera scan $pageId", chosenFilter)
            if (page != null) {
                if (_uiState.value.showInAppCamera) {
                    sessionCapturedPageIds.add(page.id)
                }
                _uiState.update { state ->
                    state.copy(
                        pages = state.pages + page,
                        selectedPageId = page.id,
                        cameraSessionCount = if (state.showInAppCamera) state.cameraSessionCount + 1 else 0,
                        busyMessage = null,
                        toastMessage = if (keepCameraOpen && state.showInAppCamera) null else "Scan added"
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                }
                scheduleLibrarySave()
            } else {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not read captured photo") }
            }
        }
    }

    fun addSamplePage(createNewDoc: Boolean = false) {
        viewModelScope.launch {
            if (createNewDoc) createNewActiveDocumentInternal("Sample document") else ensureActiveDocument("Sample document")
            val page = repository.createSamplePage(nextPageId++)
            _uiState.update { state ->
                val shouldOpenPages = createNewDoc || state.activeTab == StudioTab.DOCS
                state.copy(
                    pages = state.pages + page,
                    selectedPageId = page.id,
                    activeTab = if (shouldOpenPages) StudioTab.PAGES else state.activeTab,
                    toastMessage = "Sample document added"
                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            scheduleLibrarySave()
        }
    }

    fun movePage(id: Long, delta: Int) {
        _uiState.update { state ->
            val idx = state.pages.indexOfFirst { it.id == id }
            val target = idx + delta
            if (idx < 0 || target !in state.pages.indices) return@update state
            val mutable = state.pages.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(target, item)
            state.copy(pages = mutable).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun duplicatePage(id: Long) {
        val page = _uiState.value.pages.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val copy = repository.copyPageForDuplicateOrMove(page, nextPageId++, "${page.name} (Copy)")
            _uiState.update { state ->
                val idx = state.pages.indexOfFirst { it.id == id }.coerceAtLeast(0)
                val mutable = state.pages.toMutableList()
                mutable.add((idx + 1).coerceAtMost(mutable.size), copy)
                state.copy(pages = mutable, selectedPageId = copy.id, toastMessage = "Page duplicated")
                    .withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            scheduleLibrarySave()
        }
    }

    fun deletePage(id: Long) {
        bulkDeletePages(setOf(id))
    }

    fun bulkDeletePages(pageIds: Set<Long>) {
        if (pageIds.isEmpty()) return
        val targets = _uiState.value.pages.filter { it.id in pageIds }
        if (targets.isEmpty()) return
        viewModelScope.launch { targets.forEach { repository.deletePageFiles(it) } }
        pageIds.forEach {
            undoStacks.remove(it)
            redoStacks.remove(it)
        }
        _uiState.update { state ->
            val firstIdx = state.pages.indexOfFirst { it.id in pageIds }.coerceAtLeast(0)
            val remaining = state.pages.filterNot { it.id in pageIds }
            val nextSel = if (state.selectedPageId != null && state.selectedPageId in pageIds) {
                remaining.getOrNull(firstIdx.coerceAtMost(remaining.lastIndex))?.id
            } else {
                state.selectedPageId
            }
            state.copy(
                pages = remaining,
                selectedPageId = nextSel,
                excludedExportPageIds = state.excludedExportPageIds - pageIds,
                canUndoPageEdit = nextSel != null && undoStacks[nextSel]?.isNotEmpty() == true,
                canRedoPageEdit = nextSel != null && redoStacks[nextSel]?.isNotEmpty() == true,
                toastMessage = if (targets.size == 1) "Page removed" else "${targets.size} page(s) removed"
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun requestClearAll() {
        if (_uiState.value.pages.isNotEmpty()) _uiState.update { it.copy(showClearConfirm = true) }
    }

    fun dismissClearConfirm() = _uiState.update { it.copy(showClearConfirm = false) }

    fun confirmClearAll() {
        val currentPages = _uiState.value.pages
        viewModelScope.launch { repository.clearAllPages(currentPages) }
        undoStacks.clear()
        redoStacks.clear()
        _uiState.update {
            it.copy(
                pages = emptyList(),
                selectedPageId = null,
                excludedExportPageIds = emptySet(),
                showClearConfirm = false,
                canUndoPageEdit = false,
                canRedoPageEdit = false,
                lastExport = null,
                exportStatus = "",
                toastMessage = "All pages cleared"
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    private var pendingEditCheckpoint: Pair<Long, DocumentPage>? = null
    private var activeTextCheckpointKey: String? = null

    private fun pushUndoSnapshot(selId: Long, before: DocumentPage) {
        val stack = undoStacks.getOrPut(selId) { ArrayDeque() }
        if (stack.size >= 40) stack.removeFirst()
        stack.addLast(before)
        redoStacks[selId]?.clear()
    }

    fun commitEditCheckpoint() {
        val pending = pendingEditCheckpoint ?: return
        pendingEditCheckpoint = null
        activeTextCheckpointKey = null
        val (selId, before) = pending
        _uiState.update { state ->
            val current = state.pages.firstOrNull { it.id == selId } ?: return@update state
            if (current != before) {
                pushUndoSnapshot(selId, before)
                state.copy(
                    canUndoPageEdit = undoStacks[selId]?.isNotEmpty() == true,
                    canRedoPageEdit = redoStacks[selId]?.isNotEmpty() == true
                )
            } else {
                state
            }
        }
    }

    private fun updateSelected(
        recordHistory: Boolean = false,
        checkpointKey: String? = null,
        transform: (DocumentPage) -> DocumentPage
    ) {
        if (recordHistory) {
            commitEditCheckpoint()
        } else if (checkpointKey != null && activeTextCheckpointKey != checkpointKey) {
            commitEditCheckpoint()
        }
        _uiState.update { state ->
            val selId = state.selectedPageId ?: return@update state
            val before = state.pages.firstOrNull { it.id == selId } ?: return@update state
            val after = transform(before)
            if (after == before) return@update state
            if (recordHistory) {
                pushUndoSnapshot(selId, before)
            } else if (checkpointKey != null && pendingEditCheckpoint == null) {
                pendingEditCheckpoint = selId to before
                activeTextCheckpointKey = checkpointKey
            }
            val updated = state.pages.map { if (it.id == selId) after else it }
            state.copy(
                pages = updated,
                canUndoPageEdit = undoStacks[selId]?.isNotEmpty() == true || pendingEditCheckpoint?.first == selId,
                canRedoPageEdit = if (pendingEditCheckpoint?.first == selId) false else redoStacks[selId]?.isNotEmpty() == true
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun undoSelectedPageEdit() {
        commitEditCheckpoint()
        val selId = _uiState.value.selectedPageId ?: return
        val stack = undoStacks[selId] ?: return
        if (stack.isEmpty()) return
        val prev = stack.removeLast()
        _uiState.update { state ->
            val current = state.pages.firstOrNull { it.id == selId } ?: return@update state
            val redoStack = redoStacks.getOrPut(selId) { ArrayDeque() }
            if (redoStack.size >= 40) redoStack.removeFirst()
            redoStack.addLast(current)
            val updated = state.pages.map { if (it.id == selId) prev else it }
            state.copy(
                pages = updated,
                canUndoPageEdit = stack.isNotEmpty(),
                canRedoPageEdit = redoStack.isNotEmpty(),
                toastMessage = "Undid last edit"
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun redoSelectedPageEdit() {
        commitEditCheckpoint()
        val selId = _uiState.value.selectedPageId ?: return
        val stack = redoStacks[selId] ?: return
        if (stack.isEmpty()) return
        val next = stack.removeLast()
        _uiState.update { state ->
            val current = state.pages.firstOrNull { it.id == selId } ?: return@update state
            val undoStack = undoStacks.getOrPut(selId) { ArrayDeque() }
            if (undoStack.size >= 40) undoStack.removeFirst()
            undoStack.addLast(current)
            val updated = state.pages.map { if (it.id == selId) next else it }
            state.copy(
                pages = updated,
                canUndoPageEdit = undoStack.isNotEmpty(),
                canRedoPageEdit = stack.isNotEmpty(),
                toastMessage = "Redid edit"
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun updatePageName(name: String) = updateSelected(checkpointKey = "name") { it.copy(name = name) }
    fun updatePageBookmarkTitle(title: String) = updateSelected(checkpointKey = "bookmark") { it.copy(bookmarkTitle = title.take(80)) }
    fun updateFilter(filter: EnhancementFilter) = updateSelected(recordHistory = true) { it.copy(filter = filter) }
    fun updateContrast(contrast: Int) = updateSelected(checkpointKey = "contrast") { it.copy(contrast = contrast.coerceIn(70, 170)) }
    fun updateBrightness(brightness: Int) = updateSelected(checkpointKey = "bright") { it.copy(bright = brightness.coerceIn(70, 140)) }
    fun updateSaturation(saturation: Int) = updateSelected(checkpointKey = "saturation") { it.copy(saturation = saturation.coerceIn(0, 180)) }
    fun updateSharpness(sharpness: Int) = updateSelected(checkpointKey = "sharpness") { it.copy(sharpness = sharpness.coerceIn(0, 100)) }
    fun updateAntiGlare(enabled: Boolean) = updateSelected(recordHistory = true) { it.copy(antiGlare = enabled) }
    fun updateAutoWhiteBalance(enabled: Boolean) = updateSelected(recordHistory = true) { it.copy(autoWhiteBalance = enabled) }
    fun updateBwThreshold(threshold: Int) = updateSelected(checkpointKey = "bw") { it.copy(bwThreshold = threshold.coerceIn(60, 220)) }
    fun rotateSelectedPage() = updateSelected(recordHistory = true) { it.copy(rot = (it.rot + 90) % 360) }
    fun updatePageText(text: String) = updateSelected(checkpointKey = "text") { it.copy(text = text) }

    fun updateOcrLanguage(language: OcrLanguage) {
        updateAppSettings(_uiState.value.appSettings.copy(ocrLanguage = language))
    }

    fun toggleOcrHandwritingMode() {
        val next = !_uiState.value.appSettings.ocrHandwritingMode
        updateAppSettings(_uiState.value.appSettings.copy(ocrHandwritingMode = next))
        showToast(if (next) "Handwriting+ OCR enabled (offline)" else "Standard OCR enabled")
    }

    /** Resets the selected page's enhancement settings back to app defaults (supports Undo). */
    fun resetSelectedPageToDefault() {
        val defFilter = _uiState.value.appSettings.defaultFilter
        updateSelected(recordHistory = true) { page ->
            page.copy(
                filter = defFilter,
                contrast = 100,
                bright = 100,
                saturation = 100,
                sharpness = 0,
                antiGlare = false,
                autoWhiteBalance = false,
                bwThreshold = 140
            )
        }
        showToast("Page reset to default (${defFilter.label})")
    }

    /** Applies the selected page's filter, contrast, brightness, saturation, sharpness, anti-glare, AWB & B&W threshold to every page. */
    fun applyEnhancementToAllPages() {
        val src = _uiState.value.selectedPage ?: return
        _uiState.update { state ->
            val updated = state.pages.map {
                it.copy(
                    filter = src.filter,
                    contrast = src.contrast,
                    bright = src.bright,
                    saturation = src.saturation,
                    sharpness = src.sharpness,
                    antiGlare = src.antiGlare,
                    autoWhiteBalance = src.autoWhiteBalance,
                    bwThreshold = src.bwThreshold
                )
            }
            state.copy(
                pages = updated,
                toastMessage = "Applied ${src.filter.label} settings to all ${updated.size} page(s)"
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun runOcrOnSelected() {
        val page = _uiState.value.selectedPage ?: return
        if (_uiState.value.ocrBusy) return
        val lang = _uiState.value.appSettings.ocrLanguage
        val handwriting = _uiState.value.appSettings.ocrHandwritingMode
        val sigMap = _uiState.value.signaturesMap
        val modeTag = if (handwriting) " · Handwriting+" else ""
        viewModelScope.launch {
            _uiState.update { it.copy(ocrBusy = true, ocrStatus = "Reading text offline (${lang.label}$modeTag)…") }
            runCatching {
                val bitmap = repository.loadEnhancedBitmap(page, maxSide = 1800, signatures = sigMap)
                    ?: error("Could not load page image")
                try {
                    OcrEngine.recognizeWithBoxes(bitmap, language = lang, handwritingMode = handwriting)
                } finally {
                    bitmap.recycle()
                }
            }.onSuccess { result ->
                val text = result.text
                ocrLineBoxesByPage[page.id] = result.lines
                persistOcrBoxesAsync()
                val note = result.fallbackNote
                var classifyHint = ""
                val autoClassify = _uiState.value.appSettings.smartAutoClassify
                val suggestion = if (autoClassify && text.isNotBlank()) SmartClassifier.classify(text) else null
                _uiState.update { state ->
                    val updated = state.pages.map { if (it.id == page.id) it.copy(text = text) else it }
                    val synced = state.copy(pages = updated).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    val docsAfterClassify = if (suggestion != null) {
                        synced.documents.map { doc ->
                            if (doc.id == synced.activeDocumentId) {
                                val nextFolder = doc.folderId ?: suggestion.suggestedFolderId?.takeIf { fid ->
                                    state.folders.any { it.id == fid }
                                }
                                val nextTags = if (doc.tags.any { it.equals(suggestion.suggestedTag, true) }) {
                                    doc.tags
                                } else {
                                    doc.tags + suggestion.suggestedTag
                                }
                                classifyHint = if (suggestion.suggestVaultLock && !doc.isLocked) {
                                    " · Tagged #${suggestion.suggestedTag} (consider Vault Lock)"
                                } else {
                                    " · Tagged #${suggestion.suggestedTag}"
                                }
                                doc.copy(folderId = nextFolder, tags = nextTags)
                            } else {
                                doc
                            }
                        }
                    } else {
                        synced.documents
                    }
                    val statusMsg = when {
                        note != null -> note
                        text.isNotBlank() -> "Text recognized offline (${lang.label}$modeTag)$classifyHint. Review before exporting."
                        else -> "No readable text detected."
                    }
                    synced.copy(
                        documents = docsAfterClassify,
                        ocrBusy = false,
                        ocrStatus = statusMsg,
                        toastMessage = note ?: if (text.isNotBlank()) "OCR completed$classifyHint" else "No text detected"
                    )
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        ocrBusy = false,
                        ocrStatus = "OCR unavailable: ${err.message ?: "unexpected error"}",
                        toastMessage = "OCR failed"
                    )
                }
            }
        }
    }

    fun runOcrOnAllPages() {
        val snap = _uiState.value
        if (snap.ocrBusy || snap.pages.isEmpty()) return
        val pagesSnapshot = snap.pages
        val lang = snap.appSettings.ocrLanguage
        val handwriting = snap.appSettings.ocrHandwritingMode
        val sigMap = snap.signaturesMap
        val modeTag = if (handwriting) " · Handwriting+" else ""
        viewModelScope.launch {
            _uiState.update {
                it.copy(ocrBusy = true, ocrStatus = "Batch OCR 1 / ${pagesSnapshot.size} (${lang.label}$modeTag)…")
            }
            val results = mutableMapOf<Long, String>()
            var fallbackNote: String? = null
            var readableCount = 0
            pagesSnapshot.forEachIndexed { idx, p ->
                _uiState.update {
                    it.copy(ocrStatus = "Batch OCR ${idx + 1} / ${pagesSnapshot.size} (${lang.label}$modeTag)…")
                }
                val res = runCatching {
                    val bitmap = repository.loadEnhancedBitmap(p, maxSide = 1600, signatures = sigMap)
                        ?: return@runCatching null
                    try {
                        OcrEngine.recognizeWithBoxes(bitmap, language = lang, handwritingMode = handwriting)
                    } finally {
                        bitmap.recycle()
                    }
                }.getOrNull()
                if (res != null) {
                    ocrLineBoxesByPage[p.id] = res.lines
                    persistOcrBoxesAsync()
                    if (res.fallbackNote != null) fallbackNote = res.fallbackNote
                    if (res.text.isNotBlank()) readableCount++
                    results[p.id] = res.text
                } else {
                    results[p.id] = ""
                }
            }
            _uiState.update { state ->
                val updated = state.pages.map { p ->
                    val newText = results[p.id]
                    if (newText != null) p.copy(text = newText) else p
                }
                state.copy(
                    pages = updated,
                    ocrBusy = false,
                    ocrStatus = fallbackNote
                        ?: "Batch OCR done: text found on $readableCount / ${pagesSnapshot.size} page(s) (${lang.label}$modeTag).",
                    toastMessage = fallbackNote ?: "OCR completed ($readableCount/${pagesSnapshot.size} pages)"
                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            scheduleLibrarySave()
        }
    }

    fun applySuggestedDocTitle(newTitle: String) {
        val docId = _uiState.value.activeDocumentId ?: return
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        confirmRenameDocument(docId, clean)
    }

    // --- Non-Destructive Crop & Post-Scan Review Queue ---

    private fun detectQuadOnBitmap(bitmap: Bitmap): QuadDetectionResult {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h).coerceAtLeast(1)
        val scale = minOf(1.0, 420.0 / longest)
        val targetW = (w * scale).toInt().coerceAtLeast(24).coerceAtMost(w)
        val targetH = (h * scale).toInt().coerceAtLeast(24).coerceAtMost(h)
        val small = if (targetW == w && targetH == h) bitmap else Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val pixels = IntArray(targetW * targetH)
        small.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        if (small !== bitmap) small.recycle()
        val result = GeometryProcessor.detectDocumentQuad(
            pixels,
            targetW,
            targetH,
            sensitivity = _uiState.value.appSettings.cropSensitivity
        )
        val sx = w.toDouble() / targetW
        val sy = h.toDouble() / targetH
        val scaledQuad = result.quad.map {
            PointD(
                (it.x * sx).coerceIn(0.0, w.toDouble()),
                (it.y * sy).coerceIn(0.0, h.toDouble())
            )
        }
        return result.copy(quad = scaledQuad)
    }

    private fun findPageByIdIncludingIdCard(pageId: Long): DocumentPage? {
        val snap = _uiState.value
        snap.pages.firstOrNull { it.id == pageId }?.let { return it }
        val studio = snap.idCardStudio ?: return null
        return when (pageId) {
            studio.frontPage.id -> studio.frontPage
            studio.backPage?.id -> studio.backPage
            else -> null
        }
    }

    private fun isIdCardTempPage(pageId: Long): Boolean {
        val studio = _uiState.value.idCardStudio ?: return false
        return pageId == studio.frontPage.id || pageId == studio.backPage?.id
    }

    fun openCropQueue(pageIds: List<Long>, useIdCardDefaultQuad: Boolean = false) {
        if (pageIds.isEmpty()) return
        cropQueueIds = pageIds
        cropQueuePos = 0
        openCropForPageId(pageIds[0], autoDetect = true, queueIndex = 0, queueTotal = pageIds.size, useIdCardDefaultQuad = useIdCardDefaultQuad)
    }

    fun openCropModal(autoDetect: Boolean) {
        val page = _uiState.value.selectedPage ?: return
        cropQueueIds = emptyList()
        cropQueuePos = 0
        openCropForPageId(page.id, autoDetect = autoDetect, queueIndex = 0, queueTotal = 1, useIdCardDefaultQuad = false)
    }

    private fun openCropForPageId(
        pageId: Long,
        autoDetect: Boolean,
        queueIndex: Int,
        queueTotal: Int,
        useIdCardDefaultQuad: Boolean
    ) {
        val page = findPageByIdIncludingIdCard(pageId) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = if (autoDetect) "Detecting edges…" else "Opening crop editor…") }
            val bmp = repository.loadCropSourceBitmap(page, maxSide = 2200)
            if (bmp == null) {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not load page for cropping") }
                return@launch
            }
            val quad = when {
                useIdCardDefaultQuad && !autoDetect -> IdCardLayoutEngine.defaultIdCardQuad(bmp.width.toDouble(), bmp.height.toDouble())
                useIdCardDefaultQuad -> {
                    val detected = detectQuadOnBitmap(bmp)
                    if (detected.foundDocument && GeometryProcessor.isValidConvexQuad(detected.quad)) {
                        detected.quad
                    } else {
                        IdCardLayoutEngine.defaultIdCardQuad(bmp.width.toDouble(), bmp.height.toDouble())
                    }
                }
                autoDetect -> detectQuadOnBitmap(bmp).quad
                else -> GeometryProcessor.defaultQuad(bmp.width.toDouble(), bmp.height.toDouble())
            }
            _uiState.update {
                it.copy(
                    busyMessage = null,
                    selectedPageId = if (isIdCardTempPage(page.id)) it.selectedPageId else page.id,
                    cropDialog = CropDialogState(
                        page = page,
                        bitmap = bmp,
                        quad = quad,
                        queueIndex = queueIndex,
                        queueTotal = queueTotal
                    )
                )
            }
        }
    }

    fun updateCropQuad(quad: List<PointD>) {
        _uiState.update { state ->
            val dialog = state.cropDialog ?: return@update state
            state.copy(cropDialog = dialog.copy(quad = quad))
        }
    }

    fun resetCropCorners() {
        _uiState.update { state ->
            val dialog = state.cropDialog ?: return@update state
            val quad = if (isIdCardTempPage(dialog.page.id)) {
                IdCardLayoutEngine.defaultIdCardQuad(dialog.bitmap.width.toDouble(), dialog.bitmap.height.toDouble())
            } else {
                GeometryProcessor.defaultQuad(dialog.bitmap.width.toDouble(), dialog.bitmap.height.toDouble())
            }
            state.copy(cropDialog = dialog.copy(quad = quad))
        }
    }

    fun setFullFrameCrop() {
        _uiState.update { state ->
            val dialog = state.cropDialog ?: return@update state
            state.copy(
                cropDialog = dialog.copy(
                    quad = GeometryProcessor.fullFrameQuad(dialog.bitmap.width.toDouble(), dialog.bitmap.height.toDouble())
                )
            )
        }
    }

    fun rotateCropDialog90() {
        val dialog = _uiState.value.cropDialog ?: return
        val oldW = dialog.bitmap.width.toDouble()
        val oldH = dialog.bitmap.height.toDouble()
        val matrix = Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(dialog.bitmap, 0, 0, dialog.bitmap.width, dialog.bitmap.height, matrix, true)
        val rotatedQuad = GeometryProcessor.rotateQuad90Clockwise(dialog.quad, oldW, oldH)
        _uiState.update { state ->
            state.copy(
                cropDialog = dialog.copy(
                    bitmap = rotated,
                    quad = rotatedQuad,
                    pendingRotation = (dialog.pendingRotation + 90) % 360
                )
            )
        }
    }

    fun suggestCropCorners() {
        val dialog = _uiState.value.cropDialog ?: return
        viewModelScope.launch {
            val result = detectQuadOnBitmap(dialog.bitmap)
            _uiState.update { state ->
                val cur = state.cropDialog ?: return@update state
                val msg = if (result.foundDocument) "Corners detected" else "No clear page border — adjust manually"
                state.copy(cropDialog = cur.copy(quad = result.quad), toastMessage = msg)
            }
        }
    }

    fun skipCropInQueue() {
        if (cropQueuePos + 1 < cropQueueIds.size) {
            cropQueuePos++
            val nextId = cropQueueIds[cropQueuePos]
            openCropForPageId(nextId, autoDetect = true, queueIndex = cropQueuePos, queueTotal = cropQueueIds.size, useIdCardDefaultQuad = isIdCardTempPage(nextId))
        } else {
            cropQueueIds = emptyList()
            _uiState.update { it.copy(cropDialog = null) }
        }
    }

    fun autoCropRemainingInQueue() {
        val currentDialog = _uiState.value.cropDialog ?: return
        if (currentDialog.applying || cropQueueIds.isEmpty()) return
        val remainingIds = cropQueueIds.drop(cropQueuePos)
        if (remainingIds.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(cropDialog = null, busyMessage = "Auto-cropping ${remainingIds.size} page(s)…") }
            var croppedCount = 0
            remainingIds.forEachIndexed { idx, pageId ->
                if (isIdCardTempPage(pageId)) return@forEachIndexed
                val page = _uiState.value.pages.firstOrNull { it.id == pageId } ?: return@forEachIndexed
                _uiState.update { it.copy(busyMessage = "Auto-cropping ${idx + 1} / ${remainingIds.size}…") }
                runCatching {
                    val bmp = if (pageId == currentDialog.page.id) {
                        currentDialog.bitmap
                    } else {
                        repository.loadCropSourceBitmap(page, maxSide = 2200) ?: return@runCatching
                    }
                    val quad = if (pageId == currentDialog.page.id && GeometryProcessor.isValidConvexQuad(currentDialog.quad)) {
                        currentDialog.quad
                    } else {
                        val detected = detectQuadOnBitmap(bmp)
                        if (detected.foundDocument && GeometryProcessor.isValidConvexQuad(detected.quad)) {
                            detected.quad
                        } else {
                            return@runCatching
                        }
                    }
                    val result = repository.applyPerspectiveCrop(page, bmp, quad)
                    if (pageId != currentDialog.page.id) bmp.recycle()
                    _uiState.update { state ->
                        val updated = state.pages.map { p ->
                            if (p.id == pageId) {
                                p.copy(
                                    rot = 0,
                                    widthPx = result.widthPx,
                                    heightPx = result.heightPx,
                                    revision = p.revision + 1,
                                    originalFileName = result.originalFileName,
                                    cropApplied = true
                                )
                            } else {
                                p
                            }
                        }
                        state.copy(pages = updated).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    croppedCount++
                }
            }
            cropQueueIds = emptyList()
            cropQueuePos = 0
            _uiState.update {
                it.copy(
                    busyMessage = null,
                    toastMessage = if (croppedCount > 0) "Auto-cropped $croppedCount page(s)" else "No clear page borders detected"
                )
            }
            scheduleLibrarySave()
        }
    }

    fun dismissCrop() {
        cropQueueIds = emptyList()
        _uiState.update { it.copy(cropDialog = null) }
    }

    fun applyCrop() {
        val dialog = _uiState.value.cropDialog ?: return
        if (dialog.applying) return
        if (!GeometryProcessor.isValidConvexQuad(dialog.quad)) {
            showToast("Corners must form a non-crossing quadrilateral")
            return
        }
        val idTemp = isIdCardTempPage(dialog.page.id)
        viewModelScope.launch {
            _uiState.update { state -> state.copy(cropDialog = state.cropDialog?.copy(applying = true)) }
            runCatching {
                repository.applyPerspectiveCrop(dialog.page, dialog.bitmap, dialog.quad)
            }.onSuccess { result ->
                if (idTemp) {
                    _uiState.update { state ->
                        val studio = state.idCardStudio ?: return@update state
                        val updatedFront = if (studio.frontPage.id == dialog.page.id) {
                            studio.frontPage.copy(
                                rot = 0,
                                widthPx = result.widthPx,
                                heightPx = result.heightPx,
                                revision = studio.frontPage.revision + 1,
                                originalFileName = result.originalFileName,
                                cropApplied = true
                            )
                        } else {
                            studio.frontPage
                        }
                        val updatedBack = if (studio.backPage?.id == dialog.page.id) {
                            studio.backPage.copy(
                                rot = 0,
                                widthPx = result.widthPx,
                                heightPx = result.heightPx,
                                revision = studio.backPage.revision + 1,
                                originalFileName = result.originalFileName,
                                cropApplied = true
                            )
                        } else {
                            studio.backPage
                        }
                        state.copy(idCardStudio = studio.copy(frontPage = updatedFront, backPage = updatedBack))
                    }
                } else {
                    _uiState.update { state ->
                        val updated = state.pages.map { p ->
                            if (p.id == dialog.page.id) {
                                p.copy(
                                    rot = 0,
                                    widthPx = result.widthPx,
                                    heightPx = result.heightPx,
                                    revision = p.revision + 1,
                                    originalFileName = result.originalFileName,
                                    cropApplied = true
                                )
                            } else {
                                p
                            }
                        }
                        state.copy(pages = updated).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                }

                if (cropQueuePos + 1 < cropQueueIds.size) {
                    cropQueuePos++
                    val nextId = cropQueueIds[cropQueuePos]
                    openCropForPageId(nextId, autoDetect = true, queueIndex = cropQueuePos, queueTotal = cropQueueIds.size, useIdCardDefaultQuad = isIdCardTempPage(nextId))
                } else {
                    cropQueueIds = emptyList()
                    _uiState.update {
                        it.copy(
                            cropDialog = null,
                            toastMessage = if (idTemp) "ID card side cropped" else "Crop applied (original backed up)"
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        cropDialog = state.cropDialog?.copy(applying = false),
                        toastMessage = "Could not rectify crop: ${err.message ?: "invalid geometry"}"
                    )
                }
            }
        }
    }

    fun revertSelectedPageCrop() {
        val cropPage = _uiState.value.cropDialog?.page
        val page = cropPage?.takeIf { isIdCardTempPage(it.id) } ?: _uiState.value.selectedPage ?: return
        if (page.originalFileName == null) return
        val idTemp = isIdCardTempPage(page.id)
        viewModelScope.launch {
            val restored = repository.revertCrop(page)
            if (restored != null) {
                val (w, h) = restored
                if (idTemp) {
                    _uiState.update { state ->
                        val studio = state.idCardStudio ?: return@update state
                        val updatedFront = if (studio.frontPage.id == page.id) {
                            studio.frontPage.copy(widthPx = w, heightPx = h, cropApplied = false, revision = studio.frontPage.revision + 1)
                        } else {
                            studio.frontPage
                        }
                        val updatedBack = if (studio.backPage?.id == page.id) {
                            studio.backPage.copy(widthPx = w, heightPx = h, cropApplied = false, revision = studio.backPage.revision + 1)
                        } else {
                            studio.backPage
                        }
                        state.copy(
                            idCardStudio = studio.copy(frontPage = updatedFront, backPage = updatedBack),
                            cropDialog = null,
                            toastMessage = "Reverted to original card photo"
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val updated = state.pages.map {
                            if (it.id == page.id) {
                                it.copy(widthPx = w, heightPx = h, cropApplied = false, revision = it.revision + 1)
                            } else {
                                it
                            }
                        }
                        state.copy(
                            pages = updated,
                            cropDialog = null,
                            toastMessage = "Reverted to original uncropped scan"
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                }
            } else {
                showToast("Original backup unavailable")
            }
        }
    }

    // --- Export, Image Export & Print ---

    private fun updatePdfSettings(transform: (PdfExportSettings) -> PdfExportSettings) {
        _uiState.update { state ->
            state.copy(pdfSettings = transform(state.pdfSettings))
                .withActiveSynced(touchTimestamp = false, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun updatePdfFileName(name: String) = updatePdfSettings { it.copy(fileName = name) }
    fun updatePaperSize(size: PaperSize) = updatePdfSettings { it.copy(paperSize = size) }
    fun updateOrientation(orientation: PageOrientation) = updatePdfSettings { it.copy(orientation = orientation) }
    fun updatePdfQuality(quality: Int) = updatePdfSettings { it.copy(qualityPercent = quality.coerceIn(45, 100)) }
    fun updateMargin(margin: PageMargin) = updatePdfSettings { it.copy(margin = margin) }
    fun updatePagesPerSheet(perSheet: PagesPerSheet) = updatePdfSettings { it.copy(pagesPerSheet = perSheet) }
    fun updateTargetMaxSizeKb(kb: Int) = updatePdfSettings { it.copy(targetMaxSizeKb = kb.coerceAtLeast(0)) }
    fun updateWatermarkText(text: String) = updatePdfSettings { it.copy(watermarkText = text) }
    fun updateWatermarkSignatureId(id: String?) = updatePdfSettings { it.copy(watermarkSignatureId = id) }
    fun updateWatermarkPosition(position: WatermarkPosition) = updatePdfSettings { it.copy(watermarkPosition = position) }
    fun updateWatermarkOpacity(opacity: Float) = updatePdfSettings { it.copy(watermarkOpacity = opacity.coerceIn(0.06f, 0.85f)) }
    fun updateWatermarkAngleDeg(angle: Float) = updatePdfSettings { it.copy(watermarkAngleDeg = angle.coerceIn(-90f, 90f)) }
    fun updateAddBookmarks(enabled: Boolean) = updatePdfSettings { it.copy(addBookmarks = enabled) }
    fun updateDarkReadingMode(enabled: Boolean) = updatePdfSettings { it.copy(darkReadingMode = enabled) }
    fun updateBookletMode(enabled: Boolean) = updatePdfSettings { it.copy(bookletMode = enabled) }
    fun updateHeaderText(text: String) = updatePdfSettings { it.copy(headerText = text) }
    fun updateFooterText(text: String) = updatePdfSettings { it.copy(footerText = text) }
    fun updateAddDateStamp(enabled: Boolean) = updatePdfSettings { it.copy(addDateStamp = enabled) }
    fun updateAddPageNumbers(enabled: Boolean) = updatePdfSettings { it.copy(addPageNumbers = enabled) }
    fun updateAddTextLayer(enabled: Boolean) = updatePdfSettings { it.copy(addTextLayer = enabled) }

    // --- Selective Page Export ---

    fun toggleExportPageSelection(pageId: Long) {
        _uiState.update { state ->
            val nextExcluded = if (pageId in state.excludedExportPageIds) {
                state.excludedExportPageIds - pageId
            } else {
                state.excludedExportPageIds + pageId
            }
            state.copy(
                excludedExportPageIds = nextExcluded,
                lastExport = null,
                exportStatus = ""
            )
        }
    }

    fun setExportAllPages() {
        _uiState.update { state ->
            if (state.excludedExportPageIds.isEmpty()) state
            else state.copy(excludedExportPageIds = emptySet(), lastExport = null, exportStatus = "")
        }
    }

    fun setExportNoPages() {
        _uiState.update { state ->
            state.copy(
                excludedExportPageIds = state.pages.map { it.id }.toSet(),
                lastExport = null,
                exportStatus = ""
            )
        }
    }

    fun exportOnlySelectedPages(pageIds: Set<Long>) {
        if (pageIds.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        _uiState.update { state ->
            val validSelected = pageIds.intersect(state.pages.map { it.id }.toSet())
            if (validSelected.isEmpty()) return@update state
            state.copy(
                excludedExportPageIds = DocumentLibraryCodec.computeExcludedForSelection(state.pages, validSelected),
                lastExport = null,
                exportStatus = "",
                activeTab = StudioTab.EXPORT,
                toastMessage = "Exporting ${validSelected.size} selected page(s)"
            )
        }
    }

    fun shareSelectedPagesAsPdf(pageIds: Set<Long>) {
        val snap = _uiState.value
        val docId = snap.activeDocumentId ?: return
        val targets = snap.pages.filter { it.id in pageIds }
        if (targets.isEmpty()) {
            showToast("Select at least 1 page to share")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Preparing PDF for ${targets.size} page(s)…") }
            runCatching {
                repository.exportPdf(
                    pages = targets,
                    settings = snap.pdfSettings,
                    documentId = docId,
                    signatures = snap.signaturesMap
                )
            }.onSuccess { export ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        lastExport = export,
                        sharePdfRequest = SharePdfRequest(export.absolutePath, export.fileName)
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = false)
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Share failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun applyExportPreset(preset: ExportPreset) {
        _uiState.update { state ->
            val cur = state.pdfSettings
            state.copy(
                pdfSettings = cur.copy(
                    paperSize = preset.paperSize,
                    orientation = preset.orientation,
                    qualityPercent = preset.qualityPercent,
                    targetMaxSizeKb = preset.targetMaxSizeKb,
                    margin = preset.margin,
                    addBookmarks = preset.addBookmarks ?: cur.addBookmarks,
                    addPageNumbers = preset.addPageNumbers ?: cur.addPageNumbers,
                    addTextLayer = preset.addTextLayer ?: cur.addTextLayer,
                    bookletMode = preset.bookletMode,
                    darkReadingMode = preset.darkReadingMode
                ),
                lastExport = null,
                exportStatus = "Preset applied: ${preset.label}"
            ).withActiveSynced(touchTimestamp = false, clearExportedPdf = false)
        }
        scheduleLibrarySave()
    }

    fun exportPdf(userPassword: String? = null) {
        val snap = _uiState.value
        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (snap.exportBusy) return
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(exportBusy = true, exportStatus = "Processing ${targetPages.size} page(s) locally…") }
            runCatching {
                repository.exportPdf(
                    pages = targetPages,
                    settings = snap.pdfSettings,
                    documentId = docId,
                    signatures = snap.signaturesMap,
                    userPassword = userPassword
                )
            }.onSuccess { export ->
                val kb = (export.sizeBytes / 1024.0).coerceAtLeast(1.0)
                val lockLabel = if (export.isEncrypted) " · Locked" else ""
                _uiState.update {
                    it.copy(
                        exportBusy = false,
                        lastExport = export,
                        exportStatus = "Created ${export.pageCount} sheet(s) · ${"%.0f".format(kb)} KB$lockLabel",
                        toastMessage = if (export.isEncrypted) "Password-protected PDF exported" else "PDF exported"
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = false)
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        exportBusy = false,
                        exportStatus = "Export failed: ${err.message ?: "try fewer or smaller images"}",
                        toastMessage = "PDF export failed"
                    )
                }
            }
        }
    }

    fun consumeOpenPdfRequest() = _uiState.update { it.copy(openPdfRequest = null) }

    fun exportAndPerformPdfAction(action: String) {
        val snap = _uiState.value
        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (snap.exportBusy) return
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(exportBusy = true, exportStatus = "Preparing PDF…") }
            runCatching {
                repository.exportPdf(
                    pages = targetPages,
                    settings = snap.pdfSettings,
                    documentId = docId,
                    signatures = snap.signaturesMap,
                    userPassword = null
                )
            }.onSuccess { export ->
                val kb = (export.sizeBytes / 1024.0).coerceAtLeast(1.0)
                val file = File(export.absolutePath)
                _uiState.update {
                    it.copy(
                        exportBusy = false,
                        lastExport = export,
                        exportStatus = "Created ${export.pageCount} sheet(s) · ${"%.0f".format(kb)} KB",
                        openPdfRequest = if (action == "open") SharePdfRequest(export.absolutePath, export.fileName) else it.openPdfRequest,
                        sharePdfRequest = if (action == "share") SharePdfRequest(export.absolutePath, export.fileName) else it.sharePdfRequest,
                        saveFileRequest = if (action == "save" && file.exists()) SaveFileRequest(file, export.fileName, "application/pdf") else it.saveFileRequest
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = false)
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        exportBusy = false,
                        exportStatus = "Export failed: ${err.message ?: "try fewer or smaller images"}",
                        toastMessage = "PDF export failed"
                    )
                }
            }
        }
    }

    fun exportImagesAndShare(format: ExportImageFormat) {
        val snap = _uiState.value
        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Exporting ${format.label} images…") }
            runCatching {
                repository.exportPagesAsImages(
                    pages = targetPages,
                    format = format,
                    qualityPercent = snap.pdfSettings.qualityPercent,
                    baseName = snap.pdfSettings.fileName,
                    documentId = docId,
                    signatures = snap.signaturesMap,
                    watermarkText = snap.pdfSettings.watermarkText
                )
            }.onSuccess { files ->
                _uiState.update {
                    it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(files, format.mimeType))
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Image export failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun exportLongImageAndShare() {
        val snap = _uiState.value
        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Stitching long image…") }
            runCatching {
                repository.exportLongScrollingImage(
                    pages = targetPages,
                    baseName = snap.pdfSettings.fileName,
                    documentId = docId,
                    signatures = snap.signaturesMap,
                    watermarkText = snap.pdfSettings.watermarkText
                )
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), "image/jpeg"))
                }
            }.onFailure { err ->
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Long image failed: ${err.message ?: "error"}") }
            }
        }
    }

    fun exportDocxAndShare() {
        val snap = _uiState.value
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        val title = snap.activeDocument?.title ?: "PaperSnap Scan"
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Building Word (.docx)…") }
            runCatching {
                val bytes = OoxmlExporter.exportDocx(title, targetPages.map { it.name to it.text })
                repository.exportBytesToCache("${sanitizeFileName(snap.pdfSettings.fileName)}.docx", bytes)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        shareImagesRequest = ShareImagesRequest(
                            listOf(file),
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "DOCX export failed") }
            }
        }
    }

    fun exportXlsxAndShare() {
        val snap = _uiState.value
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        val title = snap.activeDocument?.title ?: "Scan"
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Building Excel (.xlsx)…") }
            runCatching {
                val rows = OoxmlExporter.textToTableRows(targetPages.map { it.name to it.text })
                val bytes = OoxmlExporter.exportXlsx(title, rows)
                repository.exportBytesToCache("${sanitizeFileName(snap.pdfSettings.fileName)}.xlsx", bytes)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        shareImagesRequest = ShareImagesRequest(
                            listOf(file),
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "XLSX export failed") }
            }
        }
    }

    fun exportReceiptsCsvAndShare() {
        val docs = _uiState.value.documents.filter { !it.isTrashed && !it.isLocked }
        if (docs.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Exporting expense CSV…") }
            runCatching {
                val receipts = docs.mapNotNull { doc ->
                    val combined = doc.pages.joinToString("\n") { it.text }.trim()
                    if (combined.isBlank()) null else ReceiptExtractor.extract(combined, doc.title)
                }
                val csv = ReceiptExtractor.toCsv(
                    if (receipts.isNotEmpty()) receipts else listOf(ReceiptExtractor.extract("", "No OCR receipts yet"))
                )
                repository.exportBytesToCache("papersnap-receipts.csv", csv.toByteArray(Charsets.UTF_8))
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), "text/csv"))
                }
            }.onFailure {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "CSV export failed") }
            }
        }
    }

    fun openExportSheet(
        initialFormat: ExportFormat = ExportFormat.PDF,
        mode: ExportSheetMode = ExportSheetMode.EXPORT_OR_SHARE
    ) {
        _uiState.update { it.copy(exportSheetFormat = initialFormat, exportSheetMode = mode) }
    }

    fun dismissExportSheet() {
        _uiState.update { it.copy(exportSheetFormat = null) }
    }

    fun consumeSaveFileRequest() {
        _uiState.update { it.copy(saveFileRequest = null) }
    }

    fun consumeSaveMultipleFilesRequest() {
        _uiState.update { it.copy(saveMultipleFilesRequest = null) }
    }

    fun performExportAction(format: ExportFormat, saveToDevice: Boolean, userPassword: String? = null) {
        val snap = _uiState.value
        val updatedSettings = snap.appSettings.copy(lastExportFormat = format)
        _uiState.update { it.copy(exportSheetFormat = null, appSettings = updatedSettings) }
        if (updatedSettings != snap.appSettings) {
            viewModelScope.launch { repository.saveSettings(updatedSettings) }
        }

        if (format == ExportFormat.CSV) {
            val docs = snap.documents.filter { !it.isTrashed && !it.isLocked }
            if (docs.isEmpty()) {
                showToast("No documents available for CSV export")
                return
            }
            viewModelScope.launch {
                _uiState.update { it.copy(busyMessage = "Exporting expense CSV…") }
                runCatching {
                    val receipts = docs.mapNotNull { doc ->
                        val combined = doc.pages.joinToString("\n") { it.text }.trim()
                        if (combined.isBlank()) null else ReceiptExtractor.extract(combined, doc.title)
                    }
                    val csv = ReceiptExtractor.toCsv(
                        if (receipts.isNotEmpty()) receipts else listOf(ReceiptExtractor.extract("", "No OCR receipts yet"))
                    )
                    repository.exportBytesToCache("papersnap-receipts.csv", csv.toByteArray(Charsets.UTF_8))
                }.onSuccess { file ->
                    _uiState.update {
                        if (saveToDevice) {
                            it.copy(busyMessage = null, saveFileRequest = SaveFileRequest(file, file.name, format.mimeType))
                        } else {
                            it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), format.mimeType))
                        }
                    }
                }.onFailure {
                    _uiState.update { it.copy(busyMessage = null, toastMessage = "CSV export failed") }
                }
            }
            return
        }

        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to export")
            return
        }
        val title = snap.activeDocument?.title ?: "PaperSnap Scan"

        when (format) {
            ExportFormat.PDF, ExportFormat.LOCKED_PDF -> {
                if (snap.exportBusy) return
                val pw = if (format == ExportFormat.LOCKED_PDF) userPassword else null
                viewModelScope.launch {
                    _uiState.update { it.copy(exportBusy = true, exportStatus = "Processing ${targetPages.size} page(s) locally…") }
                    runCatching {
                        repository.exportPdf(
                            pages = targetPages,
                            settings = snap.pdfSettings,
                            documentId = docId,
                            signatures = snap.signaturesMap,
                            userPassword = pw
                        )
                    }.onSuccess { export ->
                        val kb = (export.sizeBytes / 1024.0).coerceAtLeast(1.0)
                        val lockLabel = if (export.isEncrypted) " · Locked" else ""
                        val pdfFile = File(export.absolutePath)
                        _uiState.update {
                            it.copy(
                                exportBusy = false,
                                lastExport = export,
                                exportStatus = "Created ${export.pageCount} sheet(s) · ${"%.0f".format(kb)} KB$lockLabel",
                                toastMessage = if (export.isEncrypted) "Password-protected PDF ready" else "PDF ready",
                                saveFileRequest = if (saveToDevice) {
                                    SaveFileRequest(pdfFile, export.fileName, format.mimeType)
                                } else {
                                    it.saveFileRequest
                                },
                                sharePdfRequest = if (!saveToDevice) {
                                    SharePdfRequest(export.absolutePath, export.fileName)
                                } else {
                                    it.sharePdfRequest
                                }
                            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = false)
                        }
                        scheduleLibrarySave()
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                exportBusy = false,
                                exportStatus = "Export failed: ${err.message ?: "try fewer or smaller images"}",
                                toastMessage = "PDF export failed"
                            )
                        }
                    }
                }
            }

            ExportFormat.JPEG, ExportFormat.PNG -> {
                val imgFormat = if (format == ExportFormat.PNG) ExportImageFormat.PNG else ExportImageFormat.JPEG
                viewModelScope.launch {
                    _uiState.update { it.copy(busyMessage = "Exporting ${imgFormat.label} images…") }
                    runCatching {
                        repository.exportPagesAsImages(
                            pages = targetPages,
                            format = imgFormat,
                            qualityPercent = snap.pdfSettings.qualityPercent,
                            baseName = snap.pdfSettings.fileName,
                            documentId = docId,
                            signatures = snap.signaturesMap,
                            watermarkText = snap.pdfSettings.watermarkText
                        )
                    }.onSuccess { files ->
                        _uiState.update {
                            when {
                                saveToDevice && files.size == 1 -> it.copy(
                                    busyMessage = null,
                                    saveFileRequest = SaveFileRequest(files.first(), files.first().name, format.mimeType)
                                )
                                saveToDevice && files.size > 1 -> it.copy(
                                    busyMessage = null,
                                    saveMultipleFilesRequest = SaveMultipleFilesRequest(files, format.mimeType)
                                )
                                else -> it.copy(
                                    busyMessage = null,
                                    shareImagesRequest = ShareImagesRequest(files, format.mimeType)
                                )
                            }
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(busyMessage = null, toastMessage = "Image export failed: ${err.message ?: "error"}")
                        }
                    }
                }
            }

            ExportFormat.LONG_IMAGE -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(busyMessage = "Stitching long image…") }
                    runCatching {
                        repository.exportLongScrollingImage(
                            pages = targetPages,
                            baseName = snap.pdfSettings.fileName,
                            documentId = docId,
                            signatures = snap.signaturesMap,
                            watermarkText = snap.pdfSettings.watermarkText
                        )
                    }.onSuccess { file ->
                        _uiState.update {
                            if (saveToDevice) {
                                it.copy(busyMessage = null, saveFileRequest = SaveFileRequest(file, file.name, format.mimeType))
                            } else {
                                it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), format.mimeType))
                            }
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(busyMessage = null, toastMessage = "Long image failed: ${err.message ?: "error"}")
                        }
                    }
                }
            }

            ExportFormat.DOCX -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(busyMessage = "Building Word (.docx)…") }
                    runCatching {
                        val bytes = OoxmlExporter.exportDocx(title, targetPages.map { it.name to it.text })
                        repository.exportBytesToCache("${sanitizeFileName(snap.pdfSettings.fileName)}.docx", bytes)
                    }.onSuccess { file ->
                        _uiState.update {
                            if (saveToDevice) {
                                it.copy(busyMessage = null, saveFileRequest = SaveFileRequest(file, file.name, format.mimeType))
                            } else {
                                it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), format.mimeType))
                            }
                        }
                    }.onFailure {
                        _uiState.update { it.copy(busyMessage = null, toastMessage = "DOCX export failed") }
                    }
                }
            }

            ExportFormat.XLSX -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(busyMessage = "Building Excel (.xlsx)…") }
                    runCatching {
                        val rows = OoxmlExporter.textToTableRows(targetPages.map { it.name to it.text })
                        val bytes = OoxmlExporter.exportXlsx(title, rows)
                        repository.exportBytesToCache("${sanitizeFileName(snap.pdfSettings.fileName)}.xlsx", bytes)
                    }.onSuccess { file ->
                        _uiState.update {
                            if (saveToDevice) {
                                it.copy(busyMessage = null, saveFileRequest = SaveFileRequest(file, file.name, format.mimeType))
                            } else {
                                it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), format.mimeType))
                            }
                        }
                    }.onFailure {
                        _uiState.update { it.copy(busyMessage = null, toastMessage = "XLSX export failed") }
                    }
                }
            }

            ExportFormat.TXT, ExportFormat.MD -> {
                val asMd = format == ExportFormat.MD
                viewModelScope.launch {
                    _uiState.update { it.copy(busyMessage = if (asMd) "Exporting Markdown…" else "Exporting Text…") }
                    runCatching {
                        repository.exportDocumentTextFile(title, targetPages, asMarkdown = asMd)
                    }.onSuccess { file ->
                        _uiState.update {
                            if (saveToDevice) {
                                it.copy(busyMessage = null, saveFileRequest = SaveFileRequest(file, file.name, format.mimeType))
                            } else {
                                it.copy(busyMessage = null, shareImagesRequest = ShareImagesRequest(listOf(file), format.mimeType))
                            }
                        }
                    }.onFailure {
                        _uiState.update { it.copy(busyMessage = null, toastMessage = "Text export failed") }
                    }
                }
            }

            ExportFormat.CSV -> Unit
        }
    }

    fun saveFileToStream(sourceFile: File, outputStream: OutputStream) {
        viewModelScope.launch {
            runCatching {
                outputStream.use { stream ->
                    repository.copyFileToStream(sourceFile.absolutePath, stream)
                }
            }.onSuccess {
                showToast("Saved ${sourceFile.name}")
            }.onFailure { err ->
                showToast("Could not save file: ${err.message ?: "error"}")
            }
        }
    }

    // --- Security, Vault, Pin, Tags, Merge, Split, Move Page ---

    fun unlockApp() {
        _uiState.update { it.copy(isAppUnlocked = true) }
    }

    fun selectLibraryFilterWithVaultGuard(filter: LibraryFilter) {
        val snap = _uiState.value
        if (filter == LibraryFilter.Vault && snap.appSettings.isVaultLockActive() && !snap.isVaultUnlocked) {
            pendingVaultFilter = true
            _uiState.update { it.copy(showVaultAuthDialog = true) }
            return
        }
        _uiState.update { it.copy(libraryFilter = filter) }
    }

    fun onVaultUnlocked() {
        val shouldApplyFilter = pendingVaultFilter
        val shortcutDocId = pendingShortcutDocId
        pendingVaultFilter = false
        pendingShortcutDocId = null
        _uiState.update {
            it.copy(
                isVaultUnlocked = true,
                showVaultAuthDialog = false,
                libraryFilter = if (shouldApplyFilter) LibraryFilter.Vault else it.libraryFilter
            )
        }
        if (shortcutDocId != null) {
            openDocument(shortcutDocId, StudioTab.PAGES)
        }
    }

    fun dismissVaultAuthDialog() {
        pendingVaultFilter = false
        pendingShortcutDocId = null
        _uiState.update { it.copy(showVaultAuthDialog = false) }
    }

    fun togglePinDocument(docId: String) {
        _uiState.update { state ->
            val updated = state.documents.map { if (it.id == docId) it.copy(isPinned = !it.isPinned) else it }
            state.copy(documents = updated)
        }
        scheduleLibrarySave()
    }

    fun toggleVaultLock(docId: String) {
        val target = _uiState.value.documents.firstOrNull { it.id == docId } ?: return
        bulkToggleVaultLock(setOf(docId), !target.isLocked)
    }

    fun bulkToggleVaultLock(docIds: Set<String>, lock: Boolean) {
        if (docIds.isEmpty()) return
        _uiState.update { rawState ->
            val state = rawState.withActiveSynced(touchTimestamp = false)
            val updated = state.documents.map { if (it.id in docIds) it.copy(isLocked = lock) else it }
            val activeLockedOut = lock && state.activeDocumentId != null && state.activeDocumentId in docIds
            val shouldPromoteUnlocked = !lock && state.activeDocumentId == null
            val shouldSwapActive = activeLockedOut || shouldPromoteUnlocked
            val nextDoc = if (shouldSwapActive) {
                updated.firstOrNull { !it.isTrashed && !it.isLocked }
            } else {
                null
            }
            if (shouldSwapActive) nextPageId = nextDoc?.nextPageId ?: 1L
            state.copy(
                documents = updated,
                activeDocumentId = if (shouldSwapActive) nextDoc?.id else state.activeDocumentId,
                pages = if (shouldSwapActive) nextDoc?.pages.orEmpty() else state.pages,
                selectedPageId = if (shouldSwapActive) nextDoc?.selectedPageId else state.selectedPageId,
                excludedExportPageIds = if (shouldSwapActive) emptySet() else state.excludedExportPageIds,
                pdfSettings = if (shouldSwapActive) (nextDoc?.pdfSettings ?: PdfExportSettings()) else state.pdfSettings,
                lastExport = if (shouldSwapActive) nextDoc?.toExportResultOrNull() else state.lastExport,
                activeTab = if (activeLockedOut && nextDoc == null && state.activeTab != StudioTab.DOCS) {
                    StudioTab.DOCS
                } else {
                    state.activeTab
                },
                toastMessage = if (docIds.size == 1) {
                    if (lock) "Moved to Secret Vault" else "Removed from Vault"
                } else {
                    if (lock) "Locked ${docIds.size} doc(s) in Vault" else "Unlocked ${docIds.size} doc(s) from Vault"
                }
            )
        }
        scheduleLibrarySave()
    }

    fun openTagsDialog(doc: SavedDocument) = _uiState.update { it.copy(tagsTargetDoc = doc) }
    fun dismissTagsDialog() = _uiState.update { it.copy(tagsTargetDoc = null) }

    fun saveDocumentTags(docId: String, tags: List<String>) {
        val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        _uiState.update { state ->
            val updated = state.documents.map { if (it.id == docId) it.copy(tags = clean) else it }
            state.copy(documents = updated, tagsTargetDoc = null, toastMessage = "Tags updated")
        }
        scheduleLibrarySave()
    }

    fun openMergeDialog() = _uiState.update { it.copy(showMergeDialog = true, preselectedMergeDocIds = emptySet()) }
    fun openMergeDialogWithSelection(docIds: Set<String>) {
        if (docIds.size < 2) {
            showToast("Select at least 2 documents to merge")
            return
        }
        _uiState.update { it.copy(showMergeDialog = true, preselectedMergeDocIds = docIds) }
    }
    fun dismissMergeDialog() = _uiState.update { it.copy(showMergeDialog = false, preselectedMergeDocIds = emptySet()) }

    fun mergeDocuments(
        docIds: List<String>,
        newTitle: String,
        pageRangesByDocId: Map<String, String> = emptyMap()
    ) {
        val snap = _uiState.value
        val selected = snap.documents.filter { it.id in docIds && !it.isTrashed }
        if (selected.size < 2) {
            showToast("Pick at least 2 documents to merge")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Merging ${selected.size} documents…", showMergeDialog = false, preselectedMergeDocIds = emptySet()) }
            var idCursor = 1L
            val mergedPages = mutableListOf<DocumentPage>()
            for (doc in selected) {
                val rangeSpec = pageRangesByDocId[doc.id].orEmpty().trim()
                val targetPages = if (rangeSpec.isNotEmpty()) {
                    val idxs = DocumentLibraryCodec.parsePageRangeIndices(rangeSpec, doc.pages.size)
                    if (idxs.isNotEmpty()) idxs.map { doc.pages[it] } else doc.pages
                } else {
                    doc.pages
                }
                for (p in targetPages) {
                    mergedPages.add(repository.copyPageForDuplicateOrMove(p, idCursor++))
                }
            }
            val now = System.currentTimeMillis()
            val title = newTitle.trim().ifBlank { "Merged ${selected.size} docs" }
            val newDoc = SavedDocument(
                id = UUID.randomUUID().toString(),
                title = title,
                pages = mergedPages,
                selectedPageId = mergedPages.firstOrNull()?.id,
                nextPageId = idCursor,
                pdfSettings = PdfExportSettings(fileName = sanitizeFileName(title)),
                createdAtMillis = now,
                updatedAtMillis = now
            )
            nextPageId = idCursor
            _uiState.update { state ->
                state.copy(
                    documents = listOf(newDoc) + state.documents,
                    activeDocumentId = newDoc.id,
                    pages = newDoc.pages,
                    selectedPageId = newDoc.selectedPageId,
                    excludedExportPageIds = emptySet(),
                    pdfSettings = newDoc.pdfSettings,
                    lastExport = null,
                    exportStatus = "",
                    activeTab = StudioTab.PAGES,
                    busyMessage = null,
                    toastMessage = "Merged ${mergedPages.size} page(s)"
                )
            }
            scheduleLibrarySave()
        }
    }

    fun openSplitRangeDialog() = _uiState.update { it.copy(showSplitRangeDialog = true) }
    fun dismissSplitRangeDialog() = _uiState.update { it.copy(showSplitRangeDialog = false) }

    /** Extracts 1-based page range like `1-2, 4` into a brand-new document. */
    fun splitDocumentByRange(rangeSpec: String) {
        val snap = _uiState.value
        val srcPages = snap.pages
        if (srcPages.isEmpty()) return
        val indices = DocumentLibraryCodec.parsePageRangeIndices(rangeSpec, srcPages.size)
        if (indices.isEmpty()) {
            showToast("Enter valid page numbers (e.g. 1-2 or 1, 3)")
            return
        }
        val ids = indices.map { srcPages[it].id }.toSet()
        _uiState.update { it.copy(showSplitRangeDialog = false) }
        bulkSplitPagesToNewDoc(ids)
    }

    fun bulkSplitPagesToNewDoc(pageIds: Set<Long>) {
        val snap = _uiState.value
        val picked = snap.pages.filter { it.id in pageIds }
        if (picked.isEmpty()) {
            showToast("Select at least 1 page to split")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Extracting ${picked.size} page(s)…") }
            var idCursor = 1L
            val extracted = picked.map { page ->
                repository.copyPageForDuplicateOrMove(page, idCursor++)
            }
            val now = System.currentTimeMillis()
            val title = "${snap.activeDocument?.title ?: "Scan"} (Split)"
            val newDoc = SavedDocument(
                id = UUID.randomUUID().toString(),
                title = title,
                pages = extracted,
                selectedPageId = extracted.firstOrNull()?.id,
                nextPageId = idCursor,
                pdfSettings = PdfExportSettings(fileName = sanitizeFileName(title)),
                createdAtMillis = now,
                updatedAtMillis = now
            )
            _uiState.update { state ->
                state.copy(
                    documents = listOf(newDoc) + state.documents,
                    busyMessage = null,
                    toastMessage = "Created \"$title\" (${extracted.size}p)"
                )
            }
            scheduleLibrarySave()
        }
    }

    fun requestMovePageToDoc(pageId: Long) = _uiState.update { it.copy(movePageTargetId = pageId) }
    fun dismissMovePageToDoc() = _uiState.update { it.copy(movePageTargetId = null) }

    fun requestBulkMovePagesToDoc(pageIds: Set<Long>) {
        if (pageIds.isNotEmpty()) _uiState.update { it.copy(bulkMovePageTargetIds = pageIds) }
    }

    fun dismissBulkMovePagesToDoc() = _uiState.update { it.copy(bulkMovePageTargetIds = null) }

    fun movePageToDocument(pageId: Long, targetDocId: String) {
        bulkMovePagesToDoc(setOf(pageId), targetDocId)
    }

    fun bulkMovePagesToDoc(pageIds: Set<Long>, targetDocId: String) {
        if (pageIds.isEmpty()) return
        val snap = _uiState.value
        val srcDocId = snap.activeDocumentId ?: return
        if (srcDocId == targetDocId) {
            dismissMovePageToDoc()
            dismissBulkMovePagesToDoc()
            return
        }
        val toMove = snap.pages.filter { it.id in pageIds }
        if (toMove.isEmpty()) return
        val targetDoc = snap.documents.firstOrNull { it.id == targetDocId && !it.isTrashed } ?: return
        viewModelScope.launch {
            var nextIdCursor = targetDoc.nextPageId
            val copiedList = toMove.map { page ->
                repository.copyPageForDuplicateOrMove(page, nextIdCursor++)
            }
            toMove.forEach { repository.deletePageFiles(it) }
            _uiState.update { state ->
                val remaining = state.pages.filterNot { it.id in pageIds }
                val updatedDocs = state.documents.map { doc ->
                    when (doc.id) {
                        targetDocId -> doc.copy(
                            pages = doc.pages + copiedList,
                            selectedPageId = doc.selectedPageId ?: copiedList.firstOrNull()?.id,
                            nextPageId = nextIdCursor,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        else -> doc
                    }
                }
                state.copy(
                    documents = updatedDocs,
                    pages = remaining,
                    selectedPageId = remaining.firstOrNull()?.id,
                    excludedExportPageIds = state.excludedExportPageIds - pageIds,
                    movePageTargetId = null,
                    bulkMovePageTargetIds = null,
                    toastMessage = "Moved ${copiedList.size} page(s) to \"${targetDoc.title}\""
                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            scheduleLibrarySave()
        }
    }

    // --- Markup, E-Signature, Book Split, Receipt Extraction & TTS ---

    fun openMarkupDialog() {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Opening markup studio…") }
            val cleanPage = page.copy(annotations = emptyList())
            val bmp = repository.loadEnhancedBitmap(cleanPage, maxSide = 1600)
            if (bmp == null) {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not load page") }
                return@launch
            }
            _uiState.update { it.copy(busyMessage = null, markupDialog = MarkupDialogState(page, bmp)) }
        }
    }

    fun dismissMarkupDialog() {
        val bmp = _uiState.value.markupDialog?.bitmap
        val pendingSig = _uiState.value.pendingUploadedSignatureBitmap
        _uiState.update { it.copy(markupDialog = null, pendingUploadedSignatureBitmap = null) }
        bmp?.recycle()
        if (pendingSig != null && !pendingSig.isRecycled) pendingSig.recycle()
    }

    fun loadPendingSignatureFromUri(uri: Uri, kind: SignatureKind = SignatureKind.SIGNATURE) {
        viewModelScope.launch {
            val prev = _uiState.value.pendingUploadedSignatureBitmap
            val bmp = repository.decodeSignatureSourceFromUri(uri)
            if (bmp == null) {
                showToast("Could not read selected image")
                return@launch
            }
            if (prev != null && !prev.isRecycled) prev.recycle()
            _uiState.update {
                it.copy(
                    pendingUploadedSignatureBitmap = bmp,
                    pendingUploadSignatureKind = kind
                )
            }
        }
    }

    fun clearPendingSignatureBitmap() {
        val prev = _uiState.value.pendingUploadedSignatureBitmap
        _uiState.update { it.copy(pendingUploadedSignatureBitmap = null) }
        if (prev != null && !prev.isRecycled) prev.recycle()
    }

    fun openSignatureManager() = _uiState.update { it.copy(showSignatureManager = true) }

    fun dismissSignatureManager() {
        val pendingSig = _uiState.value.pendingUploadedSignatureBitmap
        _uiState.update { it.copy(showSignatureManager = false, pendingUploadedSignatureBitmap = null) }
        if (pendingSig != null && !pendingSig.isRecycled) pendingSig.recycle()
    }

    fun saveUploadedSignature(
        cleanedBitmap: Bitmap,
        name: String,
        details: String,
        kind: SignatureKind,
        onSavedId: (String) -> Unit
    ) {
        viewModelScope.launch {
            val fileName = repository.saveUploadedSignatureImage(cleanedBitmap)
            if (fileName == null) {
                showToast(if (kind == SignatureKind.STAMP) "Could not save stamp/logo" else "Could not save digital signature")
                return@launch
            }
            val defaultLabel = if (kind == SignatureKind.STAMP) "Company Stamp" else "Digital Sign"
            val sig = SavedSignature(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifBlank { defaultLabel },
                imageFileName = fileName,
                kind = kind,
                details = details.trim()
            )
            val cachedCopy = repository.loadSignatureBitmapSync(fileName) ?: cleanedBitmap.copy(Bitmap.Config.ARGB_8888, false)
            val prevPending = _uiState.value.pendingUploadedSignatureBitmap
            val currentSigs = _uiState.value.savedSignatures
            val nextSigs = listOf(sig) + currentSigs
            val nextBitmaps = _uiState.value.signatureBitmaps + (sig.id to cachedCopy)
            val curSettings = _uiState.value.appSettings
            val nextSettings = when {
                kind == SignatureKind.SIGNATURE && curSettings.defaultSignatureId == null ->
                    curSettings.copy(defaultSignatureId = sig.id)
                kind == SignatureKind.STAMP && curSettings.defaultStampId == null ->
                    curSettings.copy(defaultStampId = sig.id)
                else -> curSettings
            }
            _uiState.update {
                it.copy(
                    savedSignatures = nextSigs,
                    signatureBitmaps = nextBitmaps,
                    appSettings = nextSettings,
                    pendingUploadedSignatureBitmap = null,
                    toastMessage = if (kind == SignatureKind.STAMP) "Stamp / logo saved" else "Digital signature saved"
                )
            }
            if (prevPending != null && !prevPending.isRecycled) prevPending.recycle()
            repository.saveSignatures(nextSigs)
            if (nextSettings != curSettings) repository.saveSettings(nextSettings)
            onSavedId(sig.id)
        }
    }

    fun updateSavedSignatureDetails(id: String, name: String, details: String, colorArgb: Long) {
        val nextSigs = _uiState.value.savedSignatures.map { sig ->
            if (sig.id == id) {
                sig.copy(
                    name = name.trim().ifBlank { sig.name },
                    details = details.trim(),
                    colorArgb = if (sig.imageFileName == null) colorArgb else sig.colorArgb
                )
            } else {
                sig
            }
        }
        _uiState.update { it.copy(savedSignatures = nextSigs, toastMessage = "Details updated") }
        viewModelScope.launch { repository.saveSignatures(nextSigs) }
    }

    fun recleanSignatureBackground(sig: SavedSignature) {
        val fileName = sig.imageFileName ?: return
        viewModelScope.launch {
            val cleaned = repository.recleanSignatureImage(fileName, sensitivity = 66)
            if (cleaned != null) {
                _uiState.update { state ->
                    state.copy(
                        signatureBitmaps = state.signatureBitmaps + (sig.id to cleaned),
                        toastMessage = "Background removed from \"${sig.name}\""
                    )
                }
            } else {
                showToast("Could not remove background")
            }
        }
    }

    fun setDefaultSignature(sig: SavedSignature) {
        val cur = _uiState.value.appSettings
        val next = if (sig.kind == SignatureKind.STAMP) {
            val toggled = if (cur.defaultStampId == sig.id) null else sig.id
            cur.copy(defaultStampId = toggled)
        } else {
            val toggled = if (cur.defaultSignatureId == sig.id) null else sig.id
            cur.copy(defaultSignatureId = toggled)
        }
        val toast = if (sig.kind == SignatureKind.STAMP) {
            if (next.defaultStampId == sig.id) "Default stamp: ${sig.name}" else "Default stamp cleared"
        } else {
            if (next.defaultSignatureId == sig.id) "Default signature: ${sig.name}" else "Default signature cleared"
        }
        _uiState.update { it.copy(appSettings = next, toastMessage = toast) }
        viewModelScope.launch { repository.saveSettings(next) }
    }

    fun deleteSavedSignature(sig: SavedSignature) {
        val nextSigs = _uiState.value.savedSignatures.filterNot { it.id == sig.id }
        val nextBitmaps = _uiState.value.signatureBitmaps - sig.id
        val curSettings = _uiState.value.appSettings
        val nextSettings = curSettings.copy(
            defaultSignatureId = if (curSettings.defaultSignatureId == sig.id) null else curSettings.defaultSignatureId,
            defaultStampId = if (curSettings.defaultStampId == sig.id) null else curSettings.defaultStampId
        )
        _uiState.update {
            it.copy(
                savedSignatures = nextSigs,
                signatureBitmaps = nextBitmaps,
                appSettings = nextSettings
            )
        }
        viewModelScope.launch {
            repository.saveSignatures(nextSigs)
            if (nextSettings != curSettings) repository.saveSettings(nextSettings)
            repository.deleteSignatureImage(sig.imageFileName)
        }
    }

    fun saveNewSignature(sig: SavedSignature) {
        val next = listOf(sig) + _uiState.value.savedSignatures
        val curSettings = _uiState.value.appSettings
        val nextSettings = if (sig.kind == SignatureKind.SIGNATURE && curSettings.defaultSignatureId == null) {
            curSettings.copy(defaultSignatureId = sig.id)
        } else {
            curSettings
        }
        _uiState.update { it.copy(savedSignatures = next, appSettings = nextSettings) }
        viewModelScope.launch {
            repository.saveSignatures(next)
            if (nextSettings != curSettings) repository.saveSettings(nextSettings)
        }
    }

    fun applyMarkupAnnotations(annotations: List<PageAnnotation>) {
        val bmp = _uiState.value.markupDialog?.bitmap
        val pendingSig = _uiState.value.pendingUploadedSignatureBitmap
        updateSelected(recordHistory = true) { it.copy(annotations = annotations, revision = it.revision + 1) }
        _uiState.update { it.copy(markupDialog = null, pendingUploadedSignatureBitmap = null, toastMessage = "Markup applied") }
        bmp?.recycle()
        if (pendingSig != null && !pendingSig.isRecycled) pendingSig.recycle()
    }

    fun splitSelectedPageAsBook() {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Splitting book pages…") }
            val pair = repository.splitBookSpreadPage(page, nextPageId++, nextPageId++)
            if (pair == null) {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not split page") }
                return@launch
            }
            _uiState.update { state ->
                val idx = state.pages.indexOfFirst { it.id == page.id }.coerceAtLeast(0)
                val mutable = state.pages.toMutableList()
                mutable.removeAt(idx)
                mutable.add(idx, pair.second)
                mutable.add(idx, pair.first)
                state.copy(
                    pages = mutable,
                    selectedPageId = pair.first.id,
                    excludedExportPageIds = state.excludedExportPageIds - page.id,
                    busyMessage = null,
                    toastMessage = "Split into Left & Right pages"
                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            repository.deletePageFiles(page)
            scheduleLibrarySave()
        }
    }

    fun extractReceiptFromSelected() {
        val page = _uiState.value.selectedPage ?: return
        if (page.text.isBlank()) {
            showToast("Run OCR first to extract receipt details")
            return
        }
        val receipt = ReceiptExtractor.extract(page.text, page.name)
        _uiState.update { it.copy(extractedReceipt = receipt) }
    }

    fun dismissReceiptDialog() = _uiState.update { it.copy(extractedReceipt = null) }

    fun toggleReadAloud() {
        val page = _uiState.value.selectedPage
        if (_uiState.value.isSpeakingTts) {
            runCatching { tts?.stop() }
            _uiState.update { it.copy(isSpeakingTts = false) }
            return
        }
        val text = page?.text?.trim().orEmpty()
        if (text.isEmpty()) {
            showToast("Run OCR first so there is text to read")
            return
        }
        val lang = when (_uiState.value.appSettings.ocrLanguage) {
            OcrLanguage.AUTO -> if (OcrTextHelper.countDevanagariChars(text) >= 3) Locale("hi", "IN") else Locale.getDefault()
            OcrLanguage.DEVANAGARI -> Locale("hi", "IN")
            OcrLanguage.CHINESE -> Locale.CHINESE
            OcrLanguage.JAPANESE -> Locale.JAPANESE
            OcrLanguage.KOREAN -> Locale.KOREAN
            OcrLanguage.LATIN -> Locale.getDefault()
        }
        fun speakNow() {
            runCatching {
                tts?.language = lang
                tts?.speak(text.take(3000), TextToSpeech.QUEUE_FLUSH, null, "papersnap_tts")
                _uiState.update { it.copy(isSpeakingTts = true) }
            }.onFailure {
                showToast("Text-to-Speech unavailable on this device")
            }
        }
        if (tts == null) {
            tts = TextToSpeech(getApplication()) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) speakNow() else showToast("TTS engine unavailable")
            }
        } else if (ttsReady) {
            speakNow()
        }
    }

    // --- Encrypted Local Backup & Restore ---

    fun createEncryptedBackup(password: String, outputStream: OutputStream) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Encrypting backup (AES-256)…") }
            val snap = _uiState.value
            val now = System.currentTimeMillis()
            val updatedSettings = snap.appSettings.copy(lastBackupMillis = now)
            repository.saveLibrary(snap.documents, snap.activeDocumentId, snap.folders)
            repository.saveSettings(snap.appSettings)
            repository.saveSignatures(snap.savedSignatures)
            val res = runCatching {
                repository.createEncryptedBackupToStream(password, outputStream)
                outputStream.close()
            }
            if (res.isSuccess) {
                repository.saveSettings(updatedSettings)
                ReminderScheduler.scheduleBackupReminder(getApplication(), updatedSettings)
            }
            _uiState.update {
                it.copy(
                    appSettings = if (res.isSuccess) updatedSettings else it.appSettings,
                    busyMessage = null,
                    toastMessage = if (res.isSuccess) "Encrypted backup saved" else "Backup failed: ${res.exceptionOrNull()?.message ?: "error"}"
                )
            }
        }
    }

    fun createEncryptedBackupForDefaultFolder(password: String, fileName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Encrypting backup (AES-256)…") }
            val snap = _uiState.value
            val now = System.currentTimeMillis()
            val updatedSettings = snap.appSettings.copy(lastBackupMillis = now)
            repository.saveLibrary(snap.documents, snap.activeDocumentId, snap.folders)
            repository.saveSettings(snap.appSettings)
            repository.saveSignatures(snap.savedSignatures)
            runCatching {
                repository.createEncryptedBackupToCacheFile(password, fileName)
            }.onSuccess { cachedFile ->
                repository.saveSettings(updatedSettings)
                ReminderScheduler.scheduleBackupReminder(getApplication(), updatedSettings)
                _uiState.update {
                    it.copy(
                        appSettings = updatedSettings,
                        busyMessage = null,
                        saveFileRequest = SaveFileRequest(cachedFile, fileName, "application/octet-stream")
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        toastMessage = "Backup failed: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun saveAutoBackupPassword(password: String, enableAutoBackup: Boolean = true) {
        val clean = password.trim()
        if (clean.length < 4) {
            _uiState.update { it.copy(toastMessage = "Backup password must be at least 4 characters") }
            return
        }
        runCatching {
            AutoBackupKeystore.savePassword(getApplication(), clean)
        }.onSuccess {
            val updated = _uiState.value.appSettings.copy(
                autoBackupEnabled = enableAutoBackup
            )
            _uiState.update {
                it.copy(
                    appSettings = updated,
                    hasAutoBackupPassword = true,
                    toastMessage = if (enableAutoBackup) "Auto-backup password saved & enabled" else "Auto-backup password updated"
                )
            }
            viewModelScope.launch { repository.saveSettings(updated) }
            ReminderScheduler.scheduleBackupReminder(getApplication(), updated)
        }.onFailure { err ->
            _uiState.update {
                it.copy(toastMessage = "Could not store password: ${err.message ?: "error"}")
            }
        }
    }

    fun clearAutoBackupPassword() {
        AutoBackupKeystore.clearPassword(getApplication())
        val updated = _uiState.value.appSettings.copy(autoBackupEnabled = false)
        _uiState.update {
            it.copy(
                appSettings = updated,
                hasAutoBackupPassword = false,
                toastMessage = "Auto-backup disabled & saved password cleared"
            )
        }
        viewModelScope.launch { repository.saveSettings(updated) }
        ReminderScheduler.scheduleBackupReminder(getApplication(), updated)
    }

    fun runAutoBackupIfDue(force: Boolean = true) {
        val app = getApplication<Application>()
        val snap = _uiState.value
        val settings = snap.appSettings
        val folderUri = settings.defaultSaveFolderUri
        if (!force && (!settings.autoBackupEnabled || !ExpiryReminderHelper.isBackupOverdue(settings))) return
        if (folderUri.isNullOrBlank()) {
            if (force) _uiState.update { it.copy(toastMessage = "Select a default save folder first") }
            return
        }
        val pw = AutoBackupKeystore.loadPassword(app)
        if (pw == null) {
            if (force) _uiState.update { it.copy(toastMessage = "Set an auto-backup password first") }
            return
        }
        viewModelScope.launch {
            if (force) _uiState.update { it.copy(busyMessage = "Running auto-backup…") }
            val now = System.currentTimeMillis()
            val fileName = BackupFileNaming.formatBackupFileName(settings.backupFileNameTemplate, now)
            repository.saveLibrary(snap.documents, snap.activeDocumentId, snap.folders)
            repository.saveSettings(settings)
            repository.saveSignatures(snap.savedSignatures)
            val result = withContext(Dispatchers.IO) {
                SafFolderWriter.writeStreamToTree(
                    context = app,
                    treeUriString = folderUri,
                    fileName = fileName,
                    mimeType = "application/octet-stream"
                ) { out ->
                    kotlinx.coroutines.runBlocking {
                        repository.createEncryptedBackupToStream(pw, out)
                    }
                }
            }
            if (result.isSuccess) {
                val prunedCount = if (settings.autoBackupKeepCount > 0) {
                    withContext(Dispatchers.IO) {
                        SafFolderWriter.pruneOldBackups(app, folderUri, settings.autoBackupKeepCount)
                    }
                } else 0
                val updated = _uiState.value.appSettings.copy(lastBackupMillis = now)
                repository.saveSettings(updated)
                ReminderScheduler.scheduleBackupReminder(app, updated)
                val pruneNote = if (prunedCount > 0) " · pruned $prunedCount old" else ""
                _uiState.update {
                    it.copy(
                        appSettings = updated,
                        busyMessage = null,
                        toastMessage = "Auto-backup saved: $fileName$pruneNote"
                    )
                }
            } else if (force) {
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        toastMessage = "Auto-backup failed: ${result.exceptionOrNull()?.message ?: "check folder access"}"
                    )
                }
            }
        }
    }

    fun restoreEncryptedBackup(password: String, inputStream: InputStream) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Decrypting backup…") }
            val res = runCatching {
                val count = repository.restoreEncryptedBackupFromStream(inputStream, password)
                inputStream.close()
                count
            }
            if (res.isSuccess) {
                reloadFromRepository()
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Restored backup (${res.getOrDefault(0)} page file(s))")
                }
            } else {
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Restore failed: wrong password or invalid file")
                }
            }
        }
    }

    fun printCurrentDocument() {
        val snap = _uiState.value
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page to print")
            return
        }
        val existing = snap.lastExport?.takeIf { File(it.absolutePath).exists() }
        if (existing != null) {
            _uiState.update { it.copy(printPdfRequest = PrintPdfRequest(existing.absolutePath, existing.fileName)) }
            return
        }
        val docId = snap.activeDocumentId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Preparing print layout…") }
            runCatching { repository.exportPdf(targetPages, snap.pdfSettings, docId, snap.signaturesMap) }
                .onSuccess { export ->
                    _uiState.update {
                        it.copy(
                            busyMessage = null,
                            lastExport = export,
                            printPdfRequest = PrintPdfRequest(export.absolutePath, export.fileName)
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = false)
                    }
                    scheduleLibrarySave()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(busyMessage = null, toastMessage = "Print failed: ${err.message ?: "error"}")
                    }
                }
        }
    }

    fun saveLastPdfToStream(outputStream: OutputStream) {
        val last = _uiState.value.lastExport ?: return
        viewModelScope.launch {
            runCatching {
                repository.copyFileToStream(last.absolutePath, outputStream)
                outputStream.close()
            }.onSuccess { showToast("PDF saved to device") }
                .onFailure { showToast("Could not save PDF copy") }
        }
    }

    fun saveProjectToStream(outputStream: OutputStream) {
        val pages = _uiState.value.pages
        if (pages.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Saving project…") }
            val res = runCatching {
                repository.exportProjectJson(pages, outputStream)
                outputStream.close()
            }
            _uiState.update {
                it.copy(
                    busyMessage = null,
                    toastMessage = if (res.isSuccess) "Project saved (.papersnap.json)" else "Could not save project"
                )
            }
        }
    }

    fun importProjectFromStream(inputStream: InputStream) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Importing project…") }
            val res = runCatching {
                val pages = repository.importProjectJson(inputStream, 1L)
                inputStream.close()
                pages
            }
            res.onSuccess { imported ->
                if (imported.isEmpty()) {
                    _uiState.update { it.copy(busyMessage = null, toastMessage = "No supported images in project file") }
                } else {
                    val docTitle = imported.first().name.ifBlank {
                        DocumentLibraryCodec.defaultScanTitle(System.currentTimeMillis(), _uiState.value.appSettings.namingDatePattern)
                    }
                    createNewActiveDocumentInternal(docTitle)
                    nextPageId = (imported.maxOfOrNull { it.id } ?: 1L) + 1L
                    _uiState.update { state ->
                        state.copy(
                            pages = imported,
                            selectedPageId = imported.first().id,
                            excludedExportPageIds = emptySet(),
                            activeTab = StudioTab.PAGES,
                            busyMessage = null,
                            toastMessage = "Project imported (${imported.size} page(s))"
                        ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                    }
                    scheduleLibrarySave()
                }
            }.onFailure {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Invalid project file") }
            }
        }
    }

    // --- Efficiency Pack: Profiles, Smart Naming, Storage Cleanup, Privacy Mask, Bulk Ops ---

    fun updateActiveScanProfile(profile: ScanProfile) {
        val current = _uiState.value.appSettings
        val nextFolder = profile.suggestedFolderId
            ?.takeIf { fid -> _uiState.value.folders.any { it.id == fid } }
            ?: current.quickScanFolderId
        updateAppSettings(
            current.copy(
                activeScanProfile = profile,
                defaultFilter = profile.defaultFilter,
                quickScanFolderId = nextFolder
            )
        )
        _uiState.update { it.copy(toastMessage = "Profile: ${profile.label}") }
    }

    fun updateNamingTemplate(template: String) {
        val clean = template.trim().ifBlank { DocumentNamingHelper.DEFAULT_TEMPLATE }
        updateAppSettings(_uiState.value.appSettings.copy(namingTemplate = clean))
    }

    fun updateQuickScanFolder(folderId: String?) {
        val valid = folderId?.takeIf { fid -> _uiState.value.folders.any { it.id == fid } }
        updateAppSettings(_uiState.value.appSettings.copy(quickScanFolderId = valid))
    }

    fun applyNamingTemplateToActiveDoc() {
        val snap = _uiState.value
        val doc = snap.activeDocument ?: return
        val category = doc.folderId?.let { fid -> snap.folders.firstOrNull { it.id == fid }?.name }
            ?: snap.appSettings.activeScanProfile.shortLabel
        val combinedText = snap.pages.joinToString("\n") { it.text }
        val resolvedTemplate = DocumentNamingHelper.resolveTemplateForFolder(
            folderId = doc.folderId,
            folderTemplates = snap.appSettings.folderNamingTemplates,
            defaultTemplate = snap.appSettings.namingTemplate
        )
        val formatted = DocumentNamingHelper.formatFileName(
            template = resolvedTemplate,
            title = doc.title,
            category = category,
            ocrText = combinedText,
            sequenceNumber = snap.documents.indexOfFirst { it.id == doc.id }.coerceAtLeast(0) + 1
        )
        updatePdfSettings { it.copy(fileName = formatted) }
        _uiState.update { it.copy(toastMessage = "Filename updated: $formatted") }
    }

    fun refreshStorageBreakdown() {
        val docs = _uiState.value.documents
        viewModelScope.launch {
            val stats = repository.analyzeStorage(docs)
            _uiState.update { it.copy(storageBreakdown = stats) }
        }
    }

    fun cleanupTempFiles() {
        viewModelScope.launch {
            val freed = repository.cleanupTempFiles()
            val stats = repository.analyzeStorage(_uiState.value.documents)
            _uiState.update {
                it.copy(
                    storageBreakdown = stats,
                    toastMessage = if (freed > 0L) "Cleaned ${formatBytesShort(freed)} of temp files" else "Temp cache already clean"
                )
            }
        }
    }

    fun cleanupOriginalBackups() {
        viewModelScope.launch {
            val (updatedDocs, freed) = repository.cleanupOriginalBackups(_uiState.value.documents)
            val stats = repository.analyzeStorage(updatedDocs)
            _uiState.update { state ->
                val activeId = state.activeDocumentId
                val updatedPages = updatedDocs.firstOrNull { it.id == activeId }?.pages ?: state.pages
                state.copy(
                    documents = updatedDocs,
                    pages = updatedPages,
                    storageBreakdown = stats,
                    toastMessage = if (freed > 0L) "Freed ${formatBytesShort(freed)} from original backups" else "No unused original backups"
                )
            }
            scheduleLibrarySave()
        }
    }

    fun autoMaskPrivacyOnSelected() {
        val snap = _uiState.value
        val page = snap.selectedPage ?: return
        if (snap.ocrBusy) return
        val lang = snap.appSettings.ocrLanguage
        val handwriting = snap.appSettings.ocrHandwritingMode
        val sigMap = snap.signaturesMap
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Scanning for sensitive data…") }
            val result = runCatching {
                val cachedBoxes = ocrLineBoxesByPage[page.id]
                val lines = if (!cachedBoxes.isNullOrEmpty() && page.text.isNotBlank()) {
                    cachedBoxes
                } else {
                    val bitmap = repository.loadEnhancedBitmap(page, maxSide = 1800, signatures = sigMap)
                        ?: error("Could not load page image")
                    val scan = try {
                        OcrEngine.recognizeWithBoxes(bitmap, language = lang, handwritingMode = handwriting)
                    } finally {
                        bitmap.recycle()
                    }
                    ocrLineBoxesByPage[page.id] = scan.lines
                    if (page.text.isBlank() && scan.text.isNotBlank()) {
                        _uiState.update { st ->
                            val updated = st.pages.map { if (it.id == page.id) it.copy(text = scan.text) else it }
                            st.copy(pages = updated).withActiveSynced(touchTimestamp = false)
                        }
                    }
                    scan.lines
                }
                val combinedText = page.text.ifBlank { lines.joinToString("\n") { it.text } }
                val findings = PrivacyDetector.scanText(combinedText)
                if (findings.isEmpty()) return@runCatching 0
                val matchingLines = lines.filter { PrivacyDetector.containsSensitiveValue(it.text, findings) }
                if (matchingLines.isEmpty()) return@runCatching -1

                val newMasks = matchingLines.map { line ->
                    PageAnnotation(
                        id = "pii_${UUID.randomUUID().toString().take(8)}",
                        type = AnnotationType.REDACT_BLUR,
                        left = (line.left - 0.01f).coerceIn(0f, 1f),
                        top = (line.top - 0.008f).coerceIn(0f, 1f),
                        right = (line.right + 0.01f).coerceIn(0f, 1f),
                        bottom = (line.bottom + 0.008f).coerceIn(0f, 1f)
                    )
                }
                updateSelected(recordHistory = true) { current ->
                    val existing = current.annotations
                    val deduped = newMasks.filterNot { candidate ->
                        existing.any { ex ->
                            ex.type == AnnotationType.REDACT_BLUR &&
                                kotlin.math.abs(ex.left - candidate.left) < 0.02f &&
                                kotlin.math.abs(ex.top - candidate.top) < 0.02f
                        }
                    }
                    current.copy(annotations = existing + deduped)
                }
                newMasks.size
            }
            result.onSuccess { count ->
                val msg = when {
                    count > 0 -> "Masked $count sensitive line(s) with blur box"
                    count == 0 -> "No sensitive IDs, cards, phones, or emails found"
                    else -> "Sensitive text found, but bounding boxes unavailable — draw blur box in Markup"
                }
                _uiState.update { it.copy(busyMessage = null, toastMessage = msg) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Privacy scan failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun bulkAddTagToDocs(docIds: Set<String>, rawTag: String) {
        val tag = rawTag.trim().take(24)
        if (docIds.isEmpty() || tag.isEmpty()) return
        _uiState.update { state ->
            val updatedDocs = state.documents.map { doc ->
                if (doc.id in docIds && doc.tags.none { it.equals(tag, ignoreCase = true) }) {
                    doc.copy(tags = doc.tags + tag, updatedAtMillis = System.currentTimeMillis())
                } else {
                    doc
                }
            }
            state.copy(
                documents = updatedDocs,
                toastMessage = "Added tag \"$tag\" to ${docIds.size} doc(s)"
            )
        }
        scheduleLibrarySave()
    }

    fun bulkRunOcrOnDocs(docIds: Set<String>) {
        if (docIds.isEmpty() || _uiState.value.ocrBusy) return
        val snap = _uiState.value
        val targets = snap.documents.filter { it.id in docIds && !it.isTrashed }
        if (targets.isEmpty()) return
        val lang = snap.appSettings.ocrLanguage
        val handwriting = snap.appSettings.ocrHandwritingMode
        val sigMap = snap.signaturesMap
        viewModelScope.launch {
            _uiState.update { it.copy(ocrBusy = true, busyMessage = "Batch OCR (0 / ${targets.size} docs)…") }
            var totalReadable = 0
            val updatedByDocId = mutableMapOf<String, List<DocumentPage>>()
            targets.forEachIndexed { dIdx, doc ->
                _uiState.update { it.copy(busyMessage = "Batch OCR ${dIdx + 1} / ${targets.size}: ${doc.title}") }
                val updatedPages = doc.pages.map { p ->
                    val res = runCatching {
                        val bmp = repository.loadEnhancedBitmap(p, maxSide = 1500, signatures = sigMap)
                            ?: return@runCatching null
                        try {
                            OcrEngine.recognizeWithBoxes(bmp, language = lang, handwritingMode = handwriting)
                        } finally {
                            bmp.recycle()
                        }
                    }.getOrNull()
                    if (res != null) {
                        ocrLineBoxesByPage[p.id] = res.lines
                        if (res.text.isNotBlank()) totalReadable++
                        p.copy(text = res.text)
                    } else {
                        p
                    }
                }
                updatedByDocId[doc.id] = updatedPages
            }
            _uiState.update { state ->
                val updatedDocs = state.documents.map { doc ->
                    val newPages = updatedByDocId[doc.id]
                    if (newPages != null) doc.copy(pages = newPages, updatedAtMillis = System.currentTimeMillis()) else doc
                }
                val activePages = updatedByDocId[state.activeDocumentId] ?: state.pages
                state.copy(
                    documents = updatedDocs,
                    pages = activePages,
                    ocrBusy = false,
                    busyMessage = null,
                    toastMessage = "Batch OCR done: $totalReadable page(s) read across ${targets.size} doc(s)"
                )
            }
            scheduleLibrarySave()
        }
    }

    // --- v1.2.0 Actions ---

    fun openBusinessCardDialog() {
        val text = _uiState.value.selectedPage?.text.orEmpty()
        _uiState.update { it.copy(businessCardDialog = BusinessCardParser.parse(text)) }
    }

    fun dismissBusinessCardDialog() {
        _uiState.update { it.copy(businessCardDialog = null) }
    }

    fun shareBusinessCardVCard(card: ParsedBusinessCard) {
        viewModelScope.launch {
            runCatching {
                val vcf = BusinessCardParser.toVCard(card)
                val safeName = sanitizeFileName(card.name.ifBlank { card.company.ifBlank { "contact" } })
                repository.exportPlainTextCacheFile("$safeName.vcf", vcf)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        businessCardDialog = null,
                        shareImagesRequest = ShareImagesRequest(listOf(file), "text/x-vcard")
                    )
                }
            }.onFailure {
                showToast("Could not create vCard file")
            }
        }
    }

    fun openPassportDialog() {
        if (_uiState.value.selectedPage == null) return
        _uiState.update { it.copy(showPassportDialog = true) }
    }

    fun dismissPassportDialog() {
        _uiState.update { it.copy(showPassportDialog = false) }
    }

    fun createPassportSheet(
        preset: PassportPhotoPreset,
        sheetSize: PassportSheetSize,
        bgTint: PassportBgTint,
        maxCopies: Int,
        openAfter: Boolean = false
    ) {
        val snap = _uiState.value
        val page = snap.selectedPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(showPassportDialog = false, busyMessage = "Creating 300 DPI passport sheet…") }
            runCatching {
                repository.composePassportSheet(
                    page = page,
                    preset = preset,
                    sheetSize = sheetSize,
                    bgTint = bgTint,
                    maxCopies = maxCopies,
                    signatures = snap.signaturesMap,
                    fileNameBase = "${sanitizeFileName(page.name)}-passport"
                )
            }.onSuccess { export ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        lastExport = export,
                        lastPassportExport = export,
                        openPdfRequest = if (openAfter) SharePdfRequest(export.absolutePath, export.fileName) else it.openPdfRequest,
                        sharePdfRequest = if (!openAfter) SharePdfRequest(export.absolutePath, export.fileName) else it.sharePdfRequest,
                        toastMessage = "Passport sheet PDF ready (${export.sizeBytes / 1024L} KB)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Passport sheet failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun openLastPassportPdf() {
        val exp = _uiState.value.lastPassportExport ?: return
        _uiState.update {
            it.copy(
                showPassportDialog = false,
                openPdfRequest = SharePdfRequest(exp.absolutePath, exp.fileName)
            )
        }
    }

    fun removeFingersOnSelected() {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Removing border fingers…") }
            val result = repository.applyFingerRemovalToPage(page)
            if (result != null) {
                updateSelected(recordHistory = true) {
                    it.copy(
                        originalFileName = result.originalFileName,
                        cropApplied = true,
                        widthPx = result.widthPx,
                        heightPx = result.heightPx,
                        revision = it.revision + 1
                    )
                }
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Border finger cleanup applied") }
            } else {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not process page") }
            }
        }
    }

    fun dewarpSelectedBookPage() {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Flattening book curve…") }
            val result = repository.applyBookDewarpToPage(page)
            if (result != null) {
                updateSelected(recordHistory = true) {
                    it.copy(
                        originalFileName = result.originalFileName,
                        cropApplied = true,
                        widthPx = result.widthPx,
                        heightPx = result.heightPx,
                        revision = it.revision + 1
                    )
                }
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Book curve dewarp applied") }
            } else {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not process page") }
            }
        }
    }

    fun openCollageDialog() {
        _uiState.update { it.copy(showCollageDialog = true) }
    }

    fun dismissCollageDialog() {
        _uiState.update { it.copy(showCollageDialog = false) }
    }

    fun createProofCollage(pages: List<DocumentPage>, layout: CollageLayout, showLabels: Boolean) {
        if (pages.size < 2) return
        val sigMap = _uiState.value.signaturesMap
        viewModelScope.launch {
            _uiState.update { it.copy(showCollageDialog = false, busyMessage = "Building A4 collage sheet…") }
            runCatching {
                repository.composeProofCollage(
                    pages = pages,
                    layout = layout,
                    pageId = 1L,
                    name = "Collage ${layout.label}",
                    showLabels = showLabels,
                    signatures = sigMap
                )
            }.onSuccess { sheetPage ->
                createNewActiveDocumentInternal("Collage Sheet")
                nextPageId = 2L
                _uiState.update { state ->
                    state.copy(
                        pages = listOf(sheetPage),
                        selectedPageId = sheetPage.id,
                        activeTab = StudioTab.PAGES,
                        busyMessage = null,
                        toastMessage = "Created A4 proof collage sheet"
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Collage failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun openPdfCompressor(inputStream: InputStream, rawTitle: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Loading PDF…") }
            runCatching {
                val temp = repository.copyStreamToTempPdf(inputStream)
                runCatching { inputStream.close() }
                val needsPw = repository.isPdfPasswordProtected(temp)
                Triple(temp, rawTitle.substringBeforeLast('.').ifBlank { "Document" }, needsPw)
            }.onSuccess { (temp, title, needsPw) ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        pdfCompressor = PdfCompressorState(
                            sourceFile = temp,
                            displayName = title,
                            sourceSizeBytes = temp.length(),
                            needsPassword = needsPw
                        )
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(busyMessage = null, toastMessage = "Could not load selected PDF") }
            }
        }
    }

    fun dismissPdfCompressor() {
        val current = _uiState.value.pdfCompressor
        if (current != null) {
            repository.deleteTempPdf(current.sourceFile)
        }
        _uiState.update { it.copy(pdfCompressor = null) }
    }

    fun compressActivePdf(targetMaxKb: Int, password: String?) {
        val current = _uiState.value.pdfCompressor ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(pdfCompressor = current.copy(compressing = true)) }
            runCatching {
                repository.compressExistingPdf(
                    sourcePdf = current.sourceFile,
                    targetMaxSizeKb = targetMaxKb,
                    outputBaseName = current.displayName,
                    password = password
                )
            }.onSuccess { res ->
                _uiState.update { st ->
                    val comp = st.pdfCompressor ?: return@update st
                    st.copy(
                        pdfCompressor = comp.copy(
                            compressing = false,
                            resultFile = File(res.absolutePath),
                            resultFileName = res.fileName,
                            resultSizeBytes = res.sizeBytes
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { st ->
                    val comp = st.pdfCompressor ?: return@update st
                    st.copy(
                        pdfCompressor = comp.copy(compressing = false),
                        toastMessage = "Compression failed: ${err.message ?: "check password"}"
                    )
                }
            }
        }
    }

    fun shareCompressedPdf() {
        val comp = _uiState.value.pdfCompressor ?: return
        val file = comp.resultFile ?: return
        val name = comp.resultFileName ?: file.name
        _uiState.update { it.copy(sharePdfRequest = SharePdfRequest(file.absolutePath, name)) }
    }

    fun saveCompressedPdf() {
        val comp = _uiState.value.pdfCompressor ?: return
        val file = comp.resultFile ?: return
        val name = comp.resultFileName ?: file.name
        _uiState.update { it.copy(saveFileRequest = SaveFileRequest(file, name, "application/pdf")) }
    }

    fun openDiffDialog() {
        _uiState.update { it.copy(showDiffDialog = true) }
    }

    fun dismissDiffDialog() {
        _uiState.update { it.copy(showDiffDialog = false) }
    }

    fun openQrGeneratorDialog() {
        _uiState.update { it.copy(showQrGeneratorDialog = true) }
    }

    fun dismissQrGeneratorDialog() {
        _uiState.update { it.copy(showQrGeneratorDialog = false) }
    }

    fun shareGeneratedQr(bitmap: Bitmap, label: String) {
        viewModelScope.launch {
            runCatching {
                val safe = sanitizeFileName(label).ifBlank { "papersnap-qr" }
                repository.exportBitmapPngToCache("$safe.png", bitmap)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        showQrGeneratorDialog = false,
                        shareImagesRequest = ShareImagesRequest(listOf(file), "image/png")
                    )
                }
            }.onFailure {
                showToast("Could not export QR image")
            }
        }
    }

    fun saveGeneratedQrAsStamp(bitmap: Bitmap, label: String) {
        viewModelScope.launch {
            val fileName = repository.saveGeneratedQrAsStamp(bitmap)
            if (fileName == null) {
                showToast("Could not save QR stamp")
                return@launch
            }
            val newSig = SavedSignature(
                id = "qr_${UUID.randomUUID().toString().take(8)}",
                name = label.ifBlank { "QR Stamp" },
                imageFileName = fileName,
                kind = SignatureKind.STAMP,
                details = "Generated offline QR stamp"
            )
            val updated = _uiState.value.savedSignatures + newSig
            repository.saveSignatures(updated)
            val nextBitmaps = _uiState.value.signatureBitmaps + (newSig.id to bitmap.copy(Bitmap.Config.ARGB_8888, false))
            _uiState.update {
                it.copy(
                    savedSignatures = updated,
                    signatureBitmaps = nextBitmaps,
                    showQrGeneratorDialog = false,
                    toastMessage = "Saved \"${newSig.name}\" to Stamps"
                )
            }
        }
    }

    fun openExpenseDashboardDialog() {
        _uiState.update { it.copy(showExpenseDashboardDialog = true) }
    }

    fun dismissExpenseDashboardDialog() {
        _uiState.update { it.copy(showExpenseDashboardDialog = false) }
    }

    fun exportExpenseDashboardCsv() {
        val summary = ExpenseAnalytics.summarize(_uiState.value.documents)
        viewModelScope.launch {
            runCatching {
                val csv = ExpenseAnalytics.toCsv(summary)
                repository.exportPlainTextCacheFile("papersnap-expenses-gst.csv", csv)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        showExpenseDashboardDialog = false,
                        shareImagesRequest = ShareImagesRequest(listOf(file), "text/csv")
                    )
                }
            }.onFailure {
                showToast("CSV export failed")
            }
        }
    }

    fun exportTxtOrMd(asMarkdown: Boolean) {
        val fmt = if (asMarkdown) ExportFormat.MD else ExportFormat.TXT
        performExportAction(fmt, saveToDevice = false)
    }

    fun removeDuplicatePagesInActiveDoc(dupIds: Set<Long>) {
        if (dupIds.isEmpty()) return
        val snap = _uiState.value
        val toDelete = snap.pages.filter { it.id in dupIds }
        val kept = snap.pages.filterNot { it.id in dupIds }
        if (kept.isEmpty()) return
        viewModelScope.launch {
            toDelete.forEach { repository.deletePageFiles(it) }
            _uiState.update { state ->
                val nextSel = state.selectedPageId?.takeIf { id -> kept.any { it.id == id } } ?: kept.first().id
                state.copy(
                    pages = kept,
                    selectedPageId = nextSel,
                    toastMessage = "Removed ${toDelete.size} duplicate page(s)"
                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            scheduleLibrarySave()
        }
    }

    fun toggleRecordVoiceMemo() {
        val doc = _uiState.value.activeDocument ?: return
        if (voiceMemoRecorder.isRecording) {
            val saved = voiceMemoRecorder.stopRecording(discard = false)
            _uiState.update { it.copy(isRecordingVoiceMemo = false) }
            if (saved != null) {
                val oldMemo = doc.voiceMemoFileName
                viewModelScope.launch {
                    if (!oldMemo.isNullOrBlank()) repository.deleteVoiceMemoFile(oldMemo)
                    _uiState.update { st ->
                        val updatedDocs = st.documents.map {
                            if (it.id == doc.id) it.copy(voiceMemoFileName = saved.name, updatedAtMillis = System.currentTimeMillis())
                            else it
                        }
                        st.copy(documents = updatedDocs, toastMessage = "Voice memo saved")
                    }
                    scheduleLibrarySave()
                }
            } else {
                showToast("Recording discarded")
            }
        } else {
            val started = voiceMemoRecorder.startRecording(repository.voiceMemosDirectory())
            if (started != null) {
                _uiState.update { it.copy(isRecordingVoiceMemo = true, isPlayingVoiceMemo = false, toastMessage = "Recording voice memo…") }
            } else {
                showToast("Could not start microphone recording")
            }
        }
    }

    fun togglePlayVoiceMemo() {
        val doc = _uiState.value.activeDocument ?: return
        val memoName = doc.voiceMemoFileName ?: return
        if (voiceMemoRecorder.isPlaying) {
            voiceMemoRecorder.stopPlayback()
            _uiState.update { it.copy(isPlayingVoiceMemo = false) }
            return
        }
        val file = repository.voiceMemoFile(memoName)
        val started = voiceMemoRecorder.playFile(file) {
            _uiState.update { it.copy(isPlayingVoiceMemo = false) }
        }
        _uiState.update { it.copy(isPlayingVoiceMemo = started) }
        if (!started) showToast("Voice memo file missing")
    }

    fun deleteVoiceMemo() {
        val doc = _uiState.value.activeDocument ?: return
        val memoName = doc.voiceMemoFileName ?: return
        voiceMemoRecorder.stopPlayback()
        viewModelScope.launch {
            repository.deleteVoiceMemoFile(memoName)
            _uiState.update { st ->
                val updatedDocs = st.documents.map {
                    if (it.id == doc.id) it.copy(voiceMemoFileName = null, updatedAtMillis = System.currentTimeMillis())
                    else it
                }
                st.copy(documents = updatedDocs, isPlayingVoiceMemo = false, toastMessage = "Voice memo deleted")
            }
            scheduleLibrarySave()
        }
    }

    fun checkForAppUpdates() {
        if (_uiState.value.updateChecking) return
        viewModelScope.launch {
            _uiState.update { it.copy(updateChecking = true, updateCheckStatus = "Checking GitHub Releases…", updateReleaseUrl = null) }
            UpdateChecker.checkLatestRelease().onSuccess { info ->
                _uiState.update {
                    it.copy(
                        updateChecking = false,
                        updateCheckStatus = if (info.isUpdateAvailable) {
                            "Update available: v${info.latestVersion} (installed v${info.currentVersion})"
                        } else {
                            "Up to date (v${info.currentVersion})"
                        },
                        updateReleaseUrl = if (info.isUpdateAvailable) info.releaseUrl else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateChecking = false,
                        updateCheckStatus = "Could not check updates: ${err.message ?: "offline"}",
                        updateReleaseUrl = null
                    )
                }
            }
        }
    }

    // --- v1.3.0 Features ---

    fun openReorderDialog() {
        if (_uiState.value.pages.size >= 2) {
            _uiState.update { it.copy(showReorderDialog = true) }
        }
    }

    fun dismissReorderDialog() {
        _uiState.update { it.copy(showReorderDialog = false) }
    }

    fun applyReorderedPages(reordered: List<DocumentPage>) {
        if (reordered.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                pages = reordered,
                showReorderDialog = false,
                toastMessage = "Page order updated"
            ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
        }
        scheduleLibrarySave()
    }

    fun openDocumentViewer() {
        if (_uiState.value.pages.isNotEmpty()) {
            _uiState.update { it.copy(showDocumentViewer = true) }
        }
    }

    fun dismissDocumentViewer() {
        _uiState.update { it.copy(showDocumentViewer = false) }
    }

    fun openMarginTrimDialog() {
        if (_uiState.value.pages.isNotEmpty()) {
            _uiState.update { it.copy(showMarginTrimDialog = true) }
        }
    }

    fun dismissMarginTrimDialog() {
        _uiState.update { it.copy(showMarginTrimDialog = false) }
    }

    fun applyMarginTrim(topPct: Int, bottomPct: Int, leftPct: Int, rightPct: Int, applyAll: Boolean) {
        val snap = _uiState.value
        val targets = if (applyAll) snap.pages else listOfNotNull(snap.selectedPage)
        if (targets.isEmpty()) return
        _uiState.update { it.copy(showMarginTrimDialog = false, busyMessage = "Trimming margins…") }
        viewModelScope.launch {
            val results = repository.trimMarginsOnPages(targets, topPct, bottomPct, leftPct, rightPct)
            val resultMap = results.toMap()
            _uiState.update { state ->
                val updatedPages = state.pages.map { p ->
                    val res = resultMap[p.id] ?: return@map p
                    p.copy(
                        originalFileName = res.originalFileName,
                        cropApplied = true,
                        widthPx = res.widthPx,
                        heightPx = res.heightPx,
                        revision = p.revision + 1
                    )
                }
                state.copy(
                    pages = updatedPages,
                    busyMessage = null,
                    toastMessage = "Trimmed margins on ${results.size} page(s)"
                ).withActiveSynced(touchTimestamp = true, clearExportedPdf = true)
            }
            scheduleLibrarySave()
        }
    }

    fun openBatchWatermarkDialog(docIds: Set<String>) {
        if (docIds.isNotEmpty()) {
            _uiState.update { it.copy(batchWatermarkTargetIds = docIds) }
        }
    }

    fun dismissBatchWatermarkDialog() {
        _uiState.update { it.copy(batchWatermarkTargetIds = null) }
    }

    fun applyBatchWatermark(docIds: Set<String>, text: String, signatureId: String?, position: WatermarkPosition) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedDocs = state.documents.map { doc ->
                if (doc.id in docIds) {
                    doc.copy(
                        pdfSettings = doc.pdfSettings.copy(
                            watermarkText = text,
                            watermarkSignatureId = signatureId,
                            watermarkPosition = position
                        ),
                        lastExportedPdfPath = null,
                        updatedAtMillis = now
                    )
                } else doc
            }
            val nextPdfSettings = if (state.activeDocumentId in docIds) {
                state.pdfSettings.copy(
                    watermarkText = text,
                    watermarkSignatureId = signatureId,
                    watermarkPosition = position
                )
            } else state.pdfSettings
            state.copy(
                documents = updatedDocs,
                pdfSettings = nextPdfSettings,
                batchWatermarkTargetIds = null,
                toastMessage = "Applied watermark to ${docIds.size} doc(s)"
            )
        }
        scheduleLibrarySave()
    }

    fun openExpiryChecklistDialog() {
        _uiState.update { it.copy(showExpiryChecklistDialog = true) }
    }

    fun dismissExpiryChecklistDialog() {
        _uiState.update { it.copy(showExpiryChecklistDialog = false) }
    }

    private var appBackgroundedAtMillis: Long? = null

    fun onAppBackgrounded() {
        appBackgroundedAtMillis = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val st = _uiState.value
        val bgAt = appBackgroundedAtMillis
        appBackgroundedAtMillis = null
        if (st.loaded && st.appSettings.isSecurityLockActive() && st.isAppUnlocked) {
            if (SecurityLock.shouldLockOnResume(bgAt, System.currentTimeMillis(), st.appSettings.appLockTimeout)) {
                _uiState.update { it.copy(isAppUnlocked = false) }
            }
        }
    }

    private fun persistOcrBoxesAsync() {
        val snapshot = ocrLineBoxesByPage.toMap()
        viewModelScope.launch { repository.savePersistedOcrBoxes(snapshot) }
    }

    fun selectPageByIndex(index: Int) {
        val target = _uiState.value.pages.getOrNull(index) ?: return
        selectPage(target.id)
    }

    fun updateFolderNamingTemplate(folderId: String, template: String) {
        val cur = _uiState.value.appSettings
        val nextMap = cur.folderNamingTemplates.toMutableMap()
        val clean = template.trim()
        if (clean.isEmpty()) nextMap.remove(folderId) else nextMap[folderId] = clean
        updateAppSettings(cur.copy(folderNamingTemplates = nextMap))
    }

    fun openVersionHistoryDialog() {
        viewModelScope.launch {
            val snaps = repository.loadPageSnapshots()
            _uiState.update { it.copy(pageSnapshots = snaps, showVersionHistoryDialog = true) }
        }
    }

    fun dismissVersionHistoryDialog() {
        _uiState.update { it.copy(showVersionHistoryDialog = false) }
    }

    fun saveCurrentPageSnapshot() {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            val updated = repository.recordPageSnapshot(page, "Manual snapshot")
            _uiState.update { it.copy(pageSnapshots = updated, toastMessage = "Snapshot saved for ${page.name}") }
        }
    }

    fun restoreSnapshotOnSelected(snapshot: com.papersnap.studio.core.PageSnapshotInfo) {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            val dims = repository.restorePageSnapshot(page, snapshot)
            if (dims != null) {
                updateSelected(recordHistory = true) { cur ->
                    cur.copy(widthPx = dims.first, heightPx = dims.second, revision = cur.revision + 1)
                }
                _uiState.update { it.copy(showVersionHistoryDialog = false, toastMessage = "Restored: ${snapshot.label}") }
            } else {
                showToast("Snapshot file unavailable")
            }
        }
    }

    fun deskewSelectedPage() {
        val page = _uiState.value.selectedPage ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Checking page tilt…") }
            val res = repository.deskewPageFile(page)
            val snaps = repository.loadPageSnapshots()
            _uiState.update { it.copy(busyMessage = null, pageSnapshots = snaps) }
            if (res == null) {
                showToast("Could not deskew page")
                return@launch
            }
            val (angle, w, h) = res
            if (angle == 0f) {
                showToast("Page is already straight")
            } else {
                updateSelected(recordHistory = true) { cur ->
                    cur.copy(rot = 0, widthPx = w, heightPx = h, revision = cur.revision + 1)
                }
                showToast("Auto-deskewed ${String.format(Locale.US, "%+.1f", angle)}°")
            }
        }
    }

    fun exportZipBundleAndShare() {
        val snap = _uiState.value
        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page first")
            return
        }
        val title = snap.activeDocument?.title ?: snap.pdfSettings.fileName
        viewModelScope.launch {
            _uiState.update { it.copy(exportBusy = true, exportStatus = "Building ZIP bundle…") }
            runCatching {
                repository.exportZipBundle(title, docId, targetPages, snap.pdfSettings, snap.signaturesMap)
            }.onSuccess { zipFile ->
                _uiState.update {
                    it.copy(
                        exportBusy = false,
                        exportStatus = "ZIP bundle ready: ${zipFile.name}",
                        shareImagesRequest = ShareImagesRequest(listOf(zipFile), "application/zip"),
                        toastMessage = "ZIP bundle created"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(exportBusy = false, toastMessage = "ZIP export failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun ocrLineBoxesSnapshot(): Map<Long, List<OcrLineBox>> = ocrLineBoxesByPage.toMap()

    fun openComparePagesDialog() {
        if (_uiState.value.pages.size < 2) {
            showToast("Add at least 2 pages to compare")
            return
        }
        _uiState.update { it.copy(showComparePagesDialog = true) }
    }

    fun dismissComparePagesDialog() {
        _uiState.update { it.copy(showComparePagesDialog = false) }
    }

    fun openSplitDocDialog() {
        if (_uiState.value.pages.size < 2) {
            showToast("Add at least 2 pages to split")
            return
        }
        _uiState.update { it.copy(showSplitDocDialog = true) }
    }

    fun dismissSplitDocDialog() {
        _uiState.update { it.copy(showSplitDocDialog = false) }
    }

    fun splitActiveDocByBookmarks() {
        val snap = _uiState.value
        val srcDoc = snap.activeDocument ?: return
        val chunks = com.papersnap.studio.core.PdfSplitPlanner.planByBookmarks(srcDoc.title, srcDoc.pages)
        if (chunks.isEmpty()) {
            showToast("Add bookmark titles on at least 2 pages first")
            return
        }
        createSplitDocuments(srcDoc, chunks)
    }

    fun splitActiveDocByBlankPages() {
        val snap = _uiState.value
        val srcDoc = snap.activeDocument ?: return
        if (srcDoc.pages.size < 3) {
            showToast("Need at least 3 pages with a blank divider page")
            return
        }
        val sigMap = snap.signaturesMap
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Detecting blank divider pages…") }
            val blankIndices = mutableSetOf<Int>()
            srcDoc.pages.forEachIndexed { idx, page ->
                val bmp = repository.loadEnhancedBitmap(page, maxSide = 220, signatures = sigMap)
                if (bmp != null) {
                    val pixels = IntArray(bmp.width * bmp.height)
                    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                    val isBlank = com.papersnap.studio.core.PdfSplitPlanner.isBlankPage(pixels, bmp.width, bmp.height)
                    bmp.recycle()
                    if (isBlank) blankIndices.add(idx)
                }
            }
            val chunks = com.papersnap.studio.core.PdfSplitPlanner.planByBlankPages(srcDoc.title, srcDoc.pages.size, blankIndices)
            _uiState.update { it.copy(busyMessage = null) }
            if (chunks.isEmpty()) {
                showToast("No blank divider page detected inside document")
                return@launch
            }
            createSplitDocuments(srcDoc, chunks)
        }
    }

    private fun createSplitDocuments(
        srcDoc: SavedDocument,
        chunks: List<com.papersnap.studio.core.SplitChunk>
    ) {
        val now = System.currentTimeMillis()
        val newDocs = chunks.mapIndexed { i, chunk ->
            val chunkPages = chunk.pageIndices.mapNotNull { idx ->
                val p = srcDoc.pages.getOrNull(idx) ?: return@mapNotNull null
                p.copy(id = now + i * 10_000L + idx)
            }
            SavedDocument(
                id = UUID.randomUUID().toString(),
                title = chunk.title,
                pages = chunkPages,
                selectedPageId = chunkPages.firstOrNull()?.id,
                nextPageId = now + i * 10_000L + chunkPages.size + 10L,
                folderId = srcDoc.folderId,
                tags = srcDoc.tags,
                createdAtMillis = now + i,
                updatedAtMillis = now + i
            )
        }
        _uiState.update { state ->
            state.copy(
                documents = newDocs + state.documents,
                showSplitDocDialog = false,
                toastMessage = "Created ${newDocs.size} split document(s)"
            )
        }
        scheduleLibrarySave()
    }

    fun prepareLanTransferForActivePdf() {
        val snap = _uiState.value
        val existing = snap.lastExport
        if (existing != null && File(existing.absolutePath).exists()) {
            _uiState.update { it.copy(lanTransferTarget = existing.absolutePath to existing.fileName) }
            return
        }
        val docId = snap.activeDocumentId ?: return
        val targetPages = snap.exportablePages
        if (targetPages.isEmpty()) {
            showToast("Select at least 1 page first")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busyMessage = "Preparing PDF for Wi-Fi transfer…") }
            runCatching {
                repository.exportPdf(
                    pages = targetPages,
                    settings = snap.pdfSettings,
                    documentId = docId,
                    signatures = snap.signaturesMap
                )
            }.onSuccess { export ->
                _uiState.update {
                    it.copy(
                        busyMessage = null,
                        lastExport = export,
                        lanTransferTarget = export.absolutePath to export.fileName
                    ).withActiveSynced(touchTimestamp = true, clearExportedPdf = false)
                }
                scheduleLibrarySave()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(busyMessage = null, toastMessage = "Transfer prep failed: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun dismissLanTransfer() {
        _uiState.update { it.copy(lanTransferTarget = null) }
    }

    fun exportQrInventoryCsv(groupDuplicates: Boolean) {
        val text = _uiState.value.qrLogText
        val entries = com.papersnap.studio.core.QrInventoryExporter.parseEntries(text, groupDuplicates)
        if (entries.isEmpty()) {
            showToast("No QR entries to export")
            return
        }
        val csv = com.papersnap.studio.core.QrInventoryExporter.toCsv(entries, includeCount = groupDuplicates)
        viewModelScope.launch {
            runCatching {
                repository.exportPlainTextCacheFile("papersnap-qr-inventory.csv", csv)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        shareImagesRequest = ShareImagesRequest(listOf(file), "text/csv"),
                        toastMessage = "Exported ${entries.size} QR row(s) as CSV"
                    )
                }
            }.onFailure {
                showToast("QR CSV export failed")
            }
        }
    }

    fun exportQrInventoryXlsx(groupDuplicates: Boolean) {
        val text = _uiState.value.qrLogText
        val entries = com.papersnap.studio.core.QrInventoryExporter.parseEntries(text, groupDuplicates)
        if (entries.isEmpty()) {
            showToast("No QR entries to export")
            return
        }
        val bytes = com.papersnap.studio.core.QrInventoryExporter.toXlsxBytes(entries, includeCount = groupDuplicates)
        viewModelScope.launch {
            runCatching {
                repository.exportBinaryCacheFile("papersnap-qr-inventory.xlsx", bytes)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        shareImagesRequest = ShareImagesRequest(
                            listOf(file),
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        ),
                        toastMessage = "Exported ${entries.size} QR row(s) as Excel"
                    )
                }
            }.onFailure {
                showToast("QR Excel export failed")
            }
        }
    }

    fun snoozeDocumentExpiry(docId: String, days: Int) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedDocs = state.documents.map { doc ->
                val curExp = doc.expiryDateMillis
                if (doc.id == docId && curExp != null) {
                    doc.copy(
                        expiryDateMillis = ExpiryReminderHelper.snoozeByDays(curExp, days, now),
                        renewedAtMillis = null,
                        updatedAtMillis = now
                    )
                } else doc
            }
            state.copy(documents = updatedDocs, toastMessage = "Snoozed reminder +${days}d")
        }
        scheduleLibrarySave()
    }

    fun toggleDocumentRepeatYearly(docId: String, repeat: Boolean) {
        val now = System.currentTimeMillis()
        _uiState.update { state ->
            val updatedDocs = state.documents.map { doc ->
                if (doc.id == docId) doc.copy(repeatYearly = repeat, updatedAtMillis = now) else doc
            }
            state.copy(
                documents = updatedDocs,
                toastMessage = if (repeat) "Yearly repeat enabled" else "Yearly repeat disabled"
            )
        }
        scheduleLibrarySave()
    }

    fun saveFormTemplate(name: String, annotations: List<PageAnnotation>) {
        val clean = name.trim().take(24)
        if (clean.isEmpty() || annotations.isEmpty()) return
        val tpl = com.papersnap.studio.core.FormFillTemplate(
            id = UUID.randomUUID().toString(),
            name = clean,
            annotations = annotations.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        val cur = _uiState.value.appSettings
        updateAppSettings(cur.copy(formTemplates = (listOf(tpl) + cur.formTemplates).take(12)))
        showToast("Saved template \"$clean\"")
    }

    fun deleteFormTemplate(id: String) {
        val cur = _uiState.value.appSettings
        updateAppSettings(cur.copy(formTemplates = cur.formTemplates.filterNot { it.id == id }))
        showToast("Template removed")
    }

    fun toggleDocumentRenewed(docId: String, renewed: Boolean) {
        val now = System.currentTimeMillis()
        var rolledOver = false
        _uiState.update { state ->
            val updatedDocs = state.documents.map { doc ->
                if (doc.id == docId) {
                    if (renewed && doc.repeatYearly && doc.expiryDateMillis != null) {
                        rolledOver = true
                        doc.copy(
                            expiryDateMillis = ExpiryReminderHelper.advanceOneYear(doc.expiryDateMillis),
                            renewedAtMillis = null,
                            updatedAtMillis = now
                        )
                    } else {
                        doc.copy(
                            renewedAtMillis = if (renewed) now else null,
                            updatedAtMillis = now
                        )
                    }
                } else doc
            }
            state.copy(
                documents = updatedDocs,
                toastMessage = when {
                    rolledOver -> "Renewed! Next reminder moved +1 year"
                    renewed -> "Marked as renewed"
                    else -> "Marked as pending renewal"
                }
            )
        }
        scheduleLibrarySave()
    }

    fun exportExpiryCalendarIcs() {
        val ics = IcsCalendarExporter.buildExpiryCalendar(_uiState.value.documents)
        viewModelScope.launch {
            runCatching {
                repository.exportPlainTextCacheFile("papersnap-expiries.ics", ics)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        showExpiryChecklistDialog = false,
                        shareImagesRequest = ShareImagesRequest(listOf(file), "text/calendar"),
                        toastMessage = "Expiry calendar exported (.ics)"
                    )
                }
            }.onFailure {
                showToast("Could not export .ics calendar")
            }
        }
    }

    fun cleanSelectedPageOcrText() {
        val page = _uiState.value.selectedPage ?: return
        if (page.text.isBlank()) return
        val cleaned = OcrTextCleaner.clean(page.text)
        if (cleaned == page.text) {
            showToast("OCR text already looks clean")
        } else {
            updateSelected(recordHistory = true) { it.copy(text = cleaned) }
            showToast("Cleaned OCR text (IDs, currency & spacing)")
        }
    }

    fun exportStructuredTableCsvAndShare() {
        val snap = _uiState.value
        val selected = DocumentLibraryCodec.filterExportablePages(snap.pages, snap.excludedExportPageIds)
        if (selected.isEmpty()) {
            showToast("Select at least 1 page to export table")
            return
        }
        val title = snap.activeDocument?.title ?: "Scan"
        viewModelScope.launch {
            _uiState.update { it.copy(exportBusy = true) }
            runCatching {
                repository.exportStructuredTableCsv(title, selected)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        exportBusy = false,
                        shareImagesRequest = ShareImagesRequest(listOf(file), "text/csv"),
                        toastMessage = "Exported table CSV"
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(exportBusy = false, toastMessage = "Table CSV export failed") }
            }
        }
    }

    fun exportSignaturePng(sig: SavedSignature) {
        viewModelScope.launch {
            runCatching {
                repository.exportSignatureAsTransparentPng(sig)
            }.onSuccess { file ->
                _uiState.update {
                    it.copy(
                        shareImagesRequest = ShareImagesRequest(listOf(file), "image/png"),
                        toastMessage = "Exported transparent PNG"
                    )
                }
            }.onFailure {
                showToast("Could not export signature PNG")
            }
        }
    }

    private fun formatBytesShort(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }
}
