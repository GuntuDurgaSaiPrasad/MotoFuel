package com.motofuel.tracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateCheckResult(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val releaseUrl: String,
    val releaseNotes: String = ""
)

object UpdateChecker {

    const val RELEASES_PAGE_URL = "https://github.com/GuntuDurgaSaiPrasad/MotoFuel/releases/latest"
    private const val API_URL = "https://api.github.com/repos/GuntuDurgaSaiPrasad/MotoFuel/releases/latest"

    suspend fun checkLatest(currentVersion: String): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) error("GitHub returned HTTP $code")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").removePrefix("v").trim()
                val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL).ifBlank { RELEASES_PAGE_URL }
                val notes = json.optString("body", "").take(220)
                UpdateCheckResult(
                    currentVersion = currentVersion,
                    latestVersion = tag.ifBlank { currentVersion },
                    hasUpdate = tag.isNotBlank() && isNewer(tag, currentVersion),
                    releaseUrl = htmlUrl,
                    releaseNotes = notes
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    fun isNewer(latest: String, current: String): Boolean {
        val lParts = latest.removePrefix("v").split(".").mapNotNull { it.toIntOrNull() }
        val cParts = current.removePrefix("v").split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }
}
