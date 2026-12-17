package dev.noloquideus.nothingplayer.dna

import android.content.Context
import android.net.Uri
import dev.noloquideus.nothingplayer.data.audioLocationUri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.noloquideus.nothingplayer.data.AppDatabase
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.security.MessageDigest
import java.io.File
import kotlin.math.abs

class AudioDnaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    private val manager = WorkManager.getInstance(appContext)

    fun observe(uri: String): Flow<AudioDnaEntity?> = database.audioDnaDao().observe(uri)
    val allProfiles: Flow<List<AudioDnaEntity>> = database.audioDnaDao().observeAll()

    fun work(uri: String): Flow<WorkInfo?> = manager.getWorkInfosForUniqueWorkFlow(workName(uri)).map { it.lastOrNull() }

    suspend fun analyze(track: Track, force: Boolean = false) {
        if (!track.isAvailable) return
        val hash = sourceHash(track)
        if (!force && database.audioDnaDao().get(track.uri)?.sourceHash == hash) return
        val request = OneTimeWorkRequestBuilder<AudioDnaWorker>()
            .setInputData(workDataOf(AudioDnaWorker.KEY_URI to track.uri, AudioDnaWorker.KEY_HASH to hash))
            .build()
        manager.enqueueUniqueWork(workName(track.uri), if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    /** Enqueues a cancellable batch without decoding audio on the UI thread. */
    suspend fun analyzeBatch(tracks: Iterable<Track>, force: Boolean = false) {
        for (track in tracks) {
            currentCoroutineContext().ensureActive()
            analyze(track, force)
        }
    }

    companion object {
        fun sourceHash(track: Track): String = "v$AUDIO_DNA_ALGORITHM_VERSION:${track.audioHash.orEmpty()}:${track.durationMs}:${track.localFilePath.orEmpty()}"

        private fun workName(uri: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray())
            return "audio-dna-" + digest.take(12).joinToString("") { "%02x".format(it) }
        }

        fun similar(seed: AudioDnaEntity, tracks: List<Track>, profiles: List<AudioDnaEntity>): List<Track> {
            val byUri = profiles.associateBy { it.trackUri }
            return tracks.asSequence().filter { it.isAvailable && it.uri != seed.trackUri }
                .mapNotNull { track ->
                    val candidate = byUri[track.uri]?.takeIf { it.sourceHash == sourceHash(track) }
                    val score = if (candidate == null) {
                        // Only the same artist is useful as a temporary metadata fallback.
                        if (!track.artist.equals(tracks.firstOrNull { it.uri == seed.trackUri }?.artist, true)) return@mapNotNull null
                        1_000.0
                    } else {
                        abs(seed.energy - candidate.energy) * 1.4 +
                            abs(seed.bass - candidate.bass) +
                            abs(seed.brightness - candidate.brightness) +
                            abs(seed.atmospheric - candidate.atmospheric) * 0.7 +
                            (if (seed.bpm > 0 && candidate.bpm > 0) abs(seed.bpm - candidate.bpm) * 0.6 else 25.0) +
                            (if (seed.musicalKey == candidate.musicalKey) 0.0 else 12.0)
                    }
                    track to score
                }.sortedBy { it.second }.take(12).map { it.first }.toList()
        }

        /**
         * Builds a playable queue around the current track. Only tracks with a
         * current local profile are included: a DNA queue must be based on
         * measured audio, not on title/artist guesses.
         */
        fun queueByDna(seed: AudioDnaEntity, tracks: List<Track>, profiles: List<AudioDnaEntity>, limit: Int = 24): List<Track> {
            val seedTrack = tracks.firstOrNull { it.uri == seed.trackUri } ?: return emptyList()
            val byUri = profiles.associateBy { it.trackUri }
            val candidates = tracks.asSequence()
                .filter { it.isAvailable && it.uri != seed.trackUri }
                .mapNotNull { track ->
                    val candidate = byUri[track.uri]?.takeIf { it.sourceHash == sourceHash(track) } ?: return@mapNotNull null
                    track to dnaDistance(seed, candidate)
                }
                .sortedBy { it.second }
                .take(limit.coerceAtLeast(1))
                .map { it.first }
                .toList()
            return listOf(seedTrack) + candidates
        }

        fun queueByHarmony(seed: AudioDnaEntity, tracks: List<Track>, profiles: List<AudioDnaEntity>, limit: Int = 24): List<Track> {
            val seedTrack = tracks.firstOrNull { it.uri == seed.trackUri } ?: return emptyList()
            val byUri = profiles.associateBy { it.trackUri }
            val maxPlays = tracks.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
            val candidates = tracks.asSequence()
                .filter { it.isAvailable && it.uri != seed.trackUri }
                .mapNotNull { track ->
                    val candidate = byUri[track.uri]?.takeIf { it.sourceHash == sourceHash(track) } ?: return@mapNotNull null
                    val comparison = compareAudioDna(seed, candidate)
                    if (comparison.harmonicCompatibility < 0.5f) return@mapNotNull null
                    val popularity = (track.playCount.toFloat() / maxPlays).coerceIn(0f, 1f)
                    track to (comparison.harmonicCompatibility * 0.7f + popularity * 0.3f)
                }
                .sortedByDescending { it.second }
                .take(limit.coerceAtLeast(1))
                .map { it.first }
                .toList()
            return listOf(seedTrack) + candidates
        }

        private fun dnaDistance(a: AudioDnaEntity, b: AudioDnaEntity): Double {
            fun d(left: Int, right: Int, weight: Double): Double = kotlin.math.abs(left - right) / 100.0 * weight
            val bpm = if (a.bpm > 0 && b.bpm > 0) (kotlin.math.abs(a.bpm - b.bpm).coerceAtMost(80) / 80.0) * 2.2 else 0.8
            val key = when {
                a.musicalKey == b.musicalKey -> 0.0
                a.musicalKey.substringAfterLast(' ').takeIf { it.isNotBlank() } == b.musicalKey.substringAfterLast(' ').takeIf { it.isNotBlank() } -> 0.35
                else -> 1.0
            }
            return bpm + key +
                d(a.energy, b.energy, 1.6) + d(a.danceability, b.danceability, 1.2) +
                d(a.acousticness, b.acousticness, 0.8) + d(a.instrumentalness, b.instrumentalness, 0.55) +
                d(a.valence, b.valence, 1.0) + d(a.bass, b.bass, 0.9) +
                d(a.brightness, b.brightness, 0.9) + d(a.warmth, b.warmth, 0.65) +
                d(a.dynamic, b.dynamic, 0.55) + d(a.rhythmic, b.rhythmic, 0.9) +
                d(a.atmospheric, b.atmospheric, 0.75) + d(a.speechiness, b.speechiness, 0.35)
        }
    }
}

class AudioDnaWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val uri = inputData.getString(KEY_URI) ?: return@withContext Result.failure()
        val expectedHash = inputData.getString(KEY_HASH) ?: return@withContext Result.failure()
        val database = AppDatabase.get(applicationContext)
        val track = database.trackDao().getByUri(uri) ?: return@withContext Result.failure()
        if (!track.isAvailable || AudioDnaRepository.sourceHash(track.asExternalModel()) != expectedHash) return@withContext Result.failure()
        val audioUri = audioLocationUri(uri, track.localFilePath)
        runCatching { AudioDnaAnalyzer(applicationContext).analyze(audioUri, uri, expectedHash) }
            .fold(
                onSuccess = { profile ->
                    val latest = database.trackDao().getByUri(uri)
                    if (latest != null && AudioDnaRepository.sourceHash(latest.asExternalModel()) == expectedHash) {
                        database.audioDnaDao().upsert(profile)
                        Result.success()
                    } else Result.failure(workDataOf(KEY_ERROR to "Audio file changed during analysis"))
                },
                onFailure = { if (it is kotlinx.coroutines.CancellationException) throw it else Result.failure(workDataOf(KEY_ERROR to (it.message ?: "Audio analysis failed"))) },
            )
    }

    companion object {
        const val KEY_URI = "uri"
        const val KEY_HASH = "hash"
        const val KEY_ERROR = "error"
    }
}
