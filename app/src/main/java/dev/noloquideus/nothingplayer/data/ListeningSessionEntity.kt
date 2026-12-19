package dev.noloquideus.nothingplayer.data

import androidx.room.Entity
import androidx.room.Index

/** A persisted playback start used for session-level listening analytics. */
@Entity(
    tableName = "listening_sessions",
    indices = [Index("startedAt"), Index("trackUri")],
)
data class ListeningSessionEntity(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val weekday: Int,
    val hourOfDay: Int,
    val trackUri: String,
    val title: String,
    val artist: String,
)
