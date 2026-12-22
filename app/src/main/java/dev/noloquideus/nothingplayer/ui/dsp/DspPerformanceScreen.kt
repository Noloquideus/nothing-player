package dev.noloquideus.nothingplayer.ui.dsp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr


@Composable
fun DspPerformanceScreen(onBack: () -> Unit) {
    val snapshot by DspPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    val live = snapshot.live
    val stable = live && snapshot.stable
    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("DSP PERFORMANCE"), tr("Realtime budget"), onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Realtime CPU budget"), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text(if (!live) tr("WAITING") else if (stable) tr("LIVE · STABLE") else tr("LIVE · LOAD"), color = if (stable) Color(0xFF3FC98A) else if (live) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(if (live) "${"%.1f".format(snapshot.budgetUsage * 100f)}%" else "--", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall)
                        BudgetChart(snapshot.history, Modifier.fillMaxWidth().height(120.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PerfChip("P50", if (live) "${"%.2f".format(snapshot.p50Ms)} ms" else "--", Modifier.weight(1f))
                            PerfChip("P95", if (live) "${"%.2f".format(snapshot.p95Ms)} ms" else "--", Modifier.weight(1f))
                            PerfChip("P99", if (live) "${"%.2f".format(snapshot.p99Ms)} ms" else "--", Modifier.weight(1f))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfChip(tr("DSP deadline misses"), snapshot.deadlineMisses.toString(), Modifier.weight(1f))
                    PerfChip(tr("Audio underruns"), snapshot.underruns.toString(), Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfChip(tr("Active filters"), snapshot.activeFilters.toString(), Modifier.weight(1f))
                    PerfChip(tr("JNI duration"), if (live) "${"%.2f".format(snapshot.jniMs)} ms" else "--", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PerfChip(tr("DSP latency"), if (live) "${"%.2f".format(snapshot.latencyMs)} ms" else "--", Modifier.weight(1f))
                    PerfChip(tr("Preparation"), "${"%.2f".format(snapshot.prepareMs)} ms", Modifier.weight(1f))
                }
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PerfRow(tr("Sample rate"), if (live) sampleRateLabel(snapshot.sampleRate) else "--")
                        PerfRow(tr("Frames / block"), if (live) snapshot.framesPerBlock.toString() else "--")
                        PerfRow(tr("Engine processing time"), if (live) "${"%.2f".format(snapshot.processingMs)} ms" else "--")
                        PerfRow(tr("Tracked buffer allocations/sec"), snapshot.allocationsPerSecond.toString())
                        PerfRow(tr("Buffered frames / capacity"), "${snapshot.fifoOccupancy} / ${snapshot.fifoCapacity}")
                    }
                }
            }
        }
    }
}


@Composable
private fun BudgetChart(history: FloatArray, modifier: Modifier) {
    Canvas(modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(8.dp)) {
        val limitY = size.height * 0.2f
        drawLine(Color(0x66FF3B30), Offset(0f, limitY), Offset(size.width, limitY), strokeWidth = 2f)
        if (history.size < 2) return@Canvas
        val path = Path()
        history.forEachIndexed { index, value ->
            val x = size.width * index / (history.size - 1).coerceAtLeast(1)
            val y = size.height * (1f - value.coerceIn(0f, 1.2f) / 1.2f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Color(0xFF3FC98A), style = Stroke(width = 4f, cap = StrokeCap.Round))
    }
}


private fun sampleRateLabel(sampleRate: Int): String {
    val khz = sampleRate / 1000f
    return if (sampleRate % 1000 == 0) "${sampleRate / 1000} kHz" else "${"%.1f".format(khz)} kHz"
}


@Composable
private fun PerfChip(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    }
}


@Composable
private fun PerfRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
    }
}
