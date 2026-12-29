package com.papersnap.studio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun PdfCompressorDialog(
    sourceFileName: String,
    sourceSizeBytes: Long,
    needsPassword: Boolean,
    resultFileName: String?,
    resultSizeBytes: Long?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCompress: (targetMaxKb: Int, password: String?) -> Unit,
    onShareResult: () -> Unit,
    onSaveResult: () -> Unit
) {
    val presets = listOf(100, 200, 500, 1024)
    var targetKb by remember { mutableIntStateOf(200) }
    var password by remember { mutableStateOf("") }

    fun fmtSize(bytes: Long): String {
        val kb = bytes / 1024.0
        return if (kb >= 1024.0) String.format(Locale.US, "%.2f MB", kb / 1024.0)
        else String.format(Locale.US, "%.0f KB", kb)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF Size Compressor") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "File: $sourceFileName (${fmtSize(sourceSizeBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Target max size", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { kb ->
                        val label = if (kb >= 1024) "1 MB" else "${kb}KB"
                        FilterChip(
                            selected = targetKb == kb,
                            onClick = { targetKb = kb },
                            label = { Text(label) }
                        )
                    }
                }
                if (needsPassword) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("PDF Password (locked file)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (resultFileName != null && resultSizeBytes != null) {
                    val savedPct = if (sourceSizeBytes > 0L) {
                        ((sourceSizeBytes - resultSizeBytes).coerceAtLeast(0L) * 100L / sourceSizeBytes)
                    } else 0L
                    Text(
                        "Done: $resultFileName — ${fmtSize(resultSizeBytes)} ($savedPct% smaller)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onSaveResult, modifier = Modifier.weight(1f)) {
                            Text("Save PDF")
                        }
                        Button(onClick = onShareResult, modifier = Modifier.weight(1f)) {
                            Text("Share")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (resultFileName == null) {
                Button(
                    enabled = !isBusy && (!needsPassword || password.isNotEmpty()),
                    onClick = { onCompress(targetKb, password.ifEmpty { null }) }
                ) {
                    Text(if (isBusy) "Compressing…" else "Compress")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
