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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.DuplicatePageDetector
import com.papersnap.studio.core.GeometryProcessor
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.PaperSnapUiState
import com.papersnap.studio.ui.components.DashedBox
import com.papersnap.studio.ui.components.StudioCard
import com.papersnap.studio.ui.components.TransformedPageImage
import com.papersnap.studio.ui.theme.PaperSnapColors

@Composable
fun PagesScreen(
    state: PaperSnapUiState,
    repository: PageRepository,
    gridColumns: Int = 2,
    onBackToDocs: () -> Unit,
    onOpenExport: (() -> Unit)? = null,
    onRenameActiveDoc: () -> Unit,
    onOpenCamera: () -> Unit,
    onAddPhotos: () -> Unit,
    onImportProject: () -> Unit,
    onTrySample: () -> Unit,
    onSplitRange: () -> Unit = {},
    onDismissNotice: () -> Unit,
    onSelectPage: (Long) -> Unit,
    onEditPage: (Long) -> Unit,
    onDuplicatePage: (Long) -> Unit = {},
    onMovePageToDoc: (Long) -> Unit = {},
    onMovePage: (Long, Int) -> Unit,
    onDeletePage: (Long) -> Unit,
    onBulkExportSelected: (Set<Long>) -> Unit = {},
    onBulkShareSelected: (Set<Long>) -> Unit = {},
    onBulkSplitSelected: (Set<Long>) -> Unit = {},
    onBulkMoveSelectedToDoc: (Set<Long>) -> Unit = {},
    onBulkDeleteSelected: (Set<Long>) -> Unit = {},
    onSaveProject: () -> Unit,
    onClearAll: () -> Unit,
    onRemoveDuplicatePages: (Set<Long>) -> Unit = {},
    onToggleRecordVoiceMemo: () -> Unit = {},
    onTogglePlayVoiceMemo: () -> Unit = {},
    onDeleteVoiceMemo: () -> Unit = {},
    onOpenCollageDialog: () -> Unit = {},
    onOpenDiffDialog: () -> Unit = {},
    onOpenExpenseDashboard: () -> Unit = {},
    onOpenReorderDialog: () -> Unit = {},
    onOpenReader: () -> Unit = {},
    onOpenMarginTrim: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var selectedPageIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    LaunchedEffect(state.activeDocumentId) {
        selectedPageIds = emptySet()
    }
    val validPageIds = remember(state.pages) { state.pages.map { it.id }.toSet() }
    val activeSelection = remember(selectedPageIds, validPageIds) { selectedPageIds.intersect(validPageIds) }
    val multiSelectMode = activeSelection.isNotEmpty()
    fun togglePageSelection(pageId: Long) {
        selectedPageIds = if (pageId in activeSelection) activeSelection - pageId else activeSelection + pageId
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active document breadcrumb bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onBackToDocs),
                    shape = RoundedCornerShape(9.dp),
                    color = PaperSnapColors.MintSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "All documents",
                            tint = PaperSnapColors.MintInk,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Docs",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PaperSnapColors.MintInk
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = state.activeDocument?.title ?: "New document",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PaperSnapColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = state.activeDocument != null, onClick = onRenameActiveDoc)
                )
                if (state.activeDocument != null) {
                    IconButton(onClick = onRenameActiveDoc, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.DriveFileRenameOutline,
                            contentDescription = "Rename document",
                            tint = PaperSnapColors.BrandGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onOpenExport != null && state.pages.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpenExport),
                        shape = RoundedCornerShape(9.dp),
                        color = PaperSnapColors.BrandGreen
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.PictureAsPdf,
                                contentDescription = "Open Export",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Export",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Hero block matching PaperSnap web aesthetic
        Column(modifier = Modifier.padding(top = 2.dp)) {
            Text(
                text = "SCAN · REFINE · EXPORT",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.4.sp,
                color = PaperSnapColors.BrandGreen
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your documents,\nbeautifully digitized.",
                fontSize = 28.sp,
                lineHeight = 31.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.9).sp,
                color = PaperSnapColors.InkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Arrange pages, tune image quality, crop scans and export a PDF in one workspace.",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = PaperSnapColors.InkMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = PaperSnapColors.MintSoft,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = PaperSnapColors.MintInk,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Images stay on your device",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PaperSnapColors.MintInk
                    )
                }
            }
        }

        // Action buttons (primary full-width + crisp grid matching mobile web layout)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenCamera,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open camera", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondaryActionButton(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    label = "Add photos",
                    onClick = onAddPhotos,
                    modifier = Modifier.weight(1f)
                )
                SecondaryActionButton(
                    icon = Icons.Rounded.FileUpload,
                    label = "Import",
                    onClick = onImportProject,
                    modifier = Modifier.weight(0.9f)
                )
                SecondaryActionButton(
                    icon = Icons.Rounded.Description,
                    label = "Sample",
                    onClick = onTrySample,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        // Notice banner
        if (state.showNotice) {
            Surface(
                color = PaperSnapColors.NoticeBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, PaperSnapColors.NoticeBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 13.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "Works completely offline after installation. Corner detection gives a best-effort suggestion, and OCR runs on-device without uploading photos.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = PaperSnapColors.NoticeText,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissNotice, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = PaperSnapColors.NoticeText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Compact Voice Memo & Tools strip for active document
        if (state.activeDocument != null) {
            val hasMemo = !state.activeDocument?.voiceMemoFileName.isNullOrBlank()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onToggleRecordVoiceMemo),
                    color = if (state.isRecordingVoiceMemo) PaperSnapColors.DangerBg else PaperSnapColors.CardWhite,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (state.isRecordingVoiceMemo) PaperSnapColors.DangerRed else PaperSnapColors.LineHairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.isRecordingVoiceMemo) "■ Stop Rec" else "● Voice Memo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isRecordingVoiceMemo) PaperSnapColors.DangerRed else PaperSnapColors.InkPrimary
                        )
                    }
                }
                if (hasMemo && !state.isRecordingVoiceMemo) {
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onTogglePlayVoiceMemo),
                        color = PaperSnapColors.MintSoft,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.BrandGreen)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = if (state.isPlayingVoiceMemo) "■ Stop" else "▶ Play Memo",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.MintInk
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onDeleteVoiceMemo),
                        color = PaperSnapColors.CardWhite,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                            Text("Del Memo", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                        }
                    }
                }
                if (state.pages.size >= 2) {
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpenCollageDialog),
                        color = PaperSnapColors.CardWhite,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text("A4 Collage", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onOpenDiffDialog),
                    color = PaperSnapColors.CardWhite,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text("Diff", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                }
                Surface(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(onClick = onOpenExpenseDashboard),
                    color = PaperSnapColors.CardWhite,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text("Expenses", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                }
                if (state.pages.size >= 2) {
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpenReorderDialog),
                        color = PaperSnapColors.CardWhite,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text("Reorder", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        }
                    }
                }
                if (state.pages.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpenReader),
                        color = PaperSnapColors.CardWhite,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text("Reader", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onOpenMarginTrim),
                        color = PaperSnapColors.CardWhite,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text("Trim", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        }
                    }
                }
            }
        }

        // Duplicate Page Warning Banner
        val duplicatePairs = remember(state.pages) { DuplicatePageDetector.findDuplicates(state.pages) }
        if (duplicatePairs.isNotEmpty()) {
            val dupIds = duplicatePairs.map { it.duplicatePageId }.toSet()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFFFFBEB),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFFCD34D))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${dupIds.size} duplicate page(s) detected in this document",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF92400E),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Remove",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PaperSnapColors.DangerRed,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onRemoveDuplicatePages(dupIds) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Document pages panel
        val countLabel = if (state.pages.size >= 2 && !multiSelectMode) {
            "${state.pages.size} pages · Hold to select"
        } else if (state.pages.size == 1) {
            "1 page"
        } else {
            "${state.pages.size} pages"
        }
        StudioCard(title = "Document pages", trailing = countLabel) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (multiSelectMode) {
                    PagesSelectionActionBar(
                        selectedCount = activeSelection.size,
                        allSelected = activeSelection.size == state.pages.size && state.pages.isNotEmpty(),
                        onToggleSelectAll = {
                            selectedPageIds = if (activeSelection.size == state.pages.size) emptySet() else validPageIds
                        },
                        onCancel = { selectedPageIds = emptySet() },
                        onExportSelected = { onBulkExportSelected(activeSelection); selectedPageIds = emptySet() },
                        onShareSelected = { onBulkShareSelected(activeSelection); selectedPageIds = emptySet() },
                        onSplitSelected = { onBulkSplitSelected(activeSelection); selectedPageIds = emptySet() },
                        onMoveSelected = { onBulkMoveSelectedToDoc(activeSelection); selectedPageIds = emptySet() },
                        onDeleteSelected = { onBulkDeleteSelected(activeSelection); selectedPageIds = emptySet() }
                    )
                }
                if (state.pages.isEmpty()) {
                    DashedBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                                .align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(PaperSnapColors.MintSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = PaperSnapColors.BrandGreen,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Start your first scan",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.InkPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Take a photo or choose existing images. Then select a page to enhance, crop or run OCR.",
                                fontSize = 12.5.sp,
                                color = PaperSnapColors.InkMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onAddPhotos,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                            ) {
                                Text("Choose photos", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val rows = state.pages.chunked(gridColumns.coerceAtLeast(1))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        rows.forEachIndexed { rowIdx, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEachIndexed { colIdx, page ->
                                    val globalIdx = rowIdx * gridColumns + colIdx
                                    val isDup = page.pageHash.length == 16 && state.pages.any { other ->
                                        other.id != page.id && other.pageHash.length == 16 &&
                                            GeometryProcessor.hashHammingDistance(page.pageHash, other.pageHash) <= 4
                                    }
                                    val isMultiSelected = page.id in activeSelection
                                    PageGridCard(
                                        page = page,
                                        pageNumber = globalIdx + 1,
                                        totalPages = state.pages.size,
                                        selected = if (multiSelectMode) isMultiSelected else page.id == state.selectedPageId,
                                        multiSelectMode = multiSelectMode,
                                        isMultiSelected = isMultiSelected,
                                        isDuplicate = isDup,
                                        repository = repository,
                                        onSelect = {
                                            if (multiSelectMode) togglePageSelection(page.id) else onSelectPage(page.id)
                                        },
                                        onLongPress = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            togglePageSelection(page.id)
                                        },
                                        onEdit = { onEditPage(page.id) },
                                        onDuplicate = { onDuplicatePage(page.id) },
                                        onMoveToDoc = { onMovePageToDoc(page.id) },
                                        onMoveEarlier = { onMovePage(page.id, -1) },
                                        onMoveLater = { onMovePage(page.id, +1) },
                                        onDelete = { onDeletePage(page.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(gridColumns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Card footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PaperSnapColors.LineHairline)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onSaveProject,
                        enabled = state.pages.isNotEmpty(),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(14.dp), tint = PaperSnapColors.InkPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    if (state.pages.size >= 2) {
                        OutlinedButton(
                            onClick = onSplitRange,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = null, modifier = Modifier.size(14.dp), tint = PaperSnapColors.BrandGreen)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Split", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                        }
                    }
                    OutlinedButton(
                        onClick = onClearAll,
                        enabled = state.pages.isNotEmpty(),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Clear", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                    }
                }
                Text(
                    text = state.selectedPage?.name ?: "No page",
                    fontSize = 11.5.sp,
                    color = PaperSnapColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PagesSelectionActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onCancel: () -> Unit,
    onExportSelected: () -> Unit,
    onShareSelected: () -> Unit,
    onSplitSelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val strings = com.papersnap.studio.core.LocalAppStrings.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp),
        color = PaperSnapColors.ForestDark
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    Text("$selectedCount selected", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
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
                SelectionChipAction(Icons.Rounded.Share, strings.sharePdf, onShareSelected)
                SelectionChipAction(Icons.Rounded.PictureAsPdf, "Export Only", onExportSelected)
                SelectionChipAction(Icons.AutoMirrored.Rounded.CallSplit, "Split", onSplitSelected)
                SelectionChipAction(Icons.AutoMirrored.Rounded.DriveFileMove, "Move", onMoveSelected)
                SelectionChipAction(Icons.Rounded.DeleteOutline, "Delete", onDeleteSelected, tint = Color(0xFFF97066))
            }
        }
    }
}

@Composable
private fun SelectionChipAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        color = Color(0xFF173D36),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0xFF285950))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun SecondaryActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardWhite),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = PaperSnapColors.InkPrimary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = PaperSnapColors.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageGridCard(
    page: DocumentPage,
    pageNumber: Int,
    totalPages: Int,
    selected: Boolean,
    multiSelectMode: Boolean,
    isMultiSelected: Boolean,
    isDuplicate: Boolean,
    repository: PageRepository,
    onSelect: () -> Unit,
    onLongPress: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveToDoc: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = if (isMultiSelected) PaperSnapColors.MintSoft.copy(alpha = 0.45f) else PaperSnapColors.CardAlt,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .background(PaperSnapColors.StageBg)
                    .combinedClickable(
                        onClick = onSelect,
                        onLongClick = onLongPress
                    )
                    .padding(9.dp)
            ) {
                TransformedPageImage(
                    page = page,
                    repository = repository,
                    maxSide = 480,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(157.dp)
                        .align(Alignment.Center)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xE8102B27))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$pageNumber",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isDuplicate) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xE6B45309))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text("Duplicate?", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (multiSelectMode) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(24.dp),
                        shape = CircleShape,
                        color = if (isMultiSelected) PaperSnapColors.BrandGreen else Color(0x88000000),
                        border = BorderStroke(1.6.dp, Color.White)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isMultiSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                } else if (page.filter.wireValue != "original") {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PaperSnapColors.MintSoft.copy(alpha = 0.95f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = page.filter.label,
                            color = PaperSnapColors.MintInk,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = page.name,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaperSnapColors.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SmallToolButton(Icons.Rounded.Edit, "Edit page", onEdit, enabled = !multiSelectMode, tint = PaperSnapColors.BrandGreen, modifier = Modifier.weight(1f))
                    SmallToolButton(Icons.Rounded.ContentCopy, "Duplicate", onDuplicate, enabled = !multiSelectMode, modifier = Modifier.weight(1f))
                    SmallToolButton(Icons.AutoMirrored.Rounded.DriveFileMove, "Move to doc", onMoveToDoc, enabled = !multiSelectMode, modifier = Modifier.weight(1f))
                    SmallToolButton(Icons.AutoMirrored.Rounded.ArrowBack, "Move earlier", onMoveEarlier, enabled = !multiSelectMode && pageNumber > 1, modifier = Modifier.weight(1f))
                    SmallToolButton(Icons.AutoMirrored.Rounded.ArrowForward, "Move later", onMoveLater, enabled = !multiSelectMode && pageNumber < totalPages, modifier = Modifier.weight(1f))
                    SmallToolButton(Icons.Rounded.DeleteOutline, "Delete page", onDelete, enabled = !multiSelectMode, tint = PaperSnapColors.DangerRed, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SmallToolButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = PaperSnapColors.InkPrimary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(7.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = PaperSnapColors.CardAlt,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else PaperSnapColors.InkMuted.copy(alpha = 0.35f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
