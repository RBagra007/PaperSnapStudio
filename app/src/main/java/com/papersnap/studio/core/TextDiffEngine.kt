package com.papersnap.studio.core

/**
 * Pure-Kotlin LCS line-by-line diff engine for comparing two scanned document versions.
 */
enum class DiffOp { EQUAL, ADDED, REMOVED }

data class DiffLine(
    val op: DiffOp,
    val text: String
)

data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
    val unchangedCount: Int
)

object TextDiffEngine {

    fun diffLines(leftText: String, rightText: String, maxLines: Int = 250): DiffResult {
        val a = leftText.lines().map { it.trimEnd() }.take(maxLines)
        val b = rightText.lines().map { it.trimEnd() }.take(maxLines)
        val n = a.size
        val m = b.size

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<DiffLine>()
        var i = 0; var j = 0
        var added = 0; var removed = 0; var unchanged = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    out.add(DiffLine(DiffOp.EQUAL, a[i]))
                    unchanged++; i++; j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(DiffLine(DiffOp.REMOVED, a[i]))
                    removed++; i++
                }
                else -> {
                    out.add(DiffLine(DiffOp.ADDED, b[j]))
                    added++; j++
                }
            }
        }
        while (i < n) {
            out.add(DiffLine(DiffOp.REMOVED, a[i++])); removed++
        }
        while (j < m) {
            out.add(DiffLine(DiffOp.ADDED, b[j++])); added++
        }
        return DiffResult(out, added, removed, unchanged)
    }
}
