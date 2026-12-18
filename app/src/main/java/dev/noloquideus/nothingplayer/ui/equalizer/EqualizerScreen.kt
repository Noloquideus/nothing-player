package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.ParametricFilterType
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var effectsTab by remember { mutableStateOf(false) }
    var presetMenu by remember { mutableStateOf(false) }
    var selectedBand by remember { mutableStateOf(0) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("EQUALIZER", "10-band · Player audio", onBack) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.padding(end = 6.dp).height(7.dp).fillMaxWidth(.02f).background(if (settings.enabled) NothingRed else Color.Gray, RoundedCornerShape(8.dp)))
                            Text(if (settings.enabled) "Processing active" else "Processing bypassed", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Surface(onClick = { viewModel.setEnabled(!settings.enabled) }, color = if (settings.enabled) NothingRed else NothingSurfaceHigh, shape = RoundedCornerShape(24.dp)) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PowerSettingsNew, null, tint = Color.White)
                            Text(if (settings.enabled) "ON" else "OFF", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("ENGINE", color = Color.Gray, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                val engines = listOf(
                    "Nothing DSP" to true,
                    "Android AudioFX" to true,
                    "FFmpeg Audio Engine" to false,
                    "JUCE DSP Engine" to false,
                    "FIR / Convolution Engine" to false,
                )
                var engineMenu by remember { mutableStateOf(false) }
                val currentEngine = if (settings.androidAudioFx) "Android AudioFX" else "Nothing DSP"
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
                                Text(currentEngine, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("ACTIVE ENGINE", color = NothingRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select engine", tint = Color.White)
                        }
                    }
                    DropdownMenu(expanded = engineMenu, onDismissRequest = { engineMenu = false }) {
                        engines.forEach { (label, implemented) ->
                            DropdownMenuItem(
                                enabled = implemented,
                                text = {
                                    Column {
                                        Text(label, fontWeight = FontWeight.Bold)
                                        if (!implemented) Text("SOON", color = NothingRed, style = MaterialTheme.typography.labelSmall)
                                    }
                                },
                                onClick = {
                                    if (implemented) {
                                        viewModel.setEngine(label == "Android AudioFX")
                                        engineMenu = false
                                    }
                                },
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Equalizer" to !effectsTab, "Effects" to effectsTab).forEach { (label, selected) ->
                        Surface(onClick = { effectsTab = label == "Effects" }, color = if (selected) NothingSurfaceHigh else Color.Transparent, shape = RoundedCornerShape(18.dp)) {
                            Text(label, Modifier.padding(horizontal = 16.dp, vertical = 9.dp), color = if (selected) Color.White else Color.Gray, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (!effectsTab) {
                    Text("Preset", color = Color.White, fontWeight = FontWeight.Bold)
                    Box {
                        Surface(onClick = { presetMenu = true }, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(22.dp)) {
                            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(settings.preset.name.lowercase().replaceFirstChar(Char::uppercase), Modifier.weight(1f), color = Color.White)
                                Icon(Icons.Default.ArrowDropDown, null, tint = Color.LightGray)
                            }
                        }
                        DropdownMenu(expanded = presetMenu, onDismissRequest = { presetMenu = false }) {
                            EqualizerPreset.entries.forEach { preset ->
                                DropdownMenuItem(text = { Text(preset.name.lowercase().replaceFirstChar(Char::uppercase)) }, onClick = { viewModel.setPreset(preset); presetMenu = false })
                            }
                        }
                    }
                } else if (settings.androidAudioFx) {
                    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                        Text("Android AudioFX uses the phone's system equalizer for this playback session. Band gains follow the selected preset and custom curve.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (!settings.parametric) {
                    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                        Text("Nothing DSP is currently in basic EQ mode. Select the custom engine again to enable the full effects chain.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    AudioFxSlider("Bass boost", "${settings.bassBoostDb.toInt()} dB", settings.bassBoostDb, 0f..6f, viewModel::setBassBoost)
                    EffectSwitch("Loudness", "Gentle low/high contour at low volume", settings.loudnessEnabled, viewModel::setLoudnessEnabled)
                    EffectSwitch("Dynamic bass", "Adaptive low-frequency reinforcement", settings.dynamicBassEnabled, viewModel::setDynamicBassEnabled)
                    EffectSwitch("Clarity", "Presence lift for vocals and instruments", settings.clarityEnabled, viewModel::setClarityEnabled)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) { Text("Compressor", style = MaterialTheme.typography.titleMedium); Text("2:1 · 20 ms attack · 150 ms release", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.compressorEnabled, onCheckedChange = viewModel::setCompressorEnabled)
                    }
                    if (settings.compressorEnabled) {
                        AudioFxSlider("Threshold", "${settings.compressorThresholdDb.toInt()} dB", settings.compressorThresholdDb, -36f..0f, viewModel::setCompressorThreshold)
                        AudioFxSlider("Ratio", "${"%.1f".format(settings.compressorRatio)}:1", settings.compressorRatio, 1f..6f, viewModel::setCompressorRatio)
                    }
                    AudioFxSlider("Stereo width", "${(settings.stereoWidth * 100).toInt()}%", settings.stereoWidth, .8f..1.2f, viewModel::setStereoWidth)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) { Text("Limiter", style = MaterialTheme.typography.titleMedium); Text("Dynamic peak protection · -1 dB ceiling", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Switch(checked = settings.limiterEnabled, onCheckedChange = viewModel::setLimiterEnabled)
                    }
                }
                if (!effectsTab) {
                    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(20.dp)) {
                        ParametricEqGraph(settings, selectedBand, { selectedBand = it }) { index, frequency, gain ->
                            viewModel.setFrequency(index, frequency)
                            viewModel.setGain(index, (gain / 12f).coerceIn(-1f, 1f))
                        }
                    }
                    ParametricBandControls(settings, selectedBand, viewModel)
                }
                if (!effectsTab) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    settings.gains.forEachIndexed { index, gain ->
                        VerticalBand(
                            value = gain,
                            label = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k").getOrElse(index) { "$index" },
                            onChange = { viewModel.setGain(index, it) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (!effectsTab) {
                    AudioFxSlider("Preamp", "${settings.preampDb.toInt()} dB", settings.preampDb, -12f..6f, viewModel::setPreamp)
                    Surface(onClick = { viewModel.setPreset(EqualizerPreset.FLAT) }, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(22.dp)) {
                        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, null, tint = Color.White)
                            Text("RESET EQ", Modifier.padding(start = 8.dp), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParametricEqGraph(
    settings: EqualizerSettings,
    selectedBand: Int,
    onSelect: (Int) -> Unit,
    onBandChange: (Int, Float, Float) -> Unit,
) {
    Canvas(
        Modifier.fillMaxWidth().height(220.dp).padding(18.dp)
            .pointerInput(settings.frequenciesHz, settings.gains) {
                fun frequencyAt(x: Float): Float {
                    val ratio = (x / size.width.toFloat()).coerceIn(0f, 1f)
                    return (20f * 10f.pow(ratio * 3f)).coerceIn(20f, 20_000f)
                }
                fun nearest(x: Float): Int = settings.frequenciesHz.indices.minByOrNull { index ->
                    abs(log10(settings.frequenciesHz[index].coerceAtLeast(20f)) - log10(frequencyAt(x)))
                } ?: 0
                detectTapGestures { point -> onSelect(nearest(point.x)) }
            }
            .pointerInput(settings.frequenciesHz, settings.gains) {
                var active = selectedBand
                detectDragGestures(
                    onDragStart = { point -> active = nearestBand(settings, point.x, size.width.toFloat()); onSelect(active) },
                    onDragEnd = { },
                ) { change, _ ->
                    change.consume()
                    val frequency = (20f * 10f.pow((change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * 3f)).coerceIn(20f, 20_000f)
                    val gain = (6f - change.position.y / size.height.toFloat() * 12f).coerceIn(-12f, 6f)
                    onBandChange(active, frequency, gain)
                }
            },
    ) {
        val minDb = -12f; val maxDb = 6f; val minFrequency = 20f; val maxFrequency = 20_000f
        fun xFor(frequency: Float): Float = (log10(frequency.coerceIn(minFrequency, maxFrequency) / minFrequency) / 3f) * size.width
        fun yFor(gain: Float): Float = ((maxDb - gain.coerceIn(minDb, maxDb)) / (maxDb - minDb)) * size.height
        repeat(4) { row ->
            val y = size.height * row / 3f
            drawLine(Color(0xFF353535), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        listOf(20f, 100f, 1_000f, 10_000f, 20_000f).forEach { frequency ->
            val x = xFor(frequency); drawLine(Color(0xFF292929), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        val path = Path()
        settings.frequenciesHz.forEachIndexed { index, frequency ->
            val point = Offset(xFor(frequency), yFor(settings.gains.getOrElse(index) { 0f } * 12f))
            if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, NothingRed.copy(alpha = .25f), style = Stroke(width = 8.dp.toPx()))
        drawPath(path, NothingRed, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        settings.frequenciesHz.forEachIndexed { index, frequency ->
            val point = Offset(xFor(frequency), yFor(settings.gains.getOrElse(index) { 0f } * 12f))
            val active = settings.bandEnabled.getOrElse(index) { true }
            drawCircle(if (index == selectedBand) Color.White else NothingRed.copy(alpha = if (active) 1f else .3f), if (index == selectedBand) 8.dp.toPx() else 5.dp.toPx(), point)
        }
    }
}

private fun nearestBand(settings: EqualizerSettings, x: Float, width: Float): Int {
    val frequency = 20f * 10f.pow((x / width).coerceIn(0f, 1f) * 3f)
    return settings.frequenciesHz.indices.minByOrNull { abs(log10(settings.frequenciesHz[it].coerceAtLeast(20f)) - log10(frequency)) } ?: 0
}

@Composable
private fun ParametricBandControls(settings: EqualizerSettings, selectedBand: Int, viewModel: EqualizerViewModel) {
    val index = selectedBand.coerceIn(0, settings.gains.lastIndex.coerceAtLeast(0))
    var typeMenu by remember(index) { mutableStateOf(false) }
    val frequency = settings.frequenciesHz.getOrElse(index) { 1_000f }
    val gain = settings.gains.getOrElse(index) { 0f } * 12f
    val q = settings.q.getOrElse(index) { 1f }
    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Band ${index + 1}", fontWeight = FontWeight.Bold)
                Switch(checked = settings.bandEnabled.getOrElse(index) { true }, onCheckedChange = { viewModel.setBandEnabled(index, it) })
            }
            AudioFxSlider("Frequency", "${frequency.toInt()} Hz", frequency, 20f..20_000f) { viewModel.setFrequency(index, it) }
            AudioFxSlider("Gain", "${if (gain >= 0) "+" else ""}${"%.1f".format(gain)} dB", gain, -12f..6f) { viewModel.setGain(index, it / 12f) }
            AudioFxSlider("Q — bandwidth", "${"%.2f".format(q)}", q, .1f..10f) { viewModel.setQ(index, it) }
            Box {
                Surface(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL }.displayName, Modifier.weight(1f), color = Color.White)
                        Icon(Icons.Default.ArrowDropDown, null, tint = Color.LightGray)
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
        ParametricFilterType.BELL -> "Bell"
        ParametricFilterType.LOW_SHELF -> "Low Shelf"
        ParametricFilterType.HIGH_SHELF -> "High Shelf"
        ParametricFilterType.LOW_PASS -> "Low Pass"
        ParametricFilterType.HIGH_PASS -> "High Pass"
        ParametricFilterType.NOTCH -> "Notch"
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
