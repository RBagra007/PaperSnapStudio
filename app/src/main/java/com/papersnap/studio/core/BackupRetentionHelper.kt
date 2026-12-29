package com.papersnap.studio.core

/**
 * Pure-Kotlin retention selector for timestamped auto-backup archives.
 */
data class BackupFileMeta(
    val id: String,
    val name: String,
    val lastModifiedMillis: Long
)

object BackupRetentionHelper {

    val keepCountOptions = listOf(0 to "All", 3 to "Last 3", 5 to "Last 5", 10 to "Last 10", 20 to "Last 20")

    /**
     * Returns backup items that should be deleted so at most [keepCount] newest
     * `.papersnap.backup` files remain. When [keepCount] <= 0, keeps everything.
     */
    fun selectToPrune(files: List<BackupFileMeta>, keepCount: Int): List<BackupFileMeta> {
        if (keepCount <= 0) return emptyList()
        val matching = files.filter { it.name.endsWith(".papersnap.backup", ignoreCase = true) }
        if (matching.size <= keepCount) return emptyList()
        val sortedNewestFirst = matching.sortedWith(
            compareByDescending<BackupFileMeta> { it.lastModifiedMillis }
                .thenByDescending { it.name }
        )
        return sortedNewestFirst.drop(keepCount)
    }
}
