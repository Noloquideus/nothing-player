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

    fun enqueue(url: String): UUID {
        val normalized = YoutubeUrl.parse(url).map(YoutubeUrl::canonical).getOrElse {
            if (Mp3PartyProvider().supports(url)) url.trim() else throw it
        }
        val request = OneTimeWorkRequestBuilder<DownloadTrackWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(DownloadTrackWorker.KEY_URL to normalized))
            .addTag(TAG_DOWNLOAD)
            .build()
        workManager.enqueueUniqueWork(QUEUE_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        return request.id
    }

    fun cancel(id: UUID) = workManager.cancelWorkById(id)

    fun observe(): Flow<DownloadUiState> = workManager.getWorkInfosForUniqueWorkFlow(QUEUE_NAME)
        .map { work ->
            val selected = work.firstOrNull { !it.state.isFinished } ?: work.lastOrNull()
            selected?.toUiState() ?: DownloadUiState()
        }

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
            message = values.getString(DownloadTrackWorker.KEY_MESSAGE).orEmpty(),
        )
    }

    private companion object {
        const val QUEUE_NAME = "youtube-audio-download-queue"
        const val TAG_DOWNLOAD = "youtube-audio-download"
    }
}
