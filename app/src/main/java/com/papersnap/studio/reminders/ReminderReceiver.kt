package com.papersnap.studio.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.papersnap.studio.MainActivity
import com.papersnap.studio.R
import com.papersnap.studio.core.BackupFileNaming
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.data.AutoBackupKeystore
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.data.SafFolderWriter
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.math.abs

/**
 * Receives offline expiry/backup alarms and BOOT_COMPLETED broadcasts to show local
 * notifications, execute scheduled timestamped encrypted auto-backups, and re-schedule
 * persisted reminders after device restarts.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ReminderScheduler.ACTION_EXPIRY_REMINDER -> {
                val docId = intent.getStringExtra(ReminderScheduler.EXTRA_DOC_ID) ?: return
                val title = intent.getStringExtra(ReminderScheduler.EXTRA_DOC_TITLE).orEmpty().ifBlank { "Document" }
                val daysBefore = intent.getIntExtra(ReminderScheduler.EXTRA_DAYS_BEFORE, 0)
                val body = when (daysBefore) {
                    0 -> "\"$title\" expires today. Open PaperSnap to review or renew."
                    else -> "\"$title\" expires in $daysBefore days. Open PaperSnap to check."
                }
                showNotification(
                    context = context,
                    channelId = ReminderScheduler.CHANNEL_EXPIRY,
                    notificationId = 20_000 + (abs(docId.hashCode()) % 10_000) + daysBefore,
                    title = "Document Expiry Reminder",
                    body = body,
                    openDocId = docId
                )
            }

            ReminderScheduler.ACTION_BACKUP_REMINDER -> {
                val pending = goAsync()
                Thread {
                    try {
                        handleBackupAlarm(context)
                    } finally {
                        pending.finish()
                    }
                }.start()
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                val pending = goAsync()
                Thread {
                    try {
                        val settingsFile = File(context.filesDir, "settings.json")
                        val libraryFile = File(context.filesDir, "library.json")
                        val settings = if (settingsFile.exists()) {
                            DocumentLibraryCodec.decodeSettings(settingsFile.readText(Charsets.UTF_8))
                        } else {
                            return@Thread
                        }
                        val docs = if (libraryFile.exists()) {
                            runCatching {
                                DocumentLibraryCodec.decodeLibrary(libraryFile.readText(Charsets.UTF_8)).documents
                            }.getOrDefault(emptyList())
                        } else {
                            emptyList()
                        }
                        ReminderScheduler.rescheduleAll(context, docs, settings)
                    } finally {
                        pending.finish()
                    }
                }.start()
            }
        }
    }

    private fun handleBackupAlarm(context: Context) {
        val settingsFile = File(context.filesDir, "settings.json")
        val settings = if (settingsFile.exists()) {
            DocumentLibraryCodec.decodeSettings(settingsFile.readText(Charsets.UTF_8))
        } else {
            null
        }
        val folderUri = settings?.defaultSaveFolderUri
        val pw = if (settings?.autoBackupEnabled == true) AutoBackupKeystore.loadPassword(context) else null

        if (settings != null && settings.autoBackupEnabled && !folderUri.isNullOrBlank() && pw != null) {
            val now = System.currentTimeMillis()
            val fileName = BackupFileNaming.formatBackupFileName(settings.backupFileNameTemplate, now)
            val repo = PageRepository(context.applicationContext)
            val result = SafFolderWriter.writeStreamToTree(
                context = context,
                treeUriString = folderUri,
                fileName = fileName,
                mimeType = "application/octet-stream"
            ) { out ->
                runBlocking {
                    repo.createEncryptedBackupToStream(pw, out)
                }
            }
            if (result.isSuccess) {
                val pruned = if (settings.autoBackupKeepCount > 0) {
                    SafFolderWriter.pruneOldBackups(context, folderUri, settings.autoBackupKeepCount)
                } else 0
                val updated = settings.copy(lastBackupMillis = now)
                runCatching {
                    settingsFile.writeText(DocumentLibraryCodec.encodeSettings(updated), Charsets.UTF_8)
                }
                ReminderScheduler.scheduleBackupReminder(context, updated)
                val pruneNote = if (pruned > 0) " (removed $pruned old)" else ""
                showNotification(
                    context = context,
                    channelId = ReminderScheduler.CHANNEL_BACKUP,
                    notificationId = 90_002,
                    title = "Auto-Backup Saved",
                    body = "Saved $fileName$pruneNote to ${settings.defaultSaveFolderLabel ?: "your default folder"}.",
                    openDocId = null
                )
            } else {
                ReminderScheduler.scheduleBackupReminder(context, settings)
                showNotification(
                    context = context,
                    channelId = ReminderScheduler.CHANNEL_BACKUP,
                    notificationId = 90_002,
                    title = "Auto-Backup Needs Attention",
                    body = "Could not write to ${settings.defaultSaveFolderLabel ?: "default folder"}. Open PaperSnap to check folder access.",
                    openDocId = null
                )
            }
            return
        }

        if (settings != null) {
            ReminderScheduler.scheduleBackupReminder(context, settings)
        }
        showNotification(
            context = context,
            channelId = ReminderScheduler.CHANNEL_BACKUP,
            notificationId = 90_002,
            title = "PaperSnap Backup Reminder",
            body = "Save a fresh encrypted local backup of your scanned documents.",
            openDocId = null
        )
    }

    private fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        openDocId: String?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ReminderScheduler.ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openDocId != null) {
                action = MainActivity.ACTION_OPEN_DOC
                putExtra(MainActivity.EXTRA_DOC_ID, openDocId)
            }
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
