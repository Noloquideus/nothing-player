package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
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
import kotlin.math.pow

private enum class AcousticLabTab { DEVICES, DISCOVER, PRESETS, GENERATOR, TARGET_CURVES, MEASUREMENTS, COMPARE, CONVOLUTION }

@Composable
fun DeviceProfilesScreen(repository: AudioDeviceProfileRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val selectedId by repository.selectedProfileId.collectAsStateWithLifecycle(initialValue = null)
    val output by repository.currentOutput.collectAsStateWithLifecycle(initialValue = null)
    val active by repository.activeProfile.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope(); val catalog = remember { DeviceProfileCatalogRepository() }
    var tab by remember { mutableStateOf(AcousticLabTab.DEVICES) }; var detailId by remember { mutableStateOf<String?>(null) }; var createOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }; var results by remember { mutableStateOf<List<RemoteDeviceProfile>>(emptyList()) }; var loading by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }; var importing by remember { mutableStateOf<String?>(null) }; var saveTarget by remember { mutableStateOf<RemoteDeviceProfile?>(null) }; var saveName by remember { mutableStateOf("") }
    var generatorOptions by remember { mutableStateOf(AutoEqRustNative.Options()) }
    LaunchedEffect(query) { if (query.trim().length < 2) { results = emptyList(); return@LaunchedEffect }; loading = true; runCatching { catalog.search(query) }.onSuccess { results = it }.onFailure { error = it.message }; loading = false }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) scope.launch { val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull(); if (!raw.isNullOrBlank()) repository.importProfile(uri.lastPathSegment?.substringAfterLast('/') ?: "Imported profile", raw) } }
    val generatorLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                repository.importMeasurement(uri.lastPathSegment?.substringAfterLast('/') ?: "Generated profile", raw, autoEqOptions = generatorOptions)
                tab = AcousticLabTab.PRESETS
            }
        }
    }
    val detail = profiles.firstOrNull { it.id == detailId }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(if (detail == null) "ACOUSTIC LAB" else "DEVICE PROFILE", "STUDIO · OUTPUT PROFILES", onBack = { if (detail != null) detailId = null else onBack() }) {
            if (detail != null) DeviceProfileDetail(detail, active?.id == detail.id, { scope.launch { repository.selectProfile(detail.id) } }, { scope.launch { repository.setAutoApply(detail.id, it) } }, { name, kind, strength -> scope.launch { repository.updateProfile(detail.id, name, kind, strength) } }, { scope.launch { repository.deleteProfile(detail.id); detailId = null } })
            else { DetectedOutput(output?.name ?: "Phone speaker", output?.kind ?: "speaker", active?.name ?: "Phone speaker"); AcousticLabTiles(tab, { tab = it }); when (tab) {
                AcousticLabTab.DEVICES -> DeviceList(profiles, selectedId, { createOpen = true }, { launcher.launch(arrayOf("text/*", "application/json", "application/octet-stream")) }, { detailId = it.id }, { scope.launch { repository.selectProfile(it.id) } }, { scope.launch { repository.deleteProfile(it) } })
                AcousticLabTab.PRESETS -> PresetLibrary(profiles, { detailId = it.id })
                AcousticLabTab.DISCOVER -> Discover(query, { query = it }, results, loading, error, importing, onSave = { result -> saveTarget = result; saveName = result.name })
                AcousticLabTab.GENERATOR -> AutoEqGenerator(generatorOptions, { generatorOptions = it }, { generatorLauncher.launch(arrayOf("text/*", "application/json", "application/octet-stream")) })
                AcousticLabTab.TARGET_CURVES -> TargetCurves()
                AcousticLabTab.MEASUREMENTS -> MeasurementLibrary(profiles)
                AcousticLabTab.COMPARE -> ProfileCompare(profiles)
                AcousticLabTab.CONVOLUTION -> ConvolutionInfo()
            } }
        }
    }
    if (createOpen) CreateVirtualDeviceDialog({ createOpen = false }, { name, kind -> scope.launch { val p = repository.createVirtualProfile(name, kind); createOpen = false; detailId = p.id } })
    saveTarget?.let { result ->
        AlertDialog(onDismissRequest = { saveTarget = null }, title = { Text("SAVE DEVICE") }, text = { OutlinedTextField(saveName, { saveName = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Device name") }) }, confirmButton = { Button(enabled = saveName.isNotBlank(), onClick = { scope.launch { importing = result.url; runCatching { repository.importProfile(saveName.trim(), catalog.download(result), result.kind) }.onFailure { error = it.message }; importing = null; saveTarget = null } }) { Text("SAVE") } }, dismissButton = { TextButton(onClick = { saveTarget = null }) { Text("CANCEL") } })
    }
}

@Composable private fun DetectedOutput(name: String, kind: String, active: String) { CardColumn { Text("DETECTED OUTPUT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(name, style = MaterialTheme.typography.titleLarge); Text("${kind.uppercase()} · LIVE", color = Color(0xFF61D69B)); HorizontalDivider(); Text("Active profile     $active", color = MaterialTheme.colorScheme.onSurfaceVariant); Text("Auto apply         Enabled", color = Color(0xFF61D69B)) } }

@Composable private fun AcousticLabTiles(selected: AcousticLabTab, onSelect: (AcousticLabTab) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AcousticLabTab.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tab ->
                    Surface(onClick = { onSelect(tab) }, modifier = Modifier.weight(1f), color = if (selected == tab) NothingRed.copy(alpha = .16f) else NothingSurface, shape = RoundedCornerShape(14.dp), border = if (selected == tab) androidx.compose.foundation.BorderStroke(1.dp, NothingRed) else null) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tab.name.replace('_', ' '), style = MaterialTheme.typography.titleSmall)
                            Text(when (tab) {
                                AcousticLabTab.DEVICES -> "Devices and auto profiles"
                                AcousticLabTab.DISCOVER -> "AutoEQ, OPRA, Spinorama"
                                AcousticLabTab.PRESETS -> "Correction library"
                                AcousticLabTab.GENERATOR -> "Create EQ from measurement"
                                AcousticLabTab.TARGET_CURVES -> "Edit desired frequency response"
                                AcousticLabTab.MEASUREMENTS -> "Original measurements"
                                AcousticLabTab.COMPARE -> "A/B profile comparison"
                                AcousticLabTab.CONVOLUTION -> "Impulse responses"
                            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable private fun TargetCurves() {
    var selected by remember { mutableStateOf("Harman Over-Ear") }
    CardColumn {
        Text("TARGET CURVES", style = MaterialTheme.typography.headlineSmall)
        Text("Select the reference used by the generator", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        listOf("Harman Over-Ear", "Harman In-Ear", "Flat Studio", "Predicted In-Room", "House Curve", "Custom Target").forEach { target ->
            FilterChip(selected == target, { selected = target }, label = { Text(target) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable private fun MeasurementLibrary(profiles: List<AudioDeviceProfile>) {
    CardColumn {
        Text("MEASUREMENTS", style = MaterialTheme.typography.headlineSmall)
        Text("Source responses stored with imported profiles", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        profiles.filter { it.source != DeviceProfileSource.BUILTIN }.forEach { profile ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) { Text(profile.name); Text(profile.source.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("${profile.settings.gains.size} filters", color = NothingRed)
            }
        }
    }
}

@Composable private fun ProfileCompare(profiles: List<AudioDeviceProfile>) {
    val available = profiles.filter { it.source != DeviceProfileSource.BUILTIN }
    var first by remember(available) { mutableStateOf(available.getOrNull(0)?.id) }
    var second by remember(available) { mutableStateOf(available.getOrNull(1)?.id ?: available.getOrNull(0)?.id) }
    CardColumn {
        Text("PROFILE COMPARE", style = MaterialTheme.typography.headlineSmall)
        Text("Compare calculated correction curves before applying a profile", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        listOf("A" to first, "B" to second).forEach { (label, selectedId) ->
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("$label · ${profiles.firstOrNull { it.id == selectedId }?.name ?: "No profile"}") }
                DropdownMenu(expanded, { expanded = false }) { available.forEach { profile -> DropdownMenuItem({ Text(profile.name) }, { if (label == "A") first = profile.id else second = profile.id; expanded = false }) } }
            }
        }
        val a = profiles.firstOrNull { it.id == first }
        val b = profiles.firstOrNull { it.id == second }
        if (a != null) ProfileCurve(a.settings)
        if (b != null) ProfileCurve(b.settings)
    }
}

@Composable private fun ConvolutionInfo() { CardColumn { Text("CONVOLUTION", style = MaterialTheme.typography.headlineSmall); Text("FIR impulse-response processing", color = MaterialTheme.colorScheme.onSurfaceVariant); Text("The realtime engine supports adaptive FIR lengths and preserves the selected correction chain."); Text("External WAV impulse import is ready for the next storage layer.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }

@Composable private fun DeviceList(profiles: List<AudioDeviceProfile>, selected: String?, onAdd: () -> Unit, onImport: () -> Unit, onOpen: (AudioDeviceProfile) -> Unit, onSelect: (AudioDeviceProfile) -> Unit, onDelete: (String) -> Unit) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("MY DEVICES", style = MaterialTheme.typography.titleMedium); OutlinedButton(onClick = onAdd) { Text("+ ADD") } }; profiles.forEach { p -> Surface(onClick = { onOpen(p) }, modifier = Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(14.dp)) { Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)) { Text(p.name, style = MaterialTheme.typography.titleSmall); Text("${p.deviceKind} · ${p.source.name}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }; FilterChip(selected == p.id, { onSelect(p) }, label = { Text(if (selected == p.id) "ACTIVE" else "USE") }) } } }; OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("IMPORT PROFILE") } }

@Composable private fun PresetLibrary(profiles: List<AudioDeviceProfile>, onOpen: (AudioDeviceProfile) -> Unit) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("SAVED PRESETS", style = MaterialTheme.typography.titleMedium); profiles.forEach { profile -> Surface(onClick = { onOpen(profile) }, modifier = Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(14.dp)) { Text(profile.name, style = MaterialTheme.typography.titleSmall); Text("${profile.source.name} · ${profile.settings.engine.displayName}", style = MaterialTheme.typography.bodySmall); ProfileCurve(profile.settings) } } } } }

@Composable private fun Discover(query: String, onQuery: (String) -> Unit, results: List<RemoteDeviceProfile>, loading: Boolean, error: String?, importing: String?, onSave: (RemoteDeviceProfile) -> Unit) { CardColumn { Text("DISCOVER", style = MaterialTheme.typography.headlineSmall); Text("Searches AutoEQ, OPRA and Spinorama", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall); OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search device") }); if (loading) CircularProgressIndicator(color = NothingRed); error?.let { Text(it, color = MaterialTheme.colorScheme.error) } }; results.forEach { r -> Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(14.dp)) { Column(Modifier.padding(14.dp)) { Text(r.name, style = MaterialTheme.typography.titleMedium); Text(r.source.label, color = MaterialTheme.colorScheme.onSurfaceVariant); Button(onClick = { onSave(r) }, enabled = importing == null) { Text(if (importing == r.url) "…" else "SAVE DEVICE") } } } } }

@Composable private fun AutoEqGenerator(
    options: AutoEqRustNative.Options,
    onOptions: (AutoEqRustNative.Options) -> Unit,
    onChooseMeasurement: () -> Unit,
) {
    CardColumn {
        Text("EQ GENERATOR", style = MaterialTheme.typography.headlineSmall)
        Text("AutoEQ Rust · safe preamp is calculated from the fitted response", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutoEqRustNative.Target.entries.forEach { target ->
                FilterChip(options.target == target, { onOptions(options.copy(target = target)) }, label = { Text(target.name) })
            }
        }
        Text("Filter count: ${options.filterCount}")
        Slider(options.filterCount.toFloat(), { onOptions(options.copy(filterCount = it.toInt().coerceIn(1, 16))) }, valueRange = 1f..16f, steps = 14)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Maximum boost"); Text("+${options.maxBoostDb.toInt()} dB", color = NothingRed) }
        Slider(options.maxBoostDb, { onOptions(options.copy(maxBoostDb = it)) }, valueRange = 1f..24f)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Sample rate"); Text("${options.sampleRate / 1000} kHz") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(44_100, 48_000, 96_000).forEach { rate -> FilterChip(options.sampleRate == rate, { onOptions(options.copy(sampleRate = rate)) }, label = { Text("${rate / 1000}k") }) }
        }
        Text("Maximum evaluations: ${options.maxEvaluations}")
        Slider(options.maxEvaluations.toFloat(), { onOptions(options.copy(maxEvaluations = it.toInt().coerceIn(100, 10_000))) }, valueRange = 100f..10_000f)
        Button(onClick = onChooseMeasurement, modifier = Modifier.fillMaxWidth()) { Text("IMPORT MEASUREMENT AND GENERATE") }
    }
}

@Composable private fun DeviceProfileDetail(p: AudioDeviceProfile, active: Boolean, onUse: () -> Unit, onAuto: (Boolean) -> Unit, onUpdate: (String, String, Float) -> Unit, onDelete: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var kind by remember(p.id) { mutableStateOf(p.deviceKind) }
    var strength by remember(p.id) { mutableFloatStateOf(p.correctionStrength) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CardColumn {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Device name") })
            Text("${kind.uppercase()} · ${p.source.name}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (active) "● ACTIVE" else "○ AVAILABLE", color = if (active) Color(0xFF61D69B) else MaterialTheme.colorScheme.onSurfaceVariant)
            ProfileCurve(p.settings, strength)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Correction strength")
                Text("${(strength * 100).toInt()}%", color = NothingRed)
            }
            Slider(strength, { strength = it }, valueRange = 0f..1f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = onUse) { Text("USE PROFILE") }; FilterChip(p.autoApply, { onAuto(!p.autoApply) }, label = { Text("AUTO APPLY") }) }
            Button(onClick = { onUpdate(name, kind, strength) }, modifier = Modifier.fillMaxWidth()) { Text("SAVE DEVICE") }
        }
        if (p.source != DeviceProfileSource.BUILTIN) OutlinedButton(onClick = onDelete, Modifier.fillMaxWidth()) { Text("REMOVE PROFILE") }
    }
}


@Composable private fun ProfileCurve(settings: EqualizerSettings, correctionStrength: Float? = null) {
    Canvas(Modifier.fillMaxWidth().height(100.dp).padding(vertical = 8.dp)) {
        drawLine(Color.DarkGray, androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2), 1f)
        fun curve(value: EqualizerSettings): Path = Path().also { path ->
            repeat(80) { i ->
                val x = size.width * i / 79f
                val hz = (20.0 * 1000.0.pow(i / 79.0)).toFloat()
                val db = FrequencyResponseCalculator.responseDb(value, hz)
                val y = size.height / 2f - (db / 24f).coerceIn(-1f, 1f) * size.height * .45f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        if (correctionStrength != null) {
            drawPath(curve(settings), Color.Gray, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
            drawPath(curve(settings.copy(gains = settings.gains.map { it * correctionStrength }, preampDb = settings.preampDb * correctionStrength, bassBoostDb = settings.bassBoostDb * correctionStrength)), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
        } else {
            drawPath(curve(settings), NothingRed, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
        }
    }
}

@Composable private fun CreateVirtualDeviceDialog(onDismiss: () -> Unit, onCreate: (String, String) -> Unit) { var name by remember { mutableStateOf("My device") }; var kind by remember { mutableStateOf("headphones") }; AlertDialog(onDismissRequest = onDismiss, title = { Text("CREATE DEVICE") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(name, { name = it }, label = { Text("Device name") }, singleLine = true); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("headphones", "speaker", "usb").forEach { FilterChip(kind == it, { kind = it }, label = { Text(it) }) } } } }, confirmButton = { Button(onClick = { onCreate(name, kind) }) { Text("CREATE") } }, dismissButton = { OutlinedButton(onClick = onDismiss) { Text("CANCEL") } }) }

@Composable private fun CardColumn(content: @Composable ColumnScope.() -> Unit) { Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(16.dp)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) } }
