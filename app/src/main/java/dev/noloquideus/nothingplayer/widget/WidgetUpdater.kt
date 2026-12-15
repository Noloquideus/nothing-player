package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player

object WidgetUpdater {
    fun publish(context: Context, player: Player) {
        WidgetStateStore(context).update(player)
        refresh(context)
    }

    fun stopped(context: Context) {
        WidgetStateStore(context).setStopped()
        refresh(context)
    }

    private fun refresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for (provider in listOf(NowPlayingWidgetProvider::class.java, NowPlayingLargeWidgetProvider::class.java, AudioDnaWidgetProvider::class.java)) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            if (ids.isNotEmpty()) {
                context.sendBroadcast(
                    Intent(context, provider).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                )
            }
        }
    }
}
