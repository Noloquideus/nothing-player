package dev.noloquideus.nothingplayer.ui.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.download.SoundCloudImportUrl
import dev.noloquideus.nothingplayer.settings.tr

/** SoundCloud audio import uses the official download page and the existing file picker. */
@Composable
fun SoundCloudImportDialog(page: String, onChooseFile: () -> Unit, onDismiss: () -> Unit) {
    val safePage = SoundCloudImportUrl.parse(page) ?: return
    val uriHandler = LocalUriHandler.current
    var openFailed by remember(page) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SoundCloud") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SoundCloudTrackPreviewCard(safePage)
                Text(tr("Open SoundCloud and use the creator's Download file button, then import the downloaded file."))
                Text(tr("If the button is unavailable, the track cannot be saved this way. You may need to open the desktop site."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = {
                    openFailed = runCatching { uriHandler.openUri(safePage) }.isFailure
                }, modifier = Modifier.fillMaxWidth()) { Text(tr("OPEN SOUNDCLOUD")) }
                if (openFailed) Text(tr("Could not open the link"), color = MaterialTheme.colorScheme.error)
                Button(onClick = onChooseFile, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("CHOOSE DOWNLOADED FILE"))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("CANCEL")) } },
    )
}
