package com.papersnap.studio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.roundToInt

/**
 * Non-destructive PDF/page margin trimmer dialog to shave off extra white borders,
 * headers, or footers across the active page or all pages in the document.
 */
@Composable
fun MarginTrimDialog(
    pageCount: Int,
    onDismiss: () -> Unit,
    onApply: (topPct: Int, bottomPct: Int, leftPct: Int, rightPct: Int, applyAll: Boolean) -> Unit
) {
    var topPct by remember { mutableFloatStateOf(4f) }
    var bottomPct by remember { mutableFloatStateOf(4f) }
    var leftPct by remember { mutableFloatStateOf(3f) }
    var rightPct by remember { mutableFloatStateOf(3f) }
    var applyAll by remember { mutableStateOf(pageCount > 1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Trim Page Margins", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Removes extra borders/headers non-destructively (you can revert anytime).",
                    fontSize = 11.5.sp,
                    color = PaperSnapColors.InkMuted
                )
                Text("Top trim: ${topPct.roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = topPct, onValueChange = { topPct = it }, valueRange = 0f..25f)
                Text("Bottom trim: ${bottomPct.roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = bottomPct, onValueChange = { bottomPct = it }, valueRange = 0f..25f)
                Text("Left trim: ${leftPct.roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = leftPct, onValueChange = { leftPct = it }, valueRange = 0f..25f)
                Text("Right trim: ${rightPct.roundToInt()}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = rightPct, onValueChange = { rightPct = it }, valueRange = 0f..25f)
                if (pageCount > 1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
                        Text("Apply to all $pageCount pages", fontSize = 12.sp, color = PaperSnapColors.InkPrimary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = {
                    onApply(topPct.roundToInt(), bottomPct.roundToInt(), leftPct.roundToInt(), rightPct.roundToInt(), applyAll)
                }
            ) {
                Text("Trim Margins", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
        }
    )
}
