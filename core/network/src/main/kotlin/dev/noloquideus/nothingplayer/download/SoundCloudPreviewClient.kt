package dev.noloquideus.nothingplayer.download

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

data class SoundCloudTrackPreview(
    val title: String,
    val author: String?,
    val artwork: ByteArray?,
)

/** Metadata-only official oEmbed lookup. No embedded HTML, audio URLs, or audio requests. */
class SoundCloudPreviewClient(client: OkHttpClient = defaultClient) {
    private val http = client.newBuilder().followRedirects(false).followSslRedirects(false)
        .callTimeout(10, TimeUnit.SECONDS).build()

    suspend fun load(page: String): SoundCloudTrackPreview = withContext(Dispatchers.IO) {
        val safePage = SoundCloudImportUrl.parse(page) ?: throw IOException("Invalid SoundCloud link")
        val endpoint = "https://soundcloud.com/oembed".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("format", "json").addQueryParameter("url", safePage).build()
        val payload = read(endpoint, setOf("application/json"), 128 * 1024)
        val metadata = parseMetadata(payload.decodeToString())
        val artwork = metadata.artworkUrl?.let { url ->
            try {
                read(url, setOf("image/jpeg", "image/png"), 512 * 1024)
            } catch (_: IOException) {
                null // Artwork failure must not discard the title or prevent the file picker.
            }
        }
        SoundCloudTrackPreview(metadata.title, metadata.author, artwork)
    }

    private fun read(url: HttpUrl, types: Set<String>, maxBytes: Int): ByteArray {
        val request = Request.Builder().url(url).header("Accept", types.joinToString(", ")).build()
        http.newCall(request).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) throw IOException("SoundCloud details unavailable")
            val type = body.contentType()?.let { "${it.type}/${it.subtype}" }
            if (type !in types || body.contentLength() > maxBytes) throw IOException("Invalid preview response")
            val source = body.source()
            if (source.request(maxBytes.toLong() + 1)) throw IOException("Preview response too large")
            return source.readByteArray()
        }
    }

    internal data class Metadata(val title: String, val author: String?, val artworkUrl: HttpUrl?)

    companion object {
        private val defaultClient = OkHttpClient.Builder().build()
        private val artworkHosts = setOf("i1.sndcdn.com", "i2.sndcdn.com", "i3.sndcdn.com", "i4.sndcdn.com")
        private val artworkPath = Regex("/[A-Za-z0-9_-]+\\.(jpg|jpeg|png)")

        internal fun parseMetadata(payload: String): Metadata {
            val json = Json.parseToJsonElement(payload) as? JsonObject ?: throw IOException("Invalid preview")
            fun string(key: String) = (json[key] as? JsonPrimitive)?.takeIf { it.isString }
                ?.content?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            if (string("provider_name") != "SoundCloud") throw IOException("Invalid preview provider")
            val title = string("title") ?: throw IOException("No track title")
            val author = string("author_name")
            val thumbnail = string("thumbnail_url")?.toHttpUrlOrNull()?.takeIf {
                it.isHttps && it.port == 443 && it.host in artworkHosts &&
                    it.username.isEmpty() && it.password.isEmpty() && it.query == null &&
                    it.fragment == null && artworkPath.matches(it.encodedPath)
            }
            return Metadata(title, author, thumbnail)
        }
    }
}
