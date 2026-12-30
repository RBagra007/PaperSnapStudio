package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.RubberStampSpec
import com.papersnap.studio.core.StampShape
import com.papersnap.studio.data.StampBitmapGenerator
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Interactive Rubber Stamp & Office Seal builder generating transparent-background PNG stamps
 * (Circle Seal, Square Box, or Double Border) saved into the user's reusable Stamps library.
 */
@Composable
fun StampBuilderDialog(
    defaultCompanyName: String = "",
    onSaveStampBitmap: (bitmap: Bitmap, name: String, details: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("Office Seal") }
    var topText by remember { mutableStateOf(defaultCompanyName.ifBlank { "VERIFIED OFFICE" }) }
    var centerText by remember { mutableStateOf("APPROVED") }
    var bottomText by remember { mutableStateOf("OFFICIAL COPY") }
    var shape by remember { mutableStateOf(StampShape.CIRCLE) }
    var colorArgb by remember { mutableLongStateOf(0xFFB42318L) }
    var includeDate by remember { mutableStateOf(true) }
    var showRgbPicker by remember { mutableStateOf(false) }

    val spec = remember(name, topText, centerText, bottomText, shape, colorArgb, includeDate) {
        RubberStampSpec(name, topText, centerText, bottomText, shape, colorArgb, includeDate)
    }
    val previewBmp = remember(spec) { StampBitmapGenerator.generate(spec) }
    val presets = listOf("APPROVED", "PAID", "RECEIVED", "CONFIDENTIAL", "COPY ONLY", "FOR KYC ONLY")
    val inkColors = listOf(0xFFB42318L, 0xFF0F2C59L, 0xFF146B57L, 0xFF111827L, 0xFF6D28D9L)

    if (showRgbPicker) {
        RgbColorPickerDialog(
            title = "Stamp Ink Color (RGB)",
            initialColorArgb = colorArgb,
            onConfirm = { picked ->
                colorArgb = picked
                showRgbPicker = false
            },
            onDismiss = { showRgbPicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text("Custom Stamp / Seal Builder", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().height(136.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = PaperSnapColors.StageBg,
                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Stamp preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(116.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StampShape.entries.forEach { st ->
                        val active = shape == st
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { shape = st },
                            color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                        ) {
                            Text(
                                st.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { preset ->
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(7.dp)).clickable {
                                centerText = preset
                                name = preset.lowercase().replaceFirstChar { it.uppercase() } + " Seal"
                            },
                            color = PaperSnapColors.CardAlt,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                        ) {
                            Text(preset, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    inkColors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { colorArgb = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (colorArgb == hex) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color.White))
                            }
                        }
                    }
                    RgbSwatchButton(selectedColorArgb = colorArgb, onClick = { showRgbPicker = true })
                }

                OutlinedTextField(
                    value = centerText,
                    onValueChange = { centerText = it.take(22) },
                    singleLine = true,
                    label = { Text("Main text (center)") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = topText,
                    onValueChange = { topText = it.take(28) },
                    singleLine = true,
                    label = { Text("Top / arc text (company or header)") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bottomText,
                    onValueChange = { bottomText = it.take(28) },
                    singleLine = true,
                    label = { Text("Bottom text (role / city / tag)") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    singleLine = true,
                    label = { Text("Save stamp as") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { includeDate = !includeDate },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = includeDate, onCheckedChange = { includeDate = it })
                    Text("Include today's date inside seal", fontSize = 12.sp, color = PaperSnapColors.InkPrimary)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PaperSnapColors.InkPrimary) }
        },
        confirmButton = {
            Button(
                enabled = centerText.isNotBlank() || topText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = {
                    val bmp = StampBitmapGenerator.generate(spec)
                    onSaveStampBitmap(
                        bmp,
                        name.trim().ifBlank { "Custom Seal" },
                        "${shape.label} · ${centerText.trim()}"
                    )
                }
            ) {
                Text("Save Stamp", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}
