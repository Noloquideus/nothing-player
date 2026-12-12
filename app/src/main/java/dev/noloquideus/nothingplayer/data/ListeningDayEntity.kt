package dev.noloquideus.nothingplayer.data

import androidx.room.Entity

@Entity(tableName = "listening_days", primaryKeys = ["day", "trackUri"])
data class ListeningDayEntity(
    val day: Long,
    val trackUri: String,
    val title: String,
    val artist: String,
    val playedMs: Long = 0L,
    val playCount: Int = 0,
)
