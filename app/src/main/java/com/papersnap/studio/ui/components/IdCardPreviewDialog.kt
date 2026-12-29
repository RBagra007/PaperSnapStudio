package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.core.EnhancementFilter
import com.papersnap.studio.core.IdCardArrangement
import com.papersnap.studio.core.IdCardScale
import com.papersnap.studio.core.IdCardSheetConfig
import com.papersnap.studio.core.IdCardSideMode
import com.papersnap.studio.data.PageRepository
import com.papersnap.studio.ui.IdCardStudioState
import com.papersnap.studio.ui.theme.PaperSnapColors

@Composable
fun IdCardPreviewDialog(
    state: IdCardStudioState,
    repository: PageRepository,
    onConfigChange: (IdCardSheetConfig) -> Unit,
    onRecropFront: () -> Unit,
    onRecropBack: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasBack = state.backPage != null
    val cfg = state.config

    val previewBitmap by produceState<Bitmap?>(
        initialValue = null,
        state.frontPage,
        state.backPage,
        cfg.sideMode,
        cfg.arrangement,
        cfg.scale,
        cfg.showCutBorder,
        cfg.showSideLabels,
        cfg.filter
    ) {
        value = repository.composeIdCardSheetBitmap(
            frontPage = state.frontPage,
            backPage = state.backPage,
            config = cfg,
            sheetWidth = 740,
            sheetHeight = 1046
        )
    }

    BackHandler {
        if (!state.saving) onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(20.dp),
            color = PaperSnapColors.CardWhite
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(PaperSnapColors.MintSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("ID Card A4 Sheet", fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = PaperSnapColors.InkPrimary)
                            Text(
                                text = if (hasBack && cfg.sideMode == IdCardSideMode.TWO_SIDE) "Front & back arranged on one A4 page" else "Single side centered on A4 page",
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, enabled = !state.saving) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = PaperSnapColors.InkPrimary)
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(PaperSnapColors.LineHairline))

                // Scrollable preview + controls
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Live A4 Sheet Stage
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PaperSnapColors.StageBg)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBitmap
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .aspectRatio(210f / 297f)
                                .shadow(6.dp, RoundedCornerShape(4.dp))
                                .background(Color.White, RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "ID card A4 sheet preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.4.dp,
                                    color = PaperSnapColors.BrandGreen
                                )
                            }
                        }
                    }

                    // Re-crop buttons
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onRecropFront,
                            enabled = !state.saving,
                            modifier = Modifier.weight(1f).height(38.dp),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Re-crop Front", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                        }
                        if (hasBack) {
                            OutlinedButton(
                                onClick = onRecropBack,
                                enabled = !state.saving,
                                modifier = Modifier.weight(1f).height(38.dp),
                                shape = RoundedCornerShape(9.dp),
                                border = BorderStroke(1.dp, PaperSnapColors.LineHairline),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(15.dp), tint = PaperSnapColors.BrandGreen)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Re-crop Back", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                            }
                        }
                    }

                    // Side mode toggle (when 2 photos captured)
                    if (hasBack) {
                        IdChipGroup("Sides", IdCardSideMode.entries, cfg.sideMode, { it.label }) {
                            onConfigChange(cfg.copy(sideMode = it))
                        }
                        if (cfg.sideMode == IdCardSideMode.TWO_SIDE) {
                            IdChipGroup("Arrangement", IdCardArrangement.entries, cfg.arrangement, { it.label }) {
                                onConfigChange(cfg.copy(arrangement = it))
                            }
                        }
                    }

                    IdChipGroup("Card size on A4", IdCardScale.entries, cfg.scale, { it.label }) {
                        onConfigChange(cfg.copy(scale = it))
                    }

                    // Filter strip
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Enhancement filter", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            EnhancementFilter.entries.forEach { f ->
                                val selected = cfg.filter == f
                                Surface(
                                    modifier = Modifier
                                        .height(35.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onConfigChange(cfg.copy(filter = f)) },
                                    color = if (selected) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, if (selected) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            text = f.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Toggles
                    IdSwitchRow("Dashed cut border", cfg.showCutBorder) {
                        onConfigChange(cfg.copy(showCutBorder = it))
                    }
                    IdSwitchRow("Show FRONT / BACK labels", cfg.showSideLabels) {
                        onConfigChange(cfg.copy(showSideLabels = it))
                    }
                    IdSwitchRow("Also keep separate card pages", cfg.includeIndividualPages) {
                        onConfigChange(cfg.copy(includeIndividualPages = it))
                    }
                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !state.saving,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Text("Discard", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
                    }
                    Button(
                        onClick = onSave,
                        enabled = !state.saving,
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        if (state.saving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving…", fontWeight = FontWeight.Bold, color = Color.White)
                        } else {
                            Text("Save to IDs", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> IdChipGroup(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                val active = opt == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelect(opt) },
                    color = if (active) PaperSnapColors.MintSoft else PaperSnapColors.CardAlt,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (active) PaperSnapColors.BrandGreen else PaperSnapColors.LineHairline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = labelOf(opt),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) PaperSnapColors.MintInk else PaperSnapColors.InkPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.5.sp, color = PaperSnapColors.InkLabel, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PaperSnapColors.BrandGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = PaperSnapColors.LineHairline
            )
        )
    }
}
