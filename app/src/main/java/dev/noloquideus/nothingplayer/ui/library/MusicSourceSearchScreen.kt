package dev.noloquideus.nothingplayer.ui.library

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.download.MusicSearchResult
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.download.groupMusicResults
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.components.NothingOutlineCard
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.settings.tr

@Composable
fun MusicSourceSearchScreen(
    results: List<MusicSearchResult>,
    errors: Map<MusicSource, String>,
    searching: Boolean,
    initialQuery: String,
    initialSources: Set<MusicSource>,
    replacementTrackUri: String?,
    currentSourceUrl: String?,
    onSearch: (String, Set<MusicSource>) -> Unit,
    onImport: (MusicSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var hasSearched by remember(initialQuery) { mutableStateOf(initialQuery.isNotBlank()) }
    var sourcesOpen by rememberSaveable { mutableStateOf(false) }
    var selected by remember(initialSources) { mutableStateOf(initialSources) }
    val visibleResults = remember(results, selected) { results.filter { it.source in selected } }
    val visibleErrors = remember(errors, selected) { errors.filterKeys { it in selected } }
    val groups = remember(visibleResults) { groupMusicResults(visibleResults) }
    LaunchedEffect(initialQuery, initialSources) {
        if (initialQuery.isNotBlank()) onSearch(initialQuery, initialSources)
    }
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    FullScreenOverlay(tr("FIND AUDIO"), tr(if (replacementTrackUri == null) "Step 2 · Search and choose an audio file" else "Choose an audio file for this song"), onDismiss) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(tr("Song or artist")) },
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                if (query.isNotBlank() && selected.isNotEmpty() && !searching) {
                    hasSearched = true; sourcesOpen = false; onSearch(query.trim(), selected)
                }
            }),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = { sourcesOpen = !sourcesOpen }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Tune, null)
            Spacer(Modifier.padding(4.dp))
            Text(tr("Music sources") + " · " + selected.size + "/" + MusicSource.entries.size)
        }
        if (sourcesOpen) {
            MusicSourcePicker(selected, onChange = { selected = it })
            Text(tr("Choose one or more catalogs, or select all."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        if (selected.isEmpty()) Text(tr("Select at least one source."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { hasSearched = true; sourcesOpen = false; onSearch(query.trim(), selected) },
            enabled = query.isNotBlank() && selected.isNotEmpty() && !searching,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (searching) tr("SEARCHING…") else tr("SEARCH SELECTED SOURCES")) }
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!searching && groups.isNotEmpty()) Text(tr("Step 3 · Choose a file to add"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            tr("If the song is already in your library, a new file becomes another audio version. Use audio you have permission to import."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(groups, key = { it.key }) { group ->
                NothingOutlineCard {
                    Text(group.title, style = MaterialTheme.typography.titleMedium)
                    Text(group.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        group.options.map { it.source.label }.distinct().joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = NothingRed,
                    )
                    Text("${group.options.size} ${if (group.options.size == 1) "FILE" else "FILES"} AVAILABLE", style = MaterialTheme.typography.labelSmall)
                    group.options.forEachIndexed { index, item ->
                        Text("${item.source.label}${if (group.options.count { it.source == item.source } > 1) " ${index + 1}" else ""} · ${item.title}",
                            style = MaterialTheme.typography.bodyMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (replacementTrackUri != null && item.pageUrl == currentSourceUrl) {
                                Text(tr("CURRENT FILE"), color = NothingRed, style = MaterialTheme.typography.labelMedium)
                            } else if (item.canImport) {
                                Button(onClick = { onImport(item) }) {
                                    Text(tr(if (replacementTrackUri == null) "IMPORT MP3" else "DOWNLOAD & USE"))
                                }
                            }
                            OutlinedButton(onClick = { open(item.pageUrl) }) { Text(if (item.browseOnly) tr("BROWSE") else tr("OPEN SITE")) }
                        }
                    }
                }
            }
            items(visibleErrors.entries.toList(), key = { "error:${it.key.name}" }) { (source, message) ->
                NothingOutlineCard {
                    Text(source.label.uppercase(), color = NothingRed)
                    Text(message, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { open(source.searchUrl(query)) }) { Text(tr("OPEN SITE SEARCH")) }
                }
            }
            if (!searching && visibleResults.isEmpty() && visibleErrors.isEmpty()) {
                item { Text(if (hasSearched) tr("No matches in the selected sources. Try a shorter title or another source.") else tr("Enter a title or artist to search."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
