package com.papersnap.studio.core

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class DocumentSortOrder(val label: String) {
    RECENT("Recent"),
    NAME("Name"),
    PAGES("Pages")
}

sealed class LibraryFilter {
    data object All : LibraryFilter()
    data object Favorites : LibraryFilter()
    data object Vault : LibraryFilter()
    data object Trash : LibraryFilter()
    data class Folder(val folderId: String) : LibraryFilter()
    data class Tag(val tag: String) : LibraryFilter()
}

data class SavedDocument(
    val id: String,
    val title: String,
    val pages: List<DocumentPage> = emptyList(),
    val selectedPageId: Long? = null,
    val nextPageId: Long = 1L,
    val pdfSettings: PdfExportSettings = PdfExportSettings(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = createdAtMillis,
    val lastExportedPdfPath: String? = null,
    val lastExportedSizeBytes: Long = 0L,
    val folderId: String? = null,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val isLocked: Boolean = false,
    val tags: List<String> = emptyList(),
    val deletedAtMillis: Long? = null,
    val expiryDateMillis: Long? = null,
    val voiceMemoFileName: String? = null,
    val renewedAtMillis: Long? = null,
    val repeatYearly: Boolean = false
) {
    val pageCount: Int get() = pages.size
    val hasOcrText: Boolean get() = pages.any { it.text.isNotBlank() }
    val coverPage: DocumentPage? get() = pages.firstOrNull()
    val isTrashed: Boolean get() = deletedAtMillis != null
}

data class DocumentLibrarySnapshot(
    val documents: List<SavedDocument>,
    val activeDocumentId: String?,
    val folders: List<DocumentFolder> = DocumentLibraryCodec.defaultFolders()
)

object DocumentLibraryCodec {

    private const val LIBRARY_VERSION = 3

    val suggestedTags = listOf("Bills", "IDs", "Medical", "Tax", "Notes", "Work", "Receipts", "Education")

    fun defaultFolders(): List<DocumentFolder> = listOf(
        DocumentFolder("bills", "Bills", 0xFF146B57),
        DocumentFolder("ids", "IDs", 0xFF1D4ED8),
        DocumentFolder("notes", "Notes", 0xFFB45309),
        DocumentFolder("receipts", "Receipts", 0xFF9D174D)
    )

    fun encodeLibrary(snapshot: DocumentLibrarySnapshot): String {
        val docsArray = JSONArray()
        snapshot.documents.forEach { doc ->
            docsArray.put(encodeDocument(doc))
        }
        val foldersArray = JSONArray()
        snapshot.folders.forEach { f ->
            foldersArray.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("colorHex", f.colorHex)
                }
            )
        }
        return JSONObject().apply {
            put("version", LIBRARY_VERSION)
            put("activeDocumentId", snapshot.activeDocumentId ?: JSONObject.NULL)
            put("folders", foldersArray)
            put("documents", docsArray)
        }.toString()
    }

    fun decodeLibrary(
        jsonText: String,
        pageFileExists: (String) -> Boolean = { true },
        pdfFileExists: (String) -> Boolean = { true }
    ): DocumentLibrarySnapshot {
        val root = JSONObject(jsonText)
        val foldersArr = root.optJSONArray("folders")
        val folders = if (foldersArr != null) {
            buildList {
                for (i in 0 until foldersArr.length()) {
                    val f = foldersArr.optJSONObject(i) ?: continue
                    val fid = f.optString("id", "")
                    val fname = f.optString("name", "")
                    if (fid.isBlank() || fname.isBlank()) continue
                    add(DocumentFolder(fid, fname, f.optLong("colorHex", 0xFF146B57)))
                }
            }
        } else {
            defaultFolders()
        }

        val arr = root.optJSONArray("documents") ?: JSONArray()
        val docs = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                if (id.isBlank()) continue
                val pagesArr = obj.optJSONArray("pages") ?: JSONArray()
                val pages = decodePages(pagesArr, pageFileExists)
                val rawSel = if (obj.has("selectedPageId") && !obj.isNull("selectedPageId")) {
                    obj.optLong("selectedPageId")
                } else {
                    null
                }
                val sel = rawSel?.takeIf { sid -> pages.any { it.id == sid } } ?: pages.firstOrNull()?.id
                val maxId = pages.maxOfOrNull { it.id } ?: 0L
                val nextPageId = maxOf(obj.optLong("nextPageId", 1L), maxId + 1L)
                val pdfObj = obj.optJSONObject("pdfSettings")
                val pdfSettings = decodePdfSettings(pdfObj)
                val rawPdfPath = if (obj.has("lastExportedPdfPath") && !obj.isNull("lastExportedPdfPath")) {
                    obj.optString("lastExportedPdfPath").takeIf { it.isNotBlank() && pdfFileExists(it) }
                } else {
                    null
                }
                val createdAt = obj.optLong("createdAtMillis", System.currentTimeMillis())
                val updatedAt = obj.optLong("updatedAtMillis", createdAt)
                val folderId = if (obj.has("folderId") && !obj.isNull("folderId")) {
                    obj.optString("folderId").takeIf { it.isNotBlank() }
                } else {
                    null
                }
                val deletedAt = if (obj.has("deletedAtMillis") && !obj.isNull("deletedAtMillis")) {
                    obj.optLong("deletedAtMillis").takeIf { it > 0L }
                } else {
                    null
                }
                val expiryAt = if (obj.has("expiryDateMillis") && !obj.isNull("expiryDateMillis")) {
                    obj.optLong("expiryDateMillis").takeIf { it > 0L }
                } else {
                    null
                }
                val voiceMemoFileName = if (obj.has("voiceMemoFileName") && !obj.isNull("voiceMemoFileName")) {
                    obj.optString("voiceMemoFileName").takeIf { it.isNotBlank() }
                } else {
                    null
                }
                val renewedAt = if (obj.has("renewedAtMillis") && !obj.isNull("renewedAtMillis")) {
                    obj.optLong("renewedAtMillis").takeIf { it > 0L }
                } else {
                    null
                }
                val tagsArr = obj.optJSONArray("tags")
                val tags = if (tagsArr != null) {
                    buildList {
                        for (t in 0 until tagsArr.length()) {
                            val tag = tagsArr.optString(t, "").trim()
                            if (tag.isNotEmpty()) add(tag)
                        }
                    }.distinct()
                } else {
                    emptyList()
                }
                add(
                    SavedDocument(
                        id = id,
                        title = obj.optString("title", "Untitled scan").ifBlank { "Untitled scan" },
                        pages = pages,
                        selectedPageId = sel,
                        nextPageId = nextPageId,
                        pdfSettings = pdfSettings,
                        createdAtMillis = createdAt,
                        updatedAtMillis = updatedAt,
                        lastExportedPdfPath = rawPdfPath,
                        lastExportedSizeBytes = if (rawPdfPath != null) obj.optLong("lastExportedSizeBytes", 0L) else 0L,
                        folderId = folderId,
                        isFavorite = obj.optBoolean("isFavorite", false),
                        isPinned = obj.optBoolean("isPinned", false),
                        isLocked = obj.optBoolean("isLocked", false),
                        tags = tags,
                        deletedAtMillis = deletedAt,
                        expiryDateMillis = expiryAt,
                        voiceMemoFileName = voiceMemoFileName,
                        renewedAtMillis = renewedAt,
                        repeatYearly = obj.optBoolean("repeatYearly", false)
                    )
                )
            }
        }
        val rawActive = if (root.has("activeDocumentId") && !root.isNull("activeDocumentId")) {
            root.optString("activeDocumentId").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val activeId = rawActive?.takeIf { aid -> docs.any { it.id == aid && !it.isTrashed && !it.isLocked } }
            ?: docs.firstOrNull { !it.isTrashed && !it.isLocked }?.id
        return DocumentLibrarySnapshot(docs, activeId, folders)
    }

    fun decodePages(
        arr: JSONArray,
        pageFileExists: (String) -> Boolean = { true }
    ): List<DocumentPage> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val fileName = o.optString("fileName", "")
            if (fileName.isBlank() || !pageFileExists(fileName)) continue
            val origName = if (o.has("originalFileName") && !o.isNull("originalFileName")) {
                o.optString("originalFileName").takeIf { it.isNotBlank() && pageFileExists(it) }
            } else {
                null
            }
            add(
                DocumentPage(
                    id = o.optLong("id", i + 1L),
                    name = o.optString("name", "Scan ${i + 1}"),
                    fileName = fileName,
                    rot = ProjectJsonCodec.normalizeRotation(o.optInt("rot", 0)),
                    filter = EnhancementFilter.fromWire(o.optString("filter", "original")),
                    contrast = o.optInt("contrast", 100).coerceIn(70, 170),
                    bright = o.optInt("bright", 100).coerceIn(70, 140),
                    saturation = o.optInt("saturation", 100).coerceIn(0, 180),
                    sharpness = o.optInt("sharpness", 0).coerceIn(0, 100),
                    antiGlare = o.optBoolean("antiGlare", false),
                    autoWhiteBalance = o.optBoolean("autoWhiteBalance", false),
                    bwThreshold = o.optInt("bwThreshold", 145).coerceIn(60, 220),
                    text = o.optString("text", ""),
                    widthPx = o.optInt("widthPx", 0),
                    heightPx = o.optInt("heightPx", 0),
                    revision = o.optInt("revision", 0),
                    originalFileName = origName,
                    cropApplied = o.optBoolean("cropApplied", origName != null),
                    annotations = MarkupCodec.decodeAnnotations(o.optJSONArray("annotations")),
                    pageHash = o.optString("pageHash", ""),
                    bookmarkTitle = o.optString("bookmarkTitle", "")
                )
            )
        }
    }

    fun filterAndSort(
        documents: List<SavedDocument>,
        query: String,
        sortOrder: DocumentSortOrder,
        libraryFilter: LibraryFilter = LibraryFilter.All
    ): List<SavedDocument> {
        val scoped = when (libraryFilter) {
            LibraryFilter.All -> documents.filter { !it.isTrashed && !it.isLocked }
            LibraryFilter.Favorites -> documents.filter { !it.isTrashed && !it.isLocked && it.isFavorite }
            LibraryFilter.Vault -> documents.filter { !it.isTrashed && it.isLocked }
            LibraryFilter.Trash -> documents.filter { it.isTrashed }
            is LibraryFilter.Folder -> documents.filter { !it.isTrashed && !it.isLocked && it.folderId == libraryFilter.folderId }
            is LibraryFilter.Tag -> documents.filter { !it.isTrashed && !it.isLocked && it.tags.any { t -> t.equals(libraryFilter.tag, ignoreCase = true) } }
        }
        val needle = query.trim().lowercase(Locale.ROOT)
        val filtered = if (needle.isEmpty()) {
            scoped
        } else {
            scoped.filter { doc ->
                doc.title.lowercase(Locale.ROOT).contains(needle) ||
                    doc.tags.any { it.lowercase(Locale.ROOT).contains(needle) } ||
                    doc.pages.any { page ->
                        page.name.lowercase(Locale.ROOT).contains(needle) ||
                            page.text.lowercase(Locale.ROOT).contains(needle)
                    }
            }
        }
        return when (sortOrder) {
            DocumentSortOrder.RECENT -> filtered.sortedWith(
                compareByDescending<SavedDocument> { it.isPinned && libraryFilter != LibraryFilter.Trash }
                    .thenByDescending { it.isFavorite && libraryFilter != LibraryFilter.Trash }
                    .thenByDescending { it.deletedAtMillis ?: it.updatedAtMillis }
            )
            DocumentSortOrder.NAME -> filtered.sortedWith(
                compareByDescending<SavedDocument> { it.isPinned && libraryFilter != LibraryFilter.Trash }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            DocumentSortOrder.PAGES -> filtered.sortedWith(
                compareByDescending<SavedDocument> { it.isPinned && libraryFilter != LibraryFilter.Trash }
                    .thenByDescending { it.pageCount }
                    .thenByDescending { it.updatedAtMillis }
            )
        }
    }

    fun filterExportablePages(pages: List<DocumentPage>, excludedPageIds: Set<Long>): List<DocumentPage> =
        if (excludedPageIds.isEmpty()) pages else pages.filterNot { it.id in excludedPageIds }

    fun computeExcludedForSelection(pages: List<DocumentPage>, selectedPageIds: Set<Long>): Set<Long> =
        pages.map { it.id }.toSet() - selectedPageIds

    fun parsePageRangeIndices(spec: String, maxPages: Int): List<Int> {
        if (maxPages <= 0) return emptyList()
        val out = linkedSetOf<Int>()
        for (part in spec.split(",")) {
            val clean = part.trim()
            if (clean.isEmpty()) continue
            if (clean.contains("-")) {
                val bounds = clean.split("-")
                val a = bounds.getOrNull(0)?.trim()?.toIntOrNull() ?: continue
                val b = bounds.getOrNull(1)?.trim()?.toIntOrNull() ?: continue
                val lo = minOf(a, b).coerceAtLeast(1)
                val hi = maxOf(a, b).coerceAtMost(maxPages)
                for (p in lo..hi) out.add(p - 1)
            } else {
                val p = clean.toIntOrNull() ?: continue
                if (p in 1..maxPages) out.add(p - 1)
            }
        }
        return out.toList()
    }

    fun formatTreeFolderLabel(treeDocId: String): String {
        val clean = treeDocId.trim()
        if (clean.isEmpty()) return "Selected folder"
        val sepIdx = clean.indexOf(':')
        if (sepIdx < 0) return clean
        val volume = clean.substring(0, sepIdx)
        val path = clean.substring(sepIdx + 1).trim('/').ifBlank { "" }
        return when {
            volume.equals("primary", ignoreCase = true) && path.isEmpty() -> "Internal Storage"
            volume.equals("primary", ignoreCase = true) -> path
            path.isEmpty() -> "Storage ($volume)"
            else -> "$path ($volume)"
        }
    }

    fun encodeSettings(settings: AppSettings): String = JSONObject().apply {
        put("themeMode", settings.themeMode.wireValue)
        put("defaultFilter", settings.defaultFilter.wireValue)
        put("autoCaptureEnabled", settings.autoCaptureEnabled)
        put("promptCropAfterCapture", settings.promptCropAfterCapture)
        put("magnifierSensitivity", settings.magnifierSensitivity.toDouble())
        put("namingDatePattern", settings.namingDatePattern)
        put("language", settings.language.wireValue)
        put("ocrLanguage", settings.ocrLanguage.wireValue)
        put("appLockEnabled", settings.appLockEnabled)
        put("appPinHash", settings.appPinHash ?: JSONObject.NULL)
        put("useBiometricLock", settings.useBiometricLock)
        put("useDeviceCredential", settings.useDeviceCredential)
        put("autoEmptyTrashDays", settings.autoEmptyTrashDays)
        put("volumeShutterEnabled", settings.volumeShutterEnabled)
        put("stripExifOnExport", settings.stripExifOnExport)
        put("lastExportFormat", settings.lastExportFormat.wireValue)
        put("defaultSaveFolderUri", settings.defaultSaveFolderUri ?: JSONObject.NULL)
        put("defaultSaveFolderLabel", settings.defaultSaveFolderLabel ?: JSONObject.NULL)
        put("backupReminderDays", settings.backupReminderDays)
        put("lastBackupMillis", settings.lastBackupMillis)
        put("defaultSignatureId", settings.defaultSignatureId ?: JSONObject.NULL)
        put("defaultStampId", settings.defaultStampId ?: JSONObject.NULL)
        put("activeScanProfile", settings.activeScanProfile.wireValue)
        put("namingTemplate", settings.namingTemplate)
        put("quickScanFolderId", settings.quickScanFolderId ?: JSONObject.NULL)
        put("backupFileNameTemplate", settings.backupFileNameTemplate)
        put("autoBackupEnabled", settings.autoBackupEnabled)
        put("autoBackupDays", settings.autoBackupDays)
        put("smartAutoClassify", settings.smartAutoClassify)
        put("formFullName", settings.formFullName)
        put("formPhone", settings.formPhone)
        put("formEmail", settings.formEmail)
        put("formAddress", settings.formAddress)
        put("formGstin", settings.formGstin)
        put("accentTheme", settings.accentTheme.wireValue)
        put("autoBackupKeepCount", settings.autoBackupKeepCount)
        put("appLockSecretType", settings.appLockSecretType.wireValue)
        put("appPinLength", settings.appPinLength)
        put("vaultSeparateLockEnabled", settings.vaultSeparateLockEnabled)
        put("vaultSecretHash", settings.vaultSecretHash ?: JSONObject.NULL)
        put("vaultSecretType", settings.vaultSecretType.wireValue)
        put("vaultPinLength", settings.vaultPinLength)
        put("vaultUseBiometric", settings.vaultUseBiometric)
        put("vaultUseDeviceCredential", settings.vaultUseDeviceCredential)
        put("ocrHandwritingMode", settings.ocrHandwritingMode)
        put("cropSensitivity", settings.cropSensitivity)
        put("appLockTimeout", settings.appLockTimeout.wireValue)
        put("formTemplates", FormTemplateCodec.encodeTemplates(settings.formTemplates))
        put("blockScreenshots", settings.blockScreenshots)
        put("folderNamingTemplates", JSONObject().apply {
            settings.folderNamingTemplates.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
        })
    }.toString()

    fun decodeSettings(jsonText: String): AppSettings = runCatching {
        val o = JSONObject(jsonText)
        val rawHash = if (o.has("appPinHash") && !o.isNull("appPinHash")) {
            o.optString("appPinHash").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val rawVaultHash = if (o.has("vaultSecretHash") && !o.isNull("vaultSecretHash")) {
            o.optString("vaultSecretHash").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val rawFolderUri = if (o.has("defaultSaveFolderUri") && !o.isNull("defaultSaveFolderUri")) {
            o.optString("defaultSaveFolderUri").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val rawFolderLabel = if (rawFolderUri != null && o.has("defaultSaveFolderLabel") && !o.isNull("defaultSaveFolderLabel")) {
            o.optString("defaultSaveFolderLabel").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val rawDefaultSig = if (o.has("defaultSignatureId") && !o.isNull("defaultSignatureId")) {
            o.optString("defaultSignatureId").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val rawDefaultStamp = if (o.has("defaultStampId") && !o.isNull("defaultStampId")) {
            o.optString("defaultStampId").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val rawQuickFolder = if (o.has("quickScanFolderId") && !o.isNull("quickScanFolderId")) {
            o.optString("quickScanFolderId").takeIf { it.isNotBlank() }
        } else {
            null
        }
        val useDeviceCred = o.optBoolean("useDeviceCredential", false)
        val vaultUseDeviceCred = o.optBoolean("vaultUseDeviceCredential", false)
        AppSettings(
            themeMode = ThemeMode.fromWire(o.optString("themeMode", "system")),
            defaultFilter = EnhancementFilter.fromWire(o.optString("defaultFilter", "original")),
            autoCaptureEnabled = o.optBoolean("autoCaptureEnabled", false),
            promptCropAfterCapture = o.optBoolean("promptCropAfterCapture", true),
            magnifierSensitivity = o.optDouble("magnifierSensitivity", 0.65).toFloat().coerceIn(0.45f, 1.0f),
            namingDatePattern = o.optString("namingDatePattern", "dd MMM, HH:mm").ifBlank { "dd MMM, HH:mm" },
            language = AppLanguage.fromWire(o.optString("language", "en")),
            ocrLanguage = OcrLanguage.fromWire(o.optString("ocrLanguage", "latin")),
            appLockEnabled = o.optBoolean("appLockEnabled", false) && (rawHash != null || useDeviceCred),
            appPinHash = rawHash,
            useBiometricLock = o.optBoolean("useBiometricLock", true),
            useDeviceCredential = useDeviceCred,
            autoEmptyTrashDays = o.optInt("autoEmptyTrashDays", 30).coerceIn(0, 365),
            volumeShutterEnabled = o.optBoolean("volumeShutterEnabled", true),
            stripExifOnExport = o.optBoolean("stripExifOnExport", true),
            lastExportFormat = ExportFormat.fromWire(o.optString("lastExportFormat", "pdf")),
            defaultSaveFolderUri = rawFolderUri,
            defaultSaveFolderLabel = rawFolderLabel,
            backupReminderDays = o.optInt("backupReminderDays", 0).coerceIn(0, 365),
            lastBackupMillis = o.optLong("lastBackupMillis", 0L).coerceAtLeast(0L),
            defaultSignatureId = rawDefaultSig,
            defaultStampId = rawDefaultStamp,
            activeScanProfile = ScanProfile.fromWire(o.optString("activeScanProfile", "general")),
            namingTemplate = o.optString("namingTemplate", DocumentNamingHelper.DEFAULT_TEMPLATE)
                .ifBlank { DocumentNamingHelper.DEFAULT_TEMPLATE },
            quickScanFolderId = rawQuickFolder,
            backupFileNameTemplate = o.optString("backupFileNameTemplate", BackupFileNaming.DEFAULT_TEMPLATE)
                .ifBlank { BackupFileNaming.DEFAULT_TEMPLATE },
            autoBackupEnabled = o.optBoolean("autoBackupEnabled", false),
            autoBackupDays = o.optInt("autoBackupDays", 7).coerceIn(1, 365),
            smartAutoClassify = o.optBoolean("smartAutoClassify", true),
            formFullName = o.optString("formFullName", ""),
            formPhone = o.optString("formPhone", ""),
            formEmail = o.optString("formEmail", ""),
            formAddress = o.optString("formAddress", ""),
            formGstin = o.optString("formGstin", ""),
            accentTheme = AccentTheme.fromWire(o.optString("accentTheme", "emerald")),
            autoBackupKeepCount = o.optInt("autoBackupKeepCount", 0).coerceIn(0, 100),
            appLockSecretType = LockSecretType.fromWire(o.optString("appLockSecretType", "pin")),
            appPinLength = o.optInt("appPinLength", 4).coerceIn(4, 6),
            vaultSeparateLockEnabled = o.optBoolean("vaultSeparateLockEnabled", false) && (rawVaultHash != null || vaultUseDeviceCred),
            vaultSecretHash = rawVaultHash,
            vaultSecretType = LockSecretType.fromWire(o.optString("vaultSecretType", "pin")),
            vaultPinLength = o.optInt("vaultPinLength", 4).coerceIn(4, 6),
            vaultUseBiometric = o.optBoolean("vaultUseBiometric", true),
            vaultUseDeviceCredential = vaultUseDeviceCred,
            ocrHandwritingMode = o.optBoolean("ocrHandwritingMode", false),
            cropSensitivity = o.optInt("cropSensitivity", 50).coerceIn(0, 100),
            appLockTimeout = AppLockTimeout.fromWire(o.optString("appLockTimeout", "1m")),
            formTemplates = FormTemplateCodec.decodeTemplates(o.optJSONArray("formTemplates")),
            blockScreenshots = o.optBoolean("blockScreenshots", false),
            folderNamingTemplates = o.optJSONObject("folderNamingTemplates")?.let { mapObj ->
                buildMap {
                    val keys = mapObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = mapObj.optString(k, "").trim()
                        if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                    }
                }
            } ?: emptyMap()
        )
    }.getOrElse { AppSettings() }

    fun defaultScanTitle(nowMillis: Long, pattern: String = "dd MMM, HH:mm"): String = runCatching {
        val fmt = SimpleDateFormat(pattern, Locale.US)
        "Scan ${fmt.format(Date(nowMillis))}"
    }.getOrElse {
        "Scan ${SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(nowMillis))}"
    }

    fun formatTimestamp(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = (nowMillis - millis).coerceAtLeast(0L)
        if (diff < 60_000L) return "Just now"
        if (diff < 3_600_000L) return "${diff / 60_000L}m ago"

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance().apply { timeInMillis = millis }
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)

        if (nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)) {
            val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - targetCal.get(Calendar.DAY_OF_YEAR)
            if (dayDiff == 0) return "Today · ${timeFmt.format(Date(millis))}"
            if (dayDiff == 1) return "Yesterday · ${timeFmt.format(Date(millis))}"
        }
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }

    private fun encodeDocument(doc: SavedDocument): JSONObject = JSONObject().apply {
        put("id", doc.id)
        put("title", doc.title)
        put("selectedPageId", doc.selectedPageId ?: JSONObject.NULL)
        put("nextPageId", doc.nextPageId)
        put("createdAtMillis", doc.createdAtMillis)
        put("updatedAtMillis", doc.updatedAtMillis)
        put("lastExportedPdfPath", doc.lastExportedPdfPath ?: JSONObject.NULL)
        put("lastExportedSizeBytes", doc.lastExportedSizeBytes)
        put("folderId", doc.folderId ?: JSONObject.NULL)
        put("isFavorite", doc.isFavorite)
        put("isPinned", doc.isPinned)
        put("isLocked", doc.isLocked)
        put("tags", JSONArray().apply { doc.tags.forEach { put(it) } })
        put("deletedAtMillis", doc.deletedAtMillis ?: JSONObject.NULL)
        put("expiryDateMillis", doc.expiryDateMillis ?: JSONObject.NULL)
        put("voiceMemoFileName", doc.voiceMemoFileName ?: JSONObject.NULL)
        put("renewedAtMillis", doc.renewedAtMillis ?: JSONObject.NULL)
        put("repeatYearly", doc.repeatYearly)
        put("pdfSettings", encodePdfSettings(doc.pdfSettings))
        put("pages", encodePages(doc.pages))
    }

    private fun encodePages(pages: List<DocumentPage>): JSONArray = JSONArray().apply {
        pages.forEach { p ->
            put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("fileName", p.fileName)
                    put("rot", p.rot)
                    put("filter", p.filter.wireValue)
                    put("contrast", p.contrast)
                    put("bright", p.bright)
                    put("saturation", p.saturation)
                    put("sharpness", p.sharpness)
                    put("antiGlare", p.antiGlare)
                    put("autoWhiteBalance", p.autoWhiteBalance)
                    put("bwThreshold", p.bwThreshold)
                    put("text", p.text)
                    put("widthPx", p.widthPx)
                    put("heightPx", p.heightPx)
                    put("revision", p.revision)
                    put("originalFileName", p.originalFileName ?: JSONObject.NULL)
                    put("cropApplied", p.cropApplied)
                    put("annotations", MarkupCodec.encodeAnnotations(p.annotations))
                    put("pageHash", p.pageHash)
                    put("bookmarkTitle", p.bookmarkTitle)
                }
            )
        }
    }

    private fun encodePdfSettings(s: PdfExportSettings): JSONObject = JSONObject().apply {
        put("fileName", s.fileName)
        put("paperSize", s.paperSize.wireValue)
        put("orientation", s.orientation.wireValue)
        put("qualityPercent", s.qualityPercent)
        put("margin", s.margin.points)
        put("pagesPerSheet", s.pagesPerSheet.count)
        put("addPageNumbers", s.addPageNumbers)
        put("addTextLayer", s.addTextLayer)
        put("targetMaxSizeKb", s.targetMaxSizeKb)
        put("headerText", s.headerText)
        put("footerText", s.footerText)
        put("watermarkText", s.watermarkText)
        put("addDateStamp", s.addDateStamp)
        put("watermarkSignatureId", s.watermarkSignatureId ?: JSONObject.NULL)
        put("watermarkPosition", s.watermarkPosition.wireValue)
        put("watermarkOpacity", s.watermarkOpacity.toDouble())
        put("watermarkAngleDeg", s.watermarkAngleDeg.toDouble())
        put("addBookmarks", s.addBookmarks)
        put("darkReadingMode", s.darkReadingMode)
        put("bookletMode", s.bookletMode)
    }

    private fun decodePdfSettings(obj: JSONObject?): PdfExportSettings {
        if (obj == null) return PdfExportSettings()
        val sizeWire = obj.optString("paperSize", PaperSize.A4.wireValue)
        val orientWire = obj.optString("orientation", PageOrientation.AUTO.wireValue)
        val marginPts = obj.optDouble("margin", PageMargin.NORMAL.points)
        val wmSigId = if (obj.has("watermarkSignatureId") && !obj.isNull("watermarkSignatureId")) {
            obj.optString("watermarkSignatureId").takeIf { it.isNotBlank() }
        } else {
            null
        }
        return PdfExportSettings(
            fileName = obj.optString("fileName", "papersnap-scan").ifBlank { "papersnap-scan" },
            paperSize = PaperSize.entries.firstOrNull { it.wireValue == sizeWire } ?: PaperSize.A4,
            orientation = PageOrientation.entries.firstOrNull { it.wireValue == orientWire } ?: PageOrientation.AUTO,
            qualityPercent = obj.optInt("qualityPercent", 88).coerceIn(45, 100),
            margin = PageMargin.entries.minByOrNull { kotlin.math.abs(it.points - marginPts) } ?: PageMargin.NORMAL,
            pagesPerSheet = PagesPerSheet.fromCount(obj.optInt("pagesPerSheet", 1)),
            addPageNumbers = obj.optBoolean("addPageNumbers", true),
            addTextLayer = obj.optBoolean("addTextLayer", false),
            targetMaxSizeKb = obj.optInt("targetMaxSizeKb", 0).coerceAtLeast(0),
            headerText = obj.optString("headerText", ""),
            footerText = obj.optString("footerText", ""),
            watermarkText = obj.optString("watermarkText", ""),
            addDateStamp = obj.optBoolean("addDateStamp", false),
            watermarkSignatureId = wmSigId,
            watermarkPosition = WatermarkPosition.fromWire(obj.optString("watermarkPosition", "diagonal")),
            watermarkOpacity = obj.optDouble("watermarkOpacity", 0.25).toFloat().coerceIn(0.06f, 0.85f),
            watermarkAngleDeg = obj.optDouble("watermarkAngleDeg", -32.0).toFloat().coerceIn(-90f, 90f),
            addBookmarks = obj.optBoolean("addBookmarks", true),
            darkReadingMode = obj.optBoolean("darkReadingMode", false),
            bookletMode = obj.optBoolean("bookletMode", false)
        )
    }

    /** Returns true when another folder already uses [rawName] (case-insensitive, trimmed). */
    fun folderNameExists(
        folders: List<DocumentFolder>,
        rawName: String,
        excludeFolderId: String? = null
    ): Boolean {
        val target = rawName.trim()
        if (target.isEmpty()) return false
        return folders.any { it.id != excludeFolderId && it.name.trim().equals(target, ignoreCase = true) }
    }

    /** Updates an existing folder's trimmed name and color, keeping order and ID stable. */
    fun updateFolder(
        folders: List<DocumentFolder>,
        folderId: String,
        rawName: String,
        colorHex: Long
    ): List<DocumentFolder>? {
        val name = rawName.trim()
        if (name.isEmpty()) return null
        if (folders.none { it.id == folderId }) return null
        if (folderNameExists(folders, name, excludeFolderId = folderId)) return null
        return folders.map { folder ->
            if (folder.id == folderId) folder.copy(name = name, colorHex = colorHex) else folder
        }
    }

    /**
     * Deletes [folderId] from [folders] and moves any documents inside it back to
     * `folderId = null` (All / No folder) so no documents are ever lost.
     * Returns updated folders, updated documents, and the count of unassigned documents.
     */
    fun deleteFolder(
        folders: List<DocumentFolder>,
        documents: List<SavedDocument>,
        folderId: String
    ): Triple<List<DocumentFolder>, List<SavedDocument>, Int> {
        val updatedFolders = folders.filterNot { it.id == folderId }
        var movedCount = 0
        val updatedDocs = documents.map { doc ->
            if (doc.folderId == folderId) {
                movedCount++
                doc.copy(folderId = null)
            } else {
                doc
            }
        }
        return Triple(updatedFolders, updatedDocs, movedCount)
    }
}
