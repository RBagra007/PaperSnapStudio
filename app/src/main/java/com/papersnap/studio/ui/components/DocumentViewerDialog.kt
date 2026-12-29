package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.data.AnnotationRenderer
import com.papersnap.studio.data.PageRepository

/**
 * Full-screen pinch-to-zoom document reader with double-tap zoom, pan,
 * prev/next navigation, and comfortable dark-slate night reading inversion.
 */
@Composable
fun DocumentViewerDialog(
    pages: List<DocumentPage>,
    initialIndex: Int,
    signatures: Map<String, SavedSignature>,
    repository: PageRepository,
    onDismiss: () -> Unit
) {
    var index by remember { mutableIntStateOf(initialIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))) }
    var nightMode by remember { mutableStateOf(false) }
    var scale by remember(index) { mutableFloatStateOf(1f) }
    var offset by remember(index) { mutableStateOf(Offset.Zero) }
    var loadedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }

    val page = pages.getOrNull(index)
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
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    page?.name ?: "Reader",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Text(
                    "Page ${index + 1} / ${pages.size}${if (nightMode) " · Night Reading" else ""}",
                    color = Color(0xFFA8C8BC),
                    fontSize = 11.sp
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
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = page?.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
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
