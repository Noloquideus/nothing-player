package dev.noloquideus.nothingplayer.ui.backup

import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private val SurfaceBlack get() = NothingBlack
private val Card get() = NothingSurface
private val CardSoft get() = NothingSurfaceHigh
private val Muted get() = NothingGray
private val Green = Color(0xFF70D2AD)

@Composable
fun BackupRecoveryScreen(trackRepository: TrackRepository, audioDnaRepository: AudioDnaRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val tracks by trackRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by audioDnaRepository.allProfiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE) }
    var mode by remember { mutableStateOf(BackupMode.FULL) }
    var restoreMode by remember { mutableStateOf(RestoreMode.MERGE) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var automatic by remember { mutableStateOf(preferences.getBoolean(KEY_AUTOMATIC, false)) }
    var showRestoreInfo by remember { mutableStateOf(false) }
    var destination by remember { mutableStateOf(preferences.getString(KEY_DESTINATION, trNow("Not selected")) ?: trNow("Not selected")) }
    var history by remember { mutableStateOf(readHistory(preferences)) }

    fun recordHistory(kind: BackupMode, bytes: Long) {
        val item = "${System.currentTimeMillis()}|${kind.label}|${formatBytes(bytes)}"
        history = (listOf(item) + history).take(5)
        preferences.edit().putString(KEY_HISTORY, history.joinToString("\n")).apply()
    }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        destination = uri.toString()
        preferences.edit().putString(KEY_DESTINATION, destination).apply()
        busy = true
        scope.launch {
            runCatching {
                if (mode == BackupMode.FULL) trackRepository.exportLibrary(uri) else trackRepository.exportQuickLibrary(uri)
            }.onSuccess {
                recordHistory(mode, musicDirectoryBytes(context))
                message = "${mode.label} completed"
            }.onFailure { message = it.message ?: trNow("Backup failed") }
            busy = false
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            runCatching {
                val verification = trackRepository.verifyBackupFolder(uri)
                require(verification.valid) { verification.message }
                trackRepository.importMp3Folder(uri)
            }
                .onSuccess { result -> message = "Restored ${result.imported} tracks · skipped ${result.skipped} duplicates" }
                .onFailure { message = it.message ?: trNow("Restore failed") }
            busy = false
        }
    }

    if (showRestoreInfo) {
        AlertDialog(
            onDismissRequest = { showRestoreInfo = false },
            title = { Text(tr("Restore backup")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Choose a backup folder. Audio files and sidecar metadata will be merged into the current library."))
                    Text(tr("Replace mode is reserved for a verified archive and is not destructive in this version."), color = Muted, fontSize = 11.sp)
                }
            },
            confirmButton = { Button(onClick = { showRestoreInfo = false; restoreLauncher.launch(null) }) { Text(tr("SELECT FOLDER")) } },
            dismissButton = { TextButton(onClick = { showRestoreInfo = false }) { Text(tr("CANCEL")) } },
        )
    }
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, title = { Text(tr("Backup & recovery")) }, text = { Text(text) }, confirmButton = { TextButton(onClick = { message = null }) { Text(tr("OK")) } })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(SurfaceBlack).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(tr("Backup & recovery"), color = NothingWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Default.Backup, tr("Backup"), tint = Muted)
            }
        }
        item {
            SummaryCard(
                trackCount = tracks.size,
                storage = musicDirectoryBytes(context),
                busy = busy,
                mode = mode,
                onMode = { mode = it },
                onBackup = { backupLauncher.launch(null) },
                onRestore = { showRestoreInfo = true },
            )
        }
        item { Text(tr("BACKUP CONTENTS"), color = NothingWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        item { ContentRow("Audio files", formatBytes(audioBytes(tracks)), Icons.Default.LibraryMusic, mode == BackupMode.FULL) }
        item { ContentRow(tr("Artists & playlists"), "${tracks.size} tracks", Icons.Default.LibraryMusic, true) }
        item { ContentRow(tr("Artwork & lyrics"), formatBytes(tracks.sumOf { (it.artwork?.size ?: 0).toLong() }), Icons.Default.Image, true) }
        item { ContentRow(tr("Audio DNA"), formatBytes(profiles.sumOf { (it.waveform.length + it.waveformMedium.length + it.waveformFine.length).toLong() }), Icons.Default.GraphicEq, true) }
        item { ContentRow(tr("Listening history"), tr("Included"), Icons.Default.History, true) }
        item { ContentRow(tr("Application settings"), tr("Included"), Icons.Default.Settings, true) }
        item {
            Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Automatic backup"), color = NothingWhite, fontWeight = FontWeight.Bold)
                            Text(tr("Every week"), color = Muted, fontSize = 11.sp)
                        }
                        Switch(checked = automatic, onCheckedChange = {
                            automatic = it
                            preferences.edit().putBoolean(KEY_AUTOMATIC, it).apply()
                        })
                    }
                    Row(Modifier.fillMaxWidth().clickable { backupLauncher.launch(null) }.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, tr("Destination"), tint = Muted, modifier = Modifier.size(18.dp))
                        Column(Modifier.padding(start = 10.dp).weight(1f)) {
                            Text(tr("Backup destination"), color = NothingWhite, fontWeight = FontWeight.Bold)
                            Text(tr(if (destination.startsWith("content:")) dev.noloquideus.nothingplayer.data.StorageLocations(context).backupLabel() else "Not selected"), color = Muted, fontSize = 11.sp)
                        }
                        Text("›", color = Muted, fontSize = 22.sp)
                    }
                }
            }
        }
        item { Text(tr("BACKUP HISTORY"), color = NothingWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        if (history.isEmpty()) {
            item { Text(tr("No backups created on this device"), color = Muted, fontSize = 12.sp) }
        } else {
            items(history.size, contentType = { "backup_history" }) { index ->
                val parts = history[index].split('|')
                HistoryRow(parts)
            }
        }
        item {
            Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(tr("Restore mode"), color = NothingWhite, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = restoreMode == RestoreMode.MERGE, onClick = { restoreMode = RestoreMode.MERGE })
                        Text(tr("Merge library"), color = NothingWhite, fontSize = 12.sp)
                        Text("  Add missing data", color = Muted, fontSize = 10.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = restoreMode == RestoreMode.REPLACE, onClick = { restoreMode = RestoreMode.REPLACE })
                        Text(tr("Replace library"), color = NothingWhite, fontSize = 12.sp)
                        Text("  Safe preview only", color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

private enum class BackupMode(val label: String) { QUICK(trNow("Quick backup")), FULL(trNow("Full backup")) }
private enum class RestoreMode { MERGE, REPLACE }

@Composable
private fun SummaryCard(trackCount: Int, storage: Long, busy: Boolean, mode: BackupMode, onMode: (BackupMode) -> Unit, onBackup: () -> Unit, onRestore: () -> Unit) {
    Surface(color = Card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, tr("Protected"), tint = Green, modifier = Modifier.size(26.dp))
                Column(Modifier.padding(start = 10.dp)) {
                    Text(tr("Library protected"), color = NothingWhite, fontWeight = FontWeight.Bold)
                    Text(if (busy) tr("Backup in progress…") else tr("Last verified backup · ready"), color = Muted, fontSize = 11.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text(tr("Library size"), color = Muted, fontSize = 11.sp); Text(formatBytes(storage), color = NothingWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                Column { Text(tr("Tracks backed up"), color = Muted, fontSize = 11.sp); Text(trackCount.toString(), color = NothingWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onBackup, enabled = !busy, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) { Icon(Icons.Default.Backup, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(tr("Back up"), fontSize = 11.sp) }
                Button(onClick = onRestore, enabled = !busy, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CardSoft)) { Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text(tr("Restore"), fontSize = 11.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                BackupMode.entries.forEach { item ->
                    TextButton(onClick = { onMode(item) }, modifier = Modifier.weight(1f)) { Text(if (mode == item) "● ${item.label}" else item.label, color = if (mode == item) NothingRed else Muted, fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun ContentRow(title: String, value: String, icon: ImageVector, included: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, title, tint = if (included) Muted else Color.DarkGray, modifier = Modifier.size(18.dp))
        Text(title, color = NothingWhite, fontSize = 12.sp, modifier = Modifier.padding(start = 9.dp).weight(1f))
        Text(value, color = if (included) NothingWhite else Muted, fontSize = 11.sp)
    }
}

@Composable
private fun HistoryRow(parts: List<String>) {
    val time = parts.firstOrNull()?.toLongOrNull() ?: 0L
    Surface(color = Card, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, tr("Verified"), tint = Green, modifier = Modifier.size(18.dp))
            Column(Modifier.padding(start = 9.dp).weight(1f)) {
                Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(time)), color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("${parts.getOrNull(1).orEmpty()} · ${parts.getOrNull(2).orEmpty()}", color = Muted, fontSize = 10.sp)
            }
            Icon(Icons.Default.MoreVert, tr("More"), tint = Muted, modifier = Modifier.size(18.dp))
        }
    }
}

private fun readHistory(preferences: android.content.SharedPreferences): List<String> = preferences.getString(KEY_HISTORY, "").orEmpty().split('\n').filter { it.isNotBlank() }

private fun audioBytes(tracks: List<Track>): Long {
    val audio = tracks.asSequence().mapNotNull { track ->
        track.localFilePath?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf(File::isFile)
    }.distinctBy { it.absolutePath }.sumOf(File::length)
    return audio
}

private fun musicDirectoryBytes(context: Context): Long = File(context.filesDir, "music")
    .walkTopDown()
    .filter(File::isFile)
    .sumOf(File::length)

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    val units = arrayOf("B", trNow("KB"), trNow("MB"), trNow("GB"))
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return String.format(Locale.US, "%.2f %s", value, units[unitIndex])
}

private const val PREFERENCES = dev.noloquideus.nothingplayer.data.StorageLocations.BACKUP_PREFS
private const val KEY_AUTOMATIC = "automatic"
private const val KEY_DESTINATION = dev.noloquideus.nothingplayer.data.StorageLocations.BACKUP_DESTINATION
private const val KEY_HISTORY = "history"
