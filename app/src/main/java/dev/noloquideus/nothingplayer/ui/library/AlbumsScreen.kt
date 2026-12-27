package dev.noloquideus.nothingplayer.ui.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.AlbumTrackEntity
import dev.noloquideus.nothingplayer.data.AlbumEntity
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.withPreset
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings
import dev.noloquideus.nothingplayer.model.personalSettings
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.components.MiniPlayer
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.artwork.ArtworkCropDialog
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun AlbumsScreen(viewModel: AlbumViewModel, libraryViewModel: LibraryViewModel, onBack: () -> Unit, onOpenPlayer: () -> Unit, onImportPlaylists: () -> Unit = {}) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val memberships by viewModel.memberships.collectAsStateWithLifecycle()
    val library by viewModel.libraryTracks.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val activeAlbumId by viewModel.activeAlbumId.collectAsStateWithLifecycle()
    val selectedId by viewModel.selectedAlbumId.collectAsStateWithLifecycle()
    val editingUri by viewModel.editingTrackUri.collectAsStateWithLifecycle()
    val presets by libraryViewModel.glyphPresets.collectAsStateWithLifecycle()
    val globalEq by libraryViewModel.globalEqualizer.collectAsStateWithLifecycle()
    val selected = albums.firstOrNull { it.id == selectedId }
    val libraryByUri = remember(library) { library.associateBy(Track::uri) }
    val currentTrack = playback.currentMediaId?.let(libraryByUri::get)
    val albumTracks = remember(selectedId, memberships, library) {
        memberships.asSequence().filter { it.albumId == selectedId }.sortedBy { it.sortOrder }
            .mapNotNull { member -> libraryByUri[member.trackUri]?.let { member to it } }.toList()
    }
    var createOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }
    var queueMenuOpen by remember { mutableStateOf(false) }
    var playlistQuery by remember { mutableStateOf("") }
    var playlistGrid by remember { mutableStateOf(true) }
    var playlistSortMenu by remember { mutableStateOf(false) }
    var playlistSort by remember { mutableStateOf(trNow("Recently added")) }
    val visibleAlbums = remember(albums, memberships, library, playlistQuery, playlistSort) {
        val filtered = albums.filter { playlistQuery.isBlank() || it.title.contains(playlistQuery, ignoreCase = true) }
        when (playlistSort) {
            "Most tracks" -> filtered.sortedByDescending { album -> memberships.count { it.albumId == album.id } }
            trNow("Name A–Z") -> filtered.sortedBy { it.title.lowercase() }
            else -> filtered.sortedByDescending { it.createdAt }
        }
    }
    val editing = albumTracks.firstOrNull { it.first.trackUri == editingUri }
    BackHandler(selectedId != null) { viewModel.selectAlbum(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (selectedId == null) onBack() else viewModel.selectAlbum(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            if (selected != null) {
                ArtworkImage(selected.artwork ?: albumTracks.firstOrNull()?.second?.artwork, tr("Edit playlist cover"),
                    Modifier.clickable { renameOpen = true }, 48.dp)
                Spacer(Modifier.width(10.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(if (selected == null) "PLAYLISTS" else selected.title,
                style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected == null) {
                IconButton(onClick = { createOpen = true }) { Icon(Icons.Default.Add, tr("Create playlist"), tint = NothingRed) }
            } else {
                IconButton(onClick = { renameOpen = true }) { Icon(Icons.Default.Edit, tr("Rename playlist")) }
                IconButton(onClick = { queueMenuOpen = true }) { Icon(Icons.Default.MoreVert, tr("Queue")) }
                IconButton(onClick = { deleteOpen = true }) { Icon(Icons.Default.Delete, tr("Delete playlist")) }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (selected == null) {
            OutlinedButton(onClick=onImportPlaylists, modifier=Modifier.fillMaxWidth()) {
                Text(tr("Import playlists") + " / Spotify · YouTube · Apple Music")
            }
            Spacer(Modifier.height(8.dp))
            if (albums.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(tr("Your playlists start with songs in Library."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { createOpen = true }) { Text(tr("CREATE PLAYLIST")) }
                }
            } else {
                OutlinedTextField(
                    value = playlistQuery,
                    onValueChange = { playlistQuery = it },
                    placeholder = { Text(tr("Search playlists")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Surface(onClick = { playlistSortMenu = true }, shape = RoundedCornerShape(18.dp), color = NothingSurfaceHigh) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(playlistSort, style = MaterialTheme.typography.bodySmall)
                                Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp))
                            }
                        }
                        androidx.compose.material3.DropdownMenu(expanded = playlistSortMenu, onDismissRequest = { playlistSortMenu = false }) {
                            listOf(tr("Recently added"), tr("Name A–Z"), tr("Most tracks")).forEach { option ->
                                androidx.compose.material3.DropdownMenuItem(text = { Text(option) }, onClick = { playlistSort = option; playlistSortMenu = false })
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { playlistGrid = true }) { Icon(Icons.Default.GridView, tr("Grid"), tint = if (playlistGrid) NothingWhite else MaterialTheme.colorScheme.onSurfaceVariant) }
                    IconButton(onClick = { playlistGrid = false }) { Icon(Icons.Default.ViewList, tr("List"), tint = if (!playlistGrid) NothingWhite else MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (playlistGrid) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        gridItems(visibleAlbums, key = { it.id }, contentType = { "playlist-card" }) { album ->
                            val members = memberships.filter { it.albumId == album.id }
                            val cover = album.artwork ?: members.firstNotNullOfOrNull { libraryByUri[it.trackUri]?.artwork }
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NothingSurfaceHigh)
                                    .clickable { viewModel.selectAlbum(album.id) },
                            ) {
                                ArtworkImage(cover, tr("Playlist cover"), Modifier.fillMaxWidth().aspectRatio(1f))
                                Column(Modifier.padding(10.dp)) {
                                    Text(album.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                    Text("${members.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (playlistQuery.isBlank()) {
                            item(key = "new-playlist", contentType = "new-playlist-card") {
                                Column(
                                    Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))
                                        .background(NothingSurface).clickable { createOpen = true },
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(21.dp)).background(NothingSurfaceHigh), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, tr("New playlist"), tint = NothingRed)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(tr("New playlist"), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(visibleAlbums, key = { it.id }, contentType = { "playlist-row" }) { album ->
                            val members = memberships.filter { it.albumId == album.id }
                            val cover = album.artwork ?: members.firstNotNullOfOrNull { libraryByUri[it.trackUri]?.artwork }
                            Row(Modifier.fillMaxWidth().background(NothingSurfaceHigh, RoundedCornerShape(14.dp)).clickable { viewModel.selectAlbum(album.id) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                ArtworkImage(cover, tr("Playlist cover"), Modifier.size(64.dp), 64.dp)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(album.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${members.size} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("›", style = MaterialTheme.typography.titleLarge, color = NothingRed)
                            }
                        }
                    }
                }
            }
        } else {
            Button(onClick = { addOpen = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text(tr("ADD SONGS FROM LIBRARY"))
            }
            Spacer(Modifier.height(10.dp))
            if (albumTracks.isEmpty()) {
                Text(tr("No songs yet. Add them from your local library."), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(albumTracks, key = { it.first.trackUri }) { (member, track) ->
                    val playingHere = playback.currentMediaId == track.uri && activeAlbumId == selected.id
                    Row(Modifier.fillMaxWidth().background(NothingSurfaceHigh, RoundedCornerShape(12.dp))
                        .clickable(enabled = track.isAvailable) {
                            if (playingHere) onOpenPlayer() else viewModel.play(selected.id, track.uri)
                        }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(track.artwork, tr("Artwork"), Modifier.size(46.dp), 46.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(track.title, style = MaterialTheme.typography.bodyLarge, color = if (playingHere) NothingRed else MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (track.isAvailable) track.artist else tr("File unavailable"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { viewModel.requestEdit(track.uri) }) { Icon(Icons.Default.Tune, tr("Playlist track effects"), tint = NothingRed) }
                        IconButton(onClick = { viewModel.removeTrack(selected.id, track.uri) }) { Icon(Icons.Default.Delete, tr("Remove from playlist")) }
                    }
                }
            }
        }
    }

    }
    if (createOpen) AlbumEditorDialog(null, null, onDismiss = { createOpen = false }) { name, artwork ->
        viewModel.createAlbum(name, artwork); createOpen = false
    }
    if (renameOpen && selected != null) AlbumEditorDialog(selected, albumTracks.firstOrNull()?.second?.artwork, onDismiss = { renameOpen = false }) { name, artwork ->
        viewModel.updateAlbum(selected.id, name, artwork); renameOpen = false
    }
    if (deleteOpen && selected != null) AlertDialog(onDismissRequest = { deleteOpen = false }, title = { Text("Delete ${selected.title}?") },
        text = { Text(tr("Songs remain in Library. Only this playlist and its settings are removed.")) },
        confirmButton = { TextButton(onClick = { viewModel.deleteAlbum(selected.id); deleteOpen = false }) { Text(tr("DELETE"), color = NothingRed) } },
        dismissButton = { TextButton(onClick = { deleteOpen = false }) { Text(tr("CANCEL")) } })
    if (addOpen && selected != null) {
        var query by remember(selected.id) { mutableStateOf("") }
        val existing = memberships.filter { it.albumId == selected.id }.map { it.trackUri }.toSet()
        FullScreenOverlay(tr("ADD SONGS"), selected.title, { addOpen = false }) {
            OutlinedTextField(query, { query = it }, label = { Text(tr("Search Library")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(library.filter { it.uri !in existing && (query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true)) }, key = Track::uri) { track ->
                    Row(Modifier.fillMaxWidth().clickable { viewModel.addTrack(selected.id, track) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(track.artwork, tr("Artwork"), Modifier.size(44.dp), 44.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        Icon(Icons.Default.Add, tr("Add"), tint = NothingRed)
                    }
                }
            }
            Button(onClick = { addOpen = false }, modifier = Modifier.fillMaxWidth()) { Text(tr("DONE")) }
        }
    }
    if (queueMenuOpen && selected != null) {
        PlaylistQueueSheet(
            title = selected.title,
            onDismiss = { queueMenuOpen = false },
            onOriginal = { queueMenuOpen = false; viewModel.activateOriginal(selected.id) },
            onRandom = { queueMenuOpen = false; viewModel.activateRandom(selected.id) },
            onDiscovery = { queueMenuOpen = false; viewModel.activateDiscovery(selected.id) },
            onDna = { queueMenuOpen = false; viewModel.activateDna(selected.id) },
            onHarmony = { queueMenuOpen = false; viewModel.activateHarmony(selected.id) },
        )
    }
    editing?.let { (member, track) ->
        AlbumTrackEffectsEditor(
            track = track,
            member = member,
            globalEq = globalEq,
            presets = presets,
            onDismiss = viewModel::clearEdit,
            onSave = { settings -> viewModel.updateSettings(member.albumId, member.trackUri, settings); viewModel.clearEdit() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistQueueSheet(title: String, onDismiss: () -> Unit, onOriginal: () -> Unit, onRandom: () -> Unit, onDiscovery: () -> Unit, onDna: () -> Unit, onHarmony: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("QUEUE · $title", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PlaylistQueueAction(Icons.Default.Reorder, tr("Original"), tr("Original playlist order"), onOriginal)
            PlaylistQueueAction(Icons.Default.Shuffle, tr("Random"), tr("Shuffle playlist tracks"), onRandom)
            PlaylistQueueAction(Icons.Default.Explore, tr("Discovery"), tr("Least played tracks first"), onDiscovery)
            PlaylistQueueAction(Icons.Default.Tune, tr("DNA queue"), tr("Queue by acoustic similarity"), onDna)
            PlaylistQueueAction(Icons.Default.MusicNote, tr("Harmony"), tr("Popular tracks in compatible keys"), onHarmony)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .7f))
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PlaylistQueueAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(NothingSurface), contentAlignment = Alignment.Center) {
            Icon(icon, tr(title), tint = NothingWhite, modifier = Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AlbumEditorDialog(album: AlbumEntity?, fallbackArtwork: ByteArray?, onDismiss: () -> Unit, onSave: (String, ByteArray?) -> Unit) {
    var name by remember(album?.id) { mutableStateOf(album?.title.orEmpty()) }
    var artwork by remember(album?.id) { mutableStateOf(album?.artwork) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cropUri = uri
    }
    val chooseArtwork = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (album == null) "CREATE PLAYLIST" else "EDIT PLAYLIST") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ArtworkImage(artwork ?: fallbackArtwork, tr("Playlist cover"), Modifier.clickable { chooseArtwork() }, 88.dp)
                Column {
                    TextButton(onClick = chooseArtwork) { Text(if (artwork == null) "CHOOSE COVER" else "CHANGE COVER") }
                    if (artwork != null) TextButton(onClick = { artwork = null }) { Text("REMOVE COVER", color = NothingRed) }
                }
            }
            OutlinedTextField(name, { name = it }, label = { Text(tr("Playlist name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { TextButton(onClick = { onSave(name.trim(), artwork) }, enabled = name.isNotBlank()) { Text(tr("SAVE"), color = NothingRed) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("CANCEL")) } })
    cropUri?.let { uri ->
        ArtworkCropDialog(uri, onDismiss = { cropUri = null }, onApplied = { bytes -> artwork = bytes; cropUri = null })
    }
}

@Composable
private fun AlbumTrackEffectsEditor(track: Track, member: AlbumTrackEntity, globalEq: EqualizerSettings, presets: List<CustomGlyphPreset>, onDismiss: () -> Unit, onSave: (TrackPersonalSettings) -> Unit) {
    var settings by remember(member.albumId, member.trackUri) { mutableStateOf(member.applyTo(track).personalSettings()) }
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val glyphFlow = remember(context) { dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository(context).settings }
    val glyphConfig by glyphFlow.collectAsStateWithLifecycle(initialValue = dev.noloquideus.nothingplayer.glyph.GlyphSettings())
    val compatiblePresets = dev.noloquideus.nothingplayer.glyph.GlyphBuiltInPresets.forProfile(glyphConfig.phoneProfile) + presets.filter { it.supports(glyphConfig.phoneProfile) }
    val eq = settings.equalizer
    FullScreenOverlay(tr("PLAYLIST EFFECTS"), track.title, onDismiss) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("These settings apply only when this song plays from this playlist."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text("GLYPH", style = MaterialTheme.typography.titleMedium)
            FilterChip(selected = settings.glyphMode == null && settings.glyphCustomPresetId == null && settings.glyphIntensity == null,
                onClick = { settings = settings.copy(glyphMode = null, glyphCustomPresetId = null, glyphIntensity = null) }, label = { Text(tr("GLOBAL")) })
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlyphMode.entries.forEach { mode -> FilterChip(selected = settings.glyphMode == mode.name, onClick = {
                    settings = settings.copy(glyphMode = mode.name, glyphCustomPresetId = null, glyphIntensity = settings.glyphIntensity ?: 0.75f)
                }, label = { Text(mode.name) }) }
            }
            if (compatiblePresets.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    compatiblePresets.forEach { preset -> FilterChip(selected = settings.glyphCustomPresetId == preset.id, onClick = {
                        settings = settings.copy(glyphMode = null, glyphCustomPresetId = preset.id, glyphIntensity = settings.glyphIntensity ?: 0.75f)
                    }, label = { Text(preset.name) }) }
                }
            }
            if (settings.glyphMode != null || settings.glyphCustomPresetId != null || settings.glyphIntensity != null) {
                Text("Intensity ${((settings.glyphIntensity ?: 0.75f) * 100).toInt()}%")
                Slider(settings.glyphIntensity ?: 0.75f, { settings = settings.copy(glyphIntensity = it) })
            }
            Text(tr("EQUALIZER"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(eq == null, { settings = settings.copy(equalizer = null) }, label = { Text("GLOBAL") })
                FilterChip(eq != null, { settings = settings.copy(equalizer = eq ?: globalEq) }, label = { Text("CUSTOM") })
            }
            if (eq != null) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(tr("Enabled")); Switch(eq.enabled, { settings = settings.copy(equalizer = eq.copy(enabled = it)) }) }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(tr("Parametric")); Switch(eq.parametric, { settings = settings.copy(equalizer = eq.copy(parametric = it)) }) }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EqualizerPreset.entries.forEach { preset -> FilterChip(eq.preset == preset, {
                        settings = settings.copy(equalizer = eq.withPreset(preset))
                    }, label = { Text(preset.name) }) }
                }
                eq.gains.forEachIndexed { index, gain ->
                    Text("${listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")[index]} Hz · ${(gain * 12).toInt()} dB", style = MaterialTheme.typography.labelSmall)
                    Slider(gain, { value -> settings = settings.copy(equalizer = eq.copy(preset = EqualizerPreset.CUSTOM, gains = eq.gains.toMutableList().also { it[index] = value })) }, valueRange = -1f..1f)
                }
            }
            Text(tr("CROSSFADE AFTER THIS SONG"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to tr("GLOBAL"), true to tr("ON"), false to tr("OFF")).forEach { (value, label) ->
                    FilterChip(settings.crossfadeEnabled == value, { settings = settings.copy(crossfadeEnabled = value, crossfadeDurationMs = if (value == null) null else settings.crossfadeDurationMs ?: 4_000L) }, label = { Text(label) })
                }
            }
            if (settings.crossfadeEnabled == true) {
                Text("Duration ${((settings.crossfadeDurationMs ?: 4_000L) / 1_000L)} sec")
                Slider((settings.crossfadeDurationMs ?: 4_000L) / 1_000f, { settings = settings.copy(crossfadeDurationMs = it.toInt() * 1_000L) }, valueRange = 1f..12f, steps = 10)
            }
        }
        Button(onClick = { onSave(settings) }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) { Text(tr("SAVE FOR THIS PLAYLIST")) }
    }
}
