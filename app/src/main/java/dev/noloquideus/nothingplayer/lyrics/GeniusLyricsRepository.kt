package dev.noloquideus.nothingplayer.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GeniusCandidate(val title: String, val artist: String, val url: String, val thumbnailUrl: String?)

class GeniusLyricsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build(),
) {
    suspend fun search(query: String): List<GeniusCandidate> = withContext(Dispatchers.IO) {
        val url = "https://genius.com/api/search/multi?per_page=10&q=${URLEncoder.encode(query, "UTF-8")}"
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Genius search failed")
            val raw = response.body?.string().orEmpty()
            val root = JSON.parseToJsonElement(raw).jsonObject
            root["response"]?.jsonObject?.get("sections")?.jsonArray.orEmpty()
                .flatMap { section -> section.jsonObject["hits"]?.jsonArray.orEmpty().mapNotNull { hit ->
                    val result = hit.jsonObject["result"]?.jsonObject ?: return@mapNotNull null
                    val path = result["url"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    if (!path.startsWith("https://genius.com/")) return@mapNotNull null
                    GeniusCandidate(
                        title = result["title"]?.jsonPrimitive?.content.orEmpty(),
                        artist = result["primary_artist"]?.jsonObject?.get("name")?.jsonPrimitive?.content.orEmpty(),
                        url = path,
                        thumbnailUrl = result["song_art_image_thumbnail_url"]?.jsonPrimitive?.content,
                    )
                } }
        }.distinctBy(GeniusCandidate::url).take(10)
    }

    suspend fun fetch(candidate: GeniusCandidate): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(candidate.url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Genius page unavailable")
            val html = response.body?.source()?.let { source ->
                if (source.request(MAX_PAGE_BYTES + 1)) error("Genius page is too large")
                source.readUtf8()
            }.orEmpty()
            val blocks = Regex("<div[^>]*data-lyrics-container=\\\"true\\\"[^>]*>(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
                .findAll(html).map { stripHtml(it.groupValues[1]) }.toList()
            blocks.joinToString("\n\n").trim().takeIf(String::isNotBlank)
                ?: error("Lyrics were not found on this Genius page")
        }
    }

    private fun stripHtml(value: String): String = value
        .replace(Regex("<br\\s*/?>"), "\n")
        .replace(Regex("<script.*?</script>|<style.*?</style>", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#x27;", "'")
        .replace(Regex("[ \\t]+"), " ")
        .trim()

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true; isLenient = true }
        const val MAX_PAGE_BYTES = 2L * 1024 * 1024
        const val USER_AGENT = "NothingPlayer/0.3 (Android)"
    }
}
