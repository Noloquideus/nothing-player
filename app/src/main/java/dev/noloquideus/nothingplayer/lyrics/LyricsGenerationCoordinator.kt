package dev.noloquideus.nothingplayer.lyrics

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.UUID

class LyricsGenerationCoordinator(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun enqueue(trackUri: String, method: LrcGenerationMethod, model: WhisperModel): UUID {
        val request = OneTimeWorkRequestBuilder<GenerateLyricsWorker>()
            .setConstraints(
                Constraints.Builder()
                    .apply { if (method == LrcGenerationMethod.GROQ) setRequiredNetworkType(NetworkType.CONNECTED) }
                    .build(),
            )
            .setInputData(
                workDataOf(
                    GenerateLyricsWorker.KEY_URI to trackUri,
                    GenerateLyricsWorker.KEY_METHOD to method.name,
                    GenerateLyricsWorker.KEY_MODEL to model.name,
                ),
            )
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork("generate-lyrics-${trackUri.hashCode()}-${method.name}", ExistingWorkPolicy.REPLACE, request)
        return request.id
    }

    fun observe(id: UUID) = workManager.getWorkInfoByIdFlow(id)

    private companion object { const val TAG = "ai-lyrics" }
}
