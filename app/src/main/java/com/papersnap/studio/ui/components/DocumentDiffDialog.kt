package com.papersnap.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.papersnap.studio.core.DiffOp
import com.papersnap.studio.core.SavedDocument
import com.papersnap.studio.core.TextDiffEngine

@Composable
fun DocumentDiffDialog(
    documents: List<SavedDocument>,
    initialLeftId: String?,
    onDismiss: () -> Unit
) {
    val usable = remember(documents) { documents.filter { !it.isTrashed && !it.isLocked } }
    var leftId by remember(usable, initialLeftId) {
        mutableStateOf(initialLeftId?.takeIf { id -> usable.any { it.id == id } } ?: usable.firstOrNull()?.id)
    }
    var rightId by remember(usable, leftId) {
        mutableStateOf(usable.firstOrNull { it.id != leftId }?.id ?: usable.firstOrNull()?.id)
    }
    val leftDoc = usable.firstOrNull { it.id == leftId }
    val rightDoc = usable.firstOrNull { it.id == rightId }
    val diff = remember(leftDoc, rightDoc) {
        val leftText = leftDoc?.pages?.joinToString("\n") { it.text }.orEmpty()
        val rightText = rightDoc?.pages?.joinToString("\n") { it.text }.orEmpty()
        TextDiffEngine.diffLines(leftText, rightText)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare Documents (Diff)") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (usable.size < 2) {
                    Text(
                        "Scan at least 2 unlocked documents (and run OCR) to compare line-by-line differences.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Text("Original (A)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        usable.forEach { d ->
                            FilterChip(
                                selected = leftId == d.id,
                                onClick = { leftId = d.id },
                                label = { Text(d.title.take(18)) }
                            )
                        }
                    }
                    Text("Compare with (B)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        usable.forEach { d ->
                            FilterChip(
                                selected = rightId == d.id,
                                onClick = { rightId = d.id },
                                label = { Text(d.title.take(18)) }
                            )
                        }
                    }
                    Text(
                        "+${diff.addedCount} added  ·  -${diff.removedCount} removed  ·  ${diff.unchangedCount} same",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (diff.lines.isEmpty() || diff.lines.all { it.text.isBlank() }) {
                            Text(
                                "No OCR text found in selected documents yet.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            diff.lines.forEach { line ->
                                val bg = when (line.op) {
                                    DiffOp.ADDED -> Color(0x3316A34A)
                                    DiffOp.REMOVED -> Color(0x33DC2626)
                                    DiffOp.EQUAL -> Color.Transparent
                                }
                                val prefix = when (line.op) {
                                    DiffOp.ADDED -> "+ "
                                    DiffOp.REMOVED -> "- "
                                    DiffOp.EQUAL -> "  "
                                }
                                Text(
                                    text = "$prefix${line.text}",
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(bg)
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
