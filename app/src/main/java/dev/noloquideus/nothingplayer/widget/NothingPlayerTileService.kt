package dev.noloquideus.nothingplayer.widget

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import dev.noloquideus.nothingplayer.R

/** Quick Settings control for the current track. */
class NothingPlayerTileService : TileService() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val snapshot = WidgetStateStore(this).snapshot()
        if (snapshot.mediaId.isBlank()) {
            startActivityAndCollapse(Intent(this, dev.noloquideus.nothingplayer.MainActivity::class.java))
            return
        }
        sendBroadcast(Intent(this, WidgetActionReceiver::class.java).setAction(WidgetActionReceiver.ACTION_PLAY_PAUSE))
        // The receiver connects to Media3 asynchronously; refresh after it has
        // had time to update WidgetStateStore.
        handler.postDelayed(::updateTile, 650L)
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val snapshot = WidgetStateStore(this).snapshot()
        tile.label = getString(R.string.app_name)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_music)
        tile.state = if (snapshot.playing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = snapshot.title.ifBlank { getString(R.string.widget_empty_artist) }
        tile.contentDescription = if (snapshot.playing) "Pause Nothing Player" else "Play Nothing Player"
        tile.updateTile()
    }
}
