package dev.noloquideus.nothingplayer.ui.library

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.AlbumTrackEntity
import dev.noloquideus.nothingplayer.data.AlbumEntity
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.defaultGains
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

@Composable
fun AlbumsScreen(viewModel: AlbumViewModel, libraryViewModel: LibraryViewModel, onBack: () -> Unit, onOpenPlayer: () -> Unit) {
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
    val editing = albumTracks.firstOrNull { it.first.trackUri == editingUri }
    BackHandler(selectedId != null) { viewModel.selectAlbum(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (selectedId == null) onBack() else viewModel.selectAlbum(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            if (selected != null) {
                ArtworkImage(selected.artwork ?: albumTracks.firstOrNull()?.second?.artwork, "Edit album cover",
                    Modifier.clickable { renameOpen = true }, 48.dp)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                NothingDotTitle(if (selected == null) "ALBUMS" else "ALBUM", compact = true)
                Text(if (selected == null) "${albums.size} ${if (albums.size == 1) "album" else "albums"} · local library" else selected.title,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selected == null) {
                IconButton(onClick = { createOpen = true }) { Icon(Icons.Default.Add, "Create album", tint = NothingRed) }
            } else {
                IconButton(onClick = { renameOpen = true }) { Icon(Icons.Default.Edit, "Rename album") }
                IconButton(onClick = { deleteOpen = true }) { Icon(Icons.Default.Delete, "Delete album") }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (selected == null) {
            if (albums.isEmpty()) {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Your albums start with songs in Library.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { createOpen = true }) { Text("CREATE ALBUM") }
                }
            } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(albums, key = { it.id }) { album ->
                    val members = memberships.filter { it.albumId == album.id }
                    val cover = album.artwork ?: members.firstNotNullOfOrNull { libraryByUri[it.trackUri]?.artwork }
                    Row(Modifier.fillMaxWidth().background(NothingSurfaceHigh, RoundedCornerShape(14.dp))
                        .clickable { viewModel.selectAlbum(album.id) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(cover, "Album cover", Modifier.size(58.dp), 58.dp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(album.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${members.size} songs", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = NothingRed)
                    }
                }
            }
        } else {
            Button(onClick = { addOpen = true }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("ADD SONGS FROM LIBRARY")
            }
            Spacer(Modifier.height(10.dp))
            if (albumTracks.isEmpty()) {
                Text("No songs yet. Add them from your local library.", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(albumTracks, key = { it.first.trackUri }) { (member, track) ->
                    val playingHere = playback.currentMediaId == track.uri && activeAlbumId == selected.id
                    Row(Modifier.fillMaxWidth().background(NothingSurfaceHigh, RoundedCornerShape(12.dp))
                        .clickable(enabled = track.isAvailable) {
                            if (playingHere) onOpenPlayer() else viewModel.play(selected.id, track.uri)
                        }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(track.artwork, "Artwork", Modifier.size(46.dp), 46.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(track.title, style = MaterialTheme.typography.bodyLarge, color = if (playingHere) NothingRed else MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (track.isAvailable) track.artist else "File unavailable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { viewModel.requestEdit(track.uri) }) { Icon(Icons.Default.Tune, "Album track effects", tint = NothingRed) }
                        IconButton(onClick = { viewModel.removeTrack(selected.id, track.uri) }) { Icon(Icons.Default.Delete, "Remove from album") }
                    }
                }
            }
        }
        if (currentTrack != null) {
            Spacer(Modifier.height(6.dp))
            MiniPlayer(currentTrack, playback, onOpenPlayer, viewModel::togglePlayPause)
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
        text = { Text("Songs remain in Library. Only this album and its settings are removed.") },
        confirmButton = { TextButton(onClick = { viewModel.deleteAlbum(selected.id); deleteOpen = false }) { Text("DELETE", color = NothingRed) } },
        dismissButton = { TextButton(onClick = { deleteOpen = false }) { Text("CANCEL") } })
    if (addOpen && selected != null) {
        var query by remember(selected.id) { mutableStateOf("") }
        val existing = memberships.filter { it.albumId == selected.id }.map { it.trackUri }.toSet()
        FullScreenOverlay("ADD SONGS", selected.title, { addOpen = false }) {
            OutlinedTextField(query, { query = it }, label = { Text("Search Library") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(library.filter { it.uri !in existing && (query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true)) }, key = Track::uri) { track ->
                    Row(Modifier.fillMaxWidth().clickable { viewModel.addTrack(selected.id, track) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(track.artwork, "Artwork", Modifier.size(44.dp), 44.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        Icon(Icons.Default.Add, "Add", tint = NothingRed)
                    }
                }
            }
            Button(onClick = { addOpen = false }, modifier = Modifier.fillMaxWidth()) { Text("DONE") }
        }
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

@Composable
private fun AlbumEditorDialog(album: AlbumEntity?, fallbackArtwork: ByteArray?, onDismiss: () -> Unit, onSave: (String, ByteArray?) -> Unit) {
    var name by remember(album?.id) { mutableStateOf(album?.title.orEmpty()) }
    var artwork by remember(album?.id) { mutableStateOf(album?.artwork) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cropUri = uri
    }
    val chooseArtwork = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (album == null) "CREATE ALBUM" else "EDIT ALBUM") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ArtworkImage(artwork ?: fallbackArtwork, "Album cover", Modifier.clickable { chooseArtwork() }, 88.dp)
                Column {
                    TextButton(onClick = chooseArtwork) { Text(if (artwork == null) "CHOOSE COVER" else "CHANGE COVER") }
                    if (artwork != null) TextButton(onClick = { artwork = null }) { Text("REMOVE COVER", color = NothingRed) }
                }
            }
            OutlinedTextField(name, { name = it }, label = { Text("Album name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }, confirmButton = { TextButton(onClick = { onSave(name.trim(), artwork) }, enabled = name.isNotBlank()) { Text("SAVE", color = NothingRed) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } })
    cropUri?.let { uri ->
        ArtworkCropDialog(uri, onDismiss = { cropUri = null }, onApplied = { bytes -> artwork = bytes; cropUri = null })
    }
}

@Composable
private fun AlbumTrackEffectsEditor(track: Track, member: AlbumTrackEntity, globalEq: EqualizerSettings, presets: List<CustomGlyphPreset>, onDismiss: () -> Unit, onSave: (TrackPersonalSettings) -> Unit) {
    var settings by remember(member.albumId, member.trackUri) { mutableStateOf(member.applyTo(track).personalSettings()) }
    val eq = settings.equalizer
    FullScreenOverlay("ALBUM EFFECTS", track.title, onDismiss) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("These settings apply only when this song plays from this album.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Text("GLYPH", style = MaterialTheme.typography.titleMedium)
            FilterChip(selected = settings.glyphMode == null && settings.glyphCustomPresetId == null && settings.glyphIntensity == null,
                onClick = { settings = settings.copy(glyphMode = null, glyphCustomPresetId = null, glyphIntensity = null) }, label = { Text("GLOBAL") })
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlyphMode.entries.forEach { mode -> FilterChip(selected = settings.glyphMode == mode.name, onClick = {
                    settings = settings.copy(glyphMode = mode.name, glyphCustomPresetId = null, glyphIntensity = settings.glyphIntensity ?: 0.75f)
                }, label = { Text(mode.name) }) }
            }
            if (presets.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { preset -> FilterChip(selected = settings.glyphCustomPresetId == preset.id, onClick = {
                        settings = settings.copy(glyphMode = null, glyphCustomPresetId = preset.id, glyphIntensity = settings.glyphIntensity ?: 0.75f)
                    }, label = { Text(preset.name) }) }
                }
            }
            if (settings.glyphMode != null || settings.glyphCustomPresetId != null || settings.glyphIntensity != null) {
                Text("Intensity ${((settings.glyphIntensity ?: 0.75f) * 100).toInt()}%")
                Slider(settings.glyphIntensity ?: 0.75f, { settings = settings.copy(glyphIntensity = it) })
            }
            Text("EQUALIZER", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(eq == null, { settings = settings.copy(equalizer = null) }, label = { Text("GLOBAL") })
                FilterChip(eq != null, { settings = settings.copy(equalizer = eq ?: globalEq) }, label = { Text("CUSTOM") })
            }
            if (eq != null) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Enabled"); Switch(eq.enabled, { settings = settings.copy(equalizer = eq.copy(enabled = it)) }) }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("Parametric"); Switch(eq.parametric, { settings = settings.copy(equalizer = eq.copy(parametric = it)) }) }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EqualizerPreset.entries.forEach { preset -> FilterChip(eq.preset == preset, {
                        settings = settings.copy(equalizer = eq.copy(preset = preset, gains = if (preset == EqualizerPreset.CUSTOM) eq.gains else preset.defaultGains()))
                    }, label = { Text(preset.name) }) }
                }
                eq.gains.forEachIndexed { index, gain ->
                    Text("${listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")[index]} Hz · ${(gain * 12).toInt()} dB", style = MaterialTheme.typography.labelSmall)
                    Slider(gain, { value -> settings = settings.copy(equalizer = eq.copy(preset = EqualizerPreset.CUSTOM, gains = eq.gains.toMutableList().also { it[index] = value })) }, valueRange = -1f..1f)
                }
            }
            Text("CROSSFADE AFTER THIS SONG", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "GLOBAL", true to "ON", false to "OFF").forEach { (value, label) ->
                    FilterChip(settings.crossfadeEnabled == value, { settings = settings.copy(crossfadeEnabled = value, crossfadeDurationMs = if (value == null) null else settings.crossfadeDurationMs ?: 4_000L) }, label = { Text(label) })
                }
            }
            if (settings.crossfadeEnabled == true) {
                Text("Duration ${((settings.crossfadeDurationMs ?: 4_000L) / 1_000L)} sec")
                Slider((settings.crossfadeDurationMs ?: 4_000L) / 1_000f, { settings = settings.copy(crossfadeDurationMs = it.toInt() * 1_000L) }, valueRange = 1f..12f, steps = 10)
            }
        }
        Button(onClick = { onSave(settings) }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = NothingRed)) { Text("SAVE FOR THIS ALBUM") }
    }
}
