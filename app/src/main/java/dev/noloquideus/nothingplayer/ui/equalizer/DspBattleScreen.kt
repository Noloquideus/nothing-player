package dev.noloquideus.nothingplayer.ui.equalizer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.playback.PureAudioState
import dev.noloquideus.nothingplayer.data.audioLocationUri
import dev.noloquideus.nothingplayer.equalizer.*
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.util.Locale

/** Static PCM audition. It never writes to the app's media queue, volume or DSP preferences. */
private class BattlePreview(context: Context, private val onStopped: () -> Unit) : AutoCloseable {
    private val manager = context.getSystemService(AudioManager::class.java)
    private var track: AudioTrack? = null
    private var focus: AudioFocusRequest? = null
    private val handler = Handler(Looper.getMainLooper())
    private var finish: Runnable? = null
    private var generation = 0L
    private val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    suspend fun play(pcm: BattlePcm, canPlay: () -> Boolean): Boolean {
        check(track == null && focus == null)
        val attempt = generation
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs).setOnAudioFocusChangeListener({ change ->
                if (change != AudioManager.AUDIOFOCUS_GAIN && attempt == generation) close()
            }, handler).build()
        check(manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            "Audio focus unavailable; pause other audio"
        }
        focus = request
        // Allocation and the entire static PCM copy are off the UI thread.
        // Holding this reference outside withContext ensures cancellation cannot leak it.
        var prepared: AudioTrack? = null
        try {
            withContext(Dispatchers.IO) {
                val channelMask = if (pcm.channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
                val format = AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(pcm.sampleRate).setChannelMask(channelMask).build()
                val player = AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.samples.size * 4).build()
                prepared = player
                check(player.state == AudioTrack.STATE_NO_STATIC_DATA || player.state == AudioTrack.STATE_INITIALIZED) {
                    "Audio output unavailable"
                }
                check(player.write(pcm.samples, 0, pcm.samples.size, AudioTrack.WRITE_BLOCKING) == pcm.samples.size) {
                    "Could not load preview PCM"
                }
                check(player.setVolume(0.7f) == AudioTrack.SUCCESS) { "Could not set preview volume" }
            }
            if (attempt != generation || !canPlay()) {
                if (attempt == generation) close()
                return false
            }
            val player = checkNotNull(prepared)
            track = player
            prepared = null
            player.play()
            finish = Runnable { if (attempt == generation) close() }.also {
                handler.postDelayed(it, pcm.samples.size * 1_000L / pcm.channels / pcm.sampleRate + 100L)
            }
            return true
        } catch (error: Throwable) {
            if (attempt != generation && error !is CancellationException) return false
            if (attempt == generation) close()
            throw error
        } finally {
            prepared?.let { runCatching { it.release() } }
        }
    }

    override fun close() {
        generation++
        finish?.let { handler.removeCallbacks(it) }
        finish = null
        track?.let { player ->
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        track = null
        focus?.let { manager.abandonAudioFocusRequest(it) }
        focus = null
        onStopped()
    }
}

