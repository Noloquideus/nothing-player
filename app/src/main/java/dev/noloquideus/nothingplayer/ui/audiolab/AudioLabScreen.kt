package dev.noloquideus.nothingplayer.ui.audiolab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface

@Composable
fun AudioLabScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val metrics by viewModel.signalMetrics.collectAsStateWithLifecycle()

    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome("AUDIO LAB", "SIGNAL MONITOR", onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SignalMonitorCard(metrics)
                Spacer(Modifier.padding(bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun SignalMonitorCard(metrics: AudioSignalMetrics) {
    val active = metrics.available
    Surface(
        Modifier.fillMaxWidth(),
        color = NothingSurface,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Signal monitor", color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    if (active) "LIVE" else "WAITING",
                    color = if (active) Color(0xFF3FC98A) else Color.Gray,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            SignalMeter("L", metrics.leftPeakDbfs, active)
            SignalMeter("R", metrics.rightPeakDbfs, active)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("−60 dBFS", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                Text("−12", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                Text("0", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonitorMetric("Momentary", metrics.momentaryLufs.formatLufs(active), "LUFS")
                MonitorMetric("Short-term", metrics.shortTermLufs.formatLufs(active), "LUFS")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonitorMetric("True peak", if (active) metrics.truePeakDbtp.formatDb() else "--", "dBTP")
                MonitorMetric("Gain reduction", if (active) "${"%.1f".format(metrics.gainReductionDb)}" else "--", "dB")
            }
            Text(
                if (!active) "○ Waiting for an active audio stream" else if (metrics.clipping) "● Clipping detected" else "○ No clipping",
                color = if (metrics.clipping) NothingRed else Color(0xFF3FC98A),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun SignalMeter(label: String, levelDb: Float, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            val filled = if (active) (((levelDb + 60f) / 60f) * 24f).toInt().coerceIn(0, 24) else 0
            repeat(24) { index ->
                Box(
                    Modifier.weight(1f).padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        Modifier.fillMaxWidth(),
                        color = when {
                            index >= filled -> Color(0xFF2A2A2A)
                            index < 16 -> Color(0xFF3FC98A)
                            index < 20 -> Color(0xFFE9B63F)
                            else -> NothingRed
                        },
                        shape = RoundedCornerShape(2.dp),
                    ) { Spacer(Modifier.padding(vertical = 4.dp)) }
                }
            }
        }
        Text(if (active) levelDb.formatDb() else "--", color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RowScope.MonitorMetric(label: String, value: String, unit: String) {
    Column(Modifier.weight(1f)) {
        Text(label, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(unit, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
    }
}

private fun Float.formatDb(): String = "${"%.1f".format(this)}"
private fun Float?.formatLufs(available: Boolean): String = if (available && this != null) "${"%.1f".format(this)}" else "--"
