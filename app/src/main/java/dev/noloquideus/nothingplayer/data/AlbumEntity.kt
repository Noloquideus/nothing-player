package dev.noloquideus.nothingplayer.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val artwork: ByteArray? = null,
)

@Entity(
    tableName = "album_tracks",
    primaryKeys = ["albumId", "trackUri"],
    foreignKeys = [
        ForeignKey(entity = AlbumEntity::class, parentColumns = ["id"], childColumns = ["albumId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TrackEntity::class, parentColumns = ["uri"], childColumns = ["trackUri"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("trackUri")],
)
data class AlbumTrackEntity(
    val albumId: Long,
    val trackUri: String,
    val sortOrder: Long,
    val glyphMode: String? = null,
    val glyphCustomPresetId: String? = null,
    val glyphIntensity: Float? = null,
    val eqEnabled: Boolean? = null,
    val eqParametric: Boolean? = null,
    val eqPreset: String? = null,
    val eqGains: String? = null,
    val crossfadeEnabled: Boolean? = null,
    val crossfadeDurationMs: Long? = null,
    val progressSegmentStyle: String? = null,
    val progressBarStyle: String? = null,
) {
    fun withSettings(settings: TrackPersonalSettings) = copy(
        glyphMode = settings.glyphMode,
        glyphCustomPresetId = settings.glyphCustomPresetId,
        glyphIntensity = settings.glyphIntensity,
        eqEnabled = settings.equalizer?.enabled,
        eqParametric = settings.equalizer?.parametric,
        eqPreset = settings.equalizer?.preset?.name,
        eqGains = settings.equalizer?.let(dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec::encode),
        crossfadeEnabled = settings.crossfadeEnabled,
        crossfadeDurationMs = settings.crossfadeDurationMs,
        progressSegmentStyle = settings.progressSegmentStyle,
        progressBarStyle = settings.progressBarStyle,
    )

    fun applyTo(track: Track): Track = track.copy(
        glyphMode = glyphMode,
        glyphCustomPresetId = glyphCustomPresetId,
        glyphIntensity = glyphIntensity,
        eqEnabled = eqEnabled,
        eqParametric = eqParametric,
        eqPreset = eqPreset,
        eqGains = eqGains,
        crossfadeEnabled = crossfadeEnabled,
        crossfadeDurationMs = crossfadeDurationMs,
        progressSegmentStyle = progressSegmentStyle,
        progressBarStyle = progressBarStyle,
    )
}
