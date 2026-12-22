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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.theme.NothingDarkGray
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun ArtistSheet(
    artists: List<ArtistEntity>,
    tracks: List<Track>,
    uiState: ArtistUiState,
    catalog: ArtistCatalogState,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    onCreate: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onArtistNameChange: (String) -> Unit,
    onSortChange: (ArtistSortMode) -> Unit,
    onGridChange: (Boolean) -> Unit,
    onAddingChange: (Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onAttachSong: (Track, Long) -> Unit,
    onPlayAll: (List<Track>) -> Unit,
    onShuffle: (List<Track>) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDismiss: () -> Unit,
) {
    var sortMenu by remember { mutableStateOf(false) }
    val listMotion = LocalMotionSettings.current
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val artist = artists.firstOrNull { it.id == selectedId }
    if (artist == null) {
        FullScreenOverlay(tr("ARTISTS."), "${artists.size} artists · ${catalog.memberships} track memberships", onDismiss) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("CATALOG"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onAddingChange(!uiState.addingArtist) }) { Icon(if (uiState.addingArtist) Icons.Default.Close else Icons.Default.Add, tr("Add artist")) }
                }
                if (uiState.addingArtist) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(uiState.artistName, onArtistNameChange, placeholder = { Text(tr("Artist name")) }, singleLine = true, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onCreate(uiState.artistName) }, enabled = uiState.artistName.isNotBlank()) { Icon(Icons.Default.PersonAdd, tr("Create artist")) }
                    }
                }
                OutlinedTextField(uiState.query, onQueryChange, placeholder = { Text(tr("Search artists")) }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Surface(onClick = { sortMenu = true }, shape = RoundedCornerShape(18.dp), color = NothingSurface) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(uiState.sort.title, style = MaterialTheme.typography.bodySmall)
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            ArtistSortMode.entries.forEach { option -> DropdownMenuItem(text = { Text(option.title) }, onClick = { onSortChange(option); sortMenu = false }) }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onGridChange(true) }) { Icon(Icons.Default.GridView, tr("Grid"), tint = if (uiState.grid) NothingWhite else NothingDarkGray) }
                    IconButton(onClick = { onGridChange(false) }) { Icon(Icons.Default.ViewList, tr("List"), tint = if (!uiState.grid) NothingWhite else NothingDarkGray) }
                }
                if (uiState.grid) {
                    LazyVerticalGrid(columns = GridCells.Fixed(2), state = gridState, verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                        items(catalog.visibleArtists, key = { it.id }, contentType = { "artist-card" }) { item -> ArtistCard(item, catalog.tracksByArtist[item.id].orEmpty(), Modifier.animateItem(fadeInSpec = if (listMotion.enabled(MotionEffect.LIST_INSERT)) listMotion.tween(MotionEffect.LIST_INSERT, 160) else null, placementSpec = if (listMotion.enabled(MotionEffect.LIST_MOVE)) listMotion.tween(MotionEffect.LIST_MOVE, 210) else null, fadeOutSpec = if (listMotion.enabled(MotionEffect.LIST_REMOVE)) listMotion.tween(MotionEffect.LIST_REMOVE, 140) else null)) { onSelect(item.id) } }
                    }
                } else {
                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                        items(catalog.visibleArtists, key = { it.id }, contentType = { "artist-row" }) { item -> ArtistRow(item, catalog.tracksByArtist[item.id].orEmpty(), Modifier.animateItem(fadeInSpec = if (listMotion.enabled(MotionEffect.LIST_INSERT)) listMotion.tween(MotionEffect.LIST_INSERT, 160) else null, placementSpec = if (listMotion.enabled(MotionEffect.LIST_MOVE)) listMotion.tween(MotionEffect.LIST_MOVE, 210) else null, fadeOutSpec = if (listMotion.enabled(MotionEffect.LIST_REMOVE)) listMotion.tween(MotionEffect.LIST_REMOVE, 140) else null)) { onSelect(item.id) } }
                    }
                }
            }
        }
    } else {
        val artistTracks = catalog.tracksByArtist[artist.id].orEmpty()
        ArtistDetails(
            artist = artist,
            tracks = artistTracks,
            allTracks = tracks,
            onPlayAll = { onPlayAll(artistTracks) },
            onShuffle = { onShuffle(artistTracks) },
            onBack = { onSelect(null) },
            onPlayTrack = onPlayTrack,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onDeleteArtist = { onDelete(artist.id); onSelect(null) },
            onAttachSong = { track -> onAttachSong(track, artist.id) },
        )
    }
}

