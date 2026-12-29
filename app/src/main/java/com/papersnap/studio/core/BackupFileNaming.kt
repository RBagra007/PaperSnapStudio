package com.papersnap.studio.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Formats timestamped `.papersnap.backup` archive filenames using preset or custom
 * placeholder patterns so automatic and manual backups stay organized without overwriting.
 */
object BackupFileNaming {

    const val BACKUP_EXTENSION = ".papersnap.backup"

    const val DEFAULT_TEMPLATE = "papersnap_backup_{timestamp}"
    const val DATE_TIME_TEMPLATE = "PaperSnap_{date}_{time}"
    const val COMPACT_TEMPLATE = "backup_{compact_ts}"
    const val READABLE_TEMPLATE = "PaperSnap_{readable}"
    const val DAILY_TEMPLATE = "papersnap_{date}"

    val presetTemplates: List<Pair<String, String>> = listOf(
        DEFAULT_TEMPLATE to "Timestamp",
        DATE_TIME_TEMPLATE to "Date + Time",
        COMPACT_TEMPLATE to "Compact",
        READABLE_TEMPLATE to "Readable",
        DAILY_TEMPLATE to "Date only"
    )

    fun formatBackupFileName(
        template: String,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val now = Date(nowMillis)
        fun fmt(pattern: String): String = SimpleDateFormat(pattern, Locale.US).apply {
            this.timeZone = timeZone
        }.format(now)

        val rawTemplate = template
            .trim()
            .removeSuffix(BACKUP_EXTENSION)
            .ifBlank { DEFAULT_TEMPLATE }

        val expanded = rawTemplate
            .replace("{timestamp}", fmt("yyyy-MM-dd_HH-mm-ss"))
            .replace("{date}", fmt("yyyy-MM-dd"))
            .replace("{time}", fmt("HHmmss"))
            .replace("{compact_ts}", fmt("yyyyMMdd_HHmmss"))
            .replace("{readable}", fmt("ddMMMyyyy_hh-mma"))
            .replace("{year}", fmt("yyyy"))
            .replace("{month}", fmt("MM"))
            .replace("{day}", fmt("dd"))

        val base = expanded
            .replace(Regex("[\\\\/:*?\"<>|]"), "-")
            .trim()
            .replace(Regex("\\s+"), "_")
            .replace(Regex("_+"), "_")
            .trim('-', '_', '.')
            .take(80)
            .ifBlank { "papersnap_backup_${fmt("yyyy-MM-dd_HH-mm-ss")}" }

        return "$base$BACKUP_EXTENSION"
    }
}
