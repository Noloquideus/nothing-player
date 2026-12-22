package dev.noloquideus.nothingplayer.ui.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.remote.RemoteAccount
import dev.noloquideus.nothingplayer.remote.RemoteService
import dev.noloquideus.nothingplayer.remote.RemoteTrack
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun RemoteMusicScreen(viewModel: RemoteMusicViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var addService by remember { mutableStateOf<RemoteService?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var audiusKeyDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.load() }

    val sourceName = state.accounts.firstOrNull { it.id == state.selectedAccount }?.name ?: "Audius"
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome(tr("REMOTE."), tr("STREAMING LIBRARY"), onBack) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NothingLabel("$sourceName · ONLINE ONLY", Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.Add, tr("Connect a service"), tint = NothingRed) }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(text = { Text("OpenSubsonic / Navidrome") }, onClick = { showMenu = false; addService = RemoteService.SUBSONIC })
                            DropdownMenuItem(text = { Text("Jellyfin") }, onClick = { showMenu = false; addService = RemoteService.JELLYFIN })
                            DropdownMenuItem(text = { Text(tr("Audius API key (optional)")) }, onClick = { showMenu = false; audiusKeyDialog = true })
                            DropdownMenuItem(text = { Text("Jamendo") }, onClick = { showMenu = false; addService = RemoteService.JAMENDO })
                            DropdownMenuItem(text = { Text("Plex") }, onClick = { showMenu = false; addService = RemoteService.PLEX })
                            DropdownMenuItem(text = { Text("Nextcloud / WebDAV") }, onClick = { showMenu = false; addService = RemoteService.WEBDAV })
                            DropdownMenuItem(text = { Text("Internet Archive") }, onClick = { showMenu = false; viewModel.connectInternetArchive() })
                            DropdownMenuItem(text = { Text("SoundCloud") }, onClick = { showMenu = false; addService = RemoteService.SOUNDCLOUD })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceChip("Audius", state.selectedAccount == "audius" || state.accounts.any { it.id == state.selectedAccount && it.service == RemoteService.AUDIUS }) {
                        viewModel.selectAccount(state.accounts.firstOrNull { it.service == RemoteService.AUDIUS }?.id ?: "audius")
                    }
                    state.accounts.filter { it.service != RemoteService.AUDIUS }.forEach { account ->
                        SourceChip(account.name, state.selectedAccount == account.id) { viewModel.selectAccount(account.id) }
                    }
                }
                if (state.selectedAccount != "audius") {
                    val account = state.accounts.firstOrNull { it.id == state.selectedAccount }
                    if (account != null && account.service != RemoteService.AUDIUS) {
                        TextButton(onClick = { viewModel.removeAccount(account.id) }, modifier = Modifier.align(Alignment.End)) {
                            Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("DISCONNECT"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedTextField(
                    value = state.query, onValueChange = viewModel::setQuery,
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text(if (state.selectedAccount == "audius") "Search Audius" else "Search remote library") },
                    shape = RoundedCornerShape(14.dp),
                )
                state.error?.let { Text(it, color = NothingRed, style = MaterialTheme.typography.bodySmall) }
                if (state.loading && state.tracks.isEmpty()) Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NothingRed)
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 190.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    items(state.tracks, key = { "${it.accountId}:${it.id}" }) { track ->
                        RemoteTrackRow(track, state.nowPlayingId == "remote:${track.accountId}:${track.id}", viewModel::play)
                    }
                    if (state.tracks.isEmpty() && !state.loading && state.error == null) item {
                        Text(tr("No tracks found in this source"), modifier = Modifier.padding(vertical = 32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.hasMore) item {
                        TextButton(onClick = viewModel::loadMore, modifier = Modifier.fillMaxWidth()) { Text(if (state.loading) tr("LOADING…") else tr("LOAD MORE")) }
                    }
                }
                val current = state.nowPlayingTrack?.takeIf { state.nowPlayingId == "remote:${it.accountId}:${it.id}" }
                if (current != null) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NothingSurfaceHigh).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(current.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text(current.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = viewModel::togglePlayback) { Icon(if (state.playing) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Play or pause")) }
                        IconButton(onClick = viewModel::next) { Icon(Icons.Default.SkipNext, tr("Next")) }
                    }
                }
            }
        }
    }
    addService?.let { service ->
        ConnectDialog(service, state.connecting, onDismiss = { if (!state.connecting) addService = null },
            onConnect = { server, user, secret, apiKey ->
                when (service) {
                    RemoteService.SUBSONIC -> viewModel.connectSubsonic(server, user, secret, apiKey)
                    RemoteService.JELLYFIN -> viewModel.connectJellyfin(server, user, secret)
                    RemoteService.JAMENDO -> viewModel.connectJamendo(secret)
                    RemoteService.PLEX -> viewModel.connectPlex(server, secret)
                    RemoteService.WEBDAV -> viewModel.connectWebDav(server, user, secret)
                    RemoteService.SOUNDCLOUD -> viewModel.connectSoundCloud(user, secret)
                    else -> Unit
                }
                addService = null
            })
    }
    if (audiusKeyDialog) {
        var key by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { audiusKeyDialog = false }, title = { Text(tr("AUDIUS API KEY")) },
            text = { Column { Text(tr("Optional. Public music works without a key; add your own for higher API limits.")); OutlinedTextField(key, { key = it }, label = { Text(tr("API key")) }, visualTransformation = PasswordVisualTransformation()) } },
            confirmButton = { TextButton(onClick = { viewModel.setAudiusKey(key); audiusKeyDialog = false }) { Text(tr("SAVE")) } },
            dismissButton = { TextButton(onClick = { audiusKeyDialog = false }) { Text(tr("CANCEL")) } })
    }
}

