package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.components.SectionCard
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    ScreenChrome("EQUALIZER.", "Shape the sound of every local track", onBack) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("PLAYER EQ", style = MaterialTheme.typography.titleLarge); Text("Applies to Nothing Player playback", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Switch(checked = settings.enabled, onCheckedChange = viewModel::setEnabled)
            }
        }
        SectionCard {
            Text("PRESETS", style = MaterialTheme.typography.labelLarge)
        EqualizerPreset.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { preset ->
                    FilterChip(selected = settings.preset == preset, onClick = { viewModel.setPreset(preset) }, label = { Text(preset.name) })
                }
            }
        }
        }
        SectionCard {
            Text("FREQUENCY RESPONSE", style = MaterialTheme.typography.labelLarge)
            Canvas(Modifier.fillMaxWidth().height(132.dp)) {
                val values = settings.gains
                val step = if (values.size > 1) size.width / (values.size - 1) else size.width
                val path = Path()
                values.forEachIndexed { index, gain ->
                    val x = index * step
                    val y = size.height / 2f - gain * size.height * 0.34f
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawLine(Color(0xFF484848), androidx.compose.ui.geometry.Offset(0f, size.height / 2f), androidx.compose.ui.geometry.Offset(size.width, size.height / 2f), 1f)
                drawPath(path, color = dev.noloquideus.nothingplayer.ui.theme.NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f, cap = StrokeCap.Round))
                values.forEachIndexed { index, gain ->
                    drawCircle(dev.noloquideus.nothingplayer.ui.theme.NothingRed, radius = 5f, center = androidx.compose.ui.geometry.Offset(index * step, size.height / 2f - gain * size.height * 0.34f))
                }
            }
        }
        SectionCard {
            Text("BANDS", style = MaterialTheme.typography.labelLarge)
        settings.gains.forEachIndexed { index, gain ->
            Column {
                Text(listOf("60 Hz", "250 Hz", "1 kHz", "4 kHz", "12 kHz")[index], color = MaterialTheme.colorScheme.onBackground)
                Slider(value = gain, onValueChange = { viewModel.setGain(index, it) }, valueRange = -1f..1f)
            }
        }
        }
    }
    }
    }
}
