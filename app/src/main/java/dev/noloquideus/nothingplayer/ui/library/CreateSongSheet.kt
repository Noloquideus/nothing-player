package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.data.MetadataResult
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.download.AudioImportUrl
import dev.noloquideus.nothingplayer.download.SoundCloudImportUrl
import dev.noloquideus.nothingplayer.ui.download.SoundCloudImportDialog
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.settings.tr

internal enum class AddSongStep { CHOOSE, LINK, DETAILS, REVIEW }

@Composable
fun CreateSongSheet(
    results: List<MetadataResult>,
    searching: Boolean,
    saving: Boolean,
    error: String?,
    onSearch: (String) -> Unit,
    onSaveMetadata: (MetadataResult) -> Unit,
    onPickMp3: () -> Unit,
    onPickFolder: () -> Unit,
    onImportLink: (String) -> Boolean,
    lyricsEnabled: Boolean,
    onLyricsEnabledChange: (Boolean) -> Unit,
    onOpenSources: (Set<MusicSource>, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(AddSongStep.CHOOSE) }
    var query by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var findLyrics by rememberSaveable { mutableStateOf(lyricsEnabled) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var selectedIndex by rememberSaveable { mutableIntStateOf(-1) }
    val selected = results.getOrNull(selectedIndex)
    // An old result may disappear on process recreation. Never save a different song.
    LaunchedEffect(step, selected) {
        if (step == AddSongStep.REVIEW && selected == null) step = AddSongStep.DETAILS
    }
    val back: () -> Unit = {
        if (!saving) when (step) {
            AddSongStep.CHOOSE -> onDismiss()
            AddSongStep.LINK, AddSongStep.DETAILS -> step = AddSongStep.CHOOSE
            AddSongStep.REVIEW -> step = AddSongStep.DETAILS
        }
    }
    FullScreenOverlay(
        when (step) {
            AddSongStep.CHOOSE -> tr("ADD MUSIC")
            AddSongStep.LINK -> tr("FROM LINK")
            AddSongStep.DETAILS -> tr("FIND TRACK DETAILS")
            AddSongStep.REVIEW -> tr("REVIEW SONG")
        },
        tr(when (step) {
            AddSongStep.CHOOSE -> "Choose how to add music to your library"
            AddSongStep.LINK -> "Step 2 · Paste the audio source"
            AddSongStep.DETAILS -> "Step 2 · Find the song"
            AddSongStep.REVIEW -> "Step 3 · Confirm song details"
        }),
        back,
    ) {
        when (step) {
            AddSongStep.CHOOSE -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AddSection("FROM THIS DEVICE")
                AddOption(Icons.Default.MusicNote, "Choose audio files", "Import one or more files from your phone.", onPickMp3, primary = true)
                AddOption(Icons.Default.Folder, "Import a folder", "Import supported audio files from a folder.", onPickFolder)
                AddSection("FROM THE INTERNET")
                AddOption(Icons.Default.Search, "Search music sources", "Search by title or artist, then select an audio file.", onClick = { onOpenSources(MusicSource.entries.toSet(), "") })
                AddOption(Icons.Default.Link, "Import from a link", "Paste a supported link to audio you have permission to use.", onClick = { step = AddSongStep.LINK })
                AddSection("WITHOUT AUDIO")
                AddOption(Icons.Default.Description, "Save song details only", "Save the title, cover and lyrics; attach audio later.", onClick = { step = AddSongStep.DETAILS })
                Text(tr("Audio imports stay in your local library."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AddSongStep.LINK -> {
                val valid = remember(url) { AudioImportUrl.supports(url) }
                val soundCloud = remember(url) { SoundCloudImportUrl.parse(url) }
                var showSoundCloud by remember(url) { mutableStateOf(false) }
                var failed by remember(url) { mutableStateOf(false) }
                val start: () -> Unit = {
                    if (soundCloud != null) showSoundCloud = true else failed = !onImportLink(url.trim())
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(tr("Paste a supported music link"), style = MaterialTheme.typography.titleLarge)
                    Text(tr("The song is imported only after the audio file passes validation. Download only audio you have permission to use."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = url, onValueChange = { url = it }, label = { Text(tr("Supported link")) },
                        placeholder = { Text("https://…") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (valid) start() }),
                        isError = url.isNotBlank() && !valid || failed,
                        supportingText = {
                            if (url.isNotBlank() && !valid) Text(tr("Use a supported music link"))
                            else if (failed) Text(tr("Could not start import. Check the link and try again."))
                            else if (soundCloud != null) Text(tr("SoundCloud: download from the official page if the artist permits it, then attach the file."))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Also find lyrics"), style = MaterialTheme.typography.titleMedium)
                            Text(tr("Download lyrics when available"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = findLyrics, onCheckedChange = { findLyrics = it; onLyricsEnabledChange(it) })
                    }
                    Button(onClick = start, enabled = valid,
                        modifier = Modifier.fillMaxWidth()) { Text(tr(if (soundCloud != null) "OPEN SOUNDCLOUD DOWNLOAD" else "DOWNLOAD AUDIO")) }
                }
                if (showSoundCloud && soundCloud != null) SoundCloudImportDialog(
                    page = soundCloud,
                    onChooseFile = { showSoundCloud = false; onPickMp3() },
                    onDismiss = { showSoundCloud = false },
                )
            }
            AddSongStep.DETAILS -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(tr("Save the song without audio"), style = MaterialTheme.typography.titleLarge)
                Text(tr("You can attach its audio file from track actions later."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, label = { Text(tr("Song or artist")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank() && !searching) { attempted = true; onSearch(query.trim()) } }),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { attempted = true; onSearch(query.trim()) },
                    enabled = query.isNotBlank() && !searching, modifier = Modifier.fillMaxWidth()) {
                    Text(tr(if (searching) "SEARCHING:" else "Find song details"))
                }
                if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(tr(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!searching && attempted && results.isEmpty() && error == null)
                    Text(tr("No songs found. Try a shorter title or artist."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!searching && results.isNotEmpty()) {
                    AddSection("SELECT A SONG")
                    results.forEachIndexed { index, result ->
                        Surface(onClick = { selectedIndex = index; step = AddSongStep.REVIEW }, modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                ArtworkImage(result.artwork, tr("Album artwork"), size = 56.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(result.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(result.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Select song"), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            AddSongStep.REVIEW -> selected?.let { song ->
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ArtworkImage(song.artwork, tr("Album artwork"), size = 152.dp)
                            Text(song.title, style = MaterialTheme.typography.titleLarge)
                            Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tr(if (song.lyrics.isBlank()) "Lyrics unavailable" else "Lyrics found"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(tr("No audio attached"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                    Text(tr("This song will appear in Library. Attach an audio file before playing it."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    error?.let { Text(tr(it), color = MaterialTheme.colorScheme.error) }
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Button(onClick = { onSaveMetadata(song) }, enabled = !saving, modifier = Modifier.fillMaxWidth()) {
                        Text(tr(if (saving) "SAVING:" else "Save details only"))
                    }
                    OutlinedButton(onClick = { step = AddSongStep.DETAILS }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text(tr("Choose another song")) }
                }
            }
        }
    }
}

@Composable
private fun AddSection(title: String) {
    Text(tr(title), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun AddOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, primary: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = if (primary) colors.primary.copy(alpha = .10f) else colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (primary) colors.primary else colors.outline.copy(alpha = .55f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = colors.primary.copy(alpha = .13f), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = colors.primary, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(tr(title), style = MaterialTheme.typography.titleMedium)
                Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.primary)
        }
    }
}
