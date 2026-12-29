package com.papersnap.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.roundToInt

/**
 * Long-press drag-and-drop page reorder dialog with full multi-step Undo support.
 */
@Composable
fun ReorderPagesDialog(
    pages: List<DocumentPage>,
    repository: PageRepository,
    onApply: (List<DocumentPage>) -> Unit,
    onDismiss: () -> Unit
) {
    val working = remember(pages) { mutableStateListOf<DocumentPage>().apply { addAll(pages) } }
    val history = remember { mutableStateListOf<List<DocumentPage>>() }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 68.dp.toPx() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reorder Pages", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                IconButton(
                    enabled = history.isNotEmpty(),
                    onClick = {
                        if (history.isNotEmpty()) {
                            val prev = history.removeAt(history.lastIndex)
                            working.clear()
                            working.addAll(prev)
                        }
                    }
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo reorder",
                        tint = if (history.isNotEmpty()) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted.copy(alpha = 0.4f)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Press & hold any row, then drag up or down to reorder.",
                    fontSize = 11.5.sp,
                    color = PaperSnapColors.InkMuted
                )
                working.forEachIndexed { index, page ->
                    val isDragging = index == draggingIndex
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .zIndex(if (isDragging) 10f else 0f)
                            .offset { IntOffset(0, if (isDragging) dragOffsetY.roundToInt() else 0) }
                            .pointerInput(page.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIndex = working.indexOfFirst { it.id == page.id }
                                        dragOffsetY = 0f
                                        history.add(working.toList())
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingIndex < 0) return@detectDragGesturesAfterLongPress
                                        dragOffsetY += dragAmount.y
                                        val delta = (dragOffsetY / rowHeightPx).toInt()
                                        if (delta != 0) {
                                            val target = (draggingIndex + delta).coerceIn(0, working.lastIndex)
                                            if (target != draggingIndex) {
                                                val item = working.removeAt(draggingIndex)
                                                working.add(target, item)
                                                dragOffsetY -= (target - draggingIndex) * rowHeightPx
                                                draggingIndex = target
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragOffsetY = 0f
                                    }
                                )
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDragging) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                        border = BorderStroke(
                            width = if (isDragging) 1.5.dp else 1.dp,
                            color = if (isDragging) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline
                        ),
                        shadowElevation = if (isDragging) 6.dp else 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TransformedPageImage(
                                page = page,
                                repository = repository,
                                maxSide = 140,
                                modifier = Modifier.size(width = 36.dp, height = 48.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${index + 1}. ${page.name}",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PaperSnapColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (page.bookmarkTitle.isNotBlank()) "Bookmark: ${page.bookmarkTitle}" else "${page.rot}° · ${page.filter.label}",
                                    fontSize = 10.5.sp,
                                    color = PaperSnapColors.InkMuted,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder",
                                tint = PaperSnapColors.InkMuted
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = { onApply(working.toList()) }
            ) {
                Text("Save Order", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PaperSnapColors.InkPrimary)
            }
        }
    )
}
