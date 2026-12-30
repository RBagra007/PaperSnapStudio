package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.data.AnnotationRenderer
import com.papersnap.studio.data.OcrLineBox
import com.papersnap.studio.data.PageRepository
import kotlin.math.min

/**
 * Full-screen pinch-to-zoom document reader with double-tap zoom, pan,
 * prev/next navigation, OCR search highlight overlay, and dark-slate night reading mode.
 */
@Composable
fun DocumentViewerDialog(
    pages: List<DocumentPage>,
    initialIndex: Int,
    signatures: Map<String, SavedSignature>,
    repository: PageRepository,
    ocrLineBoxesByPage: Map<Long, List<OcrLineBox>> = emptyMap(),
    onDismiss: () -> Unit
) {
    var index by remember { mutableIntStateOf(initialIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))) }
    var nightMode by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var scale by remember(index) { mutableFloatStateOf(1f) }
    var offset by remember(index) { mutableStateOf(Offset.Zero) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }

    val page = pages.getOrNull(index)
    val pageBoxes = page?.let { ocrLineBoxesByPage[it.id].orEmpty() }.orEmpty()
    val matchedBoxes = remember(pageBoxes, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else pageBoxes.filter { it.text.contains(q, ignoreCase = true) }
    }

    LaunchedEffect(page?.id, page?.revision, nightMode) {
        if (page == null) return@LaunchedEffect
        loading = true
        val bmp = repository.loadEnhancedBitmap(
            page = page,
            maxSide = 2000,
            signatures = signatures,
            darkReadingMode = nightMode
        )
        loadedBitmap = bmp
        loading = false
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (nightMode) Color(0xFF0E1215) else Color(0xFF101816))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close reader", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(
                    page?.name ?: "Reader",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Text(
                    buildString {
                        append("Page ${index + 1} / ${pages.size}")
                        if (nightMode) append(" · Night")
                        if (searchQuery.isNotBlank()) append(" · ${matchedBoxes.size} match(es)")
                    },
                    color = Color(0xFFA8C8BC),
                    fontSize = 11.sp
                )
            }
            Row {
                IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" }) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Search OCR highlights",
                        tint = if (showSearch) Color(0xFFFDE047) else Color.White
                    )
                }
                IconButton(onClick = { nightMode = !nightMode }) {
                    Icon(
                        if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Toggle night reading",
                        tint = if (nightMode) Color(0xFFFCD34D) else Color.White
                    )
                }
            }
        }

        if (showSearch) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Highlight text on page…", fontSize = 12.5.sp, color = Color(0xFFA8C8BC)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = Color.White)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFFDE047),
                        unfocusedBorderColor = Color(0xFF3E6359),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Color(0xFFFDE047)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (searchQuery.isNotBlank() && pageBoxes.isEmpty()) {
                    Text(
                        "Run OCR on this page first to enable live visual box highlights.",
                        color = Color(0xFFFCD34D),
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(top = 3.dp, start = 4.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(index) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.6f
                            }
                        }
                    )
                }
                .pointerInput(index) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            Offset(
                                x = (offset.x + pan.x).coerceIn(-1200f, 1200f),
                                y = (offset.y + pan.y).coerceIn(-1600f, 1600f)
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(color = Color(0xFF8BEBC6))
            } else {
                loadedBitmap?.let { bmp ->
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = page?.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (matchedBoxes.isNotEmpty() && bmp.width > 0 && bmp.height > 0) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val fitScale = min(size.width / bmp.width.toFloat(), size.height / bmp.height.toFloat())
                                val dw = bmp.width * fitScale
                                val dh = bmp.height * fitScale
                                val left = (size.width - dw) * 0.5f
                                val top = (size.height - dh) * 0.5f
                                matchedBoxes.forEach { box ->
                                    val rx = left + box.left * dw
                                    val ry = top + box.top * dh
                                    val rw = (box.right - box.left) * dw
                                    val rh = (box.bottom - box.top) * dh
                                    drawRect(Color(0x66FDE047), Offset(rx, ry), Size(rw, rh))
                                    drawRect(Color(0xFFF59E0B), Offset(rx, ry), Size(rw, rh), style = Stroke(width = 3f))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pages.size > 1) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1A2824)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(enabled = index > 0, onClick = { index-- }) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous",
                            tint = if (index > 0) Color.White else Color.Gray
                        )
                    }
                    Text(
                        "${(scale * 100).toInt()}%  ·  Double-tap to zoom",
                        color = Color(0xFFC2D1CB),
                        fontSize = 11.5.sp
                    )
                    IconButton(enabled = index < pages.lastIndex, onClick = { index++ }) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "Next",
                            tint = if (index < pages.lastIndex) Color.White else Color.Gray
                        )
                    }
                }
            }
        }
    }
}
