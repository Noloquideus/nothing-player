package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R

class VinylWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = WidgetStateStore(context).snapshot()
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_vinyl)
            views.setImageViewBitmap(R.id.vinyl_disc, WidgetArtwork.vinyl(state))
            views.setOnClickPendingIntent(R.id.vinyl_disc, PendingIntent.getBroadcast(context, id * 17, Intent(context, WidgetActionReceiver::class.java).setAction(WidgetActionReceiver.ACTION_PLAY_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            manager.updateAppWidget(id, views)
        }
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
