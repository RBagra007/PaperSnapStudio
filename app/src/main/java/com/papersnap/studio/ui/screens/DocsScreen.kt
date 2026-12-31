package com.papersnap.studio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentFolder
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.core.DocumentSortOrder
import com.papersnap.studio.core.LibraryFilter
import com.papersnap.studio.core.LocalAppStrings
import com.papersnap.studio.core.PrivacyDetector
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.core.ScanProfile
import com.papersnap.studio.core.SecurityLock
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.core.ExpiryReminderHelper
import com.papersnap.studio.core.ExpiryUrgency
import com.papersnap.studio.ui.PaperSnapUiState
import com.papersnap.studio.ui.components.DashedBox
import com.papersnap.studio.ui.components.TransformedPageImage
import com.papersnap.studio.ui.theme.PaperSnapColors

@Composable
fun DocsScreen(
    state: PaperSnapUiState,
    repository: PageRepository,
    gridColumns: Int = 2,
    onSearchChange: (String) -> Unit,
    onSortChange: (DocumentSortOrder) -> Unit,
    onFilterChange: (LibraryFilter) -> Unit,
    onCreateFolder: () -> Unit,
    onToggleViewMode: () -> Unit,
    onScanNewDoc: () -> Unit,
    onScanIdCard: () -> Unit,
    onScanQr: () -> Unit = {},
    onOpenQrLog: () -> Unit = {},
    onImportPhotosNewDoc: () -> Unit,
    onImportPdf: () -> Unit,
    onMergePdfFiles: () -> Unit = {},
    onExtractPdfPages: () -> Unit = {},
    onImportProject: () -> Unit,
    onMergeDocs: () -> Unit = {},
    onCreateSampleDoc: () -> Unit,
    onOpenDocument: (SavedDocument) -> Unit,
    onExportDocument: (SavedDocument) -> Unit,
    onShareDocumentPdf: (SavedDocument) -> Unit,
    onToggleFavorite: (SavedDocument) -> Unit,
    onTogglePin: (SavedDocument) -> Unit = {},
    onToggleVaultLock: (SavedDocument) -> Unit = {},
    onManageTags: (SavedDocument) -> Unit = {},
    onSetExpiry: (SavedDocument) -> Unit = {},
    onPinDocToHome: (SavedDocument) -> Unit = {},
    onTriggerBackup: () -> Unit = {},
    onMoveToFolder: (SavedDocument) -> Unit,
    onRenameDocument: (SavedDocument) -> Unit,
    onDeleteDocument: (SavedDocument) -> Unit,
    onRestoreDocument: (SavedDocument) -> Unit,
    onEmptyTrash: () -> Unit,
    onBulkMoveToFolder: (Set<String>) -> Unit = {},
    onBulkMerge: (Set<String>) -> Unit = {},
    onBulkAddTag: (Set<String>, String) -> Unit = { _, _ -> },
    onBulkOcr: (Set<String>) -> Unit = {},
    onSelectScanProfile: (ScanProfile) -> Unit = {},
    onSelectQuickScanFolder: (String?) -> Unit = {},
    onBulkToggleVaultLock: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onBulkTrash: (Set<String>) -> Unit = {},
    onBulkRestore: (Set<String>) -> Unit = {},
    onBulkDeleteForever: (Set<String>) -> Unit = {},
    onCompressPdf: () -> Unit = {},
    onOpenQrGenerator: () -> Unit = {},
    onOpenExpenseDashboard: () -> Unit = {},
    onOpenDiffDialog: () -> Unit = {},
    onOpenCollageDialog: () -> Unit = {},
    onOpenExpiryChecklist: () -> Unit = {},
    onBulkWatermark: (Set<String>) -> Unit = {},
    onManageFolders: () -> Unit = {},
    onEditFolder: (DocumentFolder) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current
    val docs = state.filteredDocuments
    val totalDocs = state.liveDocumentsCount
    val totalPages = state.totalPagesAcrossLibrary
    val inTrash = state.libraryFilter == LibraryFilter.Trash
    val inVault = state.libraryFilter == LibraryFilter.Vault
    var profileMenuOpen by remember { mutableStateOf(false) }
    var bulkTagTargetIds by remember { mutableStateOf<Set<String>?>(null) }
    var bulkTagDraft by remember { mutableStateOf("") }
    val usedTags = remember(state.documents) {
        state.documents.filter { !it.isTrashed && !it.isLocked }.flatMap { it.tags }.distinct().sorted()
    }
    var selectedDocIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDeleteIds by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(state.libraryFilter) {
        selectedDocIds = emptySet()
    }
    val visibleIds = remember(docs) { docs.map { it.id }.toSet() }
    val activeSelection = remember(selectedDocIds, visibleIds) { selectedDocIds.intersect(visibleIds) }
    val multiSelectMode = activeSelection.isNotEmpty()
    fun toggleDocSelection(docId: String) {
        selectedDocIds = if (docId in activeSelection) activeSelection - docId else activeSelection + docId
    }

    bulkTagTargetIds?.let { pendingIds ->
        AlertDialog(
            onDismissRequest = { bulkTagTargetIds = null; bulkTagDraft = "" },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Add tag to ${pendingIds.size} doc(s)", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bulkTagDraft,
                        onValueChange = { bulkTagDraft = it.take(24) },
                        singleLine = true,
                        placeholder = { Text("e.g. Bills, Tax, Work") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DocumentLibraryCodec.suggestedTags.take(5).forEach { sug ->
                            FolderChip(label = sug, selected = bulkTagDraft.equals(sug, ignoreCase = true), dotColor = null) {
                                bulkTagDraft = sug
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { bulkTagTargetIds = null; bulkTagDraft = "" }) {
                    Text("Cancel", color = PaperSnapColors.InkPrimary)
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    enabled = bulkTagDraft.isNotBlank(),
                    onClick = {
                        onBulkAddTag(pendingIds, bulkTagDraft.trim())
                        bulkTagTargetIds = null
                        bulkTagDraft = ""
                        selectedDocIds = emptySet()
                    }
                ) { Text("Apply Tag", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        )
    }

    confirmBulkDeleteIds?.let { ids ->
        AlertDialog(
            onDismissRequest = { confirmBulkDeleteIds = null },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Delete ${ids.size} doc(s) forever?", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = { Text("This permanently deletes the selected trashed documents and their pages. This cannot be undone.", color = PaperSnapColors.InkMuted) },
            confirmButton = {
                TextButton(onClick = {
                    onBulkDeleteForever(ids)
                    confirmBulkDeleteIds = null
                    selectedDocIds = emptySet()
                }) {
                    Text("Delete forever", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDeleteIds = null }) {
                    Text("Cancel", color = PaperSnapColors.InkPrimary)
                }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        if (multiSelectMode) {
            DocsSelectionActionBar(
                selectedCount = activeSelection.size,
                allSelected = activeSelection.size == docs.size && docs.isNotEmpty(),
                inTrash = inTrash,
                inVault = inVault,
                onToggleSelectAll = {
                    selectedDocIds = if (activeSelection.size == docs.size) emptySet() else visibleIds
                },
                onCancel = { selectedDocIds = emptySet() },
                onMoveToFolder = { onBulkMoveToFolder(activeSelection); selectedDocIds = emptySet() },
                onAddTag = { bulkTagTargetIds = activeSelection; bulkTagDraft = "" },
                onRunOcr = { onBulkOcr(activeSelection); selectedDocIds = emptySet() },
                onWatermark = { onBulkWatermark(activeSelection); selectedDocIds = emptySet() },
                onMerge = { onBulkMerge(activeSelection); selectedDocIds = emptySet() },
                onVaultToggle = { onBulkToggleVaultLock(activeSelection, !inVault); selectedDocIds = emptySet() },
                onTrash = { onBulkTrash(activeSelection); selectedDocIds = emptySet() },
                onRestore = { onBulkRestore(activeSelection); selectedDocIds = emptySet() },
                onDeleteForever = { confirmBulkDeleteIds = activeSelection }
            )
        }
        // Header + stats
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        inTrash -> "RECYCLE BIN"
                        inVault -> "SECRET ID VAULT"
                        else -> strings.docsEyebrow
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp,
                    color = if (inTrash) PaperSnapColors.DangerRed else PaperSnapColors.BrandGreen
                )
                Text(
                    text = when {
                        inTrash -> strings.trashTitle
                        inVault -> strings.vault
                        else -> strings.docsTitle
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.7).sp,
                    color = PaperSnapColors.InkPrimary
                )
                Text(
                    text = when {
                        inTrash -> "${state.trashedDocumentsCount} deleted item(s)" + if (state.appSettings.autoEmptyTrashDays > 0) " · Auto-empty ${state.appSettings.autoEmptyTrashDays}d" else ""
                        inVault -> "${state.vaultCount} locked document(s)"
                        totalDocs == 0 -> "Your scanned documents stay organized here"
                        else -> "$totalDocs ${if (totalDocs == 1) "document" else "documents"} · $totalPages ${if (totalPages == 1) "page" else "pages"}"
                    },
                    fontSize = 12.sp,
                    color = PaperSnapColors.InkMuted
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (inTrash && state.trashedDocumentsCount > 0) {
                    OutlinedButton(
                        onClick = onEmptyTrash,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.DangerRed.copy(alpha = 0.4f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Empty", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                    }
                }
                if (totalDocs > 0 || inTrash || inVault) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PaperSnapColors.CardWhite,
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        IconButton(onClick = onToggleViewMode, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = if (state.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = "Toggle layout",
                                tint = PaperSnapColors.BrandGreen
                            )
                        }
                    }
                }
            }
        }

        // Quick action strip
        if (!inTrash && !inVault) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Button(
                    onClick = onScanNewDoc,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.newScan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Box {
                    val activeProfile = state.appSettings.activeScanProfile
                    val targetFolderName = state.appSettings.quickScanFolderId
                        ?.let { fid -> state.folders.firstOrNull { it.id == fid }?.name }
                    val pillLabel = if (targetFolderName != null) {
                        "${activeProfile.shortLabel} → $targetFolderName"
                    } else {
                        activeProfile.shortLabel
                    }
                    Surface(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { profileMenuOpen = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeProfile != ScanProfile.GENERAL || targetFolderName != null) PaperSnapColors.MintSoft else PaperSnapColors.CardWhite,
                        border = BorderStroke(
                            1.dp,
                            if (activeProfile != ScanProfile.GENERAL || targetFolderName != null) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Scan profile", tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(pillLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk, maxLines = 1)
                        }
                    }
                    DropdownMenu(
                        expanded = profileMenuOpen,
                        onDismissRequest = { profileMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("SCAN PROFILE", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.InkMuted) },
                            onClick = {},
                            enabled = false
                        )
                        ScanProfile.entries.forEach { profile ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (profile == activeProfile) "✓ ${profile.label}" else profile.label,
                                        fontWeight = if (profile == activeProfile) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    profileMenuOpen = false
                                    onSelectScanProfile(profile)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("TARGET FOLDER", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.InkMuted) },
                            onClick = {},
                            enabled = false
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (state.appSettings.quickScanFolderId == null) "✓ Auto / Current view" else "Auto / Current view",
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                profileMenuOpen = false
                                onSelectQuickScanFolder(null)
                            }
                        )
                        state.folders.forEach { folder ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (state.appSettings.quickScanFolderId == folder.id) "✓ ${folder.name}" else folder.name,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    profileMenuOpen = false
                                    onSelectQuickScanFolder(folder.id)
                                }
                            )
                        }
                    }
                }
                DocsQuickButton(Icons.Rounded.Badge, strings.idCard, onScanIdCard)
                DocsQuickButton(Icons.Rounded.QrCodeScanner, strings.qrScan, onScanQr)
                DocsQuickButton(
                    Icons.Rounded.Description,
                    if (state.qrLogCount > 0) "${strings.qrTxt} (${state.qrLogCount})" else strings.qrTxt,
                    onOpenQrLog
                )
                DocsQuickButton(Icons.Rounded.AddPhotoAlternate, strings.photos, onImportPhotosNewDoc)
                DocsQuickButton(Icons.Rounded.PictureAsPdf, strings.importPdf, onImportPdf)
                DocsQuickButton(Icons.AutoMirrored.Rounded.MergeType, strings.mergePdf, onMergePdfFiles)
                DocsQuickButton(Icons.Rounded.ContentCut, strings.extractPdf, onExtractPdfPages)
                DocsQuickButton(Icons.Rounded.PictureAsPdf, "Compress", onCompressPdf)
                DocsQuickButton(Icons.Rounded.QrCodeScanner, "Create QR", onOpenQrGenerator)
                DocsQuickButton(Icons.Rounded.Description, "Expenses", onOpenExpenseDashboard)
                DocsQuickButton(Icons.Rounded.Event, "Expiries", onOpenExpiryChecklist)
                DocsQuickButton(Icons.Rounded.GridView, "Collage", onOpenCollageDialog)
                if (totalDocs >= 2) {
                    DocsQuickButton(Icons.Rounded.Description, "Compare", onOpenDiffDialog)
                    DocsQuickButton(Icons.AutoMirrored.Rounded.MergeType, strings.merge, onMergeDocs)
                }
                DocsQuickButton(Icons.Rounded.Description, strings.sample, onCreateSampleDoc)
                DocsQuickButton(Icons.Rounded.FolderOpen, "JSON", onImportProject)
            }
            if (ExpiryReminderHelper.isBackupOverdue(state.appSettings)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onTriggerBackup),
                    color = Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFFCD34D))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Backup due · Last: ${ExpiryReminderHelper.formatLastBackup(state.appSettings.lastBackupMillis)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                        }
                        Text("Backup now", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB45309))
                    }
                }
            }
        }

        // Colored Folders, Favorites, Vault & Trash chip bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolderChip(
                label = "${strings.all} ($totalDocs)",
                selected = state.libraryFilter == LibraryFilter.All,
                dotColor = null,
                onClick = { onFilterChange(LibraryFilter.All) }
            )
            FolderChip(
                label = "${strings.starred} (${state.favoritesCount})",
                selected = state.libraryFilter == LibraryFilter.Favorites,
                dotColor = Color(0xFFD97706),
                onClick = { onFilterChange(LibraryFilter.Favorites) }
            )
            FolderChip(
                label = "${strings.vault} (${state.vaultCount})",
                selected = inVault,
                dotColor = Color(0xFF6D28D9),
                onClick = { onFilterChange(LibraryFilter.Vault) }
            )
            state.folders.forEach { folder ->
                val count = state.documents.count { !it.isTrashed && !it.isLocked && it.folderId == folder.id }
                FolderChip(
                    label = if (count > 0) "${folder.name} ($count)" else folder.name,
                    selected = state.libraryFilter == LibraryFilter.Folder(folder.id),
                    dotColor = Color(folder.colorHex),
                    onClick = { onFilterChange(LibraryFilter.Folder(folder.id)) },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEditFolder(folder)
                    }
                )
            }
            usedTags.forEach { tag ->
                FolderChip(
                    label = "#$tag",
                    selected = state.libraryFilter == LibraryFilter.Tag(tag),
                    dotColor = Color(0xFF0F766E),
                    onClick = { onFilterChange(LibraryFilter.Tag(tag)) }
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onCreateFolder),
                shape = RoundedCornerShape(999.dp),
                color = PaperSnapColors.CardWhite,
                border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New folder", tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Folder", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                }
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onManageFolders),
                shape = RoundedCornerShape(999.dp),
                color = PaperSnapColors.CardWhite,
                border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Manage folders", tint = PaperSnapColors.InkPrimary, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Manage", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                }
            }
            if (state.trashedDocumentsCount > 0 || inTrash) {
                FolderChip(
                    label = "${strings.trash} (${state.trashedDocumentsCount})",
                    selected = inTrash,
                    dotColor = PaperSnapColors.DangerRed,
                    onClick = { onFilterChange(LibraryFilter.Trash) }
                )
            }
        }

        // Search & Sort controls
        if (state.documents.isNotEmpty()) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text(strings.searchDocsHint, fontSize = 13.sp, color = PaperSnapColors.InkMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PaperSnapColors.InkMuted, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = PaperSnapColors.InkMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort:", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkMuted)
                DocumentSortOrder.entries.forEach { order ->
                    val selected = state.sortOrder == order
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSortChange(order) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardWhite,
                        border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                    ) {
                        Text(
                            text = order.label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Content
        if (totalDocs == 0 && !inTrash && !inVault && state.vaultCount == 0) {
            DashedBox(modifier = Modifier.fillMaxWidth().height(275.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp).align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)).background(PaperSnapColors.MintSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(30.dp))
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("No scanned documents yet", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tap New scan to detect edges live, click pages, and crop straight into organized PDFs.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = PaperSnapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onScanNewDoc,
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start scanning", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        } else if (totalDocs == 0 && state.libraryFilter == LibraryFilter.All && state.vaultCount > 0) {
            DashedBox(modifier = Modifier.fillMaxWidth().height(265.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp).align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFF3E8FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF6D28D9), modifier = Modifier.size(28.dp))
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("All documents are in Secret Vault", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${state.vaultCount} locked ${if (state.vaultCount == 1) "document is" else "documents are"} safely stored in Secret Vault. Open Vault to view, edit, or unlock.",
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = PaperSnapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { onFilterChange(LibraryFilter.Vault) },
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D28D9))
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Text("Open Vault (${state.vaultCount})", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    TextButton(onClick = onScanNewDoc) {
                        Text("Start new scan", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                    }
                }
            }
        } else if (docs.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = PaperSnapColors.CardWhite,
                border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            inTrash -> "Trash is empty"
                            inVault && state.vaultCount == 0 -> "Secret Vault is empty"
                            else -> "No matching documents"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PaperSnapColors.InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            inTrash -> "Deleted documents stay here safely until you empty Trash."
                            inVault && state.vaultCount == 0 -> "Lock sensitive documents from the Docs menu or multi-select bar to keep them here."
                            inVault -> "Clear your search query to view all locked Vault documents."
                            else -> "Try another folder, clear search, or tap New scan."
                        },
                        fontSize = 12.5.sp,
                        color = PaperSnapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (state.isGridView) {
            val rows = docs.chunked(gridColumns.coerceAtLeast(1))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowDocs ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowDocs.forEach { doc ->
                            val folderColor = doc.folderId?.let { fid -> state.folders.firstOrNull { it.id == fid }?.colorHex }
                            val isSelected = doc.id in activeSelection
                            DocumentGridItem(
                                doc = doc,
                                isActive = doc.id == state.activeDocumentId && !doc.isTrashed,
                                multiSelectMode = multiSelectMode,
                                isSelected = isSelected,
                                folderDotColor = folderColor?.let { Color(it) },
                                retentionDays = state.appSettings.autoEmptyTrashDays,
                                repository = repository,
                                onOpen = { if (multiSelectMode) toggleDocSelection(doc.id) else onOpenDocument(doc) },
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggleDocSelection(doc.id)
                                },
                                onExport = { onExportDocument(doc) },
                                onShare = { onShareDocumentPdf(doc) },
                                onToggleFavorite = { onToggleFavorite(doc) },
                                onTogglePin = { onTogglePin(doc) },
                                onToggleVaultLock = { onToggleVaultLock(doc) },
                                onManageTags = { onManageTags(doc) },
                                onSetExpiry = { onSetExpiry(doc) },
                                onPinDocToHome = { onPinDocToHome(doc) },
                                onMoveToFolder = { onMoveToFolder(doc) },
                                onRename = { onRenameDocument(doc) },
                                onDelete = { onDeleteDocument(doc) },
                                onRestore = { onRestoreDocument(doc) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowDocs.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                docs.forEach { doc ->
                    val folder = doc.folderId?.let { fid -> state.folders.firstOrNull { it.id == fid } }
                    val isSelected = doc.id in activeSelection
                    DocumentListItem(
                        doc = doc,
                        isActive = doc.id == state.activeDocumentId && !doc.isTrashed,
                        multiSelectMode = multiSelectMode,
                        isSelected = isSelected,
                        folderName = folder?.name,
                        folderColor = folder?.let { Color(it.colorHex) },
                        retentionDays = state.appSettings.autoEmptyTrashDays,
                        searchQuery = state.searchQuery,
                        repository = repository,
                        onOpen = { if (multiSelectMode) toggleDocSelection(doc.id) else onOpenDocument(doc) },
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            toggleDocSelection(doc.id)
                        },
                        onExport = { onExportDocument(doc) },
                        onShare = { onShareDocumentPdf(doc) },
                        onToggleFavorite = { onToggleFavorite(doc) },
                        onTogglePin = { onTogglePin(doc) },
                        onToggleVaultLock = { onToggleVaultLock(doc) },
                        onManageTags = { onManageTags(doc) },
                        onSetExpiry = { onSetExpiry(doc) },
                        onPinDocToHome = { onPinDocToHome(doc) },
                        onMoveToFolder = { onMoveToFolder(doc) },
                        onRename = { onRenameDocument(doc) },
                        onDelete = { onDeleteDocument(doc) },
                        onRestore = { onRestoreDocument(doc) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChip(
    label: String,
    selected: Boolean,
    dotColor: Color?,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .then(clickModifier),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardWhite,
        border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dotColor != null) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
            )
        }
    }
}

@Composable
private fun DocsQuickButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.height(42.dp),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardWhite),
        contentPadding = PaddingValues(horizontal = 11.dp)
    ) {
        Icon(icon, contentDescription = null, tint = PaperSnapColors.InkPrimary, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentListItem(
    doc: SavedDocument,
    isActive: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    folderName: String?,
    folderColor: Color?,
    retentionDays: Int,
    searchQuery: String = "",
    repository: PageRepository,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleVaultLock: () -> Unit,
    onManageTags: () -> Unit,
    onSetExpiry: () -> Unit,
    onPinDocToHome: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cover = doc.coverPage

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongPress
            ),
        shape = RoundedCornerShape(15.dp),
        color = if (isSelected) PaperSnapColors.MintSoft.copy(alpha = 0.45f) else PaperSnapColors.CardWhite,
        border = BorderStroke(
            width = if (isSelected) 2.dp else if (isActive) 1.6.dp else 1.dp,
            color = if (isSelected || isActive) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
        ),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (multiSelectMode) {
                Surface(
                    modifier = Modifier.size(24.dp),
                    shape = CircleShape,
                    color = if (isSelected) PaperSnapColors.BrandGreen else Color.Transparent,
                    border = BorderStroke(1.8.dp, if (isSelected) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
            }
            Box(modifier = Modifier.size(width = 62.dp, height = 80.dp)) {
                if (doc.pageCount > 1) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(x = 3.dp, y = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PaperSnapColors.LineHairline)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 76.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PaperSnapColors.StageBg)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (cover != null) {
                        TransformedPageImage(cover, repository, maxSide = 260, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = PaperSnapColors.InkMuted.copy(alpha = 0.5f), modifier = Modifier.size(24.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (doc.isPinned && !doc.isTrashed) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(13.dp))
                    }
                    if (doc.isLocked && !doc.isTrashed) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Vault", tint = Color(0xFF6D28D9), modifier = Modifier.size(13.dp))
                    }
                    Text(
                        text = doc.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PaperSnapColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActive) SmallMetaPill("Active", PaperSnapColors.MintSoft, PaperSnapColors.MintInk)
                }

                Text(
                    text = DocumentLibraryCodec.formatTimestamp(doc.deletedAtMillis ?: doc.updatedAtMillis),
                    fontSize = 11.5.sp,
                    color = PaperSnapColors.InkMuted
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallMetaPill("${doc.pageCount}p", PaperSnapColors.BgCanvas, PaperSnapColors.InkLabel)
                    if (doc.isTrashed) {
                        val daysLeft = doc.deletedAtMillis?.let { SecurityLock.daysUntilTrashPurge(it, retentionDays) }
                        if (daysLeft != null) {
                            SmallMetaPill("${daysLeft}d left", PaperSnapColors.DangerBg, PaperSnapColors.DangerRed)
                        }
                    }
                    if (folderName != null && folderColor != null) {
                        SmallMetaPill(folderName, folderColor.copy(alpha = 0.14f), folderColor)
                    }
                    doc.tags.take(3).forEach { tag ->
                        SmallMetaPill("#$tag", Color(0xFFE6F4F1), Color(0xFF0F766E))
                    }
                    if (doc.hasOcrText) SmallMetaPill("OCR", PaperSnapColors.MintSoft, PaperSnapColors.MintInk)
                    if (doc.lastExportedPdfPath != null) SmallMetaPill("PDF", Color(0xFFE7F0FD), Color(0xFF1D4ED8))
                    if (!doc.isTrashed && doc.expiryDateMillis != null) {
                        val exp = ExpiryReminderHelper.computeStatus(doc.expiryDateMillis)
                        if (exp.urgency != ExpiryUrgency.NONE) {
                            val (bg, fg) = when (exp.urgency) {
                                ExpiryUrgency.EXPIRED -> PaperSnapColors.DangerBg to PaperSnapColors.DangerRed
                                ExpiryUrgency.SOON_7D -> Color(0xFFFEF3C7) to Color(0xFFB45309)
                                ExpiryUrgency.UPCOMING_30D -> Color(0xFFFEF9C3) to Color(0xFF854D0E)
                                else -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
                            }
                            SmallMetaPill(exp.badgeText, bg, fg)
                        }
                    }
                }
                if (searchQuery.isNotBlank()) {
                    val snippet = remember(doc.pages, searchQuery) {
                        doc.pages.firstNotNullOfOrNull { p ->
                            PrivacyDetector.extractSnippet(p.text, searchQuery)
                        }
                    }
                    if (snippet != null) {
                        Text(
                            text = "Match: $snippet",
                            fontSize = 10.5.sp,
                            color = PaperSnapColors.MintInk,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!multiSelectMode) {
                if (!doc.isTrashed) {
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (doc.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (doc.isFavorite) Color(0xFFD97706) else PaperSnapColors.InkMuted.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = PaperSnapColors.InkMuted)
                    }
                    DocumentActionsMenu(
                        expanded = menuExpanded,
                        isTrashed = doc.isTrashed,
                        isPinned = doc.isPinned,
                        isLocked = doc.isLocked,
                        onDismiss = { menuExpanded = false },
                        onOpen = onOpen,
                        onRename = onRename,
                        onTogglePin = onTogglePin,
                        onManageTags = onManageTags,
                        onSetExpiry = onSetExpiry,
                        onPinDocToHome = onPinDocToHome,
                        onToggleVaultLock = onToggleVaultLock,
                        onMoveToFolder = onMoveToFolder,
                        onShare = onShare,
                        onExport = onExport,
                        onRestore = onRestore,
                        onDelete = onDelete
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentGridItem(
    doc: SavedDocument,
    isActive: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    folderDotColor: Color?,
    retentionDays: Int,
    repository: PageRepository,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleVaultLock: () -> Unit,
    onManageTags: () -> Unit,
    onSetExpiry: () -> Unit,
    onPinDocToHome: () -> Unit,
    onMoveToFolder: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cover = doc.coverPage

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onOpen,
                onLongClick = onLongPress
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) PaperSnapColors.MintSoft.copy(alpha = 0.45f) else PaperSnapColors.CardWhite,
        border = BorderStroke(
            width = if (isSelected) 2.2.dp else if (isActive) 1.8.dp else 1.dp,
            color = if (isSelected || isActive) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
        )
    ) {
        Column {
            Box(
                modifier = Modifier.fillMaxWidth().height(166.dp).background(PaperSnapColors.StageBg).padding(9.dp),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) {
                    TransformedPageImage(cover, repository, maxSide = 400, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = PaperSnapColors.InkMuted.copy(alpha = 0.5f), modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier.align(Alignment.TopStart).clip(RoundedCornerShape(6.dp)).background(Color(0xE8102B27)).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    val daysLeft = if (doc.isTrashed) doc.deletedAtMillis?.let { SecurityLock.daysUntilTrashPurge(it, retentionDays) } else null
                    val badge = when {
                        daysLeft != null -> "${doc.pageCount}p · ${daysLeft}d"
                        !doc.isTrashed && doc.expiryDateMillis != null -> {
                            val exp = ExpiryReminderHelper.computeStatus(doc.expiryDateMillis)
                            if (exp.urgency != ExpiryUrgency.NONE) "${doc.pageCount}p · ${exp.badgeText}" else "${doc.pageCount}p"
                        }
                        else -> "${doc.pageCount}p"
                    }
                    Text(badge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (multiSelectMode) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).size(24.dp),
                        shape = CircleShape,
                        color = if (isSelected) PaperSnapColors.BrandGreen else Color(0x88000000),
                        border = BorderStroke(1.6.dp, Color.White)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                } else if (!doc.isTrashed) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (doc.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Favorite",
                            tint = if (doc.isFavorite) Color(0xFFF59E0B) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (doc.isPinned && !doc.isTrashed) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                }
                if (folderDotColor != null) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(folderDotColor))
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.title, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(DocumentLibraryCodec.formatTimestamp(doc.updatedAtMillis), fontSize = 10.5.sp, color = PaperSnapColors.InkMuted, maxLines = 1)
                }
                if (!multiSelectMode) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = PaperSnapColors.InkMuted, modifier = Modifier.size(18.dp))
                        }
                        DocumentActionsMenu(
                            expanded = menuExpanded,
                            isTrashed = doc.isTrashed,
                            isPinned = doc.isPinned,
                            isLocked = doc.isLocked,
                            onDismiss = { menuExpanded = false },
                            onOpen = onOpen,
                            onRename = onRename,
                            onTogglePin = onTogglePin,
                            onManageTags = onManageTags,
                            onSetExpiry = onSetExpiry,
                            onPinDocToHome = onPinDocToHome,
                            onToggleVaultLock = onToggleVaultLock,
                            onMoveToFolder = onMoveToFolder,
                            onShare = onShare,
                            onExport = onExport,
                            onRestore = onRestore,
                            onDelete = onDelete
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DocsSelectionActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    inTrash: Boolean,
    inVault: Boolean,
    onToggleSelectAll: () -> Unit,
    onCancel: () -> Unit,
    onMoveToFolder: () -> Unit,
    onAddTag: () -> Unit,
    onRunOcr: () -> Unit,
    onWatermark: () -> Unit = {},
    onMerge: () -> Unit,
    onVaultToggle: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = PaperSnapColors.ForestDark
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("$selectedCount selected", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggleSelectAll),
                    color = Color(0xFF1F4E45),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (allSelected) "None" else "All",
                        color = Color(0xFF27D99A),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (inTrash) {
                    DocSelectionChip(Icons.Rounded.RestoreFromTrash, "Restore", onRestore)
                    DocSelectionChip(Icons.Rounded.DeleteForever, "Delete forever", onDeleteForever, tint = Color(0xFFF97066))
                } else {
                    DocSelectionChip(Icons.AutoMirrored.Rounded.DriveFileMove, "Folder", onMoveToFolder)
                    DocSelectionChip(Icons.AutoMirrored.Rounded.Label, "Tag", onAddTag)
                    DocSelectionChip(Icons.Rounded.DocumentScanner, "OCR", onRunOcr)
                    DocSelectionChip(Icons.Rounded.Tune, "Watermark", onWatermark)
                    if (!inVault) {
                        DocSelectionChip(
                            icon = Icons.AutoMirrored.Rounded.MergeType,
                            label = "Merge",
                            onClick = onMerge,
                            enabled = selectedCount >= 2
                        )
                    }
                    DocSelectionChip(
                        icon = if (inVault) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        label = if (inVault) "Unlock" else "Vault",
                        onClick = onVaultToggle
                    )
                    DocSelectionChip(Icons.Rounded.DeleteOutline, "Trash", onTrash, tint = Color(0xFFF97066))
                }
            }
        }
    }
}

@Composable
private fun DocSelectionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Color.White
) {
    val activeTint = if (enabled) tint else tint.copy(alpha = 0.4f)
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick),
        color = Color(0xFF173D36),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0xFF285950))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = activeTint, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = activeTint, maxLines = 1)
        }
    }
}

