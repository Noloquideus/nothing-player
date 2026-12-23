package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.RemoteViews
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.recognition.RecognitionAppearanceRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import dev.noloquideus.nothingplayer.ui.recognition.ButtonPalette
import dev.noloquideus.nothingplayer.ui.recognition.drawRecognitionDesign
import dev.noloquideus.nothingplayer.ui.theme.DesignTheme
import dev.noloquideus.nothingplayer.ui.theme.readState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Same selected idle artwork as Recognize. Capture and full-rate animation run in a private activity. */
class RecognitionWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                renderLock.withLock {
                    val views = RemoteViews(app.packageName, R.layout.widget_recognition)
                    val style = try {
                        withTimeoutOrNull(4_000L) { RecognitionAppearanceRepository(app).buttonStyle.first() }
                    } catch (error: java.io.IOException) { null } ?: RecognitionButtonStyle.DEFAULT
                    // If the artwork cannot be rendered, the preview icon remains tappable.
                    runCatching { renderRecognitionWidget(style, readState(app).active) }
                        .onSuccess { views.setImageViewBitmap(R.id.recognition_widget_art, it) }
                        .onFailure { android.util.Log.w("RecognitionWidget", "Could not render artwork", it) }
                    views.setOnClickPendingIntent(R.id.recognition_widget_root, PendingIntent.getActivity(
                        app, 0, Intent(app, RecognitionWidgetActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ))
                    manager.updateAppWidget(ids, views)
                }
            } catch (error: Exception) {
                android.util.Log.w("RecognitionWidget", "Could not update widget", error)
            } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    companion object {
        private val renderLock = Mutex()
        private val handler = Handler(Looper.getMainLooper())
        private var queuedRefresh: Runnable? = null

        /** Refresh after settings change; coalesce rapid theme edits without polling the launcher. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            handler.post {
                queuedRefresh?.let(handler::removeCallbacks)
                val refresh = Runnable {
                    val manager = AppWidgetManager.getInstance(app)
                    val ids = manager.getAppWidgetIds(ComponentName(app, RecognitionWidgetProvider::class.java))
                    if (ids.isNotEmpty()) app.sendBroadcast(Intent(app, RecognitionWidgetProvider::class.java)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
                    queuedRefresh = null
                }
                queuedRefresh = refresh
                handler.postDelayed(refresh, 250L)
            }
        }
    }
}

/** Bounded bitmap, one allocation per update (not per widget or animation frame). */
internal fun renderRecognitionWidget(style: RecognitionButtonStyle, theme: DesignTheme): Bitmap {
    val pixels = 256
    val bitmap = Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888)
    val palette = ButtonPalette(theme.background, theme.surface, theme.elevated, theme.text, theme.border, theme.accent)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(pixels.toFloat(), pixels.toFloat())) {
        drawRoundRect(theme.background, cornerRadius = CornerRadius(38f))
        inset(11f) { drawRecognitionDesign(style, 0f, 0f, 0f, emptyList(), 0f, 0f, palette) }
    }
    return bitmap
}