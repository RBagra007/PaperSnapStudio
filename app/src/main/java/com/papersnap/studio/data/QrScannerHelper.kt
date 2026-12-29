package com.papersnap.studio.data

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

data class ScannedBarcode(
    val value: String,
    val typeLabel: String,
    val isUrl: Boolean,
    val displayValue: String = value,
    val isOpenable: Boolean = isUrl,
    val openLabel: String = "Open"
)

/**
 * Offline on-device QR & Barcode scanner powered by bundled ML Kit Barcode Scanning.
 */
object QrScannerHelper {

    private val scanner by lazy {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }

    @OptIn(ExperimentalGetImage::class)
    fun scanFrame(
        proxy: ImageProxy,
        onResult: (ScannedBarcode?) -> Unit
    ) {
        val mediaImage = proxy.image
        if (mediaImage == null) {
            onResult(null)
            return
        }
        try {
            val image = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
            scanner.process(image)
                .addOnSuccessListener { list ->
                    val hit = list.firstOrNull { !it.rawValue.isNullOrBlank() }
                    if (hit == null) {
                        onResult(null)
                    } else {
                        onResult(toScannedBarcode(hit))
                    }
                }
                .addOnFailureListener {
                    onResult(null)
                }
        } catch (_: Throwable) {
            onResult(null)
        }
    }

    private fun toScannedBarcode(hit: Barcode): ScannedBarcode {
        val value = hit.rawValue.orEmpty().trim()
        val isUpi = value.startsWith("upi://", ignoreCase = true)
        val isWebUrl = hit.valueType == Barcode.TYPE_URL ||
            value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
        val isTel = hit.valueType == Barcode.TYPE_PHONE || value.startsWith("tel:", ignoreCase = true)
        val isMail = hit.valueType == Barcode.TYPE_EMAIL || value.startsWith("mailto:", ignoreCase = true)

        val label = when {
            isUpi -> "UPI"
            isWebUrl -> "URL"
            hit.valueType == Barcode.TYPE_WIFI -> "Wi-Fi"
            hit.valueType == Barcode.TYPE_CONTACT_INFO -> "Contact"
            hit.valueType == Barcode.TYPE_EMAIL -> "Email"
            hit.valueType == Barcode.TYPE_PHONE -> "Phone"
            hit.valueType == Barcode.TYPE_SMS -> "SMS"
            hit.valueType == Barcode.TYPE_GEO -> "Location"
            hit.valueType == Barcode.TYPE_ISBN -> "ISBN"
            hit.valueType == Barcode.TYPE_PRODUCT -> "Product"
            hit.format == Barcode.FORMAT_QR_CODE -> "QR Code"
            else -> "Barcode"
        }

        val display = when (hit.valueType) {
            Barcode.TYPE_WIFI -> {
                val wifi = hit.wifi
                if (wifi != null && !wifi.ssid.isNullOrBlank()) {
                    buildString {
                        append("Wi-Fi: ").append(wifi.ssid)
                        if (!wifi.password.isNullOrBlank()) append("\nPass: ").append(wifi.password)
                    }
                } else {
                    value
                }
            }
            Barcode.TYPE_CONTACT_INFO -> {
                val contact = hit.contactInfo
                val name = contact?.name?.formattedName?.takeIf { it.isNotBlank() }
                val phone = contact?.phones?.firstOrNull()?.number?.takeIf { it.isNotBlank() }
                val email = contact?.emails?.firstOrNull()?.address?.takeIf { it.isNotBlank() }
                listOfNotNull(name, phone, email).joinToString("\n").ifBlank { value }
            }
            else -> value
        }

        val (openable, openLabel) = when {
            isUpi -> true to "Open UPI"
            isWebUrl -> true to "Open"
            isTel -> true to "Call"
            isMail -> true to "Email"
            else -> false to "Open"
        }

        return ScannedBarcode(
            value = value,
            typeLabel = label,
            isUrl = isWebUrl,
            displayValue = display,
            isOpenable = openable,
            openLabel = openLabel
        )
    }
}
