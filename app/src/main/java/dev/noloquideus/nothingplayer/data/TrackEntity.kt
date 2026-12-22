package dev.noloquideus.nothingplayer.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackSource

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["audioHash"]),
        Index(value = ["sourceUrl"]),
        Index(value = ["artistId"]),
        Index(value = ["sortOrder"]),
    ],
)
data class TrackEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray?,
    val isAvailable: Boolean,
    val importedAt: Long,
    @ColumnInfo(defaultValue = "''") val lyrics: String = "",
    @ColumnInfo(defaultValue = "''") val lyricsLrc: String = "",
    val lyricsSource: String? = null,
    val lyricsUpdatedAt: Long? = null,
    @ColumnInfo(defaultValue = "'DEVICE'") val sourceType: String = TrackSource.DEVICE.name,
    val sourceUrl: String? = null,
    val localFilePath: String? = null,
    val activeAudioVariantId: Long? = null,
    @ColumnInfo(defaultValue = "0") val sortOrder: Long = 0L,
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
    @ColumnInfo(defaultValue = "0") val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val totalPlayedMs: Long = 0L,
    // Legacy metadata retained for database/backup compatibility; no active favorites feature.
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
    val deletedAt: Long? = null,
) {
    fun asExternalModel() = Track(
        uri = uri,
        title = title,
        artist = artist,
        durationMs = durationMs,
        artwork = artwork,
        isAvailable = isAvailable,
        lyrics = lyrics,
        lyricsLrc = lyricsLrc,
        lyricsSource = lyricsSource,
        lyricsUpdatedAt = lyricsUpdatedAt,
        sourceType = runCatching { TrackSource.valueOf(sourceType) }.getOrDefault(TrackSource.DEVICE),
        sourceUrl = sourceUrl,
        localFilePath = localFilePath,
        activeAudioVariantId = activeAudioVariantId,
        sortOrder = sortOrder,
        artistId = artistId,
        audioHash = audioHash,
        glyphMode = glyphMode,
        glyphIntensity = glyphIntensity,
        glyphEnabled = glyphEnabled,
        glyphCustomPresetId = glyphCustomPresetId,
        eqEnabled = eqEnabled,
        eqParametric = eqParametric,
        eqPreset = eqPreset,
        eqGains = eqGains,
        crossfadeEnabled = crossfadeEnabled,
        crossfadeDurationMs = crossfadeDurationMs,
        progressSegmentStyle = progressSegmentStyle,
        progressBarStyle = progressBarStyle,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        totalPlayedMs = totalPlayedMs,
    )
}
