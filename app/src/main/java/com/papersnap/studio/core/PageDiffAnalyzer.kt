package com.papersnap.studio.core

import kotlin.math.abs
import kotlin.math.roundToInt

data class PageDiffSummary(
    val changedPercent: Double,
    val similarityPercent: Double,
    val diffGridCols: Int,
    val diffGridRows: Int,
    val changedCells: BooleanArray
)

/**
 * Pure-Kotlin visual comparison analyzer between two scanned page thumbnails.
 * Resamples both pages onto a coarse luminance grid so subtle scan-size differences
 * do not break diff calculations.
 */
object PageDiffAnalyzer {

    fun analyze(
        pixelsA: IntArray,
        widthA: Int,
        heightA: Int,
        pixelsB: IntArray,
        widthB: Int,
        heightB: Int,
        gridCols: Int = 24,
        gridRows: Int = 32,
        diffThreshold: Int = 26
    ): PageDiffSummary {
        val cellCount = gridCols * gridRows
        if (widthA <= 0 || heightA <= 0 || widthB <= 0 || heightB <= 0 ||
            pixelsA.size < widthA * heightA || pixelsB.size < widthB * heightB
        ) {
            return PageDiffSummary(0.0, 100.0, gridCols, gridRows, BooleanArray(cellCount))
        }

        val gridA = downsampleLumaGrid(pixelsA, widthA, heightA, gridCols, gridRows)
        val gridB = downsampleLumaGrid(pixelsB, widthB, heightB, gridCols, gridRows)
        val changed = BooleanArray(cellCount)
        var changedCount = 0
        for (i in 0 until cellCount) {
            if (abs(gridA[i] - gridB[i]) >= diffThreshold) {
                changed[i] = true
                changedCount++
            }
        }
        val changedPct = ((changedCount * 1000.0) / cellCount).roundToInt() / 10.0
        val simPct = (100.0 - changedPct).coerceIn(0.0, 100.0)
        return PageDiffSummary(
            changedPercent = changedPct,
            similarityPercent = simPct,
            diffGridCols = gridCols,
            diffGridRows = gridRows,
            changedCells = changed
        )
    }

    private fun downsampleLumaGrid(
        pixels: IntArray,
        width: Int,
        height: Int,
        cols: Int,
        rows: Int
    ): IntArray {
        val grid = IntArray(cols * rows)
        for (gy in 0 until rows) {
            val y0 = (gy * height) / rows
            val y1 = (((gy + 1) * height) / rows).coerceAtLeast(y0 + 1).coerceAtMost(height)
            for (gx in 0 until cols) {
                val x0 = (gx * width) / cols
                val x1 = (((gx + 1) * width) / cols).coerceAtLeast(x0 + 1).coerceAtMost(width)
                var sum = 0L
                var cnt = 0
                for (y in y0 until y1) {
                    val rowOff = y * width
                    for (x in x0 until x1) {
                        val c = pixels[rowOff + x]
                        val lum = (((c ushr 16) and 0xFF) * 77 + ((c ushr 8) and 0xFF) * 150 + (c and 0xFF) * 29) ushr 8
                        sum += lum
                        cnt++
                    }
                }
                grid[gy * cols + gx] = if (cnt > 0) (sum / cnt).toInt() else 255
            }
        }
        return grid
    }
}
