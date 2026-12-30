package com.papersnap.studio.core

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure-Kotlin fine tilt (deskew) estimator using horizontal ink projection-profile variance.
 * Scans angles in [-12°, +12°] so slightly tilted scans snap upright cleanly.
 */
object DeskewEstimator {

    /**
     * Returns the correction angle in degrees to rotate the image clockwise so horizontal
     * text lines level out. Returns `0f` if the page is already straight (`|angle| < 0.7°`)
     * or has too little text contrast to estimate reliably.
     */
    fun estimateCorrectionAngleDeg(
        pixels: IntArray,
        width: Int,
        height: Int
    ): Float {
        if (width < 40 || height < 40 || pixels.size < width * height) return 0f

        // Downsample onto a binary ink map (~160px longest side) for instant mobile computation.
        val longest = maxOf(width, height)
        val scale = if (longest > 160) 160f / longest else 1f
        val sw = (width * scale).roundToInt().coerceAtLeast(32)
        val sh = (height * scale).roundToInt().coerceAtLeast(32)

        val luma = IntArray(sw * sh)
        var sum = 0L
        for (sy in 0 until sh) {
            val oy = (sy * height / sh).coerceAtMost(height - 1)
            val rowOff = oy * width
            for (sx in 0 until sw) {
                val ox = (sx * width / sw).coerceAtMost(width - 1)
                val c = pixels[rowOff + ox]
                val lum = (((c ushr 16) and 0xFF) * 77 + ((c ushr 8) and 0xFF) * 150 + (c and 0xFF) * 29) ushr 8
                luma[sy * sw + sx] = lum
                sum += lum
            }
        }
        val mean = (sum / (sw * sh)).toInt()
        val inkThresh = (mean - 28).coerceIn(30, 210)

        val inkX = ArrayList<Int>(sw * sh / 6)
        val inkY = ArrayList<Int>(sw * sh / 6)
        val marginX = (sw * 0.08f).toInt()
        val marginY = (sh * 0.08f).toInt()
        for (y in marginY until sh - marginY) {
            val row = y * sw
            for (x in marginX until sw - marginX) {
                if (luma[row + x] < inkThresh) {
                    inkX.add(x - sw / 2)
                    inkY.add(y - sh / 2)
                }
            }
        }
        if (inkX.size < 80) return 0f

        val cx = sh / 2
        val bins = IntArray(sh + 8)

        fun scoreAngle(deg: Float): Double {
            bins.fill(0)
            val rad = Math.toRadians(deg.toDouble())
            val s = sin(rad)
            val c = cos(rad)
            for (i in inkX.indices) {
                val ry = (inkX[i] * s + inkY[i] * c).roundToInt() + cx
                if (ry in bins.indices) bins[ry]++
            }
            var energy = 0.0
            for (i in 1 until bins.size) {
                val diff = (bins[i] - bins[i - 1]).toDouble()
                energy += diff * diff
            }
            return energy
        }

        // Coarse sweep: -12° to +12° in 1.5° increments
        var bestAngle = 0f
        var bestScore = scoreAngle(0f)
        val zeroScore = bestScore

        var a = -12f
        while (a <= 12.01f) {
            val sc = scoreAngle(a)
            if (sc > bestScore) {
                bestScore = sc
                bestAngle = a
            }
            a += 1.5f
        }

        // Fine sweep around coarse peak: ±1.5° in 0.5° increments
        var f = (bestAngle - 1.5f).coerceAtLeast(-14f)
        val fEnd = (bestAngle + 1.5f).coerceAtMost(14f)
        while (f <= fEnd + 0.01f) {
            val sc = scoreAngle(f)
            if (sc > bestScore) {
                bestScore = sc
                bestAngle = f
            }
            f += 0.5f
        }

        // Only apply when tilt is meaningful and clearly improves horizontal alignment energy
        if (kotlin.math.abs(bestAngle) < 0.7f || bestScore < zeroScore * 1.06) return 0f
        return bestAngle
    }
}
