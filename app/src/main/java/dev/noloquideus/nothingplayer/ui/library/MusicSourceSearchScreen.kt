package dev.noloquideus.nothingplayer.ui.library

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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

@Composable
fun MusicSourceSearchScreen(
    results: List<MusicSearchResult>,
    errors: Map<MusicSource, String>,
    searching: Boolean,
    initialQuery: String,
    replacementTrackUri: String?,
    currentSourceUrl: String?,
    onSearch: (String, Set<MusicSource>) -> Unit,
    onImport: (MusicSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selected by remember { mutableStateOf(MusicSource.entries.toSet()) }
    val groups = remember(results) { groupMusicResults(results) }
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) onSearch(initialQuery, MusicSource.entries.toSet())
    }
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    FullScreenOverlay("MUSIC SOURCES", if (replacementTrackUri == null) "Search several catalogs at once" else "Choose an audio file for this song", onDismiss) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Song or artist") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selected.size == MusicSource.entries.size,
                onClick = { selected = MusicSource.entries.toSet() },
                label = { Text("ALL") },
            )
            MusicSource.entries.forEach { source ->
                FilterChip(
                    selected = source in selected,
                    onClick = { selected = if (source in selected) selected - source else selected + source },
                    label = { Text(source.label) },
                )
            }
        }
        Button(
            onClick = { onSearch(query.trim(), selected) },
            enabled = query.isNotBlank() && selected.isNotEmpty() && !searching,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (searching) "SEARCHING…" else "SEARCH SELECTED SOURCES") }
        Text(
            "Matching songs are grouped here. If a song is already in your library, its new audio file is added as another version. Musopen opens its online catalog.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(groups, key = { it.key }) { group ->
                var expanded by remember(group.key) { mutableStateOf(group.options.size == 1) }
                NothingOutlineCard {
                    Text(group.title, style = MaterialTheme.typography.titleMedium)
                    Text(group.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        group.options.map { it.source.label }.distinct().joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = NothingRed,
                    )
                    if (group.options.size > 1) {
                        OutlinedButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "HIDE FILES" else "CHOOSE FILE · ${group.options.size} OPTIONS")
                        }
                    }
                    if (expanded) group.options.forEachIndexed { index, item ->
                        Text("${item.source.label}${if (group.options.count { it.source == item.source } > 1) " ${index + 1}" else ""} · ${item.title}",
                            style = MaterialTheme.typography.bodyMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (replacementTrackUri != null && item.pageUrl == currentSourceUrl) {
                                Text("CURRENT FILE", color = NothingRed, style = MaterialTheme.typography.labelMedium)
                            } else if (item.canImport) {
                                Button(onClick = { onImport(item) }) {
                                    Text(if (replacementTrackUri == null) "IMPORT MP3" else "DOWNLOAD & USE")
                                }
                            }
                            OutlinedButton(onClick = { open(item.pageUrl) }) { Text(if (item.browseOnly) "BROWSE" else "OPEN SITE") }
                        }
                    }
                }
            }
            items(errors.entries.toList(), key = { "error:${it.key.name}" }) { (source, message) ->
                NothingOutlineCard {
                    Text(source.label.uppercase(), color = NothingRed)
                    Text(message, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { open(source.searchUrl(query)) }) { Text("OPEN SITE SEARCH") }
                }
            }
            if (!searching && results.isEmpty() && errors.isEmpty()) {
                item { Text("Enter a title or artist to search.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}