@Composable
private fun SourceChip(title: String, selected: Boolean, onClick: () -> Unit) {
    Text(title, modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (selected) NothingRed else NothingSurfaceHigh)
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp), maxLines = 1, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun RemoteTrackRow(track: RemoteTrack, active: Boolean, onPlay: (RemoteTrack) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(if (active) NothingSurfaceHigh else MaterialTheme.colorScheme.background)
        .clickable { onPlay(track) }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)).background(NothingSurfaceHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, null, tint = if (active) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (active) NothingRed else MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
            Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${track.durationMs / 60_000}:${((track.durationMs / 1000) % 60).toString().padStart(2, '0')}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ConnectDialog(service: RemoteService, connecting: Boolean, onDismiss: () -> Unit, onConnect: (String, String, String, Boolean) -> Unit) {
    var server by remember(service) { mutableStateOf("") }
    var username by remember(service) { mutableStateOf("") }
    var secret by remember(service) { mutableStateOf("") }
    var apiKey by remember(service) { mutableStateOf(false) }
    val publicCatalog = service == RemoteService.JAMENDO
    val soundCloud = service == RemoteService.SOUNDCLOUD
    val needsServer = service == RemoteService.SUBSONIC || service == RemoteService.JELLYFIN || service == RemoteService.PLEX || service == RemoteService.WEBDAV
    val title = when (service) {
        RemoteService.JAMENDO -> tr("CONNECT JAMENDO")
        RemoteService.PLEX -> tr("CONNECT PLEX")
        RemoteService.WEBDAV -> tr("CONNECT NEXTCLOUD / WEBDAV")
        RemoteService.SOUNDCLOUD -> tr("CONNECT SOUNDCLOUD")
        RemoteService.JELLYFIN -> tr("CONNECT JELLYFIN")
        else -> tr("CONNECT OPEN SUBSONIC")
    }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (publicCatalog) tr("Use your Jamendo client ID. Public Creative Commons music stays online-only.") else tr("Tracks remain in a separate online library."), style = MaterialTheme.typography.bodySmall)
                if (needsServer) OutlinedTextField(server, { server = it }, label = { Text("${if (service == RemoteService.WEBDAV) "WebDAV " else ""}Server URL") }, placeholder = { Text("https://music.example.com") }, singleLine = true)
                if (service == RemoteService.SUBSONIC) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { apiKey = !apiKey }) { Text(if (apiKey) tr("● API KEY") else tr("○ API KEY")) }
                        Text(tr("Navidrome: use username and password"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (service == RemoteService.SOUNDCLOUD) OutlinedTextField(username, { username = it }, label = { Text("Client ID") }, singleLine = true)
                else if (service == RemoteService.JAMENDO) Unit
                else if (!apiKey || service == RemoteService.JELLYFIN || service == RemoteService.WEBDAV) OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true)
                OutlinedTextField(secret, { secret = it }, label = { Text(when (service) { RemoteService.JAMENDO -> tr("Client ID"); RemoteService.PLEX -> "X-Plex-Token"; RemoteService.SOUNDCLOUD -> tr("Client secret"); RemoteService.WEBDAV -> tr("App password"); else -> if (apiKey) tr("API key") else tr("Password") }) }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                if (server.startsWith("http://")) Text(tr("HTTP is unencrypted. Use only a trusted local server."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { Button(onClick = { onConnect(server, username, secret, apiKey) }, enabled = !connecting && (!needsServer || server.isNotBlank()) && secret.isNotBlank() && (!soundCloud || username.isNotBlank())) { Text(tr("CONNECT")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("CANCEL")) } })
}
