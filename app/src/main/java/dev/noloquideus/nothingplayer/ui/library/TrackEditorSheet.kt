package dev.noloquideus.nothingplayer.ui.library

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.data.TrackAudioVariant
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.ui.artwork.ArtworkCropDialog
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsMatch
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.ui.player.LyricsSearchSheet
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackEditorSheet(
    track: Track,
    audioVariants: List<TrackAudioVariant>,
    onDismiss: () -> Unit,
    onReplaceAudio: (Uri) -> Unit,
    onSelectAudioVariant: (Long) -> Unit,
    onChooseOnlineAudio: (title: String, artist: String, lyrics: String, lyricsLrc: String, artwork: ByteArray?, glyphMode: String?, glyphIntensity: Float?, glyphEnabled: Boolean?, sources: Set<MusicSource>, query: String) -> Unit,
    onSave: (title: String, artist: String, lyrics: String, lyricsLrc: String, artwork: ByteArray?, glyphMode: String?, glyphIntensity: Float?, glyphEnabled: Boolean?) -> Unit,
) {
    var title by remember(track.uri) { mutableStateOf(track.title) }
    var artist by remember(track.uri) { mutableStateOf(track.artist) }
    var audioQuery by remember(track.uri) { mutableStateOf(track.title) }
    var selectedSources by remember(track.uri) { mutableStateOf(MusicSource.entries.toSet()) }
    var lyrics by remember(track.uri) { mutableStateOf(track.lyrics) }
    var lyricsLrc by remember(track.uri) { mutableStateOf(track.lyricsLrc) }
    var editingSynced by remember(track.uri) { mutableStateOf(false) }
    var artwork by remember(track.uri) { mutableStateOf(track.artwork) }
    var glyphMode by remember(track.uri) { mutableStateOf(track.glyphMode?.let { runCatching { GlyphMode.valueOf(it) }.getOrNull() }) }
    var glyphIntensity by remember(track.uri) { mutableStateOf(track.glyphIntensity ?: 0.75f) }
    var lrcStartDelay by remember(track.uri) { mutableStateOf(0f) }
    var editingLyrics by remember(track.uri) { mutableStateOf(false) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    var candidates by remember { mutableStateOf<List<LyricsMatch>>(emptyList()) }
    var showLyricsSearch by remember { mutableStateOf(false) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsError by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val lyricsLookup = remember { LyricsLookupRepository() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cropUri = uri
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onReplaceAudio(uri)
    }

    FullScreenOverlay(
        if (editingLyrics) "LYRICS" else "EDIT TRACK",
        if (editingLyrics) "Lyrics & timing" else "Changes saved locally",
        { if (editingLyrics) editingLyrics = false else onDismiss() },
    ) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!editingLyrics) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ArtworkImage(
                    artwork,
                    "Edit artwork",
                    modifier = Modifier.clickable {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    size = 104.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text("CHANGE COVER")
                    }
                    TextButton(onClick = { audioPicker.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) }) {
                        Text(if (track.isAvailable) "ADD LOCAL AUDIO" else "ATTACH AUDIO")
                    }
                }
            }
            Text("FIND AUDIO BY SOURCE", style = MaterialTheme.typography.titleMedium)
            MusicSourcePicker(selectedSources, onChange = { selectedSources = it })
            OutlinedTextField(
                value = audioQuery,
                onValueChange = { audioQuery = it },
                label = { Text("Song or artist") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onChooseOnlineAudio(title, artist, lyrics, lyricsLrc, artwork, glyphMode?.name, glyphIntensity, null, selectedSources, audioQuery.trim()) },
                enabled = title.isNotBlank() && selectedSources.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("CHOOSE ONLINE FILE") }
            Text("SAVED AUDIO FILES", style = MaterialTheme.typography.titleMedium)
            if (audioVariants.isEmpty()) {
                Text(if (track.isAvailable) "Current file · ${track.sourceUrl ?: "On this device"}" else "No audio file attached",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else audioVariants.forEach { variant ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(variant.label, style = MaterialTheme.typography.bodyMedium)
                        Text(variant.sourceUrl?.takeUnless { it.startsWith("local:") } ?: "On this device", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (variant.id == track.activeAudioVariantId) {
                        Text("PLAYING", color = MaterialTheme.colorScheme.primary)
                    } else {
                        TextButton(onClick = { onSelectAudioVariant(variant.id) }) { Text("USE") }
                    }
                }
            }
            Text("METADATA", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                artist,
                { artist = it },
                label = { Text("Artist / create or assign artist") },
                supportingText = { Text("Saving creates the artist automatically and links this song to it.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = { editingLyrics = true }, modifier = Modifier.fillMaxWidth()) {
                Text("LYRICS & TIMING   ›")
            }
            Text("GLYPH OVERRIDE", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlyphMode.entries.forEach { mode ->
                    FilterChip(selected = glyphMode == mode, onClick = { glyphMode = if (glyphMode == mode) null else mode }, label = { Text(mode.name) })
                }
            }
            Slider(value = glyphIntensity, onValueChange = { glyphIntensity = it }, valueRange = 0f..1f)
            } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!editingSynced, onClick = { editingSynced = false }, label = { Text("PLAIN TEXT") })
                FilterChip(editingSynced, onClick = { editingSynced = true }, label = { Text("SYNCED LRC") })
            }
            OutlinedTextField(
                if (editingSynced) lyricsLrc else lyrics,
                { if (editingSynced) lyricsLrc = it else lyrics = it },
                label = { Text(if (editingSynced) "LRC" else "Plain lyrics") },
                minLines = 6,
                modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
            )
            TextButton(
                onClick = {
                    val lines = if (LrcParser.isLrc(lyricsLrc)) LrcParser.parse(lyricsLrc).map { it.text } else lyrics.lines()
                        .map(String::trim).filter(String::isNotBlank)
                    if (lines.isNotEmpty()) {
                        val start = (lrcStartDelay * 1_000L).toLong().coerceAtLeast(0L)
                        val available = (track.durationMs - start).coerceAtLeast(5_000L)
                        val step = if (lines.size == 1) 0L else available / (lines.size - 1)
                        lyricsLrc = lines.mapIndexed { index, line ->
                            dev.noloquideus.nothingplayer.lyrics.LrcLine(start + index * step, line)
                        }.let(LrcParser::toLrc)
                    }
                },
                enabled = lyrics.lines().any { it.isNotBlank() } || lyricsLrc.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (LrcParser.isLrc(lyricsLrc)) "REBUILD LRC TIMING" else "CREATE TIMED LRC FROM LINES") }
            Text("START DELAY: ${lrcStartDelay.toInt()}s", style = MaterialTheme.typography.labelSmall)
            Slider(value = lrcStartDelay, onValueChange = { lrcStartDelay = it }, valueRange = 0f..30f, steps = 29)
            if (LrcParser.isLrc(lyricsLrc)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { lyricsLrc = LrcParser.shift(lyricsLrc, -500L) }, modifier = Modifier.weight(1f)) { Text("-0.5 SEC") }
                    TextButton(onClick = { lyricsLrc = LrcParser.shift(lyricsLrc, 500L) }, modifier = Modifier.weight(1f)) { Text("+0.5 SEC") }
                }
            }
            Text(
                "You can fine-tune each [mm:ss.xx] timestamp manually. LRC syncs by line; word-level sync requires word timestamps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { showLyricsSearch = true },
                enabled = !lyricsLoading && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("FIND LRC / PLAIN ONLINE") }
            Text(
                if (dev.noloquideus.nothingplayer.lyrics.LrcParser.isLrc(lyricsLrc)) "SYNCED LRC DETECTED" else "Plain lyrics — paste or find an LRC to sync",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
        }
        Button(
            onClick = {
                if (editingLyrics) editingLyrics = false
                else onSave(title, artist, lyrics, lyricsLrc, artwork, glyphMode?.name, glyphIntensity, null)
            },
            enabled = title.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (editingLyrics) "DONE" else "SAVE CHANGES") }
    }
    cropUri?.let { uri ->
        ArtworkCropDialog(
            uri = uri,
            onDismiss = { cropUri = null },
            onApplied = { bytes -> artwork = bytes; cropUri = null },
        )
    }
    if (lyricsLoading && !showLyricsSearch) AlertDialog(onDismissRequest = {}, title = { Text("SEARCHING LYRICS") }, text = { CircularProgressIndicator() }, confirmButton = {})
    lyricsError?.let { error ->
        AlertDialog(onDismissRequest = { lyricsError = null }, title = { Text("LYRICS") }, text = { Text(error) }, confirmButton = { TextButton(onClick = { lyricsError = null }) { Text("OK") } })
    }
    if (showLyricsSearch) {
        LyricsSearchSheet(
            track = track.copy(title = title, artist = artist),
            matches = candidates,
            loading = lyricsLoading,
            error = lyricsError,
            onSearch = { kind, source ->
                lyricsLoading = true
                lyricsError = null
                candidates = emptyList()
                scope.launch {
                    runCatching { lyricsLookup.search(title, artist, kind, listOf(source), track.durationMs) }
                        .onSuccess { candidates = it; if (it.isEmpty()) lyricsError = "Текст не найден" }
                        .onFailure { lyricsError = it.message ?: "Поиск не удался" }
                    lyricsLoading = false
                }
            },
            onApply = { kind, match ->
                if (kind == LyricsKind.SYNCED) lyricsLrc = match.lrc
                else lyrics = match.plain
                showLyricsSearch = false
                candidates = emptyList()
            },
            onDismiss = { showLyricsSearch = false; candidates = emptyList() },
        )
    }
}
