package com.papersnap.studio.core

/**
 * Rule-based offline document classifier suggesting folder, tag, and Vault protection
 * purely from local OCR text.
 */
data class ClassificationSuggestion(
    val suggestedFolderId: String?,
    val suggestedTag: String,
    val suggestVaultLock: Boolean = false,
    val reason: String
)

object SmartClassifier {

    private val ID_KEYWORDS = Regex("""(?i)\b(?:aadhaar|uidai|unique identification|permanent account number|income tax department|passport|driving licence|driving license|election commission|voter id|epic no)\b""")
    private val BILL_KEYWORDS = Regex("""(?i)\b(?:tax invoice|gstin|igst|cgst|sgst|invoice no|bill no|electricity bill|water bill|amount due|due date|utility bill)\b""")
    private val MEDICAL_KEYWORDS = Regex("""(?i)\b(?:prescription|rx\b|hospital|clinic|pathology|lab report|diagnosis|doctor|patient name|blood test|discharge summary|pharmacy)\b""")
    private val RECEIPT_KEYWORDS = Regex("""(?i)\b(?:cash memo|subtotal|grand total|receipt|thank you for shopping|paid via|upi ref|pos sale|change due)\b""")
    private val NOTES_KEYWORDS = Regex("""(?i)\b(?:syllabus|chapter|lecture|assignment|homework|exam|theorem|notes|timetable|question paper)\b""")

    fun classify(ocrText: String): ClassificationSuggestion? {
        if (ocrText.isBlank()) return null
        return when {
            ID_KEYWORDS.containsMatchIn(ocrText) -> ClassificationSuggestion(
                suggestedFolderId = "ids",
                suggestedTag = "IDs",
                suggestVaultLock = true,
                reason = "Detected government ID text"
            )
            MEDICAL_KEYWORDS.containsMatchIn(ocrText) -> ClassificationSuggestion(
                suggestedFolderId = null,
                suggestedTag = "Medical",
                suggestVaultLock = false,
                reason = "Detected medical / prescription terms"
            )
            BILL_KEYWORDS.containsMatchIn(ocrText) -> ClassificationSuggestion(
                suggestedFolderId = "bills",
                suggestedTag = "Bills",
                suggestVaultLock = false,
                reason = "Detected invoice / GST / utility bill"
            )
            RECEIPT_KEYWORDS.containsMatchIn(ocrText) -> ClassificationSuggestion(
                suggestedFolderId = "receipts",
                suggestedTag = "Receipts",
                suggestVaultLock = false,
                reason = "Detected receipt / payment terms"
            )
            NOTES_KEYWORDS.containsMatchIn(ocrText) -> ClassificationSuggestion(
                suggestedFolderId = "notes",
                suggestedTag = "Notes",
                suggestVaultLock = false,
                reason = "Detected study / notes terms"
            )
            else -> null
        }
    }
}
