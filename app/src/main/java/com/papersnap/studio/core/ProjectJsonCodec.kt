package com.papersnap.studio.core

import org.json.JSONArray
import org.json.JSONObject

data class PortablePageData(
    val name: String,
    val dataUri: String,
    val rot: Int,
    val filter: EnhancementFilter,
    val contrast: Int,
    val bright: Int,
    val text: String
)

data class ParsedDataUri(
    val mimeType: String,
    val bytes: ByteArray
)

/**
 * Encodes and decodes `.papersnap.json` project files compatible with PaperSnap Studio Web v2/v3.
 */
object ProjectJsonCodec {

    const val APP_NAME = "PaperSnap"
    const val SCHEMA_VERSION = 2

    fun encodeProject(pages: List<PortablePageData>): String {
        val arr = JSONArray()
        pages.forEachIndexed { idx, p ->
            arr.put(
                JSONObject().apply {
                    put("id", idx + 1)
                    put("name", p.name)
                    put("src", p.dataUri)
                    put("rot", normalizeRotation(p.rot))
                    put("filter", p.filter.wireValue)
                    put("contrast", p.contrast.coerceIn(70, 170))
                    put("bright", p.bright.coerceIn(70, 140))
                    put("text", p.text)
                }
            )
        }
        return JSONObject().apply {
            put("app", APP_NAME)
            put("version", SCHEMA_VERSION)
            put("pages", arr)
        }.toString()
    }

    fun decodeProject(jsonText: String): List<PortablePageData> {
        val root = JSONObject(jsonText)
        val pages = root.optJSONArray("pages")
            ?: throw IllegalArgumentException("Invalid PaperSnap project file: missing pages")

        return buildList {
            for (i in 0 until pages.length()) {
                val obj = pages.optJSONObject(i) ?: continue
                val src = obj.optString("src", "")
                if (src.isBlank()) continue
                add(
                    PortablePageData(
                        name = obj.optString("name", "Page ${i + 1}").ifBlank { "Page ${i + 1}" },
                        dataUri = src,
                        rot = normalizeRotation(obj.optInt("rot", 0)),
                        filter = EnhancementFilter.fromWire(obj.optString("filter", "original")),
                        contrast = obj.optInt("contrast", 100).coerceIn(70, 170),
                        bright = obj.optInt("bright", 100).coerceIn(70, 140),
                        text = obj.optString("text", "")
                    )
                )
            }
        }
    }

    fun parseDataUri(src: String, base64Decode: (String) -> ByteArray): ParsedDataUri? {
        if (!src.startsWith("data:", ignoreCase = true)) return null
        val commaIndex = src.indexOf(',')
        if (commaIndex <= 5) return null
        val header = src.substring(5, commaIndex)
        val payload = src.substring(commaIndex + 1)
        val mime = header.substringBefore(';').ifBlank { "image/jpeg" }
        val isBase64 = header.contains(";base64", ignoreCase = true)
        return if (isBase64) {
            ParsedDataUri(mime, base64Decode(payload))
        } else {
            null
        }
    }

    fun toJpegDataUri(jpegBytes: ByteArray, base64Encode: (ByteArray) -> String): String =
        "data:image/jpeg;base64,${base64Encode(jpegBytes)}"

    fun normalizeRotation(rot: Int): Int {
        val snapped = ((rot % 360) + 360) % 360
        return when {
            snapped in 45..134 -> 90
            snapped in 135..224 -> 180
            snapped in 225..314 -> 270
            else -> 0
        }
    }
}
