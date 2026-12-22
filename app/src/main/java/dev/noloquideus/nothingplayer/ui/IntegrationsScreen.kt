package dev.noloquideus.nothingplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.remote.RemoteService
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite

private data class IntegrationItem(val service: RemoteService, val title: String, val hint: String)

private val tileShape = RoundedCornerShape(18.dp)


@Composable
fun IntegrationsScreen(
    remoteMusicViewModel: RemoteMusicViewModel,
    onOpenCatalog: () -> Unit,
    onOpenShazam: () -> Unit,
    onOpenDeviceProfiles: () -> Unit,
    onBack: () -> Unit,
) {
    val state by remoteMusicViewModel.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<RemoteService?>(null) }
    val publicServices = listOf(
        IntegrationItem(RemoteService.AUDIUS, "Audius", tr("Optional API key")),
        IntegrationItem(RemoteService.INTERNET_ARCHIVE, "Internet Archive", tr("Public")),
        IntegrationItem(RemoteService.JAMENDO, "Jamendo", tr("Client ID")),
        IntegrationItem(RemoteService.SOUNDCLOUD, "SoundCloud", tr("Client ID and client secret")),
    )
    val personalServices = listOf(
        IntegrationItem(RemoteService.PLEX, "Plex", tr("Server URL and X-Plex-Token")),
        IntegrationItem(RemoteService.JELLYFIN, "Jellyfin", tr("Server URL and account credentials")),
        IntegrationItem(RemoteService.SUBSONIC, "Subsonic / Navidrome", tr("Server URL and account credentials")),
        IntegrationItem(RemoteService.WEBDAV, "WebDAV / Nextcloud", tr("Server URL, username and app password")),
    )
    val configured = state.accounts.map { it.service }.filter { it != RemoteService.AUDIUS && it != RemoteService.INTERNET_ARCHIVE }.distinct().size +
        if (state.accounts.any { it.service == RemoteService.AUDIUS }) 1 else 0
    BackHandler {
        if (selected != null) selected = null else onBack()
    }
    Surface(Modifier.fillMaxSize(), color = NothingBlack) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (selected != null) selected = null else onBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed)
                }
                Text(selected?.name ?: tr("INTEGRATIONS"), color = NothingWhite, fontWeight = FontWeight.Black, fontSize = 24.sp, modifier = Modifier.weight(1f))
            }
            if (selected == null) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 168.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).clickable(onClick = onOpenCatalog).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("ONLINE SOURCES"), color = NothingGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("${tr("Configured")}: $configured    ${tr("Public")}: 2", color = NothingWhite, fontWeight = FontWeight.Bold)
                        Text(tr("Manage sources"), color = NothingGray, fontSize = 13.sp)
                    }
                    Text(tr("PUBLIC / INTERNET"), color = NothingGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    publicServices.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { item ->
                                ProviderTile(item, providerStatus(item.service, state.accounts.any { it.service == item.service }), Modifier.weight(1f)) {
                                    if (item.service == RemoteService.INTERNET_ARCHIVE) onOpenCatalog() else selected = item.service
                                }
                            }
                        }
                    }
                    Text(tr("PERSONAL SERVERS"), color = NothingGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    personalServices.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { item ->
                                ProviderTile(item, providerStatus(item.service, state.accounts.any { it.service == item.service }), Modifier.weight(1f)) { selected = item.service }
                            }
                        }
                    }
                    ProviderTile(IntegrationItem(RemoteService.AUDIUS, tr("Music recognition"), "AudD · AcoustID · ACRCloud"), "", Modifier.fillMaxWidth(), onOpenShazam)
                    ProviderTile(IntegrationItem(RemoteService.AUDIUS, tr("Acoustic profile catalogs"), "AutoEQ · OPRA · Spinorama"), "", Modifier.fillMaxWidth(), onOpenDeviceProfiles)
                }
            } else {
                ProviderDetail(
                    service = selected!!,
                    configured = state.accounts.any { it.service == selected },
                    server = state.accounts.firstOrNull { it.service == selected }?.serverUrl.orEmpty(),
                    connecting = state.connecting,
                    error = state.error,
                    onConnect = { server, username, secret, apiKey ->
                        when (selected) {
                            RemoteService.AUDIUS -> remoteMusicViewModel.setAudiusKey(secret)
                            RemoteService.JAMENDO -> remoteMusicViewModel.connectJamendo(secret)
                            RemoteService.PLEX -> remoteMusicViewModel.connectPlex(server, secret)
                            RemoteService.WEBDAV -> remoteMusicViewModel.connectWebDav(server, username, secret)
                            RemoteService.SUBSONIC -> remoteMusicViewModel.connectSubsonic(server, username, secret, apiKey)
                            RemoteService.JELLYFIN -> remoteMusicViewModel.connectJellyfin(server, username, secret)
                            RemoteService.SOUNDCLOUD -> remoteMusicViewModel.connectSoundCloud(username, secret)
                            else -> Unit
                        }
                    },
                    onDisconnect = {
                        state.accounts.filter { it.service == selected }.forEach { remoteMusicViewModel.removeAccount(it.id) }
                    },
                )
            }
        }
    }
}


