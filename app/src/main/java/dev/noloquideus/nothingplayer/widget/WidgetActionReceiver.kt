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
    // Serializes concurrent widget presses so rapid taps cannot overlap playback commands.
    private val pressLock = Mutex()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(ACTION_PLAY_PAUSE, ACTION_COMPACT_TOGGLE, ACTION_PREVIOUS, ACTION_NEXT)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            pressLock.withLock {
                val app = context.applicationContext as NothingPlayerApplication
                val playback = app.playback
                val wasConnected = playback.state.value.isConnected
                try {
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
                                val expiry = CompactWidgetFeedback.show(context, id, willPlay)
                                try {
                                    delay(900L)
                                } finally {
                                    CompactWidgetFeedback.clear(context, id, expiry)
                                }
                            }
                        }
                        ACTION_PREVIOUS -> playback.previous()
                        ACTION_NEXT -> playback.next()
                    }
                } finally {
                    if (!wasConnected && !app.activityVisible) playback.disconnect()
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_COMPACT_TOGGLE = "dev.noloquideus.nothingplayer.widget.COMPACT_TOGGLE"
        const val ACTION_PLAY_PAUSE = "dev.noloquideus.nothingplayer.widget.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "dev.noloquideus.nothingplayer.widget.PREVIOUS"
        const val ACTION_NEXT = "dev.noloquideus.nothingplayer.widget.NEXT"
    }
}
