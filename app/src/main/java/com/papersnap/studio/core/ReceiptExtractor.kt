package com.papersnap.studio.core

import java.util.Locale

data class ExtractedReceipt(
    val vendor: String,
    val date: String,
    val totalAmount: String,
    val invoiceNumber: String,
    val currency: String,
    val rawSummary: String
)

/**
 * Pure-Kotlin offline heuristic extractor for receipts, bills, and invoices.
 * Extracts vendor, date, invoice number, and total amount (INR / Rs / ₹ / USD) from OCR text.
 */
object ReceiptExtractor {

    private val DATE_REGEX = Regex(
        "\\b(\\d{1,2}[/\\-.]\\d{1,2}[/\\-.]\\d{2,4}|\\d{4}[/\\-.]\\d{1,2}[/\\-.]\\d{1,2}|\\d{1,2}\\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\s+\\d{2,4})\\b",
        RegexOption.IGNORE_CASE
    )
    private val INVOICE_REGEX = Regex(
        "\\b(?:invoice|inv|bill|receipt|ref)\\b[ \\t]*(?:(?:no\\.?|#|num(?:ber)?|id)[ \\t]*[:\\-]?|[:\\-])[ \\t]*((?=[A-Z0-9\\-/]*\\d)[A-Z0-9][A-Z0-9\\-/]{2,20})",
        RegexOption.IGNORE_CASE
    )
    private val TOTAL_LINE_REGEX = Regex(
        "(?:grand[ \\t]*total|net[ \\t]*payable|amount[ \\t]*due|total[ \\t]*amount|total|payable|amount)[ \\t]*[:\\-=]?[ \\t]*(?:₹|INR|Rs\\.?|\\$|USD)?[ \\t]*([0-9][0-9,]*\\.?\\d{0,2})",
        RegexOption.IGNORE_CASE
    )
    private val AMOUNT_REGEX = Regex(
        "(₹|INR|Rs\\.?|\\$|USD)?\\s*([0-9]{1,3}(?:,[0-9]{2,3})*(?:\\.\\d{2})|[0-9]+\\.\\d{2})",
        RegexOption.IGNORE_CASE
    )

    fun extract(ocrText: String, fallbackTitle: String = "Receipt"): ExtractedReceipt {
        val lines = ocrText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val vendor = lines.firstOrNull { line ->
            line.length in 3..48 &&
                !DATE_REGEX.containsMatchIn(line) &&
                !line.lowercase(Locale.ROOT).startsWith("tax invoice") &&
                !line.lowercase(Locale.ROOT).startsWith("receipt") &&
                !line.lowercase(Locale.ROOT).startsWith("bill") &&
                line.any { it.isLetter() }
        } ?: fallbackTitle

        val date = DATE_REGEX.find(ocrText)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val invoice = INVOICE_REGEX.find(ocrText)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val currency = when {
            ocrText.contains('₹') || ocrText.contains("INR", ignoreCase = true) || ocrText.contains("Rs", ignoreCase = true) -> "INR"
            ocrText.contains('$') || ocrText.contains("USD", ignoreCase = true) -> "USD"
            else -> ""
        }

        // Prefer explicit "Grand Total" / "Total" line; fall back to highest currency-like amount
        var bestTotal = ""
        for (line in lines.asReversed()) {
            val m = TOTAL_LINE_REGEX.find(line)
            if (m != null) {
                val value = m.groupValues[1].trim()
                if (value.isNotEmpty()) {
                    bestTotal = value
                    break
                }
            }
        }
        if (bestTotal.isEmpty()) {
            val numericCandidates = AMOUNT_REGEX.findAll(ocrText).mapNotNull { match ->
                val raw = match.groupValues[2]
                val num = raw.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
                raw to num
            }.toList()
            bestTotal = numericCandidates.maxByOrNull { it.second }?.first.orEmpty()
        }

        val summary = buildString {
            append("Vendor: ").append(vendor)
            if (date.isNotEmpty()) append("\nDate: ").append(date)
            if (invoice.isNotEmpty()) append("\nInvoice #: ").append(invoice)
            if (bestTotal.isNotEmpty()) {
                append("\nTotal: ")
                if (currency.isNotEmpty()) append(currency).append(' ')
                append(bestTotal)
            }
        }
        return ExtractedReceipt(
            vendor = vendor,
            date = date,
            totalAmount = bestTotal,
            invoiceNumber = invoice,
            currency = currency,
            rawSummary = summary
        )
    }

    fun toCsv(rows: List<ExtractedReceipt>): String = buildString {
        append("Vendor,Date,Invoice,Currency,Total\n")
        for (r in rows) {
            append(csvEscape(r.vendor)).append(',')
            append(csvEscape(r.date)).append(',')
            append(csvEscape(r.invoiceNumber)).append(',')
            append(csvEscape(r.currency)).append(',')
            append(csvEscape(r.totalAmount)).append('\n')
        }
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) "\"$clean\"" else clean
    }
}
