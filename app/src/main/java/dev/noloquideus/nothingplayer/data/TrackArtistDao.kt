package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface TrackArtistDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<TrackArtistCrossRef>)
    @Query("DELETE FROM track_artists WHERE trackUri = :trackUri")
    suspend fun deleteForTrack(trackUri: String)
    @Query("SELECT artistId FROM track_artists WHERE trackUri = :trackUri")
    suspend fun artistIdsForTrack(trackUri: String): List<Long>
}
