package dev.noloquideus.nothingplayer.ui.audiolab

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun AudioLabScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val inputMetrics by viewModel.inputSignalMetrics.collectAsStateWithLifecycle()
    val metrics by viewModel.signalMetrics.collectAsStateWithLifecycle()
    val peakHistory = remember { mutableStateListOf<Float>() }
    var clippingCount by remember { mutableIntStateOf(0) }
    var clippingPreviously by remember { mutableStateOf(false) }
    LaunchedEffect(metrics.available, metrics.leftPeakDbfs, metrics.rightPeakDbfs, metrics.clipping) {
        if (metrics.available) {
            peakHistory.add(maxOf(metrics.leftPeakDbfs, metrics.rightPeakDbfs))
            while (peakHistory.size > 60) peakHistory.removeAt(0)
            if (metrics.clipping && !clippingPreviously) clippingCount++
            clippingPreviously = metrics.clipping
        }
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("AUDIO LAB"), tr("SIGNAL MONITOR"), onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SignalMonitorCard(tr("Input"), inputMetrics, emptyList(), 0, showHistory = false) {}
                SignalMonitorCard(tr("Output"), metrics, peakHistory, clippingCount) {
                    peakHistory.clear()
                    clippingCount = 0
                    clippingPreviously = false
                }
                if (metrics.excludesSystemPostEffect) {
                    Text(
                        tr("Media3 PCM does not include the Android AudioFX system post-effect"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(Modifier.padding(bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun SignalMonitorCard(title: String, metrics: AudioSignalMetrics, peakHistory: List<Float>, clippingCount: Int, showHistory: Boolean = true, onReset: () -> Unit) {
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
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                Text(
                    if (!active) tr("WAITING") else if (metrics.incomplete) tr("INCOMPLETE") else tr("LIVE"),
                    color = if (active && !metrics.incomplete) Color(0xFF3FC98A) else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            SignalMeter("L", metrics.leftPeakDbfs, active)
            SignalMeter("R", metrics.rightPeakDbfs, active)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("−60 dBFS", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text("−12", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text("0", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonitorMetric(tr("Momentary"), metrics.momentaryLufs.formatLufs(active), "LUFS")
                MonitorMetric(tr("Short-term"), metrics.shortTermLufs.formatLufs(active), "LUFS")
            }
            val gainReduction = visualEnvelope(MotionEffect.STUDIO_COMPRESSOR, listOf(metrics.gainReductionDb.takeIf { active && it.isFinite() } ?: 0f), riseMillis = 25, fallMillis = 150, epsilon = .05f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonitorMetric(tr("True peak"), if (active && metrics.truePeakDbtp.isFinite()) metrics.truePeakDbtp.formatDb() else "--", "dBTP")
                MonitorMetric(tr("Gain reduction"), if (active && metrics.gainReductionDb.isFinite()) "${"%.1f".format(gainReduction.value[0])}" else "--", "dB")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonitorMetric(tr("Integrated"), metrics.integratedLufs.formatLufs(active), "LUFS")
                MonitorMetric(tr("Clip count"), if (active) clippingCount.toString() else "--", "events")
            }
            if (showHistory) {
                Text(tr("Peak history · last 60 samples"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                PeakHistoryGraph(peakHistory, Modifier.fillMaxWidth().height(64.dp))
                Surface(onClick = onReset, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                    Text(tr("Reset statistics"), Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(
                if (!active) tr("○ Waiting for an active audio stream") else if (metrics.clipping) tr("● Clipping detected") else tr("○ No clipping"),
                color = if (metrics.clipping) MaterialTheme.colorScheme.error else Color(0xFF3FC98A),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun PeakHistoryGraph(values: List<Float>, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier) {
        repeat(3) { row ->
            val y = size.height * row / 2f
            drawLine(scheme.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        if (values.size > 1) {
            val path = Path()
            values.forEachIndexed { index, value ->
                val x = index.toFloat() / values.lastIndex.coerceAtLeast(1) * size.width
                val y = (-value.coerceIn(-60f, 0f) / 60f) * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, NothingRed, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun SignalMeter(label: String, levelDb: Float, active: Boolean) {
    val level = if (active && levelDb.isFinite()) ((levelDb + 60f) / 60f).coerceIn(0f, 1f) else 0f
    val displayed = visualEnvelope(MotionEffect.STUDIO_METER, listOf(level), riseMillis = 18, fallMillis = 140)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            val filled = if (active) (displayed.value[0] * 24f).toInt().coerceIn(0, 24) else 0
            repeat(24) { index ->
                Box(
                    Modifier.weight(1f).padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        Modifier.fillMaxWidth(),
                        color = when {
                            index >= filled -> MaterialTheme.colorScheme.outlineVariant
                            index < 16 -> Color(0xFF3FC98A)
                            index < 20 -> Color(0xFFE9B63F)
                            else -> MaterialTheme.colorScheme.error
                        },
                        shape = RoundedCornerShape(2.dp),
                    ) { Spacer(Modifier.padding(vertical = 4.dp)) }
                }
            }
        }
        Text(if (active) levelDb.formatDb() else "--", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RowScope.MonitorMetric(label: String, value: String, unit: String) {
    Column(Modifier.weight(1f)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(unit, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

private fun Float.formatDb(): String = "${"%.1f".format(this)}"
private fun Float?.formatLufs(available: Boolean): String = if (available && this != null) "${"%.1f".format(this)}" else "--"
