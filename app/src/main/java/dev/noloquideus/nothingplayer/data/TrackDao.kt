package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY importedAt ASC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY importedAt ASC")
    suspend fun getAll(): List<TrackEntity>

    @Upsert
    suspend fun upsert(track: TrackEntity)

    @Delete
    suspend fun delete(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("UPDATE tracks SET isAvailable = :available WHERE uri = :uri")
    suspend fun setAvailable(uri: String, available: Boolean)
}
