package com.papersnap.studio.data

import com.papersnap.studio.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val releaseUrl: String,
    val releaseNotes: String,
    val isUpdateAvailable: Boolean
)

/**
 * Checks GitHub Releases API manually on user click (zero background telemetry).
 */
object UpdateChecker {

    private const val RELEASES_URL = "https://api.github.com/repos/RBagra007/PaperSnapStudio/releases/latest"

    suspend fun checkLatestRelease(currentVersion: String = BuildConfig.VERSION_NAME): Result<AppUpdateInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "PaperSnapStudio-Android/$currentVersion")
                }
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        error("GitHub returned HTTP $code")
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name", "").trim()
                    val htmlUrl = json.optString("html_url", "https://github.com/RBagra007/PaperSnapStudio/releases")
                    val notes = json.optString("body", "").trim()
                    val cleanLatest = tag.removePrefix("v").removePrefix("V")
                    val cleanCurrent = currentVersion.removePrefix("v").removePrefix("V")
                    val updateAvailable = compareSemver(cleanLatest, cleanCurrent) > 0
                    AppUpdateInfo(
                        currentVersion = cleanCurrent,
                        latestVersion = cleanLatest.ifBlank { cleanCurrent },
                        releaseUrl = htmlUrl,
                        releaseNotes = notes,
                        isUpdateAvailable = updateAvailable
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    internal fun compareSemver(a: String, b: String): Int {
        val partsA = a.split('.', '-', '+').mapNotNull { it.toIntOrNull() }
        val partsB = b.split('.', '-', '+').mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
