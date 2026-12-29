package com.papersnap.studio.core

/**
 * Pure-Kotlin accent color theme options applied dynamically across Light & Dark palettes.
 */
enum class AccentTheme(
    val wireValue: String,
    val label: String,
    val lightPrimary: Long,
    val lightDarkHeader: Long,
    val lightSoftBg: Long,
    val lightBorder: Long,
    val lightSoftInk: Long,
    val lightHandle: Long,
    val darkPrimary: Long,
    val darkHeader: Long,
    val darkSoftBg: Long,
    val darkBorder: Long,
    val darkSoftInk: Long
) {
    EMERALD(
        wireValue = "emerald",
        label = "Emerald",
        lightPrimary = 0xFF146B57,
        lightDarkHeader = 0xFF102B27,
        lightSoftBg = 0xFFE3F3ED,
        lightBorder = 0xFFC6E5D9,
        lightSoftInk = 0xFF155642,
        lightHandle = 0xFF27D99A,
        darkPrimary = 0xFF1F9A7B,
        darkHeader = 0xFF0A1D1A,
        darkSoftBg = 0xFF163830,
        darkBorder = 0xFF2A5B4E,
        darkSoftInk = 0xFF8BEBC6
    ),
    ROYAL_BLUE(
        wireValue = "royal_blue",
        label = "Royal Blue",
        lightPrimary = 0xFF1D4ED8,
        lightDarkHeader = 0xFF0F1E4A,
        lightSoftBg = 0xFFE8F0FE,
        lightBorder = 0xFFC2D6FB,
        lightSoftInk = 0xFF1E3A8A,
        lightHandle = 0xFF60A5FA,
        darkPrimary = 0xFF3B82F6,
        darkHeader = 0xFF0A142E,
        darkSoftBg = 0xFF172554,
        darkBorder = 0xFF2B458C,
        darkSoftInk = 0xFF93C5FD
    ),
    WARM_AMBER(
        wireValue = "warm_amber",
        label = "Amber",
        lightPrimary = 0xFFB45309,
        lightDarkHeader = 0xFF3B1F09,
        lightSoftBg = 0xFFFEF3C7,
        lightBorder = 0xFFFCD34D,
        lightSoftInk = 0xFF92400E,
        lightHandle = 0xFFF59E0B,
        darkPrimary = 0xFFD97706,
        darkHeader = 0xFF261406,
        darkSoftBg = 0xFF3D230B,
        darkBorder = 0xFF6B3E13,
        darkSoftInk = 0xFFFCD34D
    ),
    SLATE(
        wireValue = "slate",
        label = "Slate",
        lightPrimary = 0xFF334155,
        lightDarkHeader = 0xFF0F172A,
        lightSoftBg = 0xFFE2E8F0,
        lightBorder = 0xFFCBD5E1,
        lightSoftInk = 0xFF1E293B,
        lightHandle = 0xFF94A3B8,
        darkPrimary = 0xFF64748B,
        darkHeader = 0xFF0B1120,
        darkSoftBg = 0xFF1E293B,
        darkBorder = 0xFF334155,
        darkSoftInk = 0xFFCBD5E1
    ),
    ROSE(
        wireValue = "rose",
        label = "Rose",
        lightPrimary = 0xFFBE123C,
        lightDarkHeader = 0xFF4C0519,
        lightSoftBg = 0xFFFFE4E6,
        lightBorder = 0xFFFECDD3,
        lightSoftInk = 0xFF9F1239,
        lightHandle = 0xFFFB7185,
        darkPrimary = 0xFFE11D48,
        darkHeader = 0xFF2E0511,
        darkSoftBg = 0xFF4C0A1D,
        darkBorder = 0xFF7D1531,
        darkSoftInk = 0xFFFDA4AF
    );

    companion object {
        fun fromWire(value: String?): AccentTheme =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: EMERALD
    }
}
