package dev.noloquideus.nothingplayer.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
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
                    ACTION_PREVIOUS -> playback.previous()
                    ACTION_NEXT -> playback.next()
                }
            } finally {
                if (!wasConnected && !app.activityVisible) playback.disconnect()
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "dev.noloquideus.nothingplayer.widget.PLAY_PAUSE"
        const val ACTION_PREVIOUS = "dev.noloquideus.nothingplayer.widget.PREVIOUS"
        const val ACTION_NEXT = "dev.noloquideus.nothingplayer.widget.NEXT"
    }
}
