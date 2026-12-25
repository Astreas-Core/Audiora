package com.neww.tunebridge.core.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val releaseNotes: String,
    val downloadUrl: String
)

class UpdateService {
    suspend fun checkForUpdates(): UpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/Astreas-Core/Audiora/releases/latest")
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "Audiora")
            }

            if (connection.responseCode !in 200..299) {
                return@withContext null
            }

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)

            val version = json.optString("tag_name", "").trim()
            if (version.isEmpty()) return@withContext null

            val body = json.optString("body", "").ifBlank { "Bug fixes and improvements." }
            val htmlUrl = json.optString("html_url", "")
            var downloadUrl = htmlUrl

            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name", "")
                    val browserUrl = asset.optString("browser_download_url", "")
                    if (assetName.endsWith(".apk", ignoreCase = true) && browserUrl.isNotBlank()) {
                        downloadUrl = browserUrl
                        break
                    }
                }
            }

            if (downloadUrl.isBlank()) return@withContext null
            UpdateInfo(version = version, releaseNotes = body, downloadUrl = downloadUrl)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun checkForAvailableUpdate(currentVersion: String): UpdateInfo? {
        val latest = checkForUpdates() ?: return null
        return if (isNewerVersion(latest.version, currentVersion)) latest else null
    }

    companion object {
        fun getInstalledVersionName(context: Context): String {
            return try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
            } catch (_: Exception) {
                "Unknown"
            }
        }

        fun openDownloadUrl(context: Context, url: String) {
            if (url.isBlank()) return
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }

        /**
         * Returns true only when [remoteVersion] represents a strictly higher semantic version
         * than [currentVersion] (e.g. "v1.0.5" > "1.0.4", "1.0.10" > "1.0.5").
         */
        fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
            val remoteParts = parseNumericVersionParts(remoteVersion)
            val currentParts = parseNumericVersionParts(currentVersion)
            if (remoteParts.isEmpty() || currentParts.isEmpty()) {
                val normalizedRemote = remoteVersion.trim().removePrefix("v").removePrefix("V")
                val normalizedCurrent = currentVersion.trim().removePrefix("v").removePrefix("V")
                return normalizedRemote.isNotEmpty() &&
                    normalizedCurrent.isNotEmpty() &&
                    normalizedRemote != normalizedCurrent
            }

            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }

        private fun parseNumericVersionParts(raw: String): List<Int> {
            val core = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            if (core.isBlank()) return emptyList()
            return core.split('.')
                .mapNotNull { segment ->
                    val digits = segment.takeWhile { it.isDigit() }
                    digits.toIntOrNull()
                }
        }
    }
}
