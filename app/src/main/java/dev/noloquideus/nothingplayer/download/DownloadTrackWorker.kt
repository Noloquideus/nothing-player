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
import dev.noloquideus.nothingplayer.model.TrackSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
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
        val remote = inputData.getString(KEY_REMOTE_ACCOUNT)
        if (!remote.isNullOrBlank()) return authorizedRemoteWork(remote, inputData.getString(KEY_REMOTE_TRACK).orEmpty())
        val rawUrl = inputData.getString(KEY_URL).orEmpty()
        if (SoundCloudImportUrl.parse(rawUrl) != null) {
            return failure(DownloadFailure.Unavailable(SoundCloudImportUrl.MANUAL_DOWNLOAD_MESSAGE))
        }
        val replacementUri = inputData.getString(KEY_REPLACE_TRACK_URI)?.takeIf(String::isNotBlank)
        val parsedVideoId = YoutubeUrl.parse(rawUrl).getOrNull()
        if (parsedVideoId == null) {
            return if (PublicAudioPageProvider().supports(rawUrl) || inputData.getString(KEY_DIRECT_AUDIO)?.isNotBlank() == true) {
                externalProviderWork(rawUrl)
            } else failure(DownloadFailure.InvalidUrl())
        }
        val videoId = parsedVideoId
        val normalizedUrl = YoutubeUrl.canonical(videoId)
        val workingDir = File(applicationContext.cacheDir, "download-staging/$id")
        var title = ""
        try {
            publish(DownloadStage.PREPARING, normalizedUrl = normalizedUrl)
            if (replacementUri != null) {
                if (repository.activateDownloadedSource(replacementUri, normalizedUrl)) {
                    return success("Audio source selected", normalizedUrl, "Using the saved audio file")
                }
            } else {
                repository.findBySourceUrl(normalizedUrl)?.let {
                    if (repository.isTrackAudioAvailable(it)) return success(it.title, normalizedUrl, "Already in your library")
                }
            }
            workingDir.deleteRecursively()
            check(workingDir.mkdirs()) { "Could not create download directory" }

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
            validateAudio(embedded.audio)
            publish(DownloadStage.IMPORTING, title = title, normalizedUrl = normalizedUrl)
            if (replacementUri != null) {
                withContext(NonCancellable) {
                    repository.addDownloadedAudioVariant(
                        replacementUri,
                        normalizedUrl,
                        embedded.title.ifBlank { "Online audio" } + " · YouTube",
                        embedded.audio,
                        TrackSource.YOUTUBE,
                    )
                }
                return success(title, normalizedUrl, "Audio version saved; older files remain available")
            }
            val artwork = repository.normalizeArtwork(downloader.downloadArtwork(embedded.thumbnailUrl))
            importAtomically(embedded.audio, normalizedUrl, embedded.title, embedded.artist, artwork, shouldDownloadLyrics())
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

    private suspend fun authorizedRemoteWork(account: String, trackId: String): Result {
        val workingDir = File(applicationContext.cacheDir, "download-staging/$id")
        var title = ""
        var source = ""
        try {
            publish(DownloadStage.PREPARING)
            val allowed = dev.noloquideus.nothingplayer.remote.RemoteMusicRepository(applicationContext).authorizedDownload(account, trackId)
            title = allowed.title
            source = allowed.sourceUrl
            repository.findBySourceUrl(source)?.let {
                if (repository.isTrackAudioAvailable(it)) return success(it.title, source, "Already in your library")
            }
            workingDir.deleteRecursively()
            check(workingDir.mkdirs())
            publish(DownloadStage.DOWNLOADING, 0, title, source)
            val staged = AuthorizedAudioDownloader().download(allowed.downloadUrl, workingDir) {
                reportProgress(DownloadStage.DOWNLOADING, it, title, source)
            }
            validateAudio(staged)
            publish(DownloadStage.IMPORTING, title = title, normalizedUrl = source)
            val artwork = repository.normalizeArtwork(AuthorizedAudioDownloader().artwork(allowed.artworkUrl))
            importAtomically(staged, source, title, allowed.artist, artwork, shouldDownloadLyrics())
            return success(title, source, "Saved to your library")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A signed content-node URL or API key must never be shown in diagnostics.
            return failure(DownloadFailure.Runtime("Authorized download unavailable or invalid audio"), title, source)
        } finally {
            workingDir.deleteRecursively()
        }
    }

    private suspend fun externalProviderWork(sourceUrl: String): Result {
        val workingDir = File(applicationContext.cacheDir, "download-staging/$id")
        val replacementUri = inputData.getString(KEY_REPLACE_TRACK_URI)?.takeIf(String::isNotBlank)
        var title = ""
        try {
            publish(DownloadStage.PREPARING, normalizedUrl = sourceUrl)
            if (replacementUri != null) {
                if (repository.activateDownloadedSource(replacementUri, sourceUrl)) {
                    return success("Audio source selected", sourceUrl, "Using the saved audio file")
                }
            } else {
                repository.findBySourceUrl(sourceUrl)?.let {
                    if (repository.isTrackAudioAvailable(it)) return success(it.title, sourceUrl, "Already in your library")
                }
            }
            val source = inputData.getString(KEY_SOURCE)?.let { runCatching { MusicSource.valueOf(it) }.getOrNull() }
            val directAudio = inputData.getString(KEY_DIRECT_AUDIO)?.takeIf(String::isNotBlank)
            val providerTrack = if (source != null && directAudio != null && PublicAudioPageProvider.trustedAudioUrl(source, directAudio)) {
                ExternalAudioTrack(sourceUrl, directAudio, inputData.getString(KEY_TITLE_HINT).orEmpty(),
                    inputData.getString(KEY_ARTIST_HINT).orEmpty(), inputData.getString(KEY_ARTWORK_HINT))
            } else PublicAudioPageProvider().resolve(sourceUrl)
            title = providerTrack.title
            workingDir.deleteRecursively()
            check(workingDir.mkdirs()) { "Could not create download directory" }
            val extension = providerTrack.audioUrl.substringBefore('?').substringAfterLast('.', "mp3")
                .lowercase().takeIf { it.matches(Regex("[a-z0-9]{2,5}")) } ?: "mp3"
            val staged = File(workingDir, "source.$extension")
            publish(DownloadStage.DOWNLOADING, 0, title, sourceUrl)
            downloader.downloadDirect(providerTrack.audioUrl, staged) { progress -> reportProgress(DownloadStage.DOWNLOADING, progress, title, sourceUrl) }
            validateAudio(staged)
            val artwork = if (replacementUri == null) repository.normalizeArtwork(downloader.downloadArtwork(providerTrack.thumbnailUrl?.toHttpUrlOrNull())) else null
            publish(DownloadStage.IMPORTING, title = title, normalizedUrl = sourceUrl)
            if (replacementUri == null) {
                importAtomically(staged, sourceUrl, providerTrack.title, providerTrack.artist, artwork, shouldDownloadLyrics())
                return success(title, sourceUrl, "Saved to your library")
            }
            repository.addDownloadedAudioVariant(replacementUri, sourceUrl, providerTrack.title.ifBlank { "Online audio" } + " · " + (source?.label ?: "Online"), staged)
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
            // Published audio stays in shared storage if indexing fails.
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

    private fun validateAudio(file: File) {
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
        const val KEY_REMOTE_ACCOUNT = "remote_account"
        const val KEY_REMOTE_TRACK = "remote_track"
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
        DownloadStage.CONVERTING -> "Processing audio"
        DownloadStage.IMPORTING -> "Adding to library"
        DownloadStage.COMPLETE -> "Download complete"
        DownloadStage.FAILED -> "Download failed"
        DownloadStage.CANCELLED -> "Download cancelled"
    }
