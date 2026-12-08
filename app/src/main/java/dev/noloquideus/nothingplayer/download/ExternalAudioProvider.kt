package dev.noloquideus.nothingplayer.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ExternalAudioTrack(val sourceUrl: String, val audioUrl: String, val title: String, val artist: String, val thumbnailUrl: String?)

class Mp3PartyProvider(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build(),
) {
    fun supports(url: String): Boolean = url.toHttpUrlOrNull()?.host?.lowercase() in setOf("mp3party.net", "www.mp3party.net")

    suspend fun resolve(url: String): ExternalAudioTrack = withContext(Dispatchers.IO) {
        if (!supports(url)) throw DownloadFailure.InvalidUrl()
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (response.code == 451) throw DownloadFailure.Unavailable("MP3Party is unavailable from this network")
            if (!response.isSuccessful) throw DownloadFailure.Network()
            val html = response.body?.string().orEmpty()
            val audio = Regex("(?:data-audio-url|data-src|audioUrl|file)\\s*[:=]\\s*[\\\"]([^\\\"]+\\\")", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)?.replace("\\/", "/")
                ?: Regex("<audio[^>]+src=\\\"([^\\\"]+)\\\"", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1)
                ?: throw DownloadFailure.Unavailable("The page does not expose a public audio file")
            val title = Regex("<meta[^>]+property=\\\"og:title\\\"[^>]+content=\\\"([^\\\"]+)", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1)
                ?: "Imported track"
            val image = Regex("<meta[^>]+property=\\\"og:image\\\"[^>]+content=\\\"([^\\\"]+)", RegexOption.IGNORE_CASE).find(html)?.groupValues?.getOrNull(1)
            ExternalAudioTrack(url, audio, title, "Unknown artist", image)
        }
    }

    private companion object { const val USER_AGENT = "NothingPlayer/0.4 (Android)" }
}
