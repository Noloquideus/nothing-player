package dev.noloquideus.nothingplayer.lyrics

import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.noloquideus.nothingplayer.data.AppDatabase
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class GenerateLyricsWorker(
    appContext: android.content.Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val uri = inputData.getString(KEY_URI).orEmpty()
        if (uri.isBlank()) return@withContext failure("Track URI is missing")
        val track = AppDatabase.get(applicationContext).trackDao().getByUri(uri)
            ?: return@withContext failure("Track was removed")
        val source = track.localFilePath?.let(::File)?.takeIf(File::isFile) ?: copyToCache(Uri.parse(uri))
        if (source == null) return@withContext failure("Audio file is unavailable")
        try {
            setProgress(workDataOf(KEY_STAGE to "TRANSCRIBING", KEY_URI to uri))
            val result = GroqTranscriptionProvider(ApiKeyStore(applicationContext)).transcribe(source)
            AppDatabase.get(applicationContext).trackDao().updateGeneratedLyrics(uri, result.text, result.toLrc(), "GROQ_WHISPER", System.currentTimeMillis())
            Result.success(workDataOf(KEY_STAGE to "COMPLETE", KEY_URI to uri))
        } catch (error: MissingProviderKeyException) {
            failure(error.message ?: "Add a Groq API key")
        } catch (error: Exception) {
            failure(error.message ?: "Lyrics generation failed")
        } finally {
            if (source.parentFile == applicationContext.cacheDir) source.delete()
        }
    }

    private fun copyToCache(uri: Uri): File? = runCatching {
        // Groq validates the multipart filename extension. Device content URIs do not
        // have a stable filesystem path, so always materialize the local MP3 as .mp3.
        val target = File(applicationContext.cacheDir, "lyrics-${uri.toString().hashCode()}.mp3")
        applicationContext.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use(input::copyTo) }
        target.takeIf(File::isFile)
    }.getOrNull()

    private fun failure(message: String): Result = Result.failure(workDataOf(KEY_ERROR to message, KEY_STAGE to "FAILED"))

    companion object {
        const val KEY_URI = "track_uri"
        const val KEY_STAGE = "stage"
        const val KEY_ERROR = "error"
    }
}
