package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(ACTION_PLAY_PAUSE, ACTION_COMPACT_TOGGLE, ACTION_PREVIOUS, ACTION_NEXT)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            var feedback: Pair<Int, Long>? = null
            try {
                // Android may create a new receiver for each tap. Serialize actual commands globally,
                // but do not hold the lock during the transient artwork feedback animation.
                withTimeoutOrNull(7_500L) {
                    pressLock.withLock {
                        val app = context.applicationContext as NothingPlayerApplication
                        val playback = app.playback
                        playback.connect()
                        val ready = withTimeoutOrNull(6_000L) {
                            playback.state.first { it.isConnected && it.currentMediaId != null }
                        }
                        if (ready != null) when (intent.action) {
                            ACTION_PLAY_PAUSE -> playback.togglePlayPause()
                            ACTION_COMPACT_TOGGLE -> {
                                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                                val willPlay = !(playback.controller.value?.playWhenReady ?: ready.isPlaying)
                                playback.togglePlayPause()
                                if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                    feedback = id to CompactWidgetFeedback.show(context, id, willPlay)
                                }
                            }
                            ACTION_PREVIOUS -> playback.previous()
                            ACTION_NEXT -> playback.next()
                        }
                    }
                }
                if (feedback != null) delay(900L)
            } finally {
                feedback?.let { (id, expiry) -> CompactWidgetFeedback.clear(context, id, expiry) }
                pending.finish()
            }
        }
    }

    companion object {
        private val pressLock = Mutex()
        const val ACTION_COMPACT_TOGGLE = "dev.noloquideus.nothingplayer.widget.COMPACT_TOGGLE"
        const val ACTION_PLAY_PAUSE = "dev.noloquideus.nothingplayer.widget.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "dev.noloquideus.nothingplayer.widget.PREVIOUS"
        const val ACTION_NEXT = "dev.noloquideus.nothingplayer.widget.NEXT"
    }
}
