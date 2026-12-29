package com.papersnap.studio.core

/**
 * Pure-Kotlin heuristic detector that splits tabular OCR text (bills, marksheets,
 * bank statements) into aligned rectangular columns for CSV / Excel export.
 */
data class DetectedTable(
    val headers: List<String>,
    val rows: List<List<String>>
) {
    val columnCount: Int get() = maxOf(headers.size, rows.maxOfOrNull { it.size } ?: 0)
    val isTabular: Boolean get() = columnCount >= 2 && rows.isNotEmpty()
}

object TableGridDetector {

    private val PIPE_SPLIT = Regex("""\s*\|\s*""")
    private val WIDE_SPACE_SPLIT = Regex("""\t+|\s{2,}""")
    private val AMOUNT_LINE = Regex("""^(.+?)\s+((?:₹|Rs\.?|INR|\$)?\s*[0-9][0-9,]*\.?\d{0,2})$""", RegexOption.IGNORE_CASE)

    fun detect(ocrText: String): DetectedTable {
        val rawLines = ocrText.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        if (rawLines.isEmpty()) return DetectedTable(emptyList(), emptyList())

        val parsedRows = rawLines.map { line -> splitRow(line) }
        val multiColRows = parsedRows.filter { it.size >= 2 }
        if (multiColRows.isEmpty()) {
            return DetectedTable(
                headers = listOf("Text"),
                rows = rawLines.map { listOf(it.trim()) }
            )
        }

        val targetCols = multiColRows
            .groupingBy { it.size }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?.coerceIn(2, 12) ?: 2

        val normalized = multiColRows.map { row ->
            when {
                row.size == targetCols -> row
                row.size < targetCols -> row + List(targetCols - row.size) { "" }
                else -> row.take(targetCols - 1) + listOf(row.drop(targetCols - 1).joinToString(" "))
            }
        }

        // First row becomes header when it has mostly text labels (not just numbers)
        val first = normalized.first()
        val firstLooksHeader = normalized.size >= 2 && first.count { cell ->
            cell.any(Char::isLetter)
        } >= (targetCols + 1) / 2
        return if (firstLooksHeader) {
            DetectedTable(headers = first, rows = normalized.drop(1))
        } else {
            DetectedTable(
                headers = (1..targetCols).map { "Col $it" },
                rows = normalized
            )
        }
    }

    fun toCsv(table: DetectedTable): String = buildString {
        fun esc(cell: String): String = "\"${cell.replace("\"", "\"\"")}\""
        if (table.headers.isNotEmpty()) {
            appendLine(table.headers.joinToString(",") { esc(it) })
        }
        table.rows.forEach { row ->
            appendLine(row.joinToString(",") { esc(it) })
        }
    }

    private fun splitRow(line: String): List<String> {
        val trimmed = line.trim()
        if (trimmed.contains('|')) {
            val parts = trimmed.trim('|').split(PIPE_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size >= 2) return parts
        }
        val spaced = trimmed.split(WIDE_SPACE_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
        if (spaced.size >= 2) return spaced

        val amtMatch = AMOUNT_LINE.find(trimmed)
        if (amtMatch != null) {
            val left = amtMatch.groupValues[1].trim()
            val right = amtMatch.groupValues[2].trim()
            if (left.isNotEmpty() && right.isNotEmpty()) return listOf(left, right)
        }
        return listOf(trimmed)
    }
}
