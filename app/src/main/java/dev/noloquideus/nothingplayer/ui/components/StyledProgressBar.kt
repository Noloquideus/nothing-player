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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StyledProgressBar(
    trackKey: String?, positionMs: Long, durationMs: Long, enabled: Boolean,
    style: ProgressBarStyle, segments: ProgressSegmentStyle,
    reactiveFrame: GlyphFrame? = null,
    spectrum: List<Float> = emptyList(),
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
                drawLine(NothingDarkGray, Offset(0f, y), Offset(size.width, y), 3.dp.toPx())
                drawLine(NothingRed, Offset(0f, y), Offset(size.width * progress, y), 4.dp.toPx())
                drawCircle(NothingWhite, 5.dp.toPx(), Offset(size.width * progress, y))
            }
            ProgressBarStyle.RECTANGLE -> {
                drawRect(NothingDarkGray, size = Size(size.width, size.height * .22f), topLeft = Offset(0f, size.height * .39f))
                drawRect(NothingRed, size = Size(size.width * progress, size.height * .22f), topLeft = Offset(0f, size.height * .39f))
            }
            ProgressBarStyle.RADIAL -> radial(progress, segments, positionMs, duration, reactiveFrame, spectrum)
            ProgressBarStyle.EQUALIZER, ProgressBarStyle.WAVEFORM -> {
                val count = if (style == ProgressBarStyle.EQUALIZER) 48 else 72
                val amplitudes = amplitudes(trackKey, count, style == ProgressBarStyle.EQUALIZER, reactiveFrame, spectrum)
                val spacing = size.width / count
                amplitudes.forEachIndexed { index, amp ->
                    val x = spacing * index + spacing / 2f
                    val h = if (style == ProgressBarStyle.EQUALIZER) size.height * (.10f + amp * .78f) else size.height * (.12f + amp * .55f)
                    val active = index + .5f <= progress * count
                    val baseline = if (style == ProgressBarStyle.EQUALIZER) size.height - 5.dp.toPx() else size.height / 2f
                    val segmentCenter = if (style == ProgressBarStyle.EQUALIZER) baseline - h / 2f else baseline
                    drawSegment(x, segmentCenter, spacing * .34f, h, if (active) NothingRed else NothingDarkGray, segments)
                }
                drawLine(NothingWhite, Offset(size.width * progress, size.height * .08f), Offset(size.width * progress, size.height * .92f), 2.dp.toPx())
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.radial(progress: Float, segments: ProgressSegmentStyle, positionMs: Long, durationMs: Long, frame: GlyphFrame?, spectrum: List<Float>) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val count = 72
    val radius = size.minDimension * .255f
    val maxLength = size.minDimension * .20f
    val energy = spectrumEnergy(spectrum) ?: frame?.brightness?.average()?.coerceIn(.05, 1.0)?.toFloat() ?: .45f
    val beatPulse = (.25f + energy * 2.2f).coerceIn(.25f, 1.35f)
    repeat(count) { i ->
        val angle = (i.toFloat() / count * Math.PI * 2f).toFloat() - Math.PI.toFloat() / 2f
        val texture = spectrumValue(spectrum, i, count) ?: frameAmplitude(frame, i, count) ?: (.38f + .62f * kotlin.math.abs(sin(i * .47f + .35f)))
        val amp = (texture * .28f + beatPulse * .72f).coerceIn(.12f, 1.35f)
        val length = size.minDimension * (.07f + amp * .25f)
        val start = Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius)
        val end = Offset(center.x + cos(angle) * (radius + length), center.y + sin(angle) * (radius + length))
        val active = i.toFloat() / count <= progress
        val color = if (active) NothingRed else NothingDarkGray
        when (segments) {
            ProgressSegmentStyle.FULL -> drawLine(color, start, end, 3.2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
            ProgressSegmentStyle.DOT, ProgressSegmentStyle.SQUARE -> {
                val pieces = if (segments == ProgressSegmentStyle.DOT) 7 else 5
                repeat(pieces) { piece ->
                    val t = (piece + 1f) / pieces
                    val point = Offset(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t)
                    if (segments == ProgressSegmentStyle.DOT) drawCircle(color, 2.2.dp.toPx(), point)
                    else drawRect(color, Offset(point.x - 2.4.dp.toPx(), point.y - 2.4.dp.toPx()), Size(4.8.dp.toPx(), 4.8.dp.toPx()))
                }
            }
        }
    }
    val markerAngle = progress * Math.PI.toFloat() * 2f - Math.PI.toFloat() / 2f
    drawCircle(NothingWhite, 4.dp.toPx(), Offset(center.x + cos(markerAngle) * (radius + maxLength + 7.dp.toPx()), center.y + sin(markerAngle) * (radius + maxLength + 7.dp.toPx())))
    drawCircle(NothingSurface, radius * .72f, center)
    drawCircle(NothingDarkGray, radius * .72f, center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textAlign = android.graphics.Paint.Align.CENTER }
    paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    paint.textSize = 16.dp.toPx()
    paint.color = android.graphics.Color.WHITE
    drawContext.canvas.nativeCanvas.drawText(formatDuration(positionMs), center.x, center.y + 5.dp.toPx(), paint)
    paint.typeface = android.graphics.Typeface.DEFAULT
    paint.textSize = 9.dp.toPx()
    paint.color = android.graphics.Color.rgb(145, 145, 145)
    drawContext.canvas.nativeCanvas.drawText("${(progress * 100).toInt()}%", center.x, center.y + 23.dp.toPx(), paint)
}

