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

    fun enqueue(trackUri: String): UUID {
        val request = OneTimeWorkRequestBuilder<GenerateLyricsWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(GenerateLyricsWorker.KEY_URI to trackUri))
            .addTag(TAG)
            .build()
        workManager.enqueueUniqueWork("generate-lyrics-${trackUri.hashCode()}", ExistingWorkPolicy.REPLACE, request)
        return request.id
    }

    fun observe(id: UUID) = workManager.getWorkInfoByIdFlow(id)

    private companion object { const val TAG = "ai-lyrics" }
}
