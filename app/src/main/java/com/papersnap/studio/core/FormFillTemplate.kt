package com.papersnap.studio.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Reusable one-tap pack of markup items (text boxes, stamps, dates, signatures)
 * saved inside AppSettings for repeating workflows like KYC packs, Rent Receipts,
 * or Office Approvals.
 */
data class FormFillTemplate(
    val id: String,
    val name: String,
    val annotations: List<PageAnnotation>
)

object FormTemplateCodec {
    fun encodeTemplates(list: List<FormFillTemplate>): JSONArray = JSONArray().apply {
        list.forEach { tpl ->
            put(
                JSONObject().apply {
                    put("id", tpl.id)
                    put("name", tpl.name)
                    put("annotations", MarkupCodec.encodeAnnotations(tpl.annotations))
                }
            )
        }
    }

    fun decodeTemplates(arr: JSONArray?): List<FormFillTemplate> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", "").trim()
                val name = o.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val anns = MarkupCodec.decodeAnnotations(o.optJSONArray("annotations"))
                if (anns.isEmpty()) continue
                add(FormFillTemplate(id = id, name = name, annotations = anns))
            }
        }
    }
}
