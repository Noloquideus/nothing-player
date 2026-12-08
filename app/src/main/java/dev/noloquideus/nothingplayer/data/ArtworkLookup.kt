package dev.noloquideus.nothingplayer.data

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

class ArtworkLookup(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build(),
) {
    suspend fun find(artist: String, title: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode("$artist $title", "UTF-8")
            val search = Request.Builder().url("https://itunes.apple.com/search?term=$query&entity=song&limit=1").header("User-Agent", USER_AGENT).build()
            val itunesUrl = client.newCall(search).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject["results"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("artworkUrl100")?.jsonPrimitive?.content?.replace("100x100", "600x600")
            }
            val imageUrl = itunesUrl ?: run {
                val deezer = Request.Builder()
                    .url("https://api.deezer.com/search?q=${URLEncoder.encode("$artist $title", "UTF-8")}")
                    .header("User-Agent", USER_AGENT)
                    .build()
                client.newCall(deezer).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching null
                    Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject["data"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("album")?.jsonObject?.get("cover_xl")?.jsonPrimitive?.content
                }
            } ?: return@runCatching null
            val image = Request.Builder().url(imageUrl).header("User-Agent", USER_AGENT).build()
            client.newCall(image).execute().use { response -> if (response.isSuccessful) response.body?.bytes() else null }
        }.getOrNull()
    }

    private companion object { const val USER_AGENT = "NothingPlayer/0.4 (Android)" }
}
