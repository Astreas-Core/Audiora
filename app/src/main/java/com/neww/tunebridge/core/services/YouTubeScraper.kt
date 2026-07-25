package com.neww.tunebridge.core.services

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import com.neww.tunebridge.core.models.TrackModel
import org.json.JSONArray
import org.json.JSONObject
import android.util.Base64
import android.text.Html
import java.net.URLEncoder
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import com.neww.tunebridge.core.db.SettingsRepository
import kotlinx.coroutines.flow.first

class YouTubeScraper(private val okHttpClient: OkHttpClient, private val gson: Gson, private val settingsRepository: SettingsRepository) {
    
    private suspend fun decryptUrl(encryptedUrl: String): String {
        try {
            val key = "38346591".toByteArray()
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "DES"))
            val decoded = Base64.decode(encryptedUrl, Base64.DEFAULT)
            val decryptedBytes = cipher.doFinal(decoded)
            var decrypted = String(decryptedBytes)
            
            val quality = settingsRepository.audioQualityFlow.first()
            if (quality == "High") {
                decrypted = decrypted.replace("_96_p.mp4", "_320.mp4")
                    .replace("_96_p.m4a", "_320.mp4")
                    .replace("_96.mp4", "_320.mp4")
                    .replace("_160.mp4", "_320.mp4")
            } else if (quality == "Low") {
                decrypted = decrypted.replace("_320.mp4", "_128.mp4")
                    .replace("_96_p.mp4", "_128.mp4")
                    .replace("_96_p.m4a", "_128.mp4")
                    .replace("_96.mp4", "_128.mp4")
                    .replace("_160.mp4", "_128.mp4")
            }
            
            return decrypted
        } catch (e: Exception) {
            e.printStackTrace()
            return ""
        }
    }

    private suspend fun getJioSaavnResults(query: String): JSONArray? {
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.jiosaavn.com/api.php?__call=search.getResults&q=$encoded&n=5&p=1&_format=json&_marker=0&ctx=web6dot0"
            val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            
            okHttpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string() ?: return null
                    val json = JSONObject(body)
                    return json.optJSONArray("results")
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    suspend fun searchVideoId(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        val cleanTitle = title.replace(Regex("\\(.*?\\)|\\[.*?\\]"), "").substringBefore(" - ").trim()
        val queries = listOf(
            "$title $artist",
            "$cleanTitle $artist",
            title
        )
        
        var bestFallback: String? = null
        
        for (q in queries) {
            if (q.isBlank()) continue
            val results = getJioSaavnResults(q)
            if (results != null && results.length() > 0) {
                if (bestFallback == null) {
                    bestFallback = results.getJSONObject(0).optString("encrypted_media_url")
                }
                
                for (i in 0 until results.length()) {
                    val song = results.getJSONObject(i)
                    val resTitle = Html.fromHtml(song.optString("title"), Html.FROM_HTML_MODE_LEGACY).toString().lowercase()
                    
                    val cleanQTitle = cleanTitle.lowercase()
                    if (resTitle.contains(cleanQTitle) || cleanQTitle.contains(resTitle)) {
                        return@withContext song.optString("encrypted_media_url")
                    }
                }
            }
        }
        
        return@withContext bestFallback
    }

    suspend fun getStreamUrl(videoId: String): String? = withContext(Dispatchers.IO) {
        // Here videoId is actually the encrypted_media_url
        if (videoId.isEmpty() || !videoId.contains(Regex("[a-zA-Z0-9+/=]+"))) return@withContext null
        return@withContext decryptUrl(videoId)
    }

    suspend fun search(query: String): List<TrackModel> = withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "https://www.jiosaavn.com/api.php?__call=search.getResults&q=$encodedQuery&n=50&p=1&_format=json&_marker=0&ctx=web6dot0"
        
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()

        val resultsList = mutableListOf<TrackModel>()
        
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext resultsList
                val body = response.body?.string() ?: return@withContext resultsList
                
                val json = JSONObject(body)
                val results = json.optJSONArray("results") ?: return@withContext resultsList
                
                for (i in 0 until results.length()) {
                    val song = results.getJSONObject(i)
                    
                    val id = song.optString("id")
                    var title = song.optString("song", "Unknown")
                    title = Html.fromHtml(title, Html.FROM_HTML_MODE_LEGACY).toString()
                    
                    var artist = song.optString("primary_artists", "Unknown")
                    artist = Html.fromHtml(artist, Html.FROM_HTML_MODE_LEGACY).toString()
                    
                    var albumName = song.optString("album", "Unknown")
                    albumName = Html.fromHtml(albumName, Html.FROM_HTML_MODE_LEGACY).toString()
                    
                    var image = song.optString("image", "")
                    image = image.replace("150x150", "500x500") // Get better quality art
                    
                    val durationSecs = song.optInt("duration", 0)
                    val encryptedMediaUrl = song.optString("encrypted_media_url", "")
                    
                    resultsList.add(
                        TrackModel(
                            id = id,
                            title = title,
                            artist = artist,
                            albumName = albumName,
                            albumArtUrl = image,
                            durationMs = durationSecs * 1000L,
                            youtubeVideoId = encryptedMediaUrl
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        return@withContext resultsList
    }
}
