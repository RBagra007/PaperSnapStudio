package com.papersnap.studio.core

import org.json.JSONArray
import org.json.JSONObject

data class PageSnapshotInfo(
    val id: String,
    val pageId: Long,
    val fileName: String,
    val label: String,
    val savedAtMillis: Long
)

/**
 * Pure-Kotlin JSON codec persisting up to 3 automatic pre-edit version snapshots per page
 * so users can roll back crops, deskew, finger removal, or margin trims days later.
 */
object PageSnapshotCodec {
    const val MAX_SNAPSHOTS_PER_PAGE = 3

    fun encode(list: List<PageSnapshotInfo>): String = JSONArray().apply {
        list.forEach { s ->
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("pageId", s.pageId)
                    put("fileName", s.fileName)
                    put("label", s.label)
                    put("savedAtMillis", s.savedAtMillis)
                }
            )
        }
    }.toString()

    fun decode(jsonText: String): List<PageSnapshotInfo> = runCatching {
        if (jsonText.isBlank()) return@runCatching emptyList()
        val arr = JSONArray(jsonText)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                val fn = o.optString("fileName", "").trim()
                val pageId = o.optLong("pageId", -1L)
                if (id.isEmpty() || fn.isEmpty() || pageId < 0L) continue
                add(
                    PageSnapshotInfo(
                        id = id,
                        pageId = pageId,
                        fileName = fn,
                        label = o.optString("label", "Before edit"),
                        savedAtMillis = o.optLong("savedAtMillis", 0L)
                    )
                )
            }
        }
    }.getOrElse { emptyList() }
}
