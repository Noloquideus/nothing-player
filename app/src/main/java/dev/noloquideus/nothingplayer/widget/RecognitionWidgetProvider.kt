package dev.noloquideus.nothingplayer.widget

import android.Manifest
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.view.View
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

/** Home-screen recognition state. A widget tap starts a service, not the player. */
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
                    val state = currentState
                    // If artwork rendering fails, the preview icon remains tappable.
                    runCatching { renderRecognitionWidget(style, readState(app).active, state) }
                        .onSuccess { views.setImageViewBitmap(R.id.recognition_widget_art, it) }
                        .onFailure { android.util.Log.w("RecognitionWidget", "Could not render artwork", it) }
                    bindRecognitionWidget(app, views, state)
                    views.setOnClickPendingIntent(R.id.recognition_widget_root, recognitionWidgetTap(app, state))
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
        @Volatile private var currentState = WidgetRecognitionState()

        internal fun publish(context: Context, state: WidgetRecognitionState) {
            currentState = state
            refresh(context)
        }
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
internal fun renderRecognitionWidget(style: RecognitionButtonStyle, theme: DesignTheme, state: WidgetRecognitionState = WidgetRecognitionState()): Bitmap {
    val pixels = 256
    val bitmap = Bitmap.createBitmap(pixels, pixels, Bitmap.Config.ARGB_8888)
    val palette = ButtonPalette(theme.background, theme.surface, theme.elevated, theme.text, theme.border, theme.accent)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(pixels.toFloat(), pixels.toFloat())) {
        drawRoundRect(theme.background, cornerRadius = CornerRadius(38f))
        inset(11f) {
            val listening = state.phase == WidgetRecognitionPhase.LISTENING
            val matching = state.phase == WidgetRecognitionPhase.MATCHING
            drawRecognitionDesign(style, if (state.busy) 1f else 0f, if (listening) 1f else 0f,
                if (matching) 1f else 0f, List(13) { state.level }, state.seconds / 12f,
                state.seconds / 12f, palette)
        }
    }
    return bitmap
}
/** The common path is directly to the microphone foreground service; only missing permission needs UI. */
internal fun recognitionWidgetTap(context: Context, state: WidgetRecognitionState): PendingIntent {
    if (state.busy) return RecognitionWidgetService.cancelIntent(context)
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
        PendingIntent.getForegroundService(context, 701, Intent(context, RecognitionWidgetService::class.java).setAction(RecognitionWidgetService.START), flags)
    } else {
        PendingIntent.getActivity(context, 0, Intent(context, RecognitionWidgetActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
    }
}

internal fun bindRecognitionWidget(context: Context, views: RemoteViews, state: WidgetRecognitionState) {
    val idle = state.phase == WidgetRecognitionPhase.IDLE
    val found = state.phase == WidgetRecognitionPhase.FOUND
    val message = when (state.phase) {
        WidgetRecognitionPhase.IDLE -> ""
        WidgetRecognitionPhase.LISTENING -> context.getString(R.string.widget_recognition_listening) + " · " + context.getString(R.string.widget_recognition_progress, state.seconds)
        WidgetRecognitionPhase.MATCHING -> context.getString(R.string.widget_recognition_matching)
        WidgetRecognitionPhase.MESSAGE -> context.getString(state.messageId)
        WidgetRecognitionPhase.FOUND -> state.title
    }
    val detail = when {
        idle -> ""
        found -> state.artist
        state.busy -> context.getString(R.string.widget_recognition_stop)
        else -> context.getString(R.string.widget_recognition_retry)
    }
    views.setViewVisibility(R.id.recognition_widget_panel, if (idle) View.GONE else View.VISIBLE)
    views.setViewVisibility(R.id.recognition_widget_art, if (found) View.INVISIBLE else View.VISIBLE)
    views.setTextViewText(R.id.recognition_widget_status, message)
    views.setTextViewText(R.id.recognition_widget_detail, detail)
    views.setViewVisibility(R.id.recognition_widget_found, if (found) View.VISIBLE else View.GONE)
    views.setContentDescription(R.id.recognition_widget_root, if (idle) context.getString(R.string.widget_recognition_action) else "$message. $detail")
}
