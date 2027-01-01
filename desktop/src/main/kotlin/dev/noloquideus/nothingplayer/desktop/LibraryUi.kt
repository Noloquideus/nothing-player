package dev.noloquideus.nothingplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsCodec
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import dev.noloquideus.nothingplayer.download.SoundCloudImportUrl
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
internal fun LibraryPage(library: DesktopLibrary, store: LibraryStore, player: DesktopPlayback, onAdd: () -> Unit,
    onFolder: () -> Unit, work: Work, browse: DesktopBrowseSession, onImportPlaylists: () -> Unit = {},
    openNowPlaying: () -> Unit = {}, openQueueBuilder: () -> Unit = {},
    queuePage: Boolean = false, openLibrary: () -> Unit = {}, previewPlayback: DesktopPlaybackState? = null) {
    val sort by browse.sort
    var libraryMode by browse.mode
    val mode = if (queuePage) "Queue" else libraryMode
    val queueMode = mode == "Queue"
    var query by (if (queueMode) browse.queueQuery else browse.query)
    var filter by browse.filter
    var edit by remember { mutableStateOf<DesktopTrack?>(null) }
    var newPlaylist by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }
    var editPlaylist by remember { mutableStateOf<String?>(null) }
    var artistCover by remember { mutableStateOf<String?>(null) }
    val playingFlow = remember(player) { player.state.map { it.track?.id to it.playing }.distinctUntilChanged() }
    val liveBadge by playingFlow.collectAsState(initial = player.state.value.track?.id to player.state.value.playing)
    val playbackBadge = previewPlayback?.let { it.track?.id to it.playing } ?: liveBadge
    val queueFlow = remember(player) { player.state.map { it.queue }.distinctUntilChanged() }
    val liveQueue by queueFlow.collectAsState(initial = player.state.value.queue)
    val queueIds = previewPlayback?.queue ?: liveQueue
    val motion = LocalMotionSettings.current
    val design = LocalDesign.current
    val uiScope = rememberCoroutineScope()
    Header("LIBRARY", if (queueMode) queueIds.size.toString() + " tracks / " + t("Current queue") else library.tracks.size.toString() + " tracks / " + library.playlists.size + " playlists")

    OutlinedTextField(query, { query = it }, label = { Text(t("Search title, artist, album")) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(), trailingIcon = {
            if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("×") }
        }, shape = RoundedCornerShape(12.dp))
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("Tracks", "Albums", "Artists", "Playlists", "Queue").forEach { m ->
            FilterChip(selected = mode == m, onClick = { libraryMode = m; filter = ""; if (queuePage && m != "Queue") openLibrary() }, label = { Text(t(m)) })
        }
        Spacer(Modifier.weight(1f))
        if (mode == "Playlists") Action("+ Playlist") { newPlaylist = true }
    }
    if (mode == "Playlists") {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action("Import playlists",filled=true,onClick=onImportPlaylists)
            Text("Spotify / YouTube Music / Apple Music",fontSize=11.sp,color=Muted)
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (queueMode) Action("Build queue", onClick = openQueueBuilder)
        else Choice("Sort", sort, desktopSorts) { browse.selectSort(it) }
        if (filter.isNotBlank() && !queueMode) {
            val label = library.playlists.firstOrNull { it.id == filter }?.name ?: filter
            AssistChip(onClick = { filter = "" }, label = { Text(label.take(24) + " ×", maxLines = 1) })
        }
        Spacer(Modifier.weight(1f))
        Action("FILES", filled = true, onClick = onAdd)
        Action("FOLDER", onClick = onFolder)
        Action("M3U") { chooseFiles(extensions = arrayOf("m3u", "m3u8")) { files ->
            work("Importing playlist...") {
                val f = files.first()
                val tracks = TrackImport.playlist(f).mapNotNull { runCatching { TrackImport.probe(it, store) }.getOrNull() }
                store.add(tracks)
                val actual = tracks.mapNotNull { t -> store.state.value.tracks.firstOrNull { it.address.equals(t.address, true) }?.id }
                store.update { it.copy(playlists = it.playlists + DesktopPlaylist(name = f.nameWithoutExtension, tracks = actual)) }
                "Playlist imported: " + actual.size
            }
        } }
    }

    val normalizedQuery = query.trim()
    val raw = remember(library.tracks, normalizedQuery) {
        library.tracks.filter { normalizedQuery.isBlank() || listOf(it.title, it.artist, it.album, it.genre).any { value -> value.contains(normalizedQuery, true) } }
    }
    val browseScope = DesktopBrowseScope(mode, if (queueMode) "" else filter, if (queueMode) "queue" else sort, normalizedQuery.isNotBlank())
    if (mode != "Tracks" && !queueMode && filter.isBlank()) {
        val groups = remember(raw, library.playlists, library.tracks, mode, normalizedQuery) {
            when (mode) {
                "Albums" -> raw.groupBy { it.album.ifBlank { "Unknown album" } }
                "Artists" -> raw.groupBy { it.artist.ifBlank { "Unknown artist" } }
                else -> {
                    val byId = library.tracks.associateBy { it.id }
                    val matches = raw.mapTo(HashSet()) { it.id }
                    library.playlists.filter { p -> normalizedQuery.isBlank() || p.name.contains(normalizedQuery, true) || p.tracks.any { it in matches } }
                        .associate { p -> p.id to p.tracks.mapNotNull(byId::get) }
                }
            }
        }
        val entries = groups.entries.sortedBy { entry ->
            (library.playlists.firstOrNull { it.id == entry.key }?.name ?: entry.key).lowercase(java.util.Locale.ROOT)
        }
        if (entries.isEmpty()) LibraryEmptyState(library.tracks.isEmpty(), onAdd, { query = ""; filter = "" })
        else {
            val state = rememberDesktopBrowseState(browse, browseScope, entries.map { it.key })
            LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.key }) { entry ->
                    val playlist = if (mode == "Playlists") library.playlists.firstOrNull { it.id == entry.key } else null
                    val art = if (mode == "Artists") library.artistCovers[entry.key] else playlist?.cover
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(design.radius.dp)).background(LocalPanel.current)
                        .clickable { filter = entry.key }.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cover(entry.value.firstOrNull()?.let { if (art != null) it.copy(cover = art) else it } ?: art?.let { DesktopTrack("art", "", "", cover = it) }, Modifier.size(58.dp))
                        Column(Modifier.weight(1f)) {
                            Text(playlist?.name ?: entry.key, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.value.size.toString() + " " + t("tracks"), color = Color(design.muted), fontSize = 12.sp)
                        }
                        Action("PLAY", enabled = entry.value.isNotEmpty(), filled = true) {
                            entry.value.firstOrNull { it.remote || File(it.address).isFile }?.let { player.play(it, entry.value, overrides = playlist?.overrides.orEmpty()) }
                        }
                        if (playlist != null) Action("EDIT") { editPlaylist = playlist.id }
                        if (mode == "Artists") Action("COVER") { artistCover = entry.key }
                    }
                }
            }
        }
    } else {
        val selected = remember(raw, mode, filter, library.playlists, queueIds, normalizedQuery, library.tracks, previewPlayback) {
            when (mode) {
                "Queue" -> {
                    val catalog = library.tracks.associateBy { it.id }
                    queueIds.mapNotNull { id -> catalog[id] ?: player.queueTrack(id) ?: previewPlayback?.track?.takeIf { it.id == id } }
                        .filter { normalizedQuery.isBlank() || listOf(it.title, it.artist, it.album, it.genre).any { value -> value.contains(normalizedQuery, true) } }
                }
                "Albums" -> raw.filter { it.album.ifBlank { "Unknown album" } == filter }
                "Artists" -> raw.filter { it.artist.ifBlank { "Unknown artist" } == filter }
                "Playlists" -> {
                    val byId = raw.associateBy { it.id }
                    library.playlists.firstOrNull { it.id == filter }?.tracks?.mapNotNull(byId::get).orEmpty()
                }
                else -> raw
            }
        }
        val ordered = remember(selected, sort, mode) {
            if (mode == "Playlists" || queueMode) selected else when (sort) {
                "Artist" -> selected.sortedWith(compareBy<DesktopTrack> { it.artist.lowercase(java.util.Locale.ROOT) }.thenBy { it.title.lowercase(java.util.Locale.ROOT) }.thenBy { it.id })
                "Album" -> selected.sortedWith(compareBy<DesktopTrack> { it.album.lowercase(java.util.Locale.ROOT) }.thenBy { it.title.lowercase(java.util.Locale.ROOT) }.thenBy { it.id })
                "Recently added" -> selected.sortedWith(compareByDescending<DesktopTrack> { it.addedAt }.thenBy { it.id })
                "Most played" -> selected.sortedWith(compareByDescending<DesktopTrack> { it.playCount }.thenByDescending { it.totalPlayedMs }.thenBy { it.id })
                else -> selected.sortedWith(compareBy<DesktopTrack> { it.title.lowercase(java.util.Locale.ROOT) }.thenBy { it.id })
            }
        }
        if (ordered.isEmpty()) {
            if (queueMode && queueIds.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(t("Play a track to build a queue"), color = Muted) }
            else LibraryEmptyState(!queueMode && library.tracks.isEmpty(), onAdd, { query = ""; filter = ""; if (!queueMode) libraryMode = "Tracks" })
        }
        else {
            val state = rememberDesktopBrowseState(browse, browseScope, ordered.map { it.id })
            val showTop by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 } }
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Action("PLAY ALL", filled = true) {
                    ordered.firstOrNull { it.remote || File(it.address).isFile }?.let {
                        if (queueMode) player.playQueueItem(it.id)
                        else player.play(it, ordered, overrides = library.playlists.firstOrNull { p -> p.id == filter }?.overrides.orEmpty())
                    }
                }
                Text("${ordered.size} " + t("visible"), color = Color(design.muted), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                if (showTop) TextButton(onClick = { uiScope.launch {
                    if (motion.enabled(MotionEffect.LIST_MOVE)) state.animateScrollToItem(0) else state.scrollToItem(0)
                } }) { Text(t("TOP")) }
            }
            HorizontalDivider(color = Color(design.border))
            LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(3.dp), contentPadding = PaddingValues(vertical = 5.dp)) {
                items(ordered, key = { it.id }) { track ->
                    TrackRow(track,
                        { if (queueMode) player.playQueueItem(track.id) else player.play(track, ordered, overrides = library.playlists.firstOrNull { it.id == filter }?.overrides.orEmpty()) },
                        { player.enqueue(track.id, true) }, { edit = track },
                        Modifier.animateItem(
                            fadeInSpec = if (motion.enabled(MotionEffect.LIST_INSERT)) motion.tween(MotionEffect.LIST_INSERT) else null,
                            fadeOutSpec = if (motion.enabled(MotionEffect.LIST_REMOVE)) motion.tween(MotionEffect.LIST_REMOVE) else null,
                            placementSpec = if (sort != "Most played" && motion.enabled(MotionEffect.LIST_MOVE)) motion.tween(MotionEffect.LIST_MOVE) else null),
                        selected = playbackBadge.first == track.id,
                        playing = playbackBadge.first == track.id && playbackBadge.second,
                        onOpenNowPlaying = if (queueMode) { { if (playbackBadge.first == track.id || player.playQueueItem(track.id)) openNowPlaying() } } else null,
                        onRemove = if (queueMode && playbackBadge.first != track.id) { { player.removeFromQueue(track.id) } } else null,
                        onMoveUp = if (queueMode && normalizedQuery.isBlank() && queueIds.indexOf(track.id) > 0) { { player.moveQueue(track.id, -1) } } else null,
                        onMoveDown = if (queueMode && normalizedQuery.isBlank() && queueIds.indexOf(track.id) < queueIds.lastIndex) { { player.moveQueue(track.id, 1) } } else null)
                }
            }
        }
    }
    if(newPlaylist)AlertDialog(onDismissRequest={newPlaylist=false},title={Text(t("New playlist"))},text={OutlinedTextField(playlistName,{playlistName=it},label={Text(t("Name"))})},confirmButton={TextButton(onClick={if(playlistName.isNotBlank()){store.update{it.copy(playlists=it.playlists+DesktopPlaylist(name=playlistName.trim()))};newPlaylist=false;playlistName=""}}){Text(t("Create"))}},dismissButton={TextButton(onClick={newPlaylist=false}){Text(t("Cancel"))}})
    edit?.let{ selected -> TrackEditor(library.tracks.firstOrNull { it.id == selected.id } ?: selected,library,store,player,work){edit=null}}
    editPlaylist?.let{id->library.playlists.firstOrNull{it.id==id}?.let{PlaylistEditor(it,library,store,work){editPlaylist=null}}}
    artistCover?.let{artist->ArtworkCropDialog(store,library.artistCovers[artist],work,{path->store.update{it.copy(artistCovers=if(path==null)it.artistCovers-artist else it.artistCovers+(artist to path))};artistCover=null},{artistCover=null})}
}

