package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY sortOrder ASC, importedAt ASC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY sortOrder ASC, importedAt ASC")
    suspend fun getAll(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE sourceUrl = :sourceUrl LIMIT 1")
    suspend fun getBySourceUrl(sourceUrl: String): TrackEntity?

    @Upsert
    suspend fun upsert(track: TrackEntity)

    @Delete
    suspend fun delete(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("UPDATE tracks SET isAvailable = :available WHERE uri = :uri")
    suspend fun setAvailable(uri: String, available: Boolean)

    @Query("UPDATE tracks SET durationMs = :durationMs, isAvailable = 1 WHERE uri = :uri")
    suspend fun refreshImportedFile(uri: String, durationMs: Long)

    @Query("UPDATE tracks SET title = :title, artist = :artist, lyrics = :lyrics, artwork = :artwork WHERE uri = :uri")
    suspend fun updateMetadata(uri: String, title: String, artist: String, lyrics: String, artwork: ByteArray?)

    @Query("UPDATE tracks SET lyrics = :lyrics WHERE uri = :uri")
    suspend fun updateLyrics(uri: String, lyrics: String)

    @Query("UPDATE tracks SET sortOrder = :sortOrder WHERE uri = :uri")
    suspend fun updateSortOrder(uri: String, sortOrder: Long)

    @Query("UPDATE tracks SET sortOrder = CASE WHEN uri = :firstUri THEN :secondOrder WHEN uri = :secondUri THEN :firstOrder ELSE sortOrder END WHERE uri IN (:firstUri, :secondUri)")
    suspend fun swapSortOrder(firstUri: String, firstOrder: Long, secondUri: String, secondOrder: Long)
}
