package com.papersnap.studio.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin 4x5 RGBA color matrix math + pixel-level document enhancement
 * filters (`Whitepaper`, `Whiteboard`, adjustable `B&W` threshold, sharpness, and anti-glare).
 */
object ImageFilterMath {

    fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    fun saturationMatrix(sat: Float): FloatArray {
        val r = 0.213f
        val g = 0.715f
        val b = 0.072f
        val inv = 1f - sat
        val r0 = r * inv; val g0 = g * inv; val b0 = b * inv
        return floatArrayOf(
            r0 + sat, g0, b0, 0f, 0f,
            r0, g0 + sat, b0, 0f, 0f,
            r0, g0, b0 + sat, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun contrastMatrix(contrast: Float): FloatArray {
        val t = 127.5f * (1f - contrast)
        return floatArrayOf(
            contrast, 0f, 0f, 0f, t,
            0f, contrast, 0f, 0f, t,
            0f, 0f, contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun brightnessMatrix(brightness: Float): FloatArray = floatArrayOf(
        brightness, 0f, 0f, 0f, 0f,
        0f, brightness, 0f, 0f, 0f,
        0f, 0f, brightness, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    /** Computes 4x5 affine matrix product `post * pre`. */
    fun multiply(post: FloatArray, pre: FloatArray): FloatArray {
        require(post.size == 20 && pre.size == 20)
        val out = FloatArray(20)
        for (row in 0 until 4) {
            val r = row * 5
            for (col in 0 until 4) {
                out[r + col] =
                    post[r + 0] * pre[0 + col] +
                        post[r + 1] * pre[5 + col] +
                        post[r + 2] * pre[10 + col] +
                        post[r + 3] * pre[15 + col]
            }
            out[r + 4] =
                post[r + 0] * pre[4] +
                    post[r + 1] * pre[9] +
                    post[r + 2] * pre[14] +
                    post[r + 3] * pre[19] +
                    post[r + 4]
        }
        return out
    }

    fun buildColorMatrix(
        filter: EnhancementFilter,
        contrastPercent: Int,
        brightnessPercent: Int,
        saturationPercent: Int = 100
    ): FloatArray {
        val base = when (filter) {
            EnhancementFilter.ORIGINAL -> identity()
            EnhancementFilter.WHITEPAPER -> multiply(contrastMatrix(1.18f), saturationMatrix(1.15f))
            EnhancementFilter.WHITEBOARD -> multiply(contrastMatrix(1.28f), saturationMatrix(1.35f))
            EnhancementFilter.GRAY -> saturationMatrix(0f)
            EnhancementFilter.BW -> multiply(contrastMatrix(2f), saturationMatrix(0f))
            EnhancementFilter.COLOR -> saturationMatrix(1.5f)
        }
        val withSat = if (filter == EnhancementFilter.GRAY || filter == EnhancementFilter.BW || saturationPercent == 100) {
            base
        } else {
            multiply(saturationMatrix((saturationPercent / 100f).coerceIn(0f, 2f)), base)
        }
        val withContrast = multiply(contrastMatrix(contrastPercent / 100f), withSat)
        return multiply(brightnessMatrix(brightnessPercent / 100f), withContrast)
    }

    fun applyRgb(matrix: FloatArray, r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
        val nr = (matrix[0] * r + matrix[1] * g + matrix[2] * b + matrix[4]).toInt().coerceIn(0, 255)
        val ng = (matrix[5] * r + matrix[6] * g + matrix[7] * b + matrix[9]).toInt().coerceIn(0, 255)
        val nb = (matrix[10] * r + matrix[11] * g + matrix[12] * b + matrix[14]).toInt().coerceIn(0, 255)
        return Triple(nr, ng, nb)
    }

    /** True when the filter requires pixel-level processing (Whitepaper / Whiteboard / thresholded B&W). */
    fun requiresPixelProcessing(filter: EnhancementFilter): Boolean =
        filter == EnhancementFilter.WHITEPAPER ||
            filter == EnhancementFilter.WHITEBOARD ||
            filter == EnhancementFilter.BW

    /**
     * Applies OSS-DocumentScanner-inspired **Whitepaper** illumination normalization:
     * estimates local background luminance on a coarse tile grid (removing shadows and uneven
     * desk lighting), divides each pixel by the local paper white point, then applies user
     * contrast/brightness adjustments while preserving natural ink colors.
     */
    fun applyWhitepaperPixels(
        src: IntArray,
        width: Int,
        height: Int,
        contrastPercent: Int = 100,
        brightnessPercent: Int = 100,
        whiteboardBoost: Boolean = false
    ): IntArray {
        if (width < 4 || height < 4 || src.isEmpty()) return src.copyOf()
        val cellSize = max(12, min(width, height) / 14)
        val gridW = (width + cellSize - 1) / cellSize
        val gridH = (height + cellSize - 1) / cellSize

        val bgGrid = FloatArray(gridW * gridH)
        for (gy in 0 until gridH) {
            val yStart = gy * cellSize
            val yEnd = min(height, yStart + cellSize)
            for (gx in 0 until gridW) {
                val xStart = gx * cellSize
                val xEnd = min(width, xStart + cellSize)
                var maxLum = 0
                var sumLum = 0.0
                var cnt = 0
                val step = max(1, cellSize / 6)
                var y = yStart
                while (y < yEnd) {
                    val row = y * width
                    var x = xStart
                    while (x < xEnd) {
                        val c = src[row + x]
                        val lum = (77 * ((c ushr 16) and 0xFF) + 150 * ((c ushr 8) and 0xFF) + 29 * (c and 0xFF)) ushr 8
                        if (lum > maxLum) maxLum = lum
                        sumLum += lum
                        cnt++
                        x += step
                    }
                    y += step
                }
                val mean = if (cnt > 0) (sumLum / cnt).toFloat() else 200f
                val topSum = (maxLum * 0.72 + mean * 0.28)
                bgGrid[gy * gridW + gx] = topSum.toFloat().coerceIn(85f, 255f)
            }
        }

        val smoothed = FloatArray(gridW * gridH)
        for (gy in 0 until gridH) {
            for (gx in 0 until gridW) {
                var acc = 0f
                var cnt = 0
                for (dy in -1..1) {
                    val ny = (gy + dy).coerceIn(0, gridH - 1)
                    for (dx in -1..1) {
                        val nx = (gx + dx).coerceIn(0, gridW - 1)
                        acc += bgGrid[ny * gridW + nx]
                        cnt++
                    }
                }
                smoothed[gy * gridW + gx] = acc / cnt
            }
        }

        val cFactor = contrastPercent / 100f * (if (whiteboardBoost) 1.32f else 1.15f)
        val bFactor = brightnessPercent / 100f
        val whiteSnap = if (whiteboardBoost) 222f else 236f
        val out = IntArray(width * height)

        for (y in 0 until height) {
            val fy = (y.toFloat() / cellSize - 0.5f).coerceIn(0f, (gridH - 1).toFloat())
            val y0 = fy.toInt()
            val y1 = min(gridH - 1, y0 + 1)
            val wy = fy - y0
            val row = y * width

            for (x in 0 until width) {
                val fx = (x.toFloat() / cellSize - 0.5f).coerceIn(0f, (gridW - 1).toFloat())
                val x0 = fx.toInt()
                val x1 = min(gridW - 1, x0 + 1)
                val wx = fx - x0

                val top = smoothed[y0 * gridW + x0] * (1f - wx) + smoothed[y0 * gridW + x1] * wx
                val bot = smoothed[y1 * gridW + x0] * (1f - wx) + smoothed[y1 * gridW + x1] * wx
                val localWhite = (top * (1f - wy) + bot * wy).coerceAtLeast(85f)
                val gain = (255f / localWhite).coerceIn(1f, if (whiteboardBoost) 2.65f else 2.35f)

                val p = src[row + x]
                var r = normalizeChannel(((p ushr 16) and 0xFF) * gain, cFactor, bFactor, whiteSnap)
                var g = normalizeChannel(((p ushr 8) and 0xFF) * gain, cFactor, bFactor, whiteSnap)
                var b = normalizeChannel((p and 0xFF) * gain, cFactor, bFactor, whiteSnap)
                if (whiteboardBoost && !(r == 255 && g == 255 && b == 255)) {
                    // Gently boost marker saturation against cleaned board background
                    val avg = (r + g + b) / 3f
                    r = (avg + (r - avg) * 1.25f).roundToInt().coerceIn(0, 255)
                    g = (avg + (g - avg) * 1.25f).roundToInt().coerceIn(0, 255)
                    b = (avg + (b - avg) * 1.25f).roundToInt().coerceIn(0, 255)
                }
                out[row + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return out
    }

    /**
     * Thresholded crisp B&W scan filter with subtle soft knee around [threshold] (60..220)
     * so thin glyphs remain legible instead of jagged.
     */
    fun applyThresholdBwPixels(
        src: IntArray,
        width: Int,
        height: Int,
        threshold: Int = 145,
        contrastPercent: Int = 100,
        brightnessPercent: Int = 100
    ): IntArray {
        val out = IntArray(width * height)
        val cFactor = contrastPercent / 100f
        val bFactor = brightnessPercent / 100f
        val thr = threshold.coerceIn(60, 220).toFloat()
        val knee = 18f

        for (i in 0 until width * height) {
            val p = src[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val lum = (0.299f * r + 0.587f * g + 0.114f * b)
            val adj = ((lum - 127.5f) * cFactor + 127.5f) * bFactor
            val v = when {
                adj <= thr - knee -> 0
                adj >= thr + knee -> 255
                else -> (((adj - (thr - knee)) / (2f * knee)) * 255f).roundToInt().coerceIn(0, 255)
            }
            out[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return out
    }

    /**
     * Reduces harsh specular flash/glare reflections on laminated ID cards and glossy receipts
     * by softly compressing blown-out highlights while leaving mid-tones & ink crisp.
     */
    fun applyGlareReductionPixels(src: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        val knee = 205f
        for (i in 0 until width * height) {
            val p = src[i]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val satSpan = maxC - minC
            if (maxC > knee && satSpan < 38) {
                val excess = (maxC - knee) / (255f - knee)
                val targetMax = knee + (1f - kotlin.math.exp(-excess * 1.4f)) * 30f
                val scale = (targetMax / maxC).coerceIn(0.76f, 1f)
                val nr = (r * scale * 0.96f).roundToInt().coerceIn(0, 255)
                val ng = (g * scale * 0.96f).roundToInt().coerceIn(0, 255)
                val nb = (b * scale * 0.96f).roundToInt().coerceIn(0, 255)
                out[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            } else {
                out[i] = p
            }
        }
        return out
    }

    /**
     * Fast 3x3 unsharp-mask sharpening (`amountPercent` in `0..100`) for crisper scanned text.
     */
    fun applySharpnessPixels(src: IntArray, width: Int, height: Int, amountPercent: Int): IntArray {
        val amt = (amountPercent.coerceIn(0, 100) / 100f) * 1.25f
        if (amt <= 0.01f || width < 3 || height < 3) return src.copyOf()
        val out = src.copyOf()
        for (y in 1 until height - 1) {
            val r0 = (y - 1) * width
            val r1 = y * width
            val r2 = (y + 1) * width
            for (x in 1 until width - 1) {
                val c = src[r1 + x]
                val up = src[r0 + x]
                val dn = src[r2 + x]
                val lt = src[r1 + x - 1]
                val rt = src[r1 + x + 1]

                val cr = (c ushr 16) and 0xFF
                val cg = (c ushr 8) and 0xFF
                val cb = c and 0xFF
                val nr = sharpenCh(cr, ((up ushr 16) and 0xFF) + ((dn ushr 16) and 0xFF) + ((lt ushr 16) and 0xFF) + ((rt ushr 16) and 0xFF), amt)
                val ng = sharpenCh(cg, ((up ushr 8) and 0xFF) + ((dn ushr 8) and 0xFF) + ((lt ushr 8) and 0xFF) + ((rt ushr 8) and 0xFF), amt)
                val nb = sharpenCh(cb, (up and 0xFF) + (dn and 0xFF) + (lt and 0xFF) + (rt and 0xFF), amt)
                out[r1 + x] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return out
    }

    private fun sharpenCh(center: Int, neighborSum: Int, amt: Float): Int {
        val lap = center * 4 - neighborSum
        return (center + lap * amt * 0.25f).roundToInt().coerceIn(0, 255)
    }

    private fun normalizeChannel(value: Float, contrast: Float, brightness: Float, whiteSnap: Float): Int {
        val contrasted = ((value - 127.5f) * contrast + 127.5f) * brightness
        val cleaned = if (contrasted > whiteSnap) 255f else contrasted
        return cleaned.roundToInt().coerceIn(0, 255)
    }
}
