package com.papersnap.studio.core

/**
 * Pure-Kotlin saddle-stitch booklet imposition engine.
 * Reorders `1..N` pages into foldable 2-up landscape sheets (`8,1 | 2,7 | 6,3 | 4,5`),
 * padding to the nearest multiple of 4 with `null` (blank page) slots.
 */
data class BookletSpread(
    val sheetNumber: Int,
    val isBackSide: Boolean,
    val leftPageIndex: Int?,
    val rightPageIndex: Int?
)

object BookletImpositionEngine {

    /**
     * Returns ordered 2-up spreads for duplex booklet printing.
     * Indexes are 0-based into the source page list; `null` indicates a blank padding page.
     */
    fun computeSpreads(pageCount: Int): List<BookletSpread> {
        if (pageCount <= 0) return emptyList()
        val paddedCount = ((pageCount + 3) / 4) * 4
        val sheetCount = paddedCount / 4
        val spreads = ArrayList<BookletSpread>(sheetCount * 2)

        fun toIndex(oneBased: Int): Int? = if (oneBased in 1..pageCount) oneBased - 1 else null

        var low = 1
        var high = paddedCount
        for (sheet in 1..sheetCount) {
            // Front side: [high, low]
            spreads.add(
                BookletSpread(
                    sheetNumber = sheet,
                    isBackSide = false,
                    leftPageIndex = toIndex(high),
                    rightPageIndex = toIndex(low)
                )
            )
            low++
            high--
            // Back side: [low, high]
            spreads.add(
                BookletSpread(
                    sheetNumber = sheet,
                    isBackSide = true,
                    leftPageIndex = toIndex(low),
                    rightPageIndex = toIndex(high)
                )
            )
            low++
            high--
        }
        return spreads
    }

    /** Flat list of page indices in booklet print order (for N-up 2-per-sheet PDF writers). */
    fun imposeList(pageCount: Int): List<Int?> =
        computeSpreads(pageCount).flatMap { listOf(it.leftPageIndex, it.rightPageIndex) }
}
