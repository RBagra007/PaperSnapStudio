package com.papersnap.studio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.ExportFormat
import com.papersnap.studio.core.ExportImageFormat
import com.papersnap.studio.core.ExportPreset
import com.papersnap.studio.core.LocalAppStrings
import com.papersnap.studio.core.PageMargin
import com.papersnap.studio.core.PageOrientation
import com.papersnap.studio.core.PagesPerSheet
import com.papersnap.studio.core.PaperSize
import com.papersnap.studio.core.PdfGenerator
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.core.WatermarkPosition
import com.papersnap.studio.core.WatermarkPreset
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.PaperSnapUiState
import com.papersnap.studio.ui.components.ExportSheetMode
import com.papersnap.studio.ui.components.StudioCard
import com.papersnap.studio.ui.components.TransformedPageImage
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.roundToInt

@Composable
fun ExportScreen(
    state: PaperSnapUiState,
    repository: PageRepository,
    savedSignatures: List<SavedSignature> = emptyList(),
    onToggleExportPage: (Long) -> Unit = {},
    onSelectAllExportPages: () -> Unit = {},
    onClearExportPageSelection: () -> Unit = {},
    onApplyPreset: (ExportPreset) -> Unit = {},
    onOpenExportSheet: (ExportFormat, ExportSheetMode) -> Unit = { _, _ -> },
    onFileNameChange: (String) -> Unit,
    onPaperSizeChange: (PaperSize) -> Unit,
    onOrientationChange: (PageOrientation) -> Unit,
    onQualityChange: (Int) -> Unit,
    onMarginChange: (PageMargin) -> Unit,
    onPagesPerSheetChange: (PagesPerSheet) -> Unit,
    onTargetMaxKbChange: (Int) -> Unit = {},
    onWatermarkTextChange: (String) -> Unit = {},
    onWatermarkSignatureChange: (String?) -> Unit = {},
    onWatermarkPositionChange: (WatermarkPosition) -> Unit = {},
    onWatermarkOpacityChange: (Float) -> Unit = {},
    onWatermarkAngleChange: (Float) -> Unit = {},
    onAddBookmarksChange: (Boolean) -> Unit = {},
    onDarkReadingModeChange: (Boolean) -> Unit = {},
    onBookletModeChange: (Boolean) -> Unit = {},
    onHeaderChange: (String) -> Unit = {},
    onFooterChange: (String) -> Unit = {},
    onDateStampChange: (Boolean) -> Unit = {},
    onPageNumbersChange: (Boolean) -> Unit,
    onTextLayerChange: (Boolean) -> Unit,
    onExportPdf: (userPassword: String?) -> Unit,
    onExportImages: (ExportImageFormat) -> Unit,
    onExportLongImage: () -> Unit = {},
    onExportDocx: () -> Unit = {},
    onExportXlsx: () -> Unit = {},
    onExportReceiptCsv: () -> Unit = {},
    onExportText: (asMarkdown: Boolean) -> Unit = {},
    onExportTableCsv: () -> Unit = {},
    onPrint: () -> Unit,
    onSharePdf: () -> Unit,
    onOpenPdf: () -> Unit,
    onSavePdfCopy: () -> Unit,
    onOpenOrBuildPdf: () -> Unit = onOpenPdf,
    onSaveOrBuildPdf: () -> Unit = onSavePdfCopy,
    onShareOrBuildPdf: () -> Unit = onSharePdf,
    onLanTransferPdf: () -> Unit = {},
    onExportZipBundle: () -> Unit = {},
    onSaveProject: () -> Unit,
    onImportProject: () -> Unit,
    onRequestEncryptedBackup: () -> Unit = {},
    onRequestRestoreBackup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val settings = state.pdfSettings
    val selectedCount = state.exportablePages.size
    val sheetCount = PdfGenerator.sheetCountFor(selectedCount, settings.pagesPerSheet)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (state.pages.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = PaperSnapColors.CardWhite,
                border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pages to export", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            Text(
                                text = if (settings.pagesPerSheet.count > 1 && selectedCount > 0) {
                                    "Selected $selectedCount / ${state.pages.size} → $sheetCount sheet(s)"
                                } else {
                                    "Selected $selectedCount / ${state.pages.size} · Tap to toggle"
                                },
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(onClick = onSelectAllExportPages),
                                color = if (selectedCount == state.pages.size) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(1.dp, if (selectedCount == state.pages.size) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Text(
                                    "All",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedCount == state.pages.size) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(onClick = onClearExportPageSelection),
                                color = if (selectedCount == 0) PaperSnapColors.DangerBg else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(1.dp, if (selectedCount == 0) PaperSnapColors.DangerRed.copy(alpha = 0.5f) else PaperSnapColors.LineHairline)
                            ) {
                                Text(
                                    "None",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedCount == 0) PaperSnapColors.DangerRed else PaperSnapColors.InkPrimary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.pages.forEachIndexed { idx, page ->
                            val included = page.id !in state.excludedExportPageIds
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleExportPage(page.id) }
                            ) {
                                Surface(
                                    modifier = Modifier.size(width = 64.dp, height = 84.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = PaperSnapColors.StageBg,
                                    border = BorderStroke(
                                        width = if (included) 2.dp else 1.dp,
                                        color = if (included) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
                                    )
                                ) {
                                    Box(modifier = Modifier.padding(3.dp)) {
                                        TransformedPageImage(
                                            page = page,
                                            repository = repository,
                                            maxSide = 220,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(78.dp)
                                                .graphicsLayer { alpha = if (included) 1f else 0.3f }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(if (included) PaperSnapColors.BrandGreen else Color(0xAA000000)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (included) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Included", tint = Color.White, modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (included) PaperSnapColors.MintInk else PaperSnapColors.InkMuted
                                )
                            }
                        }
                    }
                    if (selectedCount == 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Select at least 1 page to export PDF, images, Word, or Excel.",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PaperSnapColors.DangerRed
                        )
                    }
                }
            }
        }

        StudioCard(title = strings.exportAndSave, trailing = strings.allFormats) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("File name", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                    OutlinedTextField(
                        value = settings.fileName,
                        onValueChange = onFileNameChange,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = textFieldColors()
                    )
                }

                // One-tap Export Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Quick presets", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExportPreset.entries.forEach { preset ->
                            val matches = settings.paperSize == preset.paperSize &&
                                settings.orientation == preset.orientation &&
                                settings.targetMaxSizeKb == preset.targetMaxSizeKb &&
                                settings.qualityPercent == preset.qualityPercent &&
                                settings.margin == preset.margin &&
                                settings.bookletMode == preset.bookletMode &&
                                settings.darkReadingMode == preset.darkReadingMode &&
                                (preset.addBookmarks == null || settings.addBookmarks == preset.addBookmarks) &&
                                (preset.addPageNumbers == null || settings.addPageNumbers == preset.addPageNumbers) &&
                                (preset.addTextLayer == null || settings.addTextLayer == preset.addTextLayer)
                            Surface(
                                modifier = Modifier
                                    .height(33.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onApplyPreset(preset) },
                                color = if (matches) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (matches) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(
                                        preset.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (matches) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                SegmentedChoiceRow("Paper size", PaperSize.entries, settings.paperSize, { it.label }, onPaperSizeChange)
                SegmentedChoiceRow("Orientation", PageOrientation.entries, settings.orientation, { it.label }, onOrientationChange)
                SegmentedChoiceRow("Pages per sheet", PagesPerSheet.entries, settings.pagesPerSheet, { "${it.label} / sheet" }, onPagesPerSheetChange)

                // Target PDF size compression (e.g. Under 100 KB / 200 KB for govt portals)
                val sizeTargets = listOf(0 to "Off", 100 to "100KB", 200 to "200KB", 500 to "500KB", 1024 to "1MB")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Compress under target size", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sizeTargets.forEach { (kb, label) ->
                            val active = settings.targetMaxSizeKb == kb
                            Surface(
                                modifier = Modifier.height(34.dp).clip(RoundedCornerShape(8.dp)).clickable { onTargetMaxKbChange(kb) },
                                color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary)
                                }
                            }
                        }
                    }
                }

                if (settings.targetMaxSizeKb == 0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Estimated PDF size",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PaperSnapColors.InkMuted
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PaperSnapColors.MintSoft,
                            border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
                        ) {
                            Text(
                                text = com.papersnap.studio.core.PdfSizeEstimator.formatEstimate(state.exportablePages, settings),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.MintInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    LabeledSlider("Image quality", settings.qualityPercent, 45f..100f, onValueChange = onQualityChange)
                }
                SegmentedChoiceRow("Margins", PageMargin.entries, settings.margin, { it.label }, onMarginChange)

                // Watermark presets + custom input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Watermark / KYC stamp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WatermarkPreset.entries.filter { it != WatermarkPreset.CUSTOM }.forEach { preset ->
                            val active = settings.watermarkText == preset.text
                            Surface(
                                modifier = Modifier.height(33.dp).clip(RoundedCornerShape(8.dp)).clickable { onWatermarkTextChange(preset.text) },
                                color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                    Text(preset.label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = settings.watermarkText,
                        onValueChange = onWatermarkTextChange,
                        singleLine = true,
                        placeholder = { Text("Optional custom watermark (English or हिंदी)…", fontSize = 12.sp, color = PaperSnapColors.InkMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(9.dp),
                        colors = textFieldColors()
                    )
                    val logoItems = savedSignatures.filter { it.imageFileName != null }
                    if (logoItems.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                modifier = Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).clickable { onWatermarkSignatureChange(null) },
                                color = if (settings.watermarkSignatureId == null) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (settings.watermarkSignatureId == null) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                    Text("No Logo", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                }
                            }
                            logoItems.forEach { sig ->
                                val selected = settings.watermarkSignatureId == sig.id
                                Surface(
                                    modifier = Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).clickable { onWatermarkSignatureChange(sig.id) },
                                    color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                        Text("Logo: ${sig.name.take(14)}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary)
                                    }
                                }
                            }
                        }
                    }
                    if (settings.watermarkText.isNotBlank() || settings.watermarkSignatureId != null) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WatermarkPosition.entries.forEach { pos ->
                                val selected = settings.watermarkPosition == pos
                                Surface(
                                    modifier = Modifier.height(32.dp).clip(RoundedCornerShape(8.dp)).clickable { onWatermarkPositionChange(pos) },
                                    color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                        Text(pos.label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary)
                                    }
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacity ${(settings.watermarkOpacity * 100).roundToInt()}%", fontSize = 11.sp, color = PaperSnapColors.InkLabel)
                            Text("Angle ${settings.watermarkAngleDeg.roundToInt()}°", fontSize = 11.sp, color = PaperSnapColors.InkLabel)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Slider(
                                value = settings.watermarkOpacity,
                                onValueChange = onWatermarkOpacityChange,
                                valueRange = 0.08f..0.75f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = PaperSnapColors.BrandGreen, activeTrackColor = PaperSnapColors.BrandGreen)
                            )
                            Slider(
                                value = settings.watermarkAngleDeg,
                                onValueChange = onWatermarkAngleChange,
                                valueRange = -60f..60f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(thumbColor = PaperSnapColors.BrandGreen, activeTrackColor = PaperSnapColors.BrandGreen)
                            )
                        }
                        val previewPage = state.exportablePages.firstOrNull() ?: state.pages.firstOrNull()
                        if (previewPage != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(124.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = PaperSnapColors.StageBg,
                                border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                                    TransformedPageImage(
                                        page = previewPage,
                                        repository = repository,
                                        maxSide = 360,
                                        modifier = Modifier.height(112.dp)
                                    )
                                    val wmLabel = settings.watermarkText.trim().ifBlank {
                                        savedSignatures.firstOrNull { it.id == settings.watermarkSignatureId }?.name?.let { "LOGO: $it" }.orEmpty()
                                    }
                                    if (wmLabel.isNotEmpty()) {
                                        val align = when (settings.watermarkPosition) {
                                            WatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
                                            WatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                                            else -> Alignment.Center
                                        }
                                        if (settings.watermarkPosition == WatermarkPosition.TILED) {
                                            Column(
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        alpha = settings.watermarkOpacity
                                                        rotationZ = settings.watermarkAngleDeg
                                                    },
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                repeat(3) {
                                                    Text(wmLabel, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF146B57), maxLines = 1)
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = wmLabel,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF146B57),
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .align(align)
                                                    .padding(8.dp)
                                                    .graphicsLayer {
                                                        alpha = settings.watermarkOpacity
                                                        rotationZ = if (settings.watermarkPosition == WatermarkPosition.DIAGONAL) settings.watermarkAngleDeg else 0f
                                                    }
                                            )
                                        }
                                    }
                                    Text(
                                        "LIVE PREVIEW",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xAA102B27))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = settings.headerText,
                        onValueChange = onHeaderChange,
                        singleLine = true,
                        label = { Text("Header", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(9.dp),
                        colors = textFieldColors()
                    )
                    OutlinedTextField(
                        value = settings.footerText,
                        onValueChange = onFooterChange,
                        singleLine = true,
                        label = { Text("Footer", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(9.dp),
                        colors = textFieldColors()
                    )
                }

                ToggleOptionRow("Add date stamp", settings.addDateStamp, onDateStampChange)
                ToggleOptionRow("Add page numbers", settings.addPageNumbers, onPageNumbersChange)
                ToggleOptionRow("Add text as selectable PDF text", settings.addTextLayer, onTextLayerChange)
                ToggleOptionRow("Add PDF outline bookmarks", settings.addBookmarks, onAddBookmarksChange)
                ToggleOptionRow("Dark-mode reading PDF (inverted)", settings.darkReadingMode, onDarkReadingModeChange)
                ToggleOptionRow("Booklet print order (A4 2-up)", settings.bookletMode, onBookletModeChange)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedButton(
                        onClick = { onExportText(false) },
                        enabled = selectedCount > 0 && !state.exportBusy,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("Export .TXT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onExportText(true) },
                        enabled = selectedCount > 0 && !state.exportBusy,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("Export .MD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportTableCsv,
                        enabled = selectedCount > 0 && !state.exportBusy,
                        modifier = Modifier.weight(1f).height(38.dp),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("Table .CSV", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen, maxLines = 1)
                    }
                }

                val canOpenSheet = selectedCount > 0 || state.documents.any { !it.isTrashed && !it.isLocked }
                val defaultFmt = state.appSettings.lastExportFormat
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onOpenExportSheet(defaultFmt, ExportSheetMode.EXPORT_OR_SHARE) },
                        enabled = canOpenSheet && !state.exportBusy,
                        modifier = Modifier.weight(1.1f).height(44.dp),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        if (state.exportBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Wait…", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.White, maxLines = 1)
                        } else {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(strings.exportAction, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { onOpenExportSheet(defaultFmt, ExportSheetMode.SAVE_ONLY) },
                        enabled = canOpenSheet && !state.exportBusy,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.2.dp, PaperSnapColors.BrandGreen),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = PaperSnapColors.BrandGreen)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(strings.saveAction, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PaperSnapColors.BrandGreen, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenOrBuildPdf,
                        enabled = (selectedCount > 0 || state.lastExport != null) && !state.exportBusy,
                        modifier = Modifier.weight(0.95f).height(44.dp),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = PaperSnapColors.MintInk)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Open", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PaperSnapColors.MintInk, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPrint,
                        enabled = selectedCount > 0 && !state.exportBusy,
                        modifier = Modifier.weight(0.95f).height(44.dp),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(14.dp), tint = PaperSnapColors.InkPrimary)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(strings.printAction, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PaperSnapColors.InkPrimary, maxLines = 1)
                    }
                }

                if (state.exportStatus.isNotBlank()) {
                    Text(state.exportStatus, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PaperSnapColors.MintInk)
                }

                Text(
                    "Choose Export or Save to pick format (PDF, Lock PDF, JPEG, PNG, Long, DOCX, XLSX, CSV). Runs 100% locally and strips EXIF/GPS metadata.",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = PaperSnapColors.InkMuted
                )
            }
        }

        // Separate dedicated PDF Quick Actions card (Open, Save, Share PDF)
        if (selectedCount > 0 || state.lastExport != null) {
            val readyExport = state.lastExport
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = PaperSnapColors.MintSoft,
                border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = PaperSnapColors.BrandGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = readyExport?.fileName ?: "PDF Quick Actions",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.MintInk
                            )
                            val subtitle = if (readyExport != null) {
                                val lockTag = if (readyExport.isEncrypted) " · Password-locked" else ""
                                "${readyExport.pageCount} sheet(s) · ${"%.0f".format((readyExport.sizeBytes / 1024.0).coerceAtLeast(1.0))} KB$lockTag"
                            } else {
                                "1-tap Open, Save, or Share PDF for $selectedCount selected page(s)"
                            }
                            Text(
                                text = subtitle,
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.NoticeText
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = if (readyExport != null) onOpenPdf else onOpenOrBuildPdf,
                            enabled = !state.exportBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Open PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = if (readyExport != null) onSavePdfCopy else onSaveOrBuildPdf,
                            enabled = !state.exportBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardWhite),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.MintInk)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = if (readyExport != null) onSharePdf else onShareOrBuildPdf,
                            enabled = !state.exportBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardWhite),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = PaperSnapColors.MintInk)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share PDF", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onLanTransferPdf,
                        enabled = !state.exportBusy && (selectedCount > 0 || readyExport != null),
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardWhite)
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Offline Wi-Fi Transfer (QR to PC / Phone)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                    }
                    OutlinedButton(
                        onClick = onExportZipBundle,
                        enabled = !state.exportBusy && selectedCount > 0,
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardWhite)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.InkPrimary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export ZIP Bundle (PDF + OCR TXT + Images)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                }
            }
        }

        StudioCard(title = "Backup & web project", trailing = "AES-256 / JSON") {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Save a password-encrypted .papersnap.backup archive of your whole library or .papersnap.json project files.", fontSize = 12.sp, color = PaperSnapColors.InkMuted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onRequestEncryptedBackup, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, PaperSnapColors.LineHairline)) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Backup", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    OutlinedButton(onClick = onRequestRestoreBackup, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, PaperSnapColors.LineHairline)) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSaveProject, enabled = state.pages.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, PaperSnapColors.LineHairline)) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    OutlinedButton(onClick = onImportProject, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, PaperSnapColors.LineHairline)) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SegmentedChoiceRow(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            options.forEach { option ->
                val active = option == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelect(option) },
                    color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = labelOf(option),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleOptionRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = PaperSnapColors.InkLabel, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PaperSnapColors.BrandGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = PaperSnapColors.LineHairline
            )
        )
    }
}
