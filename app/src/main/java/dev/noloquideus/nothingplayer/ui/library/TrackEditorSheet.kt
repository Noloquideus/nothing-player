package dev.noloquideus.nothingplayer.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import dev.noloquideus.nothingplayer.download.AudioImportUrl
import dev.noloquideus.nothingplayer.download.SoundCloudImportUrl
import dev.noloquideus.nothingplayer.ui.download.SoundCloudImportDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings
import dev.noloquideus.nothingplayer.model.personalSettings
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.withPreset
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphBuiltInPresets
import dev.noloquideus.nothingplayer.data.TrackAudioVariant
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.ui.artwork.ArtworkCropDialog
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.FullScreenOverlay
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsMatch
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.ui.player.LyricsSearchSheet
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.components.rememberGlyphDemoFrame
import dev.noloquideus.nothingplayer.ui.components.StyledProgressBar
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import kotlinx.coroutines.launch
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackEditorSheet(
    track: Track,
    audioVariants: List<TrackAudioVariant>,
    glyphPresets: List<CustomGlyphPreset>,
    globalEqualizer: EqualizerSettings,
    onDismiss: () -> Unit,
    onReplaceAudio: (Uri) -> Unit,
    onSelectAudioVariant: (Long) -> Unit,
    onDeleteAudioVariant: (Long) -> Unit,
    onChooseOnlineAudio: (sources: Set<MusicSource>, query: String) -> Unit,
    onAddAudioFromLink: (String) -> Boolean,
    downloadBusy: Boolean,
    onSave: (title: String, artist: String, lyrics: String, lyricsLrc: String, artwork: ByteArray?, personalSettings: TrackPersonalSettings) -> Unit,
) {
    var section by remember(track.uri) { mutableStateOf(TrackEditorSection.DETAILS) }
    var link by remember(track.uri) { mutableStateOf("") }
    var soundCloudPage by remember(track.uri) { mutableStateOf<String?>(null) }
    var linkFailed by remember(link) { mutableStateOf(false) }
    val sectionScrolls = remember(track.uri) { TrackEditorSection.entries.associateWith { ScrollState(0) } }
    val lyricsScroll = remember(track.uri) { ScrollState(0) }
    var title by remember(track.uri) { mutableStateOf(track.title) }
    var artist by remember(track.uri) { mutableStateOf(track.artist) }
    var audioQuery by remember(track.uri) { mutableStateOf(track.title) }
    var selectedSources by remember(track.uri) { mutableStateOf(MusicSource.entries.toSet()) }
    var lyrics by remember(track.uri) { mutableStateOf(track.lyrics) }
    var lyricsLrc by remember(track.uri) { mutableStateOf(track.lyricsLrc) }
    var editingSynced by remember(track.uri) { mutableStateOf(false) }
    var artwork by remember(track.uri) { mutableStateOf(track.artwork) }
    var glyphMode by remember(track.uri) { mutableStateOf(track.glyphMode?.let { runCatching { GlyphMode.valueOf(it) }.getOrNull() }) }
    var glyphCustomPresetId by remember(track.uri) { mutableStateOf(track.glyphCustomPresetId) }
    var glyphIntensity by remember(track.uri) { mutableStateOf(track.glyphIntensity) }
    var trackEqualizer by remember(track.uri) { mutableStateOf(track.personalSettings().equalizer) }
    var trackCrossfadeEnabled by remember(track.uri) { mutableStateOf(track.crossfadeEnabled) }
    var trackCrossfadeDuration by remember(track.uri) { mutableStateOf((track.crossfadeDurationMs ?: 4_000L).toFloat() / 1_000f) }
    var progressSegmentStyle by remember(track.uri) { mutableStateOf(track.progressSegmentStyle?.let { runCatching { ProgressSegmentStyle.valueOf(it) }.getOrNull() }) }
    var progressBarStyle by remember(track.uri) { mutableStateOf(track.progressBarStyle?.let { runCatching { ProgressBarStyle.valueOf(it) }.getOrNull() }) }
    var eqExpanded by remember(track.uri) { mutableStateOf(false) }
    var lrcStartDelay by remember(track.uri) { mutableStateOf(0f) }
    var editingLyrics by remember(track.uri) { mutableStateOf(false) }
    var pendingDeleteVariant by remember(track.uri) { mutableStateOf<Long?>(null) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }
    var candidates by remember { mutableStateOf<List<LyricsMatch>>(emptyList()) }
    var showLyricsSearch by remember { mutableStateOf(false) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var lyricsError by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val globalGlyphFlow = remember(context) { GlyphSettingsRepository(context.applicationContext).settings }
    val globalGlyph by globalGlyphFlow.collectAsStateWithLifecycle(initialValue = GlyphSettings())
    val globalProgressFlow = remember(context) { ProgressBarSettingsRepository(context.applicationContext).settings }
    val globalProgress by globalProgressFlow.collectAsStateWithLifecycle(initialValue = ProgressBarSettings())
    val lyricsLookup = remember(context) { LyricsLookupRepository(context = context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cropUri = uri
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onReplaceAudio(uri)
    }

    FullScreenOverlay(
        if (editingLyrics) tr("LYRICS") else tr("EDIT TRACK"),
        if (editingLyrics) tr("Lyrics & timing") else tr("Manage metadata, audio and playback"),
        { if (editingLyrics) editingLyrics = false else onDismiss() },
    ) {
        if (!editingLyrics) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .30f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ArtworkImage(artwork, tr("Edit artwork"),
                        modifier = Modifier.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        size = 72.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title.ifBlank { tr("Untitled track") }, style = MaterialTheme.typography.titleLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(artist.ifBlank { tr("Unknown artist") }, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(tr(if (track.isAvailable) "AUDIO READY" else "NO AUDIO ATTACHED"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (track.isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TrackEditorSection.entries.forEach { item ->
                    FilterChip(selected = section == item, onClick = { section = item }, label = { Text(tr(item.label)) })
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(if (editingLyrics) lyricsScroll else sectionScrolls.getValue(section))
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!editingLyrics) {
                when (section) {
                    TrackEditorSection.DETAILS -> EditorCard("METADATA") {
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth()) { Text(tr("CHANGE COVER")) }
                        OutlinedTextField(title, { title = it }, label = { Text(tr("Title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            artist,
                            { artist = it },
                            label = { Text(tr("Artist / create or assign artist")) },
                            supportingText = { Text(tr("Saving creates the artist automatically and links this song to it.")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedButton(onClick = { editingLyrics = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("LYRICS & TIMING   ›"))
                        }
                    }
                    TrackEditorSection.AUDIO -> {
                        EditorCard("SAVED AUDIO FILES") {
                            Text(tr("Keep alternate audio files for the same song. Select the version you want to play."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (audioVariants.isEmpty()) {
                                Text(if (track.isAvailable) tr("On this device") else tr("No audio file attached"),
                                    style = MaterialTheme.typography.bodyMedium)
                            } else audioVariants.forEach { variant ->
                                val active = variant.id == track.activeAudioVariantId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = .10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f),
                                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = .65f) else MaterialTheme.colorScheme.outline.copy(alpha = .25f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(if (active) Icons.Default.CheckCircle else Icons.Default.AudioFile, null,
                                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(variant.label, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            val duration = variant.durationMs / 1000
                                            val origin = variant.sourceUrl?.takeUnless { it.startsWith("local:") }
                                                ?.let { runCatching { Uri.parse(it).host }.getOrNull() }
                                                ?: tr("On this device")
                                            Text(origin + "  ·  " + (duration / 60) + ":" + (duration % 60).toString().padStart(2, '0'),
                                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (active) Text(tr("ACTIVE AUDIO"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (!active) TextButton(onClick = { onSelectAudioVariant(variant.id) }) { Text(tr("USE")) }
                                        IconButton(onClick = { pendingDeleteVariant = variant.id }) {
                                            Icon(Icons.Default.Delete, tr("Delete audio file"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                        EditorCard("ADD AUDIO VERSION") {
                            Text(tr("The song is imported only after the audio file passes validation. Download only audio you have permission to use."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(
                                onClick = { audioPicker.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*")) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Folder, null, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.size(8.dp))
                                Text(tr("ADD LOCAL AUDIO"))
                            }
                            val valid = remember(link) { AudioImportUrl.supports(link.trim()) }
                            val soundCloud = remember(link) { SoundCloudImportUrl.parse(link.trim()) }
                            OutlinedTextField(
                                value = link, onValueChange = { link = it },
                                label = { Text(tr("Audio link")) }, placeholder = { Text("https://…") },
                                leadingIcon = { Icon(Icons.Default.Link, null) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                isError = link.isNotBlank() && !valid || linkFailed,
                                supportingText = {
                                    Text(tr(when {
                                        linkFailed -> "Could not start import. Check the link and try again."
                                        soundCloud != null -> "SoundCloud: download from the official page if the artist permits it, then attach the file."
                                        !valid && link.isNotBlank() -> "Use a supported music link"
                                        else -> "Add a new version without removing the current file."
                                    }))
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = {
                                    if (soundCloud != null) soundCloudPage = soundCloud
                                    else {
                                        linkFailed = !onAddAudioFromLink(link.trim())
                                        if (!linkFailed) link = ""
                                    }
                                },
                                enabled = valid && !downloadBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(tr(if (soundCloud != null) "OPEN SOUNDCLOUD DOWNLOAD" else "ADD FROM LINK"))
                            }
                        }
                        EditorCard("FIND AUDIO BY SOURCE") {
                            Text(tr("Search for another version by title or artist."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MusicSourcePicker(selectedSources, onChange = { selectedSources = it })
                            OutlinedTextField(
                                value = audioQuery, onValueChange = { audioQuery = it },
                                label = { Text(tr("Song or artist")) },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                singleLine = true, modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = { onChooseOnlineAudio(selectedSources, audioQuery.trim()) },
                                enabled = audioQuery.isNotBlank() && selectedSources.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(tr("CHOOSE ONLINE FILE")) }
                        }
                    }
                    TrackEditorSection.SOUND -> {
                        EditorCard("TRACK EQUALIZER") {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = trackEqualizer == null, onClick = { trackEqualizer = null; eqExpanded = false }, label = { Text("USE GLOBAL") })
                                FilterChip(selected = trackEqualizer != null, onClick = { trackEqualizer = trackEqualizer ?: globalEqualizer; eqExpanded = true }, label = { Text("CUSTOM FOR TRACK") })
                            }
                            trackEqualizer?.let { eq ->
                                TextButton(onClick = { eqExpanded = !eqExpanded }) { Text(if (eqExpanded) tr("HIDE EQ CONTROLS") else "EDIT EQ · ${eq.preset.name}") }
                                if (eqExpanded) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(tr("Enabled"), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = eq.enabled, onCheckedChange = { trackEqualizer = eq.copy(enabled = it) })
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(tr("Parametric"), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = eq.parametric, onCheckedChange = { trackEqualizer = eq.copy(parametric = it) })
                                    }
                                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        EqualizerPreset.entries.forEach { preset ->
                                            FilterChip(selected = eq.preset == preset, onClick = {
                                                trackEqualizer = eq.withPreset(preset)
                                            }, label = { Text(preset.name) })
                                        }
                                    }
                                    eq.gains.forEachIndexed { index, gain ->
                                        Text("${listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")[index]} Hz · ${(gain * 12).toInt()} dB", style = MaterialTheme.typography.labelSmall)
                                        Slider(value = gain, onValueChange = { value ->
                                            trackEqualizer = eq.copy(preset = EqualizerPreset.CUSTOM,
                                                gains = eq.gains.toMutableList().also { it[index] = value })
                                        }, valueRange = -1f..1f)
                                    }
                                }
                            }
                        }
                        EditorCard("TRACK CROSSFADE") {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(null to tr("GLOBAL"), true to tr("ON"), false to tr("OFF")).forEach { (value, label) ->
                                    FilterChip(selected = trackCrossfadeEnabled == value, onClick = { trackCrossfadeEnabled = value }, label = { Text(label) })
                                }
                            }
                            if (trackCrossfadeEnabled == true) {
                                Text("Fade duration ${trackCrossfadeDuration.toInt()} sec", style = MaterialTheme.typography.labelMedium)
                                Slider(value = trackCrossfadeDuration, onValueChange = { trackCrossfadeDuration = it }, valueRange = 1f..12f, steps = 10)
                            }
                        }
                    }
                    TrackEditorSection.DISPLAY -> {
                        EditorCard("GLYPH OVERRIDE") {
                            Text(tr("System Glyph setting still controls whether the lights can run."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FilterChip(selected = glyphMode == null && glyphCustomPresetId == null && glyphIntensity == null,
                                onClick = { glyphMode = null; glyphCustomPresetId = null; glyphIntensity = null }, label = { Text(tr("USE GLOBAL GLYPH")) })
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlyphMode.entries.forEach { mode ->
                                    FilterChip(selected = glyphMode == mode, onClick = { glyphMode = mode; glyphCustomPresetId = null; if (glyphIntensity == null) glyphIntensity = 0.75f }, label = { Text(mode.name) })
                                }
                            }
                            val availableGlyphPresets = GlyphBuiltInPresets.forProfile(globalGlyph.phoneProfile) + glyphPresets.filter { it.supports(globalGlyph.phoneProfile) }
                            if (availableGlyphPresets.isNotEmpty()) {
                                Text(tr("MY GLYPH PRESETS"), style = MaterialTheme.typography.labelMedium)
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    availableGlyphPresets.forEach { preset ->
                                        FilterChip(selected = glyphCustomPresetId == preset.id, onClick = {
                                            glyphCustomPresetId = preset.id; glyphMode = null; if (glyphIntensity == null) glyphIntensity = 0.75f
                                        }, label = { Text(preset.name) })
                                    }
                                }
                            }
                            if (glyphMode != null || glyphCustomPresetId != null || glyphIntensity != null) {
                                Text("Intensity ${((glyphIntensity ?: 0.75f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(value = glyphIntensity ?: 0.75f, onValueChange = { glyphIntensity = it }, valueRange = 0f..1f)
                            }
                            // Resolve the inherited configuration exactly as GlyphCoordinator does.
                            val demoGlyphMode = glyphMode ?: globalGlyph.mode
                            val demoGlyphPresetId = glyphCustomPresetId ?: if (glyphMode != null) null else globalGlyph.customPresetId
                            val demoGlyphPreset = availableGlyphPresets.firstOrNull { it.id == demoGlyphPresetId }
                            Text(tr("PATTERN PREVIEW"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MatrixPreview(
                                rememberGlyphDemoFrame(demoGlyphMode, demoGlyphPreset),
                                Modifier.fillMaxWidth().height(126.dp),
                                glyphIntensity ?: globalGlyph.intensity,
                                globalGlyph.phoneProfile,
                            )
                        }
                        EditorCard("TRACK PROGRESS BAR") {
                            Text(tr("Each option is independent. GLOBAL uses the setting from Settings."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = progressSegmentStyle == null, onClick = { progressSegmentStyle = null }, label = { Text("GLOBAL SEGMENTS") })
                                ProgressSegmentStyle.entries.forEach { item ->
                                    FilterChip(selected = progressSegmentStyle == item, onClick = { progressSegmentStyle = item }, label = { Text(item.name) })
                                }
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = progressBarStyle == null, onClick = { progressBarStyle = null }, label = { Text("GLOBAL STYLE") })
                                ProgressBarStyle.entries.forEach { item ->
                                    FilterChip(selected = progressBarStyle == item, onClick = { progressBarStyle = item }, label = { Text(item.name) })
                                }
                            }
                            val effectiveStyle = progressBarStyle ?: globalProgress.barStyle
                            val effectiveSegments = progressSegmentStyle ?: globalProgress.segmentStyle
                            val previewDuration = track.durationMs.takeIf { it > 0L } ?: 198_000L
                            Text(tr("LIVE PREVIEW"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                            StyledProgressBar(
                                trackKey = "edit-preview-${track.uri}", positionMs = (previewDuration * .42f).toLong(),
                                durationMs = previewDuration, enabled = false, style = effectiveStyle, segments = effectiveSegments,
                                animatePreview = true, intensity = globalProgress.intensity, colorArgb = globalProgress.colorArgb,
                                reactionMode = globalProgress.reactionMode,
                                height = if (effectiveStyle == ProgressBarStyle.RADIAL) 120.dp else 66.dp,
                                onSeekFinished = {},
                            )
                        }
                    }
                }
            } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!editingSynced, onClick = { editingSynced = false }, label = { Text(tr("PLAIN TEXT")) })
                FilterChip(editingSynced, onClick = { editingSynced = true }, label = { Text(tr("SYNCED LRC")) })
            }
            OutlinedTextField(
                if (editingSynced) lyricsLrc else lyrics,
                { if (editingSynced) lyricsLrc = it else lyrics = it },
                label = { Text(if (editingSynced) "LRC" else tr("Plain lyrics")) },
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
            ) { Text(if (LrcParser.isLrc(lyricsLrc)) tr("REBUILD LRC TIMING") else tr("CREATE TIMED LRC FROM LINES")) }
            Text("START DELAY: ${lrcStartDelay.toInt()}s", style = MaterialTheme.typography.labelSmall)
            Slider(value = lrcStartDelay, onValueChange = { lrcStartDelay = it }, valueRange = 0f..30f, steps = 29)
            if (LrcParser.isLrc(lyricsLrc)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { lyricsLrc = LrcParser.shift(lyricsLrc, -500L) }, modifier = Modifier.weight(1f)) { Text(tr("-0.5 SEC")) }
                    TextButton(onClick = { lyricsLrc = LrcParser.shift(lyricsLrc, 500L) }, modifier = Modifier.weight(1f)) { Text(tr("+0.5 SEC")) }
                }
            }
            Text(
                tr("You can fine-tune each [mm:ss.xx] timestamp manually. LRC syncs by line; word-level sync requires word timestamps."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { showLyricsSearch = true },
                enabled = !lyricsLoading && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("FIND LRC / PLAIN ONLINE")) }
            Text(
                if (dev.noloquideus.nothingplayer.lyrics.LrcParser.isLrc(lyricsLrc)) tr("SYNCED LRC DETECTED") else tr("Plain lyrics — paste or find an LRC to sync"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
        }
        Button(
            onClick = {
                if (editingLyrics) editingLyrics = false
                else onSave(title, artist, lyrics, lyricsLrc, artwork, TrackPersonalSettings(
                    glyphMode = glyphMode?.name,
                    glyphCustomPresetId = glyphCustomPresetId,
                    glyphIntensity = glyphIntensity,
                    equalizer = trackEqualizer,
                    crossfadeEnabled = trackCrossfadeEnabled,
                    crossfadeDurationMs = if (trackCrossfadeEnabled == null) null else (trackCrossfadeDuration.toInt() * 1_000L),
                    progressSegmentStyle = progressSegmentStyle?.name,
                    progressBarStyle = progressBarStyle?.name,
                ))
            },
            enabled = title.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (editingLyrics) tr("DONE") else tr("SAVE CHANGES")) }
    }
    soundCloudPage?.let { page ->
        SoundCloudImportDialog(
            page = page,
            onChooseFile = {
                soundCloudPage = null
                audioPicker.launch(arrayOf("audio/mpeg", "audio/mp3", "audio/*"))
            },
            onDismiss = { soundCloudPage = null },
        )
    }
    pendingDeleteVariant?.let { variantId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteVariant = null },
            title = { Text(tr("DELETE AUDIO FILE?")) },
            text = { Text(tr("This removes the saved MP3 from Nothing Player. Other saved versions remain available.")) },
            confirmButton = {
                TextButton(onClick = { pendingDeleteVariant = null; onDeleteAudioVariant(variantId) }) {
                    Text(tr("DELETE"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteVariant = null }) { Text(tr("CANCEL")) } },
        )
    }
    cropUri?.let { uri ->
        ArtworkCropDialog(
            uri = uri,
            onDismiss = { cropUri = null },
            onApplied = { bytes -> artwork = bytes; cropUri = null },
        )
    }
    if (lyricsLoading && !showLyricsSearch) AlertDialog(onDismissRequest = {}, title = { Text(tr("SEARCHING LYRICS")) }, text = { CircularProgressIndicator() }, confirmButton = {})
    if (!showLyricsSearch) lyricsError?.let { error ->
        AlertDialog(onDismissRequest = { lyricsError = null }, title = { Text(tr("LYRICS")) }, text = { Text(error) }, confirmButton = { TextButton(onClick = { lyricsError = null }) { Text(tr("OK")) } })
    }
    if (showLyricsSearch) {
        LyricsSearchSheet(
            track = track.copy(title = title, artist = artist),
            matches = candidates,
            loading = lyricsLoading,
            error = lyricsError,
            onSearch = { kind, source, searchTitle, searchArtist ->
                lyricsLoading = true
                lyricsError = null
                candidates = emptyList()
                scope.launch {
                    runCatching { lyricsLookup.searchReport(searchTitle, searchArtist, kind, listOf(source), track.durationMs) }
                        .onSuccess { report ->
                            candidates = report.matches
                            val counts = report.counts.entries.joinToString { "${it.key.title}: ${it.value}" }
                            lyricsError = when {
                                report.failedSources.isNotEmpty() -> "Unavailable: " + report.failedSources.joinToString { it.title } + ". $counts"
                                candidates.isEmpty() -> "No matching lyrics. $counts"
                                else -> null
                            }
                        }
                        .onFailure { lyricsError = it.message ?: trNow("Search failed") }
                    lyricsLoading = false
                }
            },
            onApply = { kind, match ->
                if (kind == LyricsKind.SYNCED && match.lrc.isNotBlank()) lyricsLrc = match.lrc
                else if (kind == LyricsKind.PLAIN && match.plain.isNotBlank()) lyrics = match.plain
                showLyricsSearch = false
                candidates = emptyList()
            },
            onDismiss = { showLyricsSearch = false; candidates = emptyList() },
        )
    }
}

private enum class TrackEditorSection(val label: String) {
    DETAILS("Details"), AUDIO("Audio"), SOUND("Sound"), DISPLAY("Display"),
}

@Composable
private fun EditorCard(label: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .25f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
