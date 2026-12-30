package com.papersnap.studio.core

enum class EnhancementFilter(val wireValue: String, val label: String) {
    ORIGINAL("original", "Original"),
    WHITEPAPER("whitepaper", "Whitepaper"),
    WHITEBOARD("whiteboard", "Whiteboard"),
    GRAY("gray", "Grayscale"),
    BW("bw", "B&W"),
    COLOR("color", "Color boost");

    companion object {
        fun fromWire(value: String?): EnhancementFilter =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: ORIGINAL
    }
}

enum class PaperSize(val wireValue: String, val label: String) {
    A4("a4", "A4"),
    LETTER("letter", "Letter"),
    FIT_IMAGE("fit", "Fit image")
}

enum class PageOrientation(val wireValue: String, val label: String) {
    AUTO("auto", "Auto"),
    PORTRAIT("portrait", "Portrait"),
    LANDSCAPE("landscape", "Landscape")
}

enum class PageMargin(val points: Double, val label: String) {
    NORMAL(18.0, "Normal"),
    WIDE(36.0, "Wide"),
    NONE(0.0, "None")
}

enum class PagesPerSheet(val count: Int, val label: String) {
    ONE(1, "1"),
    TWO(2, "2"),
    FOUR(4, "4");

    companion object {
        fun fromCount(count: Int): PagesPerSheet =
            entries.firstOrNull { it.count == count } ?: ONE
    }
}

