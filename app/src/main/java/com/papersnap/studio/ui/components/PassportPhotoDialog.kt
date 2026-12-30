package com.papersnap.studio.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import com.papersnap.studio.core.ExportResult
import com.papersnap.studio.core.PassportBgTint
import com.papersnap.studio.core.PassportPhotoLayoutEngine
import com.papersnap.studio.core.PassportPhotoPreset
import com.papersnap.studio.core.PassportSheetSize
import kotlin.math.roundToInt

@Composable
fun PassportPhotoDialog(
    pageName: String,
    isBusy: Boolean,
    lastPassportExport: ExportResult? = null,
    onDismiss: () -> Unit,
    onCreateSheet: (PassportPhotoPreset, PassportSheetSize, PassportBgTint, Int) -> Unit,
    onCreateAndOpenPdf: (PassportPhotoPreset, PassportSheetSize, PassportBgTint, Int) -> Unit = { p, s, b, c -> onCreateSheet(p, s, b, c) },
    onOpenLastPdf: () -> Unit = {}
) {
    var preset by remember { mutableStateOf(PassportPhotoPreset.INDIA_EU) }
    var sheet by remember { mutableStateOf(PassportSheetSize.PHOTO_4X6) }
    var bgTint by remember { mutableStateOf(PassportBgTint.ORIGINAL) }
    val fullPlan = remember(preset, sheet) {
        PassportPhotoLayoutEngine.computeSheet(preset, sheet)
    }
    val maxSlots = fullPlan.cells.size.coerceAtLeast(1)
    var copyCount by remember(maxSlots) { mutableIntStateOf(maxSlots) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Passport Photo Sheet") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Source: $pageName — 300 DPI print PDF",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Photo Size", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PassportPhotoPreset.entries.forEach { option ->
                        FilterChip(
                            selected = preset == option,
                            onClick = { preset = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                Text("Print Sheet", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PassportSheetSize.entries.forEach { option ->
                        FilterChip(
                            selected = sheet == option,
                            onClick = { sheet = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                Text("Background Tint", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PassportBgTint.entries.forEach { tint ->
                        FilterChip(
                            selected = bgTint == tint,
                            onClick = { bgTint = tint },
                            label = { Text(tint.label) }
                        )
                    }
                }

                Text(
                    "Copies: $copyCount / $maxSlots (${fullPlan.cols}×${fullPlan.rows} grid)",
                    style = MaterialTheme.typography.labelMedium
                )
                if (maxSlots > 1) {
                    Slider(
                        value = copyCount.toFloat(),
                        onValueChange = { copyCount = it.roundToInt().coerceIn(1, maxSlots) },
                        valueRange = 1f..maxSlots.toFloat(),
                        steps = (maxSlots - 2).coerceAtLeast(0)
                    )
                }

                if (lastPassportExport != null) {
                    OutlinedButton(
                        onClick = onOpenLastPdf,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Ready PDF (${lastPassportExport.sizeBytes / 1024L} KB)")
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = { onCreateAndOpenPdf(preset, sheet, bgTint, copyCount) }
                ) {
                    Text("Open PDF")
                }
                Button(
                    enabled = !isBusy,
                    onClick = { onCreateSheet(preset, sheet, bgTint, copyCount) }
                ) {
                    Text(if (isBusy) "Creating…" else "Create PDF")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
