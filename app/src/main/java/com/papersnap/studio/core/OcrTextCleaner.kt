package com.papersnap.studio.core

/**
 * Pure-Kotlin OCR post-processing cleanup correcting common optical confusions
 * (`O/0`, `l/I/1`) inside Indian IDs/GSTIN/PAN/IFSC/currency amounts and removing
 * ragged hyphenation or excessive whitespace.
 */
object OcrTextCleaner {

    private val HYPHEN_BREAK = Regex("""([A-Za-z])-\r?\n([A-Za-z])""")
    private val MULTI_SPACES = Regex("""[ \t]{2,}""")
    private val MULTI_BLANKS = Regex("""\n{3,}""")
    private val CURRENCY_AMT = Regex("""(?i)(₹|rs\.?|inr|\$)\s*([0-9OoIl|,]+(?:\.[0-9OoIl]{1,2})?)""")
    private val PAN_LIKE = Regex("""\b([A-Za-z0-9]{5})([0-9OoIl]{4})([A-Za-z0-9])\b""")
    private val GSTIN_LIKE = Regex("""(?i)(gstin\s*[:\-]?\s*)([A-Za-z0-9]{15})""")
    private val IFSC_LIKE = Regex("""(?i)(ifsc\s*[:\-]?\s*)([A-Za-z]{4})([0-9OoIl])([A-Za-z0-9]{6})""")

    fun clean(raw: String): String {
        if (raw.isBlank()) return raw
        var s = raw.replace("\r\n", "\n").replace("\r", "\n")
        s = HYPHEN_BREAK.replace(s) { "${it.groupValues[1]}${it.groupValues[2]}" }

        // Fix digits inside currency values
        s = CURRENCY_AMT.replace(s) { m ->
            val sym = m.groupValues[1]
            val fixed = fixDigits(m.groupValues[2].replace('|', '1'))
            "$sym $fixed"
        }

        // Fix GSTIN zero/O confusion on numeric slots (positions 0-1, 7-10, 12)
        s = GSTIN_LIKE.replace(s) { m ->
            val label = m.groupValues[1]
            val code = m.groupValues[2].uppercase().toCharArray()
            for (idx in listOf(0, 1, 7, 8, 9, 10)) {
                code[idx] = toDigitChar(code[idx])
            }
            "$label${String(code)}"
        }

        // Fix IFSC 5th character (always '0')
        s = IFSC_LIKE.replace(s) { m ->
            val label = m.groupValues[1]
            val bank = m.groupValues[2].uppercase()
            val tail = m.groupValues[4].uppercase()
            "${label}${bank}0$tail"
        }

        // Fix PAN middle 4 numeric digits when surrounded by letters
        s = PAN_LIKE.replace(s) { m ->
            val p1 = m.groupValues[1]
            val p2 = m.groupValues[2]
            val p3 = m.groupValues[3]
            if (p1.all(Char::isLetter) && p3.all(Char::isLetter)) {
                "${p1.uppercase()}${fixDigits(p2)}${p3.uppercase()}"
            } else {
                m.value
            }
        }

        s = s.lines().joinToString("\n") { line ->
            MULTI_SPACES.replace(line.trim(), " ")
        }
        return MULTI_BLANKS.replace(s, "\n\n").trim()
    }

    private fun fixDigits(input: String): String = buildString(input.length) {
        for (ch in input) append(toDigitChar(ch))
    }

    private fun toDigitChar(ch: Char): Char = when (ch) {
        'O', 'o' -> '0'
        'I', 'l', '|' -> '1'
        else -> ch
    }
}
