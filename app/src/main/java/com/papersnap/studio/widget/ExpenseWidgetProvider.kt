package com.papersnap.studio.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.papersnap.studio.MainActivity
import com.papersnap.studio.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home-screen widget showing the current month's scanned bill spend and detected GST.
 * Cached in SharedPreferences so updates render instantaneously without waking the DB.
 */
class ExpenseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        const val ACTION_OPEN_EXPENSES = "com.papersnap.studio.ACTION_OPEN_EXPENSES"
        private const val PREFS_NAME = "papersnap_expense_widget"
        private const val KEY_MONTH = "month_label"
        private const val KEY_TOTAL = "month_total"
        private const val KEY_GST = "month_gst"
        private const val KEY_COUNT = "month_count"

        fun saveAndRefresh(
            context: Context,
            monthLabel: String,
            totalAmount: Double,
            gstAmount: Double,
            billCount: Int
        ) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_MONTH, monthLabel)
                .putFloat(KEY_TOTAL, totalAmount.toFloat())
                .putFloat(KEY_GST, gstAmount.toFloat())
                .putInt(KEY_COUNT, billCount)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ExpenseWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateAllWidgets(context, manager, ids)
            }
        }

        private fun updateAllWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val defaultMonth = SimpleDateFormat("MMM yyyy", Locale.US).format(Date()).uppercase(Locale.US)
            val month = prefs.getString(KEY_MONTH, defaultMonth).orEmpty().ifBlank { defaultMonth }
            val total = prefs.getFloat(KEY_TOTAL, 0f).toDouble()
            val gst = prefs.getFloat(KEY_GST, 0f).toDouble()
            val count = prefs.getInt(KEY_COUNT, 0)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_EXPENSES
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                1010,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val totalStr = "₹" + String.format(Locale.US, "%,.2f", total)
            val gstStr = "GST: ₹" + String.format(Locale.US, "%,.2f", gst) + " · $count bill(s)"

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_expense).apply {
                    setTextViewText(R.id.expense_widget_month, month.uppercase(Locale.US))
                    setTextViewText(R.id.expense_widget_total, totalStr)
                    setTextViewText(R.id.expense_widget_gst, gstStr)
                    setOnClickPendingIntent(R.id.expense_widget_root, openPending)
                    setOnClickPendingIntent(R.id.expense_widget_open, openPending)
                }
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
