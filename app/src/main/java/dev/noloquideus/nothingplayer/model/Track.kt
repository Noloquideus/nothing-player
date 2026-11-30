package dev.noloquideus.nothingplayer.model

data class Track(
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray? = null,
    val isAvailable: Boolean = true,
) {
    override fun equals(other: Any?): Boolean =
        other is Track && uri == other.uri && title == other.title && artist == other.artist &&
            durationMs == other.durationMs && artwork.contentEquals(other.artwork) &&
            isAvailable == other.isAvailable

    override fun hashCode(): Int = 31 * uri.hashCode() + title.hashCode()
}
