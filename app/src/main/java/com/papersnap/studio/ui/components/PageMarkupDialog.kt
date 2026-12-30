package com.papersnap.studio.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.papersnap.studio.core.AnnotationType
import com.papersnap.studio.core.AppSettings
import com.papersnap.studio.core.NormPoint
import com.papersnap.studio.core.PageAnnotation
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.core.SignatureInkColor
import com.papersnap.studio.core.SignatureKind
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full-screen non-destructive Markup Studio for Pen, Highlighter, Whiteout Eraser,
 * Black/Blurred Redaction (hide Aadhaar/PAN/bank numbers), Reusable E-Signatures
 * (drawn or uploaded with background removal), and Text/Logo/Rubber Stamps.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PageMarkupDialog(
    pageBitmap: Bitmap,
    initialAnnotations: List<PageAnnotation>,
    savedSignatures: List<SavedSignature>,
    signatureBitmaps: Map<String, Bitmap> = emptyMap(),
    defaultSignatureId: String? = null,
    defaultStampId: String? = null,
    pendingUploadedSignatureBitmap: Bitmap? = null,
    pendingUploadSignatureKind: SignatureKind = SignatureKind.SIGNATURE,
    appSettings: AppSettings? = null,
    onPickSignatureImage: (SignatureKind) -> Unit = {},
    onProcessSignatureImage: suspend (source: Bitmap, sensitivity: Int, inkColorArgb: Long?) -> Bitmap? = { _, _, _ -> null },
    onSaveUploadedSignature: (cleanedBitmap: Bitmap, name: String, details: String, kind: SignatureKind, onSavedId: (String) -> Unit) -> Unit = { _, _, _, _, _ -> },
    onClearPendingSignatureBitmap: () -> Unit = {},
    onDeleteSignature: (SavedSignature) -> Unit = {},
    onRemoveItemBackground: (SavedSignature) -> Unit = {},
    onSaveFormTemplate: (name: String, annotations: List<PageAnnotation>) -> Unit = { _, _ -> },
    onDeleteFormTemplate: (id: String) -> Unit = {},
    onSaveSignature: (SavedSignature) -> Unit,
    onApply: (List<PageAnnotation>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    var activeHint by remember { mutableStateOf<OptionHint?>(null) }
    var activeTool by remember { mutableStateOf(AnnotationType.PEN) }
    var moveMode by remember { mutableStateOf(false) }
    var selectedAnnId by remember { mutableStateOf<String?>(null) }
    var activeColor by remember { mutableLongStateOf(0xFF0F2C59L) }
    var eraserColor by remember { mutableLongStateOf(0xFFFFFFFFL) }
    var stampTransparentBg by remember { mutableStateOf(false) }
    var showRgbPicker by remember { mutableStateOf(false) }
    var showEraserRgbPicker by remember { mutableStateOf(false) }
    var showStampBuilder by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateNameDraft by remember { mutableStateOf("") }

    val annotations = remember { mutableStateListOf<PageAnnotation>().apply { addAll(initialAnnotations) } }
    val undoSnapshots = remember { mutableStateListOf<List<PageAnnotation>>() }
    val redoSnapshots = remember { mutableStateListOf<List<PageAnnotation>>() }

    fun pushUndoSnapshot() {
        undoSnapshots.add(annotations.toList())
        if (undoSnapshots.size > 40) undoSnapshots.removeAt(0)
        redoSnapshots.clear()
    }

    val signatureItems = remember(savedSignatures) { savedSignatures.filter { it.kind == SignatureKind.SIGNATURE } }
    val stampImageItems = remember(savedSignatures) { savedSignatures.filter { it.kind == SignatureKind.STAMP } }

    var draftPoints by remember { mutableStateOf<List<NormPoint>>(emptyList()) }
    var draftRect by remember { mutableStateOf<Pair<NormPoint, NormPoint>?>(null) }
    var dragLastNorm by remember { mutableStateOf<NormPoint?>(null) }

    var showSignaturePad by remember { mutableStateOf(false) }
    var activeSignatureId by remember {
        mutableStateOf(
            defaultSignatureId?.takeIf { id -> signatureItems.any { it.id == id } }
                ?: signatureItems.firstOrNull()?.id
        )
    }
    var activeStampImageId by remember {
        mutableStateOf(
            defaultStampId?.takeIf { id -> stampImageItems.any { it.id == id } }
        )
    }
    LaunchedEffect(signatureItems, defaultSignatureId) {
        if (activeSignatureId == null || signatureItems.none { it.id == activeSignatureId }) {
            activeSignatureId = defaultSignatureId?.takeIf { id -> signatureItems.any { it.id == id } }
                ?: signatureItems.firstOrNull()?.id
        }
    }
    LaunchedEffect(stampImageItems) {
        if (activeStampImageId != null && stampImageItems.none { it.id == activeStampImageId }) {
            activeStampImageId = null
        }
    }
    var showStampDialog by remember { mutableStateOf(false) }
    var stampTextDraft by remember { mutableStateOf("FOR KYC ONLY") }

    val latestTool by rememberUpdatedState(activeTool)
    val latestMoveMode by rememberUpdatedState(moveMode)
    val latestSelectedAnnId by rememberUpdatedState(selectedAnnId)
    val latestColor by rememberUpdatedState(activeColor)
    val latestEraserColor by rememberUpdatedState(eraserColor)
    val latestStampTransparent by rememberUpdatedState(stampTransparentBg)
    val latestSigId by rememberUpdatedState(activeSignatureId)
    val latestStampImgId by rememberUpdatedState(activeStampImageId)
    val latestStampText by rememberUpdatedState(stampTextDraft)
    val latestSigBitmaps by rememberUpdatedState(signatureBitmaps)

    val imgBmp = remember(pageBitmap) { pageBitmap.asImageBitmap() }
    val reusablePath = remember { Path() }

    val inkColors = listOf(0xFF0F2C59L, 0xFF102B27L, 0xFF146B57L, 0xFFB42318L, 0xFFEAB308L, 0xFFEC4899L)

    if (showRgbPicker) {
        RgbColorPickerDialog(
            title = "Ink / Stamp Color (RGB)",
            initialColorArgb = activeColor,
            onConfirm = { picked ->
                activeColor = picked
                showRgbPicker = false
            },
            onDismiss = { showRgbPicker = false }
        )
    }
    if (showEraserRgbPicker) {
        RgbColorPickerDialog(
            title = "Eraser Paper Color (RGB)",
            initialColorArgb = eraserColor,
            onConfirm = { picked ->
                eraserColor = picked
                showEraserRgbPicker = false
            },
            onDismiss = { showEraserRgbPicker = false }
        )
    }

    DisposableEffect(view, context) {
        val window = context.findMarkupActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevLightNav != null) {
                controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    BackHandler {
        when {
            pendingUploadedSignatureBitmap != null -> onClearPendingSignatureBitmap()
            showRgbPicker -> showRgbPicker = false
            showEraserRgbPicker -> showEraserRgbPicker = false
            showSignaturePad -> showSignaturePad = false
            showStampDialog -> showStampDialog = false
            else -> onDismiss()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1D1A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Column {
                        Text("Markup, Sign & Redact", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = if (moveMode) {
                                if (selectedAnnId != null) "Drag to move · Resize, toggle BG, or Delete" else "Tap any item to select & drag it"
                            } else when (activeTool) {
                                AnnotationType.PEN -> "Draw notes freely on page"
                                AnnotationType.HIGHLIGHT -> "Drag across text to highlight"
                                AnnotationType.ERASER -> "Paint paper color to hide spots or fingers"
                                AnnotationType.REDACT_BLACK -> "Drag box to black-out sensitive info"
                                AnnotationType.REDACT_BLUR -> "Drag box to pixelate/blur ID numbers"
                                AnnotationType.SIGNATURE -> if (activeSignatureId == null) "Tap 'Draw' or 'Upload' first" else "Drag box to place signature"
                                AnnotationType.TEXT_STAMP -> "Drag box to place stamp/note"
                            },
                            color = Color(0xFF8BEBC6),
                            fontSize = 11.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = undoSnapshots.isNotEmpty(),
                        onClick = {
                            if (undoSnapshots.isNotEmpty()) {
                                redoSnapshots.add(annotations.toList())
                                val prev = undoSnapshots.removeAt(undoSnapshots.lastIndex)
                                annotations.clear()
                                annotations.addAll(prev)
                                if (selectedAnnId != null && annotations.none { it.id == selectedAnnId }) {
                                    selectedAnnId = null
                                }
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = if (undoSnapshots.isNotEmpty()) Color.White else Color.Gray)
                    }
                    IconButton(
                        enabled = redoSnapshots.isNotEmpty(),
                        onClick = {
                            if (redoSnapshots.isNotEmpty()) {
                                undoSnapshots.add(annotations.toList())
                                val next = redoSnapshots.removeAt(redoSnapshots.lastIndex)
                                annotations.clear()
                                annotations.addAll(next)
                                if (selectedAnnId != null && annotations.none { it.id == selectedAnnId }) {
                                    selectedAnnId = null
                                }
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (redoSnapshots.isNotEmpty()) Color.White else Color.Gray)
                    }
                    Button(
                        onClick = { onApply(annotations.toList()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F9A7B)),
                        shape = RoundedCornerShape(9.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Apply", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 12.5.sp)
                    }
                }
            }

            // Drawing Canvas over fitted page image
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                val aspect = imgBmp.width.toFloat() / imgBmp.height.coerceAtLeast(1).toFloat()
                val boxW = maxWidth
                val boxH = maxHeight
                val fitW = if (boxW / boxH > aspect) boxH * aspect else boxW
                val fitH = if (boxW / boxH > aspect) boxH else boxW / aspect

                Canvas(
                    modifier = Modifier
                        .size(fitW, fitH)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .pointerInput(pageBitmap) {
                            detectTapGestures(
                                onTap = { tap ->
                                    if (!latestMoveMode) return@detectTapGestures
                                    val np = NormPoint(
                                        (tap.x / size.width).coerceIn(0f, 1f),
                                        (tap.y / size.height).coerceIn(0f, 1f)
                                    )
                                    selectedAnnId = findAnnotationAt(annotations, np)?.id
                                }
                            )
                        }
                        .pointerInput(pageBitmap) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val np = NormPoint(
                                        (start.x / size.width).coerceIn(0f, 1f),
                                        (start.y / size.height).coerceIn(0f, 1f)
                                    )
                                    if (latestMoveMode) {
                                        val hit = findAnnotationAt(annotations, np)
                                        if (hit != null) {
                                            selectedAnnId = hit.id
                                            pushUndoSnapshot()
                                            dragLastNorm = np
                                        } else {
                                            selectedAnnId = null
                                            dragLastNorm = null
                                        }
                                        return@detectDragGestures
                                    }
                                    when (latestTool) {
                                        AnnotationType.PEN, AnnotationType.HIGHLIGHT, AnnotationType.ERASER -> {
                                            draftPoints = listOf(np)
                                            draftRect = null
                                        }
                                        else -> {
                                            draftRect = np to np
                                            draftPoints = emptyList()
                                        }
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val np = NormPoint(
                                        (change.position.x / size.width).coerceIn(0f, 1f),
                                        (change.position.y / size.height).coerceIn(0f, 1f)
                                    )
                                    if (latestMoveMode) {
                                        val prev = dragLastNorm ?: np
                                        val selId = latestSelectedAnnId
                                        if (selId != null) {
                                            val idx = annotations.indexOfFirst { it.id == selId }
                                            if (idx >= 0) {
                                                annotations[idx] = translateAnnotation(annotations[idx], np.x - prev.x, np.y - prev.y)
                                            }
                                        }
                                        dragLastNorm = np
                                        return@detectDragGestures
                                    }
                                    when (latestTool) {
                                        AnnotationType.PEN, AnnotationType.HIGHLIGHT, AnnotationType.ERASER -> {
                                            draftPoints = draftPoints + np
                                        }
                                        else -> {
                                            val start = draftRect?.first ?: np
                                            draftRect = start to np
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (latestMoveMode) {
                                        dragLastNorm = null
                                        return@detectDragGestures
                                    }
                                    when (latestTool) {
                                        AnnotationType.PEN, AnnotationType.HIGHLIGHT, AnnotationType.ERASER -> {
                                            if (draftPoints.size >= 2) {
                                                pushUndoSnapshot()
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = latestTool,
                                                        colorArgb = if (latestTool == AnnotationType.ERASER) latestEraserColor else latestColor,
                                                        strokeWidthNorm = when (latestTool) {
                                                            AnnotationType.HIGHLIGHT -> 0.036f
                                                            AnnotationType.ERASER -> 0.032f
                                                            else -> 0.007f
                                                        },
                                                        alpha = if (latestTool == AnnotationType.HIGHLIGHT) 0.34f else 1f,
                                                        points = draftPoints
                                                    )
                                                )
                                            }
                                            draftPoints = emptyList()
                                        }
                                        AnnotationType.SIGNATURE -> {
                                            val pair = draftRect
                                            val sigId = latestSigId
                                            if (pair != null && sigId != null) {
                                                val (a, b) = pair
                                                val l = min(a.x, b.x); val t = min(a.y, b.y)
                                                val r = max(a.x, b.x); val bt = max(a.y, b.y)
                                                val sigBmp = latestSigBitmaps[sigId]
                                                val defaultH = if (sigBmp != null && sigBmp.width > 0) {
                                                    (0.28f * aspect * (sigBmp.height.toFloat() / sigBmp.width.toFloat())).coerceIn(0.06f, 0.20f)
                                                } else {
                                                    0.11f
                                                }
                                                val finalR = if (r - l < 0.06f) (l + 0.28f).coerceAtMost(1f) else r
                                                val finalB = if (bt - t < 0.03f) (t + defaultH).coerceAtMost(1f) else bt
                                                pushUndoSnapshot()
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = AnnotationType.SIGNATURE,
                                                        left = l, top = t, right = finalR, bottom = finalB,
                                                        signatureId = sigId
                                                    )
                                                )
                                            }
                                            draftRect = null
                                        }
                                        AnnotationType.TEXT_STAMP -> {
                                            val pair = draftRect
                                            val stampImgId = latestStampImgId
                                            if (pair != null && stampImgId != null) {
                                                val (a, b) = pair
                                                val l = min(a.x, b.x); val t = min(a.y, b.y)
                                                val r = max(a.x, b.x); val bt = max(a.y, b.y)
                                                val stampBmp = latestSigBitmaps[stampImgId]
                                                val defaultH = if (stampBmp != null && stampBmp.width > 0) {
                                                    (0.24f * aspect * (stampBmp.height.toFloat() / stampBmp.width.toFloat())).coerceIn(0.08f, 0.28f)
                                                } else {
                                                    0.16f
                                                }
                                                val finalR = if (r - l < 0.06f) (l + 0.24f).coerceAtMost(1f) else r
                                                val finalB = if (bt - t < 0.04f) (t + defaultH).coerceAtMost(1f) else bt
                                                pushUndoSnapshot()
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = AnnotationType.SIGNATURE,
                                                        left = l, top = t, right = finalR, bottom = finalB,
                                                        signatureId = stampImgId
                                                    )
                                                )
                                            } else if (pair != null && latestStampText.isNotBlank()) {
                                                val (a, b) = pair
                                                val l = min(a.x, b.x); val t = min(a.y, b.y)
                                                val r = max(a.x, b.x); val bt = max(a.y, b.y)
                                                val finalR = if (r - l < 0.08f) (l + 0.36f).coerceAtMost(1f) else r
                                                val finalB = if (bt - t < 0.03f) (t + 0.08f).coerceAtMost(1f) else bt
                                                pushUndoSnapshot()
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = AnnotationType.TEXT_STAMP,
                                                        colorArgb = latestColor,
                                                        left = l, top = t, right = finalR, bottom = finalB,
                                                        text = latestStampText.trim(),
                                                        transparentBg = latestStampTransparent
                                                    )
                                                )
                                            }
                                            draftRect = null
                                        }
                                        AnnotationType.REDACT_BLACK, AnnotationType.REDACT_BLUR -> {
                                            val pair = draftRect
                                            if (pair != null && (abs(pair.second.x - pair.first.x) > 0.02f || abs(pair.second.y - pair.first.y) > 0.02f)) {
                                                pushUndoSnapshot()
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = latestTool,
                                                        left = min(pair.first.x, pair.second.x),
                                                        top = min(pair.first.y, pair.second.y),
                                                        right = max(pair.first.x, pair.second.x),
                                                        bottom = max(pair.first.y, pair.second.y)
                                                    )
                                                )
                                            }
                                            draftRect = null
                                        }
                                    }
                                },
                                onDragCancel = {
                                    dragLastNorm = null
                                    draftPoints = emptyList()
                                    draftRect = null
                                }
                            )
                        }
                ) {
                    drawImage(
                        image = imgBmp,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(imgBmp.width, imgBmp.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    )
                    val w = size.width
                    val h = size.height
                    val minDim = min(w, h)
                    val sigMap = savedSignatures.associateBy { it.id }

                    fun drawAnn(ann: PageAnnotation) {
                        when (ann.type) {
                            AnnotationType.PEN, AnnotationType.HIGHLIGHT, AnnotationType.ERASER -> {
                                if (ann.points.size < 2) return
                                reusablePath.reset()
                                reusablePath.moveTo(ann.points[0].x * w, ann.points[0].y * h)
                                for (i in 1 until ann.points.size) {
                                    reusablePath.lineTo(ann.points[i].x * w, ann.points[i].y * h)
                                }
                                val col = if (ann.type == AnnotationType.ERASER) {
                                    val c = ann.colorArgb.toInt()
                                    if ((c ushr 24) == 0 || c == 0xFF102B27.toInt()) Color.White else Color(ann.colorArgb)
                                } else {
                                    Color(ann.colorArgb).copy(alpha = ann.alpha)
                                }
                                drawPath(
                                    path = reusablePath,
                                    color = col,
                                    style = Stroke(width = (ann.strokeWidthNorm * minDim).coerceAtLeast(2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            AnnotationType.REDACT_BLACK -> {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(ann.left * w, ann.top * h),
                                    size = Size((ann.right - ann.left) * w, (ann.bottom - ann.top) * h)
                                )
                            }
                            AnnotationType.REDACT_BLUR -> {
                                val l = ann.left * w; val t = ann.top * h
                                val rw = (ann.right - ann.left) * w; val rh = (ann.bottom - ann.top) * h
                                drawRect(color = Color(0xBB9EABA5), topLeft = Offset(l, t), size = Size(rw, rh))
                                drawRect(color = Color(0xFF146B57), topLeft = Offset(l, t), size = Size(rw, rh), style = Stroke(width = 2f))
                            }
                            AnnotationType.SIGNATURE -> {
                                val sig = ann.signatureId?.let { sigMap[it] } ?: return
                                val l = ann.left * w; val t = ann.top * h
                                val bw = (ann.right - ann.left) * w; val bh = (ann.bottom - ann.top) * h
                                val uploadedBmp = sig.imageFileName?.let { signatureBitmaps[sig.id] }
                                if (uploadedBmp != null && !uploadedBmp.isRecycled) {
                                    val srcAspect = uploadedBmp.width.toFloat() / uploadedBmp.height.coerceAtLeast(1).toFloat()
                                    val boxAspect = bw / bh.coerceAtLeast(1f)
                                    val drawW = if (boxAspect > srcAspect) bh * srcAspect else bw
                                    val drawH = if (boxAspect > srcAspect) bh else bw / srcAspect
                                    val dx = l + (bw - drawW) * 0.5f
                                    val dy = t + (bh - drawH) * 0.5f
                                    drawImage(
                                        image = uploadedBmp.asImageBitmap(),
                                        srcOffset = IntOffset.Zero,
                                        srcSize = IntSize(uploadedBmp.width, uploadedBmp.height),
                                        dstOffset = IntOffset(dx.roundToInt(), dy.roundToInt()),
                                        dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
                                    )
                                } else {
                                    val sw = (min(bw, bh) * 0.048f).coerceIn(2f, 8f)
                                    sig.strokes.forEach { stroke ->
                                        if (stroke.size < 2) return@forEach
                                        reusablePath.reset()
                                        reusablePath.moveTo(l + stroke[0].x * bw, t + stroke[0].y * bh)
                                        for (i in 1 until stroke.size) {
                                            reusablePath.lineTo(l + stroke[i].x * bw, t + stroke[i].y * bh)
                                        }
                                        drawPath(reusablePath, Color(sig.colorArgb), style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                            }
                            AnnotationType.TEXT_STAMP -> {
                                val l = ann.left * w; val t = ann.top * h
                                val bw = (ann.right - ann.left) * w; val bh = (ann.bottom - ann.top) * h
                                if (!ann.transparentBg) {
                                    drawRect(Color.White.copy(alpha = 0.82f), Offset(l, t), Size(bw, bh))
                                    drawRect(Color(ann.colorArgb), Offset(l, t), Size(bw, bh), style = Stroke(width = 3f))
                                }
                                val label = ann.text.trim()
                                if (label.isNotEmpty() && bw > 6f && bh > 6f) {
                                    val lines = label.lines().map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(label) }
                                    drawIntoCanvas { c ->
                                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                            color = ann.colorArgb.toInt()
                                            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                                            textAlign = android.graphics.Paint.Align.CENTER
                                        }
                                        val maxLineH = (bh * 0.78f / lines.size).coerceAtLeast(8f)
                                        var ts = min(maxLineH * 0.78f, minDim * 0.068f).coerceAtLeast(9f)
                                        paint.textSize = ts
                                        val widest = lines.maxOfOrNull { paint.measureText(it) } ?: 1f
                                        if (widest > bw * 0.88f && widest > 1f) {
                                            ts *= (bw * 0.88f / widest)
                                            paint.textSize = ts
                                        }
                                        val fm = paint.fontMetrics
                                        val step = fm.descent - fm.ascent
                                        val totalH = step * lines.size
                                        val cx = l + bw * 0.5f
                                        var y = (t + bh * 0.5f) - totalH * 0.5f - fm.ascent
                                        for (line in lines) {
                                            c.nativeCanvas.drawText(line, cx, y, paint)
                                            y += step
                                        }
                                    }
                                }
                            }
                        }
                        if (moveMode && ann.id == selectedAnnId) {
                            val bounds = annotationBounds(ann)
                            val bl = bounds[0] * w; val bt = bounds[1] * h
                            val br = bounds[2] * w; val bb = bounds[3] * h
                            drawRect(
                                color = Color(0xFF27D99A),
                                topLeft = Offset(bl - 3f, bt - 3f),
                                size = Size((br - bl) + 6f, (bb - bt) + 6f),
                                style = Stroke(width = 3.5f)
                            )
                            val rDot = 6f
                            drawCircle(Color(0xFF27D99A), rDot, Offset(bl - 3f, bt - 3f))
                            drawCircle(Color(0xFF27D99A), rDot, Offset(br + 3f, bt - 3f))
                            drawCircle(Color(0xFF27D99A), rDot, Offset(bl - 3f, bb + 3f))
                            drawCircle(Color(0xFF27D99A), rDot, Offset(br + 3f, bb + 3f))
                        }
                    }

                    annotations.forEach { drawAnn(it) }

                    if (draftPoints.size >= 2) {
                        reusablePath.reset()
                        reusablePath.moveTo(draftPoints[0].x * w, draftPoints[0].y * h)
                        for (i in 1 until draftPoints.size) {
                            reusablePath.lineTo(draftPoints[i].x * w, draftPoints[i].y * h)
                        }
                        val swNorm = when (activeTool) {
                            AnnotationType.HIGHLIGHT -> 0.036f
                            AnnotationType.ERASER -> 0.032f
                            else -> 0.007f
                        }
                        val col = when (activeTool) {
                            AnnotationType.ERASER -> Color(eraserColor)
                            AnnotationType.HIGHLIGHT -> Color(activeColor).copy(alpha = 0.34f)
                            else -> Color(activeColor)
                        }
                        drawPath(reusablePath, col, style = Stroke(width = swNorm * minDim, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }

                    draftRect?.let { (a, b) ->
                        val l = min(a.x, b.x) * w; val t = min(a.y, b.y) * h
                        val rw = abs(b.x - a.x) * w; val rh = abs(b.y - a.y) * h
                        drawRect(Color(0x3327D99A), Offset(l, t), Size(rw, rh))
                        drawRect(Color(0xFF27D99A), Offset(l, t), Size(rw, rh), style = Stroke(width = 3f))
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = Color(0x2EFFFFFF))

            // Bottom tool dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF102B27))
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToolChip("Move", Icons.Rounded.OpenWith, moveMode,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Move & Edit", "Tap any placed item to select it, drag to reposition, resize (-/+), toggle transparent background, remove photo BG, or delete.") }
                    ) {
                        moveMode = !moveMode
                        if (!moveMode) selectedAnnId = null
                    }
                    ToolChip("Pen", Icons.Rounded.Edit, !moveMode && activeTool == AnnotationType.PEN,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Pen", "Freehand drawing over the page using the selected ink color.") }
                    ) { moveMode = false; activeTool = AnnotationType.PEN }
                    ToolChip("Highlight", Icons.Rounded.BorderColor, !moveMode && activeTool == AnnotationType.HIGHLIGHT,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Highlighter", "Translucent marker stroke to emphasize lines without hiding text.") }
                    ) {
                        moveMode = false
                        activeTool = AnnotationType.HIGHLIGHT
                        if (activeColor == 0xFF0F2C59L || activeColor == 0xFF102B27L) activeColor = 0xFFEAB308L
                    }
                    ToolChip("Eraser", Icons.Rounded.AutoFixOff, !moveMode && activeTool == AnnotationType.ERASER,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Magic Eraser", "Paint paper-matched White, Cream, Gray, or any custom RGB ink to cover marks or border spots.") }
                    ) { moveMode = false; activeTool = AnnotationType.ERASER }
                    ToolChip("Blackout", Icons.Rounded.VisibilityOff, !moveMode && activeTool == AnnotationType.REDACT_BLACK,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Blackout Redaction", "Drag a solid black box to permanently hide Aadhaar, PAN, or account numbers.") }
                    ) { moveMode = false; activeTool = AnnotationType.REDACT_BLACK }
                    ToolChip("Blur", Icons.Rounded.BlurOn, !moveMode && activeTool == AnnotationType.REDACT_BLUR,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Blur Redaction", "Drag a box to pixelate/blur private details cleanly on export.") }
                    ) { moveMode = false; activeTool = AnnotationType.REDACT_BLUR }
                    ToolChip("Sign", Icons.Rounded.Draw, !moveMode && activeTool == AnnotationType.SIGNATURE,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Digital Signature", "Drag a box on the page to place your drawn or background-removed uploaded signature.") }
                    ) {
                        moveMode = false
                        activeTool = AnnotationType.SIGNATURE
                        if (signatureItems.isEmpty()) showSignaturePad = true
                    }
                    ToolChip("Text/Stamp", Icons.Rounded.TextFields, !moveMode && activeTool == AnnotationType.TEXT_STAMP,
                        onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); activeHint = OptionHint("Text Box / Stamp", "Drag a box to place custom multi-line text, date, cross (✗), tick (✓), or company logo stamp.") }
                    ) {
                        moveMode = false
                        activeTool = AnnotationType.TEXT_STAMP
                        if (stampImageItems.isEmpty() && activeStampImageId == null) {
                            showStampDialog = true
                        }
                    }
                }

                // Selected item action bar when in Move mode
                val selectedAnn = selectedAnnId?.let { id -> annotations.firstOrNull { it.id == id } }
                if (moveMode && selectedAnn != null) {
                    val isRectAnn = selectedAnn.type == AnnotationType.SIGNATURE ||
                        selectedAnn.type == AnnotationType.TEXT_STAMP ||
                        selectedAnn.type == AnnotationType.REDACT_BLACK ||
                        selectedAnn.type == AnnotationType.REDACT_BLUR
                    val linkedSig = selectedAnn.signatureId?.let { sid -> savedSignatures.firstOrNull { it.id == sid } }
                    val itemLabel = when (selectedAnn.type) {
                        AnnotationType.PEN -> "Pen"
                        AnnotationType.HIGHLIGHT -> "Highlight"
                        AnnotationType.ERASER -> "Eraser"
                        AnnotationType.REDACT_BLACK -> "Blackout"
                        AnnotationType.REDACT_BLUR -> "Blur"
                        AnnotationType.SIGNATURE -> if (linkedSig?.kind == SignatureKind.STAMP) "Stamp" else "Sign"
                        AnnotationType.TEXT_STAMP -> "Text"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF173D36))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(itemLabel, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF8BEBC6))
                        if (isRectAnn) {
                            SmallDockAction("Size −") {
                                val idx = annotations.indexOfFirst { it.id == selectedAnn.id }
                                if (idx >= 0) {
                                    pushUndoSnapshot()
                                    annotations[idx] = scaleAnnotation(annotations[idx], 0.86f)
                                }
                            }
                            SmallDockAction("Size +") {
                                val idx = annotations.indexOfFirst { it.id == selectedAnn.id }
                                if (idx >= 0) {
                                    pushUndoSnapshot()
                                    annotations[idx] = scaleAnnotation(annotations[idx], 1.16f)
                                }
                            }
                        }
                        if (selectedAnn.type == AnnotationType.TEXT_STAMP) {
                            SmallDockAction(
                                label = if (selectedAnn.transparentBg) "Box BG" else "No BG",
                                highlight = selectedAnn.transparentBg
                            ) {
                                val idx = annotations.indexOfFirst { it.id == selectedAnn.id }
                                if (idx >= 0) {
                                    pushUndoSnapshot()
                                    annotations[idx] = annotations[idx].copy(transparentBg = !annotations[idx].transparentBg)
                                }
                            }
                        }
                        if (linkedSig != null && linkedSig.imageFileName != null) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { onRemoveItemBackground(linkedSig) },
                                color = Color(0xFF1F9A7B),
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(1.dp, Color(0xFF27D99A))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text("Remove BG", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable {
                                    val idx = annotations.indexOfFirst { it.id == selectedAnn.id }
                                    if (idx >= 0) {
                                        pushUndoSnapshot()
                                        annotations.removeAt(idx)
                                    }
                                    selectedAnnId = null
                                },
                            color = Color(0xFF7F1D1D),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, Color(0xFFF87171))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text("Delete", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }

                if (!moveMode && activeTool == AnnotationType.SIGNATURE && signatureItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        signatureItems.forEach { sig ->
                            val isActive = sig.id == activeSignatureId
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { activeSignatureId = sig.id },
                                color = if (isActive) Color(0xFF1F9A7B) else Color(0xFF173D36),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isActive) Color(0xFF27D99A) else Color(0xFF285950))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 9.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (sig.imageFileName != null) "Img: ${sig.name}" else sig.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Delete signature",
                                        tint = Color(0xFFD6F2E8),
                                        modifier = Modifier
                                            .padding(start = 4.dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeleteSignature(sig) }
                                            .padding(1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!moveMode && activeTool == AnnotationType.TEXT_STAMP) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeStampImageId = null },
                            color = if (activeStampImageId == null) Color(0xFF1F9A7B) else Color(0xFF173D36),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (activeStampImageId == null) Color(0xFF27D99A) else Color(0xFF285950))
                        ) {
                            Text(
                                text = "Text: ${stampTextDraft.lines().firstOrNull().orEmpty().take(18)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        stampImageItems.forEach { stamp ->
                            val isActive = stamp.id == activeStampImageId
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { activeStampImageId = stamp.id },
                                color = if (isActive) Color(0xFF1F9A7B) else Color(0xFF173D36),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (isActive) Color(0xFF27D99A) else Color(0xFF285950))
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 9.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Logo: ${stamp.name}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Delete stamp",
                                        tint = Color(0xFFD6F2E8),
                                        modifier = Modifier
                                            .padding(start = 4.dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeleteSignature(stamp) }
                                            .padding(1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!moveMode && activeTool == AnnotationType.ERASER) {
                    val paperSwatches = listOf(
                        0xFFFFFFFFL to "White",
                        0xFFFFF8E1L to "Cream",
                        0xFFECEFF1L to "Gray"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Paper color:", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.SemiBold)
                        paperSwatches.forEach { (hex, label) ->
                            val selected = eraserColor == hex
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { eraserColor = hex },
                                color = if (selected) Color(0xFF1F9A7B) else Color(0xFF173D36),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) Color(0xFF27D99A) else Color(0xFF285950))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                    )
                                    Text(label, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        RgbSwatchButton(
                            selectedColorArgb = eraserColor,
                            onClick = { showEraserRgbPicker = true }
                        )
                    }
                }

                // Always-visible Quick Form Filler row (tick, cross, date, custom Text Box, No-BG toggle, and profile fields)
                val todayStamp = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
                val quickStamps = remember(appSettings, todayStamp) {
                    buildList {
                        add("✓" to "✓")
                        add("✗" to "✗")
                        add("Date" to todayStamp)
                        appSettings?.formFullName?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Name" to it) }
                        appSettings?.formPhone?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Phone" to it) }
                        appSettings?.formEmail?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Email" to it) }
                        appSettings?.formAddress?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Address" to it) }
                        appSettings?.formGstin?.trim()?.takeIf { it.isNotEmpty() }?.let { add("GSTIN" to it) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick:", fontSize = 10.5.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.SemiBold)
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .combinedClickable(
                                onClick = {
                                    moveMode = false
                                    activeStampImageId = null
                                    activeTool = AnnotationType.TEXT_STAMP
                                    showStampDialog = true
                                },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    activeHint = OptionHint("Custom Text Box", "Type any single or multi-line text and drop it directly onto the page or drag to resize.")
                                }
                            ),
                        color = Color(0xFF1F9A7B),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, Color(0xFF27D99A))
                    ) {
                        Text(
                            "+ Text Box",
                            fontSize = 10.5.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .combinedClickable(
                                onClick = { stampTransparentBg = !stampTransparentBg },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    activeHint = OptionHint("Transparent Background", "When enabled (No BG), new text boxes, ticks, crosses, and dates are placed without a white box or border.")
                                }
                            ),
                        color = if (stampTransparentBg) Color(0xFF0E7490) else Color(0xFF173D36),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, if (stampTransparentBg) Color(0xFF67E8F9) else Color(0xFF285950))
                    ) {
                        Text(
                            if (stampTransparentBg) "No BG: ON" else "Box BG",
                            fontSize = 10.5.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    quickStamps.forEach { (chipLabel, value) ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .combinedClickable(
                                    onClick = {
                                        val isSymbol = value.length == 1
                                        val bw = if (isSymbol) 0.08f else 0.34f
                                        val bh = if (isSymbol) 0.06f else 0.065f
                                        val top = (0.20f + (annotations.size % 6) * 0.09f).coerceAtMost(0.86f)
                                        val newAnn = PageAnnotation(
                                            id = UUID.randomUUID().toString(),
                                            type = AnnotationType.TEXT_STAMP,
                                            colorArgb = activeColor,
                                            left = 0.33f,
                                            top = top,
                                            right = (0.33f + bw).coerceAtMost(0.96f),
                                            bottom = (top + bh).coerceAtMost(0.96f),
                                            text = value,
                                            transparentBg = stampTransparentBg
                                        )
                                        pushUndoSnapshot()
                                        annotations.add(newAnn)
                                        if (moveMode) selectedAnnId = newAnn.id
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeHint = OptionHint("Quick stamp: $chipLabel", "Immediately places \"$value\" onto the page. Switch to Move to drag, resize, toggle No BG, or delete.")
                                    }
                                ),
                            color = Color(0xFF173D36),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, Color(0xFF285950))
                        ) {
                            Text(
                                chipLabel,
                                fontSize = 10.5.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (annotations.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .combinedClickable(
                                    onClick = {
                                        templateNameDraft = ""
                                        showSaveTemplateDialog = true
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeHint = OptionHint("Save Form Template", "Saves all current text boxes, signatures, and stamps on this page as a 1-tap reusable template pack.")
                                    }
                                ),
                            color = Color(0xFF3B0764),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, Color(0xFFC084FC))
                        ) {
                            Text(
                                "Save Pack",
                                fontSize = 10.5.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    appSettings?.formTemplates.orEmpty().forEach { tpl ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .combinedClickable(
                                    onClick = {
                                        pushUndoSnapshot()
                                        tpl.annotations.forEach { src ->
                                            annotations.add(src.copy(id = UUID.randomUUID().toString()))
                                        }
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeHint = OptionHint("Template: ${tpl.name}", "Tap to apply ${tpl.annotations.size} saved item(s) at once onto this page.")
                                    }
                                ),
                            color = Color(0xFF1E3A8A),
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, Color(0xFF60A5FA))
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tpl.name, fontSize = 10.5.sp, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Delete template",
                                    tint = Color(0xFFBFDBFE),
                                    modifier = Modifier
                                        .padding(start = 3.dp)
                                        .size(14.dp)
                                        .clickable { onDeleteFormTemplate(tpl.id) }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        inkColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .clickable { activeColor = hex }
                                    .padding(2.dp)
                            ) {
                                if (activeColor == hex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(Color.Transparent)
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawCircle(Color.White, style = Stroke(width = 3.dp.toPx()))
                                        }
                                    }
                                }
                            }
                        }
                        RgbSwatchButton(
                            selectedColorArgb = activeColor,
                            onClick = { showRgbPicker = true }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!moveMode && activeTool == AnnotationType.SIGNATURE) {
                            OutlinedButton(
                                onClick = { onPickSignatureImage(SignatureKind.SIGNATURE) },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color(0xFF8BEBC6), modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Upload", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showSignaturePad = true },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("+ Draw", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.Bold)
                            }
                        }
                        if (!moveMode && activeTool == AnnotationType.TEXT_STAMP) {
                            OutlinedButton(
                                onClick = { showStampBuilder = true },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Seal", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onPickSignatureImage(SignatureKind.STAMP) },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color(0xFF8BEBC6), modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Logo", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    activeStampImageId = null
                                    showStampDialog = true
                                },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Text", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = Color(0x28FFFFFF))
        }

        // In-window digital signature / rubber-stamp / company logo background-removal editor
        pendingUploadedSignatureBitmap?.let { srcBmp ->
            UploadedSignatureCleanupOverlay(
                sourceBitmap = srcBmp,
                kind = pendingUploadSignatureKind,
                saveButtonLabel = "Save & Place",
                onProcess = onProcessSignatureImage,
                onSave = { cleaned, sigName, sigDetails ->
                    onSaveUploadedSignature(cleaned, sigName, sigDetails, pendingUploadSignatureKind) { newId ->
                        moveMode = false
                        if (pendingUploadSignatureKind == SignatureKind.STAMP) {
                            activeStampImageId = newId
                            activeTool = AnnotationType.TEXT_STAMP
                        } else {
                            activeSignatureId = newId
                            activeTool = AnnotationType.SIGNATURE
                        }
                    }
                },
                onDismiss = onClearPendingSignatureBitmap
            )
        }
    }

    if (showSignaturePad) {
        SignatureDrawDialog(
            defaultColor = activeColor,
            saveButtonLabel = "Save & Place",
            onUploadPhoto = {
                showSignaturePad = false
                onPickSignatureImage(SignatureKind.SIGNATURE)
            },
            onSave = { sig ->
                onSaveSignature(sig)
                moveMode = false
                activeSignatureId = sig.id
                activeTool = AnnotationType.SIGNATURE
                showSignaturePad = false
            },
            onDismiss = { showSignaturePad = false }
        )
    }

    if (showStampDialog) {
        val today = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
        val presets = listOf("✗", "✓", today, "FOR KYC ONLY", "CONFIDENTIAL", "APPROVED", "PAID", "COPY ONLY")
        AlertDialog(
            onDismissRequest = { showStampDialog = false },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Custom Text Box / Stamp", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = stampTextDraft,
                        onValueChange = { stampTextDraft = it.take(160) },
                        singleLine = false,
                        maxLines = 4,
                        label = { Text("Enter text (supports multiple lines)") },
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presets.forEach { preset ->
                            Surface(
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { stampTextDraft = preset },
                                color = PaperSnapColors.MintSoft,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
                            ) {
                                Text(preset, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.MintInk, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { stampTransparentBg = false },
                            color = if (!stampTransparentBg) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (!stampTransparentBg) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                        ) {
                            Text("Box BG", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { stampTransparentBg = true },
                            color = if (stampTransparentBg) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (stampTransparentBg) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                        ) {
                            Text("No BG (Transparent)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = stampTextDraft.isNotBlank(),
                    onClick = { showStampDialog = false }
                ) {
                    Text("Use for drag", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Button(
                    enabled = stampTextDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    onClick = {
                        val txt = stampTextDraft.trim()
                        val lineCount = txt.lines().size.coerceIn(1, 4)
                        val isSymbol = txt.length == 1
                        val bw = if (isSymbol) 0.09f else 0.48f
                        val bh = if (isSymbol) 0.065f else (0.06f + (lineCount - 1) * 0.042f).coerceAtMost(0.24f)
                        val top = (0.24f + (annotations.size % 5) * 0.10f).coerceAtMost(1f - bh - 0.04f)
                        val left = ((1f - bw) * 0.5f).coerceAtLeast(0.04f)
                        val newAnn = PageAnnotation(
                            id = UUID.randomUUID().toString(),
                            type = AnnotationType.TEXT_STAMP,
                            colorArgb = activeColor,
                            left = left,
                            top = top,
                            right = (left + bw).coerceAtMost(0.96f),
                            bottom = (top + bh).coerceAtMost(0.96f),
                            text = txt,
                            transparentBg = stampTransparentBg
                        )
                        pushUndoSnapshot()
                        annotations.add(newAnn)
                        showStampDialog = false
                    }
                ) {
                    Text("Place on page", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showStampBuilder) {
        StampBuilderDialog(
            defaultCompanyName = appSettings?.formFullName.orEmpty(),
            onSaveStampBitmap = { bmp, stampName, stampDetails ->
                onSaveUploadedSignature(bmp, stampName, stampDetails, SignatureKind.STAMP) { newId ->
                    moveMode = false
                    activeStampImageId = newId
                    activeTool = AnnotationType.TEXT_STAMP
                    showStampBuilder = false
                }
            },
            onDismiss = { showStampBuilder = false }
        )
    }

    if (showSaveTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Save Form Fill Template", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Saves all ${annotations.size} item(s) on this page as a 1-tap reusable template pack (e.g. KYC Pack, Rent Receipt, Leave Form).",
                        fontSize = 12.sp,
                        color = PaperSnapColors.InkMuted
                    )
                    OutlinedTextField(
                        value = templateNameDraft,
                        onValueChange = { templateNameDraft = it.take(22) },
                        singleLine = true,
                        label = { Text("Template name") },
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
            },
            confirmButton = {
                Button(
                    enabled = templateNameDraft.isNotBlank() && annotations.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    onClick = {
                        onSaveFormTemplate(templateNameDraft.trim(), annotations.toList())
                        showSaveTemplateDialog = false
                    }
                ) {
                    Text("Save Pack", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    activeHint?.let { hint ->
        OptionHintDialog(hint = hint, onDismiss = { activeHint = null })
    }
}

@Composable
private fun SmallDockAction(
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable(onClick = onClick),
        color = if (highlight) Color(0xFF0E7490) else Color(0xFF102B27),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, if (highlight) Color(0xFF67E8F9) else Color(0xFF2E6A5E))
    ) {
        Text(
            label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun annotationBounds(ann: PageAnnotation): FloatArray = when (ann.type) {
    AnnotationType.PEN, AnnotationType.HIGHLIGHT, AnnotationType.ERASER -> {
        if (ann.points.isEmpty()) floatArrayOf(0f, 0f, 0f, 0f)
        else floatArrayOf(
            ann.points.minOf { it.x },
            ann.points.minOf { it.y },
            ann.points.maxOf { it.x },
            ann.points.maxOf { it.y }
        )
    }
    else -> floatArrayOf(
        min(ann.left, ann.right),
        min(ann.top, ann.bottom),
        max(ann.left, ann.right),
        max(ann.top, ann.bottom)
    )
}

private fun findAnnotationAt(list: List<PageAnnotation>, point: NormPoint): PageAnnotation? {
    for (i in list.indices.reversed()) {
        val ann = list[i]
        val b = annotationBounds(ann)
        val pad = if (ann.points.isNotEmpty()) 0.03f else 0.02f
        if (point.x in (b[0] - pad)..(b[2] + pad) && point.y in (b[1] - pad)..(b[3] + pad)) {
            return ann
        }
    }
    return null
}

private fun translateAnnotation(ann: PageAnnotation, dx: Float, dy: Float): PageAnnotation {
    if (ann.type == AnnotationType.PEN || ann.type == AnnotationType.HIGHLIGHT || ann.type == AnnotationType.ERASER) {
        if (ann.points.isEmpty()) return ann
        val minX = ann.points.minOf { it.x }
        val maxX = ann.points.maxOf { it.x }
        val minY = ann.points.minOf { it.y }
        val maxY = ann.points.maxOf { it.y }
        val cdx = dx.coerceIn(-minX, 1f - maxX)
        val cdy = dy.coerceIn(-minY, 1f - maxY)
        return ann.copy(points = ann.points.map { NormPoint(it.x + cdx, it.y + cdy) })
    }
    val l = min(ann.left, ann.right)
    val t = min(ann.top, ann.bottom)
    val w = (max(ann.left, ann.right) - l).coerceIn(0f, 1f)
    val h = (max(ann.top, ann.bottom) - t).coerceIn(0f, 1f)
    val nl = (l + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
    val nt = (t + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
    return ann.copy(left = nl, top = nt, right = nl + w, bottom = nt + h)
}

private fun scaleAnnotation(ann: PageAnnotation, factor: Float): PageAnnotation {
    val l = min(ann.left, ann.right)
    val t = min(ann.top, ann.bottom)
    val r = max(ann.left, ann.right)
    val b = max(ann.top, ann.bottom)
    val cx = (l + r) * 0.5f
    val cy = (t + b) * 0.5f
    val hw = ((r - l) * factor * 0.5f).coerceIn(0.03f, 0.49f)
    val hh = ((b - t) * factor * 0.5f).coerceIn(0.025f, 0.49f)
    val nl = (cx - hw).coerceIn(0f, 0.94f)
    val nt = (cy - hh).coerceIn(0f, 0.95f)
    val nr = (cx + hw).coerceIn(nl + 0.04f, 1f)
    val nb = (cy + hh).coerceIn(nt + 0.035f, 1f)
    return ann.copy(left = nl, top = nt, right = nr, bottom = nb)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .then(clickMod),
        color = if (selected) Color(0xFF1F9A7B) else Color(0xFF173D36),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) Color(0xFF27D99A) else Color(0xFF285950))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

private tailrec fun Context.findMarkupActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findMarkupActivity()
    else -> null
}