@Composable
private fun DocumentActionsMenu(
    expanded: Boolean,
    isTrashed: Boolean,
    isPinned: Boolean,
    isLocked: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onManageTags: () -> Unit,
    onSetExpiry: () -> Unit,
    onPinDocToHome: () -> Unit,
    onToggleVaultLock: () -> Unit,
    onMoveToFolder: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = PaperSnapColors.CardWhite) {
        if (isTrashed) {
            DropdownMenuItem(
                text = { Text("Restore", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text("Delete forever", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = PaperSnapColors.DangerRed, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onDelete() }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Open", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onOpen() }
            )
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin" else "Pin to top", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onTogglePin() }
            )
            DropdownMenuItem(
                text = { Text("Pin to Home Screen", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onPinDocToHome() }
            )
            DropdownMenuItem(
                text = { Text("Expiry reminder", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.Event, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onSetExpiry() }
            )
            DropdownMenuItem(
                text = { Text("Rename", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onRename() }
            )
            DropdownMenuItem(
                text = { Text("Tags", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onManageTags() }
            )
            DropdownMenuItem(
                text = { Text("Move to folder", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onMoveToFolder() }
            )
            DropdownMenuItem(
                text = { Text(if (isLocked) "Unlock from Vault" else "Lock in Vault", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onToggleVaultLock() }
            )
            DropdownMenuItem(
                text = { Text("Share PDF", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onShare() }
            )
            DropdownMenuItem(
                text = { Text("Export settings", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onExport() }
            )
            DropdownMenuItem(
                text = { Text("Move to Trash", color = PaperSnapColors.DangerRed, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PaperSnapColors.DangerRed, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onDelete() }
            )
        }
    }
}

@Composable
private fun SmallMetaPill(label: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}
