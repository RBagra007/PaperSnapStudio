package com.papersnap.studio.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure-Kotlin page restoration helpers:
 * 1) Auto finger/thumb removal along left and right scan margins using YCbCr skin detection.
 * 2) Curved book-page baseline dewarping using vertical strip luminance projection alignment.
 */
object PageCleanupProcessor {

    /**
     * Detects skin-toned finger blobs protruding inward along the left/right 15% margins
     * and inpaints them smoothly with the page's estimated paper color.
     */
    fun removeBorderFingers(pixels: IntArray, width: Int, height: Int): Pair<IntArray, Int> {
        if (width < 24 || height < 24 || pixels.size < width * height) return pixels to 0
        val out = pixels.copyOf()
        val paperRgb = estimatePaperColor(pixels, width, height)
        val marginX = (width * 0.16).roundToInt().coerceAtLeast(4)
        var replaced = 0

        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (x >= marginX && x < width - marginX) continue
                val argb = pixels[row + x]
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                if (isSkinTone(r, g, b)) {
                    out[row + x] = paperRgb
                    replaced++
                }
            }
        }
        return out to replaced
    }

    /**
     * Estimates curved horizontal text baseline drift near the top/bottom spine of open book
     * pages and gently shifts each vertical column to flatten bowed rows.
     */
    fun dewarpBookCurvature(pixels: IntArray, width: Int, height: Int): IntArray {
        if (width < 48 || height < 48 || pixels.size < width * height) return pixels
        val strips = 12
        val stripW = (width / strips).coerceAtLeast(4)
        val darkYByStrip = DoubleArray(strips)
        var validStrips = 0
        var sumY = 0.0

        for (s in 0 until strips) {
            val x0 = s * stripW
            val x1 = if (s == strips - 1) width else minOf(width, x0 + stripW)
            var weightedY = 0.0
            var totalInk = 0.0
            for (y in (height * 0.08).toInt() until (height * 0.92).toInt()) {
                val row = y * width
                for (x in x0 until x1 step 2) {
                    val p = pixels[row + x]
                    val lum = ((77 * ((p ushr 16) and 0xFF) + 150 * ((p ushr 8) and 0xFF) + 29 * (p and 0xFF)) ushr 8)
                    val ink = (200 - lum).coerceAtLeast(0)
                    if (ink > 45) {
                        weightedY += y * ink
                        totalInk += ink
                    }
                }
            }
            if (totalInk > 200.0) {
                val cy = weightedY / totalInk
                darkYByStrip[s] = cy
                sumY += cy
                validStrips++
            } else {
                darkYByStrip[s] = -1.0
            }
        }

        if (validStrips < 4) return pixels
        val meanY = sumY / validStrips
        val maxAllowedShift = height * 0.06
        val stripOffsets = DoubleArray(strips) { s ->
            if (darkYByStrip[s] < 0.0) 0.0
            else (darkYByStrip[s] - meanY).coerceIn(-maxAllowedShift, maxAllowedShift)
        }
        // Check if curve is actually noticeable before modifying pixels
        val maxAbs = stripOffsets.maxOfOrNull { abs(it) } ?: 0.0
        if (maxAbs < height * 0.008) return pixels

        val paperRgb = estimatePaperColor(pixels, width, height)
        val out = IntArray(width * height) { paperRgb }
        for (x in 0 until width) {
            val pos = (x.toDouble() / width) * (strips - 1)
            val i0 = pos.toInt().coerceIn(0, strips - 1)
            val i1 = (i0 + 1).coerceIn(0, strips - 1)
            val frac = pos - i0
            val shiftY = (stripOffsets[i0] * (1.0 - frac) + stripOffsets[i1] * frac).roundToInt()
            for (y in 0 until height) {
                val srcY = y + shiftY
                if (srcY in 0 until height) {
                    out[y * width + x] = pixels[srcY * width + x]
                }
            }
        }
        return out
    }

    private fun isSkinTone(r: Int, g: Int, b: Int): Boolean {
        if (r < 60 || r < g || g < b - 15) return false
        val y = (0.299 * r + 0.587 * g + 0.114 * b)
        val cb = 128 - 0.168736 * r - 0.331264 * g + 0.5 * b
        val cr = 128 + 0.5 * r - 0.418688 * g - 0.081312 * b
        return y in 45.0..235.0 && cb in 77.0..127.0 && cr in 133.0..176.0
    }

    private fun estimatePaperColor(pixels: IntArray, width: Int, height: Int): Int {
        var rSum = 0L; var gSum = 0L; var bSum = 0L; var count = 0
        val xStart = (width * 0.25).toInt()
        val xEnd = (width * 0.75).toInt()
        val yStart = (height * 0.20).toInt()
        val yEnd = (height * 0.80).toInt()
        val stepX = maxOf(1, (xEnd - xStart) / 20)
        val stepY = maxOf(1, (yEnd - yStart) / 20)
        for (y in yStart until yEnd step stepY) {
            val row = y * width
            for (x in xStart until xEnd step stepX) {
                val p = pixels[row + x]
                val r = (p ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = p and 0xFF
                val lum = (77 * r + 150 * g + 29 * b) ushr 8
                if (lum >= 200) {
                    rSum += r; gSum += g; bSum += b; count++
                }
            }
        }
        return if (count > 0) {
            val r = (rSum / count).toInt().coerceIn(0, 255)
            val g = (gSum / count).toInt().coerceIn(0, 255)
            val b = (bSum / count).toInt().coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        } else {
            0xFFFFFFFF.toInt()
        }
    }
}
