package dev.noloquideus.nothingplayer.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            val playback = PlaybackConnection(context)
            playback.connect()
            delay(450)
            when (intent.action) {
                ACTION_PLAY_PAUSE -> playback.togglePlayPause()
                ACTION_NEXT -> playback.next()
            }
            delay(250)
            playback.close()
            pending.finish()
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "dev.noloquideus.nothingplayer.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "dev.noloquideus.nothingplayer.widget.NEXT"
    }
}
