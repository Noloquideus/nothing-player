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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
