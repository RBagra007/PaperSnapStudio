package com.papersnap.studio.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
    onSaveSignature: (SavedSignature) -> Unit,
    onApply: (List<PageAnnotation>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var activeTool by remember { mutableStateOf(AnnotationType.PEN) }
    var activeColor by remember { mutableLongStateOf(0xFF0F2C59L) }
    var eraserColor by remember { mutableLongStateOf(0xFFFFFFFFL) }
    val annotations = remember { mutableStateListOf<PageAnnotation>().apply { addAll(initialAnnotations) } }
    val redoStack = remember { mutableStateListOf<PageAnnotation>() }

    val signatureItems = remember(savedSignatures) { savedSignatures.filter { it.kind == SignatureKind.SIGNATURE } }
    val stampImageItems = remember(savedSignatures) { savedSignatures.filter { it.kind == SignatureKind.STAMP } }

    var draftPoints by remember { mutableStateOf<List<NormPoint>>(emptyList()) }
    var draftRect by remember { mutableStateOf<Pair<NormPoint, NormPoint>?>(null) }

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
    val latestColor by rememberUpdatedState(activeColor)
    val latestEraserColor by rememberUpdatedState(eraserColor)
    val latestSigId by rememberUpdatedState(activeSignatureId)
    val latestStampImgId by rememberUpdatedState(activeStampImageId)
    val latestStampText by rememberUpdatedState(stampTextDraft)
    val latestSigBitmaps by rememberUpdatedState(signatureBitmaps)

    val imgBmp = remember(pageBitmap) { pageBitmap.asImageBitmap() }
    val reusablePath = remember { Path() }

    val inkColors = listOf(0xFF0F2C59L, 0xFF102B27L, 0xFF146B57L, 0xFFB42318L, 0xFFEAB308L, 0xFFEC4899L)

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
                            text = when (activeTool) {
                                AnnotationType.PEN -> "Draw notes freely on page"
                                AnnotationType.HIGHLIGHT -> "Drag across text to highlight"
                                AnnotationType.ERASER -> "Paint white to hide spots or fingers"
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
                        enabled = annotations.isNotEmpty(),
                        onClick = {
                            if (annotations.isNotEmpty()) {
                                redoStack.add(annotations.removeAt(annotations.lastIndex))
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = if (annotations.isNotEmpty()) Color.White else Color.Gray)
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                annotations.add(redoStack.removeAt(redoStack.lastIndex))
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray)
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
                            detectDragGestures(
                                onDragStart = { start ->
                                    val np = NormPoint(
                                        (start.x / size.width).coerceIn(0f, 1f),
                                        (start.y / size.height).coerceIn(0f, 1f)
                                    )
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
                                    when (latestTool) {
                                        AnnotationType.PEN, AnnotationType.HIGHLIGHT, AnnotationType.ERASER -> {
                                            if (draftPoints.size >= 2) {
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
                                                redoStack.clear()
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
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = AnnotationType.SIGNATURE,
                                                        left = l, top = t, right = finalR, bottom = finalB,
                                                        signatureId = sigId
                                                    )
                                                )
                                                redoStack.clear()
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
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = AnnotationType.SIGNATURE,
                                                        left = l, top = t, right = finalR, bottom = finalB,
                                                        signatureId = stampImgId
                                                    )
                                                )
                                                redoStack.clear()
                                            } else if (pair != null && latestStampText.isNotBlank()) {
                                                val (a, b) = pair
                                                val l = min(a.x, b.x); val t = min(a.y, b.y)
                                                val r = max(a.x, b.x); val bt = max(a.y, b.y)
                                                val finalR = if (r - l < 0.08f) (l + 0.36f).coerceAtMost(1f) else r
                                                val finalB = if (bt - t < 0.03f) (t + 0.08f).coerceAtMost(1f) else bt
                                                annotations.add(
                                                    PageAnnotation(
                                                        id = UUID.randomUUID().toString(),
                                                        type = AnnotationType.TEXT_STAMP,
                                                        colorArgb = latestColor,
                                                        left = l, top = t, right = finalR, bottom = finalB,
                                                        text = latestStampText.trim()
                                                    )
                                                )
                                                redoStack.clear()
                                            }
                                            draftRect = null
                                        }
                                        AnnotationType.REDACT_BLACK, AnnotationType.REDACT_BLUR -> {
                                            val pair = draftRect
                                            if (pair != null && (abs(pair.second.x - pair.first.x) > 0.02f || abs(pair.second.y - pair.first.y) > 0.02f)) {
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
                                                redoStack.clear()
                                            }
                                            draftRect = null
                                        }
                                    }
                                },
                                onDragCancel = {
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
                                // Show subtle frosted grid preview (real pixelation happens on render/export!)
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
                                drawRect(Color.White.copy(alpha = 0.72f), Offset(l, t), Size(bw, bh))
                                drawRect(Color(ann.colorArgb), Offset(l, t), Size(bw, bh), style = Stroke(width = 3f))
                            }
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
                    ToolChip("Pen", Icons.Rounded.Edit, activeTool == AnnotationType.PEN) { activeTool = AnnotationType.PEN }
                    ToolChip("Highlight", Icons.Rounded.BorderColor, activeTool == AnnotationType.HIGHLIGHT) {
                        activeTool = AnnotationType.HIGHLIGHT
                        if (activeColor == 0xFF0F2C59L || activeColor == 0xFF102B27L) activeColor = 0xFFEAB308L
                    }
                    ToolChip("Eraser", Icons.Rounded.AutoFixOff, activeTool == AnnotationType.ERASER) { activeTool = AnnotationType.ERASER }
                    ToolChip("Blackout", Icons.Rounded.VisibilityOff, activeTool == AnnotationType.REDACT_BLACK) { activeTool = AnnotationType.REDACT_BLACK }
                    ToolChip("Blur", Icons.Rounded.BlurOn, activeTool == AnnotationType.REDACT_BLUR) { activeTool = AnnotationType.REDACT_BLUR }
                    ToolChip("Sign", Icons.Rounded.Draw, activeTool == AnnotationType.SIGNATURE) {
                        activeTool = AnnotationType.SIGNATURE
                        if (signatureItems.isEmpty()) showSignaturePad = true
                    }
                    ToolChip("Stamp", Icons.Rounded.TextFields, activeTool == AnnotationType.TEXT_STAMP) {
                        activeTool = AnnotationType.TEXT_STAMP
                        if (stampImageItems.isEmpty() && activeStampImageId == null) {
                            showStampDialog = true
                        }
                    }
                }

                if (activeTool == AnnotationType.SIGNATURE && signatureItems.isNotEmpty()) {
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

                if (activeTool == AnnotationType.TEXT_STAMP) {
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
                                text = "Text: $stampTextDraft",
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

                if (activeTool == AnnotationType.ERASER) {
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
                    }
                }

                // Quick Form Filler row (1-tap tick, cross, date, and saved profile fields)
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
                if (activeTool == AnnotationType.TEXT_STAMP || activeTool == AnnotationType.PEN) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fill:", fontSize = 10.5.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.SemiBold)
                        quickStamps.forEach { (chipLabel, value) ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable {
                                        val isSymbol = value.length == 1
                                        val bw = if (isSymbol) 0.08f else 0.34f
                                        val bh = if (isSymbol) 0.06f else 0.06f
                                        annotations.add(
                                            PageAnnotation(
                                                id = UUID.randomUUID().toString(),
                                                type = AnnotationType.TEXT_STAMP,
                                                colorArgb = activeColor,
                                                left = 0.33f,
                                                top = (0.20f + (annotations.size % 6) * 0.09f).coerceAtMost(0.86f),
                                                right = (0.33f + bw).coerceAtMost(0.96f),
                                                bottom = (0.20f + (annotations.size % 6) * 0.09f + bh).coerceAtMost(0.96f),
                                                text = value
                                            )
                                        )
                                        redoStack.clear()
                                    },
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
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (activeTool == AnnotationType.SIGNATURE) {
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
                        if (activeTool == AnnotationType.TEXT_STAMP) {
                            OutlinedButton(
                                onClick = { onPickSignatureImage(SignatureKind.STAMP) },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = Color(0xFF8BEBC6), modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Logo/Stamp", fontSize = 11.sp, color = Color(0xFF8BEBC6), fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    activeStampImageId = null
                                    showStampDialog = true
                                },
                                border = BorderStroke(1.dp, Color(0xFF27D99A)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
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
                activeSignatureId = sig.id
                activeTool = AnnotationType.SIGNATURE
                showSignaturePad = false
            },
            onDismiss = { showSignaturePad = false }
        )
    }

    if (showStampDialog) {
        val today = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
        val presets = listOf("FOR KYC ONLY", "CONFIDENTIAL", "APPROVED", "PAID", "COPY ONLY", today)
        AlertDialog(
            onDismissRequest = { showStampDialog = false },
            containerColor = PaperSnapColors.CardWhite,
            title = { Text("Stamp / Note text", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = stampTextDraft,
                        onValueChange = { stampTextDraft = it },
                        singleLine = true,
                        label = { Text("Text") },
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
                }
            },
            confirmButton = {
                TextButton(onClick = { showStampDialog = false }) {
                    Text("Use stamp", color = PaperSnapColors.BrandGreen, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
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
