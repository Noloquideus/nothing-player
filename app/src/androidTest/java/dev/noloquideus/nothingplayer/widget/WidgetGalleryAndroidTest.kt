package dev.noloquideus.nothingplayer.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import dev.noloquideus.nothingplayer.ui.theme.DesignTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import kotlin.math.*

/** Reproducible README previews: real RemoteViews inflation with exclusively synthetic sample data. */
@RunWith(AndroidJUnit4::class)
class WidgetGalleryAndroidTest {
    @Test fun exportAllWidgetPreviews() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val original = instrumentation.targetContext
        val config = Configuration(original.resources.configuration).apply { setLocale(Locale.US); fontScale = 1f }
        val context = original.createConfigurationContext(config)
        val output = File(original.cacheDir, "widget_gallery").apply { mkdirs() }
        instrumentation.runOnMainSync {
            val art = syntheticCover()
            try {
                fun preview(name: String, layout: Int, width: Int, height: Int, bind: RemoteViews.() -> Unit = {}) {
                    val views = RemoteViews(context.packageName, layout).apply(bind)
                    val view = views.apply(context, FrameLayout(context))
                    val density = context.resources.displayMetrics.density
                    val w = (width * density).roundToInt()
                    val h = (height * density).roundToInt()
                    view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, w, h)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    try {
                        view.draw(Canvas(bitmap))
                        assertTrue(File(output, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) })
                    } finally { bitmap.recycle() }
                }
                preview("music-control-compact", R.layout.widget_control_compact, 140, 140) {
                    setImageViewBitmap(R.id.widget_backdrop, art)
                    setViewVisibility(R.id.widget_feedback_icon, View.GONE)
                }
                preview("music-control-expanded", R.layout.widget_control_expanded, 340, 176) {
                    setImageViewBitmap(R.id.widget_backdrop, art)
                    setImageViewBitmap(R.id.widget_artwork, art)
                    setTextViewText(R.id.widget_title, "Night Signal")
                    setTextViewText(R.id.widget_artist, "Demo artist")
                    setProgressBar(R.id.widget_progress, 190, 84, false)
                    setTextViewText(R.id.widget_position, "1:24")
                    setTextViewText(R.id.widget_duration, "3:10")
                    setImageViewResource(R.id.widget_play, android.R.drawable.ic_media_pause)
                }
                fun RemoteViews.dna() {
                    setTextViewText(R.id.dna_track_title, "Night Signal")
                    setTextViewText(R.id.dna_track_artist, "Demo artist")
                    setTextViewText(R.id.dna_bpm, "BPM 124")
                    setTextViewText(R.id.dna_key, "KEY F#m")
                    setTextViewText(R.id.dna_lufs, "LUFS -11.2")
                    setTextViewText(R.id.dna_status, "ANALYSIS v3")
                    setTextViewText(R.id.dna_energy, "ENERGY 82%")
                    setTextViewText(R.id.dna_bass, "BASS 74%")
                    setTextViewText(R.id.dna_glyph, "GLYPH BASS PULSE")
                }
                preview("audio-dna-compact", R.layout.widget_audio_dna_compact, 190, 135) { dna() }
                preview("audio-dna-expanded", R.layout.widget_audio_dna_expanded, 320, 140) { dna() }
                preview("recognize", R.layout.widget_recognition, 140, 140) {
                    setImageViewBitmap(R.id.recognition_widget_art, renderRecognitionWidget(RecognitionButtonStyle.MATRIX, DesignTheme()))
                }
                preview("vinyl", R.layout.widget_vinyl, 140, 140) {
                    setImageViewBitmap(R.id.vinyl_artwork, renderVinylDisc(art, 256))
                    VinylWidgetProvider.updateTime(this, 84_000, 190_000)
                }
                preview("dsp-quick-switch", R.layout.widget_dsp_quick, 140, 140) {
                    setTextViewText(R.id.dsp_quick_header, "DSP · EDIT ›")
                    setTextViewText(R.id.dsp_quick_first, "● Headphones")
                    setTextColor(R.id.dsp_quick_first, Color.rgb(255, 68, 61))
                    setTextViewText(R.id.dsp_quick_second, "Speaker")
                    setTextViewText(R.id.dsp_quick_pure, "PURE · OFF")
                }
                preview("music-radar", R.layout.widget_music_radar, 140, 140) {
                    setTextViewText(R.id.music_radar_status, "Local library")
                    setTextViewText(R.id.music_radar_track, "↗ TRACK")
                    setTextViewText(R.id.music_radar_album, "◎ ALBUM")
                }
                preview("lyrics-live", R.layout.widget_lyrics_live, 320, 140) {
                    setTextViewText(R.id.lyrics_live_header, "LYRICS LIVE")
                    setTextViewText(R.id.lyrics_live_track, "Night Signal · Demo artist")
                    setTextViewText(R.id.lyrics_live_current, "Feel the rhythm of the night")
                    setTextViewText(R.id.lyrics_live_next, "The world is moving in time")
                    setTextViewText(R.id.lyrics_live_clock, "1:24 / 3:10")
                    setProgressBar(R.id.lyrics_live_progress, 1000, 440, false)
                }
                preview("listening-wrapped", R.layout.widget_wrapped, 320, 140) {
                    setTextViewText(R.id.wrapped_duration, "1 h 24 m")
                    setTextViewText(R.id.wrapped_artist, "Demo artist")
                    setViewVisibility(R.id.wrapped_chart_empty, View.GONE)
                    setViewVisibility(R.id.wrapped_chart, View.VISIBLE)
                    setImageViewBitmap(R.id.wrapped_chart, renderChart(List(24) { hour -> if (hour < 6) 0L else ((hour * 71L) % 17L) * 60_000L }))
                }
            } finally { art.recycle() }
        }
        assertTrue(output.listFiles()?.count { it.extension == "png" } == 10)
    }

    /** Original geometric artwork, not a user's cover or existing artist image. */
    private fun syntheticCover(): Bitmap {
        val size = 320
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF080808.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val c = size / 2f
        for (row in 0..34) for (col in 0..34) {
            val x = 7f + col * 9f
            val y = 7f + row * 9f
            val dx = x-c
            val dy = y-c
            val radius = hypot(dx, dy)
            val theta = atan2(dy, dx)
            val wave = abs(radius - (97f + 14f * cos(theta * 3f)))
            val red = abs(radius - (66f + 19f * sin(theta * 2f))) < 10f
            val glow = (1f - wave/38f).coerceIn(0f,1f)
            if (red || glow > .08f) {
                paint.color = if (red) 0xFFE51D2A.toInt() else Color.rgb((70+185*glow).toInt(),(70+185*glow).toInt(),(70+185*glow).toInt())
                canvas.drawCircle(x,y,if (red) 3.3f else 1.2f+glow*2.7f,paint)
            }
        }
        paint.color = 0xFFF4F4F4.toInt()
        paint.textSize = 17f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.MONOSPACE
        canvas.drawText("NIGHT SIGNAL", c, 292f, paint)
        return bitmap
    }
}