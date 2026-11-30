package dev.noloquideus.nothingplayer.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.noloquideus.nothingplayer.model.Track

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val artwork: ByteArray?,
    val isAvailable: Boolean,
    val importedAt: Long,
) {
    fun asExternalModel() = Track(uri, title, artist, durationMs, artwork, isAvailable)
}
