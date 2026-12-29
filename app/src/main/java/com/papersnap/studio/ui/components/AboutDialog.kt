package com.papersnap.studio.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.BuildConfig
import com.papersnap.studio.ui.theme.PaperSnapColors

object AppInfoConstants {
    const val APP_NAME = "PaperSnap Studio"
    const val DEVELOPER_NAME = "Raman Mehta"
    const val DEVELOPER_EMAIL = "mehta.raman1991@gmail.com"
}

@Composable
fun AboutDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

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
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "App Info",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PaperSnapColors.InkPrimary
                    )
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
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Brand mark
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF102B27)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(34.dp)) {
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(size.width * 0.14f, size.height * 0.08f),
                                size = Size(size.width * 0.72f, size.height * 0.84f),
                                cornerRadius = CornerRadius(5f, 5f),
                                style = Stroke(width = 3.2f)
                            )
                            drawLine(Color(0xFF27D99A), Offset(size.width * 0.30f, size.height * 0.36f), Offset(size.width * 0.70f, size.height * 0.36f), 3.2f)
                            drawLine(Color(0xFFBFE2D3), Offset(size.width * 0.30f, size.height * 0.56f), Offset(size.width * 0.68f, size.height * 0.56f), 2.6f)
                            drawLine(Color(0xFFBFE2D3), Offset(size.width * 0.30f, size.height * 0.72f), Offset(size.width * 0.56f, size.height * 0.72f), 2.6f)
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = AppInfoConstants.APP_NAME,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PaperSnapColors.InkPrimary
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PaperSnapColors.BrandGreen
                        )
                    }

                    Text(
                        text = "Scan, auto-crop, straighten, enhance with Whitepaper/B&W filters, run offline OCR, organize in folders, and export multi-page PDFs — all right on your phone.",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = PaperSnapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )

                    // Privacy pill
                    Surface(
                        color = PaperSnapColors.MintSoft,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, PaperSnapColors.MintBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = PaperSnapColors.MintInk, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "100% local & offline · No ads, no uploads",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PaperSnapColors.MintInk
                            )
                        }
                    }

                    // Developer info card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = PaperSnapColors.CardAlt,
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PaperSnapColors.MintSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("App made by", fontSize = 11.sp, color = PaperSnapColors.InkMuted)
                                    Text(
                                        text = AppInfoConstants.DEVELOPER_NAME,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PaperSnapColors.InkPrimary
                                    )
                                }
                            }

                            if (AppInfoConstants.DEVELOPER_EMAIL.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(PaperSnapColors.LineHairline)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                                data = Uri.parse("mailto:${AppInfoConstants.DEVELOPER_EMAIL}")
                                                putExtra(Intent.EXTRA_SUBJECT, "PaperSnap Studio Feedback")
                                            }
                                            try {
                                                context.startActivity(mailIntent)
                                            } catch (_: ActivityNotFoundException) {
                                                clipboard.setText(AnnotatedString(AppInfoConstants.DEVELOPER_EMAIL))
                                                Toast.makeText(context, "Email copied to clipboard", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(PaperSnapColors.MintSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Email, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(19.dp))
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Contact Email", fontSize = 11.sp, color = PaperSnapColors.InkMuted)
                                        Text(
                                            text = AppInfoConstants.DEVELOPER_EMAIL,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PaperSnapColors.BrandGreen
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(AppInfoConstants.DEVELOPER_EMAIL))
                                            Toast.makeText(context, "Email copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy email", tint = PaperSnapColors.InkMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Key capabilities summary
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = PaperSnapColors.BgCanvas,
                        border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Built with", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.InkLabel)
                            Text(
                                text = "Kotlin · Jetpack Compose · Material 3 · CameraX · ML Kit Offline OCR · Native PDF-1.4 Engine",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = PaperSnapColors.InkMuted
                            )
                        }
                    }

                }

                HorizontalDivider(thickness = 1.dp, color = PaperSnapColors.LineHairline)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 14.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen)
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
