package com.papersnap.studio.core

data class QrScanEntry(
    val timestamp: String,
    val typeLabel: String,
    val displayValue: String,
    val rawValue: String,
    val count: Int = 1
)

/**
 * Pure-Kotlin parser and CSV/XLSX exporter for batch QR & barcode inventory logs
 * saved in `papersnap_qr_scans.txt`.
 */
object QrInventoryExporter {

    fun parseEntries(logContent: String, groupDuplicates: Boolean = false): List<QrScanEntry> {
        val rawBlocks = QrTextLogFormatter.splitEntries(logContent)
        val parsed = rawBlocks.mapNotNull { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return@mapNotNull null
            val header = lines.first()
            var ts = ""
            var typeLabel = "QR Code"
            if (header.startsWith("=== ") && header.endsWith(" ===")) {
                val inner = header.removePrefix("=== ").removeSuffix(" ===")
                val parts = inner.split("|", limit = 2)
                ts = parts.getOrNull(0)?.trim().orEmpty()
                typeLabel = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "QR Code" }
            }
            val bodyLines = if (header.startsWith("=== ")) lines.drop(1) else lines
            val rawLine = bodyLines.firstOrNull { it.startsWith("Raw: ") }
            val rawVal = rawLine?.removePrefix("Raw: ")?.trim()
                ?: bodyLines.joinToString(" ").trim()
            val displayVal = if (rawLine != null) {
                bodyLines.filterNot { it === rawLine }.joinToString(" ").trim().ifBlank { rawVal }
            } else {
                rawVal
            }
            if (rawVal.isEmpty() && displayVal.isEmpty()) return@mapNotNull null
            QrScanEntry(
                timestamp = ts,
                typeLabel = typeLabel,
                displayValue = displayVal,
                rawValue = rawVal,
                count = 1
            )
        }
        if (!groupDuplicates) return parsed

        val grouped = LinkedHashMap<String, QrScanEntry>()
        for (entry in parsed) {
            val key = "${entry.typeLabel}|${entry.rawValue}"
            val existing = grouped[key]
            if (existing == null) {
                grouped[key] = entry
            } else {
                grouped[key] = existing.copy(
                    count = existing.count + 1,
                    timestamp = entry.timestamp.ifBlank { existing.timestamp }
                )
            }
        }
        return grouped.values.toList()
    }

    fun toRows(entries: List<QrScanEntry>, includeCount: Boolean = true): List<List<String>> {
        val header = if (includeCount) {
            listOf("S.No", "Timestamp", "Type", "Qty / Scans", "Display Value", "Raw Payload")
        } else {
            listOf("S.No", "Timestamp", "Type", "Display Value", "Raw Payload")
        }
        val rows = mutableListOf(header)
        entries.forEachIndexed { idx, e ->
            val base = mutableListOf(
                (idx + 1).toString(),
                e.timestamp,
                e.typeLabel
            )
            if (includeCount) base.add(e.count.toString())
            base.add(e.displayValue)
            base.add(e.rawValue)
            rows.add(base)
        }
        return rows
    }

    fun toCsv(entries: List<QrScanEntry>, includeCount: Boolean = true): String {
        val rows = toRows(entries, includeCount)
        return rows.joinToString(separator = "\n") { row ->
            row.joinToString(separator = ",") { cell -> escapeCsvCell(cell) }
        }
    }

    fun toXlsxBytes(entries: List<QrScanEntry>, includeCount: Boolean = true): ByteArray =
        OoxmlExporter.exportXlsx(
            sheetName = "QR Inventory",
            rows = toRows(entries, includeCount)
        )

    private fun escapeCsvCell(raw: String): String {
        val needsQuote = raw.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        val escaped = raw.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }
}
