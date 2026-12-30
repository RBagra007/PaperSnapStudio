package com.papersnap.studio.core

import org.json.JSONArray
import org.json.JSONObject

data class PersistedOcrBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val text: String
)

/**
 * Pure-Kotlin sidecar JSON codec persisting OCR line bounding boxes per page id so
 * Reader Mode search highlights work immediately after app restarts.
 */
object OcrBoxCodec {

    fun encode(byPage: Map<Long, List<PersistedOcrBox>>): String {
        val root = JSONObject()
        byPage.forEach { (pageId, boxes) ->
            if (boxes.isEmpty()) return@forEach
            val arr = JSONArray()
            boxes.forEach { b ->
                arr.put(
                    JSONObject().apply {
                        put("l", b.left.toDouble())
                        put("t", b.top.toDouble())
                        put("r", b.right.toDouble())
                        put("b", b.bottom.toDouble())
                        put("x", b.text)
                    }
                )
            }
            root.put(pageId.toString(), arr)
        }
        return root.toString()
    }

    fun decode(jsonText: String): Map<Long, List<PersistedOcrBox>> = runCatching {
        if (jsonText.isBlank()) return@runCatching emptyMap()
        val root = JSONObject(jsonText)
        val out = LinkedHashMap<Long, List<PersistedOcrBox>>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val pageId = k.toLongOrNull() ?: continue
            val arr = root.optJSONArray(k) ?: continue
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val text = o.optString("x", "")
                    if (text.isBlank()) continue
                    add(
                        PersistedOcrBox(
                            left = o.optDouble("l", 0.0).toFloat().coerceIn(0f, 1f),
                            top = o.optDouble("t", 0.0).toFloat().coerceIn(0f, 1f),
                            right = o.optDouble("r", 0.0).toFloat().coerceIn(0f, 1f),
                            bottom = o.optDouble("b", 0.0).toFloat().coerceIn(0f, 1f),
                            text = text
                        )
                    )
                }
            }
            if (list.isNotEmpty()) out[pageId] = list
        }
        out
    }.getOrElse { emptyMap() }
}
