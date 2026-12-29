package com.papersnap.studio.core

import java.net.URLEncoder

/**
 * Builds standard offline QR payloads for Text, URL, Wi-Fi, Contact (vCard), and UPI payments.
 */
enum class QrGeneratorType(val label: String) {
    TEXT("Text"),
    URL("URL"),
    WIFI("Wi-Fi"),
    UPI("UPI Pay"),
    VCARD("Contact")
}

object QrPayloadBuilder {

    fun buildText(text: String): String = text.trim()

    fun buildUrl(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) return ""
        return if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            clean
        } else {
            "https://$clean"
        }
    }

    fun buildWifi(ssid: String, password: String, encryption: String = "WPA", hidden: Boolean = false): String {
        val s = escapeWifi(ssid.trim())
        val p = escapeWifi(password)
        val enc = encryption.uppercase().takeIf { it in setOf("WPA", "WEP", "NOPASS") } ?: "WPA"
        val hiddenFlag = if (hidden) "H:true;" else ""
        return if (enc == "NOPASS") "WIFI:T:nopass;S:$s;$hiddenFlag;" else "WIFI:T:$enc;S:$s;P:$p;$hiddenFlag;"
    }

    fun buildUpi(upiId: String, payeeName: String = "", amount: String = "", note: String = ""): String {
        val pa = upiId.trim()
        if (pa.isEmpty()) return ""
        fun enc(v: String): String = URLEncoder.encode(v.trim(), "UTF-8").replace("+", "%20")
        return buildString {
            append("upi://pay?pa=").append(enc(pa))
            if (payeeName.isNotBlank()) append("&pn=").append(enc(payeeName))
            val amtClean = amount.trim().replace(",", "")
            if (amtClean.toDoubleOrNull()?.let { it > 0.0 } == true) append("&am=").append(enc(amtClean))
            if (note.isNotBlank()) append("&tn=").append(enc(note))
            append("&cu=INR")
        }
    }

    fun buildVCard(name: String, phone: String, email: String = "", company: String = ""): String =
        BusinessCardParser.toVCard(
            ParsedBusinessCard(
                name = name.trim(),
                company = company.trim(),
                phones = listOfNotNull(phone.trim().takeIf { it.isNotEmpty() }),
                emails = listOfNotNull(email.trim().takeIf { it.isNotEmpty() })
            )
        )

    private fun escapeWifi(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace(":", "\\:")
}
