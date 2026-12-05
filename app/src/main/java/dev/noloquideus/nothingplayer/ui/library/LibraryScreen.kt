package dev.noloquideus.nothingplayer.ui.library

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.Image
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.MiniPlayer
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.download.DownloadTrackSheet

@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onOpenPlayer: () -> Unit, onOpenGlyph: () -> Unit, onOpenEqualizer: () -> Unit) {
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val editingTrack by viewModel.editingTrack.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val downloadSheetOpen by viewModel.downloadSheetOpen.collectAsStateWithLifecycle()
    val createSongOpen by viewModel.createSongOpen.collectAsStateWithLifecycle()
    val metadataResults by viewModel.metadataResults.collectAsStateWithLifecycle()
    val metadataSearching by viewModel.metadataSearching.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val artistSheetOpen by viewModel.artistSheetOpen.collectAsStateWithLifecycle()
    val selectedArtistId by viewModel.selectedArtistId.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var draggingUri by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var selectedTab by remember { mutableStateOf("TRACKS") }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.import(uris)
    }
    var pendingAttach by remember { mutableStateOf<Track?>(null) }
    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val track = pendingAttach
        pendingAttach = null
        if (uri != null && track != null) viewModel.attachAudio(track, uri)
    }
    LaunchedEffect(message) {
        message?.let { snackbars.showSnackbar(it); viewModel.clearMessage() }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbars) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("LIBRARY.", style = MaterialTheme.typography.displayLarge)
                    Text(
                        "${allTracks.size.toString().padStart(2, '0')} TRACKS / LOCAL STORAGE",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Spacer(Modifier.width(2.dp))
                IconButton(
                    onClick = viewModel::openCreateSong,
                    modifier = Modifier.background(NothingRed, CircleShape).size(52.dp),
                ) { Icon(Icons.Default.Add, "Import MP3 files", modifier = Modifier.size(30.dp)) }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setSearchQuery,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Search your music") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("TRACKS", "ARTISTS", "ALBUMS", "PLAYLISTS").forEach { tab ->
                    val active = selectedTab == tab
                    Text(
                        tab,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.background)
                            .clickable {
                                selectedTab = tab
                                if (tab == "ARTISTS") viewModel.openArtists()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        color = if (active) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("ALL TRACKS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("⇵  TITLE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (allTracks.isEmpty()) {
                EmptyLibrary(onImport = viewModel::openCreateSong)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(tracks, key = { _, track -> track.uri }) { _, track ->
                        TrackRow(
                            track,
                            selected = playback.currentMediaId == track.uri,
                            onClick = { if (playback.currentMediaId == track.uri) onOpenPlayer() else viewModel.play(track) },
                            onRemove = { viewModel.remove(track) },
                            onEdit = { viewModel.beginEdit(track) },
                            onPlayNext = { viewModel.playNext(track) },
                            onAddToQueue = { viewModel.addToQueue(track) },
                            onAttach = { pendingAttach = track; attachLauncher.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) },
                            isDragging = draggingUri == track.uri,
                            dragOffset = if (draggingUri == track.uri) dragOffset else 0f,
                            onDragStart = { draggingUri = track.uri; dragOffset = 0f },
                            onDrag = { delta ->
                                if (draggingUri == track.uri) {
                                    dragOffset += delta
                                    if (dragOffset <= -56f) { viewModel.moveUp(track); dragOffset += 56f }
                                    if (dragOffset >= 56f) { viewModel.moveDown(track); dragOffset -= 56f }
                                }
                            },
                            onDragEnd = { draggingUri = null; dragOffset = 0f },
                        )
                    }
                }
            }
            val current = allTracks.firstOrNull { it.uri == playback.currentMediaId }
            if (current != null) {
                MiniPlayer(current, playback, onOpenPlayer, viewModel::togglePlayPause)
                Spacer(Modifier.height(10.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("LIBRARY", color = NothingRed, style = MaterialTheme.typography.labelLarge)
                Text(
                    "GLYPH",
                    modifier = Modifier.clickable(onClick = onOpenGlyph).padding(8.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text("EQ", modifier = Modifier.clickable(onClick = onOpenEqualizer).padding(8.dp), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
    editingTrack?.let { track ->
        TrackEditorSheet(
            track = track,
            onDismiss = viewModel::cancelEdit,
            onReplaceAudio = { uri ->
                viewModel.attachAudio(track, uri)
                viewModel.cancelEdit()
            },
            onSave = viewModel::saveEdits,
        )
    }
    if (downloadSheetOpen) {
        DownloadTrackSheet(
            state = downloadState,
            onDismiss = viewModel::closeDownload,
            onStart = { url ->
                viewModel.startDownload(url)
            },
            onCancel = viewModel::cancelDownload,
            onRetry = viewModel::retryDownload,
        )
    }
    if (createSongOpen) {
        CreateSongSheet(
            results = metadataResults,
            searching = metadataSearching,
            onSearch = viewModel::searchMetadata,
            onSaveMetadata = viewModel::saveMetadata,
            onPickMp3 = {
                viewModel.closeCreateSong()
                importer.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*"))
            },
            onYouTube = { url ->
                viewModel.closeCreateSong()
                viewModel.startDownload(url)
            },
            onDismiss = viewModel::closeCreateSong,
        )
    }
    if (artistSheetOpen) {
        ArtistSheet(
            artists = artists,
            tracks = allTracks,
            selectedId = selectedArtistId,
            onSelect = viewModel::selectArtist,
            onCreate = viewModel::createArtist,
            onDelete = viewModel::deleteArtist,
            onAttachSong = viewModel::attachTrackToArtist,
            onDismiss = viewModel::closeArtists,
        )
    }
}

@Composable
private fun EmptyLibrary(onImport: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Default.GraphicEq, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
        Text("NO TRACKS YET", style = MaterialTheme.typography.titleLarge)
        Text("Choose MP3 files stored on this device", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onImport) { Text("IMPORT MUSIC") }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    selected: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onEdit: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAttach: () -> Unit,
    isDragging: Boolean,
    dragOffset: Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val animatedOffset by animateFloatAsState(
        targetValue = if (isDragging) dragOffset else 0f,
        animationSpec = tween(120),
        label = "track-drag-offset",
    )
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (isDragging || selected) NothingSurfaceHigh else MaterialTheme.colorScheme.background)
            .graphicsLayer { translationY = animatedOffset }
            .pointerInput(track.uri) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { change, amount -> change.consume(); onDrag(amount.y) },
                )
            }
            .clickable(enabled = track.isAvailable, onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(track)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                fontWeight = FontWeight.Bold,
                color = if (selected) NothingRed else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (track.isAvailable) track.artist else "File unavailable",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (track.isAvailable) {
            Text(dev.noloquideus.nothingplayer.ui.components.formatDuration(track.durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Track actions") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit track") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = { menuOpen = false; onEdit() },
                    )
                    DropdownMenuItem(text = { Text("Play next") }, onClick = { menuOpen = false; onPlayNext() })
                    DropdownMenuItem(text = { Text("Add to queue") }, onClick = { menuOpen = false; onAddToQueue() })
                    DropdownMenuItem(
                        text = { Text("Remove") },
                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = { menuOpen = false; onRemove() },
                    )
                }
            }
        } else {
            IconButton(onClick = onAttach) { Icon(Icons.Default.Link, "Attach MP3") }
            IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "Remove unavailable track") }
        }
    }
}

@Composable
private fun TrackArtwork(track: Track) {
    val bitmap = remember(track.uri, track.artwork) {
        track.artwork?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            Modifier.size(52.dp).background(NothingSurfaceHigh, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
