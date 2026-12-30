package com.papersnap.studio.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Long-press detail tooltip shown when a user holds any action button or tool chip.
 */
data class OptionHint(
    val title: String,
    val detail: String
)

@Composable
fun OptionHintDialog(
    hint: OptionHint,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    tint = PaperSnapColors.BrandGreen,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = hint.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = PaperSnapColors.InkPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = hint.detail,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = PaperSnapColors.InkMuted
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", color = PaperSnapColors.BrandGreen, fontWeight = FontWeight.Bold)
            }
        }
    )
}
