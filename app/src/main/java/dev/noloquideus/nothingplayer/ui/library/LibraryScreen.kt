package dev.noloquideus.nothingplayer.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import dev.noloquideus.nothingplayer.ui.NavigationTile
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.motionPress
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingSegmentedControl
import dev.noloquideus.nothingplayer.ui.theme.DesignHeader
import dev.noloquideus.nothingplayer.ui.theme.DesignTile
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Radio
import androidx.compose.ui.graphics.vector.ImageVector
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.download.DownloadTrackSheet
import dev.noloquideus.nothingplayer.settings.tr

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(viewModel: LibraryViewModel, onOpenAlbums: () -> Unit, onOpenAudioDna: (String) -> Unit, onOpenImported: () -> Unit, onOpenStats: () -> Unit, onOpenDoctor: () -> Unit, onOpenQueueBuilder: () -> Unit, onOpenNowPlaying: () -> Unit, onOriginalQueue: () -> Unit, onOpenCustomDna: () -> Unit, onRandomQueue: () -> Unit, onDiscoveryQueue: () -> Unit, onDnaQueue: () -> Unit, onHarmonyQueue: () -> Unit) {
    val libraryBrowse by viewModel.libraryBrowse.collectAsStateWithLifecycle()
    // Do not measure an empty temporary list before the real initial snapshot
    // arrives: that would clamp a restored deep scroll position to the top.
    val browse = libraryBrowse ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
    val queueMode = browse.scope.sortMode == LibraryFilter.QUEUE.sortKey
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
    val currentMediaId by viewModel.currentMediaId.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val editingTrack by viewModel.editingTrack.collectAsStateWithLifecycle()
    val audioVariants by viewModel.audioVariants.collectAsStateWithLifecycle()
    val glyphPresets by viewModel.glyphPresets.collectAsStateWithLifecycle()
    val globalEqualizer by viewModel.globalEqualizer.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val downloadSheetOpen by viewModel.downloadSheetOpen.collectAsStateWithLifecycle()
    val createSongOpen by viewModel.createSongOpen.collectAsStateWithLifecycle()
    val metadataResults by viewModel.metadataResults.collectAsStateWithLifecycle()
    val metadataSearching by viewModel.metadataSearching.collectAsStateWithLifecycle()
    val metadataSaving by viewModel.metadataSaving.collectAsStateWithLifecycle()
    val metadataError by viewModel.metadataError.collectAsStateWithLifecycle()
    val sourceSearch by viewModel.sourceUiState.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val artistSheetOpen by viewModel.artistSheetOpen.collectAsStateWithLifecycle()
    val selectedArtistId by viewModel.selectedArtistId.collectAsStateWithLifecycle()
    val artistUiState by viewModel.artistUiState.collectAsStateWithLifecycle()
    val artistCatalog by viewModel.artistCatalog.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val theme = LocalDesignState.current.active
    val columns = theme.columns.coerceAtLeast(1)
    val libraryRows = theme.orderedTiles(listOf(
        DesignTile.LIB_ARTISTS, DesignTile.LIB_PLAYLISTS,
    )).chunked(columns)
    val libraryTools = theme.orderedTiles(listOf(DesignTile.HUB_STATS, DesignTile.LIB_DOCTOR))
    val motion = LocalMotionSettings.current
    var draggingUri by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    val dragSwapThreshold = with(LocalDensity.current) { 42.dp.toPx() }
    val folderProgress by viewModel.folderImportProgress.collectAsStateWithLifecycle()
    val searchItemIndex = 1 + libraryRows.size + libraryTools.size + (if (folderProgress == null) 0 else 1)
    val itemKeys = remember(libraryRows, libraryTools, folderProgress != null, browse.tracks, allTracks.isEmpty(), queueMode) {
        buildList {
            add("library-sources")
            libraryRows.forEach { add("library-tiles:${it.joinToString(":") { tile -> tile.name }}") }
            libraryTools.forEach { add("library-tool:${it.name}") }
            if (folderProgress != null) add("library-import-progress")
            add("library-search")
            add("library-track-header")
            if ((queueMode || allTracks.isEmpty()) && browse.tracks.isEmpty()) add("library-empty")
            else browse.tracks.forEach { add("track:${it.uri}") }
        }
    }
    val scrollScope = browse.scope
    val listState = remember(scrollScope) {
        val saved = viewModel.scrollPositions.restore(scrollScope, itemKeys)
        LazyListState(saved?.index ?: if (scrollScope.searching || queueMode) searchItemIndex else 0, saved?.offset ?: 0)
    }
    LaunchedEffect(scrollScope, listState) {
        snapshotFlow {
            if (listState.isScrollInProgress) null else listState.libraryScrollAnchor()
        }.collect { anchor ->
            if (anchor != null) viewModel.scrollPositions.save(scrollScope, anchor)
        }
    }
    DisposableEffect(scrollScope, listState) {
        onDispose {
            listState.libraryScrollAnchor()?.let { viewModel.scrollPositions.save(scrollScope, it) }
        }
    }
    val audioFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) { viewModel.closeCreateSong(); viewModel.importAudioFolder(uri) }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) { viewModel.closeCreateSong(); viewModel.import(uris) }
    }
    var pendingAttach by remember { mutableStateOf<Track?>(null) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var queueMenuOpen by remember { mutableStateOf(false) }
    val attachLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val track = pendingAttach
        pendingAttach = null
        if (uri != null && track != null) viewModel.addLocalAudioVariant(track, uri)
    }
    LaunchedEffect(message) {
        message?.let { snackbars.showSnackbar(dev.noloquideus.nothingplayer.settings.trNow(it)); viewModel.clearMessage() }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbars) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 190.dp),
            verticalArrangement = Arrangement.spacedBy(theme.spacing.dp),
        ) {
            item(key = "library-sources") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(theme.headerTitle(DesignHeader.LIBRARY, tr("LIBRARY")), color = theme.text, style = MaterialTheme.typography.headlineLarge)
                    LibrarySources(imported = false, onLocal = {}, onImported = onOpenImported)
                }
            }
            libraryRows.forEach { row ->
                item(key = "library-tiles:${row.joinToString(":") { it.name }}") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(theme.spacing.dp)) {
                        row.forEach { id ->
                            val (subtitle, icon, action) = when (id) {
                                DesignTile.LIB_ARTISTS -> Triple(tr("Browse music by artist"), Icons.Default.People, viewModel::openArtists)
                                DesignTile.LIB_PLAYLISTS -> Triple(tr("Your saved collections"), Icons.Default.Album, onOpenAlbums)
                                else -> error("Not a Library tile: " + id.name)
                            }
                            NavigationTile(
                                theme.resolveTile(id, tr(id.title), defaultRadius = theme.tileRadius),
                                subtitle, icon, Modifier.weight(1f), action, compact = row.size == 1,
                            )
                        }
                        if (row.size > 1) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            libraryTools.forEach { id ->
                item(key = "library-tool:${id.name}") {
                    val (subtitle, icon, action) = when (id) {
                        DesignTile.HUB_STATS -> Triple(tr("Your listening habits and discoveries"), Icons.Default.GraphicEq, onOpenStats)
                        DesignTile.LIB_DOCTOR -> Triple(tr("Find and repair library issues"), Icons.Default.HealthAndSafety, onOpenDoctor)
                        else -> error("Not a Library tool: " + id.name)
                    }
                    NavigationTile(theme.resolveTile(id, tr(id.title)), subtitle, icon, Modifier.fillMaxWidth(), action, compact = true)
                }
            }
            folderProgress?.let { (completed, total) -> item(key = "library-import-progress") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (total == 0) "Scanning audio folder…" else "Importing audio: $completed / $total",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (total > 0) androidx.compose.material3.LinearProgressIndicator(
                        progress = { completed.toFloat() / total }, modifier = Modifier.fillMaxWidth())
                    else androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            } }
            stickyHeader(key = "library-search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::setSearchQuery,
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { SearchSongsPlaceholder() },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
                )
            }
            item(key = "library-track-header") {
              Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr(if (queueMode) "Current queue" else "My tracks"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text((if (queueMode) browse.tracks.size else allTracks.size).toString(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { filterMenuOpen = !filterMenuOpen }) {
                    Icon(filterIcon(libraryFilter), "Filter: ${libraryFilter.title}", tint = if (filterMenuOpen) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp).rotate(if (filterMenuOpen) 180f else 0f))
                }
                IconButton(onClick = { queueMenuOpen = true }) { Icon(Icons.Default.SyncAlt, tr("Build queue"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = viewModel::openCreateSong) {
                    Icon(Icons.Default.Add, tr("Add track"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
              AnimatedVisibility(
                  visible = filterMenuOpen,
                  enter = expandVertically(animationSpec = motion.tween(MotionEffect.LIST_INSERT)) + fadeIn(animationSpec = motion.tween(MotionEffect.LIST_INSERT)),
                  exit = shrinkVertically(animationSpec = motion.tween(MotionEffect.LIST_REMOVE)) + fadeOut(animationSpec = motion.tween(MotionEffect.LIST_REMOVE)),
              ) {
                  Surface(Modifier.fillMaxWidth().padding(top = 6.dp), color = NothingSurface, shape = RoundedCornerShape(14.dp)) {
                      Column(Modifier.padding(vertical = 4.dp)) {
                          LibraryFilter.entries.forEach { option ->
                              Row(
                                  Modifier.fillMaxWidth().clickable { viewModel.setLibraryFilter(option); filterMenuOpen = false }.padding(horizontal = 12.dp, vertical = 10.dp),
                                  verticalAlignment = Alignment.CenterVertically,
                              ) {
                                  Icon(filterIcon(option), null, tint = if (libraryFilter == option) NothingRed else NothingWhite, modifier = Modifier.size(19.dp))
                                  Text(option.title, Modifier.padding(start = 12.dp), color = if (libraryFilter == option) NothingRed else NothingWhite)
                              }
                          }
                      }
                  }
              }
            }
            if ((queueMode || allTracks.isEmpty()) && browse.tracks.isEmpty()) {
                item(key = "library-empty") {
                    if (queueMode) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr(if (query.isBlank()) "No queue selected" else "No matching tracks"))
                            TextButton(onClick = { if (query.isNotBlank()) viewModel.setSearchQuery("") else viewModel.setLibraryFilter(LibraryFilter.DEFAULT) }) {
                                Text(tr(if (query.isNotBlank()) "Clear search" else "My tracks"))
                            }
                        }
                    } else EmptyLibrary(onImport = viewModel::openCreateSong)
                }
            } else {
                items(
                    items = browse.tracks,
                    key = { "track:${it.uri}" },
                    contentType = { "track" },
                ) { track ->
                    TrackRow(
                        track,
                        modifier = Modifier.animateItem(
                            fadeInSpec = if (motion.enabled(MotionEffect.LIST_INSERT)) motion.tween(MotionEffect.LIST_INSERT, 160) else null,
                            placementSpec = if (motion.enabled(MotionEffect.LIST_MOVE) && draggingUri != track.uri) motion.tween(MotionEffect.LIST_MOVE, 210) else null,
                            fadeOutSpec = if (motion.enabled(MotionEffect.LIST_REMOVE)) motion.tween(MotionEffect.LIST_REMOVE, 140) else null,
                        ),
                        selected = currentMediaId == track.uri,
                        playing = currentMediaId == track.uri && isPlaying,
                        onClick = { if (queueMode) viewModel.playQueuedTrack(track) else viewModel.play(track) },
                        onRemove = { viewModel.remove(track) },
                        onEdit = { viewModel.beginEdit(track) },
                        onAudioDna = { onOpenAudioDna(track.uri) },
                        onPlayNext = { viewModel.playNext(track) },
                        onAddToQueue = { viewModel.addToQueue(track) },
                        onAttach = { pendingAttach = track; attachLauncher.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) },
                        onOpenNowPlaying = if (queueMode) { {
                            if (currentMediaId == track.uri || viewModel.playQueuedTrack(track)) onOpenNowPlaying()
                        } } else null,
                        onRemoveFromQueue = if (queueMode) { { viewModel.removeFromQueue(track) } } else null,
                        onMoveUp = if (queueMode && query.isBlank()) { { viewModel.moveQueuedTrack(track, -1) } } else null,
                        onMoveDown = if (queueMode && query.isBlank()) { { viewModel.moveQueuedTrack(track, 1) } } else null,
                        canDrag = !queueMode || query.isBlank(),
                        isDragging = draggingUri == track.uri,
                        dragOffset = if (draggingUri == track.uri) dragOffset else 0f,
                        onDragStart = { draggingUri = track.uri; dragOffset = 0f },
                        onDrag = { delta ->
                            if (draggingUri == track.uri) {
                                dragOffset += delta
                                // Swap when the lifted row crosses the centre of
                                // the neighbouring row. The threshold is dp-based
                                // so it behaves identically on different phones.
                                if (dragOffset <= -dragSwapThreshold) {
                                    if (queueMode) viewModel.moveQueuedTrack(track, -1) else viewModel.moveUp(track)
                                    dragOffset += dragSwapThreshold
                                }
                                if (dragOffset >= dragSwapThreshold) {
                                    if (queueMode) viewModel.moveQueuedTrack(track, 1) else viewModel.moveDown(track)
                                    dragOffset -= dragSwapThreshold
                                }
                            }
                        },
                        onDragEnd = { draggingUri = null; dragOffset = 0f },
                    )
                }
            }
        }
        }
    }
    if (queueMenuOpen) {
        LibraryQueueSheet(
            onOriginal = { queueMenuOpen = false; onOriginalQueue(); viewModel.showQueue() },
            onCustomDna = { queueMenuOpen = false; onOpenCustomDna() },
            onRandom = { queueMenuOpen = false; onRandomQueue(); viewModel.showQueue() },
            onDiscovery = { queueMenuOpen = false; onDiscoveryQueue(); viewModel.showQueue() },
            onDna = { queueMenuOpen = false; onDnaQueue(); viewModel.showQueue() },
            onHarmony = { queueMenuOpen = false; onHarmonyQueue(); viewModel.showQueue() },
            onOpenQueueBuilder = { queueMenuOpen = false; onOpenQueueBuilder() },
            onDismiss = { queueMenuOpen = false },
        )
    }
    editingTrack?.let { track ->
        val latestTrack = allTracks.firstOrNull { it.uri == track.uri } ?: track
        TrackEditorSheet(
            track = latestTrack,
            audioVariants = audioVariants,
            glyphPresets = glyphPresets,
            globalEqualizer = globalEqualizer,
            onDismiss = viewModel::cancelEdit,
            onReplaceAudio = { uri ->
                viewModel.addLocalAudioVariant(latestTrack, uri)
            },
            onSave = viewModel::saveEdits,
            onSelectAudioVariant = { id -> viewModel.selectAudioVariant(latestTrack, id) },
            onDeleteAudioVariant = { id -> viewModel.deleteAudioVariant(latestTrack, id) },
            onChooseOnlineAudio = viewModel::chooseOnlineAudio,
            onAddAudioFromLink = { url -> viewModel.addAudioVariantFromLink(latestTrack, url) },
            downloadBusy = downloadState.isActive,
        )
    }
    if (downloadSheetOpen) {
        DownloadTrackSheet(
            state = downloadState,
            onDismiss = viewModel::closeDownload,
            onStart = { url ->
                viewModel.startDownload(url)
            },
            lyricsEnabled = viewModel.lyricsDownloadEnabled,
            onLyricsEnabledChange = viewModel::setLyricsDownloadEnabled,
            onCancel = viewModel::cancelDownload,
            onRetry = viewModel::retryDownload,
            onChooseLocalFile = {
                viewModel.closeDownload()
                importer.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*"))
            },
        )
    }
    if (createSongOpen) {
        CreateSongSheet(
            results = metadataResults,
            searching = metadataSearching,
            saving = metadataSaving,
            error = metadataError,
            onSearch = viewModel::searchMetadata,
            onSaveMetadata = viewModel::saveMetadata,
            onPickMp3 = { importer.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) },
            onPickFolder = { audioFolder.launch(null) },
            onImportLink = viewModel::startDownloadFromCreate,
            lyricsEnabled = viewModel.lyricsDownloadEnabled,
            onLyricsEnabledChange = viewModel::setLyricsDownloadEnabled,
            onOpenSources = viewModel::openSourceSearch,
            onDismiss = viewModel::closeCreateSong,
        )
    }
    if (sourceSearch.open) {
        MusicSourceSearchScreen(
            results = sourceSearch.results,
            errors = sourceSearch.errors,
            searching = sourceSearch.searching,
            initialQuery = sourceSearch.initialQuery,
            initialSources = sourceSearch.selectedSources,
            replacementTrackUri = sourceSearch.targetTrackUri,
            currentSourceUrl = sourceSearch.currentUrl,
            onSearch = viewModel::searchMusicSources,
            onImport = viewModel::importMusicResult,
            onDismiss = viewModel::closeSourceSearch,
        )
    }
    if (artistSheetOpen) {
        ArtistSheet(
            artists = artists,
            tracks = allTracks,
            uiState = artistUiState,
            catalog = artistCatalog,
            selectedId = selectedArtistId,
            onSelect = viewModel::selectArtist,
            onCreate = viewModel::createArtist,
            onQueryChange = viewModel::setArtistQuery,
            onArtistNameChange = viewModel::setArtistName,
            onSortChange = viewModel::setArtistSort,
            onGridChange = viewModel::setArtistGrid,
            onAddingChange = viewModel::setArtistAdding,
            onDelete = viewModel::deleteArtist,
            onAttachSong = viewModel::attachTrackToArtist,
            onPlayAll = { viewModel.playArtist(it) },
            onShuffle = { viewModel.playArtist(it, shuffle = true) },
            onPlayTrack = viewModel::play,
            onPlayNext = viewModel::playNext,
            onAddToQueue = viewModel::addToQueue,
            onDismiss = viewModel::closeArtists,
        )
    }
}

