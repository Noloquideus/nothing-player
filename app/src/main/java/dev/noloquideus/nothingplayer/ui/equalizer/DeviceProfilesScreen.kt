package dev.noloquideus.nothingplayer.ui.equalizer

import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.visualEnvelope
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Waves
import dev.noloquideus.nothingplayer.ui.NavigationTile
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.DesignTile
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.*
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlin.math.pow
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private enum class AcousticLabTab { DEVICES, DISCOVER, PRESETS, GENERATOR, TARGET_CURVES, MEASUREMENTS, COMPARE, CONVOLUTION }

@Composable
fun DeviceProfilesScreen(repository: AudioDeviceProfileRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val measurements by repository.measurements.collectAsStateWithLifecycle(initialValue = emptyList())
    val selectedId by repository.selectedProfileId.collectAsStateWithLifecycle(initialValue = null)
    val output by repository.currentOutput.collectAsStateWithLifecycle(initialValue = null)
    val active by repository.activeProfile.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope(); val catalog = remember { DeviceProfileCatalogRepository() }
    var tab by remember { mutableStateOf(AcousticLabTab.DEVICES) }; var detailId by remember { mutableStateOf<String?>(null) }; var createOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }; var results by remember { mutableStateOf<List<RemoteDeviceProfile>>(emptyList()) }; var loading by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }; var importing by remember { mutableStateOf<String?>(null) }; var saveTarget by remember { mutableStateOf<RemoteDeviceProfile?>(null) }; var saveName by remember { mutableStateOf("") }
    var generatorOptions by remember { mutableStateOf(AutoEqRustNative.Options()) }
    LaunchedEffect(repository) { generatorOptions = repository.generatorOptions.first() }
    var pendingMeasurement by remember { mutableStateOf<DeviceProfileImporter.MeasurementData?>(null) }
    var pendingOptions by remember { mutableStateOf(AutoEqRustNative.Options()) }
    var generatorBusy by remember { mutableStateOf(false) }
    var generatorError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(output?.name, output?.kind) {
        if (query.isBlank() && output != null && output?.kind != "speaker" && output?.name?.isNotBlank() == true) query = output!!.name
    }
    LaunchedEffect(query) {
        if (query.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        loading = true; error = null
        runCatching { catalog.search(query) }.onSuccess { results = it }.onFailure { error = it.message }
        loading = false
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) scope.launch {
        runCatching {
            val raw = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }
                ?: error(trNow("Could not read the selected preset"))
            repository.importProfile(uri.lastPathSegment?.substringAfterLast('/') ?: trNow("Imported profile"), raw)
        }.onFailure { error = it.message ?: trNow("Preset import failed") }
    } }
    val generatorLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            generatorBusy = true
            generatorError = null
            val options = generatorOptions
            runCatching {
                withContext(Dispatchers.IO) {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error(trNow("Could not read the selected measurement"))
                    DeviceProfileImporter.parseMeasurementData(uri.lastPathSegment?.substringAfterLast('/') ?: trNow("Generated profile"), raw, options)
                }
            }.onSuccess { pendingMeasurement = it; pendingOptions = options }
                .onFailure { generatorError = it.message ?: trNow("AutoEQ could not generate a safe correction") }
            generatorBusy = false
        }
    }
    val detail = profiles.firstOrNull { it.id == detailId }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(if (detail == null) "ACOUSTIC LAB" else "DEVICE PROFILE", "STUDIO · OUTPUT PROFILES", onBack = {
            when {
                detail != null -> detailId = null
                tab != AcousticLabTab.DEVICES -> tab = AcousticLabTab.DEVICES
                else -> onBack()
            }
        }) {
            if (detail != null) DeviceProfileDetail(detail, active?.id == detail.id, { scope.launch { repository.selectProfile(detail.id) } }, { scope.launch { repository.setAutoApply(detail.id, it) } }, { scope.launch { repository.setCorrectionEnabled(detail.id, it) } }, { name, kind, strength -> scope.launch { repository.updateProfile(detail.id, name, kind, strength) } }, { scope.launch { repository.deleteProfile(detail.id); detailId = null } })
            else { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                error?.let { message -> Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = { error = null }) { Text(tr("CLOSE")) }
                    }
                } }
                if (tab == AcousticLabTab.DEVICES) {
                    DetectedOutput(output?.name ?: tr("Phone speaker"), output?.kind ?: "speaker", active?.name ?: tr("Phone speaker"))
                    AcousticLabTiles(tab, { tab = it })
                } else {
                    Text(tab.name.replace('_', ' '), style = MaterialTheme.typography.titleMedium, color = NothingRed)
                }
                when (tab) {
                AcousticLabTab.DEVICES -> DeviceList(profiles, selectedId, { createOpen = true }, { launcher.launch(arrayOf("text/*", "application/json", "application/octet-stream")) }, { detailId = it.id }, { scope.launch { repository.selectProfile(it.id) } }, { scope.launch { repository.deleteProfile(it) } })
                AcousticLabTab.PRESETS -> PresetLibrary(profiles, { detailId = it.id })
                AcousticLabTab.DISCOVER -> Discover(query, { query = it }, results, loading, error, importing, onSave = { result -> saveTarget = result; saveName = result.name })
                AcousticLabTab.GENERATOR -> {
                    AutoEqGenerator(generatorOptions, { options -> generatorOptions = options; scope.launch { repository.saveGeneratorOptions(options) } }, { generatorLauncher.launch(arrayOf("text/*", "application/json", "application/octet-stream")) })
                    if (generatorBusy) CircularProgressIndicator()
                    generatorError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                AcousticLabTab.TARGET_CURVES -> TargetCurves(generatorOptions, { options -> generatorOptions = options; scope.launch { repository.saveGeneratorOptions(options) } })
                AcousticLabTab.MEASUREMENTS -> MeasurementLibrary(
                    profiles = profiles,
                    measurements = measurements,
                    onRename = { id, name -> scope.launch { repository.renameMeasurement(id, name) } },
                    onDelete = { id -> scope.launch { repository.deleteMeasurement(id) } },
                    onRegenerate = { id -> scope.launch { runCatching { repository.regenerateMeasurement(id) }.onFailure { error = it.message } } },
                )
                AcousticLabTab.COMPARE -> ProfileCompare(profiles)
                AcousticLabTab.CONVOLUTION -> ConvolutionInfo()
                }
            } }
        }
    }
    if (createOpen) CreateVirtualDeviceDialog({ createOpen = false }, { name, kind -> scope.launch { val p = repository.createVirtualProfile(name, kind); createOpen = false; detailId = p.id } })
    pendingMeasurement?.let { measurement ->
        AlertDialog(
            onDismissRequest = { pendingMeasurement = null },
            title = { Text(tr("AUTOEQ PREVIEW")) },
            text = { Column {
                Text(measurement.name)
                Text("${measurement.profile.settings.gains.size} filters · Preamp ${"%.1f".format(measurement.profile.settings.preampDb)} dB")
                Text("${measurement.pairs.size} measurement points · ${pendingOptions.sampleRate / 1000} kHz")
                ProfileCurve(measurement.profile.settings)
                Text(tr("Save this correction to the preset library?"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } },
            confirmButton = { Button(onClick = { scope.launch {
                runCatching { repository.saveGeneratedMeasurement(measurement, autoEqOptions = pendingOptions) }
                    .onSuccess { pendingMeasurement = null; tab = AcousticLabTab.PRESETS }
                    .onFailure { generatorError = it.message; pendingMeasurement = null }
            } }) { Text(tr("SAVE PRESET")) } },
            dismissButton = { TextButton(onClick = { pendingMeasurement = null }) { Text(tr("CANCEL")) } },
        )
    }
    saveTarget?.let { result ->
        AlertDialog(onDismissRequest = { saveTarget = null }, title = { Text(tr("SAVE DEVICE")) }, text = { OutlinedTextField(saveName, { saveName = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Device name")) }) }, confirmButton = { Button(enabled = saveName.isNotBlank(), onClick = { scope.launch { importing = result.url; runCatching { repository.importProfile(saveName.trim(), catalog.download(result), result.kind) }.onFailure { error = it.message }; importing = null; saveTarget = null } }) { Text(tr("SAVE")) } }, dismissButton = { TextButton(onClick = { saveTarget = null }) { Text(tr("CANCEL")) } })
    }
}

@Composable private fun DetectedOutput(name: String, kind: String, active: String) { CardColumn { Text(tr("DETECTED OUTPUT"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(name, style = MaterialTheme.typography.titleLarge); Text("${kind.uppercase()} · LIVE", color = Color(0xFF61D69B)); HorizontalDivider(); Text("Active profile     $active", color = MaterialTheme.colorScheme.onSurfaceVariant); Text(tr("Auto apply         Enabled"), color = Color(0xFF61D69B)) } }

@Composable private fun AcousticLabTiles(selected: AcousticLabTab, onSelect: (AcousticLabTab) -> Unit) {
    val theme = LocalDesignState.current.active
    val columns = theme.columns.coerceIn(1, 3)
    Column(verticalArrangement = Arrangement.spacedBy(theme.spacing.dp)) {
        AcousticLabTab.entries.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(theme.spacing.dp)) {
                row.forEach { tab ->
                    val (title, subtitle, icon) = when (tab) {
                        AcousticLabTab.DEVICES -> Triple(tr("Devices"), tr("Devices and auto profiles"), Icons.Default.Headphones)
                        AcousticLabTab.DISCOVER -> Triple(tr("Discover"), tr("AutoEQ, OPRA, Spinorama"), Icons.Default.Search)
                        AcousticLabTab.PRESETS -> Triple(tr("Presets"), tr("Correction library"), Icons.Default.GraphicEq)
                        AcousticLabTab.GENERATOR -> Triple(tr("Generator"), tr("Create EQ from measurement"), Icons.Default.Tune)
                        AcousticLabTab.TARGET_CURVES -> Triple(tr("Target curves"), tr("Choose optimizer target"), Icons.Default.MusicNote)
                        AcousticLabTab.MEASUREMENTS -> Triple(tr("Measurements"), tr("Original measurements"), Icons.Default.Equalizer)
                        AcousticLabTab.COMPARE -> Triple(tr("Compare"), tr("A/B profile comparison"), Icons.Default.CompareArrows)
                        AcousticLabTab.CONVOLUTION -> Triple(tr("Convolution"), tr("Impulse responses"), Icons.Default.Waves)
                    }
                    val tile = theme.resolveTile(DesignTile.HUB_ACOUSTIC, title).copy(title = title)
                    val styled = if (selected == tab) tile.copy(surface = lerp(tile.surface, tile.accent, .10f)) else tile
                    NavigationTile(styled, subtitle, icon, Modifier.weight(1f), { onSelect(tab) }, compact = row.size == 1)
                }
                if (row.size > 1) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable private fun TargetCurves(options: AutoEqRustNative.Options, onOptions: (AutoEqRustNative.Options) -> Unit) {
    val targets = listOf(
        tr("Headphone target") to AutoEqRustNative.Target.HEADPHONES,
        tr("Speaker target") to AutoEqRustNative.Target.SPEAKER,
        tr("Room target") to AutoEqRustNative.Target.ROOM,
    )
    CardColumn {
        Text(tr("TARGET CURVES"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("Select the actual AutoEQ loss profile used by the generator"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        targets.forEach { (target, nativeTarget) ->
            FilterChip(options.target == nativeTarget, { onOptions(options.copy(target = nativeTarget)) }, label = { Text(target) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable private fun MeasurementLibrary(
    profiles: List<AudioDeviceProfile>,
    measurements: List<AcousticMeasurement>,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onRegenerate: (String) -> Unit,
) {
    CardColumn {
        Text(tr("MEASUREMENTS"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("Original responses are stored separately and can be used to regenerate a profile"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (measurements.isEmpty()) Text(tr("No imported measurements yet"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        measurements.forEach { measurement ->
            var editName by remember(measurement.id, measurement.name) { mutableStateOf(measurement.name) }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(editName, { editName = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Measurement name")) })
                Text("${measurement.sourceFormat} · ${measurement.frequenciesHz.size} points", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MeasurementCurve(measurement.frequenciesHz.zip(measurement.responseDb))
                measurement.generatedProfileId?.let { id ->
                    profiles.firstOrNull { it.id == id }?.let { Text("Generated correction: ${it.settings.gains.size} filters", style = MaterialTheme.typography.bodySmall) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onRename(measurement.id, editName) }, modifier = Modifier.weight(1f)) { Text(tr("RENAME")) }
                    OutlinedButton(onClick = { onRegenerate(measurement.id) }, modifier = Modifier.weight(1f)) { Text(tr("REGENERATE")) }
                    TextButton(onClick = { onDelete(measurement.id) }) { Text(tr("DELETE")) }
                }
            }
        }
        HorizontalDivider()
        profiles.filter { it.source != DeviceProfileSource.BUILTIN }.forEach { profile ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) { Text(profile.name); Text(profile.source.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("${profile.settings.gains.size} filters", color = NothingRed)
            }
        }
    }
}

@Composable private fun MeasurementCurve(points: List<Pair<Float, Float>>) {
    val valid = points.filter { it.first.isFinite() && it.second.isFinite() && it.first in 20f..20_000f }.distinctBy { it.first }.sortedBy { it.first }
    if (valid.size < 2) { Text(tr("Measurement has no valid frequency response"), color = MaterialTheme.colorScheme.error); return }
    val minDb = valid.minOf { it.second }.let { kotlin.math.floor(it - 2f) }
    val maxDb = valid.maxOf { it.second }.let { kotlin.math.ceil(it + 2f) }.coerceAtLeast(minDb + 1f)
    val scheme = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(130.dp).padding(vertical = 8.dp)) {
        fun x(hz: Float) = ((kotlin.math.ln(hz.toDouble()) - kotlin.math.ln(20.0)) / (kotlin.math.ln(20_000.0) - kotlin.math.ln(20.0)) * size.width).toFloat()
        fun y(db: Float) = size.height - ((db - minDb) / (maxDb - minDb)).coerceIn(0f, 1f) * size.height
        for (i in 0..4) {
            val yy = size.height * i / 4f
            drawLine(scheme.outlineVariant.copy(alpha = .45f), androidx.compose.ui.geometry.Offset(0f, yy), androidx.compose.ui.geometry.Offset(size.width, yy), 1f)
        }
        val path = Path()
        valid.forEachIndexed { index, pair ->
            val point = androidx.compose.ui.geometry.Offset(x(pair.first), y(pair.second))
            if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        drawPath(path, NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(tr("20 Hz"), style = MaterialTheme.typography.labelSmall)
        Text("Measured SPL: ${"%.1f".format(minDb + 2f)} … ${"%.1f".format(maxDb - 2f)} dB", style = MaterialTheme.typography.labelSmall)
        Text(tr("20 kHz"), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun ProfileCompare(profiles: List<AudioDeviceProfile>) {
    val available = profiles.filter { it.source != DeviceProfileSource.BUILTIN }
    var first by remember(available) { mutableStateOf(available.getOrNull(0)?.id) }
    var second by remember(available) { mutableStateOf(available.getOrNull(1)?.id ?: available.getOrNull(0)?.id) }
    CardColumn {
        Text(tr("PROFILE COMPARE"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("Compare calculated correction curves before applying a profile"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        listOf("A" to first, "B" to second).forEach { (label, selectedId) ->
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("$label · ${profiles.firstOrNull { it.id == selectedId }?.name ?: "No profile"}") }
                DropdownMenu(expanded, { expanded = false }) { available.forEach { profile -> DropdownMenuItem({ Text(profile.name) }, { if (label == "A") first = profile.id else second = profile.id; expanded = false }) } }
            }
        }
        val a = profiles.firstOrNull { it.id == first }
        val b = profiles.firstOrNull { it.id == second }
        if (a != null || b != null) ProfileComparisonChart(a?.settings, b?.settings)
    }
}

@Composable private fun ProfileComparisonChart(a: EqualizerSettings?, b: EqualizerSettings?) {
    var mode by remember { mutableStateOf("A+B") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("A", "A+B", "B", tr("Difference")).forEach { value ->
            FilterChip(mode == value, { mode = value }, label = { Text(value) })
        }
    }
    val scheme = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(180.dp).padding(vertical = 8.dp)) {
        drawLine(scheme.outlineVariant, androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2), 1f)
        fun path(settings: EqualizerSettings?, difference: EqualizerSettings? = null): Path = Path().also { p ->
            repeat(96) { index ->
                val x = size.width * index / 95f
                val hz = (20.0 * 1000.0.pow(index / 95.0)).toFloat()
                val value = (settings?.let { FrequencyResponseCalculator.responseDb(it, hz) } ?: 0f) -
                    (difference?.let { FrequencyResponseCalculator.responseDb(it, hz) } ?: 0f)
                val y = size.height / 2f - (value / 24f).coerceIn(-1f, 1f) * size.height * .45f
                if (index == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
        }
        when (mode) {
            "A" -> a?.let { drawPath(path(it), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(3f)) }
            "B" -> b?.let { drawPath(path(it), scheme.onSurfaceVariant, style = androidx.compose.ui.graphics.drawscope.Stroke(3f)) }
            "Difference" -> if (a != null && b != null) drawPath(path(a, b), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
            else -> {
                a?.let { drawPath(path(it), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(3f)) }
                b?.let { drawPath(path(it), scheme.onSurfaceVariant, style = androidx.compose.ui.graphics.drawscope.Stroke(3f)) }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(tr("Preamp"), style = MaterialTheme.typography.bodySmall)
        Text("A ${a?.preampDb?.let { "%.1f dB".format(it) } ?: "—"}   B ${b?.preampDb?.let { "%.1f dB".format(it) } ?: "—"}", style = MaterialTheme.typography.bodySmall)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(tr("Filters"), style = MaterialTheme.typography.bodySmall)
        Text("A ${a?.gains?.size ?: 0}   B ${b?.gains?.size ?: 0}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun ConvolutionInfo() { CardColumn { Text(tr("CONVOLUTION"), style = MaterialTheme.typography.headlineSmall); Text(tr("FIR impulse-response processing"), color = MaterialTheme.colorScheme.onSurfaceVariant); Text(tr("The realtime engine supports adaptive FIR lengths and preserves the selected correction chain.")); Text(tr("External WAV impulse import is ready for the next storage layer."), color = MaterialTheme.colorScheme.onSurfaceVariant) } }

@Composable private fun DeviceList(profiles: List<AudioDeviceProfile>, selected: String?, onAdd: () -> Unit, onImport: () -> Unit, onOpen: (AudioDeviceProfile) -> Unit, onSelect: (AudioDeviceProfile) -> Unit, onDelete: (String) -> Unit) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("MY DEVICES", style = MaterialTheme.typography.titleMedium); OutlinedButton(onClick = onAdd) { Text("+ ADD") } }; profiles.forEach { p -> Surface(onClick = { onOpen(p) }, modifier = Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(14.dp)) { Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(p.name, style = MaterialTheme.typography.titleSmall); Text("${p.deviceKind} · ${p.source.name}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }; FilterChip(selected == p.id, { onSelect(p) }, label = { Text(if (selected == p.id) "ACTIVE" else "USE") }) } } }; OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("IMPORT PROFILE") } }

@Composable private fun PresetLibrary(profiles: List<AudioDeviceProfile>, onOpen: (AudioDeviceProfile) -> Unit) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(tr("SAVED PRESETS"), style = MaterialTheme.typography.titleMedium); profiles.forEach { profile -> Surface(onClick = { onOpen(profile) }, modifier = Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(14.dp)) { Text(profile.name, style = MaterialTheme.typography.titleSmall); Text("${profile.source.name} · ${profile.settings.engine.displayName}", style = MaterialTheme.typography.bodySmall); ProfileCurve(profile.settings) } } } } }

@Composable private fun Discover(query: String, onQuery: (String) -> Unit, results: List<RemoteDeviceProfile>, loading: Boolean, error: String?, importing: String?, onSave: (RemoteDeviceProfile) -> Unit) { CardColumn { Text("DISCOVER", style = MaterialTheme.typography.headlineSmall); Text("Searches AutoEQ, OPRA and Spinorama", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall); OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search device") }); if (loading) CircularProgressIndicator(color = NothingRed); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } }; results.forEach { r -> Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(14.dp)) { Text(r.name, style = MaterialTheme.typography.titleMedium); Text(r.source.label, color = MaterialTheme.colorScheme.onSurfaceVariant); Button(onClick = { onSave(r) }, enabled = importing == null) { Text(if (importing == r.url) "…" else "SAVE DEVICE") } } } } }

@Composable private fun AutoEqGenerator(
    options: AutoEqRustNative.Options,
    onOptions: (AutoEqRustNative.Options) -> Unit,
    onChooseMeasurement: () -> Unit,
) {
    CardColumn {
        Text(tr("EQ GENERATOR"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("AutoEQ Rust · safe preamp is calculated from the fitted response"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutoEqRustNative.Target.entries.forEach { target ->
                val label = when (target) {
                    AutoEqRustNative.Target.HEADPHONES -> tr("Headphones")
                    AutoEqRustNative.Target.SPEAKER -> tr("Speaker")
                    AutoEqRustNative.Target.ROOM -> tr("Asymmetric")
                }
                FilterChip(options.target == target, { onOptions(options.copy(target = target)) }, label = { Text(label) })
            }
        }
        Text("Filter count: ${options.filterCount}")
        Slider(options.filterCount.toFloat(), { onOptions(options.copy(filterCount = it.toInt().coerceIn(1, 16))) }, valueRange = 1f..16f, steps = 14)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(tr("Maximum boost")); Text("+${options.maxBoostDb.toInt()} dB", color = NothingRed) }
        Slider(options.maxBoostDb.coerceIn(1f, 12f), { onOptions(options.copy(maxBoostDb = it)) }, valueRange = 1f..12f)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(tr("Sample rate")); Text("${options.sampleRate / 1000} kHz") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(44_100, 48_000, 96_000).forEach { rate -> FilterChip(options.sampleRate == rate, { onOptions(options.copy(sampleRate = rate)) }, label = { Text("${rate / 1000}k") }) }
        }
        Text("Maximum evaluations: ${options.maxEvaluations}")
        Slider(options.maxEvaluations.toFloat(), { onOptions(options.copy(maxEvaluations = it.toInt().coerceIn(100, 10_000))) }, valueRange = 100f..10_000f)
        Button(onClick = onChooseMeasurement, modifier = Modifier.fillMaxWidth()) { Text(tr("IMPORT MEASUREMENT AND GENERATE")) }
    }
}

@Composable private fun DeviceProfileDetail(p: AudioDeviceProfile, active: Boolean, onUse: () -> Unit, onAuto: (Boolean) -> Unit, onCorrection: (Boolean) -> Unit, onUpdate: (String, String, Float) -> Unit, onDelete: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var kind by remember(p.id) { mutableStateOf(p.deviceKind) }
    var strength by remember(p.id) { mutableFloatStateOf(p.correctionStrength) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CardColumn {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Device name")) })
            Text("${kind.uppercase()} · ${p.source.name}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (active) tr("● ACTIVE") else tr("○ AVAILABLE"), color = if (active) Color(0xFF61D69B) else MaterialTheme.colorScheme.onSurfaceVariant)
            ProfileCurve(p.settings, strength)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("Correction strength"))
                Text("${(strength * 100).toInt()}%", color = NothingRed)
            }
            Slider(strength, { strength = it }, valueRange = 0f..1f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = onUse) { Text(tr("USE PROFILE")) }; FilterChip(p.correctionEnabled, { onCorrection(!p.correctionEnabled) }, label = { Text(tr("DEVICE CORRECTION")) }) }
            if (!p.isVirtual) FilterChip(p.autoApply, { onAuto(!p.autoApply) }, label = { Text(tr("AUTO APPLY")) })
            Button(onClick = { onUpdate(name, kind, strength) }, modifier = Modifier.fillMaxWidth()) { Text(tr("SAVE DEVICE")) }
        }
        if (p.source != DeviceProfileSource.BUILTIN) OutlinedButton(onClick = onDelete, Modifier.fillMaxWidth()) { Text("REMOVE PROFILE") }
    }
}


@Composable private fun ProfileCurve(settings: EqualizerSettings, correctionStrength: Float? = null) {
    fun samples(value: EqualizerSettings) = List(80) { i ->
        FrequencyResponseCalculator.responseDb(value, (20.0 * 1000.0.pow(i / 79.0)).toFloat())
    }
    val raw = remember(settings) { samples(settings) }
    val corrected = remember(settings, correctionStrength) {
        if (correctionStrength == null) raw else samples(settings.copy(
            gains = settings.gains.map { it * correctionStrength },
            preampDb = settings.preampDb * correctionStrength,
            bassBoostDb = settings.bassBoostDb * correctionStrength,
        ))
    }
    val originalDisplay = visualEnvelope(MotionEffect.STUDIO_ACOUSTIC, raw, epsilon = .01f)
    val correctedDisplay = visualEnvelope(MotionEffect.STUDIO_ACOUSTIC, corrected, epsilon = .01f)
    val scheme = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(100.dp).padding(vertical = 8.dp)) {
        drawLine(scheme.outlineVariant, androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2), 1f)
        fun curve(values: List<Float>): Path = Path().also { path ->
            repeat(80) { i ->
                val x = size.width * i / 79f
                val db = values[i]
                val y = size.height / 2f - (db / 24f).coerceIn(-1f, 1f) * size.height * .45f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        if (correctionStrength != null) {
            drawPath(curve(originalDisplay.value), scheme.onSurfaceVariant, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            drawPath(curve(correctedDisplay.value), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
        } else {
            drawPath(curve(originalDisplay.value), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
        }
    }
}

@Composable private fun CreateVirtualDeviceDialog(onDismiss: () -> Unit, onCreate: (String, String) -> Unit) { var name by remember { mutableStateOf("My device") }; var kind by remember { mutableStateOf("headphones") }; AlertDialog(onDismissRequest = onDismiss, title = { Text("CREATE DEVICE") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(name, { name = it }, label = { Text("Device name") }, singleLine = true); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("headphones", "speaker", "usb").forEach { FilterChip(kind == it, { kind = it }, label = { Text(it) }) } } } }, confirmButton = { Button(onClick = { onCreate(name, kind) }) { Text("CREATE") } }, dismissButton = { OutlinedButton(onClick = onDismiss) { Text("CANCEL") } }) }

@Composable private fun CardColumn(content: @Composable ColumnScope.() -> Unit) { Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(16.dp)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) } }
