package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.ExpiryReminderHelper
import com.papersnap.studio.core.NormPoint
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.core.SignatureInkColor
import com.papersnap.studio.core.SignatureKind
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Activity-hosted manager launched from Settings to view, add, upload (auto bg removal),
 * draw, edit metadata/details, set defaults, and delete saved digital signatures & stamps/logos.
 */
@Composable
fun SignatureStampManagerDialog(
    savedSignatures: List<SavedSignature>,
    signatureBitmaps: Map<String, Bitmap>,
    defaultSignatureId: String?,
    defaultStampId: String?,
    pendingUploadedSignatureBitmap: Bitmap?,
    pendingUploadSignatureKind: SignatureKind,
    onPickSignatureImage: (SignatureKind) -> Unit,
    onProcessSignatureImage: suspend (source: Bitmap, sensitivity: Int, inkColorArgb: Long?) -> Bitmap?,
    onSaveUploadedSignature: (cleanedBitmap: Bitmap, name: String, details: String, kind: SignatureKind, onSavedId: (String) -> Unit) -> Unit,
    onClearPendingSignatureBitmap: () -> Unit,
    onSaveDrawnSignature: (SavedSignature) -> Unit,
    onUpdateSignature: (id: String, name: String, details: String, colorArgb: Long) -> Unit,
    onSetDefaultSignature: (SavedSignature) -> Unit,
    onDeleteSignature: (SavedSignature) -> Unit,
    onExportSignaturePng: (SavedSignature) -> Unit = {},
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(SignatureKind.SIGNATURE) }
    var showDrawDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<SavedSignature?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingCropItem by remember { mutableStateOf<PendingSignatureCrop?>(null) }

    val signatureItems = remember(savedSignatures) { savedSignatures.filter { it.kind == SignatureKind.SIGNATURE } }
    val stampItems = remember(savedSignatures) { savedSignatures.filter { it.kind == SignatureKind.STAMP } }
    val visibleItems = if (activeTab == SignatureKind.SIGNATURE) signatureItems else stampItems

    BackHandler {
        when {
            pendingCropItem != null -> pendingCropItem = null
            pendingUploadedSignatureBitmap != null -> onClearPendingSignatureBitmap()
            editTarget != null -> editTarget = null
            showDrawDialog -> showDrawDialog = false
            else -> onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PaperSnapColors.MintSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = PaperSnapColors.BrandGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Signatures & Stamps",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.InkPrimary
                            )
                            Text(
                                text = "Saved offline & synced in AES-256 backups",
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Segmented tab switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ManagerTabPill(
                        label = "Signatures (${signatureItems.size})",
                        selected = activeTab == SignatureKind.SIGNATURE,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            activeTab = SignatureKind.SIGNATURE
                            confirmDeleteId = null
                        }
                    )
                    ManagerTabPill(
                        label = "Stamps / Logos (${stampItems.size})",
                        selected = activeTab == SignatureKind.STAMP,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            activeTab = SignatureKind.STAMP
                            confirmDeleteId = null
                        }
                    )
                }

                // Saved list
                if (visibleItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (activeTab == SignatureKind.SIGNATURE) Icons.Rounded.Draw else Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = PaperSnapColors.InkMuted.copy(alpha = 0.5f),
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = if (activeTab == SignatureKind.SIGNATURE) {
                                    "No digital signatures saved yet"
                                } else {
                                    "No stamps or logos saved yet"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.InkPrimary
                            )
                            Text(
                                text = if (activeTab == SignatureKind.SIGNATURE) {
                                    "Upload a photo (background auto-removed) or draw your signature below to reuse on any scanned page."
                                } else {
                                    "Upload a rubber stamp or company logo (background auto-removed) with GST/company details to stamp invoices & documents."
                                },
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = PaperSnapColors.InkMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(visibleItems, key = { it.id }) { item ->
                            val isDefault = if (item.kind == SignatureKind.STAMP) {
                                defaultStampId == item.id
                            } else {
                                defaultSignatureId == item.id
                            }
                            SignatureManagerCard(
                                sig = item,
                                bitmap = item.imageFileName?.let { signatureBitmaps[item.id] },
                                isDefault = isDefault,
                                awaitingDeleteConfirm = confirmDeleteId == item.id,
                                onSetDefault = { onSetDefaultSignature(item) },
                                onEdit = { editTarget = item },
                                onExportPng = { onExportSignaturePng(item) },
                                onRequestDelete = { confirmDeleteId = item.id },
                                onCancelDelete = { confirmDeleteId = null },
                                onConfirmDelete = {
                                    confirmDeleteId = null
                                    onDeleteSignature(item)
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Footer action buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTab == SignatureKind.SIGNATURE) {
                        OutlinedButton(
                            onClick = { showDrawDialog = true },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen)
                        ) {
                            Icon(Icons.Rounded.Draw, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Draw sign", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                        }
                        Button(
                            onClick = { onPickSignatureImage(SignatureKind.SIGNATURE) },
                            modifier = Modifier.weight(1.2f).height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Upload sign", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    } else {
                        Button(
                            onClick = { onPickSignatureImage(SignatureKind.STAMP) },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                        ) {
                            Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Upload logo / stamp (auto remove bg)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        pendingUploadedSignatureBitmap?.let { srcBmp ->
            UploadedSignatureCleanupOverlay(
                sourceBitmap = srcBmp,
                kind = pendingUploadSignatureKind,
                saveButtonLabel = "Next: Crop",
                onProcess = onProcessSignatureImage,
                onSave = { cleaned, sigName, sigDetails ->
                    pendingCropItem = PendingSignatureCrop(
                        bitmap = cleaned,
                        name = sigName,
                        details = sigDetails,
                        kind = pendingUploadSignatureKind,
                        autoCropInitially = false
                    )
                    onClearPendingSignatureBitmap()
                },
                onDismiss = onClearPendingSignatureBitmap
            )
        }

        pendingCropItem?.let { item ->
            SignatureImageCropModal(
                sourceBitmap = item.bitmap,
                title = if (item.kind == SignatureKind.STAMP) "Crop Stamp / Logo" else "Crop Signature",
                autoCropInitially = item.autoCropInitially,
                onConfirm = { cropped ->
                    pendingCropItem = null
                    onSaveUploadedSignature(cropped, item.name, item.details, item.kind) {
                        activeTab = item.kind
                    }
                },
                onCancel = { pendingCropItem = null }
            )
        }
    }

    if (showDrawDialog) {
        SignatureDrawDialog(
            defaultColor = 0xFF0F2C59L,
            saveButtonLabel = "Next: Crop",
            onUploadPhoto = {
                showDrawDialog = false
                onPickSignatureImage(SignatureKind.SIGNATURE)
            },
            onSave = { sig ->
                val rendered = renderDrawnSignatureToTransparentBitmap(sig)
                showDrawDialog = false
                pendingCropItem = PendingSignatureCrop(
                    bitmap = rendered,
                    name = sig.name,
                    details = sig.details,
                    kind = SignatureKind.SIGNATURE,
                    autoCropInitially = true
                )
            },
            onDismiss = { showDrawDialog = false }
        )
    }

    editTarget?.let { target ->
        EditSignatureDetailsDialog(
            sig = target,
            onSave = { name, details, color ->
                onUpdateSignature(target.id, name, details, color)
                editTarget = null
            },
            onDismiss = { editTarget = null }
        )
    }
}

private data class PendingSignatureCrop(
    val bitmap: Bitmap,
    val name: String,
    val details: String,
    val kind: SignatureKind,
    val autoCropInitially: Boolean
)

@Composable
private fun ManagerTabPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SignatureManagerCard(
    sig: SavedSignature,
    bitmap: Bitmap?,
    isDefault: Boolean,
    awaitingDeleteConfirm: Boolean,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onExportPng: () -> Unit = {},
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PaperSnapColors.CardAlt,
        border = BorderStroke(
            width = if (isDefault) 1.5.dp else 1.dp,
            color = if (isDefault) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
        )
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SavedSignaturePreviewBox(
                    sig = sig,
                    bitmap = bitmap,
                    modifier = Modifier.size(width = 104.dp, height = 64.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = sig.name,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PaperSnapColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isDefault) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(PaperSnapColors.BrandGreen)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("Default", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val kindLabel = when {
                            sig.kind == SignatureKind.STAMP -> "Stamp / Logo PNG"
                            sig.imageFileName != null -> "Digital PNG"
                            else -> "Drawn"
                        }
                        Text(
                            text = kindLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PaperSnapColors.MintInk
                        )
                        if (sig.createdAtMillis > 0L) {
                            Text(
                                text = "· ${ExpiryReminderHelper.formatDate(sig.createdAtMillis)}",
                                fontSize = 10.5.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
                    }
                    if (sig.details.isNotBlank()) {
                        Text(
                            text = sig.details,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = PaperSnapColors.InkLabel,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "No details added — tap Edit to add",
                            fontSize = 10.5.sp,
                            color = PaperSnapColors.InkMuted
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = PaperSnapColors.LineHairline)

            if (awaitingDeleteConfirm) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Delete \"${sig.name}\"?", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.DangerRed)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onCancelDelete, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("Cancel", fontSize = 12.sp, color = PaperSnapColors.InkPrimary)
                        }
                        Button(
                            onClick = onConfirmDelete,
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.DangerRed),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Delete", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSetDefault,
                        modifier = Modifier.weight(1.2f).height(34.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        border = BorderStroke(1.dp, if (isDefault) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                    ) {
                        Icon(
                            if (isDefault) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = null,
                            tint = if (isDefault) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isDefault) "Default" else "Set default",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDefault) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(0.9f).height(34.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = PaperSnapColors.InkPrimary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    IconButton(onClick = onExportPng, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Export transparent PNG",
                            tint = PaperSnapColors.BrandGreen,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onRequestDelete, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = PaperSnapColors.DangerRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SavedSignaturePreviewBox(
    sig: SavedSignature,
    bitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF3F6F4)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle checkerboard backdrop for transparent PNGs
            val cell = 8.dp.toPx()
            if (sig.imageFileName != null) {
                var y = 0f
                var r = 0
                while (y < size.height) {
                    var x = 0f
                    var c = 0
                    while (x < size.width) {
                        if ((r + c) % 2 == 1) {
                            drawRect(Color(0xFFE0E7E3), Offset(x, y), Size(cell, cell))
                        }
                        x += cell
                        c++
                    }
                    y += cell
                    r++
                }
            } else {
                drawRect(Color.White)
            }

            if (bitmap != null && !bitmap.isRecycled) {
                val pad = 6.dp.toPx()
                val availW = (size.width - pad * 2).coerceAtLeast(1f)
                val availH = (size.height - pad * 2).coerceAtLeast(1f)
                val srcAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
                val drawW = if (availW / availH > srcAspect) availH * srcAspect else availW
                val drawH = if (availW / availH > srcAspect) availH else availW / srcAspect
                drawImage(
                    image = bitmap.asImageBitmap(),
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bitmap.width, bitmap.height),
                    dstOffset = IntOffset(((size.width - drawW) * 0.5f).roundToInt(), ((size.height - drawH) * 0.5f).roundToInt()),
                    dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
                )
            } else if (sig.strokes.isNotEmpty()) {
                val pad = 6.dp.toPx()
                val bw = (size.width - pad * 2).coerceAtLeast(1f)
                val bh = (size.height - pad * 2).coerceAtLeast(1f)
                sig.strokes.forEach { st ->
                    if (st.size < 2) return@forEach
                    path.reset()
                    path.moveTo(pad + st[0].x * bw, pad + st[0].y * bh)
                    for (i in 1 until st.size) {
                        path.lineTo(pad + st[i].x * bw, pad + st[i].y * bh)
                    }
                    drawPath(path, Color(sig.colorArgb), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Composable
private fun EditSignatureDetailsDialog(
    sig: SavedSignature,
    onSave: (name: String, details: String, colorArgb: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val isStamp = sig.kind == SignatureKind.STAMP
    var nameDraft by remember(sig.id) { mutableStateOf(sig.name) }
    var detailsDraft by remember(sig.id) { mutableStateOf(sig.details) }
    var colorDraft by remember(sig.id) { mutableLongStateOf(sig.colorArgb) }
    var showRgbPicker by remember(sig.id) { mutableStateOf(false) }
    val vectorColors = listOf(0xFF0F2C59L, 0xFF111827L, 0xFF146B57L, 0xFFB42318L)

    if (showRgbPicker) {
        RgbColorPickerDialog(
            title = "Signature RGB Color",
            initialColorArgb = colorDraft,
            onConfirm = { picked -> colorDraft = picked; showRgbPicker = false },
            onDismiss = { showRgbPicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Text(
                text = if (isStamp) "Edit stamp / logo details" else "Edit signature details",
                fontWeight = FontWeight.Bold,
                color = PaperSnapColors.InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    label = { Text(if (isStamp) "Stamp / logo name" else "Signature name") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                OutlinedTextField(
                    value = detailsDraft,
                    onValueChange = { detailsDraft = it },
                    minLines = 2,
                    maxLines = 3,
                    label = {
                        Text(if (isStamp) "Details (Company, GST, address…)" else "Details (Designation, phone, note…)")
                    },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                if (sig.imageFileName == null) {
                    Text("Ink color (presets or RGB)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        vectorColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .clickable { colorDraft = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (colorDraft == hex) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                }
                            }
                        }
                        RgbSwatchButton(
                            selectedColorArgb = colorDraft,
                            onClick = { showRgbPicker = true }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = {
                    val fallback = if (isStamp) "Company Stamp" else "Digital Sign"
                    onSave(nameDraft.trim().ifBlank { fallback }, detailsDraft.trim(), colorDraft)
                }
            ) {
                Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun UploadedSignatureCleanupOverlay(
    sourceBitmap: Bitmap,
    kind: SignatureKind = SignatureKind.SIGNATURE,
    saveButtonLabel: String = "Save & Place",
    onProcess: suspend (source: Bitmap, sensitivity: Int, inkColorArgb: Long?) -> Bitmap?,
    onSave: (cleanedBitmap: Bitmap, name: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isStamp = kind == SignatureKind.STAMP
    var sensitivity by remember { mutableIntStateOf(55) }
    var selectedInk by remember { mutableStateOf(SignatureInkColor.ORIGINAL) }
    var sigName by remember(kind) { mutableStateOf(if (isStamp) "Company Stamp" else "Digital Sign") }
    var sigDetails by remember(kind) { mutableStateOf("") }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var processing by remember { mutableStateOf(true) }

    LaunchedEffect(sourceBitmap, sensitivity, selectedInk) {
        processing = true
        val cleaned = onProcess(sourceBitmap, sensitivity, selectedInk.argb)
        previewBmp = cleaned
        processing = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(18.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isStamp) "Logo / Stamp Cleanup" else "Digital Signature Cleanup",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PaperSnapColors.InkPrimary
                        )
                        Text("Paper background removed automatically", fontSize = 11.5.sp, color = PaperSnapColors.InkMuted)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }

                // Checkerboard transparency preview box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF3F6F4)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = 14.dp.toPx()
                        var y = 0f
                        var rowIdx = 0
                        while (y < size.height) {
                            var x = 0f
                            var colIdx = 0
                            while (x < size.width) {
                                if ((rowIdx + colIdx) % 2 == 1) {
                                    drawRect(Color(0xFFE0E7E3), Offset(x, y), Size(cell, cell))
                                }
                                x += cell
                                colIdx++
                            }
                            y += cell
                            rowIdx++
                        }
                        val bmp = previewBmp
                        if (bmp != null && !bmp.isRecycled) {
                            val pad = 10.dp.toPx()
                            val availW = (size.width - pad * 2).coerceAtLeast(1f)
                            val availH = (size.height - pad * 2).coerceAtLeast(1f)
                            val srcAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            val drawW = if (availW / availH > srcAspect) availH * srcAspect else availW
                            val drawH = if (availW / availH > srcAspect) availH else availW / srcAspect
                            drawImage(
                                image = bmp.asImageBitmap(),
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(bmp.width, bmp.height),
                                dstOffset = IntOffset(((size.width - drawW) * 0.5f).roundToInt(), ((size.height - drawH) * 0.5f).roundToInt()),
                                dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
                            )
                        }
                    }
                    if (processing) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp, color = PaperSnapColors.BrandGreen)
                    } else if (previewBmp == null) {
                        Text(
                            "No ink detected — lower cleanup slider",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PaperSnapColors.DangerRed
                        )
                    }
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Background cleanup", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Text("$sensitivity%", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.BrandGreen)
                    }
                    Slider(
                        value = sensitivity.toFloat(),
                        onValueChange = { sensitivity = it.roundToInt().coerceIn(0, 100) },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = PaperSnapColors.BrandGreen,
                            activeTrackColor = PaperSnapColors.BrandGreen,
                            inactiveTrackColor = PaperSnapColors.LineHairline
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SignatureInkColor.entries.forEach { ink ->
                        val selected = selectedInk == ink
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable { selectedInk = ink },
                            color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (ink.argb != null) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(ink.argb)))
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = ink.label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = sigName,
                    onValueChange = { sigName = it },
                    singleLine = true,
                    label = { Text(if (isStamp) "Stamp / logo name" else "Signature name") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                OutlinedTextField(
                    value = sigDetails,
                    onValueChange = { sigDetails = it },
                    singleLine = true,
                    label = { Text(if (isStamp) "Details (optional · Company / GST)" else "Details (optional · Name / Role)") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    Button(
                        enabled = previewBmp != null && !processing,
                        onClick = {
                            val bmp = previewBmp ?: return@Button
                            val fallback = if (isStamp) "Company Stamp" else "Digital Sign"
                            onSave(bmp, sigName.trim().ifBlank { fallback }, sigDetails.trim())
                        },
                        modifier = Modifier.weight(1.3f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        Text(saveButtonLabel, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SignatureDrawDialog(
    defaultColor: Long,
    saveButtonLabel: String = "Save & Place",
    onUploadPhoto: () -> Unit = {},
    onSave: (SavedSignature) -> Unit,
    onDismiss: () -> Unit
) {
    val strokes = remember { mutableStateListOf<List<NormPoint>>() }
    var currentStroke by remember { mutableStateOf<List<NormPoint>>(emptyList()) }
    var nameDraft by remember { mutableStateOf("My Signature") }
    var detailsDraft by remember { mutableStateOf("") }
    var sigColor by remember(defaultColor) {
        mutableLongStateOf(if (defaultColor == 0xFFEAB308L) 0xFF0F2C59L else defaultColor)
    }
    val path = remember { Path() }
    var showRgbPicker by remember { mutableStateOf(false) }
    val drawColors = listOf(0xFF0F2C59L, 0xFF111827L, 0xFF146B57L, 0xFFB42318L)

    if (showRgbPicker) {
        RgbColorPickerDialog(
            title = "Signature Ink Color (RGB)",
            initialColorArgb = sigColor,
            onConfirm = { picked ->
                sigColor = picked
                showRgbPicker = false
            },
            onDismiss = { showRgbPicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Draw or upload signature", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sign cleanly below or upload a photo — background is removed automatically.", fontSize = 11.5.sp, color = PaperSnapColors.InkMuted)
                OutlinedButton(
                    onClick = onUploadPhoto,
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, PaperSnapColors.BrandGreen),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Upload signature photo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    currentStroke = listOf(NormPoint((start.x / size.width).coerceIn(0f, 1f), (start.y / size.height).coerceIn(0f, 1f)))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + NormPoint(
                                        (change.position.x / size.width).coerceIn(0f, 1f),
                                        (change.position.y / size.height).coerceIn(0f, 1f)
                                    )
                                },
                                onDragEnd = {
                                    if (currentStroke.size >= 2) strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    drawRect(Color(0xFFDCE5E0), style = Stroke(width = 2.dp.toPx()))
                    drawLine(Color(0xFFE5ECE8), Offset(24f, size.height * 0.72f), Offset(size.width - 24f, size.height * 0.72f), 2f)
                    val all = if (currentStroke.size >= 2) strokes + listOf(currentStroke) else strokes
                    all.forEach { raw ->
                        val st = com.papersnap.studio.core.SignatureSmoothing.smoothStroke(raw)
                        if (st.size < 2) return@forEach
                        path.reset()
                        path.moveTo(st[0].x * size.width, st[0].y * size.height)
                        for (i in 1 until st.size) {
                            path.lineTo(st[i].x * size.width, st[i].y * size.height)
                        }
                        drawPath(path, Color(sigColor), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    drawColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { sigColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (sigColor == hex) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color.White))
                            }
                        }
                    }
                    RgbSwatchButton(
                        selectedColorArgb = sigColor,
                        onClick = { showRgbPicker = true }
                    )
                }
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    label = { Text("Signature name") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9.dp)
                )
                OutlinedTextField(
                    value = detailsDraft,
                    onValueChange = { detailsDraft = it },
                    singleLine = true,
                    label = { Text("Details (optional · Role / Phone)") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9.dp)
                )
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes.clear(); currentStroke = emptyList() }) {
                    Text("Clear", color = PaperSnapColors.DangerRed)
                }
                TextButton(onClick = onDismiss) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
            }
        },
        confirmButton = {
            Button(
                enabled = strokes.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = {
                    onSave(
                        SavedSignature(
                            id = UUID.randomUUID().toString(),
                            name = nameDraft.trim().ifBlank { "My Signature" },
                            colorArgb = sigColor,
                            strokes = com.papersnap.studio.core.SignatureSmoothing.smoothAll(strokes.toList()),
                            details = detailsDraft.trim()
                        )
                    )
                }
            ) { Text(saveButtonLabel, color = Color.White, fontWeight = FontWeight.Bold) }
        }
    )
}
