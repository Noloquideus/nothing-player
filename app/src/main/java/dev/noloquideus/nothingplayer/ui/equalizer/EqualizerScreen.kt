package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("EQUALIZER.", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("PLAYER EQ", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            Switch(checked = settings.enabled, onCheckedChange = viewModel::setEnabled)
        }
        EqualizerPreset.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { preset ->
                    FilterChip(selected = settings.preset == preset, onClick = { viewModel.setPreset(preset) }, label = { Text(preset.name) })
                }
            }
        }
        settings.gains.forEachIndexed { index, gain ->
            Column {
                Text(listOf("60 Hz", "250 Hz", "1 kHz", "4 kHz", "12 kHz")[index], color = MaterialTheme.colorScheme.onBackground)
                Slider(value = gain, onValueChange = { viewModel.setGain(index, it) }, valueRange = -1f..1f)
            }
        }
        Text("Only Nothing Player playback is affected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }
}
