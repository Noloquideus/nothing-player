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
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.security.MessageDigest

class AudioDnaRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.get(appContext)
    private val manager = WorkManager.getInstance(appContext)
    private val taskDao = database.audioDnaAnalysisTaskDao()
    private val schedulingMutex = Mutex()
    private val preferences = appContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun observe(uri: String): Flow<AudioDnaEntity?> = database.audioDnaDao().observe(uri)
    val allProfiles: Flow<List<AudioDnaEntity>> = database.audioDnaDao().observeAll()
    val analysisTasks: Flow<List<AudioDnaAnalysisTaskEntity>> = taskDao.observeAll()

    fun work(uri: String): Flow<WorkInfo?> = manager.getWorkInfosForUniqueWorkFlow(workName(uri)).map { it.lastOrNull() }

    suspend fun analyze(
        track: Track,
        force: Boolean = false,
        priority: Int = 0,
        automatic: Boolean = true,
    ): Boolean {
        if (!track.isAvailable) return false
        val hash = sourceHash(track)
        val now = System.currentTimeMillis()
        val currentProfileHash = database.audioDnaDao().get(track.uri)?.sourceHash
        val existing = taskDao.get(track.uri, hash, AudioDnaAnalysisTaskEntity.DEFAULT_MODE)
        val workIsActive = existing?.taskStatus() in setOf(AudioDnaTaskStatus.PENDING, AudioDnaTaskStatus.RUNNING) && hasActiveWork(track.uri)
        if (AudioDnaBatchPolicy.shouldSkip(force, currentProfileHash, hash, existing, automatic, workIsActive)) {
            if (existing == null && currentProfileHash == hash) {
                taskDao.upsert(AudioDnaAnalysisTaskEntity(track.uri, hash, createdAt = now, updatedAt = now, status = AudioDnaTaskStatus.COMPLETED.name, progress = 100))
            }
            return false
        }
        taskDao.upsert(existing?.copy(status = AudioDnaTaskStatus.PENDING.name, progress = 0, attempts = 0, updatedAt = now, error = null)
            ?: AudioDnaAnalysisTaskEntity(track.uri, hash, createdAt = now, updatedAt = now, priority = priority))
        val request = OneTimeWorkRequestBuilder<AudioDnaWorker>()
            .setInputData(workDataOf(AudioDnaWorker.KEY_URI to track.uri, AudioDnaWorker.KEY_HASH to hash, AudioDnaWorker.KEY_MODE to AudioDnaAnalysisTaskEntity.DEFAULT_MODE))
            .addTag(WORK_TAG)
            .build()
        val policy = if (AudioDnaBatchPolicy.shouldReplaceWork(force, currentProfileHash, hash, existing)) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        manager.enqueueUniqueWork(workName(track.uri), policy, request)
        return true
    }

    /**
     * Enqueues analysis in small pages. WorkManager still owns the durable queue,
     * while paging prevents a large library from monopolising the caller coroutine
     * and gives newly imported tracks a chance to enter the queue promptly.
     */
    suspend fun analyzeBatch(tracks: Iterable<Track>, force: Boolean = false, pageSize: Int = DEFAULT_PAGE_SIZE): Int {
        return scheduleAutomatic(
            tracks = tracks,
            force = force,
            maxNew = pageSize.coerceAtLeast(1),
            automatic = !force,
        )
    }

    /**
     * Rebuilds every available library profile. Only the active WorkManager
     * slots are enqueued immediately; the application scheduler fills the
     * remaining pages as each analysis reaches a terminal state.
     */
    suspend fun rebuildAll(tracks: Iterable<Track>): Int {
        preferences.edit().putBoolean(KEY_AUTOMATIC_PAUSED, false).apply()
        return scheduleAutomatic(
            tracks = tracks,
            force = true,
            maxNew = MAX_ACTIVE_WORK,
            automatic = false,
        )
    }

    suspend fun retryFailed(tracks: Iterable<Track>): Int {
        val failed = taskDao.failedTrackUris().toSet()
        if (failed.isEmpty()) return 0
        return scheduleAutomatic(
            tracks = tracks.filter { it.uri in failed && it.isAvailable },
            force = true,
            maxNew = MAX_ACTIVE_WORK,
            automatic = false,
        )
    }

    /**
     * Adds only the currently available WorkManager slots. The next tracks are
     * scheduled when [analysisTasks] emits a terminal state, so a large library
     * never becomes a durable WorkManager queue.
     */
    suspend fun scheduleAutomatic(
        tracks: Iterable<Track>,
        force: Boolean = false,
        maxNew: Int = MAX_ACTIVE_WORK,
        automatic: Boolean = true,
    ): Int {
        if (automatic && automaticAnalysisPaused()) return 0
        return withContext(Dispatchers.IO) {
            schedulingMutex.withLock {
                recoverStaleTasks()
                var active = activeWorkCount()
                // A Worker writes COMPLETED before WorkManager publishes SUCCEEDED.
                // Give that state transition a short non-blocking window so the
                // Room event that triggered this call can immediately fill the slot.
                repeat(WORK_STATE_SETTLE_RETRIES) {
                    if (active < MAX_ACTIVE_WORK) return@repeat
                    delay(WORK_STATE_SETTLE_DELAY_MS)
                    active = activeWorkCount()
                }
                var slots = (MAX_ACTIVE_WORK - active).coerceAtMost(maxNew.coerceAtLeast(0))
                if (slots == 0) return@withLock 0
                var scheduled = 0
                val candidates = tracks.asSequence()
                    .filter { it.isAvailable }
                    .sortedWith(compareByDescending<Track> { it.playCount }.thenBy { it.lastPlayedAt ?: Long.MAX_VALUE })
                    .toList()
                for ((index, track) in candidates.withIndex()) {
                    if (slots == 0) break
                    if (analyze(track, force, priority = candidates.size - index, automatic = automatic)) {
                        scheduled++
                        slots--
                    }
                }
                scheduled
            }
        }
    }

    suspend fun pauseAutomaticAnalysis() {
        preferences.edit().putBoolean(KEY_AUTOMATIC_PAUSED, true).apply()
        manager.cancelAllWorkByTag(WORK_TAG)
        taskDao.pauseActive(System.currentTimeMillis())
    }

    suspend fun resumeAutomaticAnalysis(tracks: Iterable<Track> = emptyList()) {
        preferences.edit().putBoolean(KEY_AUTOMATIC_PAUSED, false).apply()
        taskDao.resumePaused(System.currentTimeMillis())
        if (tracks.any()) scheduleAutomatic(tracks)
    }

    fun automaticAnalysisPaused(): Boolean = preferences.getBoolean(KEY_AUTOMATIC_PAUSED, false)

    private fun activeWorkCount(): Int = manager.getWorkInfosByTag(WORK_TAG).get().count { it.state.isDnaActive() }

    private fun hasActiveWork(uri: String): Boolean =
        manager.getWorkInfosForUniqueWork(workName(uri)).get().any { it.state.isDnaActive() }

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
        const val DEFAULT_PAGE_SIZE = 8
        const val MAX_ACTIVE_WORK = 4
        const val WORK_STATE_SETTLE_DELAY_MS = 250L
        const val WORK_STATE_SETTLE_RETRIES = 4
        private const val PREFERENCES = "audio-dna-analysis"
        private const val KEY_AUTOMATIC_PAUSED = "automatic-paused"

        fun similar(seed: AudioDnaEntity, tracks: List<Track>, profiles: List<AudioDnaEntity>): List<Track> {
            val byUri = profiles.associateBy { it.trackUri }
            return tracks.asSequence().filter { it.isAvailable && it.uri != seed.trackUri }
                .mapNotNull { track ->
                    val candidate = byUri[track.uri]?.takeIf { it.sourceHash == sourceHash(track) }
                    if (candidate == null) return@mapNotNull null
                    val comparison = compareAudioDna(seed, candidate)
                    if (comparison.coverage < MIN_RECOMMENDATION_COVERAGE) return@mapNotNull null
                    track to comparison.similarity
                }.sortedByDescending { it.second }.take(12).map { it.first }.toList()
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
                    val comparison = compareAudioDna(seed, candidate)
                    if (comparison.coverage < MIN_RECOMMENDATION_COVERAGE || comparison.similarity.isNaN()) return@mapNotNull null
                    track to comparison.similarity
                }
                .sortedByDescending { it.second }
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
                    val harmony = evaluateHarmonicCompatibility(seed.musicalKey, candidate.musicalKey, seed.keyConfidence, candidate.keyConfidence)
                    if (!harmony.known || harmony.score < 0.5f || harmony.confidence < MIN_KEY_CONFIDENCE) return@mapNotNull null
                    val comparison = compareAudioDna(seed, candidate)
                    if (comparison.coverage < MIN_RECOMMENDATION_COVERAGE) return@mapNotNull null
                    val popularity = (track.playCount.toFloat() / maxPlays).coerceIn(0f, 1f)
                    track to (harmony.score * 0.7f + popularity * 0.3f)
                }
                .sortedByDescending { it.second }
                .take(limit.coerceAtLeast(1))
                .map { it.first }
                .toList()
            return listOf(seedTrack) + candidates
        }

        private const val MIN_RECOMMENDATION_COVERAGE = .55f
        private const val MIN_KEY_CONFIDENCE = .20f
    }
}

