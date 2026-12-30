package com.papersnap.studio.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.papersnap.studio.core.RubberStampSpec
import com.papersnap.studio.core.StampShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders crisp transparent-background PNG bitmaps for custom Circle, Square, and
 * Double-Border office rubber stamps / seals.
 */
object StampBitmapGenerator {

    fun generate(spec: RubberStampSpec, dateOverride: String? = null): Bitmap {
        val isWide = spec.shape == StampShape.DOUBLE_RECT
        val width = if (isWide) 680 else 560
        val height = if (isWide) 320 else 560
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val colorInt = spec.colorArgb.toInt()
        val dateText = dateOverride ?: SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorInt
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val cx = width * 0.5f
        val cy = height * 0.5f

        when (spec.shape) {
            StampShape.CIRCLE -> {
                val outerR = width * 0.44f
                val innerR = width * 0.305f
                strokePaint.strokeWidth = 11f
                canvas.drawCircle(cx, cy, outerR, strokePaint)
                strokePaint.strokeWidth = 4.5f
                canvas.drawCircle(cx, cy, outerR - 14f, strokePaint)
                strokePaint.strokeWidth = 5f
                canvas.drawCircle(cx, cy, innerR, strokePaint)

                // Top arc text
                val topStr = spec.topText.trim().uppercase(Locale.getDefault())
                if (topStr.isNotEmpty()) {
                    val arcR = (outerR - 14f + innerR) * 0.5f - 4f
                    val arcOval = RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
                    val topPath = Path().apply { addArc(arcOval, 195f, 150f) }
                    textPaint.textSize = fitTextSize(topStr, textPaint, arcR * 2.15f, 32f)
                    textPaint.letterSpacing = 0.08f
                    canvas.drawTextOnPath(topStr, topPath, 0f, 11f, textPaint)
                }

                // Bottom arc text (drawn upright left-to-right along lower semicircle)
                val botStr = spec.bottomText.trim().uppercase(Locale.getDefault())
                if (botStr.isNotEmpty()) {
                    val arcR = (outerR - 14f + innerR) * 0.5f + 12f
                    val arcOval = RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR)
                    val botPath = Path().apply { addArc(arcOval, 165f, -150f) }
                    textPaint.textSize = fitTextSize(botStr, textPaint, arcR * 2.15f, 28f)
                    textPaint.letterSpacing = 0.08f
                    canvas.drawTextOnPath(botStr, botPath, 0f, 0f, textPaint)
                }

                textPaint.letterSpacing = 0.03f
                drawCenterBlock(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    maxW = innerR * 1.72f,
                    mainText = spec.centerText.trim().uppercase(Locale.getDefault()),
                    subText = if (spec.includeDate) dateText else "",
                    paint = textPaint,
                    baseSize = 46f
                )
            }

            StampShape.SQUARE -> {
                val pad = 34f
                val outer = RectF(pad, pad, width - pad, height - pad)
                val inner = RectF(pad + 18f, pad + 18f, width - pad - 18f, height - pad - 18f)
                strokePaint.strokeWidth = 11f
                canvas.drawRoundRect(outer, 28f, 28f, strokePaint)
                strokePaint.strokeWidth = 4.5f
                canvas.drawRoundRect(inner, 20f, 20f, strokePaint)

                val topStr = spec.topText.trim().uppercase(Locale.getDefault())
                val botStr = spec.bottomText.trim().uppercase(Locale.getDefault())
                if (topStr.isNotEmpty()) {
                    textPaint.textSize = fitTextSize(topStr, textPaint, width * 0.72f, 32f)
                    canvas.drawText(topStr, cx, inner.top + 66f, textPaint)
                }
                strokePaint.strokeWidth = 3f
                canvas.drawLine(inner.left + 28f, cy - 82f, inner.right - 28f, cy - 82f, strokePaint)
                canvas.drawLine(inner.left + 28f, cy + 82f, inner.right - 28f, cy + 82f, strokePaint)

                drawCenterBlock(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    maxW = width * 0.74f,
                    mainText = spec.centerText.trim().uppercase(Locale.getDefault()),
                    subText = if (spec.includeDate) dateText else "",
                    paint = textPaint,
                    baseSize = 54f
                )
                if (botStr.isNotEmpty()) {
                    textPaint.textSize = fitTextSize(botStr, textPaint, width * 0.72f, 28f)
                    canvas.drawText(botStr, cx, inner.bottom - 42f, textPaint)
                }
            }

            StampShape.DOUBLE_RECT -> {
                val pad = 22f
                val outer = RectF(pad, pad, width - pad, height - pad)
                val inner = RectF(pad + 15f, pad + 15f, width - pad - 15f, height - pad - 15f)
                strokePaint.strokeWidth = 10f
                canvas.drawRoundRect(outer, 20f, 20f, strokePaint)
                strokePaint.strokeWidth = 4f
                canvas.drawRoundRect(inner, 14f, 14f, strokePaint)

                val topStr = spec.topText.trim().uppercase(Locale.getDefault())
                val botStr = spec.bottomText.trim().uppercase(Locale.getDefault())
                if (topStr.isNotEmpty()) {
                    textPaint.textSize = fitTextSize(topStr, textPaint, width * 0.80f, 28f)
                    canvas.drawText(topStr, cx, inner.top + 46f, textPaint)
                }
                drawCenterBlock(
                    canvas = canvas,
                    cx = cx,
                    cy = cy + (if (topStr.isNotEmpty()) 4f else 0f) - (if (botStr.isNotEmpty()) 6f else 0f),
                    maxW = width * 0.82f,
                    mainText = spec.centerText.trim().uppercase(Locale.getDefault()),
                    subText = if (spec.includeDate) dateText else "",
                    paint = textPaint,
                    baseSize = 62f
                )
                if (botStr.isNotEmpty()) {
                    textPaint.textSize = fitTextSize(botStr, textPaint, width * 0.80f, 24f)
                    canvas.drawText(botStr, cx, inner.bottom - 24f, textPaint)
                }
            }
        }
        return bmp
    }

    private fun drawCenterBlock(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        maxW: Float,
        mainText: String,
        subText: String,
        paint: Paint,
        baseSize: Float
    ) {
        if (mainText.isNotEmpty()) {
            paint.textSize = fitTextSize(mainText, paint, maxW, baseSize)
            val yOff = if (subText.isNotEmpty()) -10f else 16f
            canvas.drawText(mainText, cx, cy + yOff, paint)
        }
        if (subText.isNotEmpty()) {
            paint.textSize = fitTextSize(subText, paint, maxW * 0.9f, 27f)
            val yPos = if (mainText.isNotEmpty()) cy + 38f else cy + 12f
            canvas.drawText(subText, cx, yPos, paint)
        }
    }

    private fun fitTextSize(text: String, paint: Paint, maxWidth: Float, startSize: Float): Float {
        var size = startSize
        paint.textSize = size
        val measured = paint.measureText(text)
        if (measured > maxWidth && measured > 1f) {
            size = (size * (maxWidth / measured)).coerceAtLeast(14f)
        }
        return size
    }
}
