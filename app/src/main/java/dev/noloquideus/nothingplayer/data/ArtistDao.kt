package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArtistDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(artist: ArtistEntity): Long
    @Query("DELETE FROM artists WHERE id = :id")
    suspend fun deleteById(id: Long)
    @Query("SELECT * FROM artists WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ArtistEntity?
    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<ArtistEntity>>
    @Query("SELECT * FROM artists WHERE normalizedName = :normalized LIMIT 1")
    suspend fun findByNormalized(normalized: String): ArtistEntity?
    @Query("SELECT * FROM artists WHERE lower(name) LIKE '%' || lower(:query) || '%' ORDER BY name COLLATE NOCASE")
    suspend fun search(query: String): List<ArtistEntity>
}