enum class ThemeMode(val wireValue: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromWire(value: String?): ThemeMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

enum class ExportImageFormat(val extension: String, val mimeType: String, val label: String) {
    JPEG("jpg", "image/jpeg", "JPEG"),
    PNG("png", "image/png", "PNG")
}

data class PointD(val x: Double, val y: Double)

data class DocumentFolder(
    val id: String,
    val name: String,
    val colorHex: Long
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultFilter: EnhancementFilter = EnhancementFilter.ORIGINAL,
    val autoCaptureEnabled: Boolean = false,
    val promptCropAfterCapture: Boolean = true,
    val magnifierSensitivity: Float = 0.65f,
    val namingDatePattern: String = "dd MMM, HH:mm",
    val language: AppLanguage = AppLanguage.EN,
    val ocrLanguage: OcrLanguage = OcrLanguage.LATIN,
    val appLockEnabled: Boolean = false,
    val appPinHash: String? = null,
    val useBiometricLock: Boolean = true,
    val useDeviceCredential: Boolean = false,
    val autoEmptyTrashDays: Int = 30,
    val volumeShutterEnabled: Boolean = true,
    val stripExifOnExport: Boolean = true,
    val lastExportFormat: ExportFormat = ExportFormat.PDF,
    val defaultSaveFolderUri: String? = null,
    val defaultSaveFolderLabel: String? = null,
    val backupReminderDays: Int = 0,
    val lastBackupMillis: Long = 0L,
    val defaultSignatureId: String? = null,
    val defaultStampId: String? = null,
    val activeScanProfile: ScanProfile = ScanProfile.GENERAL,
    val namingTemplate: String = DocumentNamingHelper.DEFAULT_TEMPLATE,
    val quickScanFolderId: String? = null,
    val backupFileNameTemplate: String = BackupFileNaming.DEFAULT_TEMPLATE,
    val autoBackupEnabled: Boolean = false,
    val autoBackupDays: Int = 7,
    val smartAutoClassify: Boolean = true,
    val formFullName: String = "",
    val formPhone: String = "",
    val formEmail: String = "",
    val formAddress: String = "",
    val formGstin: String = "",
    val accentTheme: AccentTheme = AccentTheme.EMERALD,
    val autoBackupKeepCount: Int = 0,
    val appLockSecretType: LockSecretType = LockSecretType.PIN,
    val appPinLength: Int = 4,
    val vaultSeparateLockEnabled: Boolean = false,
    val vaultSecretHash: String? = null,
    val vaultSecretType: LockSecretType = LockSecretType.PIN,
    val vaultPinLength: Int = 4,
    val vaultUseBiometric: Boolean = true,
    val vaultUseDeviceCredential: Boolean = false,
    val ocrHandwritingMode: Boolean = false,
    val cropSensitivity: Int = 50,
    val appLockTimeout: AppLockTimeout = AppLockTimeout.ONE_MIN,
    val formTemplates: List<FormFillTemplate> = emptyList(),
    val blockScreenshots: Boolean = false,
    val folderNamingTemplates: Map<String, String> = emptyMap()
)

data class StorageBreakdown(
    val scanBytes: Long = 0L,
    val originalBackupBytes: Long = 0L,
    val signatureBytes: Long = 0L,
    val tempBytes: Long = 0L,
    val trashBytes: Long = 0L,
    val originalBackupCount: Int = 0,
    val trashDocCount: Int = 0
) {
    val totalBytes: Long get() = scanBytes + originalBackupBytes + signatureBytes + tempBytes
}

data class DocumentPage(
    val id: Long,
    val name: String,
    val fileName: String,
    val rot: Int = 0,
    val filter: EnhancementFilter = EnhancementFilter.ORIGINAL,
    val contrast: Int = 100,
    val bright: Int = 100,
    val saturation: Int = 100,
    val sharpness: Int = 0,
    val antiGlare: Boolean = false,
    val autoWhiteBalance: Boolean = false,
    val bwThreshold: Int = 145,
    val text: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val revision: Int = 0,
    val originalFileName: String? = null,
    val cropApplied: Boolean = false,
    val annotations: List<PageAnnotation> = emptyList(),
    val pageHash: String = "",
    val bookmarkTitle: String = ""
)

data class PdfExportSettings(
    val fileName: String = "papersnap-scan",
    val paperSize: PaperSize = PaperSize.A4,
    val orientation: PageOrientation = PageOrientation.AUTO,
    val qualityPercent: Int = 88,
    val margin: PageMargin = PageMargin.NORMAL,
    val pagesPerSheet: PagesPerSheet = PagesPerSheet.ONE,
    val addPageNumbers: Boolean = true,
    val addTextLayer: Boolean = false,
    val targetMaxSizeKb: Int = 0,
    val headerText: String = "",
    val footerText: String = "",
    val watermarkText: String = "",
    val addDateStamp: Boolean = false,
    val watermarkSignatureId: String? = null,
    val watermarkPosition: WatermarkPosition = WatermarkPosition.DIAGONAL,
    val watermarkOpacity: Float = 0.25f,
    val watermarkAngleDeg: Float = -32f,
    val addBookmarks: Boolean = true,
    val darkReadingMode: Boolean = false,
    val bookletMode: Boolean = false
)

data class PdfVectorStamp(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val colorArgb: Long,
    val transparentBg: Boolean = false
)

data class PdfVectorStroke(
    val colorArgb: Long,
    val strokeWidthNorm: Float,
    val points: List<NormPoint>
)

data class PdfPageImage(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val text: String,
    val bookmarkTitle: String = "",
    val vectorStamps: List<PdfVectorStamp> = emptyList(),
    val vectorStrokes: List<PdfVectorStroke> = emptyList()
)

data class PdfFilePageImage(
    val jpegFile: java.io.File,
    val width: Int,
    val height: Int,
    val text: String,
    val bookmarkTitle: String = "",
    val vectorStamps: List<PdfVectorStamp> = emptyList(),
    val vectorStrokes: List<PdfVectorStroke> = emptyList()
)

data class ExportResult(
    val fileName: String,
    val absolutePath: String,
    val pageCount: Int,
    val sizeBytes: Long,
    val isEncrypted: Boolean = false
)

fun sanitizeFileName(raw: String): String {
    val cleaned = raw
        .ifBlank { "papersnap" }
        .replace(Regex("[\\\\/:*?\"<>|]"), "-")
        .trim()
        .replace(Regex("\\s+"), "-")
        .replace(Regex("-+"), "-")
        .trim('-')
    return cleaned.ifBlank { "papersnap" }
}