@Composable
private fun ArtistCard(artist: ArtistEntity, tracks: List<Track>, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = NothingSurface)) {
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
private fun ArtistRow(artist: ArtistEntity, tracks: List<Track>, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NothingSurface).clickable(onClick = onClick).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
private fun ArtistDetails(
    artist: ArtistEntity,
    tracks: List<Track>,
    allTracks: List<Track>,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onBack: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onDeleteArtist: () -> Unit,
    onAttachSong: (Track) -> Unit,
) {
    val motion = LocalMotionSettings.current
    val hero = remember(artist.id) { Animatable(if (motion.enabled(MotionEffect.ARTIST_ENTER)) 0f else 1f) }
    LaunchedEffect(artist.id, motion) {
        if (motion.enabled(MotionEffect.ARTIST_ENTER)) hero.animateTo(1f, motion.tween(MotionEffect.ARTIST_ENTER, 250))
        else hero.snapTo(1f)
    }
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var artistMenu by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var attachOpen by remember { mutableStateOf(false) }
    val attachableTracks = remember(allTracks, tracks) {
        val attached = tracks.mapTo(hashSetOf()) { it.uri }
        allTracks.filterNot { it.uri in attached }
    }
    var attachedInSession by remember(artist.id) { mutableStateOf(emptySet<String>()) }
    FullScreenOverlay(artist.name, "${tracks.size} tracks", onBack) {
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "hero", contentType = "artist-hero") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { artistMenu = true }) { Icon(Icons.Default.MoreVert, tr("Artist actions")) }
                        DropdownMenu(expanded = artistMenu, onDismissRequest = { artistMenu = false }) {
                            DropdownMenuItem(text = { Text(tr("Attach songs")) }, onClick = { artistMenu = false; attachOpen = true })
                            DropdownMenuItem(text = { Text(tr("Delete artist")) }, onClick = { artistMenu = false; deleteOpen = true })
                        }
                    }
                }
                ArtistArtwork(
                    tracks.firstOrNull()?.artwork,
                    artist.name,
                    Modifier.fillMaxWidth().height(220.dp).graphicsLayer {
                        val progress = hero.value
                        alpha = 0.65f + progress * 0.35f
                        scaleX = 0.94f + progress * 0.06f
                        scaleY = scaleX
                        translationY = 12.dp.toPx() * (1f - progress)
                    },
                )
                Text(artist.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                Text("${tracks.size} tracks · ${distinctArtworkCount(tracks)} albums", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPlayAll, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) { Text(tr("▶  Play all")) }
                    Button(onClick = onShuffle, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NothingSurfaceHigh)) { Text(tr("↝  Shuffle")) }
                }
            }
            item(key = "stats", contentType = "artist-stats") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(tr("PLAYS"), tracks.sumOf { it.playCount }.toString(), Modifier.weight(1f))
                    StatCard(tr("TIME"), formatDuration(tracks.sumOf { it.durationMs }), Modifier.weight(1f))
                    StatCard(tr("ALBUMS"), distinctArtworkCount(tracks).toString(), Modifier.weight(1f))
                }
            }
            item(key = "albums-title", contentType = "section-title") { Text(tr("Albums"), fontWeight = FontWeight.SemiBold) }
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
            item(key = "tracks-title", contentType = "section-title") { Text(tr("Tracks"), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
            items(tracks, key = { it.uri }, contentType = { "artist-track" }) { track ->
                Row(Modifier.fillMaxWidth().clickable { onPlayTrack(track) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    ArtistArtwork(track.artwork, track.title, Modifier.size(42.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(formatDuration(track.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Box {
                        IconButton(onClick = { menuTrack = track }) { Icon(Icons.Default.MoreVert, tr("Artist actions")) }
                        DropdownMenu(expanded = menuTrack?.uri == track.uri, onDismissRequest = { menuTrack = null }) {
                            DropdownMenuItem(text = { Text(tr("Play")) }, onClick = { onPlayTrack(track); menuTrack = null })
                            DropdownMenuItem(text = { Text(tr("Play next")) }, onClick = { onPlayNext(track); menuTrack = null })
                            DropdownMenuItem(text = { Text(tr("Add to queue")) }, onClick = { onAddToQueue(track); menuTrack = null })
                        }
                    }
                }
            }
        }
    }
    if (deleteOpen) {
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            title = { Text(tr("DELETE ARTIST?")) },
            text = { Text("Remove ${artist.name} from the artist catalog? Songs will stay in the library.") },
            confirmButton = { Button(onClick = { onDeleteArtist(); deleteOpen = false }, colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) { Text(tr("DELETE")) } },
            dismissButton = { Button(onClick = { deleteOpen = false }) { Text(tr("CANCEL")) } },
        )
    }
    if (attachOpen) {
        AlertDialog(
            onDismissRequest = { attachOpen = false },
            title = { Text(tr("ATTACH SONGS")) },
            text = {
                if (attachableTracks.isEmpty()) Text(tr("All library songs are already attached to this artist."))
                else LazyColumn(Modifier.height(320.dp)) {
                    items(attachableTracks, key = { it.uri }) { track ->
                        val attached = track.uri in attachedInSession
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = attached,
                                onCheckedChange = {
                                    if (!attached) {
                                        onAttachSong(track)
                                        attachedInSession = attachedInSession + track.uri
                                    }
                                },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { attachOpen = false }) { Text(tr("DONE")) } },
        )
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
