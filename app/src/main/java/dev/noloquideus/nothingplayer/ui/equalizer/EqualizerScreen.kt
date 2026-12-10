package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("EQUALIZER", "10-band · Player audio", onBack) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (settings.enabled) "Enabled" else "Disabled", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = settings.enabled, onCheckedChange = viewModel::setEnabled)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Parametric mode", style = MaterialTheme.typography.titleMedium)
                        Text("10 peaking bands via DynamicsProcessing", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = settings.parametric, onCheckedChange = viewModel::setParametric)
                }
                EqualizerPreset.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { preset ->
                            val selected = settings.preset == preset
                            Surface(
                                onClick = { viewModel.setPreset(preset) },
                                modifier = Modifier.weight(1f).height(38.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) NothingRed else NothingSurfaceHigh,
                            ) {
                                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                    Text(preset.name.lowercase().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                }
                            }
                        }
                    }
                }
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(20.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(160.dp).padding(20.dp)) {
                        val values = settings.gains
                        repeat(4) { row ->
                            val y = size.height * row / 3f
                            drawLine(Color(0xFF353535), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                        if (values.isNotEmpty()) {
                            val step = if (values.size > 1) size.width / (values.size - 1) else size.width
                            val path = Path()
                            values.forEachIndexed { index, gain ->
                                val point = Offset(index * step, size.height / 2f - gain * size.height * .38f)
                                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                            }
                            drawPath(path, NothingRed, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                            values.forEachIndexed { index, gain ->
                                drawCircle(NothingRed, radius = 5.dp.toPx(), center = Offset(index * step, size.height / 2f - gain * size.height * .38f))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    settings.gains.forEachIndexed { index, gain ->
                        VerticalBand(
                            value = gain,
                            label = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k").getOrElse(index) { "$index" },
                            onChange = { viewModel.setGain(index, it) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Button(onClick = { viewModel.setPreset(EqualizerPreset.FLAT) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("RESET TO FLAT")
                }
            }
        }
    }
}

@Composable
private fun VerticalBand(value: Float, label: String, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    var draft by remember(label) { mutableFloatStateOf(value) }
    var dragging by remember(label) { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) draft = value }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${if (draft >= 0f) "+" else ""}${(draft * 12).toInt()}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
        Canvas(
            Modifier.fillMaxWidth().height(180.dp)
                .pointerInput(label) {
                    detectTapGestures { point -> onChange((1f - 2f * point.y / size.height).coerceIn(-1f, 1f)) }
                }
                .pointerInput(label) {
                    detectDragGestures(
                        onDragStart = { point -> dragging = true; draft = (1f - 2f * point.y / size.height).coerceIn(-1f, 1f) },
                        onDragEnd = { onChange(draft); dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        change.consume()
                        draft = (1f - 2f * change.position.y / size.height).coerceIn(-1f, 1f)
                    }
                },
        ) {
            val x = size.width / 2f
            val thumbY = (1f - draft) * size.height / 2f
            drawLine(Color(0xFF353535), Offset(x, 0f), Offset(x, size.height), 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(NothingRed, Offset(x, thumbY), Offset(x, size.height), 6.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(NothingRed, radius = 10.dp.toPx(), center = Offset(x, thumbY))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
