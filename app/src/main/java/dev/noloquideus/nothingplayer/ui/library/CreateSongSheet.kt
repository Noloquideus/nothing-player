package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import dev.noloquideus.nothingplayer.data.MetadataResult
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun CreateSongSheet(
    results: List<MetadataResult>,
    searching: Boolean,
    onSearch: (String) -> Unit,
    onSaveMetadata: (MetadataResult) -> Unit,
    onPickMp3: () -> Unit,
    onPickFolder: () -> Unit,
    onYouTube: (String) -> Unit,
    onOpenSources: (Set<MusicSource>, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var linkOpen by remember { mutableStateOf(false) }
    var audioQuery by remember { mutableStateOf("") }
    var selectedSources by remember { mutableStateOf(MusicSource.entries.toSet()) }
    FullScreenOverlay(tr("ADD MUSIC"), tr("Choose where your audio comes from"), onDismiss) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SourceCard("01", tr("From device"), tr("Select one or more audio files"), onPickMp3)
            SourceCard("02", tr("Import MP3 folder"), tr("Add all MP3 files in the selected folder"), onPickFolder)
            Text(tr("SEARCH MUSIC SOURCES"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Choose one or several catalogs, then pick the file to add."), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            MusicSourcePicker(selectedSources, onChange = { selectedSources = it })
            OutlinedTextField(
                value = audioQuery,
                onValueChange = { audioQuery = it },
                label = { Text(tr("Song or artist")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onOpenSources(selectedSources, audioQuery.trim()) },
                enabled = selectedSources.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("CHOOSE AUDIO FILE")) }
            SourceCard("03", tr("From a link"), tr("YouTube, MP3Party, Muzofond or Hitmo")) { linkOpen = true }
            Text(tr("Files are stored locally."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tr("FIND TRACK DETAILS"), style = MaterialTheme.typography.titleLarge)
            Text(tr("Add a song using its title now; attach an MP3 later if needed."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(tr("Search song or artist")) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { onSearch(query) }, enabled = query.isNotBlank() && !searching) {
                        Icon(Icons.Default.Search, tr("Find song details"))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (searching) Text(tr("Searching track details…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            results.forEach { result ->
                Surface(
                    onClick = { onSaveMetadata(result) },
                    modifier = Modifier.fillMaxWidth(),
                    color = NothingSurface,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArtworkImage(result.artwork, tr("Album artwork"), size = 48.dp)
                        Column(Modifier.weight(1f)) {
                            Text(result.title, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(result.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Text(tr("ADD"), color = NothingRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    if (linkOpen) {
        FullScreenOverlay(tr("FROM LINK"), tr("Paste an audio or YouTube link"), onDismiss = { linkOpen = false }) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    tr("The link is downloaded inside Nothing Player and converted to MP3. The track is added only after the audio file passes validation."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(tr("Supported link")) },
                    placeholder = { Text("https://youtu.be/…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onYouTube(url.trim())
                        linkOpen = false
                    },
                    enabled = url.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("DOWNLOAD MP3")) }
            }
        }
    }
}

@Composable
private fun SourceCard(number: String, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(126.dp),
        onClick = onClick,
        color = NothingSurface,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("$number  $title", style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
