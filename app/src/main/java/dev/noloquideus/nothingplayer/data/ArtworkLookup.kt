package dev.noloquideus.nothingplayer.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import dev.noloquideus.nothingplayer.network.SharedHttpClient
import java.net.URLEncoder

class ArtworkLookup(
    private val client: OkHttpClient = SharedHttpClient.metadata,
) {
    suspend fun find(artist: String, title: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode("$artist $title", "UTF-8")
            val search = Request.Builder().url("https://itunes.apple.com/search?term=$query&entity=song&limit=10").header("User-Agent", USER_AGENT).build()
            val itunesUrl = client.newCall(search).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject["results"]?.jsonArray?.firstOrNull {
                        val row = it.jsonObject
                        sameMetadata(row["artistName"]?.jsonPrimitive?.content, artist) &&
                            sameMetadata(row["trackName"]?.jsonPrimitive?.content, title)
                    }
                    ?.jsonObject?.get("artworkUrl100")?.jsonPrimitive?.content?.replace("100x100", "600x600")
            }
            val imageUrl = itunesUrl ?: run {
                val deezer = Request.Builder()
                    .url("https://api.deezer.com/search?q=${URLEncoder.encode("$artist $title", "UTF-8")}")
                    .header("User-Agent", USER_AGENT)
                    .build()
                client.newCall(deezer).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching null
                    Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject["data"]?.jsonArray?.firstOrNull {
                            val row = it.jsonObject
                            sameMetadata(row["title"]?.jsonPrimitive?.content, title) &&
                                sameMetadata(row["artist"]?.jsonObject?.get("name")?.jsonPrimitive?.content, artist)
                        }
                        ?.jsonObject?.get("album")?.jsonObject?.get("cover_xl")?.jsonPrimitive?.content
                }
            } ?: return@runCatching null
            val image = Request.Builder().url(imageUrl).header("User-Agent", USER_AGENT).build()
            client.newCall(image).execute().use { response -> if (response.isSuccessful) response.body?.bytes() else null }
        }.getOrNull()
    }

    private fun sameMetadata(a: String?, b: String): Boolean {
        fun normalize(value: String) = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
            .lowercase(java.util.Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        return a != null && normalize(b).isNotBlank() && normalize(a) == normalize(b)
    }

    private companion object { const val USER_AGENT = "NothingPlayer/0.4 (Android)" }
}
