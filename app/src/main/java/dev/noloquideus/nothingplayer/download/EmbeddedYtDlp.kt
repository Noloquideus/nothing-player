package dev.noloquideus.nothingplayer.download

import android.content.Context
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File

data class EmbeddedDownloadResult(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val thumbnailUrl: HttpUrl?,
    val mp3: File,
)

/** Small app-facing adapter around the GPL yt-dlp/FFmpeg Android runtime. */
object EmbeddedYtDlp {
    private val lock = Any()
    private var initialized = false
    private var initializationError: Throwable? = null

    fun initialize(context: Context) {
        synchronized(lock) {
            if (initialized || initializationError != null) return
            try {
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                val prefs = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                val lastUpdate = prefs.getLong(KEY_LAST_UPDATE, 0L)
                if (System.currentTimeMillis() - lastUpdate >= UPDATE_INTERVAL_MS) {
                    runCatching {
                        YoutubeDL.getInstance().updateYoutubeDL(
                            context.applicationContext,
                            YoutubeDL.UpdateChannel.STABLE,
                        )
                        prefs.edit().putLong(KEY_LAST_UPDATE, System.currentTimeMillis()).apply()
                    }.onFailure { Log.w(TAG, "Could not update bundled yt-dlp; using embedded version", it) }
                }
                initialized = true
            } catch (error: Throwable) {
                initializationError = error
            }
        }
    }

    suspend fun download(
        context: Context,
        url: String,
        outputDir: File,
        processId: String,
        onProgress: (Int?) -> Unit,
    ): EmbeddedDownloadResult = withContext(Dispatchers.IO) {
        initialize(context)
        initializationError?.let { throw DownloadFailure.Runtime(it.message ?: "Embedded downloader could not initialize") }
        val activeContext = currentCoroutineContext()
        val info = try {
            YoutubeDL.getInstance().getInfo(url)
        } catch (error: YoutubeDLException) {
            throw classify(error.message.orEmpty(), error)
        } catch (error: InterruptedException) {
            throw DownloadFailure.Cancelled()
        }
        val title = info.title.orEmpty().ifBlank { "Unknown track" }
        val artist = info.uploader.orEmpty().ifBlank { "Unknown artist" }
        val request = YoutubeDLRequest(url).apply {
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--newline")
            addOption("--extract-audio")
            addOption("--audio-format", "mp3")
            addOption("--audio-quality", "0")
            addOption("--output", File(outputDir, "%(id)s.%(ext)s").absolutePath)
        }
        outputDir.mkdirs()
        val response = try {
            YoutubeDL.getInstance().execute(request, processId) { progress, _, _ ->
                if (!activeContext.isActive) {
                    YoutubeDL.getInstance().destroyProcessById(processId)
                } else {
                    onProgress(progress.toInt().coerceIn(0, 100))
                }
                kotlin.Unit
            }
        } catch (error: YoutubeDL.CanceledException) {
            throw DownloadFailure.Cancelled()
        } catch (error: InterruptedException) {
            throw DownloadFailure.Cancelled()
        } catch (error: YoutubeDLException) {
            throw classify(error.message.orEmpty(), error)
        } finally {
            if (!activeContext.isActive) YoutubeDL.getInstance().destroyProcessById(processId)
        }
        if (response.exitCode != 0) throw classify(response.err, null)
        val mp3 = outputDir.listFiles { file -> file.isFile && file.extension.equals("mp3", true) }
            ?.maxByOrNull(File::lastModified)
            ?: throw DownloadFailure.Conversion()
        if (mp3.length() < 1024) throw DownloadFailure.Conversion()
        EmbeddedDownloadResult(
            title = title,
            artist = artist,
            durationMs = info.duration.toLong().coerceAtLeast(0) * 1000,
            thumbnailUrl = info.thumbnail.orEmpty().toHttpUrlOrNull(),
            mp3 = mp3,
        )
    }

    fun cancel(processId: String) {
        YoutubeDL.getInstance().destroyProcessById(processId)
    }

    private fun classify(message: String, cause: Throwable?): DownloadFailure {
        val detail = message.trim().take(240)
        val normalized = detail.lowercase()
        return when {
            normalized.contains("login required") || normalized.contains("private video") ||
                normalized.contains("members-only") || normalized.contains("age-restricted") -> DownloadFailure.Restricted()
            normalized.contains("live stream") || normalized.contains("is live") -> DownloadFailure.Live()
            normalized.contains("unavailable") || normalized.contains("not found") -> DownloadFailure.Unavailable(detail.ifBlank { "Video is unavailable" })
            normalized.contains("ffmpeg") || normalized.contains("postprocess") -> DownloadFailure.Conversion(cause)
            else -> DownloadFailure.Network(cause ?: IllegalStateException(detail.ifBlank { "yt-dlp failed" }))
        }
    }

    private const val TAG = "EmbeddedYtDlp"
    private const val PREFERENCES = "embedded_ytdlp"
    private const val KEY_LAST_UPDATE = "last_update_ms"
    private const val UPDATE_INTERVAL_MS = 24 * 60 * 60 * 1000L
}
