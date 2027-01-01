package com.papersnap.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Single reusable Camera vs Gallery/Files source picker modal for image/photo imports & uploads.
 */
@Composable
fun ImageSourcePickerModal(
    title: String = "Select image source",
    subtitle: String = "Capture a new photo or choose from your device",
    onPickCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.InkPrimary)
                Text(subtitle, fontSize = 12.sp, fontWeight = FontWeight.Normal, color = PaperSnapColors.InkMuted)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ImageSourceOptionCard(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Camera",
                    description = "Take a photo right now",
                    accent = true,
                    onClick = onPickCamera
                )
                ImageSourceOptionCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "Gallery / Files",
                    description = "Choose an existing image",
                    accent = false,
                    onClick = onPickGallery
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PaperSnapColors.InkPrimary, fontWeight = FontWeight.SemiBold)
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun ImageSourceOptionCard(
    icon: ImageVector,
    label: String,
    description: String,
    accent: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (accent) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
        border = BorderStroke(1.dp, if (accent) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (accent) PaperSnapColors.BrandGreen else PaperSnapColors.CardWhite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accent) androidx.compose.ui.graphics.Color.White else PaperSnapColors.BrandGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (accent) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                )
                Text(
                    text = description,
                    fontSize = 11.5.sp,
                    color = PaperSnapColors.InkMuted
                )
            }
        }
    }
}
