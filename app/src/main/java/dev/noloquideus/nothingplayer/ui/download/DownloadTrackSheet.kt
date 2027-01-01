package dev.noloquideus.nothingplayer.ui.download

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.download.DownloadStage
import dev.noloquideus.nothingplayer.download.DownloadUiState
import dev.noloquideus.nothingplayer.download.AudioImportUrl
import dev.noloquideus.nothingplayer.download.SoundCloudImportUrl
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadTrackSheet(
    state: DownloadUiState,
    onDismiss: () -> Unit,
    onStart: (String) -> Unit,
    lyricsEnabled: Boolean,
    onLyricsEnabledChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onChooseLocalFile: () -> Unit,
) {
    var selectedLyricsEnabled by remember { mutableStateOf(lyricsEnabled) }
    FullScreenOverlay(
        tr(if (state.isActive) "ADDING MUSIC" else if (state.stage == DownloadStage.COMPLETE) "IMPORT COMPLETE" else "IMPORT AUDIO"),
        tr(if (state.isActive) "Downloading and validating the audio file" else if (state.stage == DownloadStage.COMPLETE) "Your song is ready in Library" else "Add an authorized audio file to your library"),
        onDismiss,
    ) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when {
                state.isActive -> ActiveDownload(state, onCancel)
                state.stage == DownloadStage.COMPLETE -> ResultDownload(state, success = true, onRetry = null, onDone = onDismiss)
                state.stage == DownloadStage.FAILED || state.stage == DownloadStage.CANCELLED -> {
                    ResultDownload(state, success = false, onRetry = onRetry.takeIf { state.replacementTrackUri == null }, onDone = onDismiss)
                }
                else -> DownloadForm(onStart, selectedLyricsEnabled, onChooseLocalFile) { selectedLyricsEnabled = it; onLyricsEnabledChange(it) }
            }
        }
    }
}

@Composable
private fun DownloadForm(onStart: (String) -> Unit, lyricsEnabled: Boolean, onChooseLocalFile: () -> Unit, onLyricsEnabledChange: (Boolean) -> Unit) {
    var url by remember { mutableStateOf("") }
    val isValid = remember(url) { AudioImportUrl.supports(url) }
    val soundCloud = remember(url) { SoundCloudImportUrl.parse(url) }
    var showSoundCloud by remember(url) { mutableStateOf(false) }
    val start: () -> Unit = {
        if (soundCloud != null) showSoundCloud = true else onStart(url.trim())
    }
    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text(tr("YouTube, SoundCloud or supported music link")) },
        placeholder = { Text("https://www.youtube.com/watch?v=…") },
        supportingText = {
            if (url.isNotBlank() && !isValid) Text(tr("Use a supported music link"))
            else if (soundCloud != null) Text(tr("SoundCloud: download from the official page if the artist permits it, then attach the file."))
        },
        isError = url.isNotBlank() && !isValid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (isValid) start() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        tr("yt-dlp and FFmpeg run inside Nothing Player. Download only audio you have permission to use."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(tr("Download synced lyrics (.lrc)"))
            Text(tr("Search is independent; MP3 is kept if no lyrics are found."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = lyricsEnabled, onCheckedChange = onLyricsEnabledChange)
    }
    Button(onClick = start, enabled = isValid, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Download, null)
        Spacer(Modifier.padding(4.dp))
        Text(tr(if (soundCloud != null) "OPEN SOUNDCLOUD DOWNLOAD" else "DOWNLOAD AUDIO"))
    }
    if (showSoundCloud && soundCloud != null) SoundCloudImportDialog(
        page = soundCloud,
        onChooseFile = { showSoundCloud = false; onChooseLocalFile() },
        onDismiss = { showSoundCloud = false },
    )
}

@Composable
private fun ActiveDownload(state: DownloadUiState, onCancel: () -> Unit) {
    if (state.title.isNotBlank()) Text(state.title, style = MaterialTheme.typography.titleLarge)
    Text(state.stage.displayName, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (state.progress != null) {
        LinearProgressIndicator(
            progress = { state.progress / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("${state.progress}%", style = MaterialTheme.typography.labelLarge)
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text(tr("CANCEL")) }
}

@Composable
private fun ResultDownload(state: DownloadUiState, success: Boolean, onRetry: (() -> Unit)?, onDone: () -> Unit) {
    Icon(
        if (success) Icons.Default.CheckCircle else Icons.Default.Error,
        null,
        tint = if (success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
    Text(
        tr(if (success && state.replacementTrackUri != null) "AUDIO VERSION SAVED" else if (success) "ADDED TO LIBRARY" else if (state.stage == DownloadStage.CANCELLED) "DOWNLOAD CANCELLED" else "COULDN'T DOWNLOAD"),
        style = MaterialTheme.typography.titleLarge,
    )
    if (state.title.isNotBlank()) Text(state.title)
    if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (!success && state.replacementTrackUri != null) Text(tr("Open the song editor to choose this source again."), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (onRetry != null && state.normalizedUrl.isNotBlank()) {
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text(tr("TRY AGAIN")) }
    }
    if (success) Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(tr("DONE")) }
    else OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(tr("Back to library")) }
}

private val DownloadStage.displayName: String
    get() = when (this) {
        DownloadStage.PREPARING -> trNow("Preparing public video")
        DownloadStage.DOWNLOADING -> trNow("Downloading best available audio")
        DownloadStage.CONVERTING -> trNow("Converting to MP3")
        DownloadStage.IMPORTING -> trNow("Adding to your library")
        else -> name.lowercase().replaceFirstChar(Char::uppercase)
    }
