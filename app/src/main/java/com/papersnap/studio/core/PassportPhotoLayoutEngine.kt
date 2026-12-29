package com.papersnap.studio.core

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure-Kotlin passport/visa photo print-sheet layout calculator (300 DPI).
 * Supports standard Indian/EU/US/PAN/Stamp photo sizes on 4x6 inch or A4 sheets.
 */
enum class PassportPhotoPreset(
    val label: String,
    val widthMm: Double,
    val heightMm: Double
) {
    INDIA_EU("India / EU (35×45 mm)", 35.0, 45.0),
    US_VISA("US Visa (2×2 in)", 50.8, 50.8),
    PAN_CARD("PAN (25×35 mm)", 25.0, 35.0),
    STAMP("Stamp (20×25 mm)", 20.0, 25.0)
}

enum class PassportSheetSize(
    val label: String,
    val widthMm: Double,
    val heightMm: Double
) {
    PHOTO_4X6("4×6 in Photo", 101.6, 152.4),
    A4("A4 Sheet", 210.0, 297.0)
}

enum class PassportBgTint(val label: String, val argb: Int?) {
    ORIGINAL("Original", null),
    WHITE("White", 0xFFFFFFFF.toInt()),
    LIGHT_BLUE("Light Blue", 0xFFDCEBFF.toInt()),
    LIGHT_GRAY("Light Gray", 0xFFECEFF1.toInt())
}

data class SheetPhotoCell(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

data class PassportSheetPlan(
    val sheetWidthPx: Int,
    val sheetHeightPx: Int,
    val cols: Int,
    val rows: Int,
    val cells: List<SheetPhotoCell>
)

object PassportPhotoLayoutEngine {

    private const val MM_PER_INCH = 25.4

    fun computeSheet(
        preset: PassportPhotoPreset,
        sheet: PassportSheetSize,
        dpi: Int = 300,
        marginMm: Double = 5.0,
        gapMm: Double = 3.0,
        maxCopies: Int = 0
    ): PassportSheetPlan {
        fun mmToPx(mm: Double): Int = ((mm / MM_PER_INCH) * dpi).roundToInt().coerceAtLeast(1)

        val sheetW = mmToPx(sheet.widthMm)
        val sheetH = mmToPx(sheet.heightMm)
        val cellW = mmToPx(preset.widthMm)
        val cellH = mmToPx(preset.heightMm)
        val marginPx = mmToPx(marginMm)
        val gapPx = mmToPx(gapMm)

        val availW = (sheetW - 2 * marginPx).coerceAtLeast(cellW)
        val availH = (sheetH - 2 * marginPx).coerceAtLeast(cellH)

        val cols = floor((availW + gapPx).toDouble() / (cellW + gapPx)).toInt().coerceAtLeast(1)
        val rows = floor((availH + gapPx).toDouble() / (cellH + gapPx)).toInt().coerceAtLeast(1)

        val totalGridW = cols * cellW + (cols - 1) * gapPx
        val totalGridH = rows * cellH + (rows - 1) * gapPx
        val startX = (sheetW - totalGridW) / 2
        val startY = (sheetH - totalGridH) / 2

        val limit = if (maxCopies > 0) minOf(maxCopies, cols * rows) else cols * rows
        val cells = ArrayList<SheetPhotoCell>(limit)
        outer@ for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (cells.size >= limit) break@outer
                cells.add(
                    SheetPhotoCell(
                        left = startX + c * (cellW + gapPx),
                        top = startY + r * (cellH + gapPx),
                        width = cellW,
                        height = cellH
                    )
                )
            }
        }
        return PassportSheetPlan(
            sheetWidthPx = sheetW,
            sheetHeightPx = sheetH,
            cols = cols,
            rows = rows,
            cells = cells
        )
    }

    /**
     * Lightly replaces outer bright/flat studio backdrop pixels connected to the image edges
     * when the user selects White, Light Blue, or Light Gray for a passport photo.
     */
    fun applyEdgeBackdropTint(pixels: IntArray, width: Int, height: Int, targetArgb: Int): IntArray {
        val out = pixels.copyOf()
        if (width < 8 || height < 8) return out

        // Estimate background color from top/left/right edge samples
        var sr = 0; var sg = 0; var sb = 0; var count = 0
        for (x in 0 until width step maxOf(1, width / 24)) {
            val p = pixels[x]
            sr += (p ushr 16) and 0xFF
            sg += (p ushr 8) and 0xFF
            sb += p and 0xFF
            count++
        }
        if (count == 0) return out
        val bgR = sr / count; val bgG = sg / count; val bgB = sb / count

        val visited = BooleanArray(width * height)
        val queue = IntArray(width * height)
        var head = 0; var tail = 0

        fun tryPush(x: Int, y: Int) {
            val idx = y * width + x
            if (visited[idx]) return
            val p = pixels[idx]
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val dist = kotlin.math.abs(r - bgR) + kotlin.math.abs(g - bgG) + kotlin.math.abs(b - bgB)
            if (dist <= 95) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until width) { tryPush(x, 0) }
        for (y in 0 until (height * 0.72).toInt()) { tryPush(0, y); tryPush(width - 1, y) }

        while (head < tail) {
            val idx = queue[head++]
            out[idx] = targetArgb
            val y = idx / width
            val x = idx - y * width
            if (x > 0) tryPush(x - 1, y)
            if (x + 1 < width) tryPush(x + 1, y)
            if (y > 0) tryPush(x, y - 1)
            if (y + 1 < height) tryPush(x, y + 1)
        }
        return out
    }
}
