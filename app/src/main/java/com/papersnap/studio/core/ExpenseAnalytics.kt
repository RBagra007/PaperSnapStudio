package com.papersnap.studio.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure-Kotlin expense and GST analytics aggregating OCR-scanned bills/receipts
 * into monthly totals, GST sums, vendor counts, and CSV summary reports.
 */
data class ExpenseEntry(
    val docId: String,
    val title: String,
    val vendor: String,
    val monthKey: String,
    val amount: Double,
    val gstAmount: Double
)

data class MonthlyExpenseBucket(
    val monthKey: String,
    val label: String,
    val totalAmount: Double,
    val totalGst: Double,
    val count: Int
)

data class ExpenseSummary(
    val entries: List<ExpenseEntry>,
    val monthlyBuckets: List<MonthlyExpenseBucket>,
    val grandTotal: Double,
    val totalGst: Double,
    val topVendors: List<Pair<String, Double>>
)

object ExpenseAnalytics {

    private val GST_REGEX = Regex("""(?i)(?:total\s*gst|gst|igst)\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.?\d{0,2})""")
    private val CGST_REGEX = Regex("""(?i)cgst\s*(?:\d+%?)?\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.?\d{0,2})""")
    private val SGST_REGEX = Regex("""(?i)sgst\s*(?:\d+%?)?\s*[:\-]?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*\.?\d{0,2})""")

    fun summarize(documents: List<SavedDocument>): ExpenseSummary {
        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("MMM yyyy", Locale.US)
        val entries = mutableListOf<ExpenseEntry>()

        documents.filter { !it.isTrashed && !it.isLocked }.forEach { doc ->
            val combined = doc.pages.joinToString("\n") { it.text }.trim()
            if (combined.isEmpty()) return@forEach
            val isExpenseCandidate = doc.folderId in setOf("bills", "receipts") ||
                doc.tags.any { it.equals("Bills", true) || it.equals("Receipts", true) || it.equals("Tax", true) } ||
                combined.contains("invoice", true) || combined.contains("total", true) || combined.contains("gst", true)
            if (!isExpenseCandidate) return@forEach

            val receipt = ReceiptExtractor.extract(combined, fallbackTitle = doc.title)
            val totalAmount = parseAmount(receipt.totalAmount) ?: return@forEach
            if (totalAmount <= 0.0 || totalAmount > 10_000_000.0) return@forEach

            val gst = extractGstAmount(combined)
            val monthKey = monthFmt.format(Date(doc.updatedAtMillis))
            val vendor = receipt.vendor.ifBlank { doc.title }.take(32)
            entries.add(ExpenseEntry(doc.id, doc.title, vendor, monthKey, totalAmount, gst))
        }

        val monthly = entries.groupBy { it.monthKey }
            .entries
            .sortedByDescending { it.key }
            .map { (mk, list) ->
                val display = runCatching {
                    val parsed = monthFmt.parse(mk)
                    if (parsed != null) labelFmt.format(parsed) else mk
                }.getOrDefault(mk)
                MonthlyExpenseBucket(
                    monthKey = mk,
                    label = display,
                    totalAmount = list.sumOf { it.amount },
                    totalGst = list.sumOf { it.gstAmount },
                    count = list.size
                )
            }

        val vendors = entries.groupBy { it.vendor }
            .map { (name, list) -> name to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .take(5)

        return ExpenseSummary(
            entries = entries,
            monthlyBuckets = monthly,
            grandTotal = entries.sumOf { it.amount },
            totalGst = entries.sumOf { it.gstAmount },
            topVendors = vendors
        )
    }

    fun toCsv(summary: ExpenseSummary): String = buildString {
        appendLine("Month,Title,Vendor,Amount,GST")
        summary.entries.forEach { e ->
            fun csv(v: String) = "\"${v.replace("\"", "\"\"")}\""
            appendLine("${csv(e.monthKey)},${csv(e.title)},${csv(e.vendor)},${"%.2f".format(Locale.US, e.amount)},${"%.2f".format(Locale.US, e.gstAmount)}")
        }
        appendLine("TOTAL,,,${"%.2f".format(Locale.US, summary.grandTotal)},${"%.2f".format(Locale.US, summary.totalGst)}")
    }

    internal fun extractGstAmount(text: String): Double {
        val cgst = CGST_REGEX.find(text)?.groupValues?.getOrNull(1)?.let(::parseAmount) ?: 0.0
        val sgst = SGST_REGEX.find(text)?.groupValues?.getOrNull(1)?.let(::parseAmount) ?: 0.0
        if (cgst > 0.0 || sgst > 0.0) return cgst + sgst
        return GST_REGEX.find(text)?.groupValues?.getOrNull(1)?.let(::parseAmount) ?: 0.0
    }

    private fun parseAmount(raw: String): Double? {
        val cleaned = raw.replace(Regex("[^0-9.]"), "")
        return cleaned.toDoubleOrNull()
    }
}
