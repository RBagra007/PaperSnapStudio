package com.papersnap.studio.core

enum class StampShape(val wireValue: String, val label: String) {
    CIRCLE("circle", "Circle Seal"),
    SQUARE("square", "Square Box"),
    DOUBLE_RECT("double_rect", "Double Border");

    companion object {
        fun fromWire(value: String?): StampShape =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: CIRCLE
    }
}

/**
 * Pure-Kotlin specification for generating crisp transparent-background office rubber stamps
 * and circular seals.
 */
data class RubberStampSpec(
    val name: String = "Office Seal",
    val topText: String = "PAPERSNAP STUDIO",
    val centerText: String = "APPROVED",
    val bottomText: String = "VERIFIED COPY",
    val shape: StampShape = StampShape.CIRCLE,
    val colorArgb: Long = 0xFFB42318L,
    val includeDate: Boolean = true
)
