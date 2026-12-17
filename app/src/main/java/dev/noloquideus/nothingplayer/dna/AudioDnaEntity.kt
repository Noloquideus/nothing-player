package dev.noloquideus.nothingplayer.dna

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Bump whenever extraction or feature math changes so older profiles are not shown as current.
const val AUDIO_DNA_ALGORITHM_VERSION = 6

@Entity(tableName = "audio_dna")
data class AudioDnaEntity(
    @PrimaryKey val trackUri: String,
    val sourceHash: String,
    val analyzedAt: Long,
    val bpm: Int,
    val musicalKey: String,
    val energy: Int,
    val bass: Int,
    val brightness: Int,
    val warmth: Int,
    val dynamic: Int,
    val rhythmic: Int,
    val atmospheric: Int,
    val loudnessDbfs: Float,
    val mood: String,
    val waveform: String,
    val waveformMedium: String = "",
    val waveformFine: String = "",
    val analysisVersion: Int = AUDIO_DNA_ALGORITHM_VERSION,
    val bpmConfidence: Float = 0f,
    val halfTime: Boolean = false,
    val doubleTime: Boolean = false,
    val keyConfidence: Float = 0f,
    val loudnessLufs: Float = -70f,
    val truePeakDbtp: Float = -70f,
    val crestFactorDb: Float = 0f,
    val loudnessRangeLu: Float = 0f,
    val energyNormalized: Int = 0,
    val bassLow: Int = 0,
    val bassMid: Int = 0,
    val bassHigh: Int = 0,
    val structureJson: String? = null,
    val samplePeakDbfs: Float? = null,
    val spectralBandsJson: String? = null,
    val beatTimesJson: String? = null,
    val sampleRateHz: Int? = null,
    val channelCount: Int? = null,
    val analyzedDurationMs: Long? = null,
    val integratedLufsMeasured: Float? = null,
    val truePeakDbtpMeasured: Float? = null,
    val loudnessRangeLuMeasured: Float? = null,
    // Local estimates inspired by the extended Audio DNA proposal. They are
    // intentionally stored separately from the native traits so a future
    // cloud/model provider can be added without changing the UI contract.
    val acousticness: Int = 0,
    val danceability: Int = 0,
    val instrumentalness: Int = 0,
    val liveness: Int = 0,
    val speechiness: Int = 0,
    val valence: Int = 0,
    // Category of each trait: "measured" (directly measured from PCM), "estimated"
    // (heuristic approximation, not ground truth), "ml_predicted" (future model
    // component — vocals, instruments, genre, embeddings — not produced yet).
    // Stored as a JSON map of trait name -> category so downstream consumers and any
    // future recommendation model can weight traits by reliability instead of treating
    // correlated heuristics as authoritative measurements.
    val dnaCategoryJson: String? = null,
) {
    fun waveformBars(): List<Int> = waveform.split(',').mapNotNull(String::toIntOrNull)
}

@Dao
interface AudioDnaDao {
    @Query("SELECT * FROM audio_dna WHERE trackUri = :uri LIMIT 1")
    fun observe(uri: String): Flow<AudioDnaEntity?>

    @Query("SELECT * FROM audio_dna WHERE trackUri = :uri LIMIT 1")
    suspend fun get(uri: String): AudioDnaEntity?

    @Query("SELECT * FROM audio_dna")
    fun observeAll(): Flow<List<AudioDnaEntity>>

    @Upsert
    suspend fun upsert(profile: AudioDnaEntity)

    @Query("DELETE FROM audio_dna WHERE trackUri = :uri")
    suspend fun delete(uri: String)
}
