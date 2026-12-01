package dev.noloquideus.nothingplayer.download

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File

data class EmbeddedTrackMetadata(val title: String, val artist: String, val durationMs: Long, val thumbnailUrl: HttpUrl?)
data class EmbeddedDownloadResult(val title: String, val artist: String, val durationMs: Long, val thumbnailUrl: HttpUrl?, val mp3: File)

/** App-facing adapter around the GPL yt-dlp/FFmpeg Android runtime. */
object EmbeddedYtDlp {
    private val lock = Any()
    private var initialized = false
    private var initializationError: Throwable? = null

    fun initialize(context: Context) {
        synchronized(lock) {
            if (initialized) return
            initializationError = null
            try {
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                initialized = true
            } catch (error: Throwable) { initializationError = error }
        }
    }

    suspend fun metadata(context: Context, url: String): EmbeddedTrackMetadata = withContext(Dispatchers.IO) {
        initialize(context)
        initializationError?.let { throw DownloadFailure.Runtime(it.message ?: "Embedded downloader could not initialize") }
        try {
            val info = YoutubeDL.getInstance().getInfo(url)
            if (isLive(info)) throw DownloadFailure.Live()
            val expected = sequenceOf("getFileSize", "getFileSizeApproximate").mapNotNull { name ->
                info.javaClass.methods.firstOrNull { it.name == name }?.invoke(info) as? Number
            }.firstOrNull()?.toLong()?.takeIf { it > 0 }
            checkCapacity(context, expected)
            EmbeddedTrackMetadata(info.title.orEmpty().ifBlank { "Unknown track" }, info.uploader.orEmpty().ifBlank { "Unknown artist" }, info.duration.toLong().coerceAtLeast(0) * 1000, info.thumbnail.orEmpty().toHttpUrlOrNull())
        } catch (error: DownloadFailure) { throw error
        } catch (error: YoutubeDLException) { throw classify(error.message.orEmpty(), error)
        } catch (error: InterruptedException) { throw DownloadFailure.Cancelled() }
    }

    suspend fun download(context: Context, url: String, outputDir: File, processId: String, metadata: EmbeddedTrackMetadata, onProgress: (Int?) -> Unit): EmbeddedDownloadResult = withContext(Dispatchers.IO) {
        initialize(context)
        initializationError?.let { throw DownloadFailure.Runtime(it.message ?: "Embedded downloader could not initialize") }
        val activeContext = currentCoroutineContext()
        activeContext.ensureActive()
        checkCapacity(context, null)
        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist"); addOption("--no-mtime"); addOption("--newline")
            addOption("--extract-audio"); addOption("--audio-format", "mp3"); addOption("--audio-quality", "0")
            addOption("--output", File(outputDir, "%(id)s.%(ext)s").absolutePath)
        }
        outputDir.mkdirs()
        val response = try {
            val cancellation = activeContext.job.invokeOnCompletion { cancel(processId) }
            try { YoutubeDL.getInstance().execute(request, processId) { progress, _, _ -> if (!activeContext.isActive) cancel(processId) else onProgress(progress.toInt().coerceIn(0, 100)); kotlin.Unit } }
            finally { cancellation.dispose() }
        } catch (error: YoutubeDL.CanceledException) { throw DownloadFailure.Cancelled()
        } catch (error: InterruptedException) { throw DownloadFailure.Cancelled()
        } catch (error: YoutubeDLException) { throw classify(error.message.orEmpty(), error)
        } finally { if (!activeContext.isActive) cancel(processId) }
        if (response.exitCode != 0) throw classify(response.err, null)
        val mp3 = outputDir.listFiles { file -> file.isFile && file.extension.equals("mp3", true) }?.maxByOrNull(File::lastModified) ?: throw DownloadFailure.Conversion()
        if (mp3.length() < 1024) throw DownloadFailure.Conversion()
        EmbeddedDownloadResult(metadata.title, metadata.artist, metadata.durationMs, metadata.thumbnailUrl, mp3)
    }

    fun cancel(processId: String) = YoutubeDL.getInstance().destroyProcessById(processId)
    private fun isLive(info: Any): Boolean = info.javaClass.methods.any { (it.name == "isLive" || it.name == "isLiveContent") && it.invoke(info) == true } ||
        (info.javaClass.methods.firstOrNull { it.name == "getDuration" }?.invoke(info) as? Number)?.toLong() == 0L
    private fun checkCapacity(context: Context, expectedBytes: Long?) {
        if (expectedBytes != null && expectedBytes > MAX_INPUT_BYTES) throw DownloadFailure.Storage()
        val available = android.os.StatFs(context.filesDir.absolutePath).availableBytes
        if (available < (expectedBytes ?: MAX_INPUT_BYTES) + STORAGE_RESERVE_BYTES) throw DownloadFailure.Storage()
    }
    private fun classify(message: String, cause: Throwable?): DownloadFailure {
        val fullDetail = message.trim(); val detail = fullDetail.take(240); val normalized = fullDetail.lowercase()
        return when {
            normalized.contains("login required") || normalized.contains("private video") || normalized.contains("members-only") || normalized.contains("age-restricted") -> DownloadFailure.Restricted()
            normalized.contains("live stream") || normalized.contains("is live") -> DownloadFailure.Live()
            normalized.contains("unavailable") || normalized.contains("not found") -> DownloadFailure.Unavailable(detail.ifBlank { "Video is unavailable" })
            normalized.contains("ffmpeg") || normalized.contains("postprocess") -> DownloadFailure.Conversion(cause)
            else -> DownloadFailure.Network(cause ?: IllegalStateException(detail.ifBlank { "yt-dlp failed" }))
        }
    }
    private const val MAX_INPUT_BYTES = 1_024L * 1_024L * 1_024L
    private const val STORAGE_RESERVE_BYTES = 256L * 1_024L * 1_024L
}
