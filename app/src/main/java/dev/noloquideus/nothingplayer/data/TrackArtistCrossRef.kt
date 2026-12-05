package dev.noloquideus.nothingplayer.data

import androidx.room.Entity

@Entity(tableName = "track_artists", primaryKeys = ["trackUri", "artistId"])
data class TrackArtistCrossRef(val trackUri: String, val artistId: Long)
