package com.papersnap.studio.core

/**
 * Pure-Kotlin parser extracting structured contact fields from scanned business/visiting
 * card OCR text and formatting standard RFC 6350/3.0 vCard (`.vcf`) output.
 */
data class ParsedBusinessCard(
    val name: String = "",
    val jobTitle: String = "",
    val company: String = "",
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val website: String = "",
    val address: String = ""
) {
    val hasAnyField: Boolean
        get() = name.isNotBlank() || phones.isNotEmpty() || emails.isNotEmpty() || company.isNotBlank()
}

object BusinessCardParser {

    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val URL_REGEX = Regex("""(?i)(?:https?://|www\.)[A-Za-z0-9.\-]+\.[A-Za-z]{2,}(?:/\S*)?""")
    private val PHONE_REGEX = Regex("""(?:\+?\d{1,3}[\s\-]?)?(?:\(?\d{2,5}\)?[\s\-]?)?\d{3,5}[\s\-]?\d{4,6}""")
    private val COMPANY_HINTS = Regex("""(?i)\b(?:pvt\.?|private|ltd\.?|limited|llp|inc\.?|corp\.?|solutions|technologies|services|enterprises|group|studio|bank|hospital|clinic|agency|consult(?:ing|ants?))\b""")
    private val TITLE_HINTS = Regex("""(?i)\b(?:ceo|cto|cfo|coo|director|manager|engineer|developer|designer|founder|owner|partner|doctor|dr\.?|advocate|consultant|officer|executive|head|lead|architect|specialist|sales|marketing|accountant|ca)\b""")
    private val ADDRESS_HINTS = Regex("""(?i)\b(?:road|rd\.?|street|st\.?|sector|plot|floor|tower|plaza|block|marg|nagar|colony|avenue|lane|near|opp\.?|india|pin|mumbai|delhi|bengaluru|bangalore|jaipur|pune|hyderabad|chennai|kolkata|\d{6})\b""")

    fun parse(ocrText: String): ParsedBusinessCard {
        val lines = ocrText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return ParsedBusinessCard()

        val emails = EMAIL_REGEX.findAll(ocrText).map { it.value.lowercase() }.distinct().toList()
        val website = URL_REGEX.findAll(ocrText)
            .map { it.value.trimEnd('.', ',', ';') }
            .firstOrNull { !it.contains("@") }
            .orEmpty()

        val phones = PHONE_REGEX.findAll(ocrText)
            .map { it.value.trim() }
            .filter { candidate ->
                val digits = candidate.filter(Char::isDigit)
                digits.length in 10..13 && !emails.any { it.contains(digits) }
            }
            .distinctBy { it.filter(Char::isDigit).takeLast(10) }
            .toList()

        val addressLines = mutableListOf<String>()
        var company = ""
        var jobTitle = ""
        var name = ""

        lines.forEach { line ->
            val clean = line.replace(EMAIL_REGEX, "").replace(URL_REGEX, "").trim(' ', ',', '|', '•', ':')
            if (clean.isBlank()) return@forEach
            val digitsOnly = clean.filter(Char::isDigit)
            val isMostlyPhone = digitsOnly.length >= 8 && digitsOnly.length * 2 >= clean.replace(" ", "").length
            if (isMostlyPhone) return@forEach

            when {
                ADDRESS_HINTS.containsMatchIn(clean) && clean.length >= 8 -> addressLines.add(clean)
                company.isEmpty() && COMPANY_HINTS.containsMatchIn(clean) -> company = clean
                jobTitle.isEmpty() && TITLE_HINTS.containsMatchIn(clean) -> jobTitle = clean
                name.isEmpty() && clean.length in 3..40 && clean.none { it.isDigit() } && !clean.contains("@") -> name = clean
            }
        }

        if (name.isEmpty()) {
            name = lines.firstOrNull { line ->
                !EMAIL_REGEX.containsMatchIn(line) &&
                    !URL_REGEX.containsMatchIn(line) &&
                    line.filter(Char::isDigit).length < 6 &&
                    line.length in 3..40
            }.orEmpty()
        }

        return ParsedBusinessCard(
            name = name,
            jobTitle = jobTitle,
            company = company,
            phones = phones,
            emails = emails,
            website = website,
            address = addressLines.joinToString(", ")
        )
    }

    fun toVCard(card: ParsedBusinessCard): String = buildString {
        appendLine("BEGIN:VCARD")
        appendLine("VERSION:3.0")
        val fullName = card.name.ifBlank { card.company.ifBlank { "Contact" } }
        appendLine("FN:${escapeVCard(fullName)}")
        val parts = fullName.trim().split(Regex("\\s+"), limit = 2)
        val first = parts.firstOrNull().orEmpty()
        val last = parts.getOrNull(1).orEmpty()
        appendLine("N:${escapeVCard(last)};${escapeVCard(first)};;;")
        if (card.company.isNotBlank()) appendLine("ORG:${escapeVCard(card.company)}")
        if (card.jobTitle.isNotBlank()) appendLine("TITLE:${escapeVCard(card.jobTitle)}")
        card.phones.forEachIndexed { idx, phone ->
            val type = if (idx == 0) "CELL" else "WORK"
            appendLine("TEL;TYPE=$type:${phone.replace(Regex("[^+0-9]"), "")}")
        }
        card.emails.forEach { email ->
            appendLine("EMAIL;TYPE=INTERNET:$email")
        }
        if (card.website.isNotBlank()) {
            val url = if (card.website.startsWith("http", ignoreCase = true)) card.website else "https://${card.website}"
            appendLine("URL:$url")
        }
        if (card.address.isNotBlank()) {
            appendLine("ADR;TYPE=WORK:;;${escapeVCard(card.address)};;;;")
        }
        append("END:VCARD")
    }

    private fun escapeVCard(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\n", " ")
        .replace(";", "\\;")
        .replace(",", "\\,")
}
