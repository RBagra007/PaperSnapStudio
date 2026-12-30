package com.papersnap.studio.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.EnhancementFilter
import com.papersnap.studio.core.LocalAppStrings
import com.papersnap.studio.core.OcrLanguage
import com.papersnap.studio.core.PrivacyDetector
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.PaperSnapUiState
import com.papersnap.studio.ui.components.LocalSavedSignatures
import com.papersnap.studio.ui.components.OptionHint
import com.papersnap.studio.ui.components.OptionHintDialog
import com.papersnap.studio.ui.components.StudioCard
import com.papersnap.studio.ui.components.TransformedPageImage
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditScreen(
    state: PaperSnapUiState,
    repository: PageRepository,
    showLargePreview: Boolean = true,
    pinPreview: Boolean = false,
    onSelectAdjacent: (Int) -> Unit,
    onNameChange: (String) -> Unit,
    onFilterChange: (EnhancementFilter) -> Unit,
    onContrastChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onSaturationChange: (Int) -> Unit = {},
    onSharpnessChange: (Int) -> Unit = {},
    onAntiGlareChange: (Boolean) -> Unit = {},
    onBwThresholdChange: (Int) -> Unit,
    onSliderCommit: () -> Unit = {},
    onApplyFilterToAll: () -> Unit,
    onUndoEdit: () -> Unit = {},
    onRedoEdit: () -> Unit = {},
    onRotate: () -> Unit,
    onCrop: () -> Unit,
    onDetectCorners: () -> Unit,
    onOpenMarkup: () -> Unit = {},
    onAutoMaskPrivacy: () -> Unit = {},
    onSplitBook: () -> Unit = {},
    onRevertCrop: () -> Unit,
    onOcrLanguageChange: (OcrLanguage) -> Unit = {},
    onRunOcr: () -> Unit,
    onRunOcrAll: () -> Unit = {},
    onApplySuggestedTitle: (String) -> Unit = {},
    onExportThisPage: () -> Unit = {},
    onToggleReadAloud: () -> Unit = {},
    onExtractReceipt: () -> Unit = {},
    onTextChange: (String) -> Unit,
    onCopyText: () -> Unit,
    onOpenExport: () -> Unit = {},
    onBookmarkTitleChange: (String) -> Unit = {},
    onRemoveFingers: () -> Unit = {},
    onDewarpBook: () -> Unit = {},
    onOpenPassportSheet: () -> Unit = {},
    onOpenBusinessCard: () -> Unit = {},
    onOpenReader: () -> Unit = {},
    onOpenMarginTrim: () -> Unit = {},
    onCleanOcrText: () -> Unit = {},
    onResetToDefault: () -> Unit = {},
    onToggleHandwritingOcr: () -> Unit = {},
    onAutoWhiteBalanceChange: (Boolean) -> Unit = {},
    onOpenComparePages: () -> Unit = {},
    onOpenSplitDoc: () -> Unit = {},
    onSelectPageIndex: (Int) -> Unit = {},
    onAutoDeskew: () -> Unit = {},
    onOpenVersionHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val page = state.selectedPage
    val strings = LocalAppStrings.current
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val signatures = LocalSavedSignatures.current
    var compareMode by remember { mutableStateOf(false) }
    var holdOriginal by remember { mutableStateOf(false) }
    var selectTextMode by remember { mutableStateOf(false) }
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    var previewDragX by remember { mutableFloatStateOf(0f) }
    var activeHint by remember { mutableStateOf<OptionHint?>(null) }

    fun showHint(title: String, detail: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        activeHint = OptionHint(title, detail)
    }

    activeHint?.let { hint ->
        OptionHintDialog(hint = hint, onDismiss = { activeHint = null })
    }

    Column(
        modifier = if (pinPreview) modifier.fillMaxSize() else modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (pinPreview) 10.dp else 14.dp)
    ) {
        if (page == null) {
            StudioCard(title = strings.pageSettings, trailing = "—") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No page selected", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Capture or select a page to tune filters, sign/redact, compare before/after, or run offline English/Hindi OCR.",
                        fontSize = 13.sp,
                        color = PaperSnapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Column
        }

        val pageNo = state.selectedIndex + 1
        val previewBoxHeight = if (pinPreview) 228.dp else 285.dp
        val previewPad = if (pinPreview) 10.dp else 14.dp
        val previewImgHeight = if (pinPreview) 208.dp else 257.dp

        if (showLargePreview) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = PaperSnapColors.StageBg,
                border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PaperSnapColors.CardWhite.copy(alpha = 0.92f))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSelectAdjacent(-1) }, enabled = pageNo > 1, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page", tint = PaperSnapColors.InkPrimary)
                            }
                            Text(
                                text = "PAGE $pageNo / ${state.pages.size}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                color = PaperSnapColors.BrandGreen
                            )
                            IconButton(onClick = { onSelectAdjacent(+1) }, enabled = pageNo < state.pages.size, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page", tint = PaperSnapColors.InkPrimary)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        enabled = state.canUndoPageEdit,
                                        onClick = onUndoEdit,
                                        onLongClick = { showHint("Undo", "Steps back through your last edit (filters, sliders, rotation, OCR clean, text changes, markup, crop).") }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = "Undo",
                                    tint = if (state.canUndoPageEdit) PaperSnapColors.InkPrimary else PaperSnapColors.InkMuted.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        enabled = state.canRedoPageEdit,
                                        onClick = onRedoEdit,
                                        onLongClick = { showHint("Redo", "Re-applies the last edit step you undid on this page.") }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Redo,
                                    contentDescription = "Redo",
                                    tint = if (state.canRedoPageEdit) PaperSnapColors.InkPrimary else PaperSnapColors.InkMuted.copy(alpha = 0.3f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .pointerInput(page.id) {
                                        detectTapGestures(
                                            onPress = {
                                                holdOriginal = true
                                                tryAwaitRelease()
                                                holdOriginal = false
                                            }
                                        )
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = if (holdOriginal) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                border = BorderStroke(1.dp, if (holdOriginal) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Visibility,
                                        contentDescription = "Hold to view original",
                                        tint = if (holdOriginal) PaperSnapColors.MintInk else PaperSnapColors.InkMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .padding(end = if (pinPreview) 4.dp else 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .combinedClickable(
                                        onClick = { compareMode = !compareMode },
                                        onLongClick = { showHint("Before / After Compare", "Splits the preview with a draggable divider so you can compare the original scan against your enhanced edits.") }
                                    ),
                                shape = RoundedCornerShape(8.dp),
                                color = if (compareMode) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                border = BorderStroke(1.dp, if (compareMode) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Compare, contentDescription = "Compare", tint = if (compareMode) PaperSnapColors.MintInk else PaperSnapColors.InkMuted, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Compare", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (compareMode) PaperSnapColors.MintInk else PaperSnapColors.InkMuted)
                                }
                            }
                            if (pinPreview) {
                                Surface(
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onOpenExport),
                                    shape = RoundedCornerShape(8.dp),
                                    color = PaperSnapColors.BrandGreen
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.PictureAsPdf,
                                            contentDescription = "Open Export",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewBoxHeight)
                            .padding(previewPad)
                            .then(
                                if (!compareMode && !holdOriginal && state.pages.size > 1) {
                                    Modifier.pointerInput(page.id, state.pages.size) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { previewDragX = 0f },
                                            onHorizontalDrag = { _, dragAmount ->
                                                previewDragX = (previewDragX + dragAmount).coerceIn(-180f, 180f)
                                            },
                                            onDragEnd = {
                                                val dx = previewDragX
                                                previewDragX = 0f
                                                if (dx < -95f && pageNo < state.pages.size) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelectAdjacent(+1)
                                                } else if (dx > 95f && pageNo > 1) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelectAdjacent(-1)
                                                }
                                            },
                                            onDragCancel = { previewDragX = 0f }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (holdOriginal) {
                            val rawOriginal = remember(page.id, page.rot) {
                                page.copy(
                                    filter = EnhancementFilter.ORIGINAL,
                                    contrast = 100,
                                    bright = 100,
                                    saturation = 100,
                                    sharpness = 0,
                                    antiGlare = false,
                                    annotations = emptyList()
                                )
                            }
                            TransformedPageImage(
                                page = rawOriginal,
                                repository = repository,
                                maxSide = 1000,
                                modifier = Modifier.fillMaxWidth().height(previewImgHeight)
                            )
                            Surface(
                                modifier = Modifier.align(Alignment.TopStart),
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xD9102B27)
                            ) {
                                Text(
                                    "ORIGINAL",
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        } else if (compareMode) {
                            BeforeAfterCompareView(
                                page = page,
                                repository = repository,
                                signatures = signatures,
                                splitRatio = splitRatio,
                                onSplitChange = { splitRatio = it },
                                modifier = Modifier.fillMaxWidth().height(previewImgHeight)
                            )
                        } else {
                            TransformedPageImage(
                                page = page,
                                repository = repository,
                                maxSide = 1000,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(previewImgHeight)
                                    .graphicsLayer { translationX = previewDragX * 0.45f }
                            )
                        }
                        if (!compareMode && !holdOriginal && state.pages.size > 1) {
                            Surface(
                                modifier = Modifier.align(Alignment.BottomStart),
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xB8102B27)
                            ) {
                                Text(
                                    text = "← Swipe →",
                                    color = Color(0xFFD5F5E7),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (page.widthPx > 0 && page.heightPx > 0) {
                            val dimText = if (page.rot % 180 != 0) "${page.heightPx}×${page.widthPx}" else "${page.widthPx}×${page.heightPx}"
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xD9102B27))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                val annCount = if (page.annotations.isNotEmpty()) " · ${page.annotations.size} mark(s)" else ""
                                Text(
                                    text = "$dimText · ${page.rot}°${if (page.cropApplied) " · Cropped" else ""}$annCount",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    if (state.pages.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PaperSnapColors.CardWhite.copy(alpha = 0.85f))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.pages.forEachIndexed { idx, p ->
                                val isCur = idx == state.selectedIndex
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onSelectPageIndex(idx) },
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (isCur) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                    border = BorderStroke(if (isCur) 1.6.dp else 1.dp, if (isCur) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        TransformedPageImage(
                                            page = p,
                                            repository = repository,
                                            maxSide = 90,
                                            modifier = Modifier.size(width = 22.dp, height = 28.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                        Text(
                                            "P${idx + 1}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isCur) PaperSnapColors.MintInk else PaperSnapColors.InkMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val controlsModifier = if (pinPreview) {
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

        Column(modifier = controlsModifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StudioCard(title = strings.pageSettings, trailing = "PAGE $pageNo") {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Page name", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                    OutlinedTextField(
                        value = page.name,
                        onValueChange = onNameChange,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = textFieldColors()
                    )
                    OutlinedTextField(
                        value = page.bookmarkTitle,
                        onValueChange = onBookmarkTitleChange,
                        singleLine = true,
                        label = { Text("PDF bookmark title (optional)", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = textFieldColors()
                    )
                }

                // Filters row (Original, Whitepaper, Whiteboard, Grayscale, B&W, Color boost)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.imageEnhancement, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .combinedClickable(
                                        onClick = onResetToDefault,
                                        onLongClick = { showHint("Reset Default", "Restores this page to your default filter (${state.appSettings.defaultFilter.label}), contrast/brightness/saturation 100%, sharpness 0%, anti-glare off, and B&W threshold 140. Undoable.") }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = PaperSnapColors.InkMuted, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Default", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkMuted)
                            }
                            if (state.pages.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .combinedClickable(
                                            onClick = onApplyFilterToAll,
                                            onLongClick = { showHint(strings.applyToAll, "Copies the current page's filter, contrast, brightness, sharpness, saturation, anti-glare, and B&W settings to every page in this document.") }
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(strings.applyToAll, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        EnhancementFilter.entries.forEach { filter ->
                            val active = page.filter == filter
                            val hintText = when (filter) {
                                EnhancementFilter.ORIGINAL -> "Keeps the photo colors exactly as captured with no enhancement filter."
                                EnhancementFilter.WHITEPAPER -> "Brightens background paper to crisp white and sharpens dark text for printing."
                                EnhancementFilter.WHITEBOARD -> "Balances glare and boosts ink contrast for classroom whiteboards and notes."
                                EnhancementFilter.GRAY -> "Converts the scan to clean grayscale shades for smaller, readable documents."
                                EnhancementFilter.BW -> "Sharp pure black-and-white scan ideal for photocopies, faxes, and forms."
                                EnhancementFilter.COLOR -> "Boosts color vibrancy and clarity for receipts, diagrams, and ID cards."
                            }
                            Surface(
                                modifier = Modifier
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .combinedClickable(
                                        onClick = { onFilterChange(filter) },
                                        onLongClick = { showHint(filter.label, hintText) }
                                    ),
                                color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 13.dp)) {
                                    Text(
                                        text = filter.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (page.filter == EnhancementFilter.BW) {
                    LabeledSlider("B&W threshold", page.bwThreshold, 60f..220f, suffix = "", onValueChange = onBwThresholdChange, onValueChangeFinished = onSliderCommit)
                }

                LabeledSlider("Contrast", page.contrast, 70f..170f, onValueChange = onContrastChange, onValueChangeFinished = onSliderCommit)
                LabeledSlider("Brightness", page.bright, 70f..140f, onValueChange = onBrightnessChange, onValueChangeFinished = onSliderCommit)
                LabeledSlider("Sharpness", page.sharpness, 0f..100f, onValueChange = onSharpnessChange, onValueChangeFinished = onSliderCommit)
                if (page.filter != EnhancementFilter.GRAY && page.filter != EnhancementFilter.BW) {
                    LabeledSlider("Saturation", page.saturation, 0f..180f, onValueChange = onSaturationChange, onValueChangeFinished = onSliderCommit)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onAntiGlareChange(!page.antiGlare) },
                            onLongClick = { showHint("Anti-glare", "Reduces harsh camera flash shine on laminated ID cards, plastic covers, and glossy bills.") }
                        )
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Anti-glare (laminated IDs)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.InkPrimary)
                        Text("Softens harsh flash reflections on glossy cards & receipts.", fontSize = 10.5.sp, color = PaperSnapColors.InkMuted)
                    }
                    Switch(
                        checked = page.antiGlare,
                        onCheckedChange = onAntiGlareChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PaperSnapColors.BrandGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = PaperSnapColors.LineHairline
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onAutoWhiteBalanceChange(!page.autoWhiteBalance) },
                            onLongClick = { showHint("Auto White-Balance", "Neutralizes yellow indoor tube-light or cool evening shadow tints so paper looks clean white.") }
                        )
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Auto white-balance", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.InkPrimary)
                        Text("Fixes yellow bulb or warm/cool shadow casts.", fontSize = 10.5.sp, color = PaperSnapColors.InkMuted)
                    }
                    Switch(
                        checked = page.autoWhiteBalance,
                        onCheckedChange = onAutoWhiteBalanceChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PaperSnapColors.BrandGreen,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = PaperSnapColors.LineHairline
                        )
                    )
                }

                // Geometry + Markup actions (hold any button to view what it does)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.AutoMirrored.Rounded.RotateRight, strings.rotate90, onRotate, Modifier.weight(1f)) {
                        showHint(strings.rotate90, "Rotates the current page 90° clockwise. Can be undone anytime with Undo.")
                    }
                    EditToolButton(
                        icon = Icons.Rounded.Crop,
                        label = if (page.originalFileName != null) strings.recrop else strings.crop,
                        onClick = onCrop,
                        modifier = Modifier.weight(1f)
                    ) {
                        showHint(strings.crop, "Opens manual perspective crop with 4 corner + 4 edge handles and a magnifier loupe. Original stays safely backed up.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.Rounded.AutoFixHigh, strings.detectEdges, onDetectCorners, Modifier.weight(1f)) {
                        showHint(strings.detectEdges, "Automatically detects document borders and opens perspective crop pre-aligned to the corners.")
                    }
                    EditToolButton(Icons.Rounded.Draw, strings.markupSign, onOpenMarkup, Modifier.weight(1f)) {
                        showHint(strings.markupSign, "Opens Markup Studio to draw, highlight, erase, redact sensitive numbers, add e-signatures, tick/cross (✗), date, or multi-line text boxes.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.AutoMirrored.Rounded.MenuBook, strings.bookSplit, onSplitBook, Modifier.weight(1f)) {
                        showHint(strings.bookSplit, "Splits a wide two-page book spread photo down the middle into two separate portrait pages.")
                    }
                    EditToolButton(Icons.AutoMirrored.Rounded.ReceiptLong, strings.extractReceipt, onExtractReceipt, Modifier.weight(1f)) {
                        showHint(strings.extractReceipt, "Extracts vendor name, date, total amount, and GST from this receipt's OCR text for expense tracking.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.Rounded.AutoFixHigh, "Remove Fingers", onRemoveFingers, Modifier.weight(1f)) {
                        showHint("Remove Fingers", "Detects and cleans up fingers visible along the outer borders of the scanned page.")
                    }
                    EditToolButton(Icons.AutoMirrored.Rounded.MenuBook, "Dewarp Book", onDewarpBook, Modifier.weight(1f)) {
                        showHint("Dewarp Book", "Flattens curved lines near a book spine so pages read straighter and cleaner.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.Rounded.PictureAsPdf, "Passport Sheet", onOpenPassportSheet, Modifier.weight(1f)) {
                        showHint("Passport Sheet", "Tiles this portrait photo onto a 300 DPI printable 4×6 or A4 sheet (India/EU, US Visa, PAN, Stamp) with Create & Open PDF options.")
                    }
                    EditToolButton(Icons.Rounded.DocumentScanner, "Card Contact", onOpenBusinessCard, Modifier.weight(1f)) {
                        showHint("Card Contact", "Parses phone, email, company, and address from a business card scan so you can save to Contacts or share .vcf.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.Rounded.Visibility, "Reader Mode", onOpenReader, Modifier.weight(1f)) {
                        showHint("Reader Mode", "Opens full-screen pinch-to-zoom reader with OCR search highlights and Night Reading mode.")
                    }
                    EditToolButton(Icons.Rounded.Crop, "Trim Margins", onOpenMarginTrim, Modifier.weight(1f)) {
                        showHint("Trim Margins", "Shaves extra white borders, headers, or footers non-destructively from this page or all pages.")
                    }
                }
                if (state.pages.size >= 2) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditToolButton(Icons.Rounded.Compare, "Compare Pages", onOpenComparePages, Modifier.weight(1f)) {
                            showHint("Compare Pages", "Side-by-side zoomable visual comparator with change heatmap overlay to spot differences between two pages.")
                        }
                        EditToolButton(Icons.AutoMirrored.Rounded.MenuBook, "Split Doc", onOpenSplitDoc, Modifier.weight(1f)) {
                            showHint("Auto-Split Document", "Splits this multi-page document into separate library documents using blank divider pages or PDF bookmarks.")
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditToolButton(Icons.Rounded.AutoFixHigh, "Auto Deskew", onAutoDeskew, Modifier.weight(1f)) {
                        showHint("Auto Deskew (±12°)", "Detects fine tilt on scanned text lines and automatically levels the page upright. Saves a snapshot before deskewing.")
                    }
                    EditToolButton(Icons.Rounded.History, "History", onOpenVersionHistory, Modifier.weight(1f)) {
                        showHint("Version History", "View and restore up to 3 automatic pre-edit local snapshots for this page anytime.")
                    }
                }

                if (page.originalFileName != null && page.cropApplied) {
                    OutlinedButton(
                        onClick = onRevertCrop,
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardAlt)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Revert to uncropped original", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                }

                // OCR language selector + Run OCR + Read Aloud (TTS)
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        val hwEnabled = state.appSettings.ocrHandwritingMode
                        Surface(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = onToggleHandwritingOcr,
                                    onLongClick = {
                                        showHint(
                                            "Handwriting+ OCR (Offline)",
                                            "Enhances notebook/faint-pen scans locally with uneven-lighting cleanup and stroke contrast boost, then compares standard vs enhanced passes to pick the clearer text. Works 100% offline with zero model downloads."
                                        )
                                    }
                                ),
                            color = if (hwEnabled) Color(0xFF0E7490) else PaperSnapColors.CardAlt,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (hwEnabled) Color(0xFF0891B2) else PaperSnapColors.LineHairline)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 11.dp)) {
                                Text(
                                    text = if (hwEnabled) "Handwriting+ ON" else "Handwriting+",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hwEnabled) Color.White else PaperSnapColors.InkPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        OcrLanguage.entries.forEach { lang ->
                            val selected = state.appSettings.ocrLanguage == lang
                            Surface(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOcrLanguageChange(lang) },
                                color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 11.dp)) {
                                    Text(
                                        text = lang.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onRunOcr,
                            enabled = !state.ocrBusy,
                            modifier = Modifier.weight(1.2f).height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.MintBorder),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.MintSoft),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            if (state.ocrBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = PaperSnapColors.MintInk)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reading…", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk)
                            } else {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp), tint = PaperSnapColors.MintInk)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Run OCR", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk)
                            }
                        }
                        OutlinedButton(
                            onClick = onToggleReadAloud,
                            enabled = page.text.isNotBlank() || state.isSpeakingTts,
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (state.isSpeakingTts) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isSpeakingTts) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = PaperSnapColors.InkPrimary
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(if (state.isSpeakingTts) strings.stopReading else strings.readAloud, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
                        }
                    }

                    if (state.pages.size > 1) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onRunOcrAll,
                                enabled = !state.ocrBusy,
                                modifier = Modifier.weight(1f).height(38.dp),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("${strings.ocrAllPages} (${state.pages.size})", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onExportThisPage,
                                modifier = Modifier.weight(1f).height(38.dp),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.5f)),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(strings.exportThisPage, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen, maxLines = 1)
                            }
                        }
                    }
                }

                // OCR text
                val privacyFindings = remember(page.text) { PrivacyDetector.scanText(page.text) }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recognized text / notes", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        if (page.text.isNotBlank()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Clean OCR",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PaperSnapColors.MintInk,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onCleanOcrText)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = if (selectTextMode) "Edit" else "Select",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PaperSnapColors.InkMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { selectTextMode = !selectTextMode }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            clipboard.setText(AnnotatedString(page.text))
                                            onCopyText()
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp), tint = PaperSnapColors.BrandGreen)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Copy", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                                }
                            }
                        }
                    }
                    if (privacyFindings.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFFF7ED),
                            border = BorderStroke(1.dp, Color(0xFFFDBA74))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFFC2410C), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${privacyFindings.size} sensitive item(s): ${privacyFindings.take(2).joinToString { it.maskedPreview }}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF9A3412),
                                        maxLines = 2
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable(onClick = onAutoMaskPrivacy),
                                    color = Color(0xFFEA580C),
                                    shape = RoundedCornerShape(7.dp)
                                ) {
                                    Text(
                                        text = "Auto-Mask",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (selectTextMode && page.text.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = PaperSnapColors.CardAlt,
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                        ) {
                            Box(modifier = Modifier.verticalScroll(rememberScrollState()).padding(10.dp)) {
                                SelectionContainer {
                                    Text(
                                        text = page.text,
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp,
                                        color = PaperSnapColors.InkPrimary
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = page.text,
                            onValueChange = onTextChange,
                            placeholder = { Text("OCR result or notes…", fontSize = 13.sp, color = PaperSnapColors.InkMuted) },
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = textFieldColors()
                        )
                    }
                    state.suggestedTitleForActiveDoc?.let { suggested ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onApplySuggestedTitle(suggested) },
                            shape = RoundedCornerShape(9.dp),
                            color = PaperSnapColors.MintSoft,
                            border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
                        ) {
                            Text(
                                text = "Use title: \"$suggested\"",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.MintInk,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                    Text(state.ocrStatus, fontSize = 11.5.sp, lineHeight = 16.sp, color = PaperSnapColors.InkMuted)
                }
            }
        }
            if (pinPreview) {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun BeforeAfterCompareView(
    page: com.papersnap.studio.core.DocumentPage,
    repository: PageRepository,
    signatures: Map<String, com.papersnap.studio.core.SavedSignature>,
    splitRatio: Float,
    onSplitChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val beforeBmp by produceState<Bitmap?>(null, page.fileName, page.revision, page.rot) {
        value = repository.loadRotatedBitmap(page, maxSide = 900)
    }
    val afterBmp by produceState<Bitmap?>(
        null,
        page.fileName, page.revision, page.rot, page.filter, page.contrast, page.bright,
        page.saturation, page.sharpness, page.antiGlare, page.bwThreshold, page.annotations.hashCode()
    ) {
        value = repository.loadEnhancedBitmap(page, maxSide = 900, signatures = signatures)
    }

    val b = beforeBmp
    val a = afterBmp
    if (b == null || a == null || b.isRecycled || a.isRecycled) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = PaperSnapColors.BrandGreen, modifier = Modifier.size(26.dp))
        }
        return
    }
    val bImg = remember(b) { b.asImageBitmap() }
    val aImg = remember(a) { a.asImageBitmap() }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onSplitChange((change.position.x / size.width).coerceIn(0.05f, 0.95f))
                    }
                }
        ) {
            val scale = min(size.width / aImg.width, size.height / aImg.height)
            val dw = aImg.width * scale
            val dh = aImg.height * scale
            val left = (size.width - dw) / 2f
            val top = (size.height - dh) / 2f
            val splitX = size.width * splitRatio

            // Right side: Enhanced (After)
            drawImage(aImg, IntOffset.Zero, IntSize(aImg.width, aImg.height), IntOffset(left.roundToInt(), top.roundToInt()), IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)))
            // Left side: Original (Before)
            clipRect(0f, 0f, splitX, size.height) {
                drawImage(bImg, IntOffset.Zero, IntSize(bImg.width, bImg.height), IntOffset(left.roundToInt(), top.roundToInt()), IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)))
            }
            drawLine(Color(0xFF27D99A), Offset(splitX, top), Offset(splitX, top + dh), strokeWidth = 4f)
            drawCircle(Color.White, radius = 14f, center = Offset(splitX, size.height / 2f))
            drawCircle(Color(0xFF146B57), radius = 14f, center = Offset(splitX, size.height / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("BEFORE", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0x99000000)).padding(horizontal = 5.dp, vertical = 2.dp))
            Text("AFTER", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xCC146B57)).padding(horizontal = 5.dp, vertical = 2.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditToolButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(clickMod),
        shape = RoundedCornerShape(10.dp),
        color = PaperSnapColors.CardAlt,
        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = PaperSnapColors.InkPrimary)
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
        }
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    suffix: String = "%",
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit = {}
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
            Text("$value$suffix", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.BrandGreen)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = PaperSnapColors.BrandGreen,
                activeTrackColor = PaperSnapColors.BrandGreen,
                inactiveTrackColor = PaperSnapColors.LineHairline
            )
        )
    }
}

@Composable
fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PaperSnapColors.BrandGreen,
    unfocusedBorderColor = PaperSnapColors.LineHairline,
    focusedContainerColor = PaperSnapColors.CardWhite,
    unfocusedContainerColor = PaperSnapColors.CardWhite,
    focusedTextColor = PaperSnapColors.InkPrimary,
    unfocusedTextColor = PaperSnapColors.InkPrimary,
    cursorColor = PaperSnapColors.BrandGreen
)
