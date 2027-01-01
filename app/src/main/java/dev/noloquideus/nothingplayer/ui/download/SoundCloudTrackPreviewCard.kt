package dev.noloquideus.nothingplayer.ui.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.download.SoundCloudPreviewClient
import dev.noloquideus.nothingplayer.download.SoundCloudTrackPreview
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import kotlinx.coroutines.CancellationException

/** Lookup only on explicit request; changing the input discards the old preview. */
@Composable
internal fun SoundCloudTrackPreviewCard(page: String) = key(page) {
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<SoundCloudTrackPreview?>(null) }
    LaunchedEffect(attempt) {
        if (attempt > 0) {
            loading = true
            failed = false
            try {
                preview = SoundCloudPreviewClient().load(page)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        preview?.let { track ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ArtworkImage(track.artwork, null, size = 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 3)
                    track.author?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
                    Text("SoundCloud", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (preview == null) {
            OutlinedButton(onClick = { attempt++ }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(tr(if (loading) "Reading SoundCloud details..." else "LOAD TRACK DETAILS"))
            }
        }
        if (failed) Text(tr("Track details unavailable. You can still open SoundCloud or choose a file."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
