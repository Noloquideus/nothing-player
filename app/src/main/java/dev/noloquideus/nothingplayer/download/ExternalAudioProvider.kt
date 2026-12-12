package dev.noloquideus.nothingplayer.download

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup

data class ExternalAudioTrack(val sourceUrl: String, val audioUrl: String, val title: String, val artist: String, val thumbnailUrl: String?)

class PublicAudioPageProvider(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build(),
) {
    fun supports(url: String): Boolean = sourceFor(url) != null

    suspend fun resolve(url: String): ExternalAudioTrack = withContext(Dispatchers.IO) {
        val source = sourceFor(url) ?: throw DownloadFailure.InvalidUrl()
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        val document = client.newCall(request).execute().use { response ->
            if (response.code == 403 || response.code == 451) {
                throw DownloadFailure.Unavailable("${source.label} is unavailable from this network")
            }
            if (!response.isSuccessful) throw DownloadFailure.Network()
            Jsoup.parse(response.body?.string().orEmpty(), url)
        }
        val ogImage = document.selectFirst("meta[property=og:image]")?.attr("content")
        val track = when (source) {
            MusicSource.MP3PARTY -> document.selectFirst(".track__user-panel[data-js-url]")?.let { row ->
                ExternalAudioTrack(
                    url, row.attr("data-js-url"), row.attr("data-js-song-title"), row.attr("data-js-artist-name"),
                    document.baseUri().toHttpUrlOrNull()?.resolve(row.attr("data-js-image"))?.toString(),
                )
            }
            MusicSource.MUZOFOND -> document.selectFirst("li.item:has(li.play[data-url])")?.let { row ->
                ExternalAudioTrack(
                    url, row.selectFirst("li.play")?.attr("data-url").orEmpty(),
                    row.selectFirst("span.track")?.text().orEmpty(), row.selectFirst("span.artist")?.text().orEmpty(), ogImage,
                )
            }
            MusicSource.HITMO -> ExternalAudioTrack(
                url, HITMO_AUDIO.find(document.html())?.value.orEmpty(), document.selectFirst("h1")?.text().orEmpty(),
                document.selectFirst("a[href^=/artists/]")?.text().orEmpty(), ogImage,
            )
            else -> null
        } ?: throw DownloadFailure.Unavailable("The page does not expose a public audio file")
        if (!trustedAudioUrl(source, track.audioUrl)) throw DownloadFailure.UnsafeResponse()
        track.copy(title = track.title.ifBlank { "Imported track" }, artist = track.artist.ifBlank { "Unknown artist" })
    }

    companion object {
        private const val USER_AGENT = "Mozilla/5.0 (Android; Nothing Player)"
        private val HITMO_AUDIO = Regex("https://d[0-9]+\\.hitmo\\.net/[^\\\"\\s]+?\\.mp3", RegexOption.IGNORE_CASE)

        fun sourceFor(value: String): MusicSource? {
            val url = value.toHttpUrlOrNull() ?: return null
            if (url.scheme != "https") return null
            return when {
                url.host in setOf("mp3party.net", "www.mp3party.net") && url.encodedPath.matches(Regex("/music/[0-9]+/?")) -> MusicSource.MP3PARTY
                url.host in setOf("muzofond.fm", "www.muzofond.fm") && url.encodedPath.matches(Regex("/track/[0-9]+/?")) -> MusicSource.MUZOFOND
                url.host == "music.hitmo.net" && url.encodedPath.matches(Regex("/track/[0-9]+/?")) -> MusicSource.HITMO
                else -> null
            }
        }

        fun trustedAudioUrl(source: MusicSource, value: String): Boolean {
            val url = value.toHttpUrlOrNull() ?: return false
            if (url.scheme != "https") return false
            return when (source) {
                MusicSource.MP3PARTY -> url.host.matches(Regex("dl[0-9]+\\.mp3party\\.net")) && url.encodedPath.endsWith(".mp3")
                MusicSource.MUZOFOND -> url.host.endsWith(".muzofond.fm")
                MusicSource.HITMO -> url.host.matches(Regex("d[0-9]+\\.hitmo\\.net")) && url.encodedPath.endsWith(".mp3")
                MusicSource.TUNEMIR -> url.host == "tunemir.com" && url.encodedPath.endsWith(".mp3")
                else -> false
            }
        }
    }
}