private fun WorkInfo.State.isDnaActive(): Boolean = this == WorkInfo.State.ENQUEUED ||
    this == WorkInfo.State.RUNNING || this == WorkInfo.State.BLOCKED

class AudioDnaWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val uri = inputData.getString(KEY_URI) ?: return@withContext Result.failure()
        val expectedHash = inputData.getString(KEY_HASH) ?: return@withContext Result.failure()
        val mode = inputData.getString(KEY_MODE) ?: AudioDnaAnalysisTaskEntity.DEFAULT_MODE
        val database = AppDatabase.get(applicationContext)
        val tasks = database.audioDnaAnalysisTaskDao()
        val existingTask = tasks.get(uri, expectedHash, mode)
        if (existingTask?.taskStatus() == AudioDnaTaskStatus.CANCELLED || existingTask?.taskStatus() == AudioDnaTaskStatus.PAUSED) {
            return@withContext Result.failure()
        }
        val now = System.currentTimeMillis()
        if (tasks.claimRunning(uri, expectedHash, mode, 5, runAttemptCount, now) == 0) {
            return@withContext Result.failure()
        }
        val track = database.trackDao().getByUri(uri) ?: run {
            tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), "Track was removed")
            return@withContext Result.failure()
        }
        if (!track.isAvailable || AudioDnaRepository.sourceHash(track.asExternalModel()) != expectedHash) {
            tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), "Audio source changed or is unavailable")
            return@withContext Result.failure()
        }
        val audioUri = audioLocationUri(uri, track.localFilePath)
        var lastProgress = 5
        runCatching {
            AudioDnaAnalyzer(applicationContext).analyze(audioUri, uri, expectedHash) { progress ->
                currentCoroutineContext().ensureActive()
                val value = progress.coerceIn(5, 99)
                if (value > lastProgress) {
                    val updated = tasks.updateProgress(uri, expectedHash, mode, value, System.currentTimeMillis())
                    if (updated == 0) throw CancellationException("Audio DNA task was paused or cancelled")
                    lastProgress = value
                    setProgress(workDataOf(KEY_PROGRESS to value))
                }
            }
        }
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
                        withContext(NonCancellable) {
                            val state = tasks.get(uri, expectedHash, mode)?.taskStatus()
                            if (state != AudioDnaTaskStatus.CANCELLED && state != AudioDnaTaskStatus.PAUSED) {
                                tasks.updateState(uri, expectedHash, mode, AudioDnaTaskStatus.PENDING.name, 0, runAttemptCount, System.currentTimeMillis(), "Interrupted; pending retry")
                            }
                        }
                        throw it
                    }
                    val retryable = it is IOException && runAttemptCount < MAX_RETRIES
                    withContext(NonCancellable) {
                        tasks.updateState(uri, expectedHash, mode, if (retryable) AudioDnaTaskStatus.PENDING.name else AudioDnaTaskStatus.FAILED.name, 0, runAttemptCount, System.currentTimeMillis(), it.message ?: "Audio analysis failed")
                    }
                    if (retryable) Result.retry() else Result.failure(workDataOf(KEY_ERROR to (it.message ?: "Audio analysis failed")))
                },
            )
    }

    companion object {
        const val KEY_URI = "uri"
        const val KEY_HASH = "hash"
        const val KEY_MODE = "mode"
        const val KEY_ERROR = "error"
        const val KEY_PROGRESS = "progress"
        const val MAX_RETRIES = 3
    }
}
