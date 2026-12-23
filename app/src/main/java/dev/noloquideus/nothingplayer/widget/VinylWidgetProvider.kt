package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.R
import kotlin.math.min

/** The record animates in the launcher, not via a stream of app-side bitmap updates. */
class VinylWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, manager, ids, force = true)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            update(context, manager, manager.getAppWidgetIds(ComponentName(context, VinylWidgetProvider::class.java)), force = false)
        } else super.onReceive(context, intent)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) =
        update(context, manager, intArrayOf(appWidgetId), force = true)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach(rendered::remove)
        super.onDeleted(context, appWidgetIds)
    }

    private fun update(context: Context, manager: AppWidgetManager, ids: IntArray, force: Boolean) {
        if (ids.isEmpty()) return
        val store = WidgetStateStore(context)
        val state = store.snapshot(includeArtwork = false)
        val key = RenderKey(state.mediaId, state.artworkRevision, state.playing)
        val full = ids.filter { force || rendered[it] != key }
        val artwork = if (full.isNotEmpty()) store.snapshot().artwork else null
        try {
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, layoutFor(state.playing))
                updateTime(views, state.positionMs, state.durationMs)
                if (id !in full) {
                    // A partial update preserves the host's ViewFlipper and its current phase.
                    manager.partiallyUpdateAppWidget(id, views)
                    return@forEach
                }
                val options = manager.getAppWidgetOptions(id)
                val minDp = minOf(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)).coerceAtLeast(64)
                val pixels = (minDp * context.resources.displayMetrics.density * .80f).toInt().coerceIn(64, 256)
                val disc = renderVinylDisc(artwork, pixels)
                views.setImageViewBitmap(R.id.vinyl_artwork, disc)
                if (state.playing) views.setImageViewBitmap(R.id.vinyl_artwork_second, disc)
                views.setImageViewResource(R.id.vinyl_play, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
                views.setImageViewResource(R.id.vinyl_status_dot, if (state.playing) R.drawable.widget_vinyl_status_green else R.drawable.widget_vinyl_status_red)
                val tap = PendingIntent.getBroadcast(context, id * 17, Intent(context, WidgetActionReceiver::class.java)
                    .setAction(WidgetActionReceiver.ACTION_PLAY_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.vinyl_play, tap)
                views.setOnClickPendingIntent(R.id.vinyl_widget_root, tap)
                manager.updateAppWidget(id, views)
                rendered[id] = key
            }
        } finally { artwork?.recycle() }
    }

    private data class RenderKey(val mediaId: String, val artworkRevision: Int?, val playing: Boolean)

    companion object {
        private const val ACTION_REFRESH = "dev.noloquideus.nothingplayer.widget.VINYL_REFRESH"
        private val rendered = mutableMapOf<Int, RenderKey>() // all receiver calls run on the main looper
        internal fun layoutFor(playing: Boolean) = if (playing) R.layout.widget_vinyl_playing else R.layout.widget_vinyl
        internal fun updateTime(views: RemoteViews, positionMs: Long, durationMs: Long) {
            val duration = durationMs.coerceAtLeast(0L)
            val position = positionMs.coerceIn(0L, duration)
            views.setTextViewText(R.id.vinyl_position, format(position))
            views.setTextViewText(R.id.vinyl_duration, format(duration))
        }
        private fun format(value: Long) = "%d:%02d".format(value / 60_000L, value / 1_000L % 60L)
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VinylWidgetProvider::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, VinylWidgetProvider::class.java).setAction(ACTION_REFRESH))
        }
    }
}

/** A bounded round record with asymmetric groove sheen so rotation remains visible even without art. */
internal fun renderVinylDisc(artwork: Bitmap?, size: Int): Bitmap {
    require(size in 64..512)
    val target = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(target)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val c = size / 2f
    val radius = c * .98f
    p.color = Color.rgb(19, 19, 19)
    canvas.drawCircle(c, c, radius, p)
    p.style = Paint.Style.STROKE
    p.strokeWidth = size * .009f
    p.color = Color.rgb(93, 93, 93)
    canvas.drawCircle(c, c, radius - p.strokeWidth, p)
    repeat(10) { i ->
        val r = radius * (.53f + i * .046f)
        p.strokeWidth = size * .0045f
        p.color = if (i % 3 == 0) 0xFF3B3B3B.toInt() else 0xFF282828.toInt()
        canvas.drawCircle(c, c, r, p)
        p.color = if (i % 3 == 0) 0xFF666666.toInt() else 0xFF4A4A4A.toInt()
        canvas.drawArc(RectF(c-r, c-r, c+r, c+r), -78f + i * 1.1f, 35f, false, p)
        p.color = 0xFF3A3A3A.toInt()
        canvas.drawArc(RectF(c-r, c-r, c+r, c+r), 114f - i * .6f, 28f, false, p)
    }
    p.style = Paint.Style.FILL
    val label = radius * .48f
    p.color = 0xFF252525.toInt()
    canvas.drawCircle(c, c, label, p)
    if (artwork != null) {
        val side = min(artwork.width, artwork.height)
        val left = (artwork.width-side)/2
        val top = (artwork.height-side)/2
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(c, c, label, Path.Direction.CW) })
        canvas.drawBitmap(artwork, Rect(left, top, left+side, top+side), RectF(c-label,c-label,c+label,c+label), p)
        canvas.restore()
    } else {
        p.color = 0xFFE51D2A.toInt()
        canvas.drawCircle(c+label*.62f, c-label*.34f, size*.018f, p)
    }
    p.style = Paint.Style.STROKE
    p.strokeWidth = size*.006f
    p.color = 0xFF555555.toInt()
    canvas.drawCircle(c,c,label,p)
    p.style = Paint.Style.FILL
    p.color = 0xFF101010.toInt()
    canvas.drawCircle(c,c,size*.024f,p)
    return target
}