package com.papersnap.studio.core

import org.json.JSONArray
import org.json.JSONObject

enum class AppLanguage(val wireValue: String, val label: String) {
    EN("en", "English"),
    HI("hi", "हिंदी");

    companion object {
        fun fromWire(value: String?): AppLanguage =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: EN
    }
}

enum class OcrLanguage(val wireValue: String, val label: String, val shortLabel: String) {
    AUTO("auto", "Auto (EN + हिंदी)", "Auto"),
    LATIN("latin", "English / Latin", "English"),
    DEVANAGARI("devanagari", "Hindi / देवनागरी", "हिंदी"),
    CHINESE("chinese", "Chinese / 中文", "中文"),
    JAPANESE("japanese", "Japanese / 日本語", "日本語"),
    KOREAN("korean", "Korean / 한국어", "한국어");

    companion object {
        fun fromWire(value: String?): OcrLanguage =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: LATIN
    }
}

object OcrTextHelper {
    /**
     * Picks the stronger offline OCR result when running both Latin and Devanagari recognizers
     * in Auto mode (e.g., bilingual Indian ID cards, bills, and notes).
     */
    fun chooseAutoOcrText(latinText: String, devanagariText: String): String {
        val l = latinText.trim()
        val d = devanagariText.trim()
        if (d.isEmpty()) return l
        if (l.isEmpty()) return d
        val devChars = countDevanagariChars(d)
        val devAlnum = d.count { it.isLetterOrDigit() }
        val latAlnum = l.count { it.isLetterOrDigit() }
        return when {
            devChars >= 3 && devChars * 6 >= devAlnum.coerceAtLeast(1) -> d
            latAlnum >= devAlnum -> l
            else -> d
        }
    }

    fun countDevanagariChars(text: String): Int = text.count { it in '\u0900'..'\u097F' }
}

