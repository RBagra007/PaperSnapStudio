package com.papersnap.studio.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ExpiryUrgency {
    NONE,
    OK,
    UPCOMING_30D,
    SOON_7D,
    EXPIRED
}

data class ExpiryStatus(
    val urgency: ExpiryUrgency,
    val badgeText: String,
    val daysLeft: Int
)

/**
 * Pure-Kotlin helper for document expiry countdown badges, reminder scheduling windows
 * (30 days before, 7 days before, and expiry day at 9:00 AM local time), and backup reminders.
 */
object ExpiryReminderHelper {

    fun formatDate(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        fmt.timeZone = timeZone
        return fmt.format(Date(millis))
    }

    fun formatShortDate(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val fmt = SimpleDateFormat("dd MMM", Locale.US)
        fmt.timeZone = timeZone
        return fmt.format(Date(millis))
    }

    fun daysUntilExpiry(
        expiryDateMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val startNow = startOfDayMillis(nowMillis, timeZone)
        val startExp = startOfDayMillis(expiryDateMillis, timeZone)
        return ((startExp - startNow) / 86_400_000L).toInt()
    }

    fun computeStatus(
        expiryDateMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExpiryStatus {
        if (expiryDateMillis == null || expiryDateMillis <= 0L) {
            return ExpiryStatus(ExpiryUrgency.NONE, "", 0)
        }
        val days = daysUntilExpiry(expiryDateMillis, nowMillis, timeZone)
        return when {
            days < 0 -> ExpiryStatus(ExpiryUrgency.EXPIRED, "Expired ${-days}d", days)
            days == 0 -> ExpiryStatus(ExpiryUrgency.SOON_7D, "Expires today", 0)
            days <= 7 -> ExpiryStatus(ExpiryUrgency.SOON_7D, "${days}d left", days)
            days <= 30 -> ExpiryStatus(ExpiryUrgency.UPCOMING_30D, "Exp ${formatShortDate(expiryDateMillis, timeZone)}", days)
            else -> ExpiryStatus(ExpiryUrgency.OK, "Exp ${formatShortDate(expiryDateMillis, timeZone)}", days)
        }
    }

    /**
     * Returns upcoming `(daysBefore, triggerEpochMillis)` reminders at 09:00 local time.
     */
    fun computeReminderTriggerTimes(
        expiryDateMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Pair<Int, Long>> {
        val offsets = listOf(30, 7, 0)
        return buildList {
            for (daysBefore in offsets) {
                val cal = Calendar.getInstance(timeZone).apply {
                    timeInMillis = expiryDateMillis
                    add(Calendar.DAY_OF_YEAR, -daysBefore)
                    set(Calendar.HOUR_OF_DAY, 9)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (cal.timeInMillis > nowMillis + 60_000L) {
                    add(daysBefore to cal.timeInMillis)
                }
            }
        }
    }

    fun effectiveBackupIntervalDays(settings: AppSettings): Int =
        if (settings.autoBackupEnabled) settings.autoBackupDays.coerceAtLeast(1) else settings.backupReminderDays

    fun isBackupOverdue(
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val intervalDays = effectiveBackupIntervalDays(settings)
        if (intervalDays <= 0) return false
        val last = settings.lastBackupMillis
        if (last <= 0L) return true
        val elapsedMs = (nowMillis - last).coerceAtLeast(0L)
        return elapsedMs >= intervalDays.toLong() * 86_400_000L
    }

    fun nextBackupReminderMillis(
        reminderDays: Int,
        lastBackupMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (reminderDays <= 0) return null
        val base = if (lastBackupMillis > 0L) lastBackupMillis else nowMillis
        val candidate = base + reminderDays.toLong() * 86_400_000L
        return if (candidate > nowMillis + 60_000L) candidate else nowMillis + 86_400_000L
    }

    fun formatLastBackup(lastBackupMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (lastBackupMillis <= 0L) return "Never"
        return DocumentLibraryCodec.formatTimestamp(lastBackupMillis, nowMillis)
    }

    /** Snoozes an expiry reminder forward by [days] from today or the current expiry date (whichever is later). */
    fun snoozeByDays(
        currentExpiryMillis: Long,
        days: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val base = maxOf(startOfDayMillis(currentExpiryMillis, timeZone), startOfDayMillis(nowMillis, timeZone))
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = base
            add(Calendar.DAY_OF_YEAR, days.coerceAtLeast(1))
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /** Advances a yearly-repeating expiry date forward by 1 calendar year. */
    fun advanceOneYear(
        currentExpiryMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long = Calendar.getInstance(timeZone).apply {
        timeInMillis = currentExpiryMillis
        add(Calendar.YEAR, 1)
    }.timeInMillis

    private fun startOfDayMillis(millis: Long, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
