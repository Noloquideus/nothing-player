package dev.noloquideus.nothingplayer.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsMatch
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.theme.NothingRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSearchSheet(
    track: Track?,
    matches: List<LyricsMatch>,
    loading: Boolean,
    error: String?,
    onSearch: (LyricsKind, LyricsSource) -> Unit,
    onApply: (LyricsKind, LyricsMatch) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by remember { mutableStateOf(LyricsKind.SYNCED) }
    var source by remember { mutableStateOf(LyricsSource.AUTO) }
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val apiKeys = remember(context) { ApiKeyStore(context) }
    var musixmatchKey by remember { mutableStateOf(apiKeys.get(ApiKeyStore.Provider.MUSIXMATCH).orEmpty()) }
    val sources = if (kind == LyricsKind.SYNCED)
        listOf(LyricsSource.AUTO, LyricsSource.LRCLIB, LyricsSource.LRC_RED, LyricsSource.NETEASE)
    else listOf(LyricsSource.AUTO, LyricsSource.GENIUS, LyricsSource.LRCLIB, LyricsSource.TXTSONG, LyricsSource.LYRICSTRANSLATE, LyricsSource.MUSIXMATCH, LyricsSource.LRC_RED, LyricsSource.NETEASE)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.Black) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 650.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("FIND LYRICS", style = MaterialTheme.typography.headlineSmall)
            Text("${track?.artist.orEmpty()} — ${track?.title.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(kind == LyricsKind.SYNCED, onClick = { kind = LyricsKind.SYNCED; if (source == LyricsSource.GENIUS) source = LyricsSource.AUTO }, label = { Text("LRC · SYNCED") })
                FilterChip(kind == LyricsKind.PLAIN, onClick = { kind = LyricsKind.PLAIN }, label = { Text("PLAIN TEXT") })
            }
            Text("SOURCE", style = MaterialTheme.typography.labelLarge, color = NothingRed)
            sources.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { option ->
                        FilterChip(source == option, onClick = { source = option }, label = { Text(option.title) })
                    }
                }
            }
            if (kind == LyricsKind.PLAIN && source == LyricsSource.MUSIXMATCH) {
                OutlinedTextField(musixmatchKey, onValueChange = { musixmatchKey = it },
                    label = { Text("Musixmatch API key") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                Text("Используется ваш ключ и доступный ему тариф API.", style = MaterialTheme.typography.bodySmall)
            }
            Text("New tracks: LRC → LRCLIB; plain → Genius. Here you can search all free sources or choose one.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { if (source == LyricsSource.MUSIXMATCH) apiKeys.set(ApiKeyStore.Provider.MUSIXMATCH, musixmatchKey); onSearch(kind, source) }, enabled = track != null && !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "SEARCHING…" else "SEARCH ${if (kind == LyricsKind.SYNCED) "LRC" else "PLAIN"}")
            }
            if (loading) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            matches.forEach { match ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { onApply(kind, match) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${match.title} — ${match.artist} · ${match.source.title}")
                    }
                    Text(if (kind == LyricsKind.SYNCED) match.lrc.lineSequence().firstOrNull().orEmpty()
                        else match.plain.lineSequence().firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    match.creditUrl?.let { url ->
                        TextButton(onClick = { uriHandler.openUri(url) }) { Text("SOURCE ↗", color = NothingRed) }
                    }
                }
            }
            Text("VK требует лицензированного доступа; Musixmatch использует ваш API key.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
