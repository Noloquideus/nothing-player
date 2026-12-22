package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.playback.SmartGainMode
import dev.noloquideus.nothingplayer.playback.SmartGainResult
import dev.noloquideus.nothingplayer.playback.SmartGainSettings
import dev.noloquideus.nothingplayer.playback.SmartGainSource
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.components.SectionCard
import java.util.Locale

@Composable
fun SmartGainScreen(playback: PlaybackConnection, onBack: () -> Unit) {
    val settings by playback.smartGainPreferences.settings.collectAsStateWithLifecycle()
    val result by playback.smartGainResult.collectAsStateWithLifecycle()
    var targetPreview by remember(settings.targetLufs) { mutableFloatStateOf(settings.targetLufs) }
    val state by playback.state.collectAsStateWithLifecycle()
    val tracks by playback.queueTracks.collectAsStateWithLifecycle()
    val current = tracks.firstOrNull { it.uri == state.currentMediaId }
    ScreenChrome(title = "Smart Gain", onBack = onBack, headerAtStart = true) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("PLAYBACK LOUDNESS"), style = MaterialTheme.typography.labelLarge)
                    Text(current?.title ?: tr("No local track selected"), style = MaterialTheme.typography.titleLarge)
                    Text(smartGainStatus(result.source), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    GainPreview(result, settings.targetLufs)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        GainMetric(tr("SOURCE"), result.measuredLufs?.let { db(it, "LUFS") } ?: "--")
                        GainMetric(tr("PLANNED GAIN"), db(result.appliedDb, "dB"))
                        GainMetric(tr("PEAK"), result.truePeakDbtp?.let { db(it, "dBTP") } ?: "--")
                    }
                    if (result.headroomDb > 0f) {
                        Text(tr("Estimated DSP headroom") + ": " + db(result.headroomDb, "dB"), style = MaterialTheme.typography.bodySmall)
                    }
                    if (result.appliedDb < result.requestedDb - 0.1f)
                        Text(tr("Gain constrained by peak ceiling, DSP headroom or boost limit"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                }
            }
            SectionCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("NORMALIZATION"), style = MaterialTheme.typography.titleMedium)
                    SmartGainMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.mode == mode,
                            onClick = { playback.setSmartGainSettings(settings.copy(mode = mode)) },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Column(Modifier.padding(vertical = 5.dp)) {
                                    Text(when (mode) {
                                        SmartGainMode.OFF -> tr("Off")
                                        SmartGainMode.TRACK -> tr("Track")
                                        SmartGainMode.ALBUM -> tr("Album / collection")
                                    })
                                    Text(when (mode) {
                                        SmartGainMode.OFF -> tr("Original decoded level")
                                        SmartGainMode.TRACK -> tr("Match each measured track to the target")
                                        SmartGainMode.ALBUM -> tr("Keep relative levels within a fully analyzed collection")
                                    }, style = MaterialTheme.typography.bodySmall)
                                }
                            },
                        )
                    }
                    Text(tr("Target loudness") + ": " + db(targetPreview, "LUFS"), style = MaterialTheme.typography.bodyMedium)
                    Slider(value = targetPreview, onValueChange = { targetPreview = it },
                        onValueChangeFinished = { playback.setSmartGainSettings(settings.copy(targetLufs = targetPreview)) },
                        valueRange = -24f..-10f, steps = 13, enabled = settings.mode != SmartGainMode.OFF)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Automatic DSP headroom"))
                            Text(tr("Reserve level for filter boosts and dynamic effects"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = settings.autoHeadroom, onCheckedChange = { playback.setSmartGainSettings(settings.copy(autoHeadroom = it)) },
                            enabled = settings.mode != SmartGainMode.OFF)
                    }
                    OutlinedButton(onClick = { playback.setSmartGainSettings(SmartGainSettings()) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Reset"))
                    }
                }
            }
            Text(tr("Smart Gain uses measured Audio DNA integrated loudness and true peak. Unmeasured or stale tracks remain unchanged. Album loudness is an energy-weighted estimate from complete track measurements; incomplete collections use track mode. Gain is applied before DSP (maximum +6 dB, estimated peak ceiling -1 dBTP). DSP headroom is an estimate, not a guarantee against transient clipping. Files are never modified."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun GainMetric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun GainPreview(result: SmartGainResult, target: Float) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val measured = result.measuredLufs
    val estimatedAfter = measured?.plus(result.appliedDb)
    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
        fun x(value: Float): Float = size.width * ((value + 48f) / 48f).coerceIn(0f, 1f)
        val height = size.height / 4f
        drawRect(muted.copy(alpha = .14f), Offset(0f, height * .4f), Size(size.width, height))
        drawRect(muted.copy(alpha = .14f), Offset(0f, height * 2.4f), Size(size.width, height))
        measured?.let { drawRect(muted, Offset(0f, height * .4f), Size(x(it), height)) }
        estimatedAfter?.let { drawRect(accent, Offset(0f, height * 2.4f), Size(x(it), height)) }
        drawLine(accent, Offset(x(target), 0f), Offset(x(target), size.height), strokeWidth = 2.dp.toPx())
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(tr("Before"), color = muted, style = MaterialTheme.typography.labelSmall)
        Text(tr("Target"), color = accent, style = MaterialTheme.typography.labelSmall)
        Text(tr("Estimated after"), color = accent, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun smartGainStatus(source: SmartGainSource): String = when (source) {
    SmartGainSource.OFF -> tr("Normalization bypassed")
    SmartGainSource.UNMEASURED -> tr("No current full-track measurement; original level")
    SmartGainSource.TRACK -> tr("Measured track loudness")
    SmartGainSource.ALBUM -> tr("Estimated collection loudness")
    SmartGainSource.TRACK_FALLBACK -> tr("Track mode: collection measurements incomplete or unavailable")
}

private fun db(value: Float, unit: String): String = String.format(Locale.US, "%.1f %s", value, unit)
