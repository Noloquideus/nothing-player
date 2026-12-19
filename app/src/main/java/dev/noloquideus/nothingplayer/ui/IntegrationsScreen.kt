package dev.noloquideus.nothingplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.remote.RemoteService
import dev.noloquideus.nothingplayer.ui.components.ScreenChrome
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed

private data class IntegrationItem(val service: RemoteService, val title: String, val hint: String)

private val credentialedServices = listOf(
    IntegrationItem(RemoteService.AUDIUS, "Audius", "Optional API key for higher limits"),
    IntegrationItem(RemoteService.JAMENDO, "Jamendo", "Client ID"),
    IntegrationItem(RemoteService.PLEX, "Plex", "Server URL and X-Plex-Token"),
    IntegrationItem(RemoteService.WEBDAV, "Nextcloud / WebDAV", "Server URL, username and app password"),
    IntegrationItem(RemoteService.SUBSONIC, "Subsonic / Navidrome", "Server URL and account credentials"),
    IntegrationItem(RemoteService.JELLYFIN, "Jellyfin", "Server URL and account credentials"),
    IntegrationItem(RemoteService.SOUNDCLOUD, "SoundCloud", "Client ID and client secret"),
)

@Composable
fun IntegrationsScreen(
    remoteMusicViewModel: RemoteMusicViewModel,
    onOpenShazam: () -> Unit,
    onOpenDeviceProfiles: () -> Unit,
    onBack: () -> Unit,
) {
    val state by remoteMusicViewModel.state.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<RemoteService?>(null) }
    BackHandler(onBack = onBack)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        ScreenChrome("INTEGRATIONS", "Credentials stay encrypted on this device", onBack) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("ONLINE SOURCES", style = MaterialTheme.typography.titleMedium)
                Text("Add credentials here and apply them to connect a source. Tokens are not shown after saving.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                credentialedServices.forEach { item ->
                    val connected = item.service == RemoteService.AUDIUS && state.accounts.any { it.service == RemoteService.AUDIUS } ||
                        state.accounts.any { it.service == item.service }
                    IntegrationRow(item.title, item.hint, connected) { selected = item.service }
                }
                IntegrationRow("Internet Archive", "Public catalog · no credentials required", true) { }

                Text("OTHER INTEGRATIONS", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                IntegrationRow("Recognition / Shazam", "AudD, AcoustID and ACRCloud keys", false, onOpenShazam)
                IntegrationRow("Device profile catalogs", "AutoEQ, OPRA and Spinorama", false, onOpenDeviceProfiles)
                Text("Planned metadata services (ListenBrainz, Last.fm, MusicBrainz, Cover Art Archive and Wikidata) remain in Coming Soon until their APIs are implemented.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    selected?.let { service ->
        IntegrationCredentialsDialog(
            service = service,
            connecting = state.connecting,
            onDismiss = { selected = null },
            onApply = { server, username, secret, apiKey ->
                when (service) {
                    RemoteService.AUDIUS -> remoteMusicViewModel.setAudiusKey(secret)
                    RemoteService.JAMENDO -> remoteMusicViewModel.connectJamendo(secret)
                    RemoteService.PLEX -> remoteMusicViewModel.connectPlex(server, secret)
                    RemoteService.WEBDAV -> remoteMusicViewModel.connectWebDav(server, username, secret)
                    RemoteService.SUBSONIC -> remoteMusicViewModel.connectSubsonic(server, username, secret, apiKey)
                    RemoteService.JELLYFIN -> remoteMusicViewModel.connectJellyfin(server, username, secret)
                    RemoteService.SOUNDCLOUD -> remoteMusicViewModel.connectSoundCloud(username, secret)
                    else -> Unit
                }
                selected = null
            },
        )
    }
}

@Composable
private fun IntegrationRow(title: String, description: String, connected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (connected) "READY" else "SET UP", color = if (connected) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun IntegrationCredentialsDialog(
    service: RemoteService,
    connecting: Boolean,
    onDismiss: () -> Unit,
    onApply: (server: String, username: String, secret: String, apiKey: Boolean) -> Unit,
) {
    var server by remember(service) { mutableStateOf("") }
    var username by remember(service) { mutableStateOf("") }
    var secret by remember(service) { mutableStateOf("") }
    var apiKey by remember(service) { mutableStateOf(false) }
    val needsServer = service in setOf(RemoteService.PLEX, RemoteService.WEBDAV, RemoteService.SUBSONIC, RemoteService.JELLYFIN)
    val title = when (service) {
        RemoteService.AUDIUS -> "AUDIUS API KEY"
        RemoteService.JAMENDO -> "JAMENDO CLIENT ID"
        RemoteService.PLEX -> "PLEX CREDENTIALS"
        RemoteService.WEBDAV -> "NEXTCLOUD / WEBDAV"
        RemoteService.SUBSONIC -> "SUBSONIC CREDENTIALS"
        RemoteService.JELLYFIN -> "JELLYFIN CREDENTIALS"
        RemoteService.SOUNDCLOUD -> "SOUNDCLOUD CREDENTIALS"
        else -> service.name
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needsServer) OutlinedTextField(server, { server = it }, label = { Text("Server URL") }, singleLine = true)
                if (service == RemoteService.SOUNDCLOUD) {
                    OutlinedTextField(username, { username = it }, label = { Text("Client ID") }, singleLine = true)
                } else if (service != RemoteService.AUDIUS && service != RemoteService.JAMENDO && service != RemoteService.PLEX) {
                    OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true)
                }
                if (service == RemoteService.SUBSONIC) {
                    TextButton(onClick = { apiKey = !apiKey }) { Text(if (apiKey) "● API KEY" else "○ PASSWORD") }
                }
                OutlinedTextField(
                    secret,
                    { secret = it },
                    label = { Text(when (service) {
                        RemoteService.PLEX -> "X-Plex-Token"
                        RemoteService.SOUNDCLOUD -> "Client secret"
                        RemoteService.WEBDAV -> "App password"
                        RemoteService.JAMENDO -> "Client ID"
                        else -> if (apiKey) "API key" else "Password / token"
                    }) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                if (server.startsWith("http://")) Text("HTTP is unencrypted. Use only a trusted local server.", color = NothingRed, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = {
            Button(onClick = { onApply(server, username, secret, apiKey) }, enabled = !connecting && secret.isNotBlank() && (!needsServer || server.isNotBlank())) { Text("APPLY") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } },
    )
}
