package dev.noloquideus.nothingplayer.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionSource
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(
    libraryViewModel: LibraryViewModel,
    onBack: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenWrapped: () -> Unit,
    progressBarSettings: ProgressBarSettingsRepository,
    recognitionRepository: RecognitionRepository,
    onOpenDeviceProfiles: () -> Unit,
    onOpenIntegrations: () -> Unit,
) {
    var languageOpen by remember { mutableStateOf(false) }
    var protectionOpen by remember { mutableStateOf(false) }
    var progressOpen by remember { mutableStateOf(false) }
    var shazamOpen by remember { mutableStateOf(false) }
    var comingSoonOpen by remember { mutableStateOf(false) }
    BackHandler {
        when {
            languageOpen -> languageOpen = false
            progressOpen -> progressOpen = false
            shazamOpen -> shazamOpen = false
            comingSoonOpen -> comingSoonOpen = false
            else -> onBack()
        }
    }
    val progress by progressBarSettings.settings.collectAsStateWithLifecycle(initialValue = dev.noloquideus.nothingplayer.progress.ProgressBarSettings())
    val protectionBusy by libraryViewModel.libraryProtectionBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val exportFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) libraryViewModel.exportLibrary(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(if (languageOpen) "LANGUAGE" else if (progressOpen) "PROGRESS BAR" else if (shazamOpen) "SHAZAM" else if (comingSoonOpen) "COMING SOON" else "SETTINGS", onBack = { when { languageOpen -> languageOpen = false; progressOpen -> progressOpen = false; shazamOpen -> shazamOpen = false; comingSoonOpen -> comingSoonOpen = false; else -> onBack() } }) {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (shazamOpen) {
                    ShazamSettingsContent(recognitionRepository)
                } else if (comingSoonOpen) {
                    ComingSoonContent()
                } else if (progressOpen) {
                    Text("GLOBAL STYLE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Use global style when no local override exists")
                        androidx.compose.material3.Switch(progress.useGlobal, { scope.launch { progressBarSettings.setUseGlobal(it) } })
                    }
                    Text("SEGMENTS", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProgressSegmentStyle.entries.forEach { item ->
                            androidx.compose.material3.FilterChip(progress.segmentStyle == item, { scope.launch { progressBarSettings.setSegmentStyle(item) } }, label = { Text(item.name) })
                        }
                    }
                    Text("PROGRESS STYLE", style = MaterialTheme.typography.titleMedium)
                    ProgressBarStyle.entries.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { item ->
                                androidx.compose.material3.FilterChip(progress.barStyle == item, { scope.launch { progressBarSettings.setBarStyle(item) } }, label = { Text(item.name) }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    Text("The global style is used unless a track or playlist overrides it.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (languageOpen) {
                    Button(onClick = { }, modifier = Modifier.fillMaxWidth()) {
                        Text("РУССКИЙ", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { }, modifier = Modifier.fillMaxWidth()) {
                        Text("ENGLISH", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(onClick = onOpenRemote, modifier = Modifier.fillMaxWidth()) { Text("ONLINE LISTENING") }
                    Button(onClick = onOpenWrapped, modifier = Modifier.fillMaxWidth()) { Text("LISTENING HISTORY") }
                    Button(onClick = { protectionOpen = true }, enabled = !protectionBusy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (protectionBusy) "LIBRARY BUSY…" else "BACKUP LIBRARY")
                    }
                    Button(onClick = { languageOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("LANGUAGE", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { progressOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("PROGRESS BAR", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { shazamOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("SHAZAM", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = onOpenDeviceProfiles, modifier = Modifier.fillMaxWidth()) {
                        Text("DEVICE PROFILES", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = onOpenIntegrations, modifier = Modifier.fillMaxWidth()) {
                        Text("INTEGRATIONS", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { comingSoonOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("COMING SOON", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (protectionOpen) {
        AlertDialog(
            onDismissRequest = { protectionOpen = false },
            title = { Text("LIBRARY PROTECTION") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Downloaded MP3 and lyrics are stored in Download/Nothing Player. Imported audio stays in its original folder. Export creates a separate copy.")
                    libraryViewModel.musicBackupWarning()?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = { protectionOpen = false; exportFolder.launch(null) }, enabled = !protectionBusy) {
                    Text("EXPORT LIBRARY")
                }
            },
            dismissButton = { Button(onClick = { protectionOpen = false }) { Text("CLOSE") } },
        )
    }
}

@Composable
private fun ComingSoonContent() {
    Text("INTEGRATIONS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("Planned metadata, scrobbling and artwork services. No connections are active yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    val services = listOf(
        "ListenBrainz" to "Listening history, recommendations and playlists",
        "Last.fm" to "Scrobbling, charts and music statistics",
        "MusicBrainz" to "Artist, release, ISRC and recording identification",
        "Cover Art Archive" to "Album artwork linked to MusicBrainz releases",
        "Wikidata" to "Additional artist, genre and related-resource metadata",
    )
    services.forEach { (name, description) ->
        Button(onClick = { }, modifier = Modifier.fillMaxWidth(), enabled = false) {
            Column(Modifier.fillMaxWidth()) {
                Text(name, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ShazamSettingsScreen(repository: RecognitionRepository, onBack: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("SHAZAM", "Recognition providers", onBack) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShazamSettingsContent(repository)
            }
        }
    }
}

@Composable
private fun ShazamSettingsContent(repository: RecognitionRepository) {
    var selected by remember { mutableStateOf(repository.selectedSources()) }
    val fields = listOf(
        ApiKeyStore.Provider.AUDD to "AudD API token",
        ApiKeyStore.Provider.ACOUST_ID to "AcoustID application key",
        ApiKeyStore.Provider.ACOUST_ID_USER to "AcoustID user key",
        ApiKeyStore.Provider.ACRCLOUD_HOST to "ACRCloud host",
        ApiKeyStore.Provider.ACRCLOUD_KEY to "ACRCloud access key",
        ApiKeyStore.Provider.ACRCLOUD_SECRET to "ACRCloud access secret",
    )
    var drafts by remember { mutableStateOf(fields.associate { it.first to "" }) }
    Text("SOURCES", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("Only selected sources are queried during recognition.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    RecognitionSource.entries.forEach { source ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FilterChip(
                selected = source in selected,
                onClick = {
                    val next = if (source in selected && selected.size > 1) selected - source else selected + source
                    selected = next
                    repository.setSelectedSources(next)
                },
                label = { Text(source.label) },
            )
            Text(
                if (repository.configured(source)) "READY" else "KEY NEEDED",
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.labelSmall,
                color = if (repository.configured(source)) dev.noloquideus.nothingplayer.ui.theme.NothingRed else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Text("SOURCE KEYS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("Keys are stored locally on this device. Leave a field blank to keep its current value.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    fields.forEach { (provider, label) ->
        OutlinedTextField(
            value = drafts[provider].orEmpty(),
            onValueChange = { drafts = drafts + (provider to it) },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Button(onClick = {
        drafts.forEach { (provider, value) -> if (value.isNotBlank()) repository.setKey(provider, value) }
        drafts = fields.associate { it.first to "" }
    }, modifier = Modifier.fillMaxWidth()) { Text("SAVE KEYS") }
}
