package com.papersnap.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.ui.theme.PaperSnapColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Reusable custom RGB (0-255) color picker dialog used across Markup, Signatures,
 * Eraser paper matching, and Folder customization.
 */
@Composable
fun RgbColorPickerDialog(
    title: String = "Pick RGB Color",
    initialColorArgb: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var r by remember(initialColorArgb) { mutableIntStateOf(((initialColorArgb ushr 16) and 0xFFL).toInt()) }
    var g by remember(initialColorArgb) { mutableIntStateOf(((initialColorArgb ushr 8) and 0xFFL).toInt()) }
    var b by remember(initialColorArgb) { mutableIntStateOf((initialColorArgb and 0xFFL).toInt()) }

    val packedArgb = (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    val hexLabel = String.format(Locale.US, "#%02X%02X%02X", r, g, b)
    val presets = listOf(
        0xFF000000L, 0xFFFFFFFFL, 0xFF0F2C59L, 0xFF146B57L,
        0xFFB42318L, 0xFF1D4ED8L, 0xFFB45309L, 0xFF6D28D9L,
        0xFFEAB308L, 0xFFEC4899L, 0xFF0EA5E9L, 0xFFFFF8E1L
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(packedArgb),
                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val lum = r * 0.299 + g * 0.587 + b * 0.114
                        Text(
                            text = "$hexLabel  ·  RGB($r, $g, $b)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = if (lum > 150) Color(0xFF102B27) else Color.White
                        )
                    }
                }

                RgbChannelRow("R", r, Color(0xFFDC2626)) { r = it }
                RgbChannelRow("G", g, Color(0xFF16A34A)) { g = it }
                RgbChannelRow("B", b, Color(0xFF2563EB)) { b = it }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(preset))
                                .border(
                                    width = if (preset == packedArgb) 2.dp else 1.dp,
                                    color = if (preset == packedArgb) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline,
                                    shape = CircleShape
                                )
                                .clickable {
                                    r = ((preset ushr 16) and 0xFFL).toInt()
                                    g = ((preset ushr 8) and 0xFFL).toInt()
                                    b = (preset and 0xFFL).toInt()
                                }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PaperSnapColors.InkPrimary)
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = { onConfirm(packedArgb) }
            ) {
                Text("Use Color", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun RgbChannelRow(
    label: String,
    value: Int,
    tint: Color,
    onChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = tint)
            Text(value.toString(), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PaperSnapColors.InkPrimary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = tint.copy(alpha = 0.22f)
            )
        )
    }
}

/** Compact rainbow circle swatch button that launches [RgbColorPickerDialog]. */
@Composable
fun RgbSwatchButton(
    selectedColorArgb: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(
                Brush.sweepGradient(
                    listOf(
                        Color(0xFFEF4444),
                        Color(0xFFF59E0B),
                        Color(0xFF22C55E),
                        Color(0xFF06B6D4),
                        Color(0xFF3B82F6),
                        Color(0xFFA855F7),
                        Color(0xFFEF4444)
                    )
                )
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color(selectedColorArgb))
                .border(1.5.dp, Color.White, CircleShape)
        )
    }
}
