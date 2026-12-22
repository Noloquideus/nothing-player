package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.progress.ProgressSignal
import dev.noloquideus.nothingplayer.progress.ProgressReactionMode
import dev.noloquideus.nothingplayer.progress.DEFAULT_PROGRESS_COLOR
import dev.noloquideus.nothingplayer.progress.PROGRESS_THEME_ACCENT
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun StyledProgressBar(
    trackKey: String?, positionMs: Long, durationMs: Long, enabled: Boolean,
    style: ProgressBarStyle, segments: ProgressSegmentStyle,
    analysis: StateFlow<AudioAnalysisFrame>? = null,
    playing: Boolean = false,
    animatePreview: Boolean = false,
    intensity: Float = 1f,
    colorArgb: Int = DEFAULT_PROGRESS_COLOR,
    reactionMode: ProgressReactionMode = ProgressReactionMode.PLAYED,
    modifier: Modifier = Modifier, height: Dp = 64.dp,
    onSeekFinished: (Long) -> Unit,
) {
    val duration = durationMs.coerceAtLeast(1L)
    var drag by remember(trackKey) { mutableFloatStateOf(Float.NaN) }
    val seek by rememberUpdatedState(onSeekFinished)
    val reactive = reactionMode != ProgressReactionMode.OFF && (style == ProgressBarStyle.WAVEFORM || style == ProgressBarStyle.EQUALIZER || style == ProgressBarStyle.RADIAL)
    val rest = remember { FloatArray(ProgressSignal.COUNT) }
    val live = remember(trackKey, style, playing) { mutableStateOf(rest) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (reactive && playing && analysis != null) {
        LaunchedEffect(trackKey, style, analysis, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                analysis.collectLatest { frame ->
                    val target = ProgressSignal.levels(style, frame)
                    val from = live.value
                    if (!from.contentEquals(target)) {
                        // Smooth actual capture updates, without inventing motion during silence.
                        animate(0f, 1f, animationSpec = tween(85, easing = LinearEasing)) { f, _ ->
                            live.value = FloatArray(target.size) { i -> from[i] + (target[i] - from[i]) * f }
                        }
                    }
                }
            }
        }
    }
    val demoPhase = if (reactive && analysis == null && animatePreview) {
        rememberInfiniteTransition(label = "progress demo").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "demo beat",
        )
    } else null
    val demo = remember(style) { ProgressSignal.demo(style, .12f) }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    } }
    Canvas(
        modifier.fillMaxWidth().height(height)
            .pointerInput(trackKey, duration, enabled) {
                if (enabled) detectTapGestures { seek((it.x / size.width.coerceAtLeast(1) * duration).toLong().coerceIn(0L, duration)) }
            }
            .pointerInput(trackKey, duration, enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { drag = (it.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    onDragCancel = { drag = Float.NaN },
                    onDragEnd = { if (!drag.isNaN()) seek((drag * duration).toLong().coerceIn(0L, duration)); drag = Float.NaN },
                    onDrag = { change, _ -> change.consume(); drag = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) },
                )
            },
    ) {
        val progress = if (drag.isNaN()) (positionMs.toFloat() / duration).coerceIn(0f, 1f) else drag
        val amplitudes = when {
            !reactive -> rest
            analysis != null -> if (playing) live.value else rest
            demoPhase != null -> ProgressSignal.demo(style, demoPhase.value)
            else -> demo
        }
        val inactive = lerp(NothingDarkGray, NothingGray, .36f)
        val accent = if (colorArgb == PROGRESS_THEME_ACCENT) NothingRed else Color(colorArgb)
        when (style) {
            ProgressBarStyle.LINE -> {
                val y = size.height / 2f
                drawLine(inactive, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(0f, y), Offset(size.width * progress, y), 4.dp.toPx(), StrokeCap.Round)
                val r = minOf(5.dp.toPx(), size.width / 2f)
                drawCircle(NothingWhite, r, Offset((size.width * progress).coerceIn(r, size.width - r), y))
            }
            ProgressBarStyle.RECTANGLE -> {
                val h = size.height * .25f
                val top = Offset(0f, (size.height - h) / 2f)
                drawRoundRect(inactive, top, Size(size.width, h), CornerRadius(3.dp.toPx()))
                if (progress > 0f) {
                    val w = size.width * progress
                    drawRoundRect(accent, top, Size(w, h), CornerRadius(minOf(w / 2f, 3.dp.toPx())))
                    drawRoundRect(lerp(accent, NothingWhite, .22f), top + Offset(0f, 1.dp.toPx()), Size(w, h * .22f), CornerRadius(2.dp.toPx()))
                }
            }
            ProgressBarStyle.RADIAL -> radial(progress, segments, positionMs, amplitudes, inactive, accent, intensity, reactionMode, paint)
            ProgressBarStyle.EQUALIZER, ProgressBarStyle.WAVEFORM -> {
                val equalizer = style == ProgressBarStyle.EQUALIZER
                // Make each dot physically legible, including the small style-picker tiles.
                val count = minOf(ProgressSignal.COUNT, (size.width / 4.5.dp.toPx()).toInt().coerceAtLeast(1))
                val spacing = size.width / count
                val width = minOf(spacing * .70f, 4.8.dp.toPx())
                val baseline = if (equalizer) size.height * .91f else size.height / 2f
                val playedCount = (progress * count).roundToInt().coerceIn(0, count)
                repeat(count) { index ->
                    val amp = ProgressSignal.adjustIntensity(ProgressSignal.levelAt(reactionMode, amplitudes, index, count, playedCount), intensity)
                    val x = spacing * (index + .5f)
                    val h = maxOf(width, size.height * (.10f + amp * .78f))
                    val centerY = if (equalizer) baseline - h / 2f else baseline
                    val active = index < playedCount
                    val color = if (active) accent else inactive
                    drawSegment(x, centerY, width, h, color, segments, equalizer, amp)
                }
                val markerX = (size.width * progress).coerceIn(1.dp.toPx().coerceAtMost(size.width / 2), size.width - 1.dp.toPx().coerceAtMost(size.width / 2))
                drawLine(NothingSurface, Offset(markerX, size.height * .06f), Offset(markerX, size.height * .94f), 5.dp.toPx(), StrokeCap.Round)
                drawLine(NothingWhite, Offset(markerX, size.height * .06f), Offset(markerX, size.height * .94f), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawSegment(x: Float, y: Float, width: Float, height: Float, color: Color, style: ProgressSegmentStyle, equalizer: Boolean, intensity: Float) {
    if (width <= 0f) return
    when (style) {
        ProgressSegmentStyle.FULL -> {
            val top = Offset(x - width / 2f, y - height / 2f)
            drawRoundRect(color, top, Size(width, height), CornerRadius(width / 2f))
            drawRoundRect(lerp(color, NothingWhite, .29f), top + Offset(width * .18f, width * .18f), Size(width * .23f, (height - width * .36f).coerceAtLeast(0f)), CornerRadius(width / 3f))
        }
        ProgressSegmentStyle.DOT, ProgressSegmentStyle.SQUARE -> {
            val pitch = width * 1.40f
            val rows = ((height - width) / if (equalizer) pitch else pitch * 2f).coerceAtLeast(0f)
            val maxRow = ceil(rows).toInt()
            val first = if (equalizer) 0 else -maxRow
            for (row in first..maxRow) {
                val distance = kotlin.math.abs(row)
                // Partial edge beads change size continuously rather than jumping a full row.
                val fill = (rows - distance + 1f).coerceIn(0f, 1f)
                if (fill <= .01f) continue
                val cy = if (equalizer) y + height / 2f - width / 2f - row * pitch else y + row * pitch
                val edge = distance / (rows + 1f)
                val tint = lerp(color, NothingWhite, (.015f + .075f * intensity) * (1f - edge * .6f))
                drawBead(Offset(x, cy), width * (.76f + intensity * .24f) * fill, tint, style)
            }
        }
    }
}

private fun DrawScope.drawBead(center: Offset, width: Float, color: Color, style: ProgressSegmentStyle) {
    val shadow = lerp(color, NothingSurface, .62f)
    val shine = lerp(color, NothingWhite, .24f)
    val radius = width / 2f
    if (style == ProgressSegmentStyle.DOT) {
        drawCircle(shadow, radius, center + Offset(0f, width * .12f))
        drawCircle(color, radius * .90f, center)
        drawCircle(shine, radius * .34f, center - Offset(radius * .24f, radius * .27f))
    } else {
        val top = center - Offset(radius, radius)
        drawRoundRect(shadow, top + Offset(0f, width * .12f), Size(width, width), CornerRadius(width * .15f))
        drawRoundRect(color, top, Size(width * .92f, width * .92f), CornerRadius(width * .15f))
        drawRoundRect(shine, top + Offset(width * .12f, width * .12f), Size(width * .68f, width * .18f), CornerRadius(width * .08f))
    }
}

private fun DrawScope.radial(progress: Float, segments: ProgressSegmentStyle, positionMs: Long, amplitudes: FloatArray, inactive: Color, accent: Color, intensity: Float, reactionMode: ProgressReactionMode, paint: android.graphics.Paint) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = size.minDimension * .245f
    val rim = size.minDimension * .465f
    val count = minOf(ProgressSignal.COUNT, (radius * 6.28f / 3.5.dp.toPx()).toInt().coerceAtLeast(8))
    val width = minOf(4.6.dp.toPx(), radius * 6.28f / count * .65f)
    drawCircle(NothingSurface, radius * .86f, center)
    drawCircle(inactive, radius * .86f, center, style = Stroke(width = 1.dp.toPx()))
    drawCircle(inactive.copy(alpha = .45f), rim, center, style = Stroke(width = 1.dp.toPx()))
    val playedCount = (progress * count).roundToInt().coerceIn(0, count)
    repeat(count) { i ->
        val angle = i.toFloat() / count * (2f * Math.PI.toFloat()) - Math.PI.toFloat() / 2f
        val unit = Offset(cos(angle), sin(angle))
        val amp = ProgressSignal.adjustIntensity(ProgressSignal.levelAt(reactionMode, amplitudes, i, count, playedCount), intensity)
        val length = (rim - radius - width) * (.18f + amp * .82f)
        val start = center + unit * radius
        val end = center + unit * (radius + length)
        val color = if (i < playedCount) accent else inactive
        if (segments == ProgressSegmentStyle.FULL) {
            drawLine(lerp(color, NothingSurface, .62f), start, end, width, StrokeCap.Round)
            drawLine(color, start, end, width * .80f, StrokeCap.Round)
            drawCircle(lerp(color, NothingWhite, .20f), width * .24f, end)
        } else {
            val pitch = width * 1.40f
            val rows = length / pitch
            val pieces = ceil(rows).toInt() + 1
            repeat(pieces) { piece ->
                val fill = (rows - piece + 1f).coerceIn(0f, 1f)
                if (fill > .01f) drawBead(start + unit * (piece * pitch), width * (.76f + amp * .24f) * fill, color, segments)
            }
        }
    }
    val markerAngle = progress * (2f * Math.PI.toFloat()) - Math.PI.toFloat() / 2f
    drawCircle(NothingWhite, minOf(3.5.dp.toPx(), size.minDimension * .032f), center + Offset(cos(markerAngle), sin(markerAngle)) * rim)
    // The tiny preset tiles are intentionally icon-like, not illegible clocks.
    if (size.minDimension >= 96.dp.toPx()) {
        paint.textSize = minOf(20.dp.toPx(), radius * .46f)
        paint.color = NothingWhite.toArgb()
        drawContext.canvas.nativeCanvas.drawText(formatDuration(positionMs), center.x, center.y + paint.textSize * .10f, paint)
        paint.textSize = minOf(11.dp.toPx(), radius * .27f)
        paint.color = NothingGray.toArgb()
        drawContext.canvas.nativeCanvas.drawText("${(progress * 100).toInt()}%", center.x, center.y + radius * .40f, paint)
    }
}
