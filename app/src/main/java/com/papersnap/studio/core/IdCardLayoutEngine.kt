package com.papersnap.studio.core

import kotlin.math.min
import kotlin.math.roundToInt

enum class IdCardSideMode(val label: String) {
    ONE_SIDE("1-Side"),
    TWO_SIDE("2-Side")
}

enum class IdCardArrangement(val label: String) {
    STACKED("Stacked"),
    SIDE_BY_SIDE("Side by side")
}

enum class IdCardScale(val label: String) {
    ACTUAL("Actual size"),
    LARGE("Large copy")
}

data class CardRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height
}

data class IdCardSheetConfig(
    val sideMode: IdCardSideMode = IdCardSideMode.TWO_SIDE,
    val arrangement: IdCardArrangement = IdCardArrangement.STACKED,
    val scale: IdCardScale = IdCardScale.LARGE,
    val showCutBorder: Boolean = true,
    val showSideLabels: Boolean = true,
    val filter: EnhancementFilter = EnhancementFilter.WHITEPAPER,
    val includeIndividualPages: Boolean = false
)

data class IdCardSheetLayout(
    val sheetWidth: Int,
    val sheetHeight: Int,
    val frontSlot: CardRect,
    val backSlot: CardRect?
)

/**
 * Pure Kotlin layout calculator for ISO/IEC 7810 ID-1 cards (85.6mm x 53.98mm)
 * placed onto an A4 sheet (210mm x 297mm).
 */
object IdCardLayoutEngine {

    const val A4_WIDTH_MM = 210.0
    const val A4_HEIGHT_MM = 297.0
    const val ID1_WIDTH_MM = 85.6
    const val ID1_HEIGHT_MM = 53.98
    const val ID1_ASPECT = ID1_WIDTH_MM / ID1_HEIGHT_MM // ~1.5858

    /** Standard 200 DPI A4 canvas (~1654 x 2339 px) — crisp for print & sharing with reasonable RAM. */
    const val DEFAULT_SHEET_WIDTH_PX = 1654
    const val DEFAULT_SHEET_HEIGHT_PX = 2339

    fun computeSheetLayout(
        hasBack: Boolean,
        config: IdCardSheetConfig,
        sheetWidth: Int = DEFAULT_SHEET_WIDTH_PX,
        sheetHeight: Int = DEFAULT_SHEET_HEIGHT_PX
    ): IdCardSheetLayout {
        val pxPerMmX = sheetWidth / A4_WIDTH_MM
        val pxPerMmY = sheetHeight / A4_HEIGHT_MM
        val useTwoSides = hasBack && config.sideMode == IdCardSideMode.TWO_SIDE

        val marginPx = (14.0 * pxPerMmX).toFloat()
        val gapPx = (16.0 * pxPerMmY).toFloat()

        // Physical target card dimensions in mm (actual ID-1 vs readable enlarged photocopy)
        val (baseWmm, baseHmm) = when (config.scale) {
            IdCardScale.ACTUAL -> ID1_WIDTH_MM to ID1_HEIGHT_MM
            IdCardScale.LARGE -> if (useTwoSides && config.arrangement == IdCardArrangement.SIDE_BY_SIDE) {
                // Slightly smaller so both cards sit side-by-side cleanly on portrait A4
                89.0 to (89.0 / ID1_ASPECT)
            } else {
                138.0 to (138.0 / ID1_ASPECT)
            }
        }

        var slotW = (baseWmm * pxPerMmX).toFloat()
        var slotH = (baseHmm * pxPerMmY).toFloat()

        if (!useTwoSides) {
            val maxW = sheetWidth - 2f * marginPx
            val maxH = sheetHeight - 2f * marginPx
            val fit = min(1f, min(maxW / slotW, maxH / slotH))
            slotW *= fit
            slotH *= fit

            val left = (sheetWidth - slotW) / 2f
            // Upper-center reads naturally on a single-sided ID photocopy
            val top = (sheetHeight - slotH) * 0.36f
            return IdCardSheetLayout(
                sheetWidth = sheetWidth,
                sheetHeight = sheetHeight,
                frontSlot = CardRect(left, top, slotW, slotH),
                backSlot = null
            )
        }

        return when (config.arrangement) {
            IdCardArrangement.STACKED -> {
                val maxW = sheetWidth - 2f * marginPx
                val maxH = (sheetHeight - 2f * marginPx - gapPx) / 2f
                val fit = min(1f, min(maxW / slotW, maxH / slotH))
                slotW *= fit
                slotH *= fit

                val totalH = slotH * 2f + gapPx
                val left = (sheetWidth - slotW) / 2f
                val frontTop = (sheetHeight - totalH) / 2f
                val backTop = frontTop + slotH + gapPx
                IdCardSheetLayout(
                    sheetWidth = sheetWidth,
                    sheetHeight = sheetHeight,
                    frontSlot = CardRect(left, frontTop, slotW, slotH),
                    backSlot = CardRect(left, backTop, slotW, slotH)
                )
            }

            IdCardArrangement.SIDE_BY_SIDE -> {
                val hGap = (10.0 * pxPerMmX).toFloat()
                val maxW = (sheetWidth - 2f * marginPx - hGap) / 2f
                val maxH = sheetHeight - 2f * marginPx
                val fit = min(1f, min(maxW / slotW, maxH / slotH))
                slotW *= fit
                slotH *= fit

                val totalW = slotW * 2f + hGap
                val frontLeft = (sheetWidth - totalW) / 2f
                val backLeft = frontLeft + slotW + hGap
                val top = (sheetHeight - slotH) * 0.36f
                IdCardSheetLayout(
                    sheetWidth = sheetWidth,
                    sheetHeight = sheetHeight,
                    frontSlot = CardRect(frontLeft, top, slotW, slotH),
                    backSlot = CardRect(backLeft, top, slotW, slotH)
                )
            }
        }
    }

    /**
     * Computes a fit-center rectangle inside [slot] preserving source image aspect ratio.
     */
    fun fitInsideSlot(srcWidth: Int, srcHeight: Int, slot: CardRect): CardRect {
        if (srcWidth <= 0 || srcHeight <= 0) return slot
        val scale = min(slot.width / srcWidth.toFloat(), slot.height / srcHeight.toFloat())
        val drawW = srcWidth * scale
        val drawH = srcHeight * scale
        return CardRect(
            left = slot.left + (slot.width - drawW) / 2f,
            top = slot.top + (slot.height - drawH) / 2f,
            width = drawW,
            height = drawH
        )
    }

    /**
     * Suggests a default centered ISO ID-1 crop quad inside a `(width x height)` camera capture.
     */
    fun defaultIdCardQuad(width: Double, height: Double): List<PointD> {
        val targetRatio = if (width >= height) ID1_ASPECT else 1.0 / ID1_ASPECT
        var quadW = width * 0.82
        var quadH = quadW / targetRatio
        if (quadH > height * 0.72) {
            quadH = height * 0.72
            quadW = quadH * targetRatio
        }
        val left = ((width - quadW) / 2.0).roundToInt().toDouble()
        val top = ((height - quadH) / 2.0).roundToInt().toDouble()
        return listOf(
            PointD(left, top),
            PointD(left + quadW, top),
            PointD(left + quadW, top + quadH),
            PointD(left, top + quadH)
        )
    }
}
