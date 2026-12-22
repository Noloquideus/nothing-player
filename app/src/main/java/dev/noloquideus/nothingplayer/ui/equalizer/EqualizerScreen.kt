package dev.noloquideus.nothingplayer.ui.equalizer

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.rotate
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.AndroidAudioFxController
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.editableBandLimit
import dev.noloquideus.nothingplayer.equalizer.FrequencyResponseCalculator
import dev.noloquideus.nothingplayer.equalizer.ParametricFilterType
import dev.noloquideus.nothingplayer.equalizer.DspRuntimeState
import dev.noloquideus.nothingplayer.equalizer.DspRuntimeStatusRegistry
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val runtimeStatuses by DspRuntimeStatusRegistry.statuses.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val effectiveSettings by viewModel.effectiveSettings.collectAsStateWithLifecycle()
    val audioFxDynamics by AndroidAudioFxController.dynamicsSupport.collectAsStateWithLifecycle()
    val isAudioFx = settings.engine == AudioEngineType.ANDROID_AUDIO_FX
    var effectsTab by remember { mutableStateOf(false) }
    var presetMenu by remember { mutableStateOf(false) }
    var selectedBand by remember { mutableStateOf(0) }
    LaunchedEffect(settings.engine, settings.gains.size) { selectedBand = selectedBand.coerceIn(0, settings.gains.lastIndex.coerceAtLeast(0)) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("EQUALIZER"), "${settings.gains.size}/${settings.engine.maxFilters} bands · Player audio", onBack) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.padding(end = 6.dp).height(7.dp).fillMaxWidth(.02f).background(if (settings.enabled) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(8.dp)))
                            Text(if (settings.enabled) tr("Processing enabled") else tr("Processing bypassed"), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Surface(onClick = { viewModel.setEnabled(!settings.enabled) }, color = if (settings.enabled) NothingRed else NothingSurfaceHigh, shape = RoundedCornerShape(24.dp)) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PowerSettingsNew, null, tint = if (settings.enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            Text(if (settings.enabled) tr("ON") else tr("OFF"), color = if (settings.enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(tr("ENGINE"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                val engines = AudioEngineType.entries
                var engineMenu by remember { mutableStateOf(false) }
                val currentEngine = settings.engine.displayName
                Box {
                    Surface(
                        onClick = { engineMenu = true },
                        modifier = Modifier.fillMaxWidth(),
                        color = NothingSurfaceHigh,
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(6.dp).height(34.dp).background(NothingRed, RoundedCornerShape(4.dp)))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(currentEngine, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                Text(tr("SELECTED ENGINE"), color = NothingRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = tr("Select engine"), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
                        engines.forEach { engine ->
                            DropdownMenuItem(
                                enabled = engine.implemented,
                                text = {
                                    Column {
                                        Text(engine.displayName, fontWeight = FontWeight.Bold)
                                        if (!engine.implemented) Text(tr("SOON"), color = NothingRed, style = MaterialTheme.typography.labelSmall)
                                    }
                                },
                                onClick = {
                                    if (engine.implemented) {
                                        viewModel.setEngine(engine)
                                        engineMenu = false
                                    }
                                },
                            )
                        }
                    }
                }
                runtimeStatuses[settings.engine]?.let { runtime ->
                    val displayState = if (!settings.enabled || effectiveSettings.engine != settings.engine || (!isPlaying && runtime.state == DspRuntimeState.ACTIVE)) DspRuntimeState.IDLE else runtime.state
                    val statusText = when {
                        !settings.enabled -> tr("Processing bypassed")
                        isPlaying && effectiveSettings.engine != settings.engine -> tr("Current track uses") + " " + effectiveSettings.engine.displayName
                        displayState == DspRuntimeState.IDLE -> tr("Waiting for audio")
                        else -> runtime.message
                    }
                    val tint = when (displayState) {
                        DspRuntimeState.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        DspRuntimeState.ACTIVE -> Color(0xFF49C68A)
                        DspRuntimeState.FALLBACK -> Color(0xFFFFA52F)
                        DspRuntimeState.ERROR, DspRuntimeState.UNAVAILABLE -> NothingRed
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(7.dp).height(7.dp).background(tint, RoundedCornerShape(8.dp)))
                        Text(
                            "${displayState.name} · $statusText",
                            Modifier.padding(start = 8.dp),
                            color = tint,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(tr("Equalizer") to !effectsTab, tr("Effects") to effectsTab).forEachIndexed { index, (label, selected) ->
                        Surface(onClick = { effectsTab = index == 1 }, color = if (selected) NothingSurfaceHigh else Color.Transparent, shape = RoundedCornerShape(18.dp)) {
                            Text(label, Modifier.padding(horizontal = 16.dp, vertical = 9.dp), color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (!effectsTab) {
                    Text(tr("Preset"), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Box {
                        Surface(onClick = { presetMenu = true }, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(22.dp)) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(settings.preset.name.lowercase().replaceFirstChar(Char::uppercase), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                                Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }) {
                            EqualizerPreset.entries.forEach { preset ->
                                DropdownMenuItem(text = { Text(preset.name.lowercase().replaceFirstChar(Char::uppercase)) }, onClick = { viewModel.setPreset(preset); presetMenu = false })
                            }
                        }
                    }
                } else {
                    if (isAudioFx) {
                        Text(tr("Tone effects use the system equalizer bands; dynamics use the device audio effect when available."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    AudioFxSlider(tr("Bass boost"), "${settings.bassBoostDb.toInt()} dB", settings.bassBoostDb, 0f..6f, viewModel::setBassBoost)
                    EffectSwitch(tr("Loudness"), tr("Gentle low/high contour at low volume"), settings.loudnessEnabled, viewModel::setLoudnessEnabled)
                    if (!isAudioFx || audioFxDynamics.available) EffectSwitch(tr("Dynamic bass"), tr(if (isAudioFx) "Adaptive low-band compression with makeup gain" else "Adaptive low-frequency reinforcement"), settings.dynamicBassEnabled, viewModel::setDynamicBassEnabled)
                    EffectSwitch(tr("Clarity"), tr("Presence lift for vocals and instruments"), settings.clarityEnabled, viewModel::setClarityEnabled)
                    if (!isAudioFx || audioFxDynamics.available) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) { Text(tr("Compressor"), style = MaterialTheme.typography.titleMedium); Text(tr("Threshold and ratio"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Switch(checked = settings.compressorEnabled, onCheckedChange = viewModel::setCompressorEnabled)
                        }
                        if (settings.compressorEnabled) {
                            AudioFxSlider(tr("Threshold"), "${settings.compressorThresholdDb.toInt()} dB", settings.compressorThresholdDb, -36f..0f, viewModel::setCompressorThreshold)
                            AudioFxSlider(tr("Ratio"), "${"%.1f".format(settings.compressorRatio)}:1", settings.compressorRatio, 1f..6f, viewModel::setCompressorRatio)
                        }
                        if (!isAudioFx) AudioFxSlider(tr("Stereo width"), "${(settings.stereoWidth * 100).toInt()}%", settings.stereoWidth, .8f..1.2f, viewModel::setStereoWidth)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) { Text(tr("Limiter"), style = MaterialTheme.typography.titleMedium); Text(tr("Dynamic peak protection · -1 dB ceiling"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Switch(checked = settings.limiterEnabled, onCheckedChange = viewModel::setLimiterEnabled)
                        }
                    } else {
                        Text(tr("System dynamics processing is unavailable on this audio session."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isAudioFx) Text(tr("Stereo width is not supported by native Android AudioFX."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                if (!effectsTab) {
                    if (settings.engine == AudioEngineType.ANDROID_AUDIO_FX) {
                        AndroidAudioFxPanel(settings, viewModel)
                    } else {
                        if (settings.engine == AudioEngineType.FAUST_DSP_ENGINE || settings.engine == AudioEngineType.SOTF_DSP_ENGINE) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Filters") + " " + settings.gains.size + "/" + settings.engine.editableBandLimit, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                TextButton(onClick = { viewModel.setBandCount(settings.gains.size - 1) }, enabled = settings.gains.size > 1) { Text("−") }
                                TextButton(onClick = { viewModel.setBandCount(settings.gains.size + 1) }, enabled = settings.gains.size < settings.engine.editableBandLimit) { Text("+") }
                                TextButton(onClick = { viewModel.setBandCount(settings.engine.editableBandLimit) }, enabled = settings.gains.size < settings.engine.editableBandLimit) { Text(tr("Max")) }
                            }
                            Text(tr("Each filter can be edited independently. Device correction shares the active filter budget."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                        Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(20.dp)) {
                            ParametricEqGraph(settings, selectedBand, { selectedBand = it }) { index, frequency, gain ->
                                viewModel.setFrequency(index, frequency)
                                viewModel.setGain(index, (gain / 12f).coerceIn(-1f, 1f))
                            }
                        }
                        ParametricBandControls(settings, selectedBand, viewModel, { selectedBand = it })
                        if (settings.gains.size > 10) {
                            val bandList = rememberLazyListState()
                            LaunchedEffect(selectedBand, settings.gains.size) {
                                if (settings.gains.isNotEmpty()) bandList.scrollToItem(selectedBand.coerceIn(settings.gains.indices))
                            }
                            LazyRow(state = bandList, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(settings.gains.size, key = { it }) { index ->
                                    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        TextButton(onClick = { selectedBand = index }) { Text("#" + (index + 1), color = if (index == selectedBand) NothingRed else MaterialTheme.colorScheme.onSurface) }
                                        VerticalBand(
                                            value = settings.gains[index],
                                            label = formatFrequency(settings.frequenciesHz[index].toInt()),
                                            onChange = { viewModel.setGain(index, it) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                settings.gains.forEachIndexed { index, gain ->
                                    VerticalBand(
                                        value = gain,
                                        label = formatFrequency(settings.frequenciesHz[index].toInt()),
                                        onChange = { viewModel.setGain(index, it) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                if (!effectsTab) {
                    if (isAudioFx) {
                        Text(tr("Parametric filter shapes are not exposed by the system equalizer."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        if (audioFxDynamics.available) AudioFxSlider(tr("Preamp"), "${settings.preampDb.toInt()} dB", settings.preampDb, -12f..6f, viewModel::setPreamp)
                    } else {
                        AudioFxSlider(tr("Preamp"), "${settings.preampDb.toInt()} dB", settings.preampDb, -12f..6f, viewModel::setPreamp)
                    }
                    Surface(onClick = viewModel::reset, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(22.dp)) {
                        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, null, tint = MaterialTheme.colorScheme.onSurface)
                            Text(tr("RESET EQ"), Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AndroidAudioFxPanel(settings: EqualizerSettings, viewModel: EqualizerViewModel) {
    val currentCapabilities by AndroidAudioFxController.sessionCapabilities.collectAsStateWithLifecycle()
    val capabilities = currentCapabilities
    if (capabilities == null) {
        Text(tr("Waiting for an active AudioFX session"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(tr("ANDROID AUDIOFX"), fontWeight = FontWeight.Bold)
                    Text(
                        if (capabilities.supported) "${capabilities.centerFrequenciesHz.size} device bands · fixed system equalizer" else tr("Device equalizer is unavailable"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(
                    when {
                        !capabilities.supported -> tr("UNSUPPORTED")
                        capabilities.hasControl -> tr("ACTIVE")
                        else -> tr("WAITING FOR SESSION")
                    },
                    color = if (capabilities.hasControl) Color(0xFF35C978) else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (capabilities.supported && capabilities.maxLevelDb > capabilities.minLevelDb) {
                val scrollState = rememberScrollState()
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    capabilities.centerFrequenciesHz.forEach { frequencyHz ->
                        val gainDb = FrequencyResponseCalculator.responseDb(settings.copy(preampDb = 0f), frequencyHz.toFloat())
                            .coerceIn(capabilities.minLevelDb, capabilities.maxLevelDb)
                        val nearest = settings.frequenciesHz.indices.minByOrNull { index ->
                            abs(log10(settings.frequenciesHz[index].coerceAtLeast(20f)) - log10(frequencyHz.toFloat()))
                        }
                        Column(Modifier.width(62.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.width(62.dp).height(160.dp), contentAlignment = Alignment.Center) {
                                Slider(
                                    value = gainDb,
                                    onValueChange = { value -> nearest?.let { viewModel.setGain(it, (value / 12f).coerceIn(-1f, 1f)) } },
                                    valueRange = capabilities.minLevelDb..capabilities.maxLevelDb,
                                    modifier = Modifier.width(150.dp).rotate(-90f),
                                )
                            }
                            Text(formatFrequency(frequencyHz), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Text(
                    "${capabilities.minLevelDb.toInt()}…+${capabilities.maxLevelDb.toInt()} dB · filter shapes and Q are not exposed by Android AudioFX",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(tr("This device does not expose a controllable system equalizer for the current output."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun formatFrequency(frequencyHz: Int): String = when {
    frequencyHz >= 1_000 -> "${frequencyHz / 1_000}${if (frequencyHz % 1_000 == 0) "k" else ".${frequencyHz % 1_000 / 100}k"}"
    else -> frequencyHz.toString()
}

@Composable
private fun ParametricEqGraph(
    settings: EqualizerSettings,
    selectedBand: Int,
    onSelect: (Int) -> Unit,
    onBandChange: (Int, Float, Float) -> Unit,
) {
    val minDb = -12f
    val maxDb = 18f
    val minFrequency = 20f
    val maxFrequency = 20_000f
    val scheme = MaterialTheme.colorScheme
    val sampledResponse = remember(settings) {
        List(256) { index -> FrequencyResponseCalculator.responseDb(settings, minFrequency * 10f.pow(index / 255f * 3f)) }
    }
    val displayedResponse = visualEnvelope(MotionEffect.STUDIO_EQ, sampledResponse, epsilon = .01f)
    Canvas(
        Modifier.fillMaxWidth().height(220.dp).padding(18.dp)
            .pointerInput(settings) {
                fun frequencyAt(x: Float): Float {
                    val ratio = (x / size.width.toFloat()).coerceIn(0f, 1f)
                    return (20f * 10f.pow(ratio * 3f)).coerceIn(20f, 20_000f)
                }
                fun nearest(x: Float): Int = settings.frequenciesHz.indices.minByOrNull { index ->
                    abs(log10(settings.frequenciesHz[index].coerceAtLeast(20f)) - log10(frequencyAt(x)))
                } ?: 0
                detectTapGestures { point -> onSelect(nearest(point.x)) }
            }
            .pointerInput(settings) {
                var active = selectedBand
                detectDragGestures(
                    onDragStart = { point -> active = nearestBand(settings, point.x, size.width.toFloat()); onSelect(active) },
                    onDragEnd = { },
                ) { change, _ ->
                    change.consume()
                    val frequency = (20f * 10f.pow((change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * 3f)).coerceIn(20f, 20_000f)
                    val gain = (maxDb - change.position.y / size.height.toFloat() * (maxDb - minDb)).coerceIn(-12f, 12f)
                    onBandChange(active, frequency, gain)
                }
            },
    ) {
        fun xFor(frequency: Float): Float = (log10(frequency.coerceIn(minFrequency, maxFrequency) / minFrequency) / 3f) * size.width
        fun yFor(gain: Float): Float = ((maxDb - gain.coerceIn(minDb, maxDb)) / (maxDb - minDb)) * size.height
        repeat(4) { row ->
            val y = size.height * row / 3f
            drawLine(scheme.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        listOf(20f, 100f, 1_000f, 10_000f, 20_000f).forEach { frequency ->
            val x = xFor(frequency); drawLine(scheme.outlineVariant, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        val responsePath = Path()
        repeat(256) { index ->
            val ratio = index / 255f
            val frequency = minFrequency * 10f.pow(ratio * 3f)
            val response = displayedResponse.value[index]
            val point = Offset(xFor(frequency), yFor(response))
            if (index == 0) responsePath.moveTo(point.x, point.y) else responsePath.lineTo(point.x, point.y)
        }
        drawPath(responsePath, NothingRed.copy(alpha = .24f), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
        drawPath(responsePath, NothingRed, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        // Handles show editable band centres; the red curve above is the actual
        // combined response of every active biquad, not a polyline through them.
        settings.frequenciesHz.forEachIndexed { index, frequency ->
            val point = Offset(xFor(frequency), yFor(settings.gains.getOrElse(index) { 0f } * 12f + settings.preampDb))
            val active = settings.bandEnabled.getOrElse(index) { true }
            drawCircle(if (index == selectedBand) scheme.onSurface else NothingRed.copy(alpha = if (active) 1f else .3f), if (index == selectedBand) 8.dp.toPx() else 5.dp.toPx(), point)
        }
    }
}

private fun nearestBand(settings: EqualizerSettings, x: Float, width: Float): Int {
    val frequency = 20f * 10f.pow((x / width).coerceIn(0f, 1f) * 3f)
    return settings.frequenciesHz.indices.minByOrNull { abs(log10(settings.frequenciesHz[it].coerceAtLeast(20f)) - log10(frequency)) } ?: 0
}

@Composable
private fun ParametricBandControls(settings: EqualizerSettings, selectedBand: Int, viewModel: EqualizerViewModel, onSelect: (Int) -> Unit) {
    val index = selectedBand.coerceIn(0, settings.gains.lastIndex.coerceAtLeast(0))
    var typeMenu by remember(index) { mutableStateOf(false) }
    var bandMenu by remember { mutableStateOf(false) }
    val frequency = settings.frequenciesHz.getOrElse(index) { 1_000f }
    val gain = settings.gains.getOrElse(index) { 0f } * 12f
    val q = settings.q.getOrElse(index) { 1f }
    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { onSelect((index - 1).coerceAtLeast(0)) }, enabled = index > 0) { Text("‹") }
                Box(Modifier.weight(1f)) {
                    TextButton(onClick = { bandMenu = true }) { Text(tr("Band") + " " + (index + 1) + "/" + settings.gains.size, fontWeight = FontWeight.Bold) }
                    DropdownMenu(expanded = bandMenu, onDismissRequest = { bandMenu = false }) {
                        settings.gains.indices.forEach { band ->
                            DropdownMenuItem(text = { Text(tr("Band") + " " + (band + 1) + " · " + formatFrequency(settings.frequenciesHz[band].toInt()) + " Hz") },
                                onClick = { onSelect(band); bandMenu = false })
                        }
                    }
                }
                TextButton(onClick = { onSelect((index + 1).coerceAtMost(settings.gains.lastIndex)) }, enabled = index < settings.gains.lastIndex) { Text("›") }
                TextButton(onClick = { onSelect(settings.gains.lastIndex) }, enabled = index < settings.gains.lastIndex, modifier = Modifier.semantics { contentDescription = "Last filter" }) { Text("»") }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("Filter enabled"), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = settings.bandEnabled.getOrElse(index) { true }, onCheckedChange = { viewModel.setBandEnabled(index, it) })
            }
            AudioFxSlider(tr("Frequency"), "${frequency.toInt()} Hz", frequency, 20f..20_000f) { viewModel.setFrequency(index, it) }
            AudioFxSlider(tr("Gain"), "${if (gain >= 0) "+" else ""}${"%.1f".format(gain)} dB", gain, -12f..12f) { viewModel.setGain(index, it / 12f) }
            AudioFxSlider(tr("Q — bandwidth"), "${"%.2f".format(q)}", q, .1f..10f) { viewModel.setQ(index, it) }
            Box {
                Surface(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL }.displayName, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                        Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                    ParametricFilterType.entries.forEach { type ->
                        DropdownMenuItem(text = { Text(type.displayName) }, onClick = { viewModel.setFilterType(index, type); typeMenu = false })
                    }
                }
            }
        }
    }
}

private val ParametricFilterType.displayName: String
    get() = when (this) {
        ParametricFilterType.BELL -> trNow("Bell")
        ParametricFilterType.LOW_SHELF -> trNow("Low Shelf")
        ParametricFilterType.HIGH_SHELF -> trNow("High Shelf")
        ParametricFilterType.LOW_PASS -> trNow("Low Pass")
        ParametricFilterType.HIGH_PASS -> trNow("High Pass")
        ParametricFilterType.NOTCH -> trNow("Notch")
    }

@Composable
private fun EffectSwitch(label: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AudioFxSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(valueLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun VerticalBand(value: Float, label: String, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    var draft by remember(label) { mutableFloatStateOf(value) }
    var dragging by remember(label) { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) draft = value }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${if (draft >= 0f) "+" else ""}${(draft * 12).toInt()}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
        Canvas(
            Modifier.fillMaxWidth().height(180.dp)
                .pointerInput(label) {
                    detectTapGestures { point -> onChange((1f - 2f * point.y / size.height).coerceIn(-1f, 1f)) }
                }
                .pointerInput(label) {
                    detectDragGestures(
                        onDragStart = { point -> dragging = true; draft = (1f - 2f * point.y / size.height).coerceIn(-1f, 1f) },
                        onDragEnd = { onChange(draft); dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        change.consume()
                        draft = (1f - 2f * change.position.y / size.height).coerceIn(-1f, 1f)
                    }
                },
        ) {
            val x = size.width / 2f
            val thumbY = (1f - draft) * size.height / 2f
            drawLine(Color(0xFF353535), Offset(x, 0f), Offset(x, size.height), 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(NothingRed, Offset(x, thumbY), Offset(x, size.height), 6.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(NothingRed, radius = 10.dp.toPx(), center = Offset(x, thumbY))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
