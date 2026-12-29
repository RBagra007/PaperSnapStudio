package com.papersnap.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.papersnap.studio.core.ExpenseSummary
import java.util.Locale

@Composable
fun ExpenseDashboardDialog(
    summary: ExpenseSummary,
    onDismiss: () -> Unit,
    onExportCsv: () -> Unit
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    fun inr(v: Double) = "₹" + String.format(Locale.US, "%,.2f", v)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Expense & GST Dashboard") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (summary.entries.isEmpty()) {
                    Text(
                        "No receipts with totals found yet. Scan bills/invoices and run OCR to track monthly totals and GST.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Total Spend", style = MaterialTheme.typography.labelSmall)
                            Text(inr(summary.grandTotal), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Column {
                            Text("Detected GST", style = MaterialTheme.typography.labelSmall)
                            Text(inr(summary.totalGst), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text("${summary.entries.size} bill(s) analyzed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()

                    val topMonths = summary.monthlyBuckets.take(6).reversed()
                    val maxVal = topMonths.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1.0) ?: 1.0
                    Text("Monthly Spend", style = MaterialTheme.typography.labelMedium)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        val count = topMonths.size.coerceAtLeast(1)
                        val slotW = size.width / count
                        val barW = (slotW * 0.56f).coerceAtMost(56f)
                        topMonths.forEachIndexed { idx, bucket ->
                            val frac = (bucket.totalAmount / maxVal).toFloat().coerceIn(0.06f, 1f)
                            val cx = idx * slotW + slotW / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(cx - barW / 2f, 0f),
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                            val bh = size.height * frac
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(cx - barW / 2f, size.height - bh),
                                size = Size(barW, bh),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        topMonths.forEach { b ->
                            Text(b.label.take(3), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    HorizontalDivider()
                    Text("Top Vendors", style = MaterialTheme.typography.labelMedium)
                    summary.topVendors.forEach { (vendor, amt) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(vendor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(inr(amt), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (summary.entries.isNotEmpty()) {
                Button(onClick = onExportCsv) { Text("Export CSV") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
