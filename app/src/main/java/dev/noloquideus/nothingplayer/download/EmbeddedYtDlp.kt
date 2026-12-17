package dev.noloquideus.nothingplayer.download

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONObject

data class EmbeddedTrackMetadata(val title: String, val artist: String, val durationMs: Long, val thumbnailUrl: HttpUrl?)
data class EmbeddedDownloadResult(val title: String, val artist: String, val durationMs: Long, val thumbnailUrl: HttpUrl?, val audio: File)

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
                // The wrapper ships a pinned yt-dlp snapshot. YouTube rejects
                // stale snapshots after 90 days, so refresh it once per app
                // process before the first metadata/download request.
                YoutubeDL.getInstance().updateYoutubeDL(
                    context.applicationContext,
                    YoutubeDL.UpdateChannel.STABLE,
                )
                initialized = true
            } catch (error: Throwable) { initializationError = error }
        }
    }

    suspend fun metadata(context: Context, url: String): EmbeddedTrackMetadata = withContext(Dispatchers.IO) {
        initialize(context)
        initializationError?.let { throw DownloadFailure.Runtime(it.message ?: "Embedded downloader could not initialize") }
        try {
            val request = YoutubeDLRequest(url).apply {
                addOption("--dump-single-json"); addOption("--skip-download"); addOption("--no-playlist"); addOption("--no-warnings")
                addOption("--format", "bestaudio/best")
                addOption("--retries", "3"); addOption("--fragment-retries", "3")
                addYouTubeReliabilityOptions()
            }
            val response = cancellableExecute(request, "metadata-${url.hashCode()}")
            if (response.exitCode != 0) throw classify(response.err, null)
            val raw = response.out.trim()
            val json = runCatching { JSONObject(raw) }.getOrElse {
                val start = raw.indexOf('{')
                val end = raw.lastIndexOf('}')
                if (start < 0 || end <= start) throw DownloadFailure.ChangedResponse()
                JSONObject(raw.substring(start, end + 1))
            }
            val liveStatus = json.optString("live_status").lowercase()
            if (json.optBoolean("is_live") || liveStatus == "is_live" || liveStatus == "is_upcoming") throw DownloadFailure.Live()
            val expected = sequenceOf("filesize", "filesize_approx").map { json.optLong(it, 0L) }.firstOrNull { it > 0 }
            checkCapacity(context, expected)
            EmbeddedTrackMetadata(json.optString("title").ifBlank { "Unknown track" }, json.optString("uploader").ifBlank { "Unknown artist" }, (json.optDouble("duration", 0.0) * 1000).toLong().coerceAtLeast(0), json.optString("thumbnail").toHttpUrlOrNull())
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
            // Keep the best source stream in its native container/codec.
            // Converting Opus/AAC to MP3 here would permanently lose quality.
            addOption("--format", "bestaudio[acodec!=none]/best")
            addOption("--compat-options", "no-youtube-unavailable-videos")
            addOption("--retries", "3"); addOption("--fragment-retries", "3"); addOption("--file-access-retries", "3")
            addYouTubeReliabilityOptions()
            addOption("--output", File(outputDir, "%(id)s.%(ext)s").absolutePath)
        }
        outputDir.mkdirs()
        val tooLarge = AtomicBoolean(false)
        val response = try {
            coroutineScope {
                val watchdog = launch {
                    while (isActive) {
                        delay(1_000)
                        val bytes = outputDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                        val available = android.os.StatFs(context.filesDir.absolutePath).availableBytes
                        if (bytes > MAX_INPUT_BYTES || available < STORAGE_RESERVE_BYTES) {
                            tooLarge.set(true); cancel(processId); break
                        }
                    }
                }
            val cancellation = activeContext.job.invokeOnCompletion { cancel(processId) }
                try { YoutubeDL.getInstance().execute(request, processId) { progress, _, _ -> if (!activeContext.isActive) cancel(processId) else onProgress(progress.toInt().coerceIn(0, 100)); kotlin.Unit } }
                finally { cancellation.dispose(); watchdog.cancel() }
            }
        } catch (error: YoutubeDL.CanceledException) { throw DownloadFailure.Cancelled()
        } catch (error: InterruptedException) { throw DownloadFailure.Cancelled()
        } catch (error: YoutubeDLException) { throw classify(error.message.orEmpty(), error)
        } finally { if (!activeContext.isActive) cancel(processId) }
        if (tooLarge.get()) throw DownloadFailure.Storage()
        if (response.exitCode != 0) throw classify(response.err, null)
        val audio = outputDir.listFiles { file ->
            file.isFile && file.length() >= 1024 && file.extension.lowercase() in SUPPORTED_AUDIO_EXTENSIONS
        }?.maxByOrNull(File::lastModified) ?: throw DownloadFailure.Conversion()
        EmbeddedDownloadResult(metadata.title, metadata.artist, metadata.durationMs, metadata.thumbnailUrl, audio)
    }

    fun cancel(processId: String) = YoutubeDL.getInstance().destroyProcessById(processId)

    private suspend fun cancellableExecute(request: YoutubeDLRequest, processId: String): com.yausername.youtubedl_android.YoutubeDLResponse = coroutineScope {
        val context = currentCoroutineContext()
        val cancellation = context.job.invokeOnCompletion { cancel(processId) }
        try { YoutubeDL.getInstance().execute(request, processId) } finally { cancellation.dispose() }
    }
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

    /**
     * YouTube now serves most formats through clients that require a JS challenge
     * runtime.  The 0.18.x Android bundle contains QuickJS, but yt-dlp only uses
     * it when it is selected explicitly.  Keep the client list conservative so a
     * normal public video still works on devices without cookies or a login.
     */
    private fun YoutubeDLRequest.addYouTubeReliabilityOptions() {
        addOption("--js-runtimes", "quickjs")
        addOption("--force-ipv4")
    }
    private const val MAX_INPUT_BYTES = 1_024L * 1_024L * 1_024L
    private const val STORAGE_RESERVE_BYTES = 256L * 1_024L * 1_024L
    private val SUPPORTED_AUDIO_EXTENSIONS = setOf("aac", "flac", "m4a", "mp3", "mp4", "oga", "ogg", "opus", "wav", "webm")
}