@Composable
fun DspBattleScreen(
    currentTrack: Track?,
    isPlaybackActive: Boolean,
    onBack: () -> Unit,
    equalizerViewModel: EqualizerViewModel? = null,
    audioDeviceProfiles: AudioDeviceProfileRepository? = null,
) {
    val pure by PureAudioState.status.collectAsStateWithLifecycle()
    val blocked = isPlaybackActive || pure.requested
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf<String?>(null) }
    var previewLoading by remember { mutableStateOf(false) }
    val playbackActiveNow by rememberUpdatedState(blocked)
    val preview = remember(context) { BattlePreview(context.applicationContext) { playing = null; previewLoading = false } }
    var source by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }
    val workspace = remember(equalizerViewModel) { equalizerViewModel?.battleWorkspace ?: BattleWorkspace() }
    var first by remember(workspace) { mutableStateOf(workspace.first) }
    var second by remember(workspace) { mutableStateOf(workspace.second) }
    val global = equalizerViewModel?.settings?.collectAsStateWithLifecycle()?.value
    val active = equalizerViewModel?.effectiveSettings?.collectAsStateWithLifecycle()?.value
    val deviceProfiles = audioDeviceProfiles?.profiles?.collectAsStateWithLifecycle(emptyList())?.value.orEmpty()
    val impulse by ConvolutionStudio.state.collectAsStateWithLifecycle()
    val globalWithImpulse = global?.withStudioImpulse(impulse.impulse)
    var startText by remember { mutableStateOf("0") }
    var work by remember { mutableStateOf<Job?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BattleResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var blind by remember { mutableStateOf(false) }
    var abx by remember { mutableStateOf(BattleAbx()) }
    var heardX by remember { mutableStateOf(false) }
    var score by remember { mutableStateOf("") }

    fun clearResult() {
        preview.close()
        result = null
        blind = false
        abx = BattleAbx()
        heardX = false
        score = ""
        error = null
    }
    fun setFirst(choice: BattleChoice) {
        workspace.first = choice
        first = choice
        clearResult()
    }
    fun setSecond(choice: BattleChoice) {
        workspace.second = choice
        second = choice
        clearResult()
    }
    fun select(uri: Uri, title: String) {
        clearResult()
        source = uri
        name = title
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) select(uri, uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: trNow("Selected file"))
    }
    LaunchedEffect(blocked) {
        if (blocked) {
            preview.close()
            work?.cancel()
        }
    }
    DisposableEffect(owner, preview) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) preview.close()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            preview.close()
        }
    }
    fun listen(label: String, audio: BattlePcm) {
        if (blocked) {
            error = trNow("Pause the main player before auditioning")
            return
        }
        error = null
        preview.close()
        previewLoading = true
        scope.launch {
            try {
                if (preview.play(audio) { !playbackActiveNow && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }) {
                    previewLoading = false
                    playing = label
                    if (label == "X") heardX = true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = e.message ?: trNow("Preview unavailable")
                previewLoading = false
            }
        }
    }

    ScreenChrome(title = "SOUND A/B", onBack = onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(tr("Compare engines, presets, device corrections or captured sound settings on the same excerpt. Listen A/B or take a blind ABX test."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (pure.requested) {
                Text(tr("Return to normal playback in Pure Audio before auditioning."), color = MaterialTheme.colorScheme.error)
            } else if (blocked) {
                Text(tr("Pause local and online playback before preparing or listening to an excerpt."), color = MaterialTheme.colorScheme.error)
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("SOURCE"), style = MaterialTheme.typography.titleMedium)
                    Text(name.ifBlank { tr("No audio selected") }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (currentTrack != null && currentTrack.isAvailable) {
                        OutlinedButton(onClick = {
                            select(audioLocationUri(currentTrack.uri, currentTrack.localFilePath), currentTrack.title)
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("Use current track")) }
                    }
                    OutlinedButton(onClick = { picker.launch(arrayOf("audio/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("Choose audio file")) }
                    OutlinedTextField(startText, {
                        startText = it.filter(Char::isDigit).take(4)
                        clearResult()
                    }, enabled = !busy, singleLine = true, label = { Text(tr("Start at (seconds)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Text(tr("Up to 8 seconds, decoded once. No files are modified."), style = MaterialTheme.typography.bodySmall)
                }
            }
            BattleChoiceCard("A", first, !busy, globalWithImpulse, active, deviceProfiles, ::setFirst)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { setSecond(first) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(tr("Copy A to B")) }
                OutlinedButton(onClick = { setFirst(second) }, enabled = !busy, modifier = Modifier.weight(1f)) { Text(tr("Copy B to A")) }
            }
            BattleChoiceCard("B", second, !busy, globalWithImpulse, active, deviceProfiles, ::setSecond)
            OutlinedButton(onClick = {
                setFirst(BattleChoice(AudioEngineType.NOTHING_DSP, EqualizerPreset.BASS))
                setSecond(BattleChoice(AudioEngineType.FAUST_DSP_ENGINE, EqualizerPreset.BASS))
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("Reset both sides")) }
            Text(tr("Snapshots stay fixed until replaced. They survive visiting Studio to change your sound, until the app is closed. Preview includes only the selected app DSP, not output hardware or Android AudioFX."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = {
                    val uri = source ?: return@Button
                    clearResult()
                    busy = true
                    work = scope.launch {
                        try {
                            result = DspBattle.prepare(context.applicationContext, uri, startText.toIntOrNull() ?: 0, first, second)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = e.message ?: trNow("Comparison failed")
                        } catch (e: LinkageError) {
                            error = trNow("Native audio analysis is unavailable")
                        } finally {
                            busy = false
                        }
                    }
                }, enabled = source != null && !blocked && !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Prepare and match loudness")) }
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedButton(onClick = { work?.cancel() }, modifier = Modifier.fillMaxWidth()) { Text(tr("Cancel")) }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            result?.let { comparison ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("LEVEL MATCHED"), style = MaterialTheme.typography.titleMedium)
                        Text(tr("Measured LUFS, matched by attenuation only. Preview ceiling −3 dBTP; both sides start at the same excerpt."), style = MaterialTheme.typography.bodySmall)
                        BattleMetricsRow("A", comparison.a)
                        BattleMetricsRow("B", comparison.b)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { listen("A", comparison.a.pcm) }, enabled = !blocked && !previewLoading, modifier = Modifier.weight(1f)) {
                                Text(if (playing == "A") tr("Replay A") else tr("Play A"))
                            }
                            Button(onClick = { listen("B", comparison.b.pcm) }, enabled = !blocked && !previewLoading, modifier = Modifier.weight(1f)) {
                                Text(if (playing == "B") tr("Replay B") else tr("Play B"))
                            }
                        }
                        OutlinedButton(onClick = { preview.close() }, enabled = playing != null || previewLoading, modifier = Modifier.fillMaxWidth()) { Text(tr("Stop preview")) }
                        if (previewLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        HorizontalDivider()
                        if (!blind) {
                            Button(onClick = {
                                preview.close()
                                blind = true
                                abx = BattleAbx()
                                heardX = false
                                score = ""
                            }, enabled = !blocked && !previewLoading, modifier = Modifier.fillMaxWidth()) { Text(tr("Start blind ABX")) }
                        } else {
                            Text(tr("BLIND TEST"), style = MaterialTheme.typography.titleMedium)
                            Text(tr("Listen to A and B, then decide which one X is. X is randomized for every round."))
                            Text(tr("Score") + ": " + score.ifBlank { "0 / 0" })
                            Button(onClick = {
                                listen("X", if (abx.unknown() == BattleSide.A) comparison.a.pcm else comparison.b.pcm)
                            }, enabled = !blocked && !previewLoading, modifier = Modifier.fillMaxWidth()) { Text(if (playing == "X") tr("Replay X") else tr("Play X")) }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(BattleSide.A, BattleSide.B).forEach { side ->
                                    OutlinedButton(onClick = {
                                        preview.close()
                                        val correct = abx.guess(side)
                                        score = (if (correct) trNow("Correct") else trNow("Incorrect")) + " · " + abx.correct + " / " + abx.total
                                        heardX = false
                                    }, enabled = heardX && !blocked && !previewLoading, modifier = Modifier.weight(1f)) { Text("X = " + side.name) }
                                }
                            }
                            Text(tr("End test to reset the score. No engine settings are changed."), style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = {
                                preview.close()
                                blind = false
                                heardX = false
                            }, modifier = Modifier.fillMaxWidth()) { Text(tr("End test")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleChoiceCard(
    label: String,
    choice: BattleChoice,
    enabled: Boolean,
    global: EqualizerSettings?,
    active: EqualizerSettings?,
    profiles: List<AudioDeviceProfile>,
    changed: (BattleChoice) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var showBands by remember { mutableStateOf(false) }
    val settings = choice.rawSettings()
    val rawError = if (choice.enabled) settings.structureValidationError(choice.engine.maxFilters) else null
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.headlineSmall)
                FilterChip(selected = !choice.enabled, onClick = { changed(choice.copy(enabled = !choice.enabled)) },
                    enabled = enabled, label = { Text(tr("Bypass")) })
            }
            Text(if (!choice.enabled) tr("Dry reference — no DSP") else choice.sourceLabel ?: tr("Built-in EQ preset"),
                style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            BattleDropdown(tr("Engine"), choice.engine.displayName, enabled && settings.externalImpulse == null, DspBattle.engines.map { it.displayName }) { index ->
                changed(choice.copy(engine = DspBattle.engines[index]))
            }
            val presets = EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }
            BattleDropdown(tr("Preset"), if (choice.isSnapshot) tr("Use built-in preset") else choice.preset.name, enabled, presets.map { it.name }) { index ->
                changed(choice.selectPreset(presets[index]))
            }
            if (global != null) {
                OutlinedButton(onClick = {
                    changed(BattleChoice.captured(global, trNow("Global EQ snapshot")))
                }, enabled = enabled && global.engine in DspBattle.engines, modifier = Modifier.fillMaxWidth()) { Text(tr("Capture global EQ")) }
            }
            if (active != null) {
                OutlinedButton(onClick = {
                    changed(BattleChoice.captured(active, trNow("Active DSP snapshot")))
                }, enabled = enabled && active.engine in DspBattle.engines, modifier = Modifier.fillMaxWidth()) { Text(tr("Capture active sound")) }
            }
            if (global?.engine == AudioEngineType.ANDROID_AUDIO_FX || active?.engine == AudioEngineType.ANDROID_AUDIO_FX) {
                Text(tr("System Android AudioFX cannot render offline."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (profiles.isNotEmpty()) {
                BattleDropdown(tr("Device correction"), tr("Choose saved profile"), enabled, profiles.map { it.name }) { index ->
                    changed(BattleChoice.deviceCorrection(profiles[index], choice.engine))
                }
                Text(tr("Device correction is rendered alone on the selected engine, without global EQ."), style = MaterialTheme.typography.bodySmall)
            }
            if (settings.externalImpulse != null) Text(tr("Captured convolution impulse • FIR engine only"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            Text("${settings.bandEnabled.count { it }} " + tr("EQ filters") + " • ${String.format(Locale.US, "%.1f", settings.preampDb)} dB " + tr("Preamp"), style = MaterialTheme.typography.bodySmall)
            rawError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            OutlinedButton(onClick = { editing = !editing }, enabled = enabled && choice.enabled, modifier = Modifier.fillMaxWidth()) {
                Text(if (editing) tr("Hide sound controls") else tr("Edit sound locally"))
            }
            if (editing && choice.enabled) {
                Text(tr("These controls change this side only, not the player."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                fun update(change: (EqualizerSettings) -> EqualizerSettings) = changed(choice.edit(change))
                BattleSlider(tr("Preamp"), settings.preampDb, -12f..6f, "dB", enabled) { value -> update { it.copy(preampDb = value) } }
                BattleSlider(tr("Bass boost"), settings.bassBoostDb, 0f..12f, "dB", enabled) { value -> update { it.copy(bassBoostDb = value) } }
                BattleSlider(tr("Stereo width"), settings.stereoWidth, 0f..2f, "x", enabled) { value -> update { it.copy(stereoWidth = value) } }
                BattleToggle(tr("Loudness"), settings.loudnessEnabled, enabled) { value -> update { it.copy(loudnessEnabled = value) } }
                BattleToggle(tr("Dynamic bass"), settings.dynamicBassEnabled, enabled) { value -> update { it.copy(dynamicBassEnabled = value) } }
                BattleToggle(tr("Clarity"), settings.clarityEnabled, enabled) { value -> update { it.copy(clarityEnabled = value) } }
                BattleToggle(tr("Compressor"), settings.compressorEnabled, enabled) { value -> update { it.copy(compressorEnabled = value) } }
                if (settings.compressorEnabled) {
                    BattleSlider(tr("Threshold"), settings.compressorThresholdDb, -60f..0f, "dB", enabled) { value -> update { it.copy(compressorThresholdDb = value) } }
                    BattleSlider(tr("Ratio"), settings.compressorRatio, 1f..6f, ":1", enabled) { value -> update { it.copy(compressorRatio = value) } }
                }
                BattleToggle(tr("Limiter"), settings.limiterEnabled, enabled) { value -> update { it.copy(limiterEnabled = value) } }
                OutlinedButton(onClick = { showBands = !showBands }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(if (showBands) tr("Hide EQ bands") else tr("Edit EQ bands"))
                }
                if (showBands && rawError == null) {
                    settings.gains.indices.forEach { index ->
                        BattleToggle("${settings.frequenciesHz[index].toInt()} Hz · ${settings.filterTypes[index].name}", settings.bandEnabled[index], enabled) { value ->
                            update { eq -> eq.copy(bandEnabled = eq.bandEnabled.mapIndexed { i, old -> if (i == index) value else old }) }
                        }
                        if (settings.bandEnabled[index]) {
                            BattleSlider(tr("Gain"), settings.gains[index] * 12f, -12f..12f, "dB", enabled) { value ->
                                update { eq -> eq.copy(gains = eq.gains.mapIndexed { i, old -> if (i == index) value / 12f else old }) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, suffix: String, enabled: Boolean, changed: (Float) -> Unit) {
    Column {
        Text("$label: ${String.format(Locale.US, "%.1f", value)} $suffix", style = MaterialTheme.typography.bodyMedium)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = changed, valueRange = range, enabled = enabled)
    }
}

@Composable
private fun BattleToggle(label: String, value: Boolean, enabled: Boolean, changed: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = changed, enabled = enabled)
    }
}

@Composable
private fun BattleDropdown(label: String, value: String, enabled: Boolean, values: List<String>, onSelected: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label + ": " + value) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            values.forEachIndexed { index, text ->
                DropdownMenuItem(text = { Text(text) }, onClick = { open = false; onSelected(index) })
            }
        }
    }
}

@Composable
private fun BattleMetricsRow(label: String, version: BattleVersion) {
    fun db(value: Float) = String.format(Locale.US, "%.1f", value)
    Text(label + "  " + db(version.original.lufs) + " → " + db(version.matched.lufs) + " LUFS · " +
        db(version.gainDb) + " dB · " + db(version.matched.truePeak) + " dBTP",
        style = MaterialTheme.typography.bodyMedium)
}
