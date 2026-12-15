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
import android.util.Log

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(ACTION_PLAY_PAUSE, ACTION_PREVIOUS, ACTION_NEXT)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main.immediate).launch {
            val app = context.applicationContext as NothingPlayerApplication
            val playback = app.playback
            try {
                playback.connect()
                val ready = withTimeoutOrNull(7_000L) {
                    playback.state.first { it.isConnected && it.currentMediaId != null }
                }
                if (ready != null) when (intent.action) {
                    ACTION_PLAY_PAUSE -> playback.togglePlayPause()
                    ACTION_PREVIOUS -> playback.previous()
                    ACTION_NEXT -> playback.next()
                } else Log.w("WidgetAction", "No playable media session for ${intent.action}")
            } catch (error: Exception) {
                Log.e("WidgetAction", "Playback command failed", error)
            } finally {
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
