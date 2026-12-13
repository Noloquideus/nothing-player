package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {
    @Query("SELECT * FROM albums ORDER BY createdAt DESC")
    fun observeAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums ORDER BY createdAt DESC")
    suspend fun getAlbums(): List<AlbumEntity>

    @Query("SELECT * FROM album_tracks ORDER BY albumId, sortOrder")
    fun observeAllTracks(): Flow<List<AlbumTrackEntity>>

    @Query("SELECT * FROM album_tracks WHERE albumId = :albumId ORDER BY sortOrder")
    suspend fun tracksInAlbum(albumId: Long): List<AlbumTrackEntity>

    @Query("SELECT * FROM album_tracks WHERE trackUri = :trackUri")
    suspend fun albumsForTrack(trackUri: String): List<AlbumTrackEntity>

    @Query("SELECT * FROM album_tracks WHERE albumId = :albumId AND trackUri = :trackUri LIMIT 1")
    suspend fun findTrack(albumId: Long, trackUri: String): AlbumTrackEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM albums WHERE id = :albumId)")
    suspend fun exists(albumId: Long): Boolean

    @Insert
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("UPDATE albums SET title = :title, artwork = :artwork WHERE id = :albumId")
    suspend fun updateAlbum(albumId: Long, title: String, artwork: ByteArray?)

    @Query("DELETE FROM albums WHERE id = :albumId")
    suspend fun deleteAlbum(albumId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrack(track: AlbumTrackEntity)

    @Update
    suspend fun updateTrack(track: AlbumTrackEntity)

    @Query("DELETE FROM album_tracks WHERE albumId = :albumId AND trackUri = :trackUri")
    suspend fun removeTrack(albumId: Long, trackUri: String)
}
