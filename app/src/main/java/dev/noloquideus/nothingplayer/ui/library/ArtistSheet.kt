package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.data.ArtistEntity
import dev.noloquideus.nothingplayer.data.ArtistNameParser
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite

@Composable
fun ArtistSheet(
    artists: List<ArtistEntity>,
    tracks: List<Track>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    onCreate: (String) -> Unit,
    onDelete: (Long) -> Unit,
    onAttachSong: (Track, Long) -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onShuffle: (List<Track>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedArtist by remember { mutableStateOf<ArtistEntity?>(null) }
    var query by remember { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf("Name A–Z") }
    var grid by remember { mutableStateOf(true) }
    var addingArtist by remember { mutableStateOf(false) }
    var artistName by remember { mutableStateOf("") }
    val memberships = artists.sumOf { artist -> tracks.count { it.belongsTo(artist) } }
    val visibleArtists = remember(artists, tracks, query, sort) {
        val filtered = artists.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        when (sort) {
            "Most tracks" -> filtered.sortedByDescending { artist -> tracks.count { it.belongsTo(artist) } }
            "Favorites" -> filtered.sortedByDescending { artist -> tracks.count { it.belongsTo(artist) && it.favorite } }
            else -> filtered.sortedBy { it.name.lowercase() }
        }
    }
    val artist = selectedArtist
    if (artist == null) {
        FullScreenOverlay("ARTISTS.", "${artists.size} artists · $memberships track memberships", onDismiss) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("CATALOG", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { addingArtist = !addingArtist }) { Icon(if (addingArtist) Icons.Default.Close else Icons.Default.Add, "Add artist") }
                }
                if (addingArtist) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(artistName, { artistName = it }, placeholder = { Text("Artist name") }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onCreate(artistName); artistName = ""; addingArtist = false }, enabled = artistName.isNotBlank()) { Icon(Icons.Default.PersonAdd, "Create artist") }
                    }
                }
                OutlinedTextField(query, { query = it }, placeholder = { Text("Search artists") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Surface(onClick = { sortMenu = true }, shape = RoundedCornerShape(18.dp), color = NothingSurface) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(sort, style = MaterialTheme.typography.bodySmall)
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            listOf("Name A–Z", "Most tracks", "Favorites").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; sortMenu = false }) }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { grid = true }) { Icon(Icons.Default.GridView, "Grid", tint = if (grid) NothingWhite else NothingDarkGray) }
                    IconButton(onClick = { grid = false }) { Icon(Icons.Default.ViewList, "List", tint = if (!grid) NothingWhite else NothingDarkGray) }
                }
                if (grid) {
                    LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                        items(visibleArtists, key = { it.id }, contentType = { "artist-card" }) { item -> ArtistCard(item, tracks.filter { it.belongsTo(item) }) { selectedArtist = item } }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                        items(visibleArtists, key = { it.id }, contentType = { "artist-row" }) { item -> ArtistRow(item, tracks.filter { it.belongsTo(item) }) { selectedArtist = item } }
                    }
                }
            }
        }
    } else {
        val artistTracks = tracks.filter { it.belongsTo(artist) }
        ArtistDetails(artist, artistTracks, { onPlayAll(artistTracks) }, { onShuffle(artistTracks) }, { selectedArtist = null }, {})
    }
}

private fun Track.belongsTo(artist: ArtistEntity): Boolean = ArtistNameParser.split(this.artist).any { it.equals(artist.name, ignoreCase = true) }

@Composable
private fun ArtistCard(artist: ArtistEntity, tracks: List<Track>, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = NothingSurface)) {
        Column {
            ArtistArtwork(tracks.firstOrNull()?.artwork, artist.name, Modifier.fillMaxWidth().aspectRatio(1f))
            Column(Modifier.padding(10.dp)) {
                Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${tracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f)); Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ArtistRow(artist: ArtistEntity, tracks: List<Track>, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NothingSurface).clickable(onClick = onClick).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        ArtistArtwork(tracks.firstOrNull()?.artwork, artist.name, Modifier.size(56.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(artist.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${tracks.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun ArtistArtwork(bytes: ByteArray?, name: String, modifier: Modifier) {
    if (bytes != null) ArtworkImage(bytes, name, modifier) else GlyphAvatar(name, modifier)
}

@Composable
private fun GlyphAvatar(name: String, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(NothingSurfaceHigh), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(16.dp)) {
            val dot = size.minDimension / 22f
            val seed = name.fold(0) { acc, char -> acc * 31 + char.code }
            for (row in 0 until 11) for (column in 0 until 11) {
                val active = ((seed + row * 17 + column * 29) and 7) < 3 || row == 5 && column in 3..7
                if (active) drawCircle(Color.White.copy(alpha = 0.3f + ((row + column) % 4) * 0.14f), dot, Offset((column + 0.5f) * size.width / 11f, (row + 0.5f) * size.height / 11f))
            }
        }
    }
}

@Composable
private fun ArtistDetails(artist: ArtistEntity, tracks: List<Track>, onPlayAll: () -> Unit, onShuffle: () -> Unit, onBack: () -> Unit, onMore: () -> Unit) {
    FullScreenOverlay(artist.name, "${tracks.size} tracks", onBack) {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "hero", contentType = "artist-hero") {
                ArtistArtwork(tracks.firstOrNull()?.artwork, artist.name, Modifier.fillMaxWidth().height(220.dp))
                Text(artist.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                Text("${tracks.size} tracks · ${distinctArtworkCount(tracks)} albums", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPlayAll, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) { Text("▶  Play all") }
                    Button(onClick = onShuffle, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NothingSurfaceHigh)) { Text("↝  Shuffle") }
                }
            }
            item(key = "stats", contentType = "artist-stats") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("PLAYS", tracks.sumOf { it.playCount }.toString(), Modifier.weight(1f))
                    StatCard("TIME", formatDuration(tracks.sumOf { it.durationMs }), Modifier.weight(1f))
                    StatCard("ALBUMS", distinctArtworkCount(tracks).toString(), Modifier.weight(1f))
                }
            }
            item(key = "albums-title", contentType = "section-title") { Text("Albums", fontWeight = FontWeight.SemiBold) }
            item(key = "albums", contentType = "album-row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val albumTracks = tracks.distinctBy { it.artwork?.contentHashCode() ?: it.title }
                    items(albumTracks, key = { it.uri }, contentType = { "album-card" }) { track ->
                        Column(Modifier.width(116.dp)) {
                            ArtistArtwork(track.artwork, track.title, Modifier.size(116.dp))
                            Text(track.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
                            Text("${track.durationMs / 60_000}:${(track.durationMs / 1_000 % 60).toString().padStart(2, '0')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item(key = "tracks-title", contentType = "section-title") { Text("Tracks", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
            items(tracks, key = { it.uri }, contentType = { "artist-track" }) { track ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtistArtwork(track.artwork, track.title, Modifier.size(42.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatDuration(track.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, "Artist actions") }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(NothingSurface).padding(10.dp)) {
        Text(value, fontWeight = FontWeight.Bold); Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun distinctArtworkCount(tracks: List<Track>): Int = tracks.map { it.artwork?.contentHashCode() ?: it.title }.distinct().size

private fun formatDuration(ms: Long): String {
    val minutes = ms / 60_000; val seconds = (ms / 1_000) % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
