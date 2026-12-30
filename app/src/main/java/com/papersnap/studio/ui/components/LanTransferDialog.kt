package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.papersnap.studio.data.LanTransferServer
import com.papersnap.studio.data.QrCodeBitmapGenerator
import com.papersnap.studio.ui.theme.PaperSnapColors
import java.io.File

/**
 * Offline local Wi-Fi / Hotspot file sharing dialog displaying a scannable QR code
 * and tokenized URL served directly from the phone with zero internet usage.
 */
@Composable
fun LanTransferDialog(
    filePath: String,
    fileName: String,
    onCopied: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var downloads by remember { mutableIntStateOf(0) }
    var serverUrl by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val server = remember(filePath, fileName) {
        LanTransferServer(
            file = File(filePath),
            displayName = fileName,
            onDownloadCountChanged = { count -> downloads = count }
        )
    }

    DisposableEffect(server) {
        val startedUrl = server.start()
        if (startedUrl != null) {
            serverUrl = startedUrl
            errorMsg = null
        } else {
            errorMsg = "No active Wi-Fi or hotspot IPv4 address found. Connect both phone and laptop to the same Wi-Fi (or turn on phone hotspot) and retry."
        }
        onDispose {
            server.stop()
        }
    }

    val qrBitmap: Bitmap? = remember(serverUrl) {
        serverUrl?.let { QrCodeBitmapGenerator.generate(it, sizePx = 560) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSnapColors.CardWhite,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = PaperSnapColors.BrandGreen)
                Text("Offline Wi-Fi Transfer", fontWeight = FontWeight.Bold, color = PaperSnapColors.InkPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    fileName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PaperSnapColors.InkPrimary,
                    textAlign = TextAlign.Center
                )
                if (errorMsg != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PaperSnapColors.DangerBg,
                        border = BorderStroke(1.dp, PaperSnapColors.DangerRed.copy(alpha = 0.4f))
                    ) {
                        Text(
                            errorMsg.orEmpty(),
                            fontSize = 12.sp,
                            color = PaperSnapColors.DangerRed,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    qrBitmap?.let { bmp ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                        ) {
                            Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Wi-Fi transfer QR",
                                    modifier = Modifier.size(190.dp)
                                )
                            }
                        }
                    }
                    serverUrl?.let { url ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = PaperSnapColors.CardAlt,
                            border = BorderStroke(1.dp, PaperSnapColors.LineHairline)
                        ) {
                            Text(
                                url,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = PaperSnapColors.InkPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(url))
                                onCopied()
                            },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, PaperSnapColors.BrandGreen)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = PaperSnapColors.BrandGreen, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Link", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PaperSnapColors.BrandGreen)
                        }
                    }
                    Text(
                        text = if (downloads == 0) {
                            "Scan QR or open link in your PC/phone browser on the same Wi-Fi.\nZero internet used · Stops automatically when closed."
                        } else {
                            "Downloaded $downloads time(s) ✓\nKeep open to download again or tap Stop."
                        },
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = if (downloads > 0) PaperSnapColors.BrandGreen else PaperSnapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PaperSnapColors.BrandGreen),
                onClick = onDismiss
            ) {
                Text("Stop & Close", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {}
    )
}
