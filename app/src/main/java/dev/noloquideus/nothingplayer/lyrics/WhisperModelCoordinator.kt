package dev.noloquideus.nothingplayer.lyrics

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.UUID
import java.util.concurrent.TimeUnit

class WhisperModelCoordinator(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun enqueue(model: WhisperModel): UUID {
        val request = OneTimeWorkRequestBuilder<WhisperModelDownloadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(WhisperModelDownloadWorker.KEY_MODEL to model.name))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork(workName(model), ExistingWorkPolicy.REPLACE, request)
        return request.id
    }

    fun observe(id: UUID) = workManager.getWorkInfoByIdFlow(id)

    fun cancel(model: WhisperModel) = workManager.cancelUniqueWork(workName(model))

    fun workName(model: WhisperModel) = "whisper-model-${model.name}"

    companion object {
        const val TAG = "whisper-model-download"

        fun progress(info: WorkInfo?): WhisperModelDownloadState? {
            val name = info?.progress?.getString(WhisperModelDownloadWorker.KEY_MODEL) ?: return null
            val model = WhisperModel.parse(name)
            val progress = info.progress.getInt(WhisperModelDownloadWorker.KEY_PROGRESS, 0).coerceIn(0, 100)
            val downloaded = info.progress.getLong(WhisperModelDownloadWorker.KEY_DOWNLOADED, 0L)
            val total = info.progress.getLong(WhisperModelDownloadWorker.KEY_TOTAL, 0L)
            val error = info.outputData.getString(WhisperModelDownloadWorker.KEY_ERROR)
            return WhisperModelDownloadState(model, info.state == WorkInfo.State.RUNNING, progress, downloaded, total, error)
        }
    }
}
