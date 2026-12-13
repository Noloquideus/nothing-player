package dev.noloquideus.nothingplayer.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.data.TrackRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

class DownloadTrackWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    private val repository = TrackRepository(appContext)
    private val downloader = AudioStreamDownloader()
    private var lastProgressStage: DownloadStage? = null
    private var lastProgress = -2

    override suspend fun doWork(): Result {
        val rawUrl = inputData.getString(KEY_URL).orEmpty()
        val parsedVideoId = YoutubeUrl.parse(rawUrl).getOrNull()
        if (parsedVideoId == null) {
            return if (PublicAudioPageProvider().supports(rawUrl) || inputData.getString(KEY_DIRECT_AUDIO)?.isNotBlank() == true) {
                externalProviderWork(rawUrl)
            } else failure(DownloadFailure.InvalidUrl())
        }
        val videoId = parsedVideoId
        val normalizedUrl = YoutubeUrl.canonical(videoId)
        val workingDir = File(applicationContext.filesDir, "download-staging/$id")
        var title = ""
        try {
            publish(DownloadStage.PREPARING, normalizedUrl = normalizedUrl)
            repository.findBySourceUrl(normalizedUrl)?.takeIf { it.localFilePath?.let(::File)?.isFile == true }?.let {
                repository.importDownloaded(File(it.localFilePath!!), normalizedUrl, it.title, it.artist, it.artwork)
                return success(it.title, normalizedUrl, "Already in your library")
            }
            workingDir.deleteRecursively()
            check(workingDir.mkdirs()) { "Could not create download directory" }

            val musicDir = File(applicationContext.filesDir, "music").apply { mkdirs() }
            val finalFile = File(musicDir, "${videoId.value}.mp3")
            if (finalFile.isFile) {
                validateMp3(finalFile)
                publish(DownloadStage.IMPORTING, title = videoId.value, normalizedUrl = normalizedUrl)
                importAtomically(finalFile, normalizedUrl, videoId.value, "Unknown artist", null, shouldDownloadLyrics())
                return success(videoId.value, normalizedUrl, "Recovered and added to your library")
            }
            val metadata = EmbeddedYtDlp.metadata(applicationContext, normalizedUrl)
            title = metadata.title

            publish(DownloadStage.DOWNLOADING, 0, title, normalizedUrl)
            val embedded = EmbeddedYtDlp.download(
                context = applicationContext,
                url = normalizedUrl,
                outputDir = workingDir,
                processId = id.toString(),
                metadata = metadata,
            ) { progress ->
                reportProgress(DownloadStage.DOWNLOADING, progress, title, normalizedUrl)
            }
            title = embedded.title
            val artwork = repository.normalizeArtwork(downloader.downloadArtwork(embedded.thumbnailUrl))
            validateMp3(embedded.mp3)
            publish(DownloadStage.CONVERTING, 100, title, normalizedUrl)
            publish(DownloadStage.IMPORTING, title = title, normalizedUrl = normalizedUrl)
            moveAtomically(embedded.mp3, finalFile)
            importAtomically(finalFile, normalizedUrl, embedded.title, embedded.artist, artwork, shouldDownloadLyrics())
            return success(title, normalizedUrl, "Saved to your library")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: DownloadFailure) {
            Log.e(TAG, "Download failed at ${failure::class.java.simpleName}", failure)
            return failure(failure, title, normalizedUrl)
        } catch (error: Exception) {
            Log.e(TAG, "Download failed with unexpected error", error)
            return failure(DownloadFailure.Runtime(error.message ?: "Unexpected downloader error"), title, normalizedUrl)
        } finally {
            EmbeddedYtDlp.cancel(id.toString())
            workingDir.deleteRecursively()
        }
    }

    private suspend fun externalProviderWork(sourceUrl: String): Result {
        val workingDir = File(applicationContext.filesDir, "download-staging/$id")
        val replacementUri = inputData.getString(KEY_REPLACE_TRACK_URI)?.takeIf(String::isNotBlank)
        var title = ""
        try {
            publish(DownloadStage.PREPARING, normalizedUrl = sourceUrl)
            if (replacementUri != null) {
                if (repository.activateDownloadedSource(replacementUri, sourceUrl)) {
                    return success("Audio source selected", sourceUrl, "Using the saved audio file")
                }
            } else {
                repository.findBySourceUrl(sourceUrl)?.takeIf { it.localFilePath?.let(::File)?.isFile == true }?.let {
                    return success(it.title, sourceUrl, "Already in your library")
                }
            }
            val source = inputData.getString(KEY_SOURCE)?.let { runCatching { MusicSource.valueOf(it) }.getOrNull() }
            val directAudio = inputData.getString(KEY_DIRECT_AUDIO)?.takeIf(String::isNotBlank)
            val providerTrack = if (source != null && directAudio != null && PublicAudioPageProvider.trustedAudioUrl(source, directAudio)) {
                ExternalAudioTrack(sourceUrl, directAudio, inputData.getString(KEY_TITLE_HINT).orEmpty(),
                    inputData.getString(KEY_ARTIST_HINT).orEmpty(), inputData.getString(KEY_ARTWORK_HINT))
            } else PublicAudioPageProvider().resolve(sourceUrl)
            title = providerTrack.title
            check(workingDir.mkdirs()) { "Could not create download directory" }
            val staged = File(workingDir, "source.mp3")
            publish(DownloadStage.DOWNLOADING, 0, title, sourceUrl)
            downloader.downloadDirect(providerTrack.audioUrl, staged) { progress -> reportProgress(DownloadStage.DOWNLOADING, progress, title, sourceUrl) }
            validateMp3(staged)
            val artwork = if (replacementUri == null) repository.normalizeArtwork(downloader.downloadArtwork(providerTrack.thumbnailUrl?.toHttpUrlOrNull())) else null
            val target = File(applicationContext.filesDir, "music/${hashSource(if (replacementUri == null) sourceUrl else "$replacementUri:$id")}.mp3").apply { parentFile?.mkdirs() }
            publish(DownloadStage.IMPORTING, title = title, normalizedUrl = sourceUrl)
            moveAtomically(staged, target)
            if (replacementUri == null) {
                importAtomically(target, sourceUrl, providerTrack.title, providerTrack.artist, artwork, shouldDownloadLyrics())
                return success(title, sourceUrl, "Saved to your library")
            }
            try {
                val added = repository.addDownloadedAudioVariant(replacementUri, sourceUrl, providerTrack.title.ifBlank { "Online audio" } + " · " + (source?.label ?: "Online"), target)
                if (!added) target.delete()
            } catch (error: Exception) {
                target.delete()
                throw error
            }
            return success(title, sourceUrl, "Audio version saved; older files remain available")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: DownloadFailure) {
            return failure(failure, title, sourceUrl)
        } catch (error: Exception) {
            Log.e(TAG, "External download failed with unexpected error", error)
            return failure(DownloadFailure.Runtime(error.message ?: "Unexpected downloader error"), title, sourceUrl)
        } finally {
            workingDir.deleteRecursively()
        }
    }

    private fun hashSource(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }.take(24)

    private fun shouldDownloadLyrics(): Boolean = inputData.getBoolean(KEY_DOWNLOAD_LYRICS, true)

    private suspend fun importAtomically(
        finalFile: File,
        normalizedUrl: String,
        title: String,
        artist: String,
        artwork: ByteArray?,
        downloadLyrics: Boolean,
    ) = withContext(NonCancellable) {
        try {
                repository.importDownloaded(finalFile, normalizedUrl, title, artist, artwork, downloadLyrics)
        } catch (error: Exception) {
            val owner = repository.findBySourceUrl(normalizedUrl)
            if (owner?.localFilePath != finalFile.absolutePath) finalFile.delete()
            throw DownloadFailure.Import()
        }
    }

    private suspend fun publish(
        stage: DownloadStage,
        progress: Int? = null,
        title: String = "",
        normalizedUrl: String = "",
    ) {
        val data = progressData(stage, progress, title, normalizedUrl)
        setProgress(data)
        setForeground(foregroundInfo(stage, progress, title))
    }

    private fun reportProgress(stage: DownloadStage, progress: Int?, title: String, normalizedUrl: String) {
        val value = progress ?: return
        if (stage == lastProgressStage && value < 100 && value < lastProgress + 2) return
        lastProgressStage = stage
        lastProgress = value
        val data = progressData(stage, value, title, normalizedUrl)
        setProgressAsync(data)
        setForegroundAsync(foregroundInfo(stage, value, title))
    }


    private fun foregroundInfo(stage: DownloadStage, progress: Int?, title: String): ForegroundInfo {
        ensureNotificationChannel()
        val openIntent = PendingIntent.getActivity(
            applicationContext,
            id.hashCode(),
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title.ifBlank { "Nothing Player" })
            .setContentText(stage.label)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress ?: 0, progress == null)
            .addAction(0, "Cancel", cancelIntent)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id.hashCode(), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id.hashCode(), notification)
        }
    }

    private fun ensureNotificationChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Music downloads", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun validateMp3(file: File) {
        if (!file.isFile || file.length() < 1024) throw DownloadFailure.Conversion()
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            if (duration <= 0) throw DownloadFailure.Conversion()
        } catch (failure: DownloadFailure) {
            throw failure
        } catch (error: Exception) {
            throw DownloadFailure.Conversion(error)
        } finally {
            retriever.release()
        }
    }

    private fun moveAtomically(source: File, destination: File) {
        try {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun success(title: String, url: String, message: String) = Result.success(
        progressData(DownloadStage.COMPLETE, 100, title, url, message),
    )

    private fun failure(
        failure: Throwable,
        title: String = "",
        url: String = inputData.getString(KEY_URL).orEmpty(),
        detail: String? = null,
    ) = Result.success(
        progressData(
            DownloadStage.FAILED,
            title = title,
            normalizedUrl = url,
            message = buildFailureMessage(failure, detail),
        ),
    )

    private fun buildFailureMessage(failure: Throwable, detail: String?): String {
        val base = failure.message.orEmpty().ifBlank { "Download failed" }
        val extra = (detail ?: failure.cause?.message).orEmpty().trim()
        if (extra.isBlank() || extra.equals(base, ignoreCase = true)) return base
        return "$base: ${extra.take(240)}"
    }

    private fun progressData(
        stage: DownloadStage,
        progress: Int? = null,
        title: String = "",
        normalizedUrl: String = "",
        message: String = "",
    ) = workDataOf(
        KEY_STAGE to stage.name,
        KEY_PROGRESS to (progress ?: -1),
        KEY_TITLE to title,
        KEY_NORMALIZED_URL to normalizedUrl,
        KEY_MESSAGE to message,
        KEY_UPDATED_AT to System.currentTimeMillis(),
        KEY_REPLACE_TRACK_URI to inputData.getString(KEY_REPLACE_TRACK_URI).orEmpty(),
    )

    companion object {
        const val KEY_URL = "url"
        const val KEY_SOURCE = "source"
        const val KEY_DIRECT_AUDIO = "direct_audio"
        const val KEY_TITLE_HINT = "title_hint"
        const val KEY_ARTIST_HINT = "artist_hint"
        const val KEY_ARTWORK_HINT = "artwork_hint"
        const val KEY_REPLACE_TRACK_URI = "replace_track_uri"
        const val KEY_DOWNLOAD_LYRICS = "download_lyrics"
        const val KEY_STAGE = "stage"
        const val KEY_PROGRESS = "progress"
        const val KEY_TITLE = "title"
        const val KEY_NORMALIZED_URL = "normalized_url"
        const val KEY_MESSAGE = "message"
        const val KEY_UPDATED_AT = "updated_at"
        private const val CHANNEL_ID = "music_downloads"
        private const val TAG = "NothingDownload"
    }
}

private val DownloadStage.label: String
    get() = when (this) {
        DownloadStage.IDLE -> "Waiting"
        DownloadStage.PREPARING -> "Preparing download"
        DownloadStage.DOWNLOADING -> "Downloading audio"
        DownloadStage.CONVERTING -> "Converting to MP3"
        DownloadStage.IMPORTING -> "Adding to library"
        DownloadStage.COMPLETE -> "Download complete"
        DownloadStage.FAILED -> "Download failed"
        DownloadStage.CANCELLED -> "Download cancelled"
    }
