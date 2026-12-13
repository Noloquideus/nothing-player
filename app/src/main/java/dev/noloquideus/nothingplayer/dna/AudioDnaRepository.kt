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
