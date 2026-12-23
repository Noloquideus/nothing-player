package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.media3.common.Player

object WidgetUpdater {
    private var lastPublish = 0L
    private const val MIN_PUBLISH_INTERVAL_MS = 800L

    fun publish(context: Context, player: Player, force: Boolean = false, refreshArtwork: Boolean = false) {
        WidgetStateStore(context).update(player, refreshArtwork)
        LyricsLiveWidgetProvider.publish(context, player)
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastPublish < MIN_PUBLISH_INTERVAL_MS) return
        lastPublish = now
        refresh(context)
    }

    fun stopped(context: Context) {
        WidgetStateStore(context).setStopped()
        LyricsLiveWidgetProvider.stopped(context)
        refresh(context)
    }

    private fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for (provider in listOf(MusicControlWidgetProvider::class.java, AudioDnaWidgetProvider::class.java)) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(context, provider).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                )
            }
        }
        VinylWidgetProvider.refresh(context)
    }
}
