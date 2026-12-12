package dev.noloquideus.nothingplayer.ui.download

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
import dev.noloquideus.nothingplayer.download.PublicAudioPageProvider
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadTrackSheet(
    state: DownloadUiState,
    onDismiss: () -> Unit,
    onStart: (String) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    FullScreenOverlay("IMPORT FROM LINK", "Step 1 of 2 · Audio source", onDismiss) {
        Column(
            Modifier.fillMaxWidth().weight(1f).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when {
                state.isActive -> ActiveDownload(state, onCancel)
                state.stage == DownloadStage.COMPLETE -> ResultDownload(state, success = true, onRetry = null)
                state.stage == DownloadStage.FAILED || state.stage == DownloadStage.CANCELLED -> {
                    ResultDownload(state, success = false, onRetry = onRetry.takeIf { state.replacementTrackUri == null })
                }
                else -> DownloadForm(onStart)
            }
        }
    }
}

@Composable
private fun DownloadForm(onStart: (String) -> Unit) {
    var url by remember { mutableStateOf("") }
    val isValid = remember(url) {
        val value = url.trim()
        value.startsWith("https://www.youtube.com/", ignoreCase = true) ||
            value.startsWith("https://youtube.com/", ignoreCase = true) ||
            value.startsWith("https://youtu.be/", ignoreCase = true) ||
            PublicAudioPageProvider().supports(value)
    }
    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("YouTube or supported music link") },
        placeholder = { Text("https://www.youtube.com/watch?v=…") },
        supportingText = {
            if (url.isNotBlank() && !isValid) Text("Use YouTube, MP3Party, Muzofond or Hitmo track link")
        },
        isError = url.isNotBlank() && !isValid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (isValid) onStart(url) }),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "yt-dlp and FFmpeg run inside Nothing Player. Download only audio you have permission to use.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(onClick = { onStart(url) }, enabled = isValid, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Download, null)
        Spacer(Modifier.padding(4.dp))
        Text("DOWNLOAD MP3")
    }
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
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("CANCEL") }
}

@Composable
private fun ResultDownload(state: DownloadUiState, success: Boolean, onRetry: (() -> Unit)?) {
    Icon(
        if (success) Icons.Default.CheckCircle else Icons.Default.Error,
        null,
        tint = if (success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
    )
    Text(
        if (success) "ADDED TO LIBRARY" else if (state.stage == DownloadStage.CANCELLED) "DOWNLOAD CANCELLED" else "COULDN'T DOWNLOAD",
        style = MaterialTheme.typography.titleLarge,
    )
    if (state.title.isNotBlank()) Text(state.title)
    if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (!success && state.replacementTrackUri != null) Text("Open the song editor to choose this source again.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (onRetry != null && state.normalizedUrl.isNotBlank()) {
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("TRY AGAIN") }
    }
}

private val DownloadStage.displayName: String
    get() = when (this) {
        DownloadStage.PREPARING -> "Preparing public video"
        DownloadStage.DOWNLOADING -> "Downloading best available audio"
        DownloadStage.CONVERTING -> "Converting to MP3"
        DownloadStage.IMPORTING -> "Adding to your library"
        else -> name.lowercase().replaceFirstChar(Char::uppercase)
    }
