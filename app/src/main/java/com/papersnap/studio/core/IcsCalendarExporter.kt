package com.papersnap.studio.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generates RFC 5545 iCalendar (`.ics`) files for document expiry reminders
 * so users can import them offline into Google / Samsung / Apple Calendar.
 */
object IcsCalendarExporter {

    fun buildExpiryCalendar(documents: List<SavedDocument>, nowMillis: Long = System.currentTimeMillis()): String {
        val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        val stampFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val stamp = stampFmt.format(Date(nowMillis))
        val items = documents.filter { !it.isTrashed && it.expiryDateMillis != null && it.renewedAtMillis == null }

        return buildString {
            appendLine("BEGIN:VCALENDAR")
            appendLine("VERSION:2.0")
            appendLine("PRODID:-//PaperSnap Studio//Expiry Reminders//EN")
            appendLine("CALSCALE:GREGORIAN")
            appendLine("METHOD:PUBLISH")
            items.forEach { doc ->
                val expMillis = doc.expiryDateMillis ?: return@forEach
                val day = dateFmt.format(Date(expMillis))
                val nextDay = dateFmt.format(Date(expMillis + 86_400_000L))
                val safeTitle = escapeIcs("Expiry: ${doc.title}")
                val safeDesc = escapeIcs("PaperSnap Studio reminder to renew ${doc.title}. Tags: ${doc.tags.joinToString(", ")}")
                appendLine("BEGIN:VEVENT")
                appendLine("UID:${doc.id}@papersnap.studio")
                appendLine("DTSTAMP:$stamp")
                appendLine("DTSTART;VALUE=DATE:$day")
                appendLine("DTEND;VALUE=DATE:$nextDay")
                appendLine("SUMMARY:$safeTitle")
                appendLine("DESCRIPTION:$safeDesc")
                appendLine("BEGIN:VALARM")
                appendLine("ACTION:DISPLAY")
                appendLine("DESCRIPTION:$safeTitle in 7 days")
                appendLine("TRIGGER:-P7D")
                appendLine("END:VALARM")
                appendLine("BEGIN:VALARM")
                appendLine("ACTION:DISPLAY")
                appendLine("DESCRIPTION:$safeTitle today")
                appendLine("TRIGGER:PT9H")
                appendLine("END:VALARM")
                appendLine("END:VEVENT")
            }
            appendLine("END:VCALENDAR")
        }
    }

    private fun escapeIcs(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace(";", "\\;")
        .replace(",", "\\,")
}
