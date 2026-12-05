package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.data.ArtistEntity
import dev.noloquideus.nothingplayer.model.Track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistSheet(
    artists: List<ArtistEntity>,
    tracks: List<Track>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    onCreate: (String) -> Unit,
    onDelete: (Long) -> Unit,
    onAttachSong: (Track, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var manageId by remember { mutableStateOf<Long?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("ARTISTS.", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("New artist") }, singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = { onCreate(name); name = "" }, enabled = name.isNotBlank()) { Icon(Icons.Default.PersonAdd, "Create artist") }
            }
            var query by remember { mutableStateOf("") }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search artists") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { onSelect(null); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text("ALL ARTISTS") }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(artists.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }, key = { it.id }) { artist ->
                    val songs = tracks.filter { it.artist.contains(artist.name, ignoreCase = true) }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (selectedId == artist.id) "✓ ${artist.name}" else artist.name, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                                    Text("${songs.size} songs", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onSelect(artist.id); onDismiss() }) { Text("OPEN") }
                                TextButton(onClick = { manageId = if (manageId == artist.id) null else artist.id }) { Text("ADD SONGS") }
                                IconButton(onClick = { onDelete(artist.id) }) { Icon(Icons.Default.Delete, "Delete artist") }
                            }
                            if (manageId == artist.id) {
                                Text("ATTACH SONGS", style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                                tracks.filterNot { it.artist.contains(artist.name, ignoreCase = true) }.take(12).forEach { track ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(track.title, modifier = Modifier.weight(1f), maxLines = 1)
                                        TextButton(onClick = { onAttachSong(track, artist.id) }) { Text("ATTACH") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
