package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.R

class VinylWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = WidgetStateStore(context).snapshot()
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_vinyl)
            state.artwork?.let { views.setImageViewBitmap(R.id.vinyl_artwork, circleArtwork(it)) }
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

    private fun circleArtwork(source: Bitmap): Bitmap {
        val size = minOf(source.width, source.height)
        val left = (source.width - size) / 2
        val top = (source.height - size) / 2
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { target ->
            val canvas = Canvas(target)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF101010.toInt() })
            canvas.save()
            canvas.clipPath(android.graphics.Path().apply { addCircle(size / 2f, size / 2f, size / 2f, android.graphics.Path.Direction.CW) })
            canvas.drawBitmap(source, Rect(left, top, left + size, top + size), Rect(0, 0, size, size), paint)
            canvas.restore()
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
