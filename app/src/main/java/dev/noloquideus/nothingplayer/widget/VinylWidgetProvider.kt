package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.R

class VinylWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = WidgetStateStore(context).snapshot()
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_vinyl)
            state.artwork?.let { views.setImageViewBitmap(R.id.vinyl_artwork, it) }
                ?: views.setImageViewResource(R.id.vinyl_artwork, R.drawable.artwork_placeholder)
            views.setImageViewResource(R.id.vinyl_play, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
            views.setImageViewResource(R.id.vinyl_status_dot, if (state.playing) R.drawable.widget_vinyl_status_green else R.drawable.widget_vinyl_status_red)
            val duration = state.durationMs.coerceAtLeast(0L)
            val position = state.positionMs.coerceIn(0L, duration)
            views.setTextViewText(R.id.vinyl_position, format(position))
            views.setTextViewText(R.id.vinyl_duration, format(duration))
            views.setOnClickPendingIntent(R.id.vinyl_play, PendingIntent.getBroadcast(context, id * 17, Intent(context, WidgetActionReceiver::class.java).setAction(WidgetActionReceiver.ACTION_PLAY_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            views.setOnClickPendingIntent(R.id.vinyl_widget_root, PendingIntent.getBroadcast(context, id + 90000, Intent(context, WidgetActionReceiver::class.java).setAction(WidgetActionReceiver.ACTION_PLAY_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            manager.updateAppWidget(id, views)
        }
    }

    private fun format(milliseconds: Long): String {
        val totalSeconds = milliseconds / 1000L
        return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) = onUpdate(context, manager, intArrayOf(appWidgetId))

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VinylWidgetProvider::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, VinylWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
