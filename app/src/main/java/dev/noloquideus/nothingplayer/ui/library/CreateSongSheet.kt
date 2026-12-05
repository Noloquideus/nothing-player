package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.data.MetadataResult
import dev.noloquideus.nothingplayer.ui.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSongSheet(
    results: List<MetadataResult>,
    searching: Boolean,
    onSearch: (String) -> Unit,
    onSaveMetadata: (MetadataResult) -> Unit,
    onPickMp3: () -> Unit,
    onYouTube: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var youtube by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("CREATE SONG.", style = MaterialTheme.typography.headlineMedium)
                    Text("Build one song from audio, cover, lyrics and LRC.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
            }
            SectionCard {
                Text("AUDIO SOURCE", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onPickMp3, modifier = Modifier.fillMaxWidth()) { Text("CHOOSE MP3 FROM DEVICE") }
                OutlinedTextField(
                    value = youtube,
                    onValueChange = { youtube = it },
                    label = { Text("YouTube or MP3Party link") },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = { onYouTube(youtube) }, enabled = youtube.isNotBlank()) { Text("DOWNLOAD") }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SectionCard {
                Text("METADATA", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Find song, cover and lyrics") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { onSearch(query) }, enabled = query.isNotBlank() && !searching) {
                            Icon(Icons.Default.Search, "Search")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (searching) Text("Searching LRCLIB and artwork…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(results, key = { index, result -> "${result.artist}:${result.title}:$index" }) { _, result ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(result.title)
                                Text(result.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (result.lyrics.isBlank()) "No lyrics" else "Lyrics/LRC ready", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(onClick = { onSaveMetadata(result) }) { Text("ADD") }
                        }
                    }
                }
            }
            Text(
                "After adding metadata, open the song editor to replace/attach MP3, edit lyrics, cover or LRC.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
