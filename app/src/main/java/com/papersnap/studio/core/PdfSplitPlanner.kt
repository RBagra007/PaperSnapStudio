package com.papersnap.studio.core

import kotlin.math.sqrt

data class SplitChunk(
    val title: String,
    val pageIndices: List<Int>
)

/**
 * Pure-Kotlin planner for automatically splitting a multi-page scan into separate
 * documents either on blank separator pages or at pages with PDF bookmark titles.
 */
object PdfSplitPlanner {

    /**
     * Heuristic blank-page detector using interior luminance standard deviation and
     * fraction of pixels significantly darker than the paper background.
     * Ignores thin outer borders (shadow/scanner edge artifacts).
     */
    fun isBlankPage(
        pixels: IntArray,
        width: Int,
        height: Int,
        darkInkThresholdRatio: Double = 0.012
    ): Boolean {
        if (width < 12 || height < 12 || pixels.size < width * height) return false
        val marginX = (width * 0.06).toInt()
        val marginY = (height * 0.06).toInt()
        val step = if (width * height > 120_000) 3 else 1

        var sum = 0.0
        var count = 0
        for (y in marginY until height - marginY step step) {
            val row = y * width
            for (x in marginX until width - marginX step step) {
                val c = pixels[row + x]
                val lum = (((c ushr 16) and 0xFF) * 77 + ((c ushr 8) and 0xFF) * 150 + (c and 0xFF) * 29) ushr 8
                sum += lum
                count++
            }
        }
        if (count < 20) return false
        val mean = sum / count

        var varSum = 0.0
        var darkCount = 0
        val inkCutoff = (mean - 38.0).coerceAtLeast(35.0)
        for (y in marginY until height - marginY step step) {
            val row = y * width
            for (x in marginX until width - marginX step step) {
                val c = pixels[row + x]
                val lum = (((c ushr 16) and 0xFF) * 77 + ((c ushr 8) and 0xFF) * 150 + (c and 0xFF) * 29) ushr 8
                val d = lum - mean
                varSum += d * d
                if (lum < inkCutoff) darkCount++
            }
        }
        val stdDev = sqrt(varSum / count)
        val darkRatio = darkCount.toDouble() / count.toDouble()
        return stdDev < 14.0 && darkRatio < darkInkThresholdRatio
    }

    /**
     * Splits pages using detected blank separator pages (blank separator pages are omitted
     * from output chunks). If no non-blank split occurs, returns an empty list.
     */
    fun planByBlankPages(
        baseTitle: String,
        pageCount: Int,
        blankIndices: Set<Int>
    ): List<SplitChunk> {
        if (pageCount <= 1 || blankIndices.isEmpty()) return emptyList()
        val groups = mutableListOf<List<Int>>()
        var current = mutableListOf<Int>()
        for (idx in 0 until pageCount) {
            if (idx in blankIndices) {
                if (current.isNotEmpty()) {
                    groups.add(current)
                    current = mutableListOf()
                }
            } else {
                current.add(idx)
            }
        }
        if (current.isNotEmpty()) groups.add(current)
        if (groups.size < 2) return emptyList()
        val cleanBase = baseTitle.trim().ifBlank { "Document" }
        return groups.mapIndexed { i, idxs ->
            SplitChunk(title = "$cleanBase · Part ${i + 1}", pageIndices = idxs)
        }
    }

    /**
     * Splits pages whenever a page carries a non-blank `bookmarkTitle`, creating a new
     * document titled after each bookmark. Returns empty list if fewer than 2 chunks result.
     */
    fun planByBookmarks(
        baseTitle: String,
        pages: List<DocumentPage>
    ): List<SplitChunk> {
        if (pages.size <= 1) return emptyList()
        val chunks = mutableListOf<SplitChunk>()
        var currentTitle = pages.first().bookmarkTitle.trim().ifBlank { "${baseTitle.trim().ifBlank { "Document" }} · Part 1" }
        var currentIndices = mutableListOf<Int>()

        pages.forEachIndexed { idx, page ->
            val bm = page.bookmarkTitle.trim()
            if (idx > 0 && bm.isNotEmpty()) {
                if (currentIndices.isNotEmpty()) {
                    chunks.add(SplitChunk(currentTitle, currentIndices))
                }
                currentTitle = bm
                currentIndices = mutableListOf(idx)
            } else {
                currentIndices.add(idx)
            }
        }
        if (currentIndices.isNotEmpty()) {
            chunks.add(SplitChunk(currentTitle, currentIndices))
        }
        return if (chunks.size >= 2) chunks else emptyList()
    }
}
