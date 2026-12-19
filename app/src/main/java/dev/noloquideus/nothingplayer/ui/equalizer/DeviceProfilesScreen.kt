package dev.noloquideus.nothingplayer.ui.equalizer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfileRepository
import dev.noloquideus.nothingplayer.equalizer.DeviceCatalogSource
import dev.noloquideus.nothingplayer.equalizer.DeviceProfileCatalogRepository
import dev.noloquideus.nothingplayer.equalizer.RemoteDeviceProfile
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlinx.coroutines.launch

@Composable
fun DeviceProfilesScreen(repository: AudioDeviceProfileRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val profiles by repository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val selectedId by repository.selectedProfileId.collectAsStateWithLifecycle(initialValue = null)
    val output by repository.currentOutput.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val catalog = remember { DeviceProfileCatalogRepository() }
    var query by remember { mutableStateOf("") }
    var source by remember { mutableStateOf(DeviceCatalogSource.AUTO_EQ) }
    var remoteResults by remember { mutableStateOf<List<RemoteDeviceProfile>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query, source) {
        if (query.trim().length < 2) {
            remoteResults = emptyList()
            error = null
        } else {
            loading = true
            error = null
            runCatching { catalog.search(source, query) }
                .onSuccess { remoteResults = it }
                .onFailure { error = it.message ?: "Catalog unavailable"; remoteResults = emptyList() }
            loading = false
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported profile"
            val content = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!content.isNullOrBlank()) repository.importProfile(name, content)
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("DEVICE PROFILES", "EQ / DSP OUTPUT PRESETS", onBack) {
            LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("CURRENT OUTPUT", style = MaterialTheme.typography.labelMedium, color = NothingRed)
                            Text(output?.name ?: "Detecting…", style = MaterialTheme.typography.titleMedium)
                            Text(output?.kind?.uppercase() ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = selectedId == null, onClick = { scope.launch { repository.selectProfile(null) } }, label = { Text("AUTO") })
                                Button(onClick = { importer.launch(arrayOf("text/*", "application/json", "application/octet-stream")) }) { Text("IMPORT PROFILE") }
                            }
                        }
                    }
                }
                item {
                    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ONLINE CATALOGS", style = MaterialTheme.typography.titleMedium)
                            Text("Search and import a device profile from AutoEQ, OPRA or Spinorama.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search device") })
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DeviceCatalogSource.entries.forEach { item ->
                                    FilterChip(selected = source == item, onClick = { source = item }, label = { Text(item.label) })
                                }
                            }
                            if (loading) CircularProgressIndicator(color = NothingRed)
                            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            remoteResults.forEach { result ->
                                RemoteProfileRow(result, importing == result.url, onImport = {
                                    scope.launch {
                                        importing = result.url
                                        val label = "${result.source.label} · ${result.name}" + if (result.source == DeviceCatalogSource.SPINORAMA) ".frd" else ""
                                        runCatching { repository.importProfile(label, catalog.download(result)) }
                                            .onFailure { error = it.message ?: "Profile download failed" }
                                        importing = null
                                    }
                                })
                            }
                        }
                    }
                }
                item { Text("PROFILES", style = MaterialTheme.typography.titleMedium) }
                items(profiles, key = { it.id }, contentType = { "device-profile" }) { profile ->
                    DeviceProfileRow(profile, profile.id == selectedId, onSelect = { scope.launch { repository.selectProfile(profile.id) } }, onDelete = { scope.launch { repository.deleteProfile(profile.id) } })
                }
                item { Text("Supported imports: AutoEQ and OPRA parametric filters; Spinorama frequency measurements are converted to a conservative 10-band profile.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun RemoteProfileRow(profile: RemoteDeviceProfile, importing: Boolean, onImport: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(profile.name, style = MaterialTheme.typography.bodyMedium)
                Text(profile.source.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Button(onClick = onImport, enabled = !importing) { Text(if (importing) "…" else "IMPORT") }
        }
    }
}

@Composable
private fun DeviceProfileRow(profile: AudioDeviceProfile, selected: Boolean, onSelect: () -> Unit, onDelete: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(profile.name, style = MaterialTheme.typography.titleSmall)
                    Text("${profile.source.name} · ${profile.deviceKind}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                FilterChip(selected = selected, onClick = onSelect, label = { Text(if (selected) "ACTIVE" else "USE") })
            }
            Text("${profile.settings.gains.count { kotlin.math.abs(it) > 0.001f }} bands · preamp ${profile.settings.preampDb.toInt()} dB", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (profile.source.name != "BUILTIN") Button(onClick = onDelete) { Text("REMOVE") }
        }
    }
}
