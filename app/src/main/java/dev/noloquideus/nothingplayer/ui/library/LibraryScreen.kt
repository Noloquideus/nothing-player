package dev.noloquideus.nothingplayer.ui.library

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
import androidx.compose.material3.TextButton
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
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.MiniPlayer
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.NothingSegmentedControl
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.download.DownloadTrackSheet

@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onOpenPlayer: () -> Unit, onOpenGlyph: () -> Unit, onOpenEqualizer: () -> Unit, onOpenRadio: () -> Unit, onOpenWrapped: () -> Unit) {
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
    val selectedSmartFilter by viewModel.selectedSmartFilter.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var draggingUri by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var selectedTab by remember { mutableStateOf("TRACKS") }
    var searchOpen by remember { mutableStateOf(false) }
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                NothingDotTitle("LIBARY")
                TextButton(onClick = onOpenWrapped) { Text("WRAPPED", color = NothingRed) }
            }
            Text("${allTracks.size} songs · On this device", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::setSearchQuery,
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text("Search songs") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Songs", "Artists").forEachIndexed { index, label ->
                    val active = (selectedTab == "TRACKS") == (index == 0)
                    Text(label, modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (active) NothingRed else NothingSurfaceHigh)
                        .clickable {
                            selectedTab = if (index == 0) "TRACKS" else "ARTISTS"
                            if (index == 1) viewModel.openArtists()
                        }.padding(horizontal = 16.dp, vertical = 9.dp),
                        color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LibraryViewModel.SmartFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        LibraryViewModel.SmartFilter.ALL -> "All"
                        LibraryViewModel.SmartFilter.RECENTLY_PLAYED -> "Recent"
                        LibraryViewModel.SmartFilter.MOST_PLAYED -> "Top"
                        LibraryViewModel.SmartFilter.FAVORITES -> "Favorites"
                        LibraryViewModel.SmartFilter.NEVER_PLAYED -> "Unplayed"
                    }
                    Text(label, modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (selectedSmartFilter == filter) NothingRed else NothingSurfaceHigh).clickable { viewModel.setSmartFilter(filter) }.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recently added  ↓", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("+ Add", modifier = Modifier.clickable(onClick = viewModel::openCreateSong).padding(6.dp), color = NothingRed, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }
            if (allTracks.isEmpty()) {
                EmptyLibrary(onImport = viewModel::openCreateSong)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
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
                                    if (dragOffset <= -64f) { viewModel.moveUp(track); dragOffset += 64f }
                                    if (dragOffset >= 64f) { viewModel.moveDown(track); dragOffset -= 64f }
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                Text("⌂\nHome", modifier = Modifier.clickable { searchOpen = false; viewModel.setSearchQuery("") }.padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Text("⌕\nSearch", modifier = Modifier.clickable { searchOpen = true }.padding(8.dp), color = if (searchOpen) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Text("▤\nLibrary", modifier = Modifier.padding(8.dp), color = NothingRed, style = MaterialTheme.typography.labelLarge)
                Text("◉\nRadio", modifier = Modifier.clickable(onClick = onOpenRadio).padding(8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                Text("◉\nStudio", modifier = Modifier.clickable(onClick = onOpenGlyph).padding(8.dp), style = MaterialTheme.typography.labelLarge)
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
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "track-drag-offset",
    )
    val lift by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "track-drag-lift",
    )
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (isDragging) NothingSurfaceHigh else MaterialTheme.colorScheme.background)
            .graphicsLayer {
                translationY = animatedOffset
                scaleX = lift
                scaleY = lift
                shadowElevation = if (isDragging) 12.dp.toPx() else 0f
            }
            .pointerInput(track.uri) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { change, amount -> change.consume(); onDrag(amount.y) },
                )
            }
            .clickable(enabled = track.isAvailable, onClick = onClick).padding(horizontal = 0.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(track)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(
                if (track.isAvailable) track.artist else "File unavailable",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (track.isAvailable) {
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Track actions") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit track", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = { menuOpen = false; onEdit() },
                    )
                    DropdownMenuItem(text = { Text("Play next", style = MaterialTheme.typography.bodyMedium) }, onClick = { menuOpen = false; onPlayNext() })
                    DropdownMenuItem(text = { Text("Add to queue", style = MaterialTheme.typography.bodyMedium) }, onClick = { menuOpen = false; onAddToQueue() })
                    DropdownMenuItem(
                        text = { Text("Remove", style = MaterialTheme.typography.bodyMedium) },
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
    ArtworkImage(track.artwork, "Album artwork", Modifier, 52.dp)
}
