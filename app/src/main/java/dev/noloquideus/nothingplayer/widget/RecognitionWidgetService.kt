package dev.noloquideus.nothingplayer.widget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.recognition.AudioSample
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.SignalQuality
import kotlinx.coroutines.*

internal enum class WidgetRecognitionPhase { IDLE, LISTENING, MATCHING, MESSAGE, FOUND }
internal data class WidgetRecognitionState(
    val phase: WidgetRecognitionPhase = WidgetRecognitionPhase.IDLE,
    val seconds: Int = 0,
    val level: Float = 0f,
    val messageId: Int = 0,
    val title: String = "",
    val artist: String = "",
) {
    val busy: Boolean get() = phase == WidgetRecognitionPhase.LISTENING || phase == WidgetRecognitionPhase.MATCHING
    companion object {
        fun message(id: Int) = WidgetRecognitionState(WidgetRecognitionPhase.MESSAGE, messageId = id)
        fun found(title: String, artist: String) = WidgetRecognitionState(WidgetRecognitionPhase.FOUND, title = title, artist = artist)
    }
}

/** A bounded, user-started microphone foreground service; no activity or playback navigation. */
class RecognitionWidgetService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: Job? = null
    private var repository: RecognitionRepository? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            CANCEL -> {
                repository?.cancelCurrentRequest()
                session?.cancel()
                if (session == null) {
                    RecognitionWidgetProvider.publish(this, WidgetRecognitionState())
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            START -> Unit
            else -> { stopSelf(); return START_NOT_STICKY }
        }
        if (session != null) return START_NOT_STICKY // repeated taps never start another capture
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            RecognitionWidgetProvider.publish(this, WidgetRecognitionState.message(R.string.widget_recognition_permission))
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.widget_recognition_name), NotificationManager.IMPORTANCE_LOW))
            startForeground(NOTIFICATION, notification(R.string.widget_recognition_listening), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (_: RuntimeException) {
            RecognitionWidgetProvider.publish(this, WidgetRecognitionState.message(R.string.widget_recognition_failed))
            stopSelf()
            return START_NOT_STICKY
        }
        val repo = RecognitionRepository(applicationContext)
        repository = repo
        RecognitionWidgetProvider.publish(this, WidgetRecognitionState(WidgetRecognitionPhase.LISTENING))
        // LAZY ensures the job reference exists even if recording fails instantly.
        val job = scope.launch(start = CoroutineStart.LAZY) { recognize(repo) }
        session = job
        job.start()
        return START_NOT_STICKY
    }

    private suspend fun recognize(repo: RecognitionRepository) {
        var sample: AudioSample? = null
        var result = WidgetRecognitionState()
        try {
            withTimeout(45_000L) {
                var lastSecond = -1
                sample = repo.recordMicrophone { progress, level ->
                    val second = (progress * 12).toInt().coerceIn(0, 12)
                    if (second != lastSecond) {
                        lastSecond = second
                        RecognitionWidgetProvider.publish(this@RecognitionWidgetService, WidgetRecognitionState(WidgetRecognitionPhase.LISTENING, second, level))
                    }
                }
                val recorded = requireNotNull(sample)
                if (recorded.quality != SignalQuality.GOOD) {
                    result = WidgetRecognitionState.message(R.string.widget_recognition_quiet)
                    return@withTimeout
                }
                RecognitionWidgetProvider.publish(this@RecognitionWidgetService, WidgetRecognitionState(WidgetRecognitionPhase.MATCHING))
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(R.string.widget_recognition_matching))
                val selected = repo.selectedSources().toList()
                val (matches, errors) = repo.recognize(recorded, selected)
                val match = matches.firstOrNull()
                result = if (match != null) WidgetRecognitionState.found(match.title, match.artist)
                    else WidgetRecognitionState.message(if (errors.size == selected.size) R.string.widget_recognition_unavailable else R.string.widget_recognition_no_match)
            }
        } catch (_: TimeoutCancellationException) {
            result = WidgetRecognitionState.message(R.string.widget_recognition_timeout)
        } catch (_: CancellationException) {
            result = WidgetRecognitionState()
        } catch (_: Exception) {
            result = WidgetRecognitionState.message(R.string.widget_recognition_failed)
        } finally {
            sample?.file?.delete()
            repo.cancelCurrentRequest()
            repository = null
            session = null
            RecognitionWidgetProvider.publish(this@RecognitionWidgetService, result)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun notification(message: Int): Notification = Notification.Builder(this, CHANNEL)
        .setSmallIcon(android.R.drawable.ic_btn_speak_now)
        .setContentTitle(getString(R.string.widget_recognition_name))
        .setContentText(getString(message))
        .setOngoing(true).setOnlyAlertOnce(true)
        .addAction(Notification.Action.Builder(null, getString(R.string.widget_recognition_stop), cancelIntent(this)).build())
        .build()

    override fun onDestroy() {
        repository?.cancelCurrentRequest()
        scope.cancel()
        if (session != null) RecognitionWidgetProvider.publish(this, WidgetRecognitionState())
        super.onDestroy()
    }

    companion object {
        internal const val START = "dev.noloquideus.nothingplayer.widget.recognize.START"
        internal const val CANCEL = "dev.noloquideus.nothingplayer.widget.recognize.CANCEL"
        private const val CHANNEL = "recognition_widget"
        private const val NOTIFICATION = 80271
        internal fun cancelIntent(context: android.content.Context): PendingIntent = PendingIntent.getService(
            context, 702, Intent(context, RecognitionWidgetService::class.java).setAction(CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
