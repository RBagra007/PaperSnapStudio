package com.papersnap.studio.core

/**
 * Pure-Kotlin A4 multi-document proof/ID collage layout engine (2, 3, or 4 items per sheet).
 */
enum class CollageLayout(val label: String) {
    TWO_STACKED("2-up Stacked"),
    TWO_SIDE_BY_SIDE("2-up Side by Side"),
    THREE_PROOF("3-up Proof Sheet"),
    FOUR_GRID("4-up Grid")
}

data class CollageSlot(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

object ProofCollageEngine {

    fun computeSlots(
        itemCount: Int,
        layout: CollageLayout,
        sheetWidth: Int = 1654,
        sheetHeight: Int = 2339,
        marginPx: Int = 72,
        gapPx: Int = 44
    ): List<CollageSlot> {
        val count = itemCount.coerceIn(1, 4)
        val innerW = (sheetWidth - 2 * marginPx).coerceAtLeast(100)
        val innerH = (sheetHeight - 2 * marginPx).coerceAtLeast(100)

        return when (layout) {
            CollageLayout.TWO_STACKED -> {
                val rows = 2
                val cellH = (innerH - gapPx) / rows
                (0 until minOf(count, 2)).map { r ->
                    CollageSlot(marginPx, marginPx + r * (cellH + gapPx), innerW, cellH)
                }
            }
            CollageLayout.TWO_SIDE_BY_SIDE -> {
                val cols = 2
                val cellW = (innerW - gapPx) / cols
                (0 until minOf(count, 2)).map { c ->
                    CollageSlot(marginPx + c * (cellW + gapPx), marginPx, cellW, innerH)
                }
            }
            CollageLayout.THREE_PROOF -> {
                val topH = ((innerH - gapPx) * 0.48).toInt()
                val botH = innerH - gapPx - topH
                val topW = (innerW - gapPx) / 2
                buildList {
                    if (count >= 1) add(CollageSlot(marginPx, marginPx, topW, topH))
                    if (count >= 2) add(CollageSlot(marginPx + topW + gapPx, marginPx, topW, topH))
                    if (count >= 3) add(CollageSlot(marginPx, marginPx + topH + gapPx, innerW, botH))
                }
            }
            CollageLayout.FOUR_GRID -> {
                val cellW = (innerW - gapPx) / 2
                val cellH = (innerH - gapPx) / 2
                (0 until minOf(count, 4)).map { idx ->
                    val r = idx / 2
                    val c = idx % 2
                    CollageSlot(marginPx + c * (cellW + gapPx), marginPx + r * (cellH + gapPx), cellW, cellH)
                }
            }
        }
    }
}