@Composable
private fun LibraryEmptyState(emptyLibrary: Boolean, onAdd: () -> Unit, clear: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t(if (emptyLibrary) "NO TRACKS" else "NO MATCHING TRACKS"), fontFamily = FontFamily.Monospace, fontSize = 21.sp)
            Text(t(if (emptyLibrary) "Import a folder or select music files." else "Try another search or clear the current filter."), color = Color(LocalDesign.current.muted))
            Action(if (emptyLibrary) "IMPORT FILES" else "CLEAR FILTER", filled = true, onClick = if (emptyLibrary) onAdd else clear)
        }
    }
}

@Composable
private fun TrackRow(track: DesktopTrack, onPlay: () -> Unit, onNext: () -> Unit, onEdit: () -> Unit,
    modifier: Modifier = Modifier, selected: Boolean = false, playing: Boolean = false,
    onOpenNowPlaying: (() -> Unit)? = null, onRemove: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null, onMoveDown: (() -> Unit)? = null) {
    val design = LocalDesign.current
    val accent = LocalAccent.current
    val motion = LocalMotionSettings.current
    val available by produceState(initialValue = true, track.address, track.remote) {
        value = track.remote || kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { File(track.address).isFile }
    }
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val surface by animateColorAsState(if (selected) LocalPanel.current else if (hovered) LocalPanel.current.copy(alpha = .8f) else Color.Transparent,
        motion.tween(MotionEffect.TILE_COLOR), label = "row")
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(surface)
        .border(1.dp, if (selected) accent.copy(alpha = .65f) else Color.Transparent, RoundedCornerShape(11.dp))
        .hoverable(interaction).clickable(enabled = available, onClick = onPlay).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(48.dp)) {
            Cover(track, Modifier.fillMaxSize())
            if (playing) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .5f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    PlayingBars(Modifier.size(28.dp))
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(track.title, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) accent else Color(design.text), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (!available) t("Audio file is missing") else listOf(track.artist, track.album).filter(String::isNotBlank).joinToString(" / "),
                color = Color(design.muted), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(time(track.durationMs), fontFamily = FontFamily.Monospace, color = Color(design.muted), fontSize = 11.sp)
        Action("NEXT", enabled = available && !selected, onClick = onNext)
        Action("EDIT", onClick = onEdit)
        if (onOpenNowPlaying != null) {
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                Action("•••") { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text(t("Now playing")) }, enabled = available, onClick = { menuOpen = false; onOpenNowPlaying() })
                    onMoveUp?.let { action -> DropdownMenuItem(text = { Text(t("Move up")) }, onClick = { menuOpen = false; action() }) }
                    onMoveDown?.let { action -> DropdownMenuItem(text = { Text(t("Move down")) }, onClick = { menuOpen = false; action() }) }
                    onRemove?.let { action -> DropdownMenuItem(text = { Text(t("Remove from queue")) }, onClick = { menuOpen = false; action() }) }
                }
            }
        }
    }
}

