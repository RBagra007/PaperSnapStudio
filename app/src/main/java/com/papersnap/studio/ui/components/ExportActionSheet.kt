package com.papersnap.studio.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.ExportFormat
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors

enum class ExportSheetMode {
    EXPORT_OR_SHARE,
    SAVE_ONLY
}

/**
 * Activity-hosted export action sheet that always lets the user pick a format
 * (PDF, Locked PDF, JPEG, PNG, Long Image, DOCX, XLSX, CSV) and either choose
 * **Share / Save** ([ExportSheetMode.EXPORT_OR_SHARE]) or **Save to Device** ([ExportSheetMode.SAVE_ONLY]).
 */
@Composable
fun ExportActionSheetOverlay(
    initialFormat: ExportFormat,
    mode: ExportSheetMode = ExportSheetMode.EXPORT_OR_SHARE,
    selectedPageCount: Int,
    totalPageCount: Int,
    hasLibraryDocs: Boolean,
    onSave: (format: ExportFormat, password: String?) -> Unit,
    onShare: (format: ExportFormat, password: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFormat by remember(initialFormat) { mutableStateOf(initialFormat) }
    var password by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val canExportSelected = if (selectedFormat == ExportFormat.CSV) hasLibraryDocs else selectedPageCount > 0

    fun validateAndRun(action: (ExportFormat, String?) -> Unit) {
        if (!canExportSelected) return
        if (selectedFormat == ExportFormat.LOCKED_PDF && password.length < 3) {
            passwordError = "Enter at least 3 characters for the PDF password."
            return
        }
        passwordError = null
        action(selectedFormat, if (selectedFormat == ExportFormat.LOCKED_PDF) password else null)
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(22.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (mode == ExportSheetMode.SAVE_ONLY) "Save File" else "Export & Share",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PaperSnapColors.InkPrimary
                        )
                        Text(
                            text = if (selectedFormat == ExportFormat.CSV) {
                                "All extracted receipts across your library"
                            } else {
                                "$selectedPageCount of $totalPageCount page(s) selected · ${selectedFormat.extensionLabel}"
                            },
                            fontSize = 12.sp,
                            color = PaperSnapColors.InkMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Choose format", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)

                    val rows = ExportFormat.entries.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                pair.forEach { fmt ->
                                    val active = fmt == selectedFormat
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(11.dp))
                                            .clickable {
                                                selectedFormat = fmt
                                                passwordError = null
                                            },
                                        shape = RoundedCornerShape(11.dp),
                                        color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                        border = BorderStroke(
                                            width = if (active) 1.6.dp else 1.dp,
                                            color = if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = formatIcon(fmt),
                                                contentDescription = null,
                                                tint = if (active) PaperSnapColors.BrandGreen else formatTint(fmt),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(7.dp))
                                            Column {
                                                Text(
                                                    text = fmt.shortLabel,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = fmt.extensionLabel,
                                                    fontSize = 10.sp,
                                                    color = PaperSnapColors.InkMuted
                                                )
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    if (selectedFormat == ExportFormat.LOCKED_PDF) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Uses 128-bit PDF encryption. Password is never saved.",
                                fontSize = 11.sp,
                                color = PaperSnapColors.InkMuted
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; passwordError = null },
                                singleLine = true,
                                label = { Text("PDF password") },
                                visualTransformation = PasswordVisualTransformation(),
                                colors = textFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            passwordError?.let {
                                Text(it, fontSize = 11.5.sp, color = PaperSnapColors.DangerRed, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (selectedFormat.supportsMultiFile && selectedPageCount > 1) {
                        Text(
                            "Save to Device will ask you to pick a folder to save all $selectedPageCount ${selectedFormat.extensionLabel.uppercase()} images.",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = PaperSnapColors.InkMuted
                        )
                    }

                    if (!canExportSelected) {
                        Text(
                            text = if (selectedFormat == ExportFormat.CSV) {
                                "No documents available for CSV export."
                            } else {
                                "Select at least 1 page to export."
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PaperSnapColors.DangerRed
                        )
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Footer actions
                val strings = com.papersnap.studio.core.LocalAppStrings.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mode == ExportSheetMode.SAVE_ONLY) {
                        Button(
                            onClick = { validateAndRun(onSave) },
                            enabled = canExportSelected,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.saveToDevice, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { validateAndRun(onShare) },
                                enabled = canExportSelected,
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shareAction, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { validateAndRun(onSave) },
                                enabled = canExportSelected,
                                modifier = Modifier.weight(1f).height(46.dp),
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.3.dp, PaperSnapColors.BrandGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp), tint = PaperSnapColors.BrandGreen)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.saveAction, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = PaperSnapColors.BrandGreen)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatIcon(format: ExportFormat): ImageVector = when (format) {
    ExportFormat.PDF -> Icons.Rounded.PictureAsPdf
    ExportFormat.LOCKED_PDF -> Icons.Rounded.Lock
    ExportFormat.JPEG, ExportFormat.PNG -> Icons.Rounded.Image
    ExportFormat.LONG_IMAGE -> Icons.Rounded.ViewDay
    ExportFormat.DOCX, ExportFormat.TXT, ExportFormat.MD -> Icons.Rounded.Description
    ExportFormat.XLSX, ExportFormat.CSV -> Icons.Rounded.TableChart
}

private fun formatTint(format: ExportFormat): Color = when (format) {
    ExportFormat.PDF, ExportFormat.LOCKED_PDF -> Color(0xFFB42318)
    ExportFormat.DOCX -> Color(0xFF1D4ED8)
    ExportFormat.XLSX -> Color(0xFF146B57)
    ExportFormat.CSV -> Color(0xFFB45309)
    ExportFormat.TXT, ExportFormat.MD -> Color(0xFF0F766E)
    else -> Color(0xFF42564E)
}
