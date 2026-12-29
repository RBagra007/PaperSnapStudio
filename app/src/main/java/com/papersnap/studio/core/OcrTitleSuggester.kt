package com.papersnap.studio.core

/**
 * Pure-Kotlin helper that suggests a concise, clean document title from recognized OCR text.
 */
object OcrTitleSuggester {
    private val whitespaceRegex = Regex("\\s+")
    private val ignoredPrefixes = listOf("http://", "https://", "www.", "page ", "tel:", "fax:", "gstin:", "cin:")

    fun suggest(ocrText: String): String? {
        if (ocrText.isBlank()) return null
        val lines = ocrText.lineSequence()
            .map { it.trim().replace(whitespaceRegex, " ") }
            .filter { it.length in 4..70 }

        for (line in lines) {
            val lower = line.lowercase()
            if (ignoredPrefixes.any { lower.startsWith(it) }) continue
            val letters = line.count { it.isLetter() }
            if (letters < 3) continue
            val clean = line.trim(' ', '-', ':', '|', '.', ',', '_', '/')
            if (clean.length < 4) continue
            return if (clean.length > 36) clean.take(36).trimEnd() else clean
        }
        return null
    }
}
