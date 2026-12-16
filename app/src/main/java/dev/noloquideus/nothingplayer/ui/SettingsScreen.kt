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
import androidx.compose.material3.MaterialTheme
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
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(
    libraryViewModel: LibraryViewModel,
    onBack: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenWrapped: () -> Unit,
    progressBarSettings: ProgressBarSettingsRepository,
) {
    var languageOpen by remember { mutableStateOf(false) }
    BackHandler {
        if (languageOpen) languageOpen = false else onBack()
    }
    var protectionOpen by remember { mutableStateOf(false) }
    var progressOpen by remember { mutableStateOf(false) }
    val progress by progressBarSettings.settings.collectAsStateWithLifecycle(initialValue = dev.noloquideus.nothingplayer.progress.ProgressBarSettings())
    val protectionBusy by libraryViewModel.libraryProtectionBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val exportFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) libraryViewModel.exportLibrary(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(if (languageOpen) "LANGUAGE" else if (progressOpen) "PROGRESS BAR" else "SETTINGS", onBack = { when { languageOpen -> languageOpen = false; progressOpen -> progressOpen = false; else -> onBack() } }) {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (progressOpen) {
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
