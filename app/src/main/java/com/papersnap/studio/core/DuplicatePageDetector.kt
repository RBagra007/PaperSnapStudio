package com.papersnap.studio.core

/**
 * Detects duplicate pages within a document using exact hex page hashes
 * (or near-duplicate matching when hashes share at least 90% hex nibble positions).
 */
data class DuplicatePagePair(
    val originalPageId: Long,
    val duplicatePageId: Long,
    val originalName: String,
    val duplicateName: String
)

object DuplicatePageDetector {

    fun findDuplicates(pages: List<DocumentPage>): List<DuplicatePagePair> {
        if (pages.size < 2) return emptyList()
        val seen = mutableListOf<DocumentPage>()
        val duplicates = mutableListOf<DuplicatePagePair>()

        for (page in pages) {
            val h = page.pageHash.trim().lowercase()
            if (h.isEmpty()) continue
            val match = seen.firstOrNull { prev ->
                val ph = prev.pageHash.trim().lowercase()
                ph.isNotEmpty() && isDuplicateHash(ph, h)
            }
            if (match != null) {
                duplicates.add(DuplicatePagePair(match.id, page.id, match.name, page.name))
            } else {
                seen.add(page)
            }
        }
        return duplicates
    }

    private fun isDuplicateHash(a: String, b: String): Boolean {
        if (a == b) return true
        // Hamming similarity for perceptual hex fingerprints of equal length (>= 12 chars)
        if (a.length == b.length && a.length >= 12) {
            val matches = a.indices.count { a[it] == b[it] }
            return matches * 10 >= a.length * 9
        }
        return false
    }
}
