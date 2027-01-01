package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Rect as AndroidRect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class CropDragHandle { NONE, TL, TR, BL, BR, MOVE }

private data class NormCropBounds(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

private const val MIN_CROP_SPAN = 0.06f

/**
 * Reusable free-form corner-drag crop modal for transparent PNG signatures, stamps, and logos.
 * Always outputs an ARGB_8888 Bitmap preserving alpha transparency.
 */
@Composable
fun SignatureImageCropModal(
    sourceBitmap: Bitmap,
    title: String = "Crop Image",
    subtitle: String = "Drag corners to trim · Transparency preserved (PNG)",
    autoCropInitially: Boolean = false,
    onConfirm: (Bitmap) -> Unit,
    onCancel: () -> Unit
) {
    val initialBounds = remember(sourceBitmap, autoCropInitially) {
        if (autoCropInitially) detectNonTransparentCropBounds(sourceBitmap) else NormCropBounds()
    }
    var cropLeft by remember(sourceBitmap) { mutableFloatStateOf(initialBounds.left) }
    var cropTop by remember(sourceBitmap) { mutableFloatStateOf(initialBounds.top) }
    var cropRight by remember(sourceBitmap) { mutableFloatStateOf(initialBounds.right) }
    var cropBottom by remember(sourceBitmap) { mutableFloatStateOf(initialBounds.bottom) }

    // Canvas image display rect (updated on draw) for accurate pointer mapping
    val imgRectRef = remember(sourceBitmap) { arrayOf(Rect.Zero) }

    val curLeft by rememberUpdatedState(cropLeft)
    val curTop by rememberUpdatedState(cropTop)
    val curRight by rememberUpdatedState(cropRight)
    val curBottom by rememberUpdatedState(cropBottom)

    BackHandler { onCancel() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC9000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PaperSnapColors.MintSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Crop,
                                contentDescription = null,
                                tint = PaperSnapColors.BrandGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.InkPrimary
                            )
                            Text(
                                text = subtitle,
                                fontSize = 11.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = PaperSnapColors.InkPrimary)
                    }
                }

                // Checkerboard crop surface with free-form draggable corners
                val brandGreen = PaperSnapColors.BrandGreen
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF3F6F4))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(sourceBitmap) {
                                val touchRadiusPx = 36.dp.toPx()
                                var activeHandle = CropDragHandle.NONE
                                var lastDragPos = Offset.Zero

                                detectDragGestures(
                                    onDragStart = { start ->
                                        val rect = imgRectRef[0]
                                        if (rect.width <= 1f || rect.height <= 1f) {
                                            activeHandle = CropDragHandle.NONE
                                            return@detectDragGestures
                                        }
                                        val lx = rect.left + curLeft * rect.width
                                        val ty = rect.top + curTop * rect.height
                                        val rx = rect.left + curRight * rect.width
                                        val by = rect.top + curBottom * rect.height
                                        val dTl = hypot(start.x - lx, start.y - ty)
                                        val dTr = hypot(start.x - rx, start.y - ty)
                                        val dBl = hypot(start.x - lx, start.y - by)
                                        val dBr = hypot(start.x - rx, start.y - by)
                                        val minCorner = minOf(dTl, dTr, dBl, dBr)
                                        activeHandle = when {
                                            minCorner <= touchRadiusPx && minCorner == dTl -> CropDragHandle.TL
                                            minCorner <= touchRadiusPx && minCorner == dTr -> CropDragHandle.TR
                                            minCorner <= touchRadiusPx && minCorner == dBl -> CropDragHandle.BL
                                            minCorner <= touchRadiusPx -> CropDragHandle.BR
                                            start.x in lx..rx && start.y in ty..by -> CropDragHandle.MOVE
                                            else -> CropDragHandle.NONE
                                        }
                                        lastDragPos = start
                                    },
                                    onDragEnd = { activeHandle = CropDragHandle.NONE },
                                    onDragCancel = { activeHandle = CropDragHandle.NONE },
                                    onDrag = { change, _ ->
                                        val rect = imgRectRef[0]
                                        if (activeHandle == CropDragHandle.NONE || rect.width <= 1f || rect.height <= 1f) {
                                            return@detectDragGestures
                                        }
                                        change.consume()
                                        val pos = change.position
                                        val nx = ((pos.x - rect.left) / rect.width).coerceIn(0f, 1f)
                                        val ny = ((pos.y - rect.top) / rect.height).coerceIn(0f, 1f)
                                        when (activeHandle) {
                                            CropDragHandle.TL -> {
                                                cropLeft = nx.coerceIn(0f, curRight - MIN_CROP_SPAN)
                                                cropTop = ny.coerceIn(0f, curBottom - MIN_CROP_SPAN)
                                            }
                                            CropDragHandle.TR -> {
                                                cropRight = nx.coerceIn(curLeft + MIN_CROP_SPAN, 1f)
                                                cropTop = ny.coerceIn(0f, curBottom - MIN_CROP_SPAN)
                                            }
                                            CropDragHandle.BL -> {
                                                cropLeft = nx.coerceIn(0f, curRight - MIN_CROP_SPAN)
                                                cropBottom = ny.coerceIn(curTop + MIN_CROP_SPAN, 1f)
                                            }
                                            CropDragHandle.BR -> {
                                                cropRight = nx.coerceIn(curLeft + MIN_CROP_SPAN, 1f)
                                                cropBottom = ny.coerceIn(curTop + MIN_CROP_SPAN, 1f)
                                            }
                                            CropDragHandle.MOVE -> {
                                                val dx = (pos.x - lastDragPos.x) / rect.width
                                                val dy = (pos.y - lastDragPos.y) / rect.height
                                                val w = curRight - curLeft
                                                val h = curBottom - curTop
                                                val nextL = (curLeft + dx).coerceIn(0f, 1f - w)
                                                val nextT = (curTop + dy).coerceIn(0f, 1f - h)
                                                cropLeft = nextL
                                                cropTop = nextT
                                                cropRight = nextL + w
                                                cropBottom = nextT + h
                                                lastDragPos = pos
                                            }
                                            CropDragHandle.NONE -> Unit
                                        }
                                    }
                                )
                            }
                    ) {
                        // Transparency checkerboard backdrop
                        val cell = 12.dp.toPx()
                        var cy = 0f
                        var rowIdx = 0
                        while (cy < size.height) {
                            var cx = 0f
                            var colIdx = 0
                            while (cx < size.width) {
                                if ((rowIdx + colIdx) % 2 == 1) {
                                    drawRect(Color(0xFFE0E7E3), Offset(cx, cy), Size(cell, cell))
                                }
                                cx += cell
                                colIdx++
                            }
                            cy += cell
                            rowIdx++
                        }

                        if (sourceBitmap.isRecycled) return@Canvas

                        val pad = 18.dp.toPx()
                        val availW = (size.width - pad * 2).coerceAtLeast(1f)
                        val availH = (size.height - pad * 2).coerceAtLeast(1f)
                        val aspect = sourceBitmap.width.toFloat() / sourceBitmap.height.coerceAtLeast(1).toFloat()
                        val drawW = if (availW / availH > aspect) availH * aspect else availW
                        val drawH = if (availW / availH > aspect) availH else availW / aspect
                        val imgLeft = (size.width - drawW) * 0.5f
                        val imgTop = (size.height - drawH) * 0.5f
                        imgRectRef[0] = Rect(imgLeft, imgTop, imgLeft + drawW, imgTop + drawH)

                        drawImage(
                            image = sourceBitmap.asImageBitmap(),
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(sourceBitmap.width, sourceBitmap.height),
                            dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                            dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
                        )

                        val lx = imgLeft + cropLeft * drawW
                        val ty = imgTop + cropTop * drawH
                        val rx = imgLeft + cropRight * drawW
                        val by = imgTop + cropBottom * drawH
                        val scrim = Color(0x88000000)

                        // Dimmed outside-crop overlay
                        drawRect(scrim, Offset(imgLeft, imgTop), Size(drawW, (ty - imgTop).coerceAtLeast(0f)))
                        drawRect(scrim, Offset(imgLeft, by), Size(drawW, (imgTop + drawH - by).coerceAtLeast(0f)))
                        drawRect(scrim, Offset(imgLeft, ty), Size((lx - imgLeft).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f)))
                        drawRect(scrim, Offset(rx, ty), Size((imgLeft + drawW - rx).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f)))

                        // Subtle thirds guide
                        val gw = rx - lx
                        val gh = by - ty
                        val guideColor = Color.White.copy(alpha = 0.5f)
                        drawLine(guideColor, Offset(lx + gw / 3f, ty), Offset(lx + gw / 3f, by), 1.dp.toPx())
                        drawLine(guideColor, Offset(lx + gw * 2f / 3f, ty), Offset(lx + gw * 2f / 3f, by), 1.dp.toPx())
                        drawLine(guideColor, Offset(lx, ty + gh / 3f), Offset(rx, ty + gh / 3f), 1.dp.toPx())
                        drawLine(guideColor, Offset(lx, ty + gh * 2f / 3f), Offset(rx, ty + gh * 2f / 3f), 1.dp.toPx())

                        // Active crop border
                        drawRect(
                            color = brandGreen,
                            topLeft = Offset(lx, ty),
                            size = Size(gw.coerceAtLeast(1f), gh.coerceAtLeast(1f)),
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // Draggable corner handles
                        val handleR = 8.dp.toPx()
                        val ringR = 11.dp.toPx()
                        listOf(
                            Offset(lx, ty),
                            Offset(rx, ty),
                            Offset(lx, by),
                            Offset(rx, by)
                        ).forEach { corner ->
                            drawCircle(Color.White, radius = ringR, center = corner)
                            drawCircle(brandGreen, radius = handleR, center = corner)
                        }
                    }
                }

                // Utility row: Auto-crop + Reset + dimensions
                val outW = ((cropRight - cropLeft) * sourceBitmap.width).roundToInt().coerceAtLeast(1)
                val outH = ((cropBottom - cropTop) * sourceBitmap.height).roundToInt().coerceAtLeast(1)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val b = detectNonTransparentCropBounds(sourceBitmap)
                                cropLeft = b.left
                                cropTop = b.top
                                cropRight = b.right
                                cropBottom = b.bottom
                            },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Auto-crop", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                        }
                        OutlinedButton(
                            onClick = {
                                cropLeft = 0f
                                cropTop = 0f
                                cropRight = 1f
                                cropBottom = 1f
                            },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = PaperSnapColors.InkPrimary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        }
                    }
                    Text(
                        text = "${outW}×${outH} PNG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PaperSnapColors.InkMuted
                    )
                }

                // Cancel & Confirm actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    Button(
                        onClick = {
                            val cropped = cropTransparentBitmap(sourceBitmap, cropLeft, cropTop, cropRight, cropBottom)
                            onConfirm(cropped)
                        },
                        modifier = Modifier.weight(1.3f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        Text("Confirm", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

private fun detectNonTransparentCropBounds(bitmap: Bitmap, padFraction: Float = 0.04f): NormCropBounds {
    if (bitmap.isRecycled || bitmap.width <= 1 || bitmap.height <= 1) return NormCropBounds()
    val w = bitmap.width
    val h = bitmap.height
    val step = max(1, max(w, h) / 300)
    var minX = w
    var minY = h
    var maxX = -1
    var maxY = -1
    val row = IntArray(w)
    var y = 0
    while (y < h) {
        bitmap.getPixels(row, 0, w, 0, y, w, 1)
        var x = 0
        while (x < w) {
            val alpha = (row[x] ushr 24) and 0xFF
            if (alpha > 12) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
            x += step
        }
        y += step
    }
    if (maxX < minX || maxY < minY) return NormCropBounds()
    val padX = ((maxX - minX).coerceAtLeast(1) * padFraction).coerceAtLeast(step * 2f)
    val padY = ((maxY - minY).coerceAtLeast(1) * padFraction).coerceAtLeast(step * 2f)
    val left = ((minX - padX) / w).coerceIn(0f, 1f - MIN_CROP_SPAN)
    val top = ((minY - padY) / h).coerceIn(0f, 1f - MIN_CROP_SPAN)
    val right = ((maxX + padX) / w).coerceIn(left + MIN_CROP_SPAN, 1f)
    val bottom = ((maxY + padY) / h).coerceIn(top + MIN_CROP_SPAN, 1f)
    return NormCropBounds(left, top, right, bottom)
}

private fun cropTransparentBitmap(
    source: Bitmap,
    leftNorm: Float,
    topNorm: Float,
    rightNorm: Float,
    bottomNorm: Float
): Bitmap {
    val srcW = source.width.coerceAtLeast(1)
    val srcH = source.height.coerceAtLeast(1)
    val l = (min(leftNorm, rightNorm) * srcW).roundToInt().coerceIn(0, srcW - 1)
    val t = (min(topNorm, bottomNorm) * srcH).roundToInt().coerceIn(0, srcH - 1)
    val r = (max(leftNorm, rightNorm) * srcW).roundToInt().coerceIn(l + 1, srcW)
    val b = (max(topNorm, bottomNorm) * srcH).roundToInt().coerceIn(t + 1, srcH)
    val outW = (r - l).coerceAtLeast(1)
    val outH = (b - t).coerceAtLeast(1)
    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    out.eraseColor(AndroidColor.TRANSPARENT)
    AndroidCanvas(out).drawBitmap(source, AndroidRect(l, t, r, b), AndroidRect(0, 0, outW, outH), null)
    return out
}

/**
 * Renders a drawn vector [SavedSignature] onto a transparent ARGB_8888 Bitmap so it can be
 * cropped with [SignatureImageCropModal] and saved as a transparent PNG.
 */
internal fun renderDrawnSignatureToTransparentBitmap(
    sig: SavedSignature,
    width: Int = 1000,
    height: Int = 460
): Bitmap {
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    out.eraseColor(AndroidColor.TRANSPARENT)
    val canvas = AndroidCanvas(out)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = sig.colorArgb.toInt()
        style = AndroidPaint.Style.STROKE
        strokeWidth = 10f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    val path = AndroidPath()
    sig.strokes.forEach { st ->
        if (st.size < 2) return@forEach
        path.reset()
        path.moveTo(st[0].x * width, st[0].y * height)
        for (i in 1 until st.size) {
            path.lineTo(st[i].x * width, st[i].y * height)
        }
        canvas.drawPath(path, paint)
    }
    return out
}
