package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentLibraryCodec
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.screens.textFieldColors
import com.papersnap.studio.ui.theme.PaperSnapColors
import java.io.File

/**
 * Activity-hosted overlay for visually selecting, reordering, and rotating specific pages
 * from a single PDF (including unlocked password-protected PDFs) to save as a new PDF
 * or open inside the library.
 */
@Composable
fun PdfPageExtractorDialog(
    pdfFile: File,
    displayTitle: String,
    pageCount: Int,
    wasUnlocked: Boolean = false,
    repository: PageRepository,
    onSaveNewPdf: (selectedPages: List<Pair<Int, Int>>, outputBaseName: String) -> Unit,
    onOpenAsDoc: (selectedPages: List<Pair<Int, Int>>, docTitle: String) -> Unit,
    onDismiss: () -> Unit
) {
    val cleanTitle = remember(displayTitle) {
        displayTitle.substringBeforeLast('.').ifBlank { "PDF" }
    }
    var outputName by remember(cleanTitle) { mutableStateOf("$cleanTitle-selected") }
    var rangeInput by remember(pageCount) { mutableStateOf(if (pageCount > 0) "1" else "") }
    var selectedOrder by remember(pdfFile, pageCount) {
        mutableStateOf(if (pageCount > 0) (0 until pageCount).toList() else emptyList())
    }
    var pageRotations by remember(pdfFile, pageCount) {
        mutableStateOf<Map<Int, Int>>(emptyMap())
    }
    var rangeError by remember { mutableStateOf<String?>(null) }

    // Display selected pages first in their chosen output order, followed by unselected pages.
    val displayedIndices = remember(pageCount, selectedOrder) {
        val selectedSet = selectedOrder.toSet()
        selectedOrder + (0 until pageCount).filterNot { it in selectedSet }
    }
    val orderedSelectionWithRotation = remember(selectedOrder, pageRotations) {
        selectedOrder.map { idx -> idx to (pageRotations[idx] ?: 0) }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(20.dp),
            color = PaperSnapColors.CardWhite,
            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PaperSnapColors.MintSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (wasUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = PaperSnapColors.BrandGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Extract, Reorder & Rotate",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PaperSnapColors.InkPrimary
                            )
                            Text(
                                text = buildString {
                                    append("$cleanTitle · $pageCount page(s)")
                                    if (wasUnlocked) append(" · Unlocked")
                                },
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.InkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // File name + quick range selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaperSnapColors.CardAlt)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        singleLine = true,
                        label = { Text("New PDF file name") },
                        colors = textFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rangeInput,
                            onValueChange = {
                                rangeInput = it
                                rangeError = null
                            },
                            singleLine = true,
                            label = { Text("Order/Range e.g. 3, 1-2") },
                            colors = textFieldColors(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = {
                                val parsed = DocumentLibraryCodec.parsePageRangeIndices(rangeInput, pageCount)
                                if (parsed.isEmpty()) {
                                    rangeError = "Enter page numbers between 1 and $pageCount"
                                } else {
                                    selectedOrder = parsed
                                    rangeError = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Select", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                    rangeError?.let {
                        Text(it, fontSize = 11.sp, color = PaperSnapColors.DangerRed)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Selected ${selectedOrder.size} / $pageCount · Use arrows to reorder",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedOrder.isNotEmpty()) PaperSnapColors.MintInk else PaperSnapColors.DangerRed
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(
                                onClick = {
                                    selectedOrder = (0 until pageCount).toList()
                                    rangeError = null
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("All", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                            }
                            TextButton(
                                onClick = {
                                    selectedOrder = emptyList()
                                    rangeError = null
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("None", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkMuted)
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Thumbnail grid
                if (pageCount == 0) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No readable pages found in this PDF.", color = PaperSnapColors.InkMuted, fontSize = 13.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(displayedIndices, key = { it }) { pageIdx ->
                            val orderPos = selectedOrder.indexOf(pageIdx)
                            val isSelected = orderPos >= 0
                            val rot = pageRotations[pageIdx] ?: 0
                            PdfExtractPageCard(
                                pdfFile = pdfFile,
                                pageIndex = pageIdx,
                                orderPosition = if (isSelected) orderPos + 1 else null,
                                canMoveLeft = isSelected && orderPos > 0,
                                canMoveRight = isSelected && orderPos < selectedOrder.lastIndex,
                                rotationDeg = rot,
                                repository = repository,
                                onToggle = {
                                    selectedOrder = if (isSelected) {
                                        selectedOrder.filterNot { it == pageIdx }
                                    } else {
                                        selectedOrder + pageIdx
                                    }
                                },
                                onRotate = {
                                    val nextRot = (rot + 90) % 360
                                    pageRotations = pageRotations + (pageIdx to nextRot)
                                },
                                onMoveLeft = {
                                    if (orderPos > 0) {
                                        val m = selectedOrder.toMutableList()
                                        val tmp = m[orderPos - 1]
                                        m[orderPos - 1] = m[orderPos]
                                        m[orderPos] = tmp
                                        selectedOrder = m
                                    }
                                },
                                onMoveRight = {
                                    if (orderPos in 0 until selectedOrder.lastIndex) {
                                        val m = selectedOrder.toMutableList()
                                        val tmp = m[orderPos + 1]
                                        m[orderPos + 1] = m[orderPos]
                                        m[orderPos] = tmp
                                        selectedOrder = m
                                    }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Action footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = orderedSelectionWithRotation.isNotEmpty(),
                        onClick = {
                            onOpenAsDoc(
                                orderedSelectionWithRotation,
                                outputName.trim().ifBlank { "$cleanTitle-selected" }
                            )
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            PaperSnapColors.BrandGreen.copy(alpha = if (orderedSelectionWithRotation.isNotEmpty()) 0.6f else 0.2f)
                        )
                    ) {
                        Text(
                            "Open as doc",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (orderedSelectionWithRotation.isNotEmpty()) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted
                        )
                    }
                    Button(
                        enabled = orderedSelectionWithRotation.isNotEmpty(),
                        onClick = {
                            onSaveNewPdf(
                                orderedSelectionWithRotation,
                                outputName.trim().ifBlank { "$cleanTitle-selected" }
                            )
                        },
                        modifier = Modifier.weight(1.25f).height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        Text(
                            "Save new PDF (${orderedSelectionWithRotation.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfExtractPageCard(
    pdfFile: File,
    pageIndex: Int,
    orderPosition: Int?,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    rotationDeg: Int,
    repository: PageRepository,
    onToggle: () -> Unit,
    onRotate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit
) {
    val selected = orderPosition != null
    val thumb by produceState<Bitmap?>(initialValue = null, pdfFile.absolutePath, pageIndex) {
        value = repository.renderPdfPageThumbnail(pdfFile, pageIndex, maxSide = 300)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
        )
    ) {
        Column(modifier = Modifier.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.76f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumb
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = rotationDeg.toFloat() }
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = PaperSnapColors.BrandGreen
                    )
                }
                if (orderPosition != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xD90A1D1A))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text("#$orderPosition", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(PaperSnapColors.BrandGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (rotationDeg != 0) "P${pageIndex + 1} · ${rotationDeg}°" else "Page ${pageIndex + 1}",
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkMuted,
                maxLines = 1
            )
            // Compact reorder & rotate bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Move earlier",
                    tint = if (canMoveLeft) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canMoveLeft, onClick = onMoveLeft)
                        .padding(3.dp)
                )
                Icon(
                    Icons.AutoMirrored.Rounded.RotateRight,
                    contentDescription = "Rotate 90°",
                    tint = PaperSnapColors.InkPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onRotate)
                        .padding(2.dp)
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Move later",
                    tint = if (canMoveRight) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canMoveRight, onClick = onMoveRight)
                        .padding(3.dp)
                )
            }
        }
    }
}
