package dev.noloquideus.nothingplayer.download

import okhttp3.HttpUrl

@JvmInline
value class YoutubeVideoId(val value: String)

data class ExtractedAudio(
    val videoId: YoutubeVideoId,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val thumbnailUrl: HttpUrl?,
    val streamUrl: HttpUrl,
    val mimeType: String,
    val bitrate: Long,
    val contentLength: Long?,
    val requestHeaders: Map<String, String>,
)

sealed class DownloadFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InvalidUrl : DownloadFailure("Paste a supported YouTube or music track link")
    class Network(cause: Throwable? = null) : DownloadFailure("Network connection failed", cause)
    class Verification(reason: String = "YouTube verification is required; update the app or try another public video") : DownloadFailure(reason)
    class Unavailable(reason: String = "Video is unavailable") : DownloadFailure(reason)
    class Restricted : DownloadFailure("This video requires access the downloader does not use")
    class Live : DownloadFailure("Live streams are not supported")
    class ChangedResponse : DownloadFailure("YouTube changed its public player response; update the app")
    class UnsafeResponse : DownloadFailure("The media response did not pass safety checks")
    class Conversion(cause: Throwable? = null) : DownloadFailure("Audio conversion failed", cause)
    class Runtime(reason: String = "Embedded downloader is unavailable") : DownloadFailure(reason)
    class UnsupportedAudio : DownloadFailure("This video's audio format is not supported on this device")
    class Import : DownloadFailure("The MP3 could not be added to your library")
    class Storage : DownloadFailure("Not enough storage for this track")
    class Cancelled : DownloadFailure("Download cancelled")
}
