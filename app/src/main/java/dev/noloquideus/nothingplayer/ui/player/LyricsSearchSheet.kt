package dev.noloquideus.nothingplayer.ui.player

import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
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
import dev.noloquideus.nothingplayer.settings.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSearchSheet(
    track: Track?,
    matches: List<LyricsMatch>,
    loading: Boolean,
    error: String?,
    onSearch: (LyricsKind, LyricsSource, String, String) -> Unit,
    onApply: (LyricsKind, LyricsMatch) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by remember { mutableStateOf(LyricsKind.SYNCED) }
    var source by remember { mutableStateOf(LyricsSource.AUTO) }
    var titleQuery by remember(track?.uri) { mutableStateOf(track?.title.orEmpty()) }
    var artistQuery by remember(track?.uri) { mutableStateOf(track?.artist.orEmpty()) }
    var submitted by remember(track?.uri, kind, source, titleQuery, artistQuery) { mutableStateOf(false) }
    var preview by remember(track?.uri, kind, source, titleQuery, artistQuery) { mutableStateOf<LyricsMatch?>(null) }
    val visibleMatches = if (submitted) matches else emptyList()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val apiKeys = remember(context) { ApiKeyStore(context) }
    var musixmatchKey by remember { mutableStateOf(apiKeys.get(ApiKeyStore.Provider.MUSIXMATCH).orEmpty()) }
    val sources = if (kind == LyricsKind.SYNCED)
        listOf(LyricsSource.AUTO, LyricsSource.LRCLIB, LyricsSource.LRC_RED, LyricsSource.NETEASE)
    else listOf(LyricsSource.AUTO, LyricsSource.GENIUS, LyricsSource.LRCLIB, LyricsSource.TXTSONG, LyricsSource.LYRICSTRANSLATE, LyricsSource.MUSIXMATCH, LyricsSource.LRC_RED, LyricsSource.NETEASE)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NothingBlack) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 650.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("FIND LYRICS"), style = MaterialTheme.typography.headlineSmall)
            Text("${track?.artist.orEmpty()} — ${track?.title.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(kind == LyricsKind.SYNCED, onClick = { kind = LyricsKind.SYNCED; if (source !in listOf(LyricsSource.AUTO, LyricsSource.LRCLIB, LyricsSource.LRC_RED, LyricsSource.NETEASE)) source = LyricsSource.AUTO }, label = { Text("LRC · SYNCED") })
                FilterChip(kind == LyricsKind.PLAIN, onClick = { kind = LyricsKind.PLAIN }, label = { Text("PLAIN TEXT") })
            }
            OutlinedTextField(titleQuery, { titleQuery = it }, label = { Text(tr("Song title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(artistQuery, { artistQuery = it }, label = { Text(tr("Artist (optional)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(tr("SOURCE"), style = MaterialTheme.typography.labelLarge, color = NothingRed)
            sources.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { option ->
                        FilterChip(source == option, onClick = { source = option }, label = { Text(option.title) })
                    }
                }
            }
            if (kind == LyricsKind.PLAIN && source == LyricsSource.MUSIXMATCH) {
                OutlinedTextField(musixmatchKey, onValueChange = { musixmatchKey = it },
                    label = { Text(tr("Musixmatch API key")) }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                Text(tr("Uses your key and the API plan available to it."), style = MaterialTheme.typography.bodySmall)
            }
            Text(tr("Auto searches available LRC providers. Edit the title or artist to widen the results."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { if (source == LyricsSource.MUSIXMATCH) apiKeys.set(ApiKeyStore.Provider.MUSIXMATCH, musixmatchKey); preview = null; submitted = true; onSearch(kind, source, titleQuery, artistQuery) }, enabled = track != null && titleQuery.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "SEARCHING…" else "SEARCH ${if (kind == LyricsKind.SYNCED) "LRC" else "PLAIN"}")
            }
            if (loading) CircularProgressIndicator()
            if (submitted) error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (visibleMatches.isNotEmpty()) Text("${visibleMatches.size} results · " + visibleMatches.groupingBy { it.source }.eachCount().entries.joinToString { "${it.key.title}: ${it.value}" })
            visibleMatches.forEach { match ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { preview = match }, modifier = Modifier.fillMaxWidth()) {
                        Text("${match.title} — ${match.artist} · ${match.source.title}" + (match.durationMs?.let { " · ${it / 60_000}:${(it / 1000 % 60).toString().padStart(2, '0')}" } ?: ""))
                    }
                    Text(if (kind == LyricsKind.SYNCED) match.lrc.lineSequence().firstOrNull().orEmpty()
                        else match.plain.lineSequence().firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    match.creditUrl?.let { url ->
                        TextButton(onClick = { uriHandler.openUri(url) }) { Text(tr("SOURCE ↗"), color = NothingRed) }
                    }
                }
            }
            preview?.let { match ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { preview = null },
                    title = { Text("${match.title} — ${match.artist}") },
                    text = { Column(Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState())) {
                        Text(if (kind == LyricsKind.SYNCED) match.lrc else match.plain)
                    } },
                    confirmButton = { TextButton(onClick = { preview = null; onApply(kind, match) }) { Text(tr("APPLY")) } },
                    dismissButton = { TextButton(onClick = { preview = null }) { Text(tr("CANCEL")) } },
                )
            }
            Text(tr("VK requires licensed access; Musixmatch uses your API key."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
