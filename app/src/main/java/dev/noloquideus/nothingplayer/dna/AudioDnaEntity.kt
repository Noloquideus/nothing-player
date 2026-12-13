package dev.noloquideus.nothingplayer.dna

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Bump whenever extraction or feature math changes so older profiles are not shown as current.
const val AUDIO_DNA_ALGORITHM_VERSION = 3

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
