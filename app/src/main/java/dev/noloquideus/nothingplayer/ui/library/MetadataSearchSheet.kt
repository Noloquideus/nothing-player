package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.data.MetadataResult
import dev.noloquideus.nothingplayer.settings.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetadataSearchSheet(
    results: List<MetadataResult>,
    searching: Boolean,
    onSearch: (String) -> Unit,
    onSave: (MetadataResult) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(tr("FIND SONG."), style = MaterialTheme.typography.headlineMedium)
                    Text(tr("Save cover and lyrics now; attach MP3 later."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, tr("Close")) }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(tr("Song or artist")) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { onSearch(query) }, enabled = query.isNotBlank() && !searching) {
                        Icon(Icons.Default.Search, tr("Search"))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (searching) CircularProgressIndicator()
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(results, key = { index, result -> "${result.artist}:${result.title}:$index" }) { _, result ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(result.title, style = MaterialTheme.typography.titleMedium)
                            Text(result.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (result.lyrics.isBlank()) tr("Lyrics unavailable") else tr("Lyrics found"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = { onSave(result) }) { Text(tr("SAVE")) }
                    }
                }
            }
        }
    }
}
