package dev.noloquideus.nothingplayer.model

data class Track(
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray? = null,
    val isAvailable: Boolean = true,
    val lyrics: String = "",
    val lyricsLrc: String = "",
    val lyricsSource: String? = null,
    val lyricsUpdatedAt: Long? = null,
    val sourceType: TrackSource = TrackSource.DEVICE,
    val sourceUrl: String? = null,
    val localFilePath: String? = null,
    val activeAudioVariantId: Long? = null,
    val sortOrder: Long = 0L,
    val artistId: Long? = null,
    val audioHash: String? = null,
    val glyphMode: String? = null,
    val glyphIntensity: Float? = null,
    val glyphEnabled: Boolean? = null,
    val glyphCustomPresetId: String? = null,
    val eqEnabled: Boolean? = null,
    val eqParametric: Boolean? = null,
    val eqPreset: String? = null,
    val eqGains: String? = null,
    val crossfadeEnabled: Boolean? = null,
    val crossfadeDurationMs: Long? = null,
    val progressSegmentStyle: String? = null,
    val progressBarStyle: String? = null,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val totalPlayedMs: Long = 0L,
    val favorite: Boolean = false,
) {
    override fun equals(other: Any?): Boolean =
        other is Track && uri == other.uri && title == other.title && artist == other.artist &&
            durationMs == other.durationMs && artwork.contentEquals(other.artwork) &&
            isAvailable == other.isAvailable && lyrics == other.lyrics &&
            sourceType == other.sourceType && sourceUrl == other.sourceUrl &&
            localFilePath == other.localFilePath && activeAudioVariantId == other.activeAudioVariantId &&
            glyphMode == other.glyphMode && glyphIntensity == other.glyphIntensity &&
            glyphCustomPresetId == other.glyphCustomPresetId && eqEnabled == other.eqEnabled &&
            eqParametric == other.eqParametric && eqPreset == other.eqPreset && eqGains == other.eqGains &&
            crossfadeEnabled == other.crossfadeEnabled && crossfadeDurationMs == other.crossfadeDurationMs &&
            progressSegmentStyle == other.progressSegmentStyle && progressBarStyle == other.progressBarStyle

    override fun hashCode(): Int = 31 * uri.hashCode() + title.hashCode()
}

enum class TrackSource { DEVICE, YOUTUBE, ONLINE }
