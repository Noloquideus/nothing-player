package dev.noloquideus.nothingplayer.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "track_audio_variants",
    indices = [Index("trackUri")],
    foreignKeys = [ForeignKey(
        entity = TrackEntity::class,
        parentColumns = ["uri"],
        childColumns = ["trackUri"],
        onDelete = ForeignKey.CASCADE,
    )],
)
data class TrackAudioVariant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackUri: String,
    val label: String,
    val sourceType: String,
    val sourceUrl: String?,
    val localFilePath: String?,
    val durationMs: Long,
    val audioHash: String?,
    val addedAt: Long,
)

@Dao
interface TrackAudioVariantDao {
    @Query("SELECT * FROM track_audio_variants WHERE trackUri = :trackUri ORDER BY addedAt ASC, id ASC")
    fun observeForTrack(trackUri: String): Flow<List<TrackAudioVariant>>

    @Query("SELECT * FROM track_audio_variants WHERE trackUri = :trackUri ORDER BY addedAt ASC, id ASC")
    suspend fun getForTrack(trackUri: String): List<TrackAudioVariant>

    @Query("SELECT * FROM track_audio_variants WHERE trackUri = :trackUri AND sourceUrl = :sourceUrl LIMIT 1")
    suspend fun getBySource(trackUri: String, sourceUrl: String): TrackAudioVariant?

    @Query("SELECT * FROM track_audio_variants WHERE trackUri = :trackUri AND id = :id LIMIT 1")
    suspend fun getById(trackUri: String, id: Long): TrackAudioVariant?

    @Query("SELECT * FROM track_audio_variants WHERE audioHash = :audioHash LIMIT 1")
    suspend fun findByAudioHash(audioHash: String): TrackAudioVariant?

    @Query("SELECT localFilePath FROM track_audio_variants WHERE localFilePath IS NOT NULL")
    suspend fun referencedLocalFilePaths(): List<String>

    @Query("UPDATE track_audio_variants SET localFilePath = :next WHERE localFilePath = :previous")
    suspend fun replaceLocalFilePath(previous: String, next: String)

    @Insert
    suspend fun insert(variant: TrackAudioVariant): Long

    @Query("UPDATE track_audio_variants SET localFilePath = :path, durationMs = :durationMs, audioHash = :audioHash, addedAt = :addedAt WHERE id = :id")
    suspend fun updateFile(id: Long, path: String, durationMs: Long, audioHash: String?, addedAt: Long)

    @Query("DELETE FROM track_audio_variants WHERE id = :id AND trackUri = :trackUri")
    suspend fun delete(trackUri: String, id: Long)
}
