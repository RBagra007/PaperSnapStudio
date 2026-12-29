package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.DocumentPage
import com.papersnap.studio.core.ImageFilterMath
import com.papersnap.studio.core.SavedSignature
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.theme.PaperSnapColors
import kotlin.math.min
import kotlin.math.roundToInt

/** Provides saved reusable e-signatures to every preview thumbnail without prop drilling. */
val LocalSavedSignatures = staticCompositionLocalOf<Map<String, SavedSignature>> { emptyMap() }

@Composable
fun PaperSnapTopBar(
    onOpenAbout: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PaperSnapColors.ForestDark)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF1A423B)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(size.width * 0.14f, size.height * 0.08f),
                            size = Size(size.width * 0.72f, size.height * 0.84f),
                            cornerRadius = CornerRadius(3f, 3f),
                            style = Stroke(width = 2.4f)
                        )
                        drawLine(
                            color = Color(0xFF27D99A),
                            start = Offset(size.width * 0.30f, size.height * 0.36f),
                            end = Offset(size.width * 0.70f, size.height * 0.36f),
                            strokeWidth = 2.4f
                        )
                        drawLine(
                            color = Color(0xFFBFE2D3),
                            start = Offset(size.width * 0.30f, size.height * 0.56f),
                            end = Offset(size.width * 0.68f, size.height * 0.56f),
                            strokeWidth = 2f
                        )
                        drawLine(
                            color = Color(0xFFBFE2D3),
                            start = Offset(size.width * 0.30f, size.height * 0.72f),
                            end = Offset(size.width * 0.56f, size.height * 0.72f),
                            strokeWidth = 2f
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "PaperSnap",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 19.sp,
                        lineHeight = 20.sp
                    )
                    Text(
                        text = "DOCUMENT STUDIO",
                        color = PaperSnapColors.ForestSubtle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.4.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color(0xFF173D36),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF285950))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PaperSnapColors.MintHandle)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Offline",
                            color = PaperSnapColors.ForestDot,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(onClick = onOpenAbout) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "App info",
                        tint = PaperSnapColors.ForestDot,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = PaperSnapColors.ForestDot,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StudioCard(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = PaperSnapColors.CardWhite,
        border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
        shadowElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaperSnapColors.InkPrimary
                )
                if (trailing != null) {
                    Text(
                        text = trailing,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = PaperSnapColors.InkMuted
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PaperSnapColors.LineHairline)
                    .padding(top = 1.dp)
            )
            content()
        }
    }
}

@Composable
fun TransformedPageImage(
    page: DocumentPage,
    repository: PageRepository,
    maxSide: Int,
    modifier: Modifier = Modifier
) {
    val signatures = LocalSavedSignatures.current
    val needsPixelPass = ImageFilterMath.requiresPixelProcessing(page.filter) ||
        page.antiGlare || page.sharpness > 0 || page.annotations.isNotEmpty() || page.saturation != 100

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        page.fileName,
        page.revision,
        maxSide,
        page.filter,
        if (needsPixelPass) page.contrast else 0,
        if (needsPixelPass) page.bright else 0,
        if (needsPixelPass) page.saturation else 100,
        if (needsPixelPass) page.sharpness else 0,
        if (needsPixelPass) page.antiGlare else false,
        if (needsPixelPass) page.bwThreshold else 0,
        if (page.annotations.isNotEmpty()) page.annotations.hashCode() else 0,
        if (page.annotations.isNotEmpty()) signatures.keys.hashCode() else 0
    ) {
        value = if (needsPixelPass) {
            repository.loadPixelFilteredPreview(page, maxSide, signatures)
        } else {
            repository.loadDisplayBitmap(page, maxSide)
        }
    }

    val colorFilter = remember(needsPixelPass, page.filter, page.contrast, page.bright, page.saturation) {
        if (needsPixelPass) {
            null
        } else {
            val values = ImageFilterMath.buildColorMatrix(page.filter, page.contrast, page.bright, page.saturation)
            ColorFilter.colorMatrix(ColorMatrix(values))
        }
    }

    val img = bitmap
    if (img == null || img.isRecycled) {
        Box(
            modifier = modifier.background(PaperSnapColors.StageBg),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(PaperSnapColors.LineHairline)
            )
        }
    } else {
        val imageBitmap = remember(img) { img.asImageBitmap() }
        Canvas(modifier = modifier) {
            val isSideways = (page.rot % 180) != 0
            val srcW = imageBitmap.width.toFloat()
            val srcH = imageBitmap.height.toFloat()
            val effectiveW = if (isSideways) srcH else srcW
            val effectiveH = if (isSideways) srcW else srcH

            val scale = min(size.width / effectiveW, size.height / effectiveH)
            val drawW = srcW * scale
            val drawH = srcH * scale
            val left = (size.width - drawW) / 2f
            val top = (size.height - drawH) / 2f

            rotate(degrees = page.rot.toFloat(), pivot = center) {
                drawRect(
                    color = Color(0x18000000),
                    topLeft = Offset(left + 3f, top + 5f),
                    size = Size(drawW, drawH)
                )
                drawImage(
                    image = imageBitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(imageBitmap.width, imageBitmap.height),
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                    colorFilter = colorFilter
                )
            }
        }
    }
}

@Composable
fun DashedBox(
    modifier: Modifier = Modifier,
    color: Color = PaperSnapColors.EmptyDash,
    backgroundColor: Color = PaperSnapColors.EmptyBg,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = color,
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            )
        }
        content()
    }
}
