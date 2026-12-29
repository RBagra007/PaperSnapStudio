package com.papersnap.studio.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin formatter for persisting scanned QR & barcode details into a human-readable `.txt` file.
 */
object QrTextLogFormatter {
    const val LOG_FILE_NAME = "papersnap_qr_scans.txt"

    fun formatEntry(
        typeLabel: String,
        value: String,
        displayValue: String = value,
        timestampMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val cleanValue = value.trim()
        val cleanDisplay = displayValue.trim()
        val fmt = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", locale).apply {
            this.timeZone = timeZone
        }
        val stamp = fmt.format(Date(timestampMillis))
        val safeLabel = typeLabel.trim().ifBlank { "QR Code" }
        return buildString {
            append("=== ").append(stamp).append(" | ").append(safeLabel).append(" ===\n")
            if (cleanDisplay.isNotEmpty() && cleanDisplay != cleanValue) {
                append(cleanDisplay).append('\n')
                append("Raw: ").append(cleanValue).append('\n')
            } else {
                append(cleanValue).append('\n')
            }
            append('\n')
        }
    }

    fun countEntries(logContent: String): Int =
        logContent.lineSequence().count { it.startsWith("=== ") && it.endsWith(" ===") }

    fun splitEntries(logContent: String): List<String> {
        if (logContent.isBlank()) return emptyList()
        val blocks = mutableListOf<String>()
        val current = StringBuilder()
        for (line in logContent.lineSequence()) {
            if (line.startsWith("=== ") && line.endsWith(" ===") && current.isNotEmpty()) {
                val block = current.toString().trim()
                if (block.isNotEmpty()) blocks.add(block)
                current.clear()
            }
            if (current.isNotEmpty() || line.isNotBlank()) {
                current.append(line).append('\n')
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) blocks.add(tail)
        return blocks
    }

    fun containsValue(logContent: String, value: String): Boolean {
        val needle = value.trim()
        if (needle.isEmpty() || logContent.isBlank()) return false
        return splitEntries(logContent).any { block ->
            block.lineSequence().any { line ->
                val trimmed = line.trim()
                trimmed == needle || trimmed == "Raw: $needle"
            }
        }
    }

    fun filterEntries(logContent: String, query: String): String {
        val needle = query.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return logContent.trimEnd()
        return splitEntries(logContent)
            .filter { it.lowercase(Locale.ROOT).contains(needle) }
            .joinToString(separator = "\n\n")
    }
}
