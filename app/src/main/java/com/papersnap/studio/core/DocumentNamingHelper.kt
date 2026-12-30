package com.papersnap.studio.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats smart document/export file names using user-selected placeholder templates
 * and extracts invoice/reference numbers and date hints from OCR text.
 */
object DocumentNamingHelper {

    const val DEFAULT_TEMPLATE = "{title}"
    const val CATEGORY_DATE_TEMPLATE = "{category}_{date}_{title}"
    const val DATED_SEQ_TEMPLATE = "Scan_{date}_{seq}"
    const val SMART_OCR_TEMPLATE = "{ocr_title}_{date}"
    const val BILL_REF_TEMPLATE = "{category}_{ref}_{date}"

    val presetTemplates: List<Pair<String, String>> = listOf(
        DEFAULT_TEMPLATE to "Document title",
        CATEGORY_DATE_TEMPLATE to "Category + date + title",
        DATED_SEQ_TEMPLATE to "Scan + date + number",
        SMART_OCR_TEMPLATE to "OCR title + date",
        BILL_REF_TEMPLATE to "Category + invoice/ref + date"
    )

    private val REF_REGEX = Regex(
        """(?i)(?:invoice|inv|bill|receipt|ref(?:erence)?|order|doc|ack(?:nowledg(?:e)?ment)?)\s*(?:no\.?|number|#|:|-)?\s*[:#-]?\s*([A-Z0-9][A-Z0-9/\-]{2,20})"""
    )
    private val DATE_ISO_REGEX = Regex("""\b(20\d{2})[-/](\d{1,2})[-/](\d{1,2})\b""")
    private val DATE_DMY_REGEX = Regex("""\b(\d{1,2})[-/](\d{1,2})[-/](20\d{2})\b""")

    fun extractReferenceNumber(ocrText: String): String? {
        if (ocrText.isBlank()) return null
        val match = REF_REGEX.find(ocrText) ?: return null
        val raw = match.groupValues.getOrNull(1)?.trim() ?: return null
        val cleaned = raw.replace(Regex("[^A-Za-z0-9-]"), "-").replace(Regex("-+"), "-").trim('-')
        return cleaned.takeIf { it.length >= 3 && it.any(Char::isDigit) }
    }

    fun extractDateHint(ocrText: String): String? {
        if (ocrText.isBlank()) return null
        DATE_ISO_REGEX.find(ocrText)?.let { m ->
            val y = m.groupValues[1]
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            if (mo in 1..12 && d in 1..31) {
                return "%s-%02d-%02d".format(Locale.US, y, mo, d)
            }
        }
        DATE_DMY_REGEX.find(ocrText)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val y = m.groupValues[3]
            if (mo in 1..12 && d in 1..31) {
                return "%s-%02d-%02d".format(Locale.US, y, mo, d)
            }
        }
        return null
    }

    fun formatFileName(
        template: String,
        title: String,
        category: String = "Scan",
        ocrText: String = "",
        sequenceNumber: Int = 1,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val activeTemplate = template.trim().ifBlank { DEFAULT_TEMPLATE }
        val dateStr = extractDateHint(ocrText)
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val timeStr = SimpleDateFormat("HHmm", Locale.US).format(Date(nowMillis))
        val ocrTitle = OcrTitleSuggester.suggest(ocrText)?.ifBlank { null } ?: title
        val ref = extractReferenceNumber(ocrText) ?: "REF$sequenceNumber"
        val cleanCategory = category.trim().ifBlank { "Scan" }
        val seqStr = sequenceNumber.coerceAtLeast(1).toString().padStart(2, '0')

        val expanded = activeTemplate
            .replace("{title}", title.trim().ifBlank { "papersnap-scan" })
            .replace("{category}", cleanCategory)
            .replace("{date}", dateStr)
            .replace("{time}", timeStr)
            .replace("{seq}", seqStr)
            .replace("{ocr_title}", ocrTitle.trim().ifBlank { title.ifBlank { "scan" } })
            .replace("{ref}", ref)

        return sanitizeFileName(expanded).take(80).trim('-')
            .ifBlank { sanitizeFileName(title) }
    }

    fun resolveTemplateForFolder(
        folderId: String?,
        folderTemplates: Map<String, String>,
        defaultTemplate: String
    ): String {
        val custom = folderId?.let { folderTemplates[it]?.trim() }
        return if (!custom.isNullOrEmpty()) custom else defaultTemplate.trim().ifBlank { DEFAULT_TEMPLATE }
    }
}
