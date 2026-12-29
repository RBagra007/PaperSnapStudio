package com.papersnap.studio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.ExpiryReminderHelper
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Expiry renewal checklist showing all documents with expiry dates, completion checkboxes,
 * and 1-tap offline `.ics` calendar export.
 */
@Composable
fun ExpiryChecklistDialog(
    documents: List<SavedDocument>,
    onToggleRenewed: (String, Boolean) -> Unit,
    onExportIcs: () -> Unit,
    onDismiss: () -> Unit
) {
    val expiringDocs = remember(documents) {
        documents
            .filter { !it.isTrashed && it.expiryDateMillis != null }
            .sortedWith(compareBy<SavedDocument> { it.renewedAtMillis != null }.thenBy { it.expiryDateMillis ?: Long.MAX_VALUE })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Expiry Renewal Checklist", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (expiringDocs.isEmpty()) {
                    Text(
                        "No documents have expiry dates set yet. Open a document menu (⋮) → Set expiry to track passports, insurance, licences, or warranties.",
                        fontSize = 12.sp,
                        color = PaperSnapColors.InkMuted
                    )
                } else {
                    expiringDocs.forEach { doc ->
                        val renewed = doc.renewedAtMillis != null
                        val dateLabel = doc.expiryDateMillis?.let { ExpiryReminderHelper.formatDate(it) }.orEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = renewed,
                                onCheckedChange = { onToggleRenewed(doc.id, it) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (renewed) PaperSnapColors.InkMuted else PaperSnapColors.InkPrimary,
                                    textDecoration = if (renewed) TextDecoration.LineThrough else TextDecoration.None
                                )
                                Text(
                                    text = if (renewed) "Renewed · $dateLabel" else "Expires: $dateLabel",
                                    fontSize = 11.sp,
                                    color = if (renewed) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (expiringDocs.any { it.renewedAtMillis == null }) {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    onClick = onExportIcs
                ) {
                    Text("Export .ICS", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = PaperSnapColors.InkPrimary) }
        }
    )
}
