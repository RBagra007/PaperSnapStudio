package com.papersnap.studio.core

import kotlin.math.roundToInt

/**
 * Pure-Kotlin automatic white-balance and cast removal using a gentle gray-world +
 * top-percentile bright-paper reference blend. Neutralizes yellow indoor bulbs,
 * fluorescent green tints, and cool evening shadows on scanned documents.
 */
object AutoWhiteBalanceProcessor {

    fun applyWhiteBalancePixels(pixels: IntArray, width: Int, height: Int): IntArray {
        val total = width * height
        if (total == 0 || pixels.size < total) return pixels

        val step = if (total > 200_000) 4 else if (total > 50_000) 2 else 1
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var hiR = 0L
        var hiG = 0L
        var hiB = 0L
        var count = 0
        var hiCount = 0

        var i = 0
        while (i < total) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 77 + g * 150 + b * 29) ushr 8
            sumR += r
            sumG += g
            sumB += b
            count++
            if (lum >= 185) {
                hiR += r
                hiG += g
                hiB += b
                hiCount++
            }
            i += step
        }
        if (count == 0) return pixels

        // Prefer bright neutral paper samples when enough exist, else fall back to gray-world mean.
        val refR: Float
        val refG: Float
        val refB: Float
        if (hiCount >= (count * 0.08f).toInt().coerceAtLeast(16)) {
            refR = hiR.toFloat() / hiCount
            refG = hiG.toFloat() / hiCount
            refB = hiB.toFloat() / hiCount
        } else {
            refR = sumR.toFloat() / count
            refG = sumG.toFloat() / count
            refB = sumB.toFloat() / count
        }

        val target = (refR + refG + refB) / 3f
        if (target < 15f) return pixels

        val gainR = (target / refR.coerceAtLeast(1f)).coerceIn(0.76f, 1.34f)
        val gainG = (target / refG.coerceAtLeast(1f)).coerceIn(0.76f, 1.34f)
        val gainB = (target / refB.coerceAtLeast(1f)).coerceIn(0.76f, 1.34f)

        // Blend gently if image is already close to neutral so natural colors stay intact.
        val out = IntArray(total)
        for (idx in 0 until total) {
            val c = pixels[idx]
            val a = c and 0xFF000000.toInt()
            val r = (((c ushr 16) and 0xFF) * gainR).roundToInt().coerceIn(0, 255)
            val g = (((c ushr 8) and 0xFF) * gainG).roundToInt().coerceIn(0, 255)
            val b = ((c and 0xFF) * gainB).roundToInt().coerceIn(0, 255)
            out[idx] = a or (r shl 16) or (g shl 8) or b
        }
        return out
    }
}
