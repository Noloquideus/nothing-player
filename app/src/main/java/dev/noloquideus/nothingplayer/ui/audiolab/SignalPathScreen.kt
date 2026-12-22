package dev.noloquideus.nothingplayer.ui.audiolab

import android.media.AudioFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.noloquideus.nothingplayer.playback.PlaybackRuntime
import dev.noloquideus.nothingplayer.playback.SignalPathFormat
import dev.noloquideus.nothingplayer.playback.SignalPathTracker
import dev.noloquideus.nothingplayer.playback.SignalRateComparison
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@Composable
fun SignalPathScreen(runtime: PlaybackRuntime, onBack: () -> Unit) {
    var state by remember(runtime) { mutableStateOf(SignalPathTracker.snapshot(runtime)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(runtime, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                state = SignalPathTracker.snapshot(runtime)
                delay(500L)
            }
        }
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("SIGNAL PATH"), onBack = onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(state.title ?: tr("No local track"), style = MaterialTheme.typography.titleLarge)
                        state.artist?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    val status = when {
                        state.playing -> tr("LIVE")
                        state.playerReady -> tr("READY / PAUSED")
                        else -> tr("WAITING")
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(status, Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = if (state.playing) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(tr("Primary local audio stream. Latest reported stages may update separately during transitions. Crossfade overlap and external players are not measured here."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                PathCard("01", tr("Source"), tr("Selected audio track")) {
                    Detail(tr("Codec"), state.source?.mime ?: state.source?.codec)
                    state.source?.codec?.takeIf { it != state.source?.mime }?.let { Detail(tr("Codec identifier"), it) }
                    Detail(tr("Container"), state.source?.container)
                    FormatDetails(state.source, includeEncoding = true)
                    Detail(tr("Bit rate"), state.source?.bitrate?.let { (it / 1_000).toString() + " kbps" })
                }
                Connector()
                PathCard("02", tr("Decode"), tr("Input configured at the Media3 audio sink")) {
                    Detail(tr("Decoder"), state.decoder)
                    Detail(tr("Sink input type"), state.sinkInput?.mime)
                    FormatDetails(state.sinkInput, includeEncoding = true)
                    if (state.sinkInput != null && state.sinkInput?.mime != "audio/raw") {
                        Text(tr("Encoded stream: decoded PCM is not observable in this path."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Connector()
                PathCard("03", tr("Gain and DSP"), tr("Primary app processing stage")) {
                    Detail(tr("Requested engine"), state.requestedEngine?.displayName)
                    Detail(tr("Runtime backend"), when {
                        state.pureAudioBypassed -> tr("Pure Audio bypass")
                        state.sinkInput == null -> null
                        state.activeEffectsEnabled == false && state.activeEngine != null -> state.activeEngine?.displayName + " / " + tr("Bypassed")
                        else -> state.activeEngine?.displayName
                    })
                    Detail(tr("Engine status"), if (state.pureAudioBypassed) tr("App effects bypassed") else state.engineStatus?.name)
                    if (state.activeEngine != state.requestedEngine && !state.pureAudioBypassed) {
                        Detail(tr("Requested engine status"), state.requestedEngineStatus?.name)
                        state.requestedEngineMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (state.enginePreparing && !state.pureAudioBypassed) {
                        Text(tr("Engine transition in progress"), style = MaterialTheme.typography.labelSmall, color = NothingRed)
                    }
                    state.engineMessage?.takeIf { !state.pureAudioBypassed }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Detail(tr("Planned Smart Gain"), state.smartGainDb?.formatDb())
                    Detail(tr("Smart Gain source"), state.smartGainSource?.name)
                    Detail(tr("Requested preamp"), state.requestedPreampDb?.formatDb())
                    Detail(tr("Active preamp"), state.activePreampDb?.formatDb())
                    Detail(tr("Live gain reduction"), state.gainReductionDb?.formatDb())
                    Detail(tr("Measured true peak"), state.peakDbtp?.let { String.format(Locale.US, "%.1f dBTP", it) })
                    Detail(tr("Clipping"), state.clipping?.let { if (it) tr("Detected") else tr("Not detected") })
                    Detail(tr("Player volume"), state.playerVolume?.let { (it * 100).toInt().toString() + "%" })
                    if (state.excludesSystemEffects) Text(tr("PCM measurements exclude system AudioFX."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                Connector()
                PathCard("04", tr("Android AudioTrack"), tr("Initialized app output stream")) {
                    FormatDetails(state.output, includeEncoding = true)
                    Detail(tr("App-stage sample rates"), when (state.rateComparison) {
                        SignalRateComparison.MATCH -> tr("Match")
                        SignalRateComparison.DIFFERENT -> tr("Different")
                        SignalRateComparison.UNMEASURED -> null
                    })
                    Text(tr("These values are the AudioTrack configuration, not the physical output sample rate."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Connector()
                PathCard("05", tr("Output"), tr("Route reported by the active AudioTrack")) {
                    Detail(tr("Routed device"), state.outputRoutes.joinToString("\n").takeIf(String::isNotEmpty))
                    state.pureAudioMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Detail(tr("Physical sample rate"), null)
                    Detail(tr("Physical encoding"), null)
                    Text(tr("Matching app-stage sample rates do not verify bit-perfect playback. System mixing, Bluetooth encoding and DAC processing are outside this measurement."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PathCard(number: String, title: String, subtitle: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                    Text(number, Modifier.padding(10.dp), color = NothingRed, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun Connector() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text("\u2193", color = NothingRed, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Detail(label: String, value: String?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
        Text(label, Modifier.weight(.42f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value ?: tr("Not reported"), Modifier.weight(.58f), style = MaterialTheme.typography.bodyMedium, color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun FormatDetails(format: SignalPathFormat?, includeEncoding: Boolean) {
    Detail(tr("Sample rate"), format?.rate?.let { "$it Hz" })
    Detail(tr("Channels"), format?.channels?.toString())
    if (includeEncoding) {
        Detail(tr("Encoding"), format?.encoding?.let { encoding ->
            when (encoding) {
                AudioFormat.ENCODING_PCM_8BIT -> "PCM 8-bit"
                AudioFormat.ENCODING_PCM_16BIT -> "PCM 16-bit"
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> "PCM 24-bit"
                AudioFormat.ENCODING_PCM_32BIT -> "PCM 32-bit"
                AudioFormat.ENCODING_PCM_FLOAT -> "PCM Float32"
                else -> tr("Encoding") + " #" + encoding
            }
        })
    }
}

private fun Float.formatDb(): String = String.format(Locale.US, "%+.1f dB", this)
