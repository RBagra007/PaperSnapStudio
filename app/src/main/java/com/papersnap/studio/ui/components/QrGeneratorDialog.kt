package com.papersnap.studio.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.papersnap.studio.core.QrGeneratorType
import com.papersnap.studio.core.QrPayloadBuilder
import com.papersnap.studio.data.QrCodeBitmapGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QrGeneratorDialog(
    onDismiss: () -> Unit,
    onShareQr: (Bitmap, String) -> Unit,
    onSaveQrAsStamp: (Bitmap, String) -> Unit
) {
    var mode by remember { mutableStateOf(QrGeneratorType.UPI) }
    var textValue by remember { mutableStateOf("") }
    var urlValue by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPass by remember { mutableStateOf("") }
    var wifiEnc by remember { mutableStateOf("WPA") }
    var upiId by remember { mutableStateOf("") }
    var upiName by remember { mutableStateOf("") }
    var upiAmount by remember { mutableStateOf("") }
    var upiNote by remember { mutableStateOf("") }
    var vcName by remember { mutableStateOf("") }
    var vcPhone by remember { mutableStateOf("") }
    var vcEmail by remember { mutableStateOf("") }
    var vcCompany by remember { mutableStateOf("") }

    val payload = remember(
        mode, textValue, urlValue, wifiSsid, wifiPass, wifiEnc,
        upiId, upiName, upiAmount, upiNote, vcName, vcPhone, vcEmail, vcCompany
    ) {
        when (mode) {
            QrGeneratorType.TEXT -> QrPayloadBuilder.buildText(textValue)
            QrGeneratorType.URL -> QrPayloadBuilder.buildUrl(urlValue)
            QrGeneratorType.WIFI -> if (wifiSsid.isBlank()) "" else QrPayloadBuilder.buildWifi(wifiSsid, wifiPass, wifiEnc)
            QrGeneratorType.UPI -> QrPayloadBuilder.buildUpi(upiId, upiName, upiAmount, upiNote)
            QrGeneratorType.VCARD -> if (vcName.isBlank() && vcPhone.isBlank()) "" else QrPayloadBuilder.buildVCard(vcName, vcPhone, vcEmail, vcCompany)
        }
    }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(payload) {
        qrBitmap = if (payload.isBlank()) null
        else withContext(Dispatchers.Default) { QrCodeBitmapGenerator.generate(payload, sizePx = 560) }
    }

    val stampLabel = when (mode) {
        QrGeneratorType.UPI -> "UPI QR ${upiName.ifBlank { upiId }}".take(28)
        QrGeneratorType.WIFI -> "Wi-Fi ${wifiSsid}".take(28)
        QrGeneratorType.VCARD -> "Card ${vcName}".take(28)
        QrGeneratorType.URL -> "URL QR"
        QrGeneratorType.TEXT -> "Text QR"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("QR Code Generator") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QrGeneratorType.entries.forEach { t ->
                        FilterChip(
                            selected = mode == t,
                            onClick = { mode = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                when (mode) {
                    QrGeneratorType.TEXT -> {
                        OutlinedTextField(value = textValue, onValueChange = { textValue = it }, label = { Text("Text content") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                    QrGeneratorType.URL -> {
                        OutlinedTextField(value = urlValue, onValueChange = { urlValue = it }, label = { Text("Website URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    QrGeneratorType.WIFI -> {
                        OutlinedTextField(value = wifiSsid, onValueChange = { wifiSsid = it }, label = { Text("Wi-Fi Name (SSID)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = wifiPass, onValueChange = { wifiPass = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("WPA", "WEP", "NOPASS").forEach { enc ->
                                FilterChip(selected = wifiEnc == enc, onClick = { wifiEnc = enc }, label = { Text(enc) })
                            }
                        }
                    }
                    QrGeneratorType.UPI -> {
                        OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("UPI ID (e.g. name@upi)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = upiName, onValueChange = { upiName = it }, label = { Text("Payee Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = upiAmount, onValueChange = { upiAmount = it }, label = { Text("Amount ₹ (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = upiNote, onValueChange = { upiNote = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    QrGeneratorType.VCARD -> {
                        OutlinedTextField(value = vcName, onValueChange = { vcName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = vcPhone, onValueChange = { vcPhone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = vcEmail, onValueChange = { vcEmail = it }, label = { Text("Email (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = vcCompany, onValueChange = { vcCompany = it }, label = { Text("Company (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                qrBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Generated QR code",
                        modifier = Modifier.size(180.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveQrAsStamp(bmp, stampLabel) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Stamp")
                        }
                        Button(
                            onClick = { onShareQr(bmp, stampLabel) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share PNG")
                        }
                    }
                } ?: Text(
                    "Enter details above to preview your offline QR code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
