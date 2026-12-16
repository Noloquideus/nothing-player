package dev.noloquideus.nothingplayer.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(
    libraryViewModel: LibraryViewModel,
    onBack: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenWrapped: () -> Unit,
) {
    var languageOpen by remember { mutableStateOf(false) }
    BackHandler {
        if (languageOpen) languageOpen = false else onBack()
    }
    var protectionOpen by remember { mutableStateOf(false) }
    val protectionBusy by libraryViewModel.libraryProtectionBusy.collectAsStateWithLifecycle()
    val exportFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) libraryViewModel.exportLibrary(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(if (languageOpen) "LANGUAGE" else "SETTINGS", onBack = { if (languageOpen) languageOpen = false else onBack() }) {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (languageOpen) {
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
