package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import kotlin.math.max

@Composable
fun WaveformSeekBar(
    trackKey: String?,
    positionMs: Long,
    durationMs: Long,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp,
    showBackground: Boolean = true,
    showMarker: Boolean = true,
    onSeekFinished: (Long) -> Unit,
) {
    val duration = durationMs.coerceAtLeast(1L)
    val bars = remember(trackKey) { waveformFor(trackKey, 72) }
    var dragFraction by remember(trackKey) { mutableFloatStateOf(Float.NaN) }
    val progress = if (dragFraction.isNaN()) {
        (positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        dragFraction
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(trackKey, duration, enabled) {
                if (enabled) detectTapGestures { offset ->
                    onSeekFinished((fractionAt(offset.x, size.width) * duration).toLong())
                }
            }
            .pointerInput(trackKey, duration, enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { offset -> dragFraction = fractionAt(offset.x, size.width) },
                    onDragCancel = { dragFraction = Float.NaN },
                    onDragEnd = {
                        val target = (dragFraction.takeUnless(Float::isNaN) ?: progress) * duration
                        dragFraction = Float.NaN
                        onSeekFinished(target.toLong().coerceIn(0L, duration))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        dragFraction = fractionAt(change.position.x, size.width)
                    },
                )
            },
    ) {
        val background = NothingSurface
        if (showBackground) drawRoundRect(background, cornerRadius = CornerRadius(14.dp.toPx()))
        val centerY = size.height / 2f
        val spacing = size.width / bars.size
        val barWidth = max(2.dp.toPx(), spacing * 0.34f)
        val activeBars = progress * bars.size
        bars.forEachIndexed { index, amplitude ->
            val x = spacing * index + spacing / 2f
            val halfHeight = (size.height * (0.12f + amplitude * 0.38f)).coerceAtLeast(3.dp.toPx())
            val color = if (index + 0.5f <= activeBars) NothingRed else NothingDarkGray
            drawRoundRect(
                color = color,
                topLeft = Offset(x - barWidth / 2f, centerY - halfHeight),
                size = Size(barWidth, halfHeight * 2f),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
        if (showMarker) {
            val markerX = size.width * progress
            drawRoundRect(
                color = NothingWhite,
                topLeft = Offset(markerX - 2.dp.toPx(), centerY - size.height * 0.43f),
                size = Size(4.dp.toPx(), size.height * 0.86f),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

private fun fractionAt(x: Float, width: Int): Float =
    (x / width.coerceAtLeast(1)).coerceIn(0f, 1f)

private fun waveformFor(trackKey: String?, count: Int): List<Float> {
    var seed = (trackKey ?: "empty").hashCode().toLong() xor -7046029254386353131L
    return List(count) {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        val noise = ((seed ushr 33) and 0xFFFF).toFloat() / 0xFFFF
        val envelope = 0.55f + 0.45f * kotlin.math.sin(it * 0.31f + 0.8f).toFloat().absoluteValue
        (0.18f + noise * 0.82f) * envelope
    }
}

private val Float.absoluteValue: Float
    get() = if (this < 0f) -this else this