private fun frameAmplitude(frame: GlyphFrame?, index: Int, count: Int): Float? {
    if (frame == null || frame.brightness.maxOrNull() ?: 0f <= .02f) return null
    val x = (index.toFloat() / count * frame.width).toInt().coerceIn(0, frame.width - 1)
    val value = (0 until frame.height).maxOfOrNull { y -> frame.brightness[y * frame.width + x] } ?: return null
    val peak = frame.brightness.maxOrNull()?.coerceAtLeast(.02f) ?: return null
    return (value / peak).coerceIn(.2f, 1f)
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

private fun amplitudes(key: String?, count: Int, equalizer: Boolean, frame: GlyphFrame?, spectrum: List<Float>): List<Float> {
    if (spectrum.isNotEmpty()) return List(count) { index -> spectrumValue(spectrum, index, count) ?: .08f }
    frame?.let { current ->
        val peak = current.brightness.maxOrNull() ?: 0f
        if (peak > 0.02f) {
            return List(count) { index ->
                val start = index * current.width / count
                val end = ((index + 1) * current.width / count).coerceAtLeast(start + 1)
                val value = (start until end).maxOfOrNull { x ->
                    (0 until current.height).maxOfOrNull { y -> current.brightness[y * current.width + x] } ?: 0f
                } ?: 0f
                (value / peak).coerceIn(.08f, 1f)
            }
        }
    }
    var seed = (key ?: "empty").hashCode().toLong() xor if (equalizer) 991L else 31337L
    return List(count) {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        val noise = ((seed ushr 33) and 0xFFFF).toFloat() / 0xFFFF
        (.14f + noise * .86f) * (.55f + .45f * kotlin.math.abs(sin(it * .31f + .8f))).toFloat()
    }
}

private fun spectrumValue(spectrum: List<Float>, index: Int, count: Int): Float? {
    if (spectrum.isEmpty()) return null
    return spectrum[(index * spectrum.size / count).coerceIn(0, spectrum.lastIndex)].coerceIn(.04f, 1f)
}

private fun spectrumEnergy(spectrum: List<Float>): Float? = spectrum.takeIf { it.isNotEmpty() }?.average()?.toFloat()?.coerceIn(.04f, 1f)
