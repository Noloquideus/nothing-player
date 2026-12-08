package dev.noloquideus.nothingplayer.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GeniusCandidate(
    val title: String,
    val artist: String,
    val url: String,
    val thumbnailUrl: String? = null,
    val lyrics: String? = null,
    val syncedLyrics: String? = null,
)

/** Compatibility-named repository; automatic lookup now uses the free LRCLIB API. */
class GeniusLyricsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build(),
) {
    suspend fun search(query: String): List<GeniusCandidate> = withContext(Dispatchers.IO) {
        val url = "https://lrclib.net/api/search?q=${URLEncoder.encode(query, "UTF-8")}"
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Lyrics search failed (${response.code})")
            val root = JSON.parseToJsonElement(response.body?.string().orEmpty()) as? JsonArray ?: JsonArray(emptyList())
            root.mapNotNull { item ->
                val json = item.jsonObject
                val title = json["trackName"]?.jsonPrimitive?.content.orEmpty().ifBlank { json["name"]?.jsonPrimitive?.content.orEmpty() }
                val artist = json["artistName"]?.jsonPrimitive?.content.orEmpty()
                if (title.isBlank()) null else GeniusCandidate(
                    title = title,
                    artist = artist,
                    url = "https://lrclib.net/api/get/${json["id"]?.jsonPrimitive?.content.orEmpty()}",
                    lyrics = json["plainLyrics"]?.jsonPrimitive?.contentOrNull,
                    syncedLyrics = json["syncedLyrics"]?.jsonPrimitive?.contentOrNull,
                )
            }.take(10)
        }
    }

    suspend fun fetch(candidate: GeniusCandidate): String = withContext(Dispatchers.IO) {
        candidate.syncedLyrics?.takeIf(String::isNotBlank)?.trim()?.let { return@withContext it }
        candidate.lyrics?.takeIf(String::isNotBlank)?.trim()?.let { return@withContext it }
        val request = Request.Builder().url(candidate.url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Lyrics unavailable (${response.code})")
            val json = JSON.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
            json["syncedLyrics"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
                ?: json["plainLyrics"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
                ?: error("Lyrics were not found")
        }
    }

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true; isLenient = true }
        const val USER_AGENT = "NothingPlayer/0.4 (Android)"
    }
}
