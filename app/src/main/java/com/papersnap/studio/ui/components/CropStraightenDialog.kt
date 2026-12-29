package com.papersnap.studio.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.GeometryProcessor
import com.papersnap.studio.core.PointD
import com.papersnap.studio.ui.CropDialogState
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private sealed class DragTarget {
    data class Corner(val index: Int) : DragTarget()
    data class Edge(val index: Int) : DragTarget()
}

@Composable
fun CropStraightenDialog(
    state: CropDialogState,
    magnifierSensitivity: Float = 0.65f,
    onQuadChange: (List<PointD>) -> Unit,
    onSuggest: () -> Unit,
    onFullFrame: () -> Unit,
    onRotate90: () -> Unit,
    onReset: () -> Unit,
    onRevertOriginal: () -> Unit,
    onSkip: () -> Unit,
    onAutoCropAll: () -> Unit = {},
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val isQueueMode = state.queueTotal > 1
    val hasNextInQueue = state.queueIndex + 1 < state.queueTotal
    val haptics = LocalHapticFeedback.current

    // Local mutable quad keeps every drag frame inside Compose DrawScope with ZERO
    // ViewModel StateFlow churn and ZERO pointerInput cancellations mid-drag.
    var localQuad by remember(state.page.id, state.bitmap) { mutableStateOf(state.quad) }
    var activeTarget by remember { mutableStateOf<DragTarget?>(null) }

    // Sync external updates (Suggest / Full Frame / Reset / Rotate 90) when not actively dragging.
    LaunchedEffect(state.quad, state.bitmap) {
        if (activeTarget == null) {
            localQuad = state.quad
        }
    }

    val isValid by remember { derivedStateOf { GeometryProcessor.isValidConvexQuad(localQuad) } }
    val currentOnQuadChange by rememberUpdatedState(onQuadChange)
    val currentSensitivity by rememberUpdatedState(magnifierSensitivity)
    val currentHaptics by rememberUpdatedState(haptics)

    // Pre-allocated drawing objects reused across every 60-120Hz drag frame
    val quadPath = remember { Path() }
    val scrimPath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
    val loupeClipPath = remember { Path() }
    val thirdsDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }

    BackHandler {
        if (!state.applying) onDismiss()
    }

    // Activity-hosted overlay ensures reliable system bar insets under Android 15 edge-to-edge.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(20.dp),
            color = PaperSnapColors.CardWhite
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
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Crop and straighten",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.InkPrimary
                            )
                            if (isQueueMode) {
                                Surface(
                                    color = PaperSnapColors.MintSoft,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${state.queueIndex + 1} / ${state.queueTotal}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaperSnapColors.MintInk,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Drag corners or edges freely · ${(magnifierSensitivity * 100).roundToInt()}% corner precision",
                            fontSize = 11.5.sp,
                            color = PaperSnapColors.InkMuted
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !state.applying) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(PaperSnapColors.LineHairline)
                )

                // Interactive crop stage
                val imageBitmap = remember(state.bitmap) { state.bitmap.asImageBitmap() }
                val scrimColor = PaperSnapColors.Scrim
                var containerSize by remember { mutableStateOf(IntSize.Zero) }

                val imgW = imageBitmap.width.toFloat()
                val imgH = imageBitmap.height.toFloat()

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PaperSnapColors.StageBg)
                        .onSizeChanged { containerSize = it }
                ) {
                    val scale = if (containerSize.width > 0 && containerSize.height > 0) {
                        min((containerSize.width - 48f) / imgW, (containerSize.height - 48f) / imgH).coerceAtLeast(0.01f)
                    } else {
                        1f
                    }
                    val drawW = imgW * scale
                    val drawH = imgH * scale
                    val offsetX = (containerSize.width - drawW) / 2f
                    val offsetY = (containerSize.height - drawH) / 2f

                    val currentScale by rememberUpdatedState(scale)
                    val currentOffsetX by rememberUpdatedState(offsetX)
                    val currentOffsetY by rememberUpdatedState(offsetY)
                    val currentApplying by rememberUpdatedState(state.applying)

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            // Key ONLY on bitmap/stage size so detectDragGestures NEVER cancels mid-drag!
                            .pointerInput(state.bitmap, containerSize) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        if (currentApplying) return@detectDragGestures
                                        val s = currentScale
                                        val ox = currentOffsetX
                                        val oy = currentOffsetY
                                        val q = localQuad
                                        val cornerHitRadius = 52.dp.toPx()
                                        val edgeHitRadius = 40.dp.toPx()

                                        var bestCorner = -1
                                        var bestCornerDist = Float.MAX_VALUE
                                        for (i in q.indices) {
                                            val sx = ox + (q[i].x * s).toFloat()
                                            val sy = oy + (q[i].y * s).toFloat()
                                            val d = hypot(sx - start.x, sy - start.y)
                                            if (d < bestCornerDist) {
                                                bestCornerDist = d
                                                bestCorner = i
                                            }
                                        }
                                        if (bestCorner != -1 && bestCornerDist <= cornerHitRadius) {
                                            activeTarget = DragTarget.Corner(bestCorner)
                                            currentHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            return@detectDragGestures
                                        }

                                        // Check distance to full edge segments (not just midpoint!) for effortless edge grabbing
                                        var bestEdge = -1
                                        var bestEdgeDist = Float.MAX_VALUE
                                        for (i in 0 until 4) {
                                            val a = q[i]
                                            val b = q[(i + 1) % 4]
                                            val ax = ox + (a.x * s).toFloat()
                                            val ay = oy + (a.y * s).toFloat()
                                            val bx = ox + (b.x * s).toFloat()
                                            val by = oy + (b.y * s).toFloat()
                                            val d = pointToSegmentDistance(start.x, start.y, ax, ay, bx, by)
                                            if (d < bestEdgeDist) {
                                                bestEdgeDist = d
                                                bestEdge = i
                                            }
                                        }
                                        if (bestEdge != -1 && bestEdgeDist <= edgeHitRadius) {
                                            activeTarget = DragTarget.Edge(bestEdge)
                                            currentHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else {
                                            activeTarget = null
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        val target = activeTarget ?: return@detectDragGestures
                                        change.consume()
                                        val s = currentScale
                                        val factor = if (target is DragTarget.Corner) currentSensitivity else 1f
                                        val dxImg = (dragAmount.x * factor) / s
                                        val dyImg = (dragAmount.y * factor) / s
                                        val q = localQuad
                                        localQuad = when (target) {
                                            is DragTarget.Corner -> {
                                                val list = q.toMutableList()
                                                val cur = list[target.index]
                                                list[target.index] = PointD(
                                                    (cur.x + dxImg).coerceIn(0.0, imgW.toDouble()),
                                                    (cur.y + dyImg).coerceIn(0.0, imgH.toDouble())
                                                )
                                                list
                                            }
                                            is DragTarget.Edge -> {
                                                GeometryProcessor.moveEdge(
                                                    q,
                                                    target.index,
                                                    dxImg.toDouble(),
                                                    dyImg.toDouble(),
                                                    imgW.toDouble(),
                                                    imgH.toDouble()
                                                )
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        if (activeTarget != null) {
                                            currentOnQuadChange(localQuad)
                                            activeTarget = null
                                        }
                                    },
                                    onDragCancel = {
                                        if (activeTarget != null) {
                                            currentOnQuadChange(localQuad)
                                            activeTarget = null
                                        }
                                    }
                                )
                            }
                    ) {
                        if (containerSize.width == 0 || containerSize.height == 0) return@Canvas
                        val q = localQuad
                        if (q.size != 4) return@Canvas

                        drawImage(
                            image = imageBitmap,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(imageBitmap.width, imageBitmap.height),
                            dstOffset = IntOffset(offsetX.roundToInt(), offsetY.roundToInt()),
                            dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
                        )

                        quadPath.reset()
                        scrimPath.reset()
                        scrimPath.addRect(Rect(offsetX, offsetY, offsetX + drawW, offsetY + drawH))

                        for (idx in 0 until 4) {
                            val sx = offsetX + (q[idx].x * scale).toFloat()
                            val sy = offsetY + (q[idx].y * scale).toFloat()
                            if (idx == 0) {
                                quadPath.moveTo(sx, sy)
                                scrimPath.moveTo(sx, sy)
                            } else {
                                quadPath.lineTo(sx, sy)
                                scrimPath.lineTo(sx, sy)
                            }
                        }
                        quadPath.close()
                        scrimPath.close()

                        drawPath(path = scrimPath, color = scrimColor)

                        // Subtle rule-of-thirds alignment grid
                        val tl = q[0]; val tr = q[1]; val br = q[2]; val bl = q[3]
                        for (t in listOf(1.0 / 3.0, 2.0 / 3.0)) {
                            drawLine(
                                Color(0x70FFFFFF),
                                Offset(offsetX + ((tl.x + (tr.x - tl.x) * t) * scale).toFloat(), offsetY + ((tl.y + (tr.y - tl.y) * t) * scale).toFloat()),
                                Offset(offsetX + ((bl.x + (br.x - bl.x) * t) * scale).toFloat(), offsetY + ((bl.y + (br.y - bl.y) * t) * scale).toFloat()),
                                strokeWidth = 1.4f,
                                pathEffect = thirdsDash
                            )
                            drawLine(
                                Color(0x70FFFFFF),
                                Offset(offsetX + ((tl.x + (bl.x - tl.x) * t) * scale).toFloat(), offsetY + ((tl.y + (bl.y - tl.y) * t) * scale).toFloat()),
                                Offset(offsetX + ((tr.x + (br.x - tr.x) * t) * scale).toFloat(), offsetY + ((tr.y + (br.y - tr.y) * t) * scale).toFloat()),
                                strokeWidth = 1.4f,
                                pathEffect = thirdsDash
                            )
                        }

                        // Border
                        val strokeColor = if (isValid) Color(0xFF27D99A) else Color(0xFFF97066)
                        drawPath(
                            path = quadPath,
                            color = strokeColor,
                            style = Stroke(width = 2.8.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                        )

                        // Mid-edge pill handles
                        for (i in 0 until 4) {
                            val a = q[i]
                            val b = q[(i + 1) % 4]
                            val mx = offsetX + (((a.x + b.x) * 0.5) * scale).toFloat()
                            val my = offsetY + (((a.y + b.y) * 0.5) * scale).toFloat()
                            val isEdgeActive = activeTarget == DragTarget.Edge(i)
                            val w = if (isEdgeActive) 26.dp.toPx() else 20.dp.toPx()
                            val h = if (isEdgeActive) 11.dp.toPx() else 8.5.dp.toPx()
                            val horizontal = abs(b.x - a.x) >= abs(b.y - a.y)
                            val pillW = if (horizontal) w else h
                            val pillH = if (horizontal) h else w
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(mx - pillW / 2f, my - pillH / 2f),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                            )
                            drawRoundRect(
                                color = if (isValid) Color(0xFF146B57) else Color(0xFFB42318),
                                topLeft = Offset(mx - pillW / 2f, my - pillH / 2f),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                                style = Stroke(width = 2.2.dp.toPx())
                            )
                        }

                        // Corner handles
                        for (idx in 0 until 4) {
                            val pt = q[idx]
                            val sx = offsetX + (pt.x * scale).toFloat()
                            val sy = offsetY + (pt.y * scale).toFloat()
                            val isActive = activeTarget == DragTarget.Corner(idx)
                            val radius = if (isActive) 14.dp.toPx() else 11.dp.toPx()
                            drawCircle(color = Color(0x45000000), radius = radius + 2.5.dp.toPx(), center = Offset(sx, sy + 1.dp.toPx()))
                            drawCircle(color = Color.White, radius = radius, center = Offset(sx, sy))
                            drawCircle(
                                color = if (isValid) Color(0xFF146B57) else Color(0xFFB42318),
                                radius = radius,
                                center = Offset(sx, sy),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }

                        // Corner magnifier loupe (stable opposite-corner placement so it never flickers!)
                        (activeTarget as? DragTarget.Corner)?.let { cornerTarget ->
                            val pt = q[cornerTarget.index]
                            val srcCenterX = pt.x.toFloat().coerceIn(0f, imgW)
                            val srcCenterY = pt.y.toFloat().coerceIn(0f, imgH)
                            val patchRadius = (min(imgW, imgH) * 0.08f).coerceIn(32f, 92f)
                            val sx = offsetX + (pt.x * scale).toFloat()
                            val sy = offsetY + (pt.y * scale).toFloat()
                            val loupeRadius = 46.dp.toPx()
                            val loupeX = sx.coerceIn(loupeRadius + 10f, size.width - loupeRadius - 10f)
                            val loupeY = if (sy < size.height * 0.45f) {
                                (sy + loupeRadius * 2.15f).coerceAtMost(size.height - loupeRadius - 10f)
                            } else {
                                (sy - loupeRadius * 2.15f).coerceAtLeast(loupeRadius + 10f)
                            }
                            val loupeCenter = Offset(loupeX, loupeY)

                            loupeClipPath.reset()
                            loupeClipPath.addOval(
                                Rect(
                                    loupeCenter.x - loupeRadius,
                                    loupeCenter.y - loupeRadius,
                                    loupeCenter.x + loupeRadius,
                                    loupeCenter.y + loupeRadius
                                )
                            )
                            drawCircle(color = Color(0x55000000), radius = loupeRadius + 4.dp.toPx(), center = Offset(loupeCenter.x, loupeCenter.y + 2.dp.toPx()))
                            drawCircle(color = Color.White, radius = loupeRadius + 3.dp.toPx(), center = loupeCenter)
                            drawContext.canvas.save()
                            drawContext.canvas.clipPath(loupeClipPath)
                            val srcL = (srcCenterX - patchRadius).roundToInt().coerceIn(0, imageBitmap.width - 1)
                            val srcT = (srcCenterY - patchRadius).roundToInt().coerceIn(0, imageBitmap.height - 1)
                            val srcR = (srcCenterX + patchRadius).roundToInt().coerceIn(srcL + 1, imageBitmap.width)
                            val srcB = (srcCenterY + patchRadius).roundToInt().coerceIn(srcT + 1, imageBitmap.height)
                            drawImage(
                                image = imageBitmap,
                                srcOffset = IntOffset(srcL, srcT),
                                srcSize = IntSize(srcR - srcL, srcB - srcT),
                                dstOffset = IntOffset((loupeCenter.x - loupeRadius).roundToInt(), (loupeCenter.y - loupeRadius).roundToInt()),
                                dstSize = IntSize((loupeRadius * 2).roundToInt(), (loupeRadius * 2).roundToInt())
                            )
                            drawContext.canvas.restore()
                            drawLine(Color(0xFF27D99A), Offset(loupeCenter.x - 12.dp.toPx(), loupeCenter.y), Offset(loupeCenter.x + 12.dp.toPx(), loupeCenter.y), 2.2f)
                            drawLine(Color(0xFF27D99A), Offset(loupeCenter.x, loupeCenter.y - 12.dp.toPx()), Offset(loupeCenter.x, loupeCenter.y + 12.dp.toPx()), 2.2f)
                            drawCircle(Color(0xFF146B57), loupeRadius + 2.dp.toPx(), loupeCenter, style = Stroke(width = 2.6.dp.toPx()))
                        }
                    }

                    if (!isValid) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp),
                            color = PaperSnapColors.DangerBg,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.DangerRed.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "Corners cross — drag them back into a valid quadrilateral.",
                                color = PaperSnapColors.DangerRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Quick crop tools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    CropQuickChip(Icons.Rounded.AutoFixHigh, "Suggest", !state.applying) {
                        onQuadChange(localQuad)
                        onSuggest()
                    }
                    if (isQueueMode && hasNextInQueue) {
                        CropQuickChip(Icons.Rounded.AutoFixHigh, "Auto-crop all", !state.applying) {
                            onQuadChange(localQuad)
                            onAutoCropAll()
                        }
                    }
                    CropQuickChip(Icons.Rounded.Fullscreen, "Full frame", !state.applying) {
                        onQuadChange(localQuad)
                        onFullFrame()
                    }
                    CropQuickChip(Icons.AutoMirrored.Rounded.RotateRight, "Rotate 90°", !state.applying) {
                        onQuadChange(localQuad)
                        onRotate90()
                    }
                    CropQuickChip(Icons.Rounded.Refresh, "Reset", !state.applying) {
                        onQuadChange(localQuad)
                        onReset()
                    }
                    if (state.page.originalFileName != null) {
                        CropQuickChip(Icons.Rounded.History, "Revert orig.", !state.applying, onRevertOriginal)
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Footer buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = if (isQueueMode) onSkip else onDismiss,
                        enabled = !state.applying,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Text(
                            text = if (isQueueMode) "Skip" else "Cancel",
                            fontWeight = FontWeight.Bold,
                            color = PaperSnapColors.InkPrimary
                        )
                    }
                    Button(
                        onClick = {
                            onQuadChange(localQuad)
                            onApply()
                        },
                        enabled = !state.applying && isValid,
                        modifier = Modifier.weight(1.45f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        if (state.applying) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Rectifying…", fontWeight = FontWeight.Bold, color = Color.White)
                        } else {
                            Text(
                                text = when {
                                    isQueueMode && hasNextInQueue -> "Apply & Next"
                                    isQueueMode -> "Apply & Done"
                                    else -> "Apply crop"
                                },
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun pointToSegmentDistance(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float
): Float {
    val dx = bx - ax
    val dy = by - ay
    val lenSq = dx * dx + dy * dy
    if (lenSq < 1e-4f) return hypot(px - ax, py - ay)
    val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = ax + t * dx
    val projY = ay + t * dy
    return hypot(px - projX, py - projY)
}

@Composable
private fun CropQuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.height(36.dp),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = PaperSnapColors.CardAlt),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
    }
}
