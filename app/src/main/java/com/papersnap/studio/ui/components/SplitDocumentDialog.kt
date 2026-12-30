package com.papersnap.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Dialog offering automatic splitting of a multi-page document either at blank separator
 * pages or at pages carrying PDF bookmark titles.
 */
@Composable
fun SplitDocumentDialog(
    pageCount: Int,
    bookmarkChunkCount: Int,
    onSplitByBlankPages: () -> Unit,
    onSplitByBookmarks: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Auto-Split Document", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Split this $pageCount-page scan into separate documents in your library. Original document stays safely intact.",
                    fontSize = 12.sp,
                    color = PaperSnapColors.InkMuted
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = PaperSnapColors.CardAlt,
                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("By Blank Separator Pages", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        Text(
                            "Scans pages for blank divider sheets, removes separators, and creates separate documents.",
                            fontSize = 11.5.sp,
                            color = PaperSnapColors.InkMuted
                        )
                        Button(
                            enabled = pageCount >= 3,
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                            onClick = onSplitByBlankPages,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Split on Blank Pages", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = PaperSnapColors.CardAlt,
                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("By PDF Bookmarks", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        Text(
                            if (bookmarkChunkCount >= 2) {
                                "Detected $bookmarkChunkCount bookmarked sections ready to split."
                            } else {
                                "Add bookmark titles on at least 2 starting pages in Edit → Bookmark title."
                            },
                            fontSize = 11.5.sp,
                            color = PaperSnapColors.InkMuted
                        )
                        Button(
                            enabled = bookmarkChunkCount >= 2,
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                            onClick = onSplitByBookmarks,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Split by Bookmarks", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
