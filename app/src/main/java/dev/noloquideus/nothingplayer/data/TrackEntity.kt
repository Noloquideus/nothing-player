package dev.noloquideus.nothingplayer.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackSource

@Entity(tableName = "tracks")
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
    @ColumnInfo(defaultValue = "0") val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val totalPlayedMs: Long = 0L,
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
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
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        totalPlayedMs = totalPlayedMs,
        favorite = favorite,
    )
}
