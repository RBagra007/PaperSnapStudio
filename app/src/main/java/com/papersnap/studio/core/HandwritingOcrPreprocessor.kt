package com.papersnap.studio.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin image preprocessing and text quality scoring designed to boost
 * offline OCR accuracy on handwritten notes, faint pen ink, and shadowed notebook pages.
 */
object HandwritingOcrPreprocessor {

    /**
     * Normalizes uneven lighting / ruled-paper shadows using a fast coarse block background
     * estimate, then softly stretches contrast so faint blue/black/pencil strokes stand out
     * sharply for ML Kit without introducing jagged 1-bit aliasing.
     */
    fun enhancePixels(pixels: IntArray, width: Int, height: Int): IntArray {
        val total = width * height
        if (total == 0 || pixels.size < total) return pixels

        val lum = IntArray(total)
        for (i in 0 until total) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            // Favor red+green slightly less for blue pen ink so blue handwriting darkens clearly
            lum[i] = (r * 35 + g * 45 + b * 20) / 100
        }

        val blockSize = (max(width, height) / 16).coerceIn(16, 96)
        val gridW = (width + blockSize - 1) / blockSize
        val gridH = (height + blockSize - 1) / blockSize
        val blockBg = IntArray(gridW * gridH)

        // Estimate background brightness per tile using the upper-quartile (75th-ish) proxy:
        // average of pixels above tile mean so dark ink doesn't drag background down.
        for (gy in 0 until gridH) {
            val y0 = gy * blockSize
            val y1 = min(height, y0 + blockSize)
            for (gx in 0 until gridW) {
                val x0 = gx * blockSize
                val x1 = min(width, x0 + blockSize)
                var sum = 0L
                var cnt = 0
                for (y in y0 until y1 step 2) {
                    val row = y * width
                    for (x in x0 until x1 step 2) {
                        sum += lum[row + x]
                        cnt++
                    }
                }
                val mean = if (cnt > 0) (sum / cnt).toInt() else 200
                var hiSum = 0L
                var hiCnt = 0
                for (y in y0 until y1 step 2) {
                    val row = y * width
                    for (x in x0 until x1 step 2) {
                        val v = lum[row + x]
                        if (v >= mean - 8) {
                            hiSum += v
                            hiCnt++
                        }
                    }
                }
                blockBg[gy * gridW + gx] = if (hiCnt > 0) (hiSum / hiCnt).toInt().coerceIn(80, 255) else mean.coerceIn(80, 255)
            }
        }

        val out = IntArray(total)
        for (y in 0 until height) {
            val row = y * width
            val gy = (y / blockSize).coerceAtMost(gridH - 1)
            for (x in 0 until width) {
                val gx = (x / blockSize).coerceAtMost(gridW - 1)
                val bg = blockBg[gy * gridW + gx]
                val l = lum[row + x]
                // Divide out uneven illumination relative to local paper background
                val normalized = (l * 242 / bg).coerceIn(0, 255)
                // Soft S-curve contrast around handwriting ink vs paper background
                val v = when {
                    normalized >= 216 -> 255
                    normalized <= 115 -> (normalized * 0.55f).roundToInt().coerceIn(0, 255)
                    else -> {
                        val t = (normalized - 115).toFloat() / 101f
                        (63f + t * 192f).roundToInt().coerceIn(0, 255)
                    }
                }
                out[row + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return out
    }

    /**
     * Heuristic OCR quality score used to pick the cleaner result between
     * standard and handwriting-enhanced OCR passes.
     */
    fun scoreOcrText(text: String): Double {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0.0
        var alphaNum = 0
        var noise = 0
        for (ch in trimmed) {
            when {
                ch.isLetterOrDigit() -> alphaNum++
                ch.isWhitespace() || ch in ".,;:/-()₹$%@&+'\"?!\n" -> Unit
                else -> noise++
            }
        }
        val words = trimmed.split(Regex("""\s+""")).filter { w -> w.any(Char::isLetterOrDigit) }
        val goodWords = words.count { w -> w.count(Char::isLetterOrDigit) >= 2 }
        return alphaNum * 1.0 + goodWords * 1.6 - noise * 2.0
    }
}