@Composable
private fun ProviderTile(item: IntegrationItem, status: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(tileShape).background(NothingSurface).clickable(onClick = onClick).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(item.title, color = NothingWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(item.hint, color = NothingGray, fontSize = 12.sp)
        if (status.isNotBlank()) Text(status, color = if (status == tr("Configured") || status == tr("Public")) NothingRed else NothingGray, fontSize = 12.sp)
    }
}


@Composable
private fun ProviderDetail(
    service: RemoteService,
    configured: Boolean,
    server: String,
    connecting: Boolean,
    error: String?,
    onConnect: (String, String, String, Boolean) -> Unit,
    onDisconnect: () -> Unit,
) {
    var serverDraft by remember(service) { mutableStateOf("") }
    var username by remember(service) { mutableStateOf("") }
    var secret by remember(service) { mutableStateOf("") }
    var apiKey by remember(service) { mutableStateOf(false) }
    var disconnectOpen by remember { mutableStateOf(false) }
    var awaiting by remember { mutableStateOf(false) }
    val needsServer = service in setOf(RemoteService.PLEX, RemoteService.WEBDAV, RemoteService.SUBSONIC, RemoteService.JELLYFIN)
    LaunchedEffect(connecting, configured, error) {
        if (awaiting && !connecting && (configured || !error.isNullOrBlank())) {
            awaiting = false
            if (configured && error.isNullOrBlank()) {
                secret = ""
                username = ""
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 168.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(service.name, color = NothingWhite, fontWeight = FontWeight.Bold)
            Text(if (configured) tr("Configured") else providerStatus(service, false), color = NothingRed, fontSize = 13.sp)
            if (server.isNotBlank()) Text(server, color = NothingGray, fontSize = 13.sp)
            Text("${tr("Last verified")}: —", color = NothingGray, fontSize = 13.sp)
        }
        Column(Modifier.fillMaxWidth().clip(tileShape).background(NothingSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (needsServer) OutlinedTextField(serverDraft, { serverDraft = it }, label = { Text(tr("Server URL")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (service == RemoteService.SOUNDCLOUD) {
                OutlinedTextField(username, { username = it }, label = { Text(tr("Client ID")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            } else if (service != RemoteService.AUDIUS && service != RemoteService.JAMENDO && service != RemoteService.PLEX) {
                OutlinedTextField(username, { username = it }, label = { Text(tr("Username")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            if (service == RemoteService.SUBSONIC) {
                TextButton(onClick = { apiKey = !apiKey }) { Text(if (apiKey) tr("● API KEY") else tr("○ PASSWORD")) }
            }
            if (configured) Text(tr("Saved"), color = NothingGray, fontSize = 12.sp)
            OutlinedTextField(
                secret,
                { secret = it },
                label = { Text(if (configured) tr("Replace") else secretLabel(service, apiKey)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (serverDraft.startsWith("http://")) Text(tr("HTTP is unencrypted. Use only a trusted local server."), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            if (!error.isNullOrBlank()) Text(error, color = NothingRed, fontSize = 13.sp)
            Button(
                onClick = {
                    awaiting = true
                    onConnect(serverDraft, username, secret, apiKey)
                },
                enabled = !connecting && secret.isNotBlank() && (!needsServer || serverDraft.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (connecting) tr("Connecting") else tr("Connect / Save")) }
        }
        if (configured) {
            Text(tr("Disconnect"), color = NothingRed, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { disconnectOpen = true }.padding(8.dp))
        }
    }
    if (disconnectOpen) {
        AlertDialog(
            onDismissRequest = { disconnectOpen = false },
            title = { Text(tr("Disconnect?")) },
            text = { Text(tr("Saved credentials for this source are removed. Local music and history stay.")) },
            confirmButton = { Button(onClick = { onDisconnect(); disconnectOpen = false }) { Text(tr("Disconnect")) } },
            dismissButton = { Button(onClick = { disconnectOpen = false }) { Text(tr("CANCEL")) } },
        )
    }
}


@Composable
private fun providerStatus(service: RemoteService, configured: Boolean): String = when {
    service == RemoteService.INTERNET_ARCHIVE -> tr("Public")
    service == RemoteService.AUDIUS && !configured -> tr("Public")
    configured -> tr("Configured")
    else -> tr("Not configured")
}


@Composable
private fun secretLabel(service: RemoteService, apiKey: Boolean): String = when (service) {
    RemoteService.PLEX -> "X-Plex-Token"
    RemoteService.SOUNDCLOUD -> tr("Client secret")
    RemoteService.WEBDAV -> tr("App password")
    RemoteService.JAMENDO -> tr("Client ID")
    else -> if (apiKey) tr("API key") else tr("Password / token")
}
