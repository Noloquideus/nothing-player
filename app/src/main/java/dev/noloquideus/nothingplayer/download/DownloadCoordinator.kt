package dev.noloquideus.nothingplayer.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class DownloadStage {
    IDLE,
    PREPARING,
    DOWNLOADING,
    CONVERTING,
    IMPORTING,
    COMPLETE,
    FAILED,
    CANCELLED,
}

data class DownloadUiState(
    val id: UUID? = null,
    val stage: DownloadStage = DownloadStage.IDLE,
    val progress: Int? = null,
    val title: String = "",
    val normalizedUrl: String = "",
    val replacementTrackUri: String? = null,
    val message: String = "",
) {
    val isActive: Boolean get() = stage in ACTIVE_STAGES

    private companion object {
        val ACTIVE_STAGES = setOf(
            DownloadStage.PREPARING,
            DownloadStage.DOWNLOADING,
            DownloadStage.CONVERTING,
            DownloadStage.IMPORTING,
        )
    }
}

class DownloadCoordinator(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val preferences = context.applicationContext.getSharedPreferences("download_preferences", Context.MODE_PRIVATE)

    fun lyricsDownloadEnabled(): Boolean = preferences.getBoolean(KEY_LYRICS_ENABLED, true)
    fun setLyricsDownloadEnabled(enabled: Boolean) { preferences.edit().putBoolean(KEY_LYRICS_ENABLED, enabled).apply() }

    fun enqueue(url: String, replacementTrackUri: String? = null): UUID {
        if (SoundCloudImportUrl.parse(url) != null) {
            throw DownloadFailure.Unavailable(SoundCloudImportUrl.MANUAL_DOWNLOAD_MESSAGE)
        }
        val normalized = YoutubeUrl.parse(url).map(YoutubeUrl::canonical).getOrElse {
            if (PublicAudioPageProvider.sourceFor(url.trim()) != null) url.trim() else throw it
        }
        return enqueueWork(workDataOf(
            DownloadTrackWorker.KEY_URL to normalized,
            DownloadTrackWorker.KEY_REPLACE_TRACK_URI to replacementTrackUri.orEmpty(),
            DownloadTrackWorker.KEY_DOWNLOAD_LYRICS to lyricsDownloadEnabled(),
        ))
    }

    fun enqueueResult(result: MusicSearchResult, replacementTrackUri: String? = null): UUID {
        require(result.canImport) { "This source only supports browsing" }
        val page = result.pageUrl.toHttpUrlOrNull() ?: throw DownloadFailure.InvalidUrl()
        if (page.scheme != "https" || page.host != result.source.host) throw DownloadFailure.InvalidUrl()
        val direct = result.audioUrl?.takeIf { PublicAudioPageProvider.trustedAudioUrl(result.source, it) }
        if (direct == null && !PublicAudioPageProvider().supports(result.pageUrl)) throw DownloadFailure.InvalidUrl()
        return enqueueWork(workDataOf(
            DownloadTrackWorker.KEY_URL to result.pageUrl,
            DownloadTrackWorker.KEY_SOURCE to result.source.name,
            DownloadTrackWorker.KEY_DIRECT_AUDIO to direct.orEmpty(),
            DownloadTrackWorker.KEY_TITLE_HINT to result.title,
            DownloadTrackWorker.KEY_ARTIST_HINT to result.artist,
            DownloadTrackWorker.KEY_ARTWORK_HINT to result.artworkUrl.orEmpty(),
            DownloadTrackWorker.KEY_REPLACE_TRACK_URI to replacementTrackUri.orEmpty(),
            DownloadTrackWorker.KEY_DOWNLOAD_LYRICS to lyricsDownloadEnabled(),
        ))
    }

    fun enqueueAuthorizedRemote(track: dev.noloquideus.nothingplayer.remote.RemoteTrack): UUID {
        require(track.downloadAllowed) { "No public download permission" }
        return enqueueWork(workDataOf(
            DownloadTrackWorker.KEY_REMOTE_ACCOUNT to track.accountId,
            DownloadTrackWorker.KEY_REMOTE_TRACK to track.id,
            DownloadTrackWorker.KEY_DOWNLOAD_LYRICS to lyricsDownloadEnabled(),
        ))
    }

    private fun enqueueWork(data: androidx.work.Data): UUID {
        val request = OneTimeWorkRequestBuilder<DownloadTrackWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(data)
            .addTag(TAG_DOWNLOAD)
            .build()
        workManager.enqueueUniqueWork(QUEUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        return request.id
    }

    fun cancel(id: UUID) = workManager.cancelWorkById(id)

    fun observe(): Flow<DownloadUiState> = workManager.getWorkInfosForUniqueWorkFlow(QUEUE_NAME)
        .map { work ->
            // APPEND_OR_REPLACE keeps completed work records in the unique chain.
            // Select by the worker's monotonic progress timestamp, otherwise an
            // older failed record can hide a later successful download.
            val selected = work.maxByOrNull { info ->
                val values = if (info.state.isFinished) info.outputData else info.progress
                values.getLong(DownloadTrackWorker.KEY_UPDATED_AT, 0L)
            }
            selected?.toUiState() ?: DownloadUiState()
        }

    /** Follow the explicitly requested work, even before its first progress update. */
    fun observe(id: UUID): Flow<DownloadUiState> = workManager.getWorkInfoByIdFlow(id)
        .map { info -> info?.toUiState() ?: DownloadUiState(id = id, stage = DownloadStage.PREPARING) }

    private fun WorkInfo.toUiState(): DownloadUiState {
        val values = when (state) {
            WorkInfo.State.SUCCEEDED, WorkInfo.State.FAILED -> outputData
            else -> progress
        }
        val reportedStage = values.getString(DownloadTrackWorker.KEY_STAGE)
            ?.let { runCatching { DownloadStage.valueOf(it) }.getOrNull() }
        val stage = when (state) {
            WorkInfo.State.SUCCEEDED -> reportedStage ?: DownloadStage.COMPLETE
            WorkInfo.State.FAILED -> DownloadStage.FAILED
            WorkInfo.State.CANCELLED -> DownloadStage.CANCELLED
            else -> reportedStage ?: DownloadStage.PREPARING
        }
        return DownloadUiState(
            id = id,
            stage = stage,
            progress = values.getInt(DownloadTrackWorker.KEY_PROGRESS, -1).takeIf { it >= 0 },
            title = values.getString(DownloadTrackWorker.KEY_TITLE).orEmpty(),
            normalizedUrl = values.getString(DownloadTrackWorker.KEY_NORMALIZED_URL).orEmpty(),
            replacementTrackUri = values.getString(DownloadTrackWorker.KEY_REPLACE_TRACK_URI)?.takeIf(String::isNotBlank),
            message = values.getString(DownloadTrackWorker.KEY_MESSAGE).orEmpty(),
        )
    }

    private companion object {
        const val QUEUE_NAME = "youtube-audio-download-queue"
        const val TAG_DOWNLOAD = "youtube-audio-download"
        const val KEY_LYRICS_ENABLED = "download_lyrics_enabled"
    }
}
