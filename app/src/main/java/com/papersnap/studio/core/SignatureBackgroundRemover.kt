package com.papersnap.studio.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SignatureInkColor(val label: String, val argb: Long?) {
    ORIGINAL("Original", null),
    BLUE("Blue Pen", 0xFF0F2C59L),
    BLACK("Black Ink", 0xFF111827L),
    TEAL("Teal", 0xFF146B57L),
    RED("Stamp Red", 0xFFB42318L)
}

data class SignatureCleanResult(
    val pixels: IntArray,
    val width: Int,
    val height: Int,
    val isEmpty: Boolean
)

/**
 * Pure-Kotlin background remover for photographed or uploaded signatures.
 * Uses a smoothed local paper-luminance grid to strip uneven shadows and off-white paper
 * while preserving anti-aliased colored or dark ink strokes, then auto-crops blank margins.
 */
object SignatureBackgroundRemover {

    fun removeBackground(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: Int = 55,
        inkColorArgb: Long? = null
    ): SignatureCleanResult {
        if (width <= 0 || height <= 0 || pixels.size < width * height) {
            return SignatureCleanResult(IntArray(0), 0, 0, isEmpty = true)
        }
        val cleanSens = sensitivity.coerceIn(0, 100)

        // Compute per-pixel luminance and global high-percentile paper reference.
        val lum = FloatArray(width * height)
        val hist = IntArray(256)
        var opaqueCount = 0
        for (i in 0 until width * height) {
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            if (a < 16) {
                lum[i] = 255f
                continue
            }
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val l = 0.299f * r + 0.587f * g + 0.114f * b
            lum[i] = l
            hist[l.roundToInt().coerceIn(0, 255)]++
            opaqueCount++
        }

        if (opaqueCount == 0) {
            return SignatureCleanResult(IntArray(0), 0, 0, isEmpty = true)
        }

        val globalBg = percentileFromHist(hist, opaqueCount, 0.80f).coerceAtLeast(110f)
        val minCellBg = (globalBg * 0.60f).coerceAtLeast(85f)

        // Build coarse local background brightness grid to handle uneven shadows on paper.
        val gridCols = width.coerceIn(1, 16)
        val gridRows = height.coerceIn(1, 12)
        val cellBg = FloatArray(gridCols * gridRows)
        val cellSamples = ArrayList<Float>()
        for (gy in 0 until gridRows) {
            val y0 = (gy * height) / gridRows
            val y1 = (((gy + 1) * height) / gridRows).coerceAtLeast(y0 + 1).coerceAtMost(height)
            for (gx in 0 until gridCols) {
                val x0 = (gx * width) / gridCols
                val x1 = (((gx + 1) * width) / gridCols).coerceAtLeast(x0 + 1).coerceAtMost(width)
                cellSamples.clear()
                val stepY = ((y1 - y0) / 8).coerceAtLeast(1)
                val stepX = ((x1 - x0) / 8).coerceAtLeast(1)
                var y = y0
                while (y < y1) {
                    val row = y * width
                    var x = x0
                    while (x < x1) {
                        val a = (pixels[row + x] ushr 24) and 0xFF
                        if (a >= 16) {
                            cellSamples.add(lum[row + x])
                        }
                        x += stepX
                    }
                    y += stepY
                }
                val est = if (cellSamples.isEmpty()) {
                    globalBg
                } else {
                    cellSamples.sort()
                    val idx = ((cellSamples.size - 1) * 0.85f).roundToInt().coerceIn(0, cellSamples.lastIndex)
                    max(cellSamples[idx], minCellBg)
                }
                cellBg[gy * gridCols + gx] = est
            }
        }

        // Smooth grid once with 3x3 box filter to prevent cell seam artifacts.
        val smoothBg = FloatArray(gridCols * gridRows)
        for (gy in 0 until gridRows) {
            for (gx in 0 until gridCols) {
                var sum = 0f
                var cnt = 0
                for (dy in -1..1) {
                    val ny = gy + dy
                    if (ny !in 0 until gridRows) continue
                    for (dx in -1..1) {
                        val nx = gx + dx
                        if (nx !in 0 until gridCols) continue
                        sum += cellBg[ny * gridCols + nx]
                        cnt++
                    }
                }
                smoothBg[gy * gridCols + gx] = if (cnt > 0) sum / cnt else globalBg
            }
        }

        val lowCut = 10f + cleanSens * 0.65f
        val rampWidth = 46f
        val forceR = inkColorArgb?.let { ((it ushr 16) and 0xFF).toInt() } ?: 0
        val forceG = inkColorArgb?.let { ((it ushr 8) and 0xFF).toInt() } ?: 0
        val forceB = inkColorArgb?.let { (it and 0xFF).toInt() } ?: 0

        val out = IntArray(width * height)
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1

        for (y in 0 until height) {
            val gyF = if (gridRows == 1) 0f else (y.toFloat() / (height - 1).coerceAtLeast(1)) * (gridRows - 1)
            val gy0 = gyF.toInt().coerceIn(0, gridRows - 1)
            val gy1 = (gy0 + 1).coerceAtMost(gridRows - 1)
            val wy = gyF - gy0
            val row = y * width

            for (x in 0 until width) {
                val c = pixels[row + x]
                val srcA = (c ushr 24) and 0xFF
                if (srcA < 16) {
                    out[row + x] = 0
                    continue
                }

                val gxF = if (gridCols == 1) 0f else (x.toFloat() / (width - 1).coerceAtLeast(1)) * (gridCols - 1)
                val gx0 = gxF.toInt().coerceIn(0, gridCols - 1)
                val gx1 = (gx0 + 1).coerceAtMost(gridCols - 1)
                val wx = gxF - gx0

                val bgTop = smoothBg[gy0 * gridCols + gx0] * (1f - wx) + smoothBg[gy0 * gridCols + gx1] * wx
                val bgBot = smoothBg[gy1 * gridCols + gx0] * (1f - wx) + smoothBg[gy1 * gridCols + gx1] * wx
                val localBg = bgTop * (1f - wy) + bgBot * wy

                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val chroma = (maxCh - minCh).toFloat()

                val darkness = (localBg - lum[row + x]).coerceAtLeast(0f) + chroma * 0.45f
                val alphaNorm = ((darkness - lowCut) / rampWidth).coerceIn(0f, 1f)
                val finalA = (alphaNorm * (srcA / 255f) * 255f).roundToInt().coerceIn(0, 255)
                if (finalA < 8) {
                    out[row + x] = 0
                    continue
                }

                val outRgb = if (inkColorArgb != null) {
                    (forceR shl 16) or (forceG shl 8) or forceB
                } else {
                    // Gently deepen original pen color relative to local paper brightness.
                    val scale = if (localBg > 40f) (255f / localBg).coerceIn(1f, 1.45f) else 1f
                    val nr = ((r * scale) * 0.88f).roundToInt().coerceIn(0, 255)
                    val ng = ((g * scale) * 0.88f).roundToInt().coerceIn(0, 255)
                    val nb = ((b * scale) * 0.88f).roundToInt().coerceIn(0, 255)
                    (nr shl 16) or (ng shl 8) or nb
                }
                out[row + x] = (finalA shl 24) or outRgb

                if (finalA >= 32) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            return SignatureCleanResult(IntArray(0), 0, 0, isEmpty = true)
        }

        val rawCropW = maxX - minX + 1
        val rawCropH = maxY - minY + 1
        val pad = max(4, (min(rawCropW, rawCropH) * 0.08f).roundToInt())
        val cx0 = (minX - pad).coerceAtLeast(0)
        val cy0 = (minY - pad).coerceAtLeast(0)
        val cx1 = (maxX + pad).coerceAtMost(width - 1)
        val cy1 = (maxY + pad).coerceAtMost(height - 1)
        val cropW = cx1 - cx0 + 1
        val cropH = cy1 - cy0 + 1

        val cropped = IntArray(cropW * cropH)
        for (y in 0 until cropH) {
            System.arraycopy(out, (cy0 + y) * width + cx0, cropped, y * cropW, cropW)
        }
        return SignatureCleanResult(cropped, cropW, cropH, isEmpty = false)
    }

    private fun percentileFromHist(hist: IntArray, total: Int, p: Float): Float {
        val target = (total * p).roundToInt().coerceIn(1, total)
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= target) return i.toFloat()
        }
        return 245f
    }
}
