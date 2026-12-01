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
    @ColumnInfo(defaultValue = "'DEVICE'") val sourceType: String = TrackSource.DEVICE.name,
    val sourceUrl: String? = null,
    val localFilePath: String? = null,
    @ColumnInfo(defaultValue = "0") val sortOrder: Long = 0L,
) {
    fun asExternalModel() = Track(
        uri = uri,
        title = title,
        artist = artist,
        durationMs = durationMs,
        artwork = artwork,
        isAvailable = isAvailable,
        lyrics = lyrics,
        sourceType = runCatching { TrackSource.valueOf(sourceType) }.getOrDefault(TrackSource.DEVICE),
        sourceUrl = sourceUrl,
        localFilePath = localFilePath,
        sortOrder = sortOrder,
    )
}
