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

class DownloadTrackWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    private val repository = TrackRepository(appContext)
    private val extractor = YoutubeExtractor(appContext)
    private val downloader = AudioStreamDownloader()
    private val transcoder = AndroidAudioTranscoder()
    private var lastProgressStage: DownloadStage? = null
    private var lastProgress = -2

    override suspend fun doWork(): Result {
        val rawUrl = inputData.getString(KEY_URL).orEmpty()
        val videoId = YoutubeUrl.parse(rawUrl).getOrElse { return failure(it) }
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

            val audio = extractor.extract(videoId)
            title = audio.title
            val artwork = repository.normalizeArtwork(downloader.downloadArtwork(audio.thumbnailUrl))
            val musicDir = File(applicationContext.filesDir, "music").apply { mkdirs() }
            val finalFile = File(musicDir, "${videoId.value}.mp3")
            if (finalFile.isFile) {
                validateMp3(finalFile)
                publish(DownloadStage.IMPORTING, title = title, normalizedUrl = normalizedUrl)
                importAtomically(finalFile, normalizedUrl, audio, artwork)
                return success(title, normalizedUrl, "Recovered and added to your library")
            }
            publish(DownloadStage.DOWNLOADING, 0, title, normalizedUrl)
            val extension = if (audio.mimeType == "audio/mp4") "m4a" else "webm"
            val source = File(workingDir, "source.$extension")
            downloader.download(audio, source, applicationContext.filesDir.usableSpace) { progress ->
                reportProgress(DownloadStage.DOWNLOADING, progress, title, normalizedUrl)
            }

            publish(DownloadStage.CONVERTING, 0, title, normalizedUrl)
            val encoded = File(workingDir, "encoded.mp3")
            transcoder.transcode(source, encoded) { ratio ->
                val progress = ratio?.times(100)?.toInt()?.coerceIn(0, 100)
                reportProgress(DownloadStage.CONVERTING, progress, title, normalizedUrl)
            }
            validateMp3(encoded)

            publish(DownloadStage.IMPORTING, title = title, normalizedUrl = normalizedUrl)
            moveAtomically(encoded, finalFile)
            importAtomically(finalFile, normalizedUrl, audio, artwork)
            return success(title, normalizedUrl, "Saved to your library")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: DownloadFailure) {
            Log.e(TAG, "Download failed at ${failure::class.java.simpleName}", failure)
            return failure(failure, title, normalizedUrl)
        } catch (error: Exception) {
            return failure(DownloadFailure.Import(), title, normalizedUrl, error.message)
        } finally {
            workingDir.deleteRecursively()
        }
    }

    private suspend fun importAtomically(
        finalFile: File,
        normalizedUrl: String,
        audio: ExtractedAudio,
        artwork: ByteArray?,
    ) = withContext(NonCancellable) {
        try {
            repository.importDownloaded(finalFile, normalizedUrl, audio.title, audio.artist, artwork)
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
            message = failure.message ?: detail ?: "Download failed",
        ),
    )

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
    )

    companion object {
        const val KEY_URL = "url"
        const val KEY_STAGE = "stage"
        const val KEY_PROGRESS = "progress"
        const val KEY_TITLE = "title"
        const val KEY_NORMALIZED_URL = "normalized_url"
        const val KEY_MESSAGE = "message"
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