private fun LazyListState.libraryScrollAnchor(): LibraryScrollAnchor? {
    val index = firstVisibleItemIndex
    val key = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key as? String ?: return null
    return LibraryScrollAnchor(key, index, firstVisibleItemScrollOffset)
}

@Composable
internal fun LibrarySources(imported: Boolean, onLocal: () -> Unit, onImported: () -> Unit) {
    NothingSegmentedControl(
        options = listOf(tr("Local music"), tr("Imported playlists")),
        selectedIndex = if (imported) 1 else 0,
        onSelected = { if (it == 0) onLocal() else onImported() },
        selectedColor = MaterialTheme.colorScheme.primary,
        selectedContentColor = MaterialTheme.colorScheme.onPrimary,
    )
}

@Composable
private fun SearchSongsPlaceholder() {
    Box(Modifier.width(180.dp).height(24.dp)) {
        NothingDotTitle(
            tr("Search Songs"),
            modifier = Modifier.fillMaxSize(),
            compact = true,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        Text(tr("NO TRACKS YET"), style = MaterialTheme.typography.titleLarge)
        Text(tr("Choose audio files stored on this device"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onImport) { Text(tr("IMPORT MUSIC")) }
    }
}

@Composable
private fun TrackRow(
    track: Track,
    modifier: Modifier,
    selected: Boolean,
    playing: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onEdit: () -> Unit,
    onAudioDna: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAttach: () -> Unit,
    isDragging: Boolean,
    dragOffset: Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onOpenNowPlaying: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    canDrag: Boolean = true,
) {
    val latestDragStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onDrag)
    val latestDragEnd by rememberUpdatedState(onDragEnd)
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val motion = LocalMotionSettings.current
    val animatedOffset by animateFloatAsState(
        targetValue = if (isDragging) dragOffset else 0f,
        animationSpec = if (isDragging) snap() else motion.tween(MotionEffect.QUEUE_DRAG),
        label = "track-drag-offset",
    )
    val lift by animateFloatAsState(
        targetValue = if (isDragging && motion.enabled(MotionEffect.QUEUE_DRAG)) 1.012f else 1f,
        animationSpec = motion.tween(MotionEffect.QUEUE_DRAG),
        label = "track-drag-lift",
    )
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected || isDragging) NothingSurfaceHigh else MaterialTheme.colorScheme.background)
            .graphicsLayer {
                translationY = if (isDragging) dragOffset else animatedOffset
                scaleX = lift
                scaleY = lift
                shadowElevation = if (isDragging) 6.dp.toPx() else 0f
            }
            .pointerInput(track.uri, motion.hapticFeedback, canDrag) {
                if (!canDrag) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        if (motion.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestDragStart()
                    },
                    onDragEnd = { latestDragEnd() },
                    onDragCancel = { latestDragEnd() },
                    onDrag = { change, amount -> change.consume(); latestDrag(amount.y) },
                )
            }
            .clickable(enabled = track.isAvailable, onClick = onClick).padding(horizontal = 0.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(track, selected = selected, playing = playing)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(
                if (track.isAvailable) track.artist else tr("File unavailable"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (track.isAvailable) {
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, tr("Track actions")) }
            }
            if (menuOpen) {
                TrackActionsSheet(
                    track = track,
                    onDismiss = { menuOpen = false },
                    onEdit = { menuOpen = false; onEdit() },
                    onAudioDna = { menuOpen = false; onAudioDna() },
                    onPlayNext = { menuOpen = false; onPlayNext() },
                    onAddToQueue = { menuOpen = false; onAddToQueue() },
                    onRemove = { menuOpen = false; onRemove() },
                    onOpenNowPlaying = onOpenNowPlaying?.let { action -> { menuOpen = false; action() } },
                    onRemoveFromQueue = onRemoveFromQueue?.let { action -> { menuOpen = false; action() } },
                    onMoveUp = onMoveUp?.let { action -> { menuOpen = false; action() } },
                    onMoveDown = onMoveDown?.let { action -> { menuOpen = false; action() } },
                )
            }
        } else {
            IconButton(onClick = onAttach) { Icon(Icons.Default.Link, tr("Attach MP3")) }
            IconButton(onClick = onRemoveFromQueue ?: onRemove) { Icon(Icons.Default.Delete, tr(if (onRemoveFromQueue != null) "Remove from queue" else "Remove unavailable track")) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackActionsSheet(
    track: Track,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onAudioDna: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onRemove: () -> Unit,
    onOpenNowPlaying: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        dragHandle = {
            Box(
                Modifier.padding(vertical = 10.dp).size(width = 42.dp, height = 4.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .7f)),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = NothingSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrackArtwork(track, selected = false, playing = false)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(track.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Default.MoreVert, tr("Track actions"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                SheetAction(Icons.Default.Edit, tr("Edit track"), onEdit)
                SheetAction(Icons.Default.GraphicEq, tr("Audio DNA"), onAudioDna)
                SheetAction(Icons.Default.SkipNext, tr("Play next"), onPlayNext)
                if (onOpenNowPlaying != null) SheetAction(Icons.Default.PlayArrow, tr("Now playing"), onOpenNowPlaying)
                else SheetAction(Icons.Default.QueueMusic, tr("Add to queue"), onAddToQueue)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .7f))
            if (onMoveUp != null) SheetListAction(Icons.Default.KeyboardArrowUp, tr("Move up"), onMoveUp)
            if (onMoveDown != null) SheetListAction(Icons.Default.KeyboardArrowDown, tr("Move down"), onMoveDown)
            if (onRemoveFromQueue != null) SheetListAction(Icons.Default.Delete, tr("Remove from queue"), onRemoveFromQueue, destructive = true)
            else SheetListAction(Icons.Default.Delete, tr("Remove from library (keep file)"), onRemove, destructive = true)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(78.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(NothingSurfaceHigh), contentAlignment = Alignment.Center) {
            Icon(icon, label, modifier = Modifier.size(27.dp), tint = NothingWhite)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SheetListAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, destructive: Boolean = false) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label, modifier = Modifier.size(27.dp), tint = if (destructive) NothingRed else NothingWhite)
        Spacer(Modifier.width(18.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (destructive) NothingRed else MaterialTheme.colorScheme.onBackground)
    }
}

private fun filterIcon(filter: LibraryFilter) = when (filter) {
    LibraryFilter.DEFAULT -> Icons.Default.Reorder
    LibraryFilter.QUEUE -> Icons.Default.QueueMusic
    LibraryFilter.TITLE, LibraryFilter.ARTIST -> Icons.Default.SortByAlpha
    LibraryFilter.MOST_PLAYED, LibraryFilter.LEAST_PLAYED -> Icons.Default.TrendingUp
    LibraryFilter.RECENT -> Icons.Default.Schedule
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryQueueSheet(
    onOriginal: () -> Unit,
    onCustomDna: () -> Unit,
    onRandom: () -> Unit,
    onDiscovery: () -> Unit,
    onDna: () -> Unit,
    onHarmony: () -> Unit,
    onOpenQueueBuilder: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("QUEUE"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            LibraryQueueAction(Icons.Default.QueueMusic, tr("Current queue"), tr("Create and edit playback queues"), onOpenQueueBuilder)
            LibraryQueueAction(Icons.Default.Reorder, tr("Original"), tr("Library order"), onOriginal)
            LibraryQueueAction(Icons.Default.Shuffle, tr("Random"), tr("Shuffle the whole library"), onRandom)
            LibraryQueueAction(Icons.Default.Schedule, tr("Discovery"), tr("Least played first"), onDiscovery)
            LibraryQueueAction(Icons.Default.GraphicEq, tr("DNA queue"), tr("Queue by acoustic similarity to the current track"), onDna)
            LibraryQueueAction(Icons.Default.People, tr("Harmony"), tr("Queue by compatible keys"), onHarmony)
            LibraryQueueAction(Icons.Default.GraphicEq, tr("Custom DNA"), tr("Tune all parameters"), onCustomDna)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LibraryQueueAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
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
private fun TrackArtwork(track: Track, selected: Boolean, playing: Boolean) {
    Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))) {
        ArtworkImage(track.artwork, tr("Album artwork"), Modifier, 46.dp)
        val motion = LocalMotionSettings.current
        if (selected && playing && motion.enabled(MotionEffect.PLAYING_ARTWORK) && motion.duration(MotionEffect.PLAYING_ARTWORK) > 0) {
            Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.42f)))
            val transition = rememberInfiniteTransition(label = "library-playing-artwork")
            Row(
                modifier = Modifier.matchParentSize().padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                listOf(0.55f, 0.9f, 0.68f, 1f, 0.45f).forEachIndexed { index, target ->
                    val wave by transition.animateFloat(
                        initialValue = 0.22f,
                        targetValue = target,
                        animationSpec = infiniteRepeatable(
                            animation = motion.tween(MotionEffect.PLAYING_ARTWORK, 380 + index * 75),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(index * 70),
                        ),
                        label = "library-bar-$index",
                    )
                    Box(
                        Modifier.width(3.dp).height((5f + 20f * wave).dp)
                            .clip(RoundedCornerShape(2.dp)).background(NothingRed),
                    )
                }
            }
        }
    }
}
