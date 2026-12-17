package dev.noloquideus.nothingplayer.dna

import android.content.Context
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
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.abs

class AudioDnaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    private val manager = WorkManager.getInstance(appContext)
    private val taskDao = database.audioDnaAnalysisTaskDao()

    fun observe(uri: String): Flow<AudioDnaEntity?> = database.audioDnaDao().observe(uri)
    val allProfiles: Flow<List<AudioDnaEntity>> = database.audioDnaDao().observeAll()
    val analysisTasks: Flow<List<AudioDnaAnalysisTaskEntity>> = taskDao.observeAll()

    fun work(uri: String): Flow<WorkInfo?> = manager.getWorkInfosForUniqueWorkFlow(workName(uri)).map { it.lastOrNull() }

    suspend fun analyze(track: Track, force: Boolean = false) {
        if (!track.isAvailable) return
        val hash = sourceHash(track)
        val now = System.currentTimeMillis()
        val currentProfileHash = database.audioDnaDao().get(track.uri)?.sourceHash
        val existing = taskDao.get(track.uri, hash, AudioDnaAnalysisTaskEntity.DEFAULT_MODE)
        if (AudioDnaBatchPolicy.shouldSkip(force, currentProfileHash, hash, existing)) {
            if (existing == null) taskDao.upsert(AudioDnaAnalysisTaskEntity(track.uri, hash, createdAt = now, updatedAt = now, status = AudioDnaTaskStatus.COMPLETED.name, progress = 100))
            return
        }
        taskDao.upsert(existing?.copy(status = AudioDnaTaskStatus.PENDING.name, progress = 0, attempts = 0, updatedAt = now, error = null)
            ?: AudioDnaAnalysisTaskEntity(track.uri, hash, createdAt = now, updatedAt = now))
        val request = OneTimeWorkRequestBuilder<AudioDnaWorker>()
            .setInputData(workDataOf(AudioDnaWorker.KEY_URI to track.uri, AudioDnaWorker.KEY_HASH to hash, AudioDnaWorker.KEY_MODE to AudioDnaAnalysisTaskEntity.DEFAULT_MODE))
            .addTag(WORK_TAG)
            .build()
        val policy = if (AudioDnaBatchPolicy.shouldReplaceWork(force, currentProfileHash, hash, existing)) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        manager.enqueueUniqueWork(workName(track.uri), policy, request)
    }

    /** Enqueues a cancellable batch without decoding audio on the UI thread. */
    suspend fun analyzeBatch(tracks: Iterable<Track>, force: Boolean = false) {
        recoverStaleTasks()
        for (track in tracks) {
            currentCoroutineContext().ensureActive()
            analyze(track, force)
        }
    }

    suspend fun recoverStaleTasks() {
        taskDao.recoverStaleRunning(System.currentTimeMillis() - STALE_TASK_TIMEOUT_MS, System.currentTimeMillis())
    }

    suspend fun cancel(trackUri: String) {
        manager.cancelUniqueWork(workName(trackUri))
        taskDao.cancelForTrack(trackUri, System.currentTimeMillis())
    }

    suspend fun cancelBatch() {
        manager.cancelAllWorkByTag(WORK_TAG)
        taskDao.cancelPending(System.currentTimeMillis())
    }

    companion object {
        fun sourceHash(track: Track): String = "v$AUDIO_DNA_ALGORITHM_VERSION:${track.audioHash.orEmpty()}:${track.durationMs}:${track.localFilePath.orEmpty()}"

        private fun workName(uri: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray())
            return "audio-dna-" + digest.take(12).joinToString("") { "%02x".format(it) }
        }

        const val WORK_TAG = "audio-dna-analysis"
        const val STALE_TASK_TIMEOUT_MS = 15 * 60 * 1000L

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
        val mode = inputData.getString(KEY_MODE) ?: AudioDnaAnalysisTaskEntity.DEFAULT_MODE
        val database = AppDatabase.get(applicationContext)
        val tasks = database.audioDnaAnalysisTaskDao()
        val existingTask = tasks.get(uri, expectedHash, mode)
        if (existingTask?.taskStatus() == AudioDnaTaskStatus.CANCELLED) return@withContext Result.failure()
        val now = System.currentTimeMillis()
        tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.RUNNING.name, 5, runAttemptCount, now)
        val track = database.trackDao().getByUri(uri) ?: run {
            tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), "Track was removed")
            return@withContext Result.failure()
        }
        if (!track.isAvailable || AudioDnaRepository.sourceHash(track.asExternalModel()) != expectedHash) {
            tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), "Audio source changed or is unavailable")
            return@withContext Result.failure()
        }
        val audioUri = audioLocationUri(uri, track.localFilePath)
        runCatching { AudioDnaAnalyzer(applicationContext).analyze(audioUri, uri, expectedHash) }
            .fold(
                onSuccess = { profile ->
                    val latest = database.trackDao().getByUri(uri)
                    if (latest != null && AudioDnaRepository.sourceHash(latest.asExternalModel()) == expectedHash) {
                        database.audioDnaDao().upsert(profile)
                        tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.COMPLETED.name, 100, runAttemptCount, System.currentTimeMillis())
                        Result.success()
                    } else {
                        tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), "Audio file changed during analysis")
                        Result.failure(workDataOf(KEY_ERROR to "Audio file changed during analysis"))
                    }
                },
                onFailure = {
                    if (it is CancellationException) {
                        val state = tasks.get(uri, expectedHash, mode)?.taskStatus()
                        if (state != AudioDnaTaskStatus.CANCELLED) tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.PENDING.name, 0, runAttemptCount, System.currentTimeMillis(), "Interrupted; pending retry")
                        throw it
                    }
                    val retryable = it is IOException && runAttemptCount < MAX_RETRIES
                    tasks.updateState(uri, expectedHash, mode, if (retryable) AudioDnaTaskStatus.PENDING.name else AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), it.message ?: "Audio analysis failed")
                    if (retryable) Result.retry() else Result.failure(workDataOf(KEY_ERROR to (it.message ?: "Audio analysis failed")))
                },
            )
    }

    companion object {
        const val KEY_URI = "uri"
        const val KEY_HASH = "hash"
        const val KEY_MODE = "mode"
        const val KEY_ERROR = "error"
        const val MAX_RETRIES = 3
    }
}
