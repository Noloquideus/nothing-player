package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StyledProgressBar(
    trackKey: String?, positionMs: Long, durationMs: Long, enabled: Boolean,
    style: ProgressBarStyle, segments: ProgressSegmentStyle,
    modifier: Modifier = Modifier, height: Dp = 64.dp,
    onSeekFinished: (Long) -> Unit,
) {
    val duration = durationMs.coerceAtLeast(1L)
    var drag by remember(trackKey) { mutableFloatStateOf(Float.NaN) }
    val progress = if (drag.isNaN()) (positionMs.toFloat() / duration).coerceIn(0f, 1f) else drag
    Canvas(
        modifier.fillMaxWidth().height(height)
            .pointerInput(trackKey, duration, enabled) { if (enabled) detectTapGestures { onSeekFinished((it.x / size.width * duration).toLong()) } }
            .pointerInput(trackKey, duration, enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragCancel = { drag = Float.NaN },
                    onDragEnd = { onSeekFinished((drag.coerceIn(0f, 1f) * duration).toLong()); drag = Float.NaN },
                    onDrag = { change, _ -> change.consume(); drag = (change.position.x / size.width).coerceIn(0f, 1f) },
                )
            },
    ) {
        when (style) {
            ProgressBarStyle.LINE -> {
                val y = size.height / 2f
                drawLine(Color(0xFF666666), Offset(0f, y), Offset(size.width, y), 3.dp.toPx())
                drawLine(NothingRed, Offset(0f, y), Offset(size.width * progress, y), 4.dp.toPx())
                drawCircle(Color.White, 5.dp.toPx(), Offset(size.width * progress, y))
            }
            ProgressBarStyle.RECTANGLE -> {
                drawRect(Color(0xFF555555), size = Size(size.width, size.height * .22f), topLeft = Offset(0f, size.height * .39f))
                drawRect(NothingRed, size = Size(size.width * progress, size.height * .22f), topLeft = Offset(0f, size.height * .39f))
            }
            ProgressBarStyle.RADIAL -> radial(progress, segments)
            ProgressBarStyle.EQUALIZER, ProgressBarStyle.WAVEFORM -> {
                val count = if (style == ProgressBarStyle.EQUALIZER) 48 else 72
                val amplitudes = amplitudes(trackKey, count, style == ProgressBarStyle.EQUALIZER)
                val spacing = size.width / count
                amplitudes.forEachIndexed { index, amp ->
                    val x = spacing * index + spacing / 2f
                    val h = if (style == ProgressBarStyle.EQUALIZER) size.height * (.10f + amp * .78f) else size.height * (.12f + amp * .55f)
                    val active = index + .5f <= progress * count
                    drawSegment(x, size.height / 2f, spacing * .34f, h, if (active) NothingRed else Color(0xFF5A5A5A), segments)
                }
                drawLine(Color.White, Offset(size.width * progress, size.height * .08f), Offset(size.width * progress, size.height * .92f), 2.dp.toPx())
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.radial(progress: Float, segments: ProgressSegmentStyle) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val count = 64
    val radius = size.minDimension * .27f
    repeat(count) { i ->
        val angle = (i.toFloat() / count * Math.PI * 2f).toFloat() - Math.PI.toFloat() / 2f
        val amp = .55f + .45f * kotlin.math.abs(sin(i * .47f))
        val length = size.minDimension * (.12f + amp * .18f)
        val start = Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius)
        val end = Offset(center.x + cos(angle) * (radius + length), center.y + sin(angle) * (radius + length))
        val active = i.toFloat() / count <= progress
        if (segments == ProgressSegmentStyle.FULL) drawLine(if (active) NothingRed else Color(0xFF5A5A5A), start, end, 3.dp.toPx())
        else drawCircle(if (active) NothingRed else Color(0xFF5A5A5A), if (segments == ProgressSegmentStyle.DOT) 2.2.dp.toPx() else 3.dp.toPx(), end)
    }
    drawCircle(Color(0xFF222222), radius * .72f, center)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSegment(x: Float, y: Float, width: Float, height: Float, color: Color, style: ProgressSegmentStyle) {
    when (style) {
        ProgressSegmentStyle.FULL -> drawRoundRect(color, Offset(x - width / 2f, y - height / 2f), Size(width, height), androidx.compose.ui.geometry.CornerRadius(width / 2f))
        ProgressSegmentStyle.DOT, ProgressSegmentStyle.SQUARE -> {
            val count = (height / (width * 1.65f)).toInt().coerceAtLeast(1)
            repeat(count) { index ->
                val cy = y - height / 2f + width / 2f + index * (height - width) / count.coerceAtLeast(1)
                if (style == ProgressSegmentStyle.DOT) drawCircle(color, width / 2f, Offset(x, cy))
                else drawRect(color, Offset(x - width / 2f, cy - width / 2f), Size(width, width))
            }
        }
    }
}

private fun amplitudes(key: String?, count: Int, equalizer: Boolean): List<Float> {
    var seed = (key ?: "empty").hashCode().toLong() xor if (equalizer) 991L else 31337L
    return List(count) {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        val noise = ((seed ushr 33) and 0xFFFF).toFloat() / 0xFFFF
        (.14f + noise * .86f) * (.55f + .45f * kotlin.math.abs(sin(it * .31f + .8f))).toFloat()
    }
}
