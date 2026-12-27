package dev.noloquideus.nothingplayer.ui.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.remote.ImportProvider
import dev.noloquideus.nothingplayer.remote.ImportedPlaylist
import dev.noloquideus.nothingplayer.remote.LibraryImportClient
import dev.noloquideus.nothingplayer.remote.PublicPlaylistParser
import dev.noloquideus.nothingplayer.settings.tr

private fun openBrowser(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
internal fun OnlineImportedLibrary(
    state: OnlineLibraryState, playlist: ImportedPlaylist?, source: String, vm: RemoteMusicViewModel,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var delete by remember { mutableStateOf<ImportedPlaylist?>(null) }
    var query by remember(playlist?.id) { mutableStateOf("") }
    var details by remember { mutableStateOf<Int?>(null) }
    var importOpen by rememberSaveable { mutableStateOf(false) }
    var quickImportProvider by rememberSaveable { mutableStateOf<ImportProvider?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.busy || state.spotifyPending) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val progress = state.batchProgress
                Text(if (progress != null) "${progress.first} / ${progress.second}" else tr("Working…"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                TextButton(vm::cancelLibraryWork) { Text(tr("CANCEL")) }
            }
        }
        state.status?.let { Text(tr(it), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        state.error?.let { Text(tr(it), color = colors.error, style = MaterialTheme.typography.bodySmall) }
        if (playlist == null) {
            Button(onClick = { quickImportProvider = null; importOpen = true }, enabled = !state.busy && !state.spotifyPending, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text(tr("Import library"))
            }
            Text(tr("Import by public link"), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(ImportProvider.SPOTIFY to "Spotify", ImportProvider.YOUTUBE to "YouTube", ImportProvider.APPLE to "Apple Music").forEach { (provider, label) ->
                    OutlinedButton(onClick = { quickImportProvider = provider; importOpen = true },
                        modifier = Modifier.weight(1f), enabled = !state.busy && !state.spotifyPending,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
            Text(tr("Imported playlists"), color = colors.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (state.playlists.isEmpty()) {
                Text(tr("Bring playlists from supported services and match songs with an enabled streaming source."), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.playlists, key = { it.id }) { item ->
                    Surface(onClick = { vm.selectPlaylist(item.id) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(colors.primary.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.LibraryMusic, null, tint = colors.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${item.provider.label} · ${item.songs.size} ${tr("tracks")}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                            IconButton(onClick = { delete = item }, enabled = !state.busy) { Icon(Icons.Default.Delete, tr("Remove playlist")) }
                        }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.selectPlaylist(null) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) }
                Column(Modifier.weight(1f)) {
                    Text(playlist.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${playlist.provider.label} · ${playlist.songs.count { it.match != null }}/${playlist.songs.size} ${tr("matched")}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
                IconButton({ delete = playlist }, enabled = !state.busy) { Icon(Icons.Default.Delete, tr("Remove playlist")) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ vm.enrichNext(playlist.id) }, Modifier.weight(1f), enabled = !state.busy) { Text(tr("Find audio & metadata"), style = MaterialTheme.typography.labelMedium) }
                Button({ vm.playMatchedPlaylist(playlist.id) }, Modifier.weight(1f), enabled = !state.busy && playlist.songs.any { it.match != null }) { Text(tr("Play matched"), style = MaterialTheme.typography.labelMedium) }
            }
            TextButton({ vm.matchNext(playlist.id) }, enabled = !state.busy) { Text(tr("Match next 25")) }
            Text("$source · ${tr("Exact matches only in batches")}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(playlist.songs.count { it.assets != null }.toString() + "/" + playlist.songs.size + " " + tr("checked") + " • " + playlist.songs.count { it.downloadMatch != null } + " " + tr("downloadable"),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(tr("Filter playlist")) }, leadingIcon = { Icon(Icons.Default.Search, null) })
            val filtered = remember(playlist, query) { playlist.songs.withIndex().filter { query.isBlank() || "${it.value.title} ${it.value.artist}".contains(query, ignoreCase = true) } }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(filtered, key = { it.index }) { item ->
                    val song = item.value
                    val link = song.originalUrl(playlist.provider)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface).clickable(enabled = !state.busy) {
                        vm.playImported(playlist.id, item.index)
                    }.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val content by produceState<dev.noloquideus.nothingplayer.remote.ImportedTrackContent?>(null, playlist.id, item.index, song.assets) {
                            value = if (song.assets?.hasCover == true) vm.readContent(playlist.id, item.index) else null
                        }
                        val cover = remember(content) { content?.artwork() }
                        if (cover != null) dev.noloquideus.nothingplayer.ui.components.ArtworkImage(cover, null, size = 42.dp)
                        else Icon(if (song.match != null || song.assets?.localUri != null) Icons.Default.PlayArrow else Icons.Default.Search, null, tint = colors.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(song.title.ifBlank { song.externalId ?: tr("Unknown track") }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song.match?.let { "${tr("Matched")}: ${it.artist}" } ?: song.artist.ifBlank { tr("Not matched") }, color = if (song.match != null) colors.primary else colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val assets = song.assets
                            if (assets != null) {
                                val labels = listOfNotNull(
                                    if (assets.localUri != null) tr("Local audio") else null,
                                    if (song.downloadMatch != null) tr("Download available") else null,
                                    if (assets.hasCover) tr("Cover") else null,
                                    if (assets.hasLyrics) tr("Lyrics") else null,
                                )
                                if (labels.isNotEmpty()) Text(labels.joinToString(" • "), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                            }
                        }
                        if (song.assets != null) IconButton({ details = item.index }) { Icon(Icons.Default.Info, tr("Track details")) }
                        if (link != null) IconButton({ openBrowser(context, link) }) { Icon(Icons.Default.OpenInNew, tr("Open original")) }
                        if (song.match != null) IconButton({ vm.openMatch(playlist.id, item.index) }, enabled = !state.busy) { Icon(Icons.Default.MoreVert, tr("Change match")) }
                    }
                }
            }
        }
    }
    details?.let { index ->
        val song = playlist?.songs?.getOrNull(index)
        if (song != null && playlist != null) {
            val content by produceState<dev.noloquideus.nothingplayer.remote.ImportedTrackContent?>(null, playlist.id, index) {
                value = vm.readContent(playlist.id, index)
            }
            val cover = remember(content) { content?.artwork() }
            AlertDialog(onDismissRequest = { details = null }, title = { Text(song.title) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (cover != null) dev.noloquideus.nothingplayer.ui.components.ArtworkImage(cover, null, size = 120.dp)
                        Text(song.artist, fontWeight = FontWeight.Bold)
                        if (song.assets?.localUri != null) Text(tr("Local audio"))
                        Text(if (song.downloadMatch != null) tr("Creator-enabled download") else tr("No authorized download found"))
                        val lyrics = content?.plain.orEmpty().ifBlank { content?.lrc.orEmpty() }
                        Text(lyrics.ifBlank { tr("No lyrics found") }, style = MaterialTheme.typography.bodyMedium)
                        if (song.downloadMatch != null && song.assets?.localUri == null) Button({ vm.saveOffline(playlist.id, index); details = null }, enabled = !state.busy) { Text(tr("Save offline")) }
                        OutlinedButton({ details = null; vm.openMatch(playlist.id, index) }, enabled = !state.busy) { Text(tr("Change match")) }
                    }
                }, confirmButton = { TextButton({ details = null }) { Text(tr("CLOSE")) } })
        }
    }
    if (importOpen) ImportSourceDialog(vm, initialProvider = quickImportProvider, onClose = { importOpen = false; quickImportProvider = null })
    delete?.let { item ->
        AlertDialog(onDismissRequest = { delete = null }, title = { Text(tr("Remove imported playlist?")) },
            text = { Text(tr("Only this imported list is removed from Nothing Player; the original service and your files are unchanged.")) },
            confirmButton = { TextButton({ vm.deletePlaylist(item.id); delete = null }) { Text(tr("REMOVE"), color = colors.error) } },
            dismissButton = { TextButton({ delete = null }) { Text(tr("CANCEL")) } })
    }
}

@Composable
private fun ImportSourceDialog(vm: RemoteMusicViewModel, initialProvider: ImportProvider? = null, onClose: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var provider by rememberSaveable { mutableStateOf(initialProvider) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var spotifyDialog by rememberSaveable { mutableStateOf(false) }
    var youtubeDialog by rememberSaveable { mutableStateOf(false) }
    var publicDialog by rememberSaveable { mutableStateOf(initialProvider != null) }
    var pasteDialog by rememberSaveable { mutableStateOf(false) }
    var key by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        provider?.let { p -> if (uri != null) vm.prepareImport(p, uri, key) }
        choosing = false
        key = ""
        onClose()
    }
    val p = provider
    if (p == null) {
        AlertDialog(
            onDismissRequest = onClose, title = { Text(tr("Import library")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Import playlists and song metadata. Playback uses available streaming sources, not protected audio from the original services."), style = MaterialTheme.typography.bodySmall)
                    ImportProvider.entries.forEach { option ->
                        Surface(onClick = { provider = option }, modifier = Modifier.fillMaxWidth(), color = colors.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LibraryMusic, null, tint = colors.primary)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(option.label, fontWeight = FontWeight.Bold)
                                    Text(tr(when (option) {
                                        ImportProvider.SPOTIFY -> "Public Spotify link, export, pasted list or official sign-in"
                                        ImportProvider.APPLE -> "Public Apple Music link, privacy ZIP, XML, CSV or pasted list"
                                        ImportProvider.YOUTUBE -> "Public YouTube link, Takeout CSV / ZIP or pasted list"
                                        ImportProvider.VK -> "VK metadata export or pasted list"
                                        ImportProvider.YANDEX -> "Yandex Music export or pasted list"
                                        ImportProvider.SOUNDCLOUD -> "SoundCloud metadata export or pasted list"
                                    }), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClose) { Text(tr("CLOSE")) } },
        )
    } else if (publicDialog) {
        var link by remember(p) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { publicDialog = false }, title = { Text(p.label + " / " + tr("Import by public link")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Paste a public playlist link. No account or API key is needed. Only visible song metadata is imported; private or incomplete lists require an export or official API."), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(link, { link = it.take(2048) }, label = { Text(tr("Public playlist URL")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(tr("Audio is not downloaded from the original service."), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { Button({ vm.importPublicPlaylist(p, link); onClose() }, enabled = link.isNotBlank()) { Text(tr("IMPORT")) } },
            dismissButton = { TextButton({ publicDialog = false }) { Text(tr("Other import methods")) } },
        )
    } else if (pasteDialog) {
        val defaultName = p.label + " " + tr("Imported tracks")
        var name by remember(p) { mutableStateOf(defaultName) }
        var pasted by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasteDialog = false }, title = { Text(tr("Paste track list")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Paste your own playlist as Artist - Title, one song per line, or tab-separated Title, Artist and optional Album. CSV with column headers also works. Links alone are not track lists."), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(name, { name = it.take(200) }, label = { Text(tr("Playlist name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pasted, { if (it.length <= 250_000) pasted = it }, label = { Text(tr("Track list")) },
                        minLines = 5, maxLines = 9, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { Button({ vm.importPasted(p, name, pasted); onClose() }, enabled = pasted.isNotBlank()) { Text(tr("IMPORT")) } },
            dismissButton = { TextButton({ pasteDialog = false }) { Text(tr("CANCEL")) } },
        )
    } else if (spotifyDialog) {
        var clientId by remember { mutableStateOf("") }
        val redirect = LibraryImportClient.spotifyRedirect(context.packageName)
        AlertDialog(
            onDismissRequest = { spotifyDialog = false }, title = { Text(tr("Spotify library import")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Create a Spotify developer app and register this exact redirect URI. Only read-only library scopes are requested. No password or client secret is needed."), style = MaterialTheme.typography.bodySmall)
                    SelectionContainer { Text(redirect, color = colors.primary) }
                    TextButton({ openBrowser(context, "https://developer.spotify.com/dashboard/") }) { Text(tr("Developer Dashboard")) }
                    OutlinedTextField(clientId, { clientId = it }, label = { Text("Client ID") }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = {
                val url = vm.beginSpotifyImport(clientId, context.packageName)
                if (url != null) { onClose(); openBrowser(context, url) }
            }, enabled = clientId.trim().length >= 16) { Text(tr("Authorize")) } },
            dismissButton = { TextButton({ spotifyDialog = false }) { Text(tr("CANCEL")) } },
        )
    } else if (youtubeDialog) {
        var link by remember { mutableStateOf("") }
        var apiKey by remember { mutableStateOf(key) }
        AlertDialog(
            onDismissRequest = { youtubeDialog = false }, title = { Text(tr("YouTube Music playlist")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Public or unlisted playlists can be read using your YouTube Data API key. Private libraries use your Takeout export."), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(link, { link = it }, label = { Text(tr("Playlist link or ID")) }, singleLine = true)
                    OutlinedTextField(apiKey, { apiKey = it }, label = { Text("Data API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                }
            },
            confirmButton = { Button(onClick = { vm.importYouTubePlaylist(link, apiKey); onClose() }, enabled = link.isNotBlank() && apiKey.isNotBlank()) { Text(tr("IMPORT")) } },
            dismissButton = { TextButton({ youtubeDialog = false }) { Text(tr("CANCEL")) } },
        )
    } else if (!choosing) {
        AlertDialog(
            onDismissRequest = { provider = null; key = "" }, title = { Text(p.label) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr(when (p) {
                        ImportProvider.SPOTIFY -> "Download account data from Spotify Privacy. Choose Playlist JSON, YourLibrary.json or their ZIP. Or sign in with a registered Spotify client."
                        ImportProvider.APPLE -> "Choose an Apple Data & Privacy export (Apple Media Services ZIP or Library Tracks JSON), or export an XML/TXT playlist in Music or iTunes. No developer token is required."
                        ImportProvider.YOUTUBE -> "Export YouTube and YouTube Music playlists with Google Takeout. Video-only exports keep video IDs; add a Data API key below to fetch titles."
                        ImportProvider.VK -> "Choose a personal VK music export: JSON, CSV, TXT, M3U or a saved audio-list HTML file. The parser reads track metadata without signing in."
                        ImportProvider.YANDEX -> "Choose a personal Yandex Music playlist export (JSON, CSV, TXT or ZIP). You can request a data archive from Yandex ID; it may not contain complete playlists. Extract the music-list file if the archive is password-protected."
                        ImportProvider.SOUNDCLOUD -> "Choose a SoundCloud playlist or likes metadata export (JSON, CSV, TXT or ZIP). You can request your personal data from SoundCloud support; an export of all playlist songs is not guaranteed."
                    }), style = MaterialTheme.typography.bodyMedium)
                    if (p == ImportProvider.YOUTUBE) OutlinedTextField(key, { key = it }, label = { Text(tr("YouTube Data API key (optional)")) }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    if (PublicPlaylistParser.supported(p)) Button({ publicDialog = true }, Modifier.fillMaxWidth()) { Text(tr("Import by public link")) }
                    OutlinedButton({ pasteDialog = true }, Modifier.fillMaxWidth()) { Text(tr("Paste track list")) }
                    if (p == ImportProvider.APPLE) OutlinedButton({ openBrowser(context, "https://privacy.apple.com/") }, Modifier.fillMaxWidth()) { Text(tr("Request Apple data export")) }
                    if (p == ImportProvider.SPOTIFY) OutlinedButton({ spotifyDialog = true }, Modifier.fillMaxWidth()) { Text(tr("Connect Spotify")) }
                    if (p == ImportProvider.YOUTUBE) OutlinedButton({ youtubeDialog = true }, Modifier.fillMaxWidth()) { Text(tr("Import via YouTube Data API")) }
                    val help = when (p) {
                        ImportProvider.SPOTIFY -> "https://www.spotify.com/account/privacy/"
                        ImportProvider.APPLE -> "https://support.apple.com/guide/music/save-a-copy-of-a-playlist-mus27cd5060f/mac"
                        ImportProvider.YOUTUBE -> "https://takeout.google.com/"
                        ImportProvider.VK -> "https://vk.com/data_protection"
                        ImportProvider.YANDEX -> "https://id.yandex.ru/personal/data"
                        ImportProvider.SOUNDCLOUD -> "https://help.soundcloud.com/hc/en-us/articles/360004066174-General-Data-Protection-Regulation-GDPR"
                    }
                    if (help != null) TextButton({ openBrowser(context, help) }) { Text(tr("Open export instructions")) }
                }
            },
            confirmButton = { Button(onClick = { choosing = true; picker.launch(arrayOf("*/*")) }) { Text(tr("Choose export file")) } },
            dismissButton = { TextButton({ provider = null; key = "" }) { Text(tr("CANCEL")) } },
        )
    }
}

@Composable
internal fun OnlineLibraryDialogs(state: OnlineLibraryState, sourceName: String, vm: RemoteMusicViewModel) {
    if (state.preview.isNotEmpty()) ImportPreviewDialog(state, vm)
    state.matchResult?.let { MatchDialog(it, state, sourceName, vm) }
}

@Composable
private fun ImportPreviewDialog(state: OnlineLibraryState, vm: RemoteMusicViewModel) {
    var autoEnrich by rememberSaveable(state.publicPreview) { mutableStateOf(!state.publicPreview) }
    AlertDialog(
        onDismissRequest = { if (!state.busy) vm.dismissPreview() },
        title = { Text(tr("Review library import")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${state.preview.size} ${tr("playlists")} · ${state.preview.sumOf { it.songs.size }} ${tr("tracks")}", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(autoEnrich, { autoEnrich = it })
                    Text(tr("Find audio, covers and lyrics automatically"), fontWeight = FontWeight.Bold)
                }
                Text(tr("Searches the first 25 songs by title and artist across connected services and metadata providers. No audio is downloaded without your action."), style = MaterialTheme.typography.bodySmall)
                LazyColumn(Modifier.heightIn(max = 200.dp)) {
                    items(state.preview, key = { it.id }) { item ->
                        Text("${item.name} · ${item.songs.size}", modifier = Modifier.padding(vertical = 5.dp))
                    }
                }
                state.status?.let { Text(tr(it), style = MaterialTheme.typography.bodySmall) }
                state.error?.let { Text(tr(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { Button({ vm.saveImport(autoEnrich) }, enabled = !state.busy) { Text(tr("IMPORT")) } },
        dismissButton = { TextButton(vm::dismissPreview, enabled = !state.busy) { Text(tr("CANCEL")) } },
    )
}

@Composable
private fun MatchDialog(result: ImportMatchResult, state: OnlineLibraryState, source: String, vm: RemoteMusicViewModel) {
    var query by remember(result.playlistId, result.index) { mutableStateOf(result.query) }
    AlertDialog(
        onDismissRequest = vm::closeMatch,
        title = { Text("${tr("Find a match")} · $source") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text(tr("Song and artist")) })
                    IconButton(onClick = { vm.searchMatch(query) }, enabled = !state.busy && query.isNotBlank()) { Icon(Icons.Default.Search, tr("Search")) }
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error?.let { Text(tr(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (result.candidates.isEmpty() && !state.busy) Text(tr("No matches yet. Try another spelling or source."), style = MaterialTheme.typography.bodySmall)
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(result.candidates, key = { "${it.accountId}:${it.id}" }) { track ->
                        Row(Modifier.fillMaxWidth().clickable(enabled = !state.busy) { vm.selectMatch(track, false) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.selectMatch(track, true) }, enabled = !state.busy) { Icon(Icons.Default.PlayArrow, tr("Match and play")) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(if (state.busy) vm::cancelLibraryWork else vm::closeMatch) { Text(tr(if (state.busy) "CANCEL" else "CLOSE")) } },
    )
}
