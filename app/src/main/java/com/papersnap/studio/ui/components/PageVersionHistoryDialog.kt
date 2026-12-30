package com.papersnap.studio.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.core.PageSnapshotInfo
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Displays up to 3 automatic pre-edit local snapshots saved for a page so users can
 * restore earlier versions before crop, deskew, finger removal, or margin trims.
 */
@Composable
fun PageVersionHistoryDialog(
    pageName: String,
    snapshots: List<PageSnapshotInfo>,
    onSaveSnapshotNow: () -> Unit,
    onRestoreSnapshot: (PageSnapshotInfo) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Version History · $pageName", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                    onClick = onSaveSnapshotNow,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Current Snapshot Now", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (snapshots.isEmpty()) {
                    Text(
                        "No saved snapshots for this page yet. Snapshots are created automatically before Auto Deskew, Crop, or manually above (up to 3 kept per page).",
                        fontSize = 12.sp,
                        color = PaperSnapColors.InkMuted
                    )
                } else {
                    snapshots.forEach { snap ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = PaperSnapColors.CardAlt,
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(snap.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                    Text(
                                        DocumentLibraryCodec.formatTimestamp(snap.savedAtMillis),
                                        fontSize = 11.sp,
                                        color = PaperSnapColors.InkMuted
                                    )
                                }
                                TextButton(onClick = { onRestoreSnapshot(snap) }) {
                                    Text("Restore", color = PaperSnapColors.BrandGreen, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = PaperSnapColors.InkPrimary) }
        }
    )
}
