package com.papersnap.studio.core

/**
 * Exports multi-page OCR text into clean plain text (`.txt`) or Markdown (`.md`) with headings.
 */
object DocumentTextExporter {

    fun toPlainText(docTitle: String, pages: List<DocumentPage>): String = buildString {
        appendLine(docTitle.ifBlank { "PaperSnap Document" })
        appendLine("=".repeat(docTitle.length.coerceIn(12, 48)))
        appendLine()
        pages.forEachIndexed { idx, p ->
            appendLine("--- Page ${idx + 1}: ${p.name} ---")
            appendLine(p.text.trim().ifEmpty { "(No OCR text yet)" })
            appendLine()
        }
    }.trimEnd() + "\n"

    fun toMarkdown(docTitle: String, pages: List<DocumentPage>): String = buildString {
        appendLine("# ${docTitle.ifBlank { "PaperSnap Document" }}")
        appendLine()
        pages.forEachIndexed { idx, p ->
            val heading = p.bookmarkTitle.ifBlank { p.name }
            appendLine("## Page ${idx + 1} — $heading")
            appendLine()
            appendLine(p.text.trim().ifEmpty { "*No OCR text yet*" })
            appendLine()
        }
    }.trimEnd() + "\n"
}
