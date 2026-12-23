package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.PlaybackException

/** Domain error exposed to UI without leaking player implementation messages. */
enum class PlaybackFailure {
    SOURCE_UNAVAILABLE,
    UNSUPPORTED_AUDIO,
    TRACK_SKIPPED,
    UNKNOWN;

    companion object {
        fun from(error: PlaybackException): PlaybackFailure = when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> SOURCE_UNAVAILABLE
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> UNSUPPORTED_AUDIO
            else -> UNKNOWN
        }
    }
}