enum class ExportFormat(
    val wireValue: String,
    val label: String,
    val shortLabel: String,
    val extensionLabel: String,
    val mimeType: String,
    val supportsMultiFile: Boolean = false
) {
    PDF("pdf", "PDF Document", "PDF", ".pdf", "application/pdf"),
    LOCKED_PDF("locked_pdf", "Locked PDF (Password)", "Lock PDF", ".pdf", "application/pdf"),
    JPEG("jpeg", "JPEG Images", "JPEG", ".jpg", "image/jpeg", supportsMultiFile = true),
    PNG("png", "PNG Images", "PNG", ".png", "image/png", supportsMultiFile = true),
    LONG_IMAGE("long_image", "Long Scrolling Image", "Long Img", ".jpg", "image/jpeg"),
    DOCX("docx", "Word Document", "DOCX", ".docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    XLSX("xlsx", "Excel Spreadsheet", "XLSX", ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("csv", "Receipts CSV", "CSV", ".csv", "text/csv"),
    TXT("txt", "Plain Text", "TXT", ".txt", "text/plain"),
    MD("md", "Markdown", "MD", ".md", "text/markdown");

    companion object {
        fun fromWire(value: String?): ExportFormat =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: PDF
    }
}

enum class ExportPreset(
    val label: String,
    val qualityPercent: Int,
    val targetMaxSizeKb: Int,
    val margin: PageMargin,
    val paperSize: PaperSize = PaperSize.A4,
    val orientation: PageOrientation = PageOrientation.AUTO,
    val addBookmarks: Boolean? = null,
    val addPageNumbers: Boolean? = null,
    val addTextLayer: Boolean? = null,
    val bookletMode: Boolean = false,
    val darkReadingMode: Boolean = false
) {
    BALANCED("Balanced", qualityPercent = 88, targetMaxSizeKb = 0, margin = PageMargin.NORMAL),
    GOVT_200KB("Govt 200KB", qualityPercent = 72, targetMaxSizeKb = 200, margin = PageMargin.NONE),
    PORTAL_100KB("Exam 100KB", qualityPercent = 58, targetMaxSizeKb = 100, margin = PageMargin.NONE),
    KYC_500KB("KYC 500KB", qualityPercent = 74, targetMaxSizeKb = 500, margin = PageMargin.NONE),
    EMAIL_1MB("Email 1MB", qualityPercent = 80, targetMaxSizeKb = 1024, margin = PageMargin.NORMAL),
    WHATSAPP("WhatsApp", qualityPercent = 68, targetMaxSizeKb = 500, margin = PageMargin.NONE),
    STUDY_NOTES("Study Notes", qualityPercent = 84, targetMaxSizeKb = 0, margin = PageMargin.NORMAL, addBookmarks = true, addPageNumbers = true, addTextLayer = true),
    ARCHIVE_HQ("Archive HQ", qualityPercent = 96, targetMaxSizeKb = 0, margin = PageMargin.NORMAL, addBookmarks = true, addPageNumbers = true, addTextLayer = true),
    BOOKLET_PRINT("Booklet A4", qualityPercent = 88, targetMaxSizeKb = 0, margin = PageMargin.NORMAL, orientation = PageOrientation.LANDSCAPE, bookletMode = true),
    NIGHT_READER("Night PDF", qualityPercent = 84, targetMaxSizeKb = 0, margin = PageMargin.NONE, darkReadingMode = true),
    PRINT_HD("Print HD", qualityPercent = 96, targetMaxSizeKb = 0, margin = PageMargin.NORMAL, addPageNumbers = true)
}

enum class WatermarkPreset(val label: String, val text: String) {
    NONE("None", ""),
    KYC("FOR KYC ONLY", "FOR KYC ONLY"),
    CONFIDENTIAL("CONFIDENTIAL", "CONFIDENTIAL"),
    COPY("COPY ONLY", "COPY ONLY"),
    VERIFIED("VERIFIED", "VERIFIED"),
    CUSTOM("Custom", "")
}

enum class WatermarkPosition(val wireValue: String, val label: String) {
    DIAGONAL("diagonal", "Diagonal"),
    CENTER("center", "Center"),
    TOP_RIGHT("top_right", "Top-Right"),
    BOTTOM_RIGHT("bottom_right", "Bottom-Right"),
    TILED("tiled", "Tiled");

    companion object {
        fun fromWire(value: String?): WatermarkPosition =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: DIAGONAL
    }
}

enum class AnnotationType(val wireValue: String) {
    PEN("pen"),
    HIGHLIGHT("highlight"),
    ERASER("eraser"),
    REDACT_BLACK("redact_black"),
    REDACT_BLUR("redact_blur"),
    SIGNATURE("signature"),
    TEXT_STAMP("text_stamp");

    companion object {
        fun fromWire(value: String?): AnnotationType =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: PEN
    }
}

/** Normalized page coordinate `(0f..1f, 0f..1f)` invariant across preview and export resolutions. */
data class NormPoint(val x: Float, val y: Float)

/**
 * Non-destructive vector overlay markup applied on top of a scanned page during preview,
 * PDF export, and image export without altering the underlying crop/original photo.
 */
data class PageAnnotation(
    val id: String,
    val type: AnnotationType,
    val colorArgb: Long = 0xFF102B27,
    val strokeWidthNorm: Float = 0.008f,
    val alpha: Float = 1f,
    val points: List<NormPoint> = emptyList(),
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
    val text: String = "",
    val signatureId: String? = null,
    val transparentBg: Boolean = false
)

enum class SignatureKind(val wireValue: String) {
    SIGNATURE("signature"),
    STAMP("stamp");

    companion object {
        fun fromWire(value: String?): SignatureKind =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: SIGNATURE
    }
}

/** Reusable vector or uploaded background-removed PNG signature / rubber stamp / company logo. */
data class SavedSignature(
    val id: String,
    val name: String,
    val colorArgb: Long = 0xFF0F2C59,
    val strokes: List<List<NormPoint>> = emptyList(),
    val imageFileName: String? = null,
    val kind: SignatureKind = SignatureKind.SIGNATURE,
    val details: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

object MarkupCodec {
    fun encodeAnnotations(list: List<PageAnnotation>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("type", a.type.wireValue)
                    put("colorArgb", a.colorArgb)
                    put("strokeWidthNorm", a.strokeWidthNorm.toDouble())
                    put("alpha", a.alpha.toDouble())
                    put("left", a.left.toDouble())
                    put("top", a.top.toDouble())
                    put("right", a.right.toDouble())
                    put("bottom", a.bottom.toDouble())
                    put("text", a.text)
                    put("signatureId", a.signatureId ?: JSONObject.NULL)
                    put("transparentBg", a.transparentBg)
                    val ptsArr = JSONArray()
                    a.points.forEach { p ->
                        ptsArr.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
                    }
                    put("points", ptsArr)
                }
            )
        }
    }

    fun decodeAnnotations(arr: JSONArray?): List<PageAnnotation> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "ann_$i")
                val pts = decodePointList(o.optJSONArray("points"))
                val sigId = if (o.has("signatureId") && !o.isNull("signatureId")) {
                    o.optString("signatureId").takeIf { it.isNotBlank() }
                } else {
                    null
                }
                add(
                    PageAnnotation(
                        id = id,
                        type = AnnotationType.fromWire(o.optString("type", "pen")),
                        colorArgb = o.optLong("colorArgb", 0xFF102B27),
                        strokeWidthNorm = o.optDouble("strokeWidthNorm", 0.008).toFloat(),
                        alpha = o.optDouble("alpha", 1.0).toFloat().coerceIn(0.05f, 1f),
                        points = pts,
                        left = o.optDouble("left", 0.0).toFloat(),
                        top = o.optDouble("top", 0.0).toFloat(),
                        right = o.optDouble("right", 0.0).toFloat(),
                        bottom = o.optDouble("bottom", 0.0).toFloat(),
                        text = o.optString("text", ""),
                        signatureId = sigId,
                        transparentBg = o.optBoolean("transparentBg", false)
                    )
                )
            }
        }
    }

    fun encodeSignatures(list: List<SavedSignature>): String = JSONArray().apply {
        list.forEach { sig ->
            put(
                JSONObject().apply {
                    put("id", sig.id)
                    put("name", sig.name)
                    put("colorArgb", sig.colorArgb)
                    put("imageFileName", sig.imageFileName ?: JSONObject.NULL)
                    put("kind", sig.kind.wireValue)
                    put("details", sig.details)
                    put("createdAtMillis", sig.createdAtMillis)
                    val sArr = JSONArray()
                    sig.strokes.forEach { stroke ->
                        val ptsArr = JSONArray()
                        stroke.forEach { p ->
                            ptsArr.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble()))
                        }
                        sArr.put(ptsArr)
                    }
                    put("strokes", sArr)
                }
            )
        }
    }.toString()

    fun decodeSignatures(jsonText: String): List<SavedSignature> = runCatching {
        val arr = JSONArray(jsonText)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "")
                if (id.isBlank()) continue
                val sArr = o.optJSONArray("strokes") ?: JSONArray()
                val strokes = buildList {
                    for (j in 0 until sArr.length()) {
                        val pts = decodePointList(sArr.optJSONArray(j))
                        if (pts.isNotEmpty()) add(pts)
                    }
                }
                val imgFile = if (o.has("imageFileName") && !o.isNull("imageFileName")) {
                    o.optString("imageFileName").takeIf { it.isNotBlank() }
                } else {
                    null
                }
                add(
                    SavedSignature(
                        id = id,
                        name = o.optString("name", "Signature"),
                        colorArgb = o.optLong("colorArgb", 0xFF0F2C59),
                        strokes = strokes,
                        imageFileName = imgFile,
                        kind = SignatureKind.fromWire(o.optString("kind", "signature")),
                        details = o.optString("details", ""),
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
        }
    }.getOrElse { emptyList() }

    private fun decodePointList(arr: JSONArray?): List<NormPoint> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val pair = arr.optJSONArray(i) ?: continue
                if (pair.length() < 2) continue
                add(NormPoint(pair.optDouble(0, 0.0).toFloat(), pair.optDouble(1, 0.0).toFloat()))
            }
        }
    }
}
