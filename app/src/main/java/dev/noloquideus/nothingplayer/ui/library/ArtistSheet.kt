package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import dev.noloquideus.nothingplayer.data.ArtistNameParser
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
    var query by remember { mutableStateOf("") }
    var manageArtist by remember { mutableStateOf<ArtistEntity?>(null) }
    val visibleArtists = artists.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                if (manageArtist != null) IconButton(onClick = { manageArtist = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Column(Modifier.weight(1f)) {
                    Text(if (manageArtist == null) "ARTISTS." else manageArtist!!.name, style = MaterialTheme.typography.headlineMedium)
                    Text(if (manageArtist == null) "${artists.size} artists · ${tracks.size} songs" else "Attach songs to this artist", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
            }
            if (manageArtist == null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("New artist") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onCreate(name); name = "" }, enabled = name.isNotBlank()) { Icon(Icons.Default.PersonAdd, "Create artist") }
                }
                OutlinedTextField(query, { query = it }, label = { Text("Search artists") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onSelect(null); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text("SHOW ALL SONGS") }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visibleArtists, key = { it.id }) { artist ->
                        val songs = tracks.filter { ArtistNameParser.split(it.artist).any { part -> part.equals(artist.name, ignoreCase = true) } }
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (selectedId == artist.id) "✓ ${artist.name}" else artist.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${songs.size} ${if (songs.size == 1) "song" else "songs"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onSelect(artist.id); onDismiss() }) { Text("OPEN") }
                                TextButton(onClick = { manageArtist = artist }) { Text("MANAGE") }
                                IconButton(onClick = { onDelete(artist.id) }) { Icon(Icons.Default.Delete, "Delete artist") }
                            }
                        }
                    }
                }
            } else {
                val artist = manageArtist!!
                var songQuery by remember(artist.id) { mutableStateOf("") }
                OutlinedTextField(songQuery, { songQuery = it }, label = { Text("Search songs to attach") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                val attached = tracks.filter { ArtistNameParser.split(it.artist).any { part -> part.equals(artist.name, ignoreCase = true) } }
                val candidates = tracks.filterNot { track -> attached.any { it.uri == track.uri } }.filter { songQuery.isBlank() || it.title.contains(songQuery, true) || it.artist.contains(songQuery, true) }
                Text("${attached.size} attached · ${candidates.size} available", color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(candidates, key = { it.uri }) { track ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(track.title, maxLines = 1); Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                                TextButton(onClick = { onAttachSong(track, artist.id) }) { Text("ATTACH") }
                            }
                        }
                    }
                }
            }
        }
    }
}