@Composable private fun PlayingBars(modifier: Modifier) {
    val motion = LocalMotionSettings.current
    val accent = LocalAccent.current
    val progress = if (motion.enabled(MotionEffect.PLAYING_ARTWORK)) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "playing bars")
        val phase by transition.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
            animation = motion.tween(MotionEffect.PLAYING_ARTWORK, 800),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart), label = "playing phase")
        phase
    } else .3f
    Canvas(modifier) {
        repeat(4) { i ->
            val h = (.30f + .70f * kotlin.math.abs(kotlin.math.sin((progress * 6.283f + i * .83f)))).coerceIn(.18f, 1f) * size.height
            val x = (i + .5f) * size.width / 4
            drawLine(accent, Offset(x, size.height), Offset(x, size.height - h), strokeWidth = size.width / 8,
                cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

@Composable fun TrackEditor(track:DesktopTrack,library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,work:Work,close:()->Unit){
    var title by remember(track.id){mutableStateOf(track.title)}
    var artist by remember(track.id){mutableStateOf(track.artist)}
    var album by remember(track.id){mutableStateOf(track.album)}
    var lyrics by remember(track.id){mutableStateOf(track.lyrics)}
    var lrc by remember(track.id){mutableStateOf(track.lrc)}
    var cover by remember(track.id){mutableStateOf(track.cover)}
    var crop by remember{mutableStateOf(false)}
    var remove by remember{mutableStateOf(false)}
    var perEq by remember{mutableStateOf(track.eq!=null)}
    var crossfade by remember{mutableStateOf(track.crossfadeOverride?:-1L)}
    var progressOverride by remember{mutableStateOf(track.progressOverride?:"Global")}
    var glyph by remember{mutableStateOf(track.glyphMode?:"Global")}
    var glyphIntensity by remember{mutableStateOf(track.glyphIntensity?:.75f)}
    var section by remember(track.id) { mutableStateOf("Details") }
    var link by remember(track.id) { mutableStateOf("") }
    var authorized by remember(track.id, link) { mutableStateOf(false) }
    val soundCloud = remember(link) { SoundCloudImportUrl.parse(link) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var linkError by remember(link) { mutableStateOf(false) }
    fun chooseVariantFile() {
        chooseFiles { files ->
            files.firstOrNull()?.let { file ->
                work("Validating audio variant...") {
                    val latest = store.state.value.tracks.firstOrNull { it.id == track.id } ?: error("Track no longer exists")
                    val updated = AudioVariants.add(latest, file, store)
                    store.edit(updated); player.refreshTrack(updated)
                    "Audio variant attached"
                }
            }
        }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(t("Edit track")) },
        text = {
            Column(Modifier.widthIn(min = 420.dp).heightIn(max = 530.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CardPanel(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cover(track.copy(cover = cover), Modifier.size(72.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title.ifBlank { t("Untitled track") }, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(artist, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Label(if (File(track.address).isFile) "AUDIO READY" else "NO AUDIO ATTACHED")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Details", "Audio", "Lyrics", "Playback").forEach { pane ->
                        Action(pane, filled = section == pane) { section = pane }
                    }
                }
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (section) {
                        "Details" -> CardPanel(Modifier.fillMaxWidth()) {
                            Label("METADATA")
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Action("Choose / crop cover") { crop = true }
                                Action("Remove cover") { cover = null }
                            }
                            OutlinedTextField(title, { title = it }, label = { Text(t("Title")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(artist, { artist = it }, label = { Text(t("Artist")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(album, { album = it }, label = { Text(t("Album")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            if (library.playlists.isNotEmpty()) Choice("Add to", "Select", listOf("Select") + library.playlists.map { it.name }) { name ->
                                if (name != "Select") store.update { lib -> lib.copy(playlists = lib.playlists.map { if (it.name == name) it.copy(tracks = (it.tracks + track.id).distinct()) else it }) }
                            }
                            Action("Find cover") { work("Searching artwork...") { store.edit(MetadataServices.artwork(track.copy(title = title, artist = artist, album = album), store)); "Cover saved" }; close() }
                            Action("Remove from library") { remove = true }
                        }
                        "Audio" -> {
                            CardPanel(Modifier.fillMaxWidth()) {
                                Label("AUDIO VARIANTS")
                                if (track.variants.isEmpty()) Text(if (File(track.address).isFile) File(track.address).name else t("No attached audio"), color = Muted)
                                track.variants.forEach { variant ->
                                    val active = variant.id == track.activeVariantId
                                    Surface(shape = RoundedCornerShape(10.dp), color = if (active) LocalAccent.current.copy(alpha = .1f) else LocalPanel.current, border = BorderStroke(1.dp, if (active) LocalAccent.current else Muted.copy(alpha = .3f))) {
                                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(variant.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(time(variant.durationMs), color = Muted, fontSize = 12.sp)
                                            }
                                            if (active) Label("ACTIVE") else Action("SELECT") {
                                                work("Switching audio variant...") {
                                                    val latest = store.state.value.tracks.firstOrNull { it.id == track.id } ?: error("Track no longer exists")
                                                    val updated = AudioVariants.activate(latest, variant.id)
                                                    store.edit(updated); player.refreshTrack(updated); "Variant selected"
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            CardPanel(Modifier.fillMaxWidth()) {
                                Label("ADD AUDIO VERSION")
                                Action("ATTACH AUDIO FILE", onClick = ::chooseVariantFile)
                                OutlinedTextField(link, { link = it }, label = { Text(t("Audio link")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                if (soundCloud != null) {
                                    SoundCloudTrackPreviewCard(soundCloud)
                                    Text(t(SoundCloudImportUrl.MANUAL_DOWNLOAD_MESSAGE), color = Muted, fontSize = 12.sp)
                                    Action("OPEN SOUNDCLOUD") { linkError = runCatching { uriHandler.openUri(soundCloud) }.isFailure }
                                    Action("CHOOSE DOWNLOADED FILE", onClick = ::chooseVariantFile)
                                    if (linkError) Text(t("Could not open the link"), color = MaterialTheme.colorScheme.error)
                                } else {
                                    Text(t("Only a direct public HTTPS audio file you are entitled to download. Streaming links and protected media are not converted."), color = Muted, fontSize = 12.sp)
                                    Toggle("I have permission to download this audio", authorized) { authorized = it }
                                    Action("ADD FROM LINK", enabled = authorized && link.startsWith("https://", true), filled = true) {
                                        val approvedLink = link.trim()
                                        work("Downloading audio variant...") {
                                            val updated = MetadataServices.directAudioVariant(approvedLink, track.id, store) {}
                                            player.refreshTrack(updated); link = ""
                                            "Audio variant attached"
                                        }
                                    }
                                }
                            }
                        }
                        "Lyrics" -> CardPanel(Modifier.fillMaxWidth()) {
                            Label("LYRICS")
                            OutlinedTextField(lyrics, { lyrics = it }, label = { Text(t("Lyrics")) }, modifier = Modifier.fillMaxWidth().height(100.dp))
                            OutlinedTextField(lrc, { lrc = it }, label = { Text(t("Synced LRC")) }, modifier = Modifier.fillMaxWidth().height(100.dp))
                            Action("Find lyrics") { work("Searching LRCLIB...") { val updated = MetadataServices.lyrics(track.copy(title = title, artist = artist, album = album)); store.edit(updated); "Lyrics saved" }; close() }
                        }
                        else -> CardPanel(Modifier.fillMaxWidth()) {
                            Label("PLAYBACK")
                            Toggle("Use current EQ for this track", perEq) { perEq = it }
                            Toggle("Override crossfade", crossfade >= 0) { crossfade = if (it) library.prefs.crossfadeMs else -1L }
                            if (crossfade >= 0) ValueSlider("Crossfade seconds", crossfade / 1000f, 0f..12f) { crossfade = (it * 1000).toLong() }
                            Choice("Progress", progressOverride, listOf("Global") + dev.noloquideus.nothingplayer.progress.ProgressBarStyle.entries.map { it.name }) { progressOverride = it }
                            Choice("Glyph pattern", glyph, listOf("Global") + dev.noloquideus.nothingplayer.glyph.GlyphMode.entries.map { it.name }) { glyph = it }
                            if (glyph != "Global") ValueSlider("Glyph intensity", glyphIntensity, 0f..1f) { glyphIntensity = it }
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick={if(title.isNotBlank()){val latest=store.state.value.tracks.firstOrNull{it.id==track.id}?:track;val updated=latest.copy(title=title,artist=artist,album=album,lyrics=lyrics,lrc=lrc,cover=cover,eq=if(perEq)library.prefs.eq else null,crossfadeOverride=crossfade.takeIf{it>=0},progressOverride=progressOverride.takeUnless{it=="Global"},glyphMode=glyph.takeUnless{it=="Global"},glyphIntensity=glyphIntensity.takeUnless{glyph=="Global"});store.edit(updated);player.refreshTrack(updated);close()}}){Text(t("Save"))}},dismissButton={TextButton(onClick=close){Text(t("Cancel"))}})
    if(crop)ArtworkCropDialog(store,cover,work,{cover=it;crop=false},{crop=false})
    if(remove)AlertDialog(onDismissRequest={remove=false},title={Text(t("Remove track?"))},text={Text(t("The original audio file stays untouched."))},confirmButton={TextButton(onClick={store.remove(track.id);player.removeLibraryTrack(track.id);remove=false;close()}){Text(t("Remove"))}},dismissButton={TextButton(onClick={remove=false}){Text(t("Cancel"))}})
}

@Composable fun NowPlayingPage(state:DesktopPlaybackState,library:DesktopLibrary,store:LibraryStore,player:DesktopPlayback,work:Work){
    val track=state.track
    Header("NOW PLAYING",if(state.playing)state.outputDescription else "Paused or idle")
    if(track==null){Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text(t("Choose music in Library"),color=Muted)};return}
    val saved=library.tracks.firstOrNull{it.id==track.id}
    val actual=saved?:track
    val canSeek=!actual.radio&&actual.durationMs>0
    val design=LocalDesign.current
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
            Box(Modifier.widthIn(max=340.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(design.radius.dp))){
                Cover(actual,Modifier.fillMaxSize())
                LiveCoverOverlay(state,library.prefs,Modifier.fillMaxSize())
            }
            Text(actual.title,fontSize=24.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis,modifier=Modifier.fillMaxWidth())
            Text(listOf(actual.artist,actual.album).filter{it.isNotBlank()}.joinToString(" / "),color=Muted,fontSize=13.sp,maxLines=2,modifier=Modifier.fillMaxWidth())
            AudioCanvas(state,library.prefs,Modifier.fillMaxWidth().height(78.dp),if(canSeek)player::seek else null)
            if(canSeek){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(time(state.positionMs),color=Muted,fontFamily=FontFamily.Monospace,fontSize=12.sp);Text(time(actual.durationMs),color=Muted,fontFamily=FontFamily.Monospace,fontSize=12.sp)}
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    Action("A "+(state.loop.startMs?.let(::time)?:"-")){player.setLoopStart()}
                    Action("B "+(state.loop.endMs?.let(::time)?:"-")){player.setLoopEnd()}
                    Action("CLEAR LOOP"){player.clearLoop()}
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(design.radius.dp)).background(LocalPanel.current).padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            val lines=remember(actual.lrc){LrcParser.parse(actual.lrc)}
            val active=LrcParser.lineAt(lines,state.positionMs)
            key(actual.id){
                var follow by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(true)}
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Box(Modifier.weight(1f)){Label("LYRICS")};if(lines.isNotEmpty())Action(if(follow)"FOLLOW LYRICS" else "FREE SCROLL",filled=follow){follow=!follow}}
                if(lines.isNotEmpty()){
                    val listState=rememberLazyListState()
                    val motion=LocalMotionSettings.current
                    LaunchedEffect(active,follow){if(follow&&active>=0){if(motion.enabled(MotionEffect.LYRICS_SCROLL))listState.animateScrollToItem((active-2).coerceAtLeast(0))else listState.scrollToItem((active-2).coerceAtLeast(0))}}
                    LazyColumn(Modifier.weight(1f),state=listState,verticalArrangement=Arrangement.spacedBy(10.dp)){
                        itemsIndexed(lines){i,line->
                            val tint by animateColorAsState(if(i==active)LocalAccent.current else Muted,motion.tween(MotionEffect.LYRICS_HIGHLIGHT))
                            Text(line.text,color=tint,fontSize=19.sp,lineHeight=27.sp,fontWeight=if(i==active)FontWeight.Bold else FontWeight.Normal,modifier=Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if(i==active)LocalAccent.current.copy(alpha=.07f)else Color.Transparent).clickable(enabled=canSeek){player.seek(line.timeMs)}.padding(9.dp))
                        }
                    }
                }else{
                    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())){Text(actual.lyrics.ifBlank{t("No lyrics yet.")},color=Muted,fontSize=17.sp,lineHeight=27.sp)}
                    Action("FIND SYNCED LYRICS",enabled=saved!=null){work("Searching lyrics..."){val updated=MetadataServices.lyrics(actual);store.edit(updated);player.refreshTrack(updated);"Lyrics saved"}}
                }
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Action("MEASURE AUDIO",enabled=saved!=null&&!actual.remote){work("Analyzing full track..."){val measured=MetadataServices.measure(actual);store.edit(measured);player.refreshTrack(measured);"Measured "+measured.lufs+" LUFS, peak "+measured.truePeak+" dBTP"}}
                Action("ARTWORK",enabled=saved!=null){work("Finding cover..."){val updated=MetadataServices.artwork(actual,store);store.edit(updated);player.refreshTrack(updated);"Artwork saved"}}
            }
            Text("Measured LUFS: "+(actual.lufs?.toString()?:"not measured")+" / True peak: "+(actual.truePeak?.toString()?:"-"),color=Muted,fontSize=12.sp)
        }
    }
}

@Composable fun DoctorPage(library:DesktopLibrary,store:LibraryStore,work:Work){
    var scans by remember{mutableStateOf<List<LibraryDoctorPolicy.Probe>>(emptyList())}
    var selected by remember{mutableStateOf<Set<String>>(emptySet())}
    var confirm by remember{mutableStateOf(false)}
    Header("LIBRARY DOCTOR","Conservative checks: source files are never deleted.")
    Action("SCAN LIBRARY",filled=true){work("Hashing and validating files..."){scans=TrackImport.doctor(library.tracks);"Library scan complete"}}
    val duplicates=LibraryDoctorPolicy.exactDuplicates(scans)
    val missing=scans.filter{it.status!=LibraryDoctorPolicy.AudioStatus.READABLE}
    val empty=library.tracks.filter{it.cover==null||it.lyrics.isBlank()&&it.lrc.isBlank()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        CardPanel(Modifier.fillMaxWidth()){
            Label("EXACT DUPLICATES / "+duplicates.sumOf{it.extras.size})
            duplicates.forEach{group->Text("Keep: "+group.keep.title,color=Muted);group.extras.forEach{t->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(t.uri in selected,{b->selected=if(b)selected+t.uri else selected-t.uri});Text(t.title)}}}
            Action("REMOVE SELECTED RECORDS",enabled=selected.isNotEmpty()){confirm=true}
        }
        CardPanel(Modifier.fillMaxWidth()){Label("MISSING OR UNREADABLE / "+missing.size);missing.take(100).forEach{Text(it.track.title,color=Muted)}}
        CardPanel(Modifier.fillMaxWidth()){
            Label("MISSING ART / LYRICS / "+empty.size)
            Action("FILL MISSING ASSETS",enabled=empty.isNotEmpty()){work("Looking up missing assets..."){
                var fixed=0;empty.take(100).forEach{t->var current=t
                    if(current.cover==null)current=runCatching{MetadataServices.artwork(current,store)}.getOrDefault(current)
                    if(current.lyrics.isBlank()&&current.lrc.isBlank())current=runCatching{MetadataServices.lyrics(current)}.getOrDefault(current)
                    if(current!=t){store.edit(current);fixed++}}
                "Updated "+fixed+" tracks"
            }}
            empty.take(50).forEach{Text(it.title+" / "+if(it.cover==null)"cover missing" else "lyrics missing",color=Muted)}
        }
        CardPanel(Modifier.fillMaxWidth()){
            Label("TAG REPAIR")
            val unknown=library.tracks.filter{LibraryDoctorPolicy.unknownTitle(it.title)||LibraryDoctorPolicy.unknownArtist(it.artist)}
            Text(unknown.size.toString()+" missing or invalid tags")
            Action("REPAIR FROM LOCAL TAGS",enabled=unknown.isNotEmpty()){work("Reading embedded metadata..."){
                var fixed=0;unknown.filterNot{it.remote}.forEach{old->runCatching{TrackImport.probe(File(old.address),store)}.getOrNull()?.let{new->
                    val candidate=LibraryDoctorPolicy.tagFix(LibraryDoctorPolicy.Probe(old.core(),LibraryDoctorPolicy.AudioStatus.READABLE,embeddedTitle=new.title,embeddedArtist=new.artist))
                    if(candidate!=null){store.edit(old.copy(title=candidate.title,artist=candidate.artist));fixed++}}}
                "Repaired "+fixed+" track labels"
            }}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(t("Remove duplicate records?"))},text={Text(t("Only library entries will be removed. Audio files will stay."))},confirmButton={TextButton(onClick={selected.forEach(store::remove);selected=emptySet();scans=emptyList();confirm=false}){Text(t("Remove"))}},dismissButton={TextButton(onClick={confirm=false}){Text(t("Cancel"))}})
}

@Composable fun WrappedPage(library:DesktopLibrary){
    var range by remember{mutableStateOf("All")}
    val today=LocalDate.now()
    val from=when(range){"Week"->today.minusDays(6);"Month"->today.withDayOfMonth(1);"Year"->today.withDayOfYear(1);else->LocalDate.MIN}
    val history=library.history.filter{runCatching{LocalDate.parse(it.date)>=from}.getOrDefault(false)}
    val stats=history.groupBy{it.id}.mapValues{(_,rows)->rows.sumOf{it.milliseconds}}
    val ranked=library.tracks.filter{(stats[it.id]?:0)>0}.sortedByDescending{stats[it.id]}
    Header("LISTENING WRAPPED","Your listening stays on this PC.")
    Choice("Period",range,listOf("Week","Month","Year","All")){range=it}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            CardPanel(Modifier.weight(1f)){Label("LISTENED");Text("%.1f h".format(history.sumOf{it.milliseconds}/3600000.0),fontSize=30.sp)}
            CardPanel(Modifier.weight(1f)){Label("PLAYS");Text(history.sumOf{it.starts}.toString(),fontSize=30.sp)}
            CardPanel(Modifier.weight(1f)){Label("ACTIVE DAYS");Text(history.map{it.date}.distinct().size.toString(),fontSize=30.sp)}
        }
        val days=history.groupBy{it.date}.toSortedMap().values.map{r->r.sumOf{it.milliseconds}}
        val max=days.maxOrNull()?.coerceAtLeast(1L)?:1L
        CardPanel(Modifier.fillMaxWidth()){Label("LISTENING HISTORY");Canvas(Modifier.fillMaxWidth().height(110.dp)){days.forEachIndexed{i,ms->val x=(i+.5f)*size.width/days.size;drawLine(Color(0xffff101b),Offset(x,size.height),Offset(x,size.height-size.height*(ms.toFloat()/max)),strokeWidth=(size.width/days.size*.55f).coerceAtLeast(2f))}}}
        CardPanel(Modifier.fillMaxWidth()){Label("TOP TRACKS");ranked.take(12).forEachIndexed{i,t->Text((i+1).toString()+". "+t.title+" / "+time(stats[t.id]?:0),color=Muted)}}
        CardPanel(Modifier.fillMaxWidth()){Label("TOP ARTISTS");ranked.groupBy{it.artist.ifBlank{"Unknown artist"}}.mapValues{(_,t)->t.sumOf{stats[it.id]?:0}}.entries.sortedByDescending{it.value}.take(10).forEach{Text(it.key+" / "+time(it.value))}}
        CardPanel(Modifier.fillMaxWidth()){Label("GENRES");ranked.filter{it.genre.isNotBlank()}.groupBy{it.genre}.mapValues{(_,t)->t.sumOf{stats[it.id]?:0}}.entries.sortedByDescending{it.value}.take(10).forEach{Text(it.key+" / "+time(it.value))}}
    }
}
