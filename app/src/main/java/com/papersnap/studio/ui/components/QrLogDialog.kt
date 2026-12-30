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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.LocalAppStrings
import com.papersnap.studio.core.QrTextLogFormatter
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors

/**
 * Activity-hosted overlay showing saved QR/barcode entries stored in `papersnap_qr_scans.txt`,
 * with live search, inline clear confirmation, Save to Device (SAF .txt), Share, and Copy All.
 */
@Composable
fun QrLogDialog(
    logText: String,
    entryCount: Int,
    onSaveToDevice: () -> Unit,
    onExportCsv: (groupDuplicates: Boolean) -> Unit = {},
    onExportXlsx: (groupDuplicates: Boolean) -> Unit = {},
    onShare: () -> Unit,
    onCopyAll: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val strings = LocalAppStrings.current
    val hasContent = logText.isNotBlank()
    var searchQuery by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var groupDuplicates by remember { mutableStateOf(true) }

    val visibleText = remember(logText, searchQuery) {
        QrTextLogFormatter.filterEntries(logText, searchQuery)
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
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PaperSnapColors.MintSoft,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.QrCodeScanner,
                                    contentDescription = null,
                                    tint = PaperSnapColors.BrandGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                "Saved QR Text File",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.InkPrimary
                            )
                            Text(
                                "${QrTextLogFormatter.LOG_FILE_NAME} · $entryCount ${if (entryCount == 1) "entry" else "entries"}",
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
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
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hasContent && entryCount >= 2) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            placeholder = { Text("Search URL, UPI, Wi-Fi, date…", fontSize = 12.5.sp) },
                            shape = RoundedCornerShape(10.dp),
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = PaperSnapColors.CardAlt,
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                        ) {
                            when {
                                !hasContent -> {
                                    Text(
                                        text = "No QR details saved yet.\nScan any QR code or barcode and tap \"Save .txt\" to append it into ${QrTextLogFormatter.LOG_FILE_NAME}.",
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        color = PaperSnapColors.InkMuted
                                    )
                                }
                                visibleText.isBlank() -> {
                                    Text(
                                        text = "No saved entries match \"$searchQuery\".",
                                        fontSize = 13.sp,
                                        color = PaperSnapColors.InkMuted
                                    )
                                }
                                else -> {
                                    SelectionContainer {
                                        Text(
                                            text = visibleText,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp,
                                            color = PaperSnapColors.InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (confirmClear) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(11.dp),
                            color = PaperSnapColors.DangerBg,
                            border = BorderStroke(1.dp, PaperSnapColors.DangerRed.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Clear all $entryCount entry(s)?",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PaperSnapColors.DangerRed,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { confirmClear = false }) {
                                        Text("Cancel", fontSize = 12.sp, color = PaperSnapColors.InkPrimary)
                                    }
                                    Button(
                                        onClick = {
                                            confirmClear = false
                                            searchQuery = ""
                                            onClear()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.DangerRed),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Clear", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSaveToDevice,
                                enabled = hasContent,
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save .txt", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                            }
                            OutlinedButton(
                                onClick = onShare,
                                enabled = hasContent,
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(1.2.dp, PaperSnapColors.BrandGreen),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = PaperSnapColors.BrandGreen)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.shareAction, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PaperSnapColors.BrandGreen)
                            }
                        }
                        if (hasContent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.clickable { groupDuplicates = !groupDuplicates },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (groupDuplicates) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                    border = BorderStroke(1.dp, if (groupDuplicates) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                ) {
                                    Text(
                                        if (groupDuplicates) "Group Qty ✓" else "All Rows",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (groupDuplicates) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onExportCsv(groupDuplicates) },
                                    modifier = Modifier.weight(1f).height(34.dp),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Export CSV", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                                }
                                OutlinedButton(
                                    onClick = { onExportXlsx(groupDuplicates) },
                                    modifier = Modifier.weight(1f).height(34.dp),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, PaperSnapColors.BrandGreen.copy(alpha = 0.6f)),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Export XLSX", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                enabled = visibleText.isNotBlank(),
                                onClick = {
                                    clipboard.setText(AnnotatedString(visibleText))
                                    onCopyAll()
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(if (searchQuery.isBlank()) "Copy all" else "Copy shown", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                enabled = hasContent,
                                onClick = { confirmClear = true }
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = if (hasContent) PaperSnapColors.DangerRed else PaperSnapColors.InkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "Clear",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasContent) PaperSnapColors.DangerRed else PaperSnapColors.InkMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
