package com.papersnap.studio.core

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Fast pure-Kotlin heuristic estimator predicting exported PDF size before generation
 * as users drag the quality slider, pick target caps, or toggle filters/N-up sheets.
 */
object PdfSizeEstimator {

    fun estimateKb(pages: List<DocumentPage>, settings: PdfExportSettings): Int {
        if (pages.isEmpty()) return 0
        if (settings.targetMaxSizeKb > 0) {
            return settings.targetMaxSizeKb.coerceAtLeast(16)
        }

        val q = (settings.qualityPercent.coerceIn(45, 100) - 45) / 55.0
        // Approximate JPEG bytes per megapixel across typical scanned document pages
        val bytesPerMp = (38_000.0 + q.pow(1.65) * 245_000.0)
        val nUpScale = when (settings.pagesPerSheet) {
            PagesPerSheet.ONE -> 1.0
            PagesPerSheet.TWO -> 0.58
            PagesPerSheet.FOUR -> 0.36
        }

        var totalBytes = 6_000.0 + pages.size * 1_400.0
        pages.forEach { p ->
            val mp = if (p.widthPx > 0 && p.heightPx > 0) {
                ((p.widthPx.toDouble() * p.heightPx.toDouble()) / 1_000_000.0).coerceIn(0.4, 3.2)
            } else {
                1.6
            }
            val filterFactor = when (p.filter) {
                EnhancementFilter.BW -> 0.38
                EnhancementFilter.GRAY -> 0.62
                EnhancementFilter.WHITEPAPER, EnhancementFilter.WHITEBOARD -> 0.72
                EnhancementFilter.COLOR -> 1.12
                EnhancementFilter.ORIGINAL -> 1.0
            }
            totalBytes += mp * bytesPerMp * filterFactor * nUpScale
        }
        return (totalBytes / 1024.0).roundToInt().coerceAtLeast(8)
    }

    fun formatEstimate(pages: List<DocumentPage>, settings: PdfExportSettings): String {
        val kb = estimateKb(pages, settings)
        if (kb <= 0) return "—"
        val prefix = if (settings.targetMaxSizeKb > 0) "Target ≤ " else "Est. ~"
        return if (kb >= 1024) {
            String.format(Locale.US, "%s%.2f MB", prefix, kb / 1024.0)
        } else {
            "$prefix$kb KB"
        }
    }
}
