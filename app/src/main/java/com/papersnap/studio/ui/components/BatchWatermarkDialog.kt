package com.papersnap.studio.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.core.WatermarkPosition
import com.papersnap.studio.core.WatermarkPreset
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Applies watermark text, logo/stamp, and position across multiple selected documents at once.
 */
@Composable
fun BatchWatermarkDialog(
    docCount: Int,
    savedSignatures: List<SavedSignature>,
    onDismiss: () -> Unit,
    onApply: (text: String, signatureId: String?, position: WatermarkPosition) -> Unit
) {
    var text by remember { mutableStateOf("FOR KYC ONLY") }
    var sigId by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableStateOf(WatermarkPosition.DIAGONAL) }
    val logoItems = remember(savedSignatures) { savedSignatures.filter { it.imageFileName != null } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Batch Watermark ($docCount docs)", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sets PDF watermark settings on all selected documents.", fontSize = 11.5.sp, color = PaperSnapColors.InkMuted)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WatermarkPreset.entries.filter { it != WatermarkPreset.CUSTOM }.forEach { p ->
                        FilterChip(
                            selected = text == p.text,
                            onClick = { text = p.text },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(60) },
                    label = { Text("Watermark text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (logoItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = sigId == null,
                            onClick = { sigId = null },
                            label = { Text("No Logo") }
                        )
                        logoItems.forEach { sig ->
                            FilterChip(
                                selected = sigId == sig.id,
                                onClick = { sigId = sig.id },
                                label = { Text(sig.name.take(14)) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WatermarkPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = position == pos,
                            onClick = { position = pos },
                            label = { Text(pos.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = { onApply(text.trim(), sigId, position) }
            ) {
                Text("Apply to $docCount", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
        }
    )
}
