package dev.noloquideus.nothingplayer.ui.dsp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface


@Composable
fun DspPerformanceScreen(onBack: () -> Unit) {
    val snapshot by DspPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    val stable = snapshot.live && snapshot.budgetUsage < 0.5f && snapshot.processingMs <= snapshot.budgetMs
    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome("DSP PERFORMANCE", "Realtime budget", onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Interactive model of PCM budget", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(if (stable) "STABLE" else if (snapshot.live) "LOAD" else "WAITING", color = if (stable) Color(0xFF3FC98A) else NothingRed, style = MaterialTheme.typography.labelSmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PerfChip("Sample rate", if (snapshot.live) sampleRateLabel(snapshot.sampleRate) else "--", Modifier.weight(1f))
                            PerfChip("Frames / block", if (snapshot.live) snapshot.framesPerBlock.toString() else "--", Modifier.weight(1f))
                        }
                        Text("Estimated realtime budget usage", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                        Text("${"%.1f".format(snapshot.budgetUsage * 100f)}%", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                        Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0xFF2A2A2A), RoundedCornerShape(8.dp))) {
                            Box(
                                Modifier.fillMaxWidth(snapshot.budgetUsage.coerceIn(0f, 1f)).height(8.dp)
                                    .background(if (snapshot.budgetUsage < 0.5f) Color(0xFF3FC98A) else NothingRed, RoundedCornerShape(8.dp)),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PerfChip("Block duration", if (snapshot.live) "${"%.2f".format(snapshot.budgetMs)} ms" else "--", Modifier.weight(1f))
                            PerfChip("Processing time", if (snapshot.live) "${"%.2f".format(snapshot.processingMs)} ms" else "--", Modifier.weight(1f))
                        }
                    }
                }
                Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Recommended diagnostics", color = Color.White, fontWeight = FontWeight.Bold)
                        PerfRow("P50 / P95 / P99 processing time", if (snapshot.live) "${"%.2f".format(snapshot.p50Ms)} / ${"%.2f".format(snapshot.p95Ms)} / ${"%.2f".format(snapshot.p99Ms)} ms" else "--")
                        PerfRow("Maximum processing time", if (snapshot.live) "${"%.2f".format(snapshot.maxProcessingMs)} ms" else "--")
                        PerfRow("Audio underruns", snapshot.underruns.toString())
                        PerfRow("Allocations per second", snapshot.allocationsPerSecond.toString())
                        PerfRow("DSP preparation time", "${"%.2f".format(snapshot.prepareMs)} ms")
                        PerfRow("JNI processing time", "${"%.2f".format(snapshot.jniMs)} ms")
                        PerfRow("Active filters", snapshot.activeFilters.toString())
                        PerfRow("PCM FIFO occupancy", snapshot.fifoOccupancy.toString())
                    }
                }
            }
        }
    }
}


private fun sampleRateLabel(sampleRate: Int): String {
    val khz = sampleRate / 1000f
    return if (sampleRate % 1000 == 0) "${sampleRate / 1000} kHz" else "${"%.1f".format(khz)} kHz"
}


@Composable
private fun PerfChip(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(Color(0xFF111111), RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(label, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}


@Composable
private fun PerfRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.bodySmall)
    }
}
