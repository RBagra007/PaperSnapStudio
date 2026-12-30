package com.papersnap.studio.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.papersnap.studio.core.AnnotationType
import com.papersnap.studio.core.PageAnnotation
import com.papersnap.studio.core.SavedSignature
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders non-destructive [PageAnnotation] markup (pen, highlighter, whiteout eraser,
 * black/blurred redaction for Aadhaar/PAN privacy, reusable e-signatures, stamps/notes)
 * and optional watermarks onto a Bitmap for preview and PDF/image export.
 */
object AnnotationRenderer {

    fun drawAnnotations(
        target: Bitmap,
        annotations: List<PageAnnotation>,
        signatures: Map<String, SavedSignature>,
        signatureBitmaps: Map<String, Bitmap> = emptyMap()
    ) {
        if (annotations.isEmpty()) return
        val w = target.width.toFloat()
        val h = target.height.toFloat()
        val canvas = Canvas(target)
        val minDim = min(w, h)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val path = Path()

        for (ann in annotations) {
            when (ann.type) {
                AnnotationType.PEN,
                AnnotationType.HIGHLIGHT,
                AnnotationType.ERASER -> {
                    if (ann.points.size < 2) continue
                    path.reset()
                    path.moveTo(ann.points[0].x * w, ann.points[0].y * h)
                    for (i in 1 until ann.points.size) {
                        path.lineTo(ann.points[i].x * w, ann.points[i].y * h)
                    }
                    strokePaint.color = if (ann.type == AnnotationType.ERASER) {
                        val c = ann.colorArgb.toInt()
                        if ((c ushr 24) == 0 || c == 0xFF102B27.toInt()) Color.WHITE else c
                    } else {
                        ann.colorArgb.toInt()
                    }
                    strokePaint.alpha = when (ann.type) {
                        AnnotationType.HIGHLIGHT -> (ann.alpha.coerceIn(0.18f, 0.45f) * 255).roundToInt()
                        AnnotationType.ERASER -> 255
                        else -> (ann.alpha * 255).roundToInt().coerceIn(20, 255)
                    }
                    strokePaint.strokeWidth = (ann.strokeWidthNorm * minDim).coerceAtLeast(2f)
                    canvas.drawPath(path, strokePaint)
                }

                AnnotationType.REDACT_BLACK -> {
                    val l = min(ann.left, ann.right) * w
                    val t = min(ann.top, ann.bottom) * h
                    val r = max(ann.left, ann.right) * w
                    val b = max(ann.top, ann.bottom) * h
                    fillPaint.color = Color.BLACK
                    fillPaint.alpha = 255
                    canvas.drawRect(l, t, r, b, fillPaint)
                }

                AnnotationType.REDACT_BLUR -> {
                    pixelateRegion(
                        target = target,
                        leftPx = (min(ann.left, ann.right) * w).roundToInt(),
                        topPx = (min(ann.top, ann.bottom) * h).roundToInt(),
                        rightPx = (max(ann.left, ann.right) * w).roundToInt(),
                        bottomPx = (max(ann.top, ann.bottom) * h).roundToInt()
                    )
                }

                AnnotationType.SIGNATURE -> {
                    val sig = ann.signatureId?.let { signatures[it] } ?: continue
                    val l = min(ann.left, ann.right) * w
                    val t = min(ann.top, ann.bottom) * h
                    val bw = (max(ann.left, ann.right) * w - l).coerceAtLeast(8f)
                    val bh = (max(ann.top, ann.bottom) * h - t).coerceAtLeast(8f)
                    val sigBmp = sig.imageFileName?.let { signatureBitmaps[sig.id] }
                    if (sigBmp != null && !sigBmp.isRecycled) {
                        val srcAspect = sigBmp.width.toFloat() / sigBmp.height.coerceAtLeast(1).toFloat()
                        val boxAspect = bw / bh
                        val drawW = if (boxAspect > srcAspect) bh * srcAspect else bw
                        val drawH = if (boxAspect > srcAspect) bh else bw / srcAspect
                        val dx = l + (bw - drawW) * 0.5f
                        val dy = t + (bh - drawH) * 0.5f
                        canvas.drawBitmap(sigBmp, null, RectF(dx, dy, dx + drawW, dy + drawH), bitmapPaint)
                    } else {
                        strokePaint.color = sig.colorArgb.toInt()
                        strokePaint.alpha = 255
                        strokePaint.strokeWidth = (min(bw, bh) * 0.048f).coerceIn(2f, 10f)
                        for (rawStroke in sig.strokes) {
                            val stroke = com.papersnap.studio.core.SignatureSmoothing.smoothStroke(rawStroke)
                            if (stroke.size < 2) continue
                            path.reset()
                            path.moveTo(l + stroke[0].x * bw, t + stroke[0].y * bh)
                            for (i in 1 until stroke.size) {
                                path.lineTo(l + stroke[i].x * bw, t + stroke[i].y * bh)
                            }
                            canvas.drawPath(path, strokePaint)
                        }
                    }
                }

                AnnotationType.TEXT_STAMP -> {
                    val label = ann.text.trim()
                    if (label.isEmpty()) continue
                    val l = min(ann.left, ann.right) * w
                    val t = min(ann.top, ann.bottom) * h
                    val r = max(ann.left, ann.right) * w
                    val b = max(ann.top, ann.bottom) * h
                    val boxW = (r - l).coerceAtLeast(minDim * 0.14f)
                    val boxH = (b - t).coerceAtLeast(minDim * 0.055f)
                    val cx = l + boxW * 0.5f
                    val cy = t + boxH * 0.5f
                    val colorInt = ann.colorArgb.toInt()

                    // Clean bordered stamp look unless transparent background is chosen
                    if (!ann.transparentBg) {
                        fillPaint.color = Color.WHITE
                        fillPaint.alpha = 185
                        canvas.drawRoundRect(RectF(l, t, l + boxW, t + boxH), 8f, 8f, fillPaint)
                        strokePaint.color = colorInt
                        strokePaint.alpha = 230
                        strokePaint.strokeWidth = (minDim * 0.0045f).coerceIn(2f, 6f)
                        canvas.drawRoundRect(RectF(l, t, l + boxW, t + boxH), 8f, 8f, strokePaint)
                    }

                    val lines = label.lines().map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(label) }
                    textPaint.color = colorInt
                    textPaint.alpha = 240
                    val maxLineHeight = (boxH * 0.78f / lines.size).coerceAtLeast(10f)
                    var targetTextSize = min(maxLineHeight * 0.78f, minDim * 0.07f).coerceAtLeast(12f)
                    textPaint.textSize = targetTextSize
                    val widest = lines.maxOfOrNull { textPaint.measureText(it) } ?: 1f
                    if (widest > boxW * 0.88f && widest > 1f) {
                        targetTextSize *= (boxW * 0.88f / widest)
                        textPaint.textSize = targetTextSize
                    }
                    val fm = textPaint.fontMetrics
                    val lineStep = fm.descent - fm.ascent
                    val totalH = lineStep * lines.size
                    var y = cy - totalH * 0.5f - fm.ascent
                    for (line in lines) {
                        canvas.drawText(line, cx, y, textPaint)
                        y += lineStep
                    }
                }
            }
        }
    }

    /** Renders text or transparent logo/stamp watermarks with configurable position, opacity, and angle. */
    fun drawWatermark(
        target: Bitmap,
        watermarkText: String,
        logoBitmap: Bitmap? = null,
        position: com.papersnap.studio.core.WatermarkPosition = com.papersnap.studio.core.WatermarkPosition.DIAGONAL,
        opacity: Float = 0.25f,
        angleDeg: Float = -32f
    ) {
        val text = watermarkText.trim()
        val hasLogo = logoBitmap != null && !logoBitmap.isRecycled
        if (text.isEmpty() && !hasLogo) return

        val canvas = Canvas(target)
        val w = target.width.toFloat()
        val h = target.height.toFloat()
        val alphaInt = (opacity.coerceIn(0.06f, 0.85f) * 255f).roundToInt()

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, 24, 52, 44)
            textSize = (min(w, h) * 0.068f).coerceIn(20f, 108f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }

        fun drawLogoAt(cx: Float, cy: Float, maxSize: Float, rot: Float) {
            val bmp = logoBitmap ?: return
            val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
            val dw = if (aspect >= 1f) maxSize else maxSize * aspect
            val dh = if (aspect >= 1f) maxSize / aspect else maxSize
            canvas.save()
            canvas.rotate(rot, cx, cy)
            canvas.drawBitmap(bmp, null, RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f), logoPaint)
            canvas.restore()
        }

        when (position) {
            com.papersnap.studio.core.WatermarkPosition.TILED -> {
                canvas.save()
                canvas.rotate(angleDeg, w / 2f, h / 2f)
                val stepY = (min(w, h) * 0.24f).coerceAtLeast(130f)
                val stepX = (min(w, h) * 0.42f).coerceAtLeast(190f)
                var y = -h * 0.35f
                while (y < h * 1.35f) {
                    var x = -w * 0.25f
                    while (x < w * 1.25f) {
                        if (hasLogo) drawLogoAt(x, y, min(w, h) * 0.14f, 0f)
                        if (text.isNotEmpty()) canvas.drawText(text, x, y + if (hasLogo) min(w, h) * 0.09f else 0f, textPaint)
                        x += stepX
                    }
                    y += stepY
                }
                canvas.restore()
            }
            com.papersnap.studio.core.WatermarkPosition.DIAGONAL -> {
                canvas.save()
                canvas.rotate(angleDeg, w / 2f, h / 2f)
                if (hasLogo) drawLogoAt(w / 2f, h / 2f, min(w, h) * 0.34f, 0f)
                if (text.isNotEmpty()) {
                    val stepY = (textPaint.textSize * 4.2f).coerceAtLeast(120f)
                    var y = -h * 0.20f
                    while (y < h * 1.20f) {
                        canvas.drawText(text, w / 2f, y, textPaint)
                        y += stepY
                    }
                }
                canvas.restore()
            }
            com.papersnap.studio.core.WatermarkPosition.CENTER -> {
                if (hasLogo) drawLogoAt(w / 2f, h / 2f, min(w, h) * 0.36f, angleDeg)
                if (text.isNotEmpty()) {
                    canvas.save()
                    canvas.rotate(angleDeg, w / 2f, h / 2f)
                    canvas.drawText(text, w / 2f, h / 2f + if (hasLogo) min(w, h) * 0.22f else 0f, textPaint)
                    canvas.restore()
                }
            }
            com.papersnap.studio.core.WatermarkPosition.TOP_RIGHT,
            com.papersnap.studio.core.WatermarkPosition.BOTTOM_RIGHT -> {
                val smallSize = min(w, h) * 0.16f
                val cx = w - smallSize * 0.72f - w * 0.04f
                val cy = if (position == com.papersnap.studio.core.WatermarkPosition.TOP_RIGHT) {
                    smallSize * 0.72f + h * 0.04f
                } else {
                    h - smallSize * 0.72f - h * 0.04f
                }
                textPaint.textSize = (min(w, h) * 0.036f).coerceIn(14f, 44f)
                if (hasLogo) drawLogoAt(cx, cy, smallSize, 0f)
                if (text.isNotEmpty()) canvas.drawText(text, cx, cy + if (hasLogo) smallSize * 0.65f else 0f, textPaint)
            }
        }
    }

    private fun pixelateRegion(target: Bitmap, leftPx: Int, topPx: Int, rightPx: Int, bottomPx: Int) {
        val l = leftPx.coerceIn(0, target.width - 1)
        val t = topPx.coerceIn(0, target.height - 1)
        val r = rightPx.coerceIn(l + 1, target.width)
        val b = bottomPx.coerceIn(t + 1, target.height)
        val rw = r - l
        val rh = b - t
        val block = (min(target.width, target.height) / 48).coerceIn(8, 28)
        val pixels = IntArray(rw * rh)
        target.getPixels(pixels, 0, rw, l, t, rw, rh)
        var by = 0
        while (by < rh) {
            val byEnd = min(rh, by + block)
            var bx = 0
            while (bx < rw) {
                val bxEnd = min(rw, bx + block)
                var rs = 0L; var gs = 0L; var bs = 0L; var cnt = 0L
                for (y in by until byEnd) {
                    val row = y * rw
                    for (x in bx until bxEnd) {
                        val c = pixels[row + x]
                        rs += (c ushr 16) and 0xFF
                        gs += (c ushr 8) and 0xFF
                        bs += c and 0xFF
                        cnt++
                    }
                }
                val avg = if (cnt > 0L) {
                    Color.rgb((rs / cnt).toInt(), (gs / cnt).toInt(), (bs / cnt).toInt())
                } else {
                    Color.GRAY
                }
                for (y in by until byEnd) {
                    val row = y * rw
                    for (x in bx until bxEnd) {
                        pixels[row + x] = avg
                    }
                }
                bx += block
            }
            by += block
        }
        target.setPixels(pixels, 0, rw, l, t, rw, rh)
    }

    /**
     * Inverts light paper pages into a comfortable dark-slate night-reading palette
     * (`#14191D` background with soft `#E8EEF2` ink) to reduce eye strain & OLED power.
     */
    fun invertForDarkReading(target: Bitmap) {
        val w = target.width
        val h = target.height
        val pixels = IntArray(w * h)
        target.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            // Invert with gentle contrast curve mapped into [20..236]
            val ir = 20 + ((255 - r) * 216) / 255
            val ig = 25 + ((255 - g) * 211) / 255
            val ib = 29 + ((255 - b) * 207) / 255
            pixels[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
        }
        target.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}
