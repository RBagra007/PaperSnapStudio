package com.papersnap.studio.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.papersnap.studio.MainActivity
import com.papersnap.studio.R

/**
 * Home-screen quick-scan widget providing 1-tap access to Document Camera and ID Card mode.
 */
class PaperSnapWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val scanPending = buildActionPendingIntent(context, ACTION_QUICK_SCAN, requestCode = 1001)
        val idPending = buildActionPendingIntent(context, ACTION_SCAN_ID, requestCode = 1002)
        val qrPending = buildActionPendingIntent(context, ACTION_SCAN_QR, requestCode = 1003)

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_papersnap).apply {
                setOnClickPendingIntent(R.id.widget_btn_scan, scanPending)
                setOnClickPendingIntent(R.id.widget_btn_id, idPending)
                setOnClickPendingIntent(R.id.widget_btn_qr, qrPending)
                setOnClickPendingIntent(R.id.widget_title, scanPending)
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildActionPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_QUICK_SCAN = "com.papersnap.studio.ACTION_QUICK_SCAN"
        const val ACTION_SCAN_ID = "com.papersnap.studio.ACTION_SCAN_ID"
        const val ACTION_SCAN_QR = "com.papersnap.studio.ACTION_SCAN_QR"
    }
}
