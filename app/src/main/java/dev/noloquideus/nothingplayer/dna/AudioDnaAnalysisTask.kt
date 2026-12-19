package dev.noloquideus.nothingplayer.dna

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

enum class AudioDnaTaskStatus {
    PENDING,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

@Entity(
    tableName = "audio_dna_tasks",
    primaryKeys = ["trackUri", "sourceHash", "mode"],
    indices = [Index("status"), Index("updatedAt")],
)
data class AudioDnaAnalysisTaskEntity(
    val trackUri: String,
    val sourceHash: String,
    val mode: String = DEFAULT_MODE,
    val status: String = AudioDnaTaskStatus.PENDING.name,
    val priority: Int = 0,
    val progress: Int = 0,
    val attempts: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val error: String? = null,
) {
    fun taskStatus(): AudioDnaTaskStatus = AudioDnaTaskStatus.entries.firstOrNull { it.name == status }
        ?: AudioDnaTaskStatus.FAILED

    companion object {
        const val DEFAULT_MODE = "standard"
    }
}

@Dao
interface AudioDnaAnalysisTaskDao {
    @Query("SELECT * FROM audio_dna_tasks ORDER BY priority DESC, createdAt ASC")
    fun observeAll(): Flow<List<AudioDnaAnalysisTaskEntity>>

    @Query("SELECT * FROM audio_dna_tasks WHERE trackUri = :trackUri AND sourceHash = :sourceHash AND mode = :mode LIMIT 1")
    suspend fun get(trackUri: String, sourceHash: String, mode: String): AudioDnaAnalysisTaskEntity?

    @Upsert
    suspend fun upsert(task: AudioDnaAnalysisTaskEntity)

    @Query("UPDATE audio_dna_tasks SET status = :status, progress = :progress, attempts = :attempts, updatedAt = :updatedAt, error = :error WHERE trackUri = :trackUri AND sourceHash = :sourceHash AND mode = :mode")
    suspend fun updateState(trackUri: String, sourceHash: String, mode: String, status: String, progress: Int, attempts: Int, updatedAt: Long, error: String? = null)

    @Query("UPDATE audio_dna_tasks SET status = 'RUNNING', progress = :progress, attempts = :attempts, updatedAt = :updatedAt, error = NULL WHERE trackUri = :trackUri AND sourceHash = :sourceHash AND mode = :mode AND status IN ('PENDING', 'RUNNING')")
    suspend fun claimRunning(trackUri: String, sourceHash: String, mode: String, progress: Int, attempts: Int, updatedAt: Long): Int

    @Query("UPDATE audio_dna_tasks SET progress = :progress, updatedAt = :updatedAt WHERE trackUri = :trackUri AND sourceHash = :sourceHash AND mode = :mode AND status = 'RUNNING'")
    suspend fun updateProgress(trackUri: String, sourceHash: String, mode: String, progress: Int, updatedAt: Long): Int

    @Query("UPDATE audio_dna_tasks SET status = 'PENDING', progress = 0, updatedAt = :updatedAt, error = 'Recovered after process stop' WHERE status = 'RUNNING' AND updatedAt < :staleBefore")
    suspend fun recoverStaleRunning(staleBefore: Long, updatedAt: Long): Int

    @Query("UPDATE audio_dna_tasks SET status = 'CANCELLED', updatedAt = :updatedAt, error = :error WHERE trackUri = :trackUri AND status IN ('PENDING', 'RUNNING')")
    suspend fun cancelForTrack(trackUri: String, updatedAt: Long, error: String = "Cancelled by user")

    @Query("UPDATE audio_dna_tasks SET status = 'CANCELLED', updatedAt = :updatedAt, error = :error WHERE status IN ('PENDING', 'RUNNING')")
    suspend fun cancelPending(updatedAt: Long, error: String = "Cancelled by user")

    @Query("UPDATE audio_dna_tasks SET status = 'PAUSED', updatedAt = :updatedAt, error = :error WHERE status IN ('PENDING', 'RUNNING')")
    suspend fun pauseActive(updatedAt: Long, error: String = "Paused by user")

    @Query("UPDATE audio_dna_tasks SET status = 'PENDING', progress = 0, updatedAt = :updatedAt, error = NULL WHERE status = 'PAUSED'")
    suspend fun resumePaused(updatedAt: Long)

    @Query("SELECT trackUri FROM audio_dna_tasks WHERE status IN ('FAILED', 'CANCELLED')")
    suspend fun failedTrackUris(): List<String>

    @Query("DELETE FROM audio_dna_tasks WHERE trackUri = :trackUri")
    suspend fun deleteForTrack(trackUri: String)
}
