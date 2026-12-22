package dev.noloquideus.nothingplayer.ui.equalizer

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import dev.noloquideus.nothingplayer.equalizer.*
import dev.noloquideus.nothingplayer.settings.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun ConvolutionStudioPanel() {
    val context = LocalContext.current
    val app = context.applicationContext as NothingPlayerApplication
    val scope = rememberCoroutineScope()
    val state by ConvolutionStudio.state.collectAsStateWithLifecycle()
    val global by app.equalizerSettings.settings.collectAsStateWithLifecycle(initialValue = EqualizerSettings())
    val effective by app.playbackRuntime.equalizerSettings.collectAsStateWithLifecycle()
    val playing by app.playbackRuntime.isPlaying.collectAsStateWithLifecycle()
    val runtimeStatuses by DspRuntimeStatusRegistry.statuses.collectAsStateWithLifecycle()
    val impulse = state.impulse
    val status = runtimeStatuses[AudioEngineType.FIR_CONVOLUTION_ENGINE]
    var candidate by remember { mutableStateOf<StudioImpulse?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var remove by remember { mutableStateOf(false) }
    val runAction: (suspend () -> Unit) -> Unit = { action ->
        scope.launch {
            busy = true
            error = null
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = failure.message ?: "Impulse operation failed"
            } finally {
                busy = false
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runAction {
            candidate = withContext(Dispatchers.IO) {
                val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                    ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Imported impulse"
                val response = context.contentResolver.openInputStream(uri)?.use(ConvolutionWav::read)
                    ?: kotlin.error("Cannot open WAV impulse")
                StudioImpulse(ConvolutionStudioCodec.safeName(name), response, enabled = true)
            }
        }
    }
    LaunchedEffect(context) { ConvolutionStudio.initialize(context) }

    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("CONVOLUTION STUDIO"), style = MaterialTheme.typography.titleLarge)
            Text(tr("Use a WAV impulse for headphone correction or room reflections. It is processed after the FIR equalizer, before the other effects."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!state.loaded || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            (error ?: state.error)?.let { Text(tr(it), color = MaterialTheme.colorScheme.error) }
            if (impulse != null) {
                Text(impulse.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                ImpulsePreview(impulse.response)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("External impulse"), style = MaterialTheme.typography.titleMedium)
                        Text(tr("Keep the file and bypass its effect"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = impulse.enabled, onCheckedChange = { enabled -> runAction { ConvolutionStudio.setEnabled(context, enabled) } }, enabled = !busy)
                }
                val statusText = when {
                    !impulse.enabled -> "Impulse bypassed"
                    effective.engine != AudioEngineType.FIR_CONVOLUTION_ENGINE -> "Select FIR / Convolution to use this impulse"
                    !effective.enabled -> "Enable the FIR equalizer to use this impulse"
                    !playing -> "Ready — start local playback"
                    status?.state == DspRuntimeState.FALLBACK || status?.state == DspRuntimeState.ERROR || status?.state == DspRuntimeState.UNAVAILABLE -> status?.message.orEmpty()
                    status?.message?.startsWith("External impulse active:") == true -> status?.message.orEmpty()
                    else -> "Waiting for FIR audio"
                }
                val isActive = impulse.enabled && effective.externalImpulse === impulse.response && playing && status?.message?.startsWith("External impulse active:") == true
                AssistChip(onClick = {}, enabled = false, label = { Text(tr(statusText)) },
                    colors = AssistChipDefaults.assistChipColors(disabledLabelColor = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant))
                if (impulse.enabled && (global.engine != AudioEngineType.FIR_CONVOLUTION_ENGINE || !global.enabled)) {
                    FilledTonalButton(onClick = { runAction { app.equalizerSettings.setEngine(AudioEngineType.FIR_CONVOLUTION_ENGINE); app.equalizerSettings.setEnabled(true) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Select and enable FIR"))
                    }
                }
                if (global.engine == AudioEngineType.FIR_CONVOLUTION_ENGINE && global.enabled && (effective.engine != global.engine || !effective.enabled)) {
                    Text(tr("This song has its own sound settings. Its engine or bypass takes priority."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text(tr("No impulse selected"), style = MaterialTheme.typography.titleMedium)
                Text(tr("The normal FIR equalizer remains unchanged."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { launcher.launch(arrayOf("audio/*", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth(), enabled = state.loaded && !busy) {
                Text(tr(if (impulse == null) "Import WAV impulse" else "Replace WAV impulse"))
            }
            Text(tr("Mono / stereo • 16, 24 or 32-bit PCM or float WAV • maximum 16,384 samples/channel"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text(tr("Sample-rate conversion is automatic. Stereo impulses are averaged for mono; large gains are attenuated for headroom. Very long resampled impulses are bypassed."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (impulse != null || state.error != null) {
                OutlinedButton(onClick = { remove = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                    Text(tr("Reset to FIR only"))
                }
            }
        }
    }
    candidate?.let { selected ->
        AlertDialog(onDismissRequest = { if (!busy) candidate = null },
            title = { Text(tr("Preview impulse")) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(selected.name, style = MaterialTheme.typography.titleMedium)
                error?.let { Text(tr(it), color = MaterialTheme.colorScheme.error) }
                ImpulsePreview(selected.response)
                Text(tr("Save this private copy? The impulse will apply when the FIR engine and equalizer are enabled. Your source WAV will not change."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } },
            confirmButton = { Button(onClick = { runAction { ConvolutionStudio.save(context, selected); candidate = null } }, enabled = !busy) { Text(tr("Save impulse")) } },
            dismissButton = { TextButton(onClick = { candidate = null }, enabled = !busy) { Text(tr("CANCEL")) } },
        )
    }
    if (remove) {
        AlertDialog(onDismissRequest = { remove = false }, title = { Text(tr("Reset convolution?")) },
            text = { Text(tr("Remove the saved impulse copy and keep the standard FIR equalizer. Your original WAV file will not change.")) },
            confirmButton = { TextButton(onClick = { remove = false; runAction { ConvolutionStudio.remove(context) } }) { Text(tr("RESET")) } },
            dismissButton = { TextButton(onClick = { remove = false }) { Text(tr("CANCEL")) } },
        )
    }
}

@Composable
private fun ImpulsePreview(response: ConvolutionImpulseResponse) {
    val left = MaterialTheme.colorScheme.primary
    val right = MaterialTheme.colorScheme.secondary
    val border = MaterialTheme.colorScheme.outlineVariant
    val attenuation = remember(response) { ConvolutionWav.safeAttenuationDb(response) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(if (response.channels.size == 2) 108.dp else 70.dp)) {
            val peak = response.channels.maxOf { row -> row.maxOf { abs(it) } }.coerceAtLeast(1e-8f)
            val lane = size.height / response.channels.size
            response.channels.forEachIndexed { index, channel ->
                val y = (index + .5f) * lane
                drawLine(border, Offset(0f, y), Offset(size.width, y), 1f)
                val bins = min(channel.size, size.width.toInt().coerceAtLeast(1))
                val color = if (index == 0) left else right
                for (column in 0 until bins) {
                    val start = column * channel.size / bins
                    val end = ((column + 1) * channel.size / bins).coerceAtLeast(start + 1)
                    var low = 0f
                    var high = 0f
                    for (n in start until end) { low = min(low, channel[n]); high = max(high, channel[n]) }
                    val x = (column + .5f) * size.width / bins
                    drawLine(color, Offset(x, y - high / peak * lane * .42f), Offset(x, y - low / peak * lane * .42f), 1.5f)
                }
            }
        }
        Text(
            response.sampleRate.toString() + " Hz • " + tr(if (response.channels.size == 1) "Mono" else "Stereo") +
                " • " + response.tapCount + " " + tr("taps") + " • " +
                String.format(Locale.US, "%.1f ms", response.tapCount * 1000f / response.sampleRate),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(tr("Source headroom attenuation") + ": " + String.format(Locale.US, "%.1f dB", attenuation),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
