package dev.noloquideus.nothingplayer.lyrics

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class WhisperModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    private val store = WhisperModelStore(appContext)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()

    override suspend fun doWork(): Result = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val model = WhisperModel.parse(inputData.getString(KEY_MODEL))
        try {
            download(model)
            Result.success(workDataOf(KEY_MODEL to model.name, KEY_PROGRESS to 100, KEY_TOTAL to store.installedBytes(model)))
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(workDataOf(KEY_MODEL to model.name, KEY_ERROR to (error.message ?: "Model download failed")))
        }
    }

    private suspend fun download(model: WhisperModel) {
        if (store.isInstalled(model)) {
            publish(model, 100, store.installedBytes(model), store.installedBytes(model))
            return
        }
        val partial = store.partialFile(model)
        var offset = partial.length().coerceAtLeast(0L)
        val request = Request.Builder().url(model.downloadUrl).apply {
            if (offset > 0) header("Range", "bytes=$offset-")
        }.build()
        var response = client.newCall(request).execute()
        response.use { current ->
            if (!current.isSuccessful && current.code != 206) error("Model server returned HTTP ${current.code}")
            val append = offset > 0 && current.code == 206
            if (!append) {
                partial.delete()
                offset = 0L
            }
            val body = current.body ?: error("Model download returned an empty response")
            val contentLength = body.contentLength().takeIf { it > 0L } ?: model.approximateBytes
            val total = if (append) offset + contentLength else contentLength
            publish(model, percent(offset, total), offset, total)
            FileOutputStream(partial, append).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var downloaded = offset
                    var lastPublishedProgress = percent(downloaded, total)
                    var lastPublishedBytes = downloaded
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        downloaded += read
                        val nextProgress = percent(downloaded, total)
                        if (nextProgress != lastPublishedProgress || downloaded - lastPublishedBytes >= 1024L * 1024L) {
                            publish(model, nextProgress, downloaded, total)
                            lastPublishedProgress = nextProgress
                            lastPublishedBytes = downloaded
                        }
                    }
                }
            }
        }
        if (!partial.isFile || partial.length() < MIN_MODEL_BYTES) error("Downloaded model is incomplete")
        store.promotePartial(model)
        publish(model, 100, store.installedBytes(model), store.installedBytes(model))
    }

    private suspend fun publish(model: WhisperModel, progress: Int, downloaded: Long, total: Long) {
        val data = workDataOf(
            KEY_MODEL to model.name,
            KEY_PROGRESS to progress,
            KEY_DOWNLOADED to downloaded,
            KEY_TOTAL to total,
        )
        setProgress(data)
        setForeground(foregroundInfo(model, progress))
    }

    private fun foregroundInfo(model: WhisperModel, progress: Int): ForegroundInfo {
        ensureNotificationChannel()
        val openIntent = PendingIntent.getActivity(
            applicationContext,
            model.ordinal,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelIntent = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Whisper.cpp · ${model.title}")
            .setContentText("Downloading offline model")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, false)
            .addAction(0, "Cancel", cancelIntent)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id.hashCode(), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id.hashCode(), notification)
        }
    }

    private fun ensureNotificationChannel() {
        applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Whisper model downloads", NotificationManager.IMPORTANCE_LOW),
        )
    }

    private fun percent(downloaded: Long, total: Long): Int = if (total <= 0L) 0 else ((downloaded * 100L) / total).toInt().coerceIn(0, 100)

    companion object {
        const val KEY_MODEL = "model"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED = "downloaded_bytes"
        const val KEY_TOTAL = "total_bytes"
        const val KEY_ERROR = "error"
        private const val CHANNEL_ID = "whisper_model_downloads"
        private const val MIN_MODEL_BYTES = 1024L * 1024L
    }
}
