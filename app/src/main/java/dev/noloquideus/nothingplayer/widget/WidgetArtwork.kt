package dev.noloquideus.nothingplayer.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.sin

/** Small bitmap layers: RemoteViews cannot host custom Canvas views. */
internal object WidgetArtwork {
    private val white = Color.rgb(244, 242, 239)
    private val red = Color.rgb(255, 57, 57)
    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    fun waveform(bars: List<Int>, state: WidgetStateStore.Snapshot, wide: Boolean): Bitmap {
        val count = if (wide) 80 else 35
        val bitmap = Bitmap.createBitmap(count * 4, 40, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val max = (bars.maxOrNull() ?: 1).coerceAtLeast(1)
        val progress = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
        val p = paint(red)
        repeat(count) { i ->
            val start = i * bars.size / count
            val end = ((i + 1) * bars.size / count).coerceAtLeast(start + 1).coerceAtMost(bars.size)
            val value = if (start < end) bars.subList(start, end).maxOrNull() ?: 0 else 0
            val height = if (bars.isEmpty()) 2f else (value.toFloat() / max * 34f).coerceIn(2f, 34f)
            p.color = if (i.toFloat() / count < progress && bars.isNotEmpty()) red else Color.rgb(87, 87, 87)
            canvas.drawRoundRect(i * 4f, 20f - height / 2, i * 4f + 2f, 20f + height / 2, 1f, 1f, p)
        }
        return bitmap
    }

    fun vinyl(state: WidgetStateStore.Snapshot): Bitmap {
        val bitmap = Bitmap.createBitmap(336, 336, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.scale(2f, 2f)
        val p = paint(Color.rgb(8, 8, 8))
        c.drawCircle(80f, 80f, 70f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.7f
        repeat(9) { i ->
            p.color = if (i % 2 == 0) Color.rgb(58, 58, 58) else Color.rgb(37, 37, 37)
            c.drawCircle(80f, 80f, 66f - i * 4.5f, p)
        }
        p.style = Paint.Style.FILL
        p.color = Color.rgb(51, 51, 51)
        c.drawCircle(80f, 80f, 27f, p)
        val angle = (state.positionMs % 1800L) * 360f / 1800f
        c.save()
        c.rotate(angle, 80f, 80f)
        val art = state.artwork
        if (art != null) {
            val clip = Path().apply { addCircle(80f, 80f, 27f, Path.Direction.CW) }
            c.save()
            c.clipPath(clip)
            val side = minOf(art.width, art.height)
            val src = android.graphics.Rect((art.width - side) / 2, (art.height - side) / 2, (art.width + side) / 2, (art.height + side) / 2)
            p.isFilterBitmap = true
            c.drawBitmap(art, src, RectF(53f, 53f, 107f, 107f), p)
            c.restore()
        }
        p.color = white
        c.drawCircle(80f, 16f, 2f, p)
        c.drawCircle(80f, 80f, 3f, p)
        c.restore()
        if (!state.playing) {
            p.color = Color.rgb(20, 20, 20)
            c.drawCircle(80f, 80f, 18f, p)
            p.color = white
            val play = Path().apply { moveTo(75f, 71f); lineTo(89f, 80f); lineTo(75f, 89f); close() }
            c.drawPath(play, p)
        }
        p.color = Color.rgb(185, 184, 180)
        c.drawRoundRect(141f, 25f, 146f, 98f, 3f, 3f, p)
        p.color = Color.rgb(60, 60, 60)
        c.drawCircle(143.5f, 25f, 9.5f, p)
        p.color = white
        c.drawRoundRect(137f, 89f, 150f, 96f, 2f, 2f, p)
        p.color = red
        c.drawCircle(149f, 148f, 3f, p)
        p.color = Color.rgb(168, 167, 164)
        p.textSize = 9f
        c.drawText(if (state.playing) "33⅓" else "PAUSED", 12f, 156f, p)
        return bitmap
    }
}
