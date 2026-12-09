package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment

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
    var addingArtist by remember { mutableStateOf(false) }
    var menuArtistId by remember { mutableStateOf<Long?>(null) }
    val visibleArtists = artists.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    FullScreenOverlay(
        title = if (manageArtist == null) "ARTISTS" else "ARTIST",
        subtitle = if (manageArtist == null) "${artists.size} artists · ${tracks.size} songs" else manageArtist!!.name,
        onDismiss = { if (manageArtist == null) onDismiss() else manageArtist = null },
    ) {
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (manageArtist == null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onSelect(null); onDismiss() }) { Text("ALL SONGS") }
                    TextButton(onClick = { addingArtist = !addingArtist }) { Text(if (addingArtist) "CANCEL" else "+ ADD ARTIST") }
                }
                if (addingArtist) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("Artist name") }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onCreate(name); name = ""; addingArtist = false }, enabled = name.isNotBlank()) { Icon(Icons.Default.PersonAdd, "Create artist") }
                    }
                }
                OutlinedTextField(query, { query = it }, label = { Text("Search artists") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(visibleArtists, key = { it.id }) { artist ->
                        val songs = tracks.filter { ArtistNameParser.split(it.artist).any { part -> part.equals(artist.name, ignoreCase = true) } }
                        Row(
                            Modifier.fillMaxWidth().height(78.dp).clickable { onSelect(artist.id); onDismiss() },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                                Box(Modifier.size(60.dp).background(NothingSurfaceHigh, androidx.compose.foundation.shape.RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Text(artist.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
                                }
                                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                    Text(artist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text("${songs.size} ${if (songs.size == 1) "song" else "songs"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Box {
                                    IconButton(onClick = { menuArtistId = artist.id }) { Icon(Icons.Default.MoreVert, "Artist actions") }
                                    DropdownMenu(expanded = menuArtistId == artist.id, onDismissRequest = { menuArtistId = null }) {
                                        DropdownMenuItem(text = { Text("Attach songs", style = MaterialTheme.typography.bodyMedium) }, onClick = { menuArtistId = null; manageArtist = artist })
                                        DropdownMenuItem(text = { Text("Delete artist", style = MaterialTheme.typography.bodyMedium) }, onClick = { menuArtistId = null; onDelete(artist.id) })
                                    }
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
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = NothingSurface)) {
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
