package com.papersnap.studio.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.papersnap.studio.core.AppSettings
import com.papersnap.studio.core.ExpiryReminderHelper
import com.papersnap.studio.core.SavedDocument
import kotlin.math.abs

/**
 * Offline AlarmManager scheduler for document expiry reminders (30d, 7d, and expiry day)
 * and periodic encrypted backup reminders. Uses inexact `setAndAllowWhileIdle` so no special
 * exact-alarm permission is required on Android 12+.
 */
object ReminderScheduler {
    const val CHANNEL_EXPIRY = "papersnap_expiry_reminders"
    const val CHANNEL_BACKUP = "papersnap_backup_reminders"

    const val ACTION_EXPIRY_REMINDER = "com.papersnap.studio.ACTION_EXPIRY_REMINDER"
    const val ACTION_BACKUP_REMINDER = "com.papersnap.studio.ACTION_BACKUP_REMINDER"
    const val EXTRA_DOC_ID = "extra_doc_id"
    const val EXTRA_DOC_TITLE = "extra_doc_title"
    const val EXTRA_DAYS_BEFORE = "extra_days_before"

    private const val BACKUP_REQUEST_CODE = 90_001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EXPIRY,
                "Document expiry reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Offline alerts for Passport, Insurance, RC, and Warranty expiry dates." }
        )
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BACKUP,
                "Backup reminders",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Periodic reminders to save an encrypted local backup." }
        )
    }

    fun scheduleDocumentExpiry(context: Context, doc: SavedDocument) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelDocumentExpiry(context, doc.id)
        if (doc.isTrashed) return
        val expiryMillis = doc.expiryDateMillis ?: return
        val triggers = ExpiryReminderHelper.computeReminderTriggerTimes(expiryMillis)
        for ((daysBefore, triggerAt) in triggers) {
            val pi = buildExpiryPendingIntent(context, doc.id, doc.title, daysBefore)
            runCatching {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancelDocumentExpiry(context: Context, docId: String) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        for (daysBefore in listOf(30, 7, 0)) {
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_EXPIRY_REMINDER
            }
            val pi = PendingIntent.getBroadcast(
                context,
                expiryRequestCode(docId, daysBefore),
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarm.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun scheduleBackupReminder(context: Context, settings: AppSettings) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelBackupReminder(context)
        val intervalDays = ExpiryReminderHelper.effectiveBackupIntervalDays(settings)
        val triggerAt = ExpiryReminderHelper.nextBackupReminderMillis(
            reminderDays = intervalDays,
            lastBackupMillis = settings.lastBackupMillis
        ) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_BACKUP_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            BACKUP_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancelBackupReminder(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_BACKUP_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            BACKUP_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarm.cancel(pi)
            pi.cancel()
        }
    }

    fun rescheduleAll(context: Context, docs: List<SavedDocument>, settings: AppSettings) {
        ensureChannels(context)
        docs.forEach { doc ->
            if (!doc.isTrashed && doc.expiryDateMillis != null) {
                scheduleDocumentExpiry(context, doc)
            } else {
                cancelDocumentExpiry(context, doc.id)
            }
        }
        scheduleBackupReminder(context, settings)
    }

    private fun buildExpiryPendingIntent(
        context: Context,
        docId: String,
        docTitle: String,
        daysBefore: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_EXPIRY_REMINDER
            putExtra(EXTRA_DOC_ID, docId)
            putExtra(EXTRA_DOC_TITLE, docTitle)
            putExtra(EXTRA_DAYS_BEFORE, daysBefore)
        }
        return PendingIntent.getBroadcast(
            context,
            expiryRequestCode(docId, daysBefore),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun expiryRequestCode(docId: String, daysBefore: Int): Int {
        val base = abs(docId.hashCode()) % 20_000
        return 10_000 + base * 3 + when (daysBefore) {
            30 -> 0
            7 -> 1
            else -> 2
        }
    }
}
