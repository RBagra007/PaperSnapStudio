package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.PageDiffAnalyzer
import com.papersnap.studio.core.PageDiffSummary
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.data.PageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen side-by-side zoomable visual document/page comparator with optional
 * change heatmap overlay highlighting altered sections between two versions.
 */
@Composable
fun PageCompareDialog(
    pages: List<DocumentPage>,
    initialLeftIndex: Int,
    signatures: Map<String, SavedSignature>,
    repository: PageRepository,
    onDismiss: () -> Unit
) {
    val safeMax = (pages.size - 1).coerceAtLeast(0)
    var leftIdx by remember { mutableIntStateOf(initialLeftIndex.coerceIn(0, safeMax)) }
    var rightIdx by remember {
        mutableIntStateOf((if (initialLeftIndex + 1 <= safeMax) initialLeftIndex + 1 else 0).coerceIn(0, safeMax))
    }
    var showDiffOverlay by remember { mutableStateOf(true) }
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var bmpA by remember { mutableStateOf<Bitmap?>(null) }
    var bmpB by remember { mutableStateOf<Bitmap?>(null) }
    var diffSummary by remember { mutableStateOf<PageDiffSummary?>(null) }
    var loading by remember { mutableStateOf(true) }

    val pageA = pages.getOrNull(leftIdx)
    val pageB = pages.getOrNull(rightIdx)

    LaunchedEffect(pageA?.id, pageA?.revision, pageB?.id, pageB?.revision) {
        if (pageA == null || pageB == null) return@LaunchedEffect
        loading = true
        val a = repository.loadEnhancedBitmap(pageA, maxSide = 900, signatures = signatures)
        val b = repository.loadEnhancedBitmap(pageB, maxSide = 900, signatures = signatures)
        bmpA = a
        bmpB = b
        diffSummary = if (a != null && b != null && !a.isRecycled && !b.isRecycled) {
            withContext(Dispatchers.Default) {
                val pA = IntArray(a.width * a.height)
                a.getPixels(pA, 0, a.width, 0, 0, a.width, a.height)
                val pB = IntArray(b.width * b.height)
                b.getPixels(pB, 0, b.width, 0, 0, b.width, b.height)
                PageDiffAnalyzer.analyze(pA, a.width, a.height, pB, b.width, b.height)
            }
        } else null
        loading = false
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1D1A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close compare", tint = Color.White)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Side-by-Side Compare", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                val status = diffSummary?.let { "Match ${it.similarityPercent}% · Changed ${it.changedPercent}%" } ?: "Loading…"
                Text(status, color = Color(0xFF8BEBC6), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Surface(
                modifier = Modifier
                    .clickable { showDiffOverlay = !showDiffOverlay }
                    .padding(end = 6.dp),
                shape = RoundedCornerShape(8.dp),
                color = if (showDiffOverlay) Color(0xFFEA580C) else Color(0xFF173D36),
                border = BorderStroke(1.dp, if (showDiffOverlay) Color(0xFFFDBA74) else Color(0xFF285950))
            ) {
                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Compare, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 4.dp))
                    Text("Diff", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Page pickers
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Left (A):", color = Color(0xFF8BEBC6), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                pages.forEachIndexed { i, _ ->
                    Surface(
                        modifier = Modifier.clickable { leftIdx = i },
                        shape = RoundedCornerShape(7.dp),
                        color = if (i == leftIdx) Color(0xFF1F9A7B) else Color(0xFF173D36)
                    ) {
                        Text("P${i + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Right (B):", color = Color(0xFFFDBA74), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                pages.forEachIndexed { i, _ ->
                    Surface(
                        modifier = Modifier.clickable { rightIdx = i },
                        shape = RoundedCornerShape(7.dp),
                        color = if (i == rightIdx) Color(0xFFEA580C) else Color(0xFF173D36)
                    ) {
                        Text("P${i + 1}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                    }
                }
            }
        }

        // Synchronized zoom & pan side-by-side panels
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(8.dp)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val ns = (scale * zoom).coerceIn(1f, 4f)
                        scale = ns
                        panOffset = if (ns > 1f) {
                            Offset(
                                (panOffset.x + pan.x).coerceIn(-600f, 600f),
                                (panOffset.y + pan.y).coerceIn(-900f, 900f)
                            )
                        } else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(color = Color(0xFF8BEBC6))
            } else {
                Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF132925), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        bmpA?.let { a ->
                            Image(
                                bitmap = a.asImageBitmap(),
                                contentDescription = "Left page",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .graphicsLayer {
                                        scaleX = scale; scaleY = scale
                                        translationX = panOffset.x; translationY = panOffset.y
                                    }
                            )
                        }
                        Text("A · P${leftIdx + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(Color(0xAA102B27), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF132925), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        bmpB?.let { b ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .graphicsLayer {
                                        scaleX = scale; scaleY = scale
                                        translationX = panOffset.x; translationY = panOffset.y
                                    }
                            ) {
                                Image(
                                    bitmap = b.asImageBitmap(),
                                    contentDescription = "Right page",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                                val ds = diffSummary
                                if (showDiffOverlay && ds != null && ds.changedPercent > 0.0) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val cellW = size.width / ds.diffGridCols
                                        val cellH = size.height / ds.diffGridRows
                                        for (r in 0 until ds.diffGridRows) {
                                            for (c in 0 until ds.diffGridCols) {
                                                if (ds.changedCells[r * ds.diffGridCols + c]) {
                                                    drawRect(
                                                        color = Color(0x55EF4444),
                                                        topLeft = Offset(c * cellW, r * cellH),
                                                        size = Size(cellW, cellH)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text("B · P${rightIdx + 1}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(Color(0xAA9A3412), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pinch/drag to zoom both pages together (${(scale * 100).toInt()}%)", color = Color(0xFFC2D1CB), fontSize = 11.sp)
            if (scale > 1.05f) {
                Text("Reset Zoom", color = Color(0xFF8BEBC6), fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { scale = 1f; panOffset = Offset.Zero })
            }
        }
    }
}
