package dev.noloquideus.nothingplayer.download

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object YoutubeUrl {
    private val videoIdPattern = Regex("^[A-Za-z0-9_-]{11}$")
    private val watchHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")

    fun parse(raw: String): Result<YoutubeVideoId> = runCatching {
        val url = raw.trim().toHttpUrlOrNull() ?: throw DownloadFailure.InvalidUrl()
        if (url.scheme != "https") throw DownloadFailure.InvalidUrl()
        val id = when (url.host.lowercase()) {
            "youtu.be" -> url.pathSegments.firstOrNull()
            in watchHosts -> if (url.encodedPath == "/watch") url.queryParameter("v") else null
            else -> null
        }
        if (id == null || !videoIdPattern.matches(id)) throw DownloadFailure.InvalidUrl()
        YoutubeVideoId(id)
    }

    fun canonical(videoId: YoutubeVideoId) = "https://www.youtube.com/watch?v=${videoId.value}"
}
