package dev.noloquideus.nothingplayer.ui.queue

import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private val SurfaceBlack get() = NothingBlack
private val TileSurface get() = NothingSurface
private val Muted get() = NothingGray
private val Grid get() = NothingDarkGray
private val Labels = listOf(trNow("Energy"), trNow("Bass"), trNow("Brightness"), trNow("Atmosphere"), trNow("Dynamics"), trNow("Rhythm"))

@Composable
fun CustomDnaQueueScreen(
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onBuilt: () -> Unit = onBack,
) {
    val values = remember { mutableStateListOf(58, 52, 48, 55, 62, 50) }
    var bpm by remember { mutableFloatStateOf(120f) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(tr("Custom DNA"), color = NothingWhite, style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            DnaEditorCard(values)
        }
        item {
            ParameterSliders(values = values, bpm = bpm, onBpmChange = { bpm = it })
        }
        item {
            Button(
                onClick = {
                    playerViewModel.startCustomDnaQueue(values.toList(), bpm.roundToInt())
                    onBuilt()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
            ) {
                Text(tr("BUILD DNA QUEUE"), color = NothingWhite, fontSize = 12.sp, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun DnaEditorCard(values: MutableList<Int>) {
    Column(
        modifier = Modifier.fillMaxWidth().background(TileSurface, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(12.dp),
    ) {
        Text(tr("DRAG THE VERTICES"), color = NothingRed, fontSize = 11.sp, letterSpacing = 1.2.sp)
        Text(tr("Move a vertex to change one characteristic"), color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 3.dp))
        Spacer(Modifier.height(6.dp))
        InteractiveDnaChart(values, Modifier.fillMaxWidth().height(330.dp))
    }
}

@Composable
private fun InteractiveDnaChart(values: MutableList<Int>, modifier: Modifier) {
    Canvas(
        modifier = modifier.pointerInput(values.toList()) {
            detectDragGestures { change, _ ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val dx = change.position.x - center.x
                val dy = change.position.y - center.y
                val distance = sqrt(dx * dx + dy * dy)
                if (distance < minOf(size.width, size.height) * 0.48f) {
                    var angle = atan2(dy, dx) + (PI / 2.0).toFloat()
                    if (angle < 0f) angle += (2 * PI).toFloat()
                    val axis = ((angle / ((2 * PI) / 6f)).roundToInt()) % 6
                    values[axis] = ((distance / (minOf(size.width, size.height) * 0.39f)) * 100f).roundToInt().coerceIn(0, 100)
                }
            }
        },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.37f
        fun point(axis: Int, scale: Float): Offset {
            val angle = -PI / 2.0 + axis * (2.0 * PI / 6.0)
            return Offset(
                center.x + cos(angle).toFloat() * radius * scale,
                center.y + sin(angle).toFloat() * radius * scale,
            )
        }
        fun polygon(scaleFor: (Int) -> Float): Path = Path().apply {
            repeat(6) { axis ->
                val p = point(axis, scaleFor(axis))
                if (axis == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }

        repeat(4) { ring ->
            val scale = (ring + 1) / 4f
            drawPath(polygon { scale }, color = Grid, style = Stroke(width = 1.5f))
        }
        repeat(6) { axis ->
            drawLine(Grid, center, point(axis, 1f), strokeWidth = 1.5f)
        }
        drawPath(
            polygon { values[it] / 100f },
            color = NothingRed.copy(alpha = 0.28f),
        )
        drawPath(polygon { values[it] / 100f }, color = NothingRed, style = Stroke(width = 3f))
        repeat(6) { axis ->
            val p = point(axis, values[axis] / 100f)
            drawCircle(NothingRed, radius = 7f, center = p)
            drawCircle(Color.White, radius = 2.5f, center = p)
            val label = point(axis, 1.22f)
        }
    }
}

@Composable
private fun ParameterSliders(values: MutableList<Int>, bpm: Float, onBpmChange: (Float) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(TileSurface, androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(tr("PARAMETERS"), color = NothingWhite, fontSize = 13.sp)
        Labels.forEachIndexed { index, label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Muted, fontSize = 10.sp, modifier = Modifier.width(82.dp))
                Slider(
                    value = values[index].toFloat(),
                    onValueChange = { values[index] = it.roundToInt() },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                )
                Text(values[index].toString(), color = NothingWhite, fontSize = 10.sp, modifier = Modifier.width(28.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("BPM", color = Muted, fontSize = 10.sp, modifier = Modifier.width(82.dp))
            Slider(value = bpm, onValueChange = onBpmChange, valueRange = 60f..200f, modifier = Modifier.weight(1f))
            Text(bpm.roundToInt().toString(), color = NothingWhite, fontSize = 10.sp, modifier = Modifier.width(28.dp))
        }
    }
}
