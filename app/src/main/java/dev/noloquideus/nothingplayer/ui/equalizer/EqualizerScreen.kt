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
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val metrics by viewModel.signalMetrics.collectAsStateWithLifecycle()
    var effectsTab by remember { mutableStateOf(false) }
    var presetMenu by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("EQUALIZER", "10-band · Player audio", onBack) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("AudioFX", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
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
                SignalMonitor(metrics = metrics, active = settings.enabled)
                Surface(onClick = {}, modifier = Modifier.fillMaxWidth(), color = NothingSurfaceHigh, shape = RoundedCornerShape(24.dp)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Headphones, null, tint = Color.White)
                        Text("Phone speaker", Modifier.weight(1f).padding(start = 10.dp), color = Color.White)
                        Icon(Icons.Default.ArrowDropDown, null, tint = Color.LightGray)
                    }
                }
                Text("ENGINE", color = Color.Gray, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Media3 EQ" to !settings.parametric, "Nothing AudioFX" to settings.parametric).forEach { (label, selected) ->
                        Surface(onClick = { viewModel.setParametric(label == "Nothing AudioFX") }, modifier = Modifier.weight(1f), color = if (selected) NothingRed else NothingSurfaceHigh, shape = RoundedCornerShape(20.dp)) {
                            Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) { Text(label, color = Color.White, fontWeight = FontWeight.Bold) }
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
                } else if (!settings.parametric) {
                    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
                        Text("Effects are bypassed in Media3 EQ mode. Select Nothing AudioFX to enable the full DSP chain.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                if (!effectsTab) Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(20.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(160.dp).padding(20.dp)) {
                        val values = settings.gains
                        repeat(4) { row ->
                            val y = size.height * row / 3f
                            drawLine(Color(0xFF353535), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                        if (values.isNotEmpty()) {
                            val step = if (values.size > 1) size.width / (values.size - 1) else size.width
                            val path = Path()
                            values.forEachIndexed { index, gain ->
                                val point = Offset(index * step, size.height / 2f - gain * size.height * .38f)
                                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                            }
                            drawPath(path, NothingRed, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                            values.forEachIndexed { index, gain ->
                                drawCircle(NothingRed, radius = 5.dp.toPx(), center = Offset(index * step, size.height / 2f - gain * size.height * .38f))
                            }
                        }
                    }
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
private fun SignalMonitor(metrics: dev.noloquideus.nothingplayer.playback.AudioSignalMetrics, active: Boolean) {
    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Signal monitor", color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (!active) "BYPASS" else if (metrics.available) "LIVE" else "WAITING", color = if (active && metrics.available) Color(0xFF3FC98A) else Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
            SignalMeter("L", metrics.leftPeakDbfs, metrics.available && active)
            SignalMeter("R", metrics.rightPeakDbfs, metrics.available && active)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("−60 dBFS", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                Text("−12", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                Text("0", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MonitorMetric("Momentary", metrics.momentaryLufs.formatLufs(metrics.available && active), "LUFS")
                    MonitorMetric("Short-term", metrics.shortTermLufs.formatLufs(metrics.available && active), "LUFS")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MonitorMetric("True peak", metrics.truePeakDbtp.formatDb(metrics.available && active), "dBTP")
                    MonitorMetric("Gain reduction", if (metrics.available && active) "${"%.1f".format(metrics.gainReductionDb)}" else "--", "dB")
                }
            }
            Text(
                if (!active) "○ Processing bypassed" else if (metrics.clipping) "● Clipping detected" else "○ Limiter active · No clipping",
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
                val color = when {
                    index >= filled -> Color(0xFF2A2A2A)
                    index < 16 -> Color(0xFF3FC98A)
                    index < 20 -> Color(0xFFE9B63F)
                    else -> Color(0xFF303030)
                }
                Box(Modifier.weight(1f).height(10.dp).background(color, RoundedCornerShape(2.dp)))
            }
        }
        Text(if (active) levelDb.formatDb(true) else "--", color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}

private fun Float.formatDb(available: Boolean): String = if (available) "${"%.1f".format(this)}" else "--"
private fun Float?.formatLufs(available: Boolean): String = if (available && this != null) "${"%.1f".format(this)}" else "--"

@Composable
private fun RowScope.MonitorMetric(label: String, value: String, unit: String) {
    Column(Modifier.weight(1f)) {
        Text(label, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        Text(unit, color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
    }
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
