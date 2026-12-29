package com.papersnap.studio.core

/**
 * Pure-Kotlin sensitive field detector for offline OCR text.
 * Helps users spot and redact personal IDs, cards, phone numbers, and emails before sharing.
 * Only masked previews are exposed for UI display so raw secrets are not unnecessarily repeated.
 */
enum class PrivacyFindingKind(val label: String) {
    AADHAAR_LIKE("Aadhaar-like"),
    PAN_LIKE("PAN-like"),
    CARD_LIKE("Card number"),
    PHONE("Phone number"),
    EMAIL("Email")
}

data class PrivacyFinding(
    val kind: PrivacyFindingKind,
    val maskedPreview: String,
    val rawMatch: String
)

object PrivacyDetector {

    private val PAN_REGEX = Regex("""\b([A-Z]{5}\d{4}[A-Z])\b""")
    private val AADHAAR_REGEX = Regex("""\b(\d{4}[\s-]\d{4}[\s-]\d{4}|\d{12})\b""")
    private val CARD_REGEX = Regex("""\b(\d{4}[\s-]\d{4}[\s-]\d{4}[\s-]\d{4}|\d{16})\b""")
    private val EMAIL_REGEX = Regex("""\b([A-Za-z0-9._%+\-]+)@([A-Za-z0-9.\-]+\.[A-Za-z]{2,})\b""")
    private val PHONE_REGEX = Regex("""(?<!\d)(?:\+91[\s-]?)?([6-9]\d{4}[\s-]?\d{5})(?!\d)""")

    fun scanText(text: String): List<PrivacyFinding> {
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<PrivacyFinding>()
        val seenRaw = mutableSetOf<String>()

        fun addFinding(kind: PrivacyFindingKind, raw: String, masked: String) {
            val normalized = raw.replace(Regex("[^A-Za-z0-9@]"), "").uppercase()
            if (seenRaw.add("${kind.name}:$normalized")) {
                results.add(PrivacyFinding(kind, masked, raw))
            }
        }

        // Check card numbers first so 16-digit cards aren't partially matched as 12-digit numbers
        CARD_REGEX.findAll(text).forEach { m ->
            val raw = m.groupValues[1]
            val digits = raw.filter(Char::isDigit)
            if (digits.length == 16 && passesLuhn(digits)) {
                addFinding(PrivacyFindingKind.CARD_LIKE, raw, "XXXX-XXXX-XXXX-${digits.takeLast(4)}")
            }
        }

        PAN_REGEX.findAll(text).forEach { m ->
            val raw = m.groupValues[1]
            addFinding(PrivacyFindingKind.PAN_LIKE, raw, "${raw.take(2)}*****${raw.takeLast(2)}")
        }

        AADHAAR_REGEX.findAll(text).forEach { m ->
            val raw = m.groupValues[1]
            val digits = raw.filter(Char::isDigit)
            if (digits.length == 12 && digits.first() in '2'..'9' && !seenRaw.any { it.startsWith("CARD_LIKE:") && it.contains(digits) }) {
                addFinding(PrivacyFindingKind.AADHAAR_LIKE, raw, "XXXX-XXXX-${digits.takeLast(4)}")
            }
        }

        EMAIL_REGEX.findAll(text).forEach { m ->
            val local = m.groupValues[1]
            val domain = m.groupValues[2]
            val raw = m.value
            val maskedLocal = if (local.length <= 2) "${local.first()}*" else "${local.first()}***${local.last()}"
            addFinding(PrivacyFindingKind.EMAIL, raw, "$maskedLocal@$domain")
        }

        PHONE_REGEX.findAll(text).forEach { m ->
            val raw = m.value.trim()
            val digits = m.groupValues[1].filter(Char::isDigit)
            if (digits.length == 10) {
                addFinding(PrivacyFindingKind.PHONE, raw, "${digits.take(2)}****${digits.takeLast(4)}")
            }
        }

        return results
    }

    /** Matches an OCR line or word token against detected sensitive raw strings. */
    fun containsSensitiveValue(candidateText: String, findings: List<PrivacyFinding>): Boolean {
        if (candidateText.isBlank() || findings.isEmpty()) return false
        val normalizedCandidate = candidateText.replace(Regex("[\\s-]"), "").uppercase()
        return findings.any { f ->
            val target = f.rawMatch.replace(Regex("[\\s-]"), "").uppercase()
            target.length >= 4 && normalizedCandidate.contains(target)
        }
    }

    fun extractSnippet(text: String, query: String, radiusChars: Int = 36): String? {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty() || text.isBlank()) return null
        val singleLine = text.replace(Regex("\\s+"), " ").trim()
        val idx = singleLine.indexOf(cleanQuery, ignoreCase = true)
        if (idx < 0) return null
        val start = (idx - radiusChars).coerceAtLeast(0)
        val end = (idx + cleanQuery.length + radiusChars).coerceAtMost(singleLine.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < singleLine.length) "…" else ""
        return "$prefix${singleLine.substring(start, end)}$suffix"
    }

    private fun passesLuhn(digits: String): Boolean {
        var sum = 0
        var doubleDigit = false
        for (i in digits.length - 1 downTo 0) {
            var d = digits[i] - '0'
            if (doubleDigit) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            doubleDigit = !doubleDigit
        }
        return sum % 10 == 0
    }
}
