package dev.noloquideus.nothingplayer.lyrics

import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.noloquideus.nothingplayer.data.AppDatabase
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.audioLocationUri
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import dev.ffmpegkit.whisper.Whisper
import dev.ffmpegkit.whisper.WhisperConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File

class GenerateLyricsWorker(
    appContext: android.content.Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val uri = inputData.getString(KEY_URI).orEmpty()
        if (uri.isBlank()) return@withContext failure("Track URI is missing")
        val method = inputData.getString(KEY_METHOD)
            ?.let { runCatching { LrcGenerationMethod.valueOf(it) }.getOrNull() }
            ?: LrcGenerationMethod.GROQ
        val model = WhisperModel.parse(inputData.getString(KEY_MODEL))
        val track = AppDatabase.get(applicationContext).trackDao().getByUri(uri)
            ?: return@withContext failure("Track was removed")
        val audio = audioLocationUri(uri, track.localFilePath)
        val source = if (audio.scheme == "file") audio.path?.let(::File)?.takeIf(File::isFile) else copyToCache(audio)
        if (source == null) return@withContext failure("Audio file is unavailable")
        try {
            setProgress(workDataOf(KEY_STAGE to "TRANSCRIBING", KEY_URI to uri))
            val result = when (method) {
                LrcGenerationMethod.GROQ -> GroqTranscriptionProvider(ApiKeyStore(applicationContext)).transcribe(source)
                LrcGenerationMethod.WHISPER_CPP -> transcribeOffline(source, model)
            }
            val sourceName = if (method == LrcGenerationMethod.GROQ) "GROQ_WHISPER" else "WHISPER_CPP_${model.name}"
            TrackRepository(applicationContext).updateGeneratedLyrics(uri, result, sourceName)
            Result.success(workDataOf(KEY_STAGE to "COMPLETE", KEY_URI to uri))
        } catch (error: MissingProviderKeyException) {
            failure(error.message ?: "Add a Groq API key")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure(error.message ?: "Lyrics generation failed")
        } finally {
            if (source.parentFile == applicationContext.cacheDir) source.delete()
        }
    }

    private suspend fun transcribeOffline(source: File, model: WhisperModel): TranscriptionResult {
        val store = WhisperModelStore(applicationContext)
        val modelFile = store.file(model).takeIf { store.isInstalled(model) }
            ?: error("Download the ${model.title} Whisper.cpp model first")
        val wav = File(applicationContext.cacheDir, "whisper-${id}.wav")
        return try {
            WhisperAudioConverter.toWav16kMono(source, wav)
            val nativeModel = Whisper.loadModel(applicationContext, modelFile.absolutePath)
            try {
                val result = Whisper.transcribe(nativeModel, wav.absolutePath, WhisperConfig(language = "auto", threads = 2))
                TranscriptionResult(
                    text = result.text,
                    segments = result.segments.map { TranscriptionSegment(it.startMs, it.endMs, it.text) },
                )
            } finally {
                Whisper.releaseModel(nativeModel)
            }
        } finally {
            wav.delete()
        }
    }

    private fun copyToCache(uri: Uri): File? = runCatching {
        // Groq validates the multipart filename extension. Device content URIs do not
        // have a stable filesystem path, so always materialize the local MP3 as .mp3.
        val target = File(applicationContext.cacheDir, "lyrics-${id}.mp3")
        try {
            requireNotNull(applicationContext.contentResolver.openInputStream(uri)).use { input -> target.outputStream().use(input::copyTo) }
            target
        } catch (error: Exception) { target.delete(); throw error }
    }.getOrNull()

    private fun failure(message: String): Result = Result.failure(workDataOf(KEY_ERROR to message, KEY_STAGE to "FAILED"))

    companion object {
        const val KEY_URI = "track_uri"
        const val KEY_METHOD = "method"
        const val KEY_MODEL = "model"
        const val KEY_STAGE = "stage"
        const val KEY_ERROR = "error"
    }
}
