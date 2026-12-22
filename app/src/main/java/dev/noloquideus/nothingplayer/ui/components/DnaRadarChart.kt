package dev.noloquideus.nothingplayer.ui.components

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Shared Nothing-style six-axis Audio DNA radar. */
@Composable
fun DnaRadarChart(
    values: List<Pair<String, Int>>,
    secondaryValues: List<Pair<String, Int>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val axes = values.take(6)
    if (axes.isEmpty()) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadarPlot(axes.map { it.second }, secondaryValues.take(6).map { it.second }, Modifier.weight(1.05f).fillMaxHeight())
        Column(Modifier.weight(.95f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            axes.forEachIndexed { index, (label, value) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    androidx.compose.material3.Text(label, color = NothingWhite, fontSize = 11.sp)
                    val second = secondaryValues.getOrNull(index)?.second
                    androidx.compose.material3.Text(if (second == null) "$value%" else "$value% / $second%", color = if (second == null) NothingWhite else NothingRed, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun RadarPlot(primary: List<Int>, secondary: List<Int>, modifier: Modifier) {
    val primaryMotion = visualEnvelope(MotionEffect.STUDIO_DNA, primary.map { it / 100f })
    val secondaryMotion = visualEnvelope(MotionEffect.STUDIO_DNA, secondary.map { it / 100f })
    Canvas(modifier.padding(2.dp)) {
        val sides = 6
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width, size.height) * .43f
        fun point(index: Int, normalized: Float): Offset {
            val angle = -PI / 2 + index * 2 * PI / sides
            return Offset(center.x + (radius * normalized.coerceIn(0f, 1f) * cos(angle)).toFloat(), center.y + (radius * normalized.coerceIn(0f, 1f) * sin(angle)).toFloat())
        }
        fun polygon(values: List<Float>): Path {
            val path = Path()
            repeat(sides) { index ->
                val p = point(index, values.getOrElse(index) { 0f })
                if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            return path
        }
        for (ring in 1..4) {
            val path = Path()
            repeat(sides) { index ->
                val p = point(index, ring / 4f)
                if (index == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, NothingDarkGray, style = Stroke(1.dp.toPx()))
        }
        repeat(sides) { index -> drawLine(NothingDarkGray, center, point(index, 1f), 1.dp.toPx()) }
        if (secondary.isNotEmpty()) {
            val path = polygon(secondaryMotion.value)
            drawPath(path, Color.LightGray.copy(alpha = .10f))
            drawPath(path, Color.LightGray.copy(alpha = .65f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        }
        val path = polygon(primaryMotion.value)
        drawPath(path, NothingRed.copy(alpha = .22f))
        drawPath(path, NothingRed, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}
