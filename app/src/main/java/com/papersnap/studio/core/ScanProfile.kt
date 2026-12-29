package com.papersnap.studio.core

/**
 * One-tap workflow profiles that bundle common filter, export size cap,
 * auto-OCR, folder target, and tag defaults for frequent scanning tasks.
 */
enum class ScanProfile(
    val wireValue: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val defaultFilter: EnhancementFilter,
    val targetMaxSizeKb: Int = 0,
    val autoOcrAfterSave: Boolean = false,
    val suggestedFolderId: String? = null,
    val suggestedTag: String? = null,
    val suggestSignature: Boolean = false
) {
    GENERAL(
        wireValue = "general",
        label = "General Scan",
        shortLabel = "General",
        description = "Balanced defaults with no size cap",
        defaultFilter = EnhancementFilter.ORIGINAL
    ),
    GOVT_PORTAL(
        wireValue = "govt_portal",
        label = "Govt Portal (200KB)",
        shortLabel = "Govt 200KB",
        description = "Whitepaper filter, 200 KB PDF target & signature reminder",
        defaultFilter = EnhancementFilter.WHITEPAPER,
        targetMaxSizeKb = 200,
        suggestedTag = "Govt",
        suggestSignature = true
    ),
    EXPENSE_BILL(
        wireValue = "expense_bill",
        label = "Expense Bill",
        shortLabel = "Bill",
        description = "Whitepaper filter, auto-OCR, Receipts folder & Bill tag",
        defaultFilter = EnhancementFilter.WHITEPAPER,
        autoOcrAfterSave = true,
        suggestedFolderId = "receipts",
        suggestedTag = "Bills"
    ),
    ID_CARD(
        wireValue = "id_card",
        label = "ID Card",
        shortLabel = "ID Card",
        description = "Color boost filter, IDs folder & IDs tag",
        defaultFilter = EnhancementFilter.COLOR,
        suggestedFolderId = "ids",
        suggestedTag = "IDs"
    ),
    WHITEBOARD(
        wireValue = "whiteboard",
        label = "Whiteboard / Notes",
        shortLabel = "Notes",
        description = "Whiteboard enhancement, auto-OCR & Notes folder",
        defaultFilter = EnhancementFilter.WHITEBOARD,
        autoOcrAfterSave = true,
        suggestedFolderId = "notes",
        suggestedTag = "Notes"
    );

    companion object {
        fun fromWire(value: String?): ScanProfile =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: GENERAL
    }
}
