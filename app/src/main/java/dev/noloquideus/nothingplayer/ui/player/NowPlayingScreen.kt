package dev.noloquideus.nothingplayer.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.lyrics.LrcGenerationMethod
import dev.noloquideus.nothingplayer.lyrics.WhisperModel
import dev.noloquideus.nothingplayer.lyrics.WhisperModelDownloadState
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.personalSettings
import dev.noloquideus.nothingplayer.playback.PlaybackState
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.formatDuration
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.NothingSegmentedControl
import dev.noloquideus.nothingplayer.ui.components.NothingOutlineCard
import dev.noloquideus.nothingplayer.ui.components.WaveformSeekBar as DottedWaveformSeekBar
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import kotlin.math.pow
import kotlinx.coroutines.flow.first

private enum class PlayerPanel { MAIN, LYRICS, AUDIO, EQUALIZER, GLYPH }
private enum class LyricsSection { DISPLAY, GROQ, WHISPER }

@Composable
fun NowPlayingScreen(viewModel: PlayerViewModel, glyphViewModel: GlyphViewModel, equalizerViewModel: EqualizerViewModel, onBack: () -> Unit, onOpenGlyph: () -> Unit, onOpenAudioDna: (String) -> Unit, onEditTrack: (Track) -> Unit, openAudioOnStart: Boolean = false) {
    val track by viewModel.currentTrack.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val frame by glyphViewModel.frame.collectAsStateWithLifecycle()
    val glyphSettings by glyphViewModel.settings.collectAsStateWithLifecycle()
    val glyphStatus by glyphViewModel.glyphStatus.collectAsStateWithLifecycle()
    val lyricsLoading by viewModel.lyricsLoading.collectAsStateWithLifecycle()
    val lyricsError by viewModel.lyricsError.collectAsStateWithLifecycle()
    val groqKeyConfigured by viewModel.groqKeyConfigured.collectAsStateWithLifecycle()
    val lrcGenerationMethod by viewModel.lrcGenerationMethod.collectAsStateWithLifecycle()
    val whisperModel by viewModel.whisperModel.collectAsStateWithLifecycle()
    val whisperModelInstalled by viewModel.whisperModelInstalled.collectAsStateWithLifecycle()
    val whisperDownload by viewModel.whisperDownload.collectAsStateWithLifecycle()
    val lyricsSource by viewModel.lyricsSource.collectAsStateWithLifecycle()
    val lyricsSourceOrder by viewModel.lyricsSourceOrder.collectAsStateWithLifecycle()
    val lyricsMatches by viewModel.lyricsMatches.collectAsStateWithLifecycle()
    val eqSettings by equalizerViewModel.settings.collectAsStateWithLifecycle()
    var panel by remember { mutableStateOf(if (openAudioOnStart) PlayerPanel.AUDIO else PlayerPanel.MAIN) }
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(0f) }
    var showLyricsSources by remember { mutableStateOf(false) }
    var showLyricsSearch by remember { mutableStateOf(false) }
    var showGroqKeyDialog by remember { mutableStateOf(false) }
    var groqKeyDraft by remember { mutableStateOf("") }
    var syncedLyrics by remember(track?.uri) { mutableStateOf(true) }
    LaunchedEffect(track?.uri, track?.lyrics, track?.lyricsLrc, lyricsSource) { viewModel.fetchLyricsIfMissing(track) }
    BackHandler(enabled = panel != PlayerPanel.MAIN) { if (openAudioOnStart) onBack() else panel = PlayerPanel.MAIN }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 22.dp, vertical = if (panel == PlayerPanel.LYRICS) 8.dp else 18.dp)) {
            PlayerHeader(if (panel == PlayerPanel.MAIN) "NOW PLAYING" else panelTitle(panel), { if (panel == PlayerPanel.MAIN || openAudioOnStart) onBack() else panel = PlayerPanel.MAIN }, track?.let { { onOpenAudioDna(it.uri) } })
            playback.playbackError?.let { error ->
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        "Playback error: $error. The track was retried once; it will be skipped only if retry fails.",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(if (panel == PlayerPanel.LYRICS) 4.dp else 12.dp))
            when (panel) {
                PlayerPanel.MAIN -> MainContent(track, playback, glyphStatus, onOpenGlyph, Modifier.weight(1f))
                PlayerPanel.LYRICS -> LyricsContent(track, playback.positionMs, lyricsLoading, lyricsError, syncedLyrics, lyricsSource, lrcGenerationMethod, whisperModel, whisperModelInstalled, whisperDownload, { syncedLyrics = it }, { showLyricsSources = true }, { showLyricsSearch = true }, { viewModel.selectLrcGenerationMethod(it) }, { viewModel.selectWhisperModel(it) }, viewModel::downloadWhisperModel, viewModel::deleteWhisperModel, onEditTrack, viewModel::seekTo, { if (lrcGenerationMethod == LrcGenerationMethod.GROQ && !groqKeyConfigured) showGroqKeyDialog = true else viewModel.generateLyrics(track, lrcGenerationMethod) }, Modifier.weight(1f))
                PlayerPanel.AUDIO -> AudioContent(speed, pitch, playback, viewModel, track, onEditTrack, { speed = it; viewModel.setPlaybackSpeed(it) }, { pitch = it; viewModel.setPlaybackPitch(2f.pow(it / 12f)) }, Modifier.weight(1f))
                PlayerPanel.EQUALIZER -> EqualizerContent(track?.personalSettings()?.equalizer ?: eqSettings, equalizerViewModel, track, onEditTrack, Modifier.weight(1f))
                PlayerPanel.GLYPH -> GlyphContent(frame, glyphSettings, glyphStatus, glyphViewModel, track, onEditTrack, Modifier.weight(1f))
            }
            PlayerDock(track, playback, panel, { panel = PlayerPanel.LYRICS }, { panel = PlayerPanel.AUDIO }, { panel = PlayerPanel.GLYPH }, viewModel::previous, viewModel::next, viewModel::togglePlayPause, viewModel::cycleRepeatMode, viewModel::toggleShuffle, viewModel::seekTo)
        }
    }
    if (showLyricsSources) {
        LyricsSourceSheet(
            selected = lyricsSource,
            order = lyricsSourceOrder,
            onSelected = { viewModel.selectLyricsSource(it) },
            onOrderChanged = viewModel::setLyricsSourceOrder,
            onDismiss = { showLyricsSources = false },
        )
    }
    if (showLyricsSearch) {
        LyricsSearchSheet(
            track = track,
            matches = lyricsMatches,
            loading = lyricsLoading,
            error = lyricsError,
            onSearch = { kind, source -> viewModel.searchLyrics(track, kind, source) },
            onApply = { kind, match -> viewModel.applyLyricsMatch(track, kind, match); showLyricsSearch = false },
            onDismiss = { viewModel.clearLyricsMatches(); showLyricsSearch = false },
        )
    }
    if (showGroqKeyDialog) {
        AlertDialog(
            onDismissRequest = { showGroqKeyDialog = false },
            title = { Text("Groq BYOK") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your key stays encrypted on this phone and is sent only to Groq for transcription.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(groqKeyDraft, { groqKeyDraft = it }, singleLine = true, label = { Text("Groq API key") })
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveGroqApiKey(groqKeyDraft); showGroqKeyDialog = false; viewModel.generateLyrics(track, LrcGenerationMethod.GROQ) }) { Text("SAVE & GENERATE", color = NothingRed) }
            },
            dismissButton = { TextButton(onClick = { showGroqKeyDialog = false }) { Text("CANCEL") } },
        )
    }
}

@Composable private fun PlayerHeader(title: String, onBack: () -> Unit, onOpenAudioDna: (() -> Unit)?) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        NothingDotTitle(title, Modifier.weight(1f), compact = true)
        Box {
            IconButton(onClick = { menuOpen = true }, enabled = onOpenAudioDna != null) { Icon(Icons.Default.MoreVert, "More") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Audio DNA") }, onClick = { menuOpen = false; onOpenAudioDna?.invoke() })
            }
        }
    }
}
private fun panelTitle(panel: PlayerPanel) = when (panel) { PlayerPanel.LYRICS -> "LYRICS"; PlayerPanel.AUDIO -> "SPEED / PITCH"; PlayerPanel.EQUALIZER -> "EQUALIZER"; PlayerPanel.GLYPH -> "GLYPH"; PlayerPanel.MAIN -> "NOW PLAYING" }

@Composable private fun MainContent(track: Track?, state: PlaybackState, status: GlyphStatus, onOpenGlyph: () -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).aspectRatio(1f).background(NothingSurface, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            ArtworkImage(track?.artwork, track?.title ?: "Artwork", Modifier.fillMaxSize())
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(track?.title ?: "Nothing playing", style = MaterialTheme.typography.titleLarge.copy(fontSize = 29.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track?.artist ?: "Import a track from Library", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.FavoriteBorder, "Favorite", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable private fun LyricsContent(track: Track?, positionMs: Long, loading: Boolean, error: String?, synced: Boolean, source: LyricsSource, generationMethod: LrcGenerationMethod, whisperModel: WhisperModel, whisperModelInstalled: Boolean, whisperDownload: WhisperModelDownloadState, onSyncedChange: (Boolean) -> Unit, onSourceChange: (LyricsSource) -> Unit, onFindOnline: () -> Unit, onGenerationMethodChange: (LrcGenerationMethod) -> Unit, onWhisperModelChange: (WhisperModel) -> Unit, onDownloadWhisperModel: () -> Unit, onDeleteWhisperModel: () -> Unit, onEdit: (Track) -> Unit, onSeekToLine: (Long) -> Unit, onGenerate: () -> Unit, modifier: Modifier) {
    val value = track?.let { current -> if (synced) current.lyricsLrc.ifBlank { current.lyrics } else current.lyrics }.orEmpty()
    val lrcLines = remember(value) { LrcParser.parse(value) }
    val activeLine = remember(lrcLines, positionMs) { LrcParser.lineAt(lrcLines, positionMs) }
    var section by remember(track?.uri) { mutableStateOf(if (value.isBlank()) LyricsSection.GROQ else LyricsSection.DISPLAY) }
    LaunchedEffect(value) { if (value.isNotBlank()) section = LyricsSection.DISPLAY }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                LyricsSection.DISPLAY to "LYRICS",
                LyricsSection.GROQ to "GROQ",
                LyricsSection.WHISPER to "WHISPER.CPP",
            ).forEach { (target, label) ->
                Text(
                    label,
                    modifier = Modifier.weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (section == target) NothingRed else NothingSurfaceHigh)
                        .clickable {
                            section = target
                            when (target) {
                                LyricsSection.GROQ -> onGenerationMethodChange(LrcGenerationMethod.GROQ)
                                LyricsSection.WHISPER -> onGenerationMethodChange(LrcGenerationMethod.WHISPER_CPP)
                                LyricsSection.DISPLAY -> Unit
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when (section) {
            LyricsSection.GROQ, LyricsSection.WHISPER -> {
                val method = if (section == LyricsSection.GROQ) LrcGenerationMethod.GROQ else LrcGenerationMethod.WHISPER_CPP
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (method == LrcGenerationMethod.GROQ) "GROQ LRC" else "WHISPER.CPP LRC", style = MaterialTheme.typography.titleMedium)
                            Text("Generate synchronized lyrics separately from playback", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onSourceChange(source) }) { Text("SOURCE: ${source.title.uppercase()}", color = NothingRed) }
                    }
                    Text(method.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (method == LrcGenerationMethod.WHISPER_CPP) {
                        WhisperModelCard(whisperModel, whisperModelInstalled, whisperDownload, onWhisperModelChange, onDownloadWhisperModel, onDeleteWhisperModel)
                    }
                    OutlinedButton(onClick = onGenerate, enabled = track != null && !loading && (method != LrcGenerationMethod.WHISPER_CPP || whisperModelInstalled)) {
                        Text(if (loading) "GENERATING…" else "GENERATE LRC")
                    }
                    if (value.isBlank()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (loading) "Searching LRCLIB…" else error ?: "No lyrics found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            track?.let { TextButton(onClick = { onEdit(it) }) { Text("EDIT TRACK") } }
                        }
                    } else {
                        Text("The generated result will appear in LYRICS.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            LyricsSection.DISPLAY -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    if (lrcLines.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(true to "Synced", false to "Plain").forEach { (isSynced, label) ->
                                Text(
                                    label,
                                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                                        .background(if (synced == isSynced) NothingRed else NothingSurfaceHigh)
                                        .clickable { onSyncedChange(isSynced) }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                    TextButton(onClick = onFindOnline, enabled = track != null) { Text("FIND TEXT", color = NothingRed) }
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        value.isBlank() -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            Text(if (loading) "Searching lyrics…" else error ?: "No lyrics found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { section = LyricsSection.GROQ }) { Text("OPEN GENERATION") }
                        }
                        lrcLines.isEmpty() -> Text(value, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 24.dp), style = MaterialTheme.typography.bodyLarge)
                        !synced -> Text(lrcLines.joinToString("\n\n") { it.text }, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 24.dp), style = MaterialTheme.typography.bodyLarge)
                        else -> {
                            val listState = rememberLazyListState()
                            LaunchedEffect(activeLine) {
                                if (activeLine >= 0) {
                                    val viewportHeight = snapshotFlow { listState.layoutInfo.viewportSize.height }.first { it > 0 }
                                    listState.animateScrollToItem(activeLine, scrollOffset = -(viewportHeight / 3))
                                }
                            }
                            Box(Modifier.fillMaxSize()) {
                                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)) {
                                    itemsIndexed(lrcLines) { index, line ->
                                        val active = index == activeLine
                                        val color by animateColorAsState(if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "lrc-line-color")
                                        Text(
                                            line.text,
                                            color = color,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (active) Color(0xFFB5121D) else Color.Transparent).clickable { onSeekToLine(line.timeMs) }.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                                Box(Modifier.fillMaxWidth().height(36.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhisperModelCard(
    model: WhisperModel,
    installed: Boolean,
    download: WhisperModelDownloadState,
    onModelChange: (WhisperModel) -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    NothingOutlineCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("OFFLINE MODEL", style = MaterialTheme.typography.labelLarge, color = NothingRed)
                Text("Whisper.cpp", style = MaterialTheme.typography.titleMedium)
            }
            Text(if (installed) "READY" else "NOT INSTALLED", color = if (installed) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WhisperModel.entries.forEach { option ->
                FilterChip(
                    selected = option == model,
                    onClick = { onModelChange(option) },
                    label = { Text(option.title) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(model.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (download.running) {
            LinearProgressIndicator(progress = { download.progress / 100f }, modifier = Modifier.fillMaxWidth(), color = NothingRed)
            Text("${download.progress}% · ${formatBytes(download.downloadedBytes)} / ${formatBytes(download.totalBytes.takeIf { it > 0 } ?: model.approximateBytes)}", style = MaterialTheme.typography.labelSmall)
        }
        download.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onDownload, enabled = !installed && !download.running, modifier = Modifier.weight(1f)) {
                Text(if (download.running) "DOWNLOADING…" else "DOWNLOAD")
            }
            if (installed) OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text("DELETE") }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.0f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024f)
    else -> "$bytes B"
}

@Composable private fun AudioContent(speed: Float, pitch: Float, playback: PlaybackState, viewModel: PlayerViewModel, track: Track?, onEditTrack: (Track) -> Unit, onSpeed: (Float) -> Unit, onPitch: (Float) -> Unit, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Playback controls", style = MaterialTheme.typography.titleMedium)
        Text("Speed ${(speed * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(speed, onSpeed, valueRange = .5f..2f, steps = 5)
        Text("Pitch ${if (pitch >= 0) "+" else ""}${pitch.toInt()} semitones", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(pitch, onPitch, valueRange = -6f..6f, steps = 11)
        Text("A-B repeat", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = viewModel::setLoopStart, modifier = Modifier.weight(1f)) { Text("SET A") }
            Button(onClick = viewModel::setLoopEnd, enabled = playback.loopStartMs != null, modifier = Modifier.weight(1f)) { Text("SET B") }
            OutlinedButton(onClick = viewModel::clearLoop, modifier = Modifier.weight(1f)) { Text("CLEAR") }
        }
        Text(if (playback.loopStartMs != null && playback.loopEndMs != null) "Loop ${formatDuration(playback.loopStartMs)} → ${formatDuration(playback.loopEndMs)}" else "Select points A and B while the song is playing", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Track transition", style = MaterialTheme.typography.titleMedium)
                Text("Sequential fade (no track overlap)", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(playback.crossfadeEnabled, viewModel::setCrossfadeEnabled, enabled = !playback.crossfadeOverridden)
        }
        Text("Duration ${(playback.crossfadeDurationMs / 1000L).coerceAtLeast(1L)} sec", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider((playback.crossfadeDurationMs / 1000f).coerceIn(1f, 12f), { viewModel.setCrossfadeDuration(it.toInt()) }, valueRange = 1f..12f, steps = 10, enabled = !playback.crossfadeOverridden)
        if (playback.crossfadeOverridden && track != null) {
            Text("This song uses its own crossfade setting.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { onEditTrack(track) }) { Text("EDIT TRACK SETTINGS") }
        }
    }
}

@Composable private fun EqualizerContent(settings: dev.noloquideus.nothingplayer.equalizer.EqualizerSettings, viewModel: EqualizerViewModel, track: Track?, onEditTrack: (Track) -> Unit, modifier: Modifier) {
    val overridden = track?.eqEnabled != null
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (overridden) {
            Text("This song uses its own equalizer.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            track?.let { TextButton(onClick = { onEditTrack(it) }) { Text("EDIT TRACK SETTINGS") } }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("PLAYER EQ", style = MaterialTheme.typography.titleMedium); Switch(settings.enabled, viewModel::setEnabled, enabled = !overridden) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("PARAMETRIC", style = MaterialTheme.typography.labelLarge); Switch(settings.parametric, viewModel::setParametric, enabled = !overridden) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PREAMP ${settings.preampDb.toInt()} dB", style = MaterialTheme.typography.labelLarge)
                Slider(settings.preampDb, viewModel::setPreamp, valueRange = -12f..0f, enabled = !overridden)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIMITER", style = MaterialTheme.typography.labelSmall)
                Switch(settings.limiterEnabled, viewModel::setLimiterEnabled, enabled = !overridden)
            }
        }
        EqualizerPreset.entries.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { row.forEach { preset -> FilterChip(settings.preset == preset, { viewModel.setPreset(preset) }, label = { Text(preset.name) }, enabled = !overridden) } } }
        settings.gains.forEachIndexed { index, gain ->
            Column {
                Text("${settings.frequenciesHz.getOrElse(index) { 0f }.toInt()} Hz · ${gainToDb(gain)} dB")
                Slider(gain, { viewModel.setGain(index, it) }, valueRange = -1f..1f, enabled = !overridden)
                if (settings.parametric) {
                    Text("Q ${"%.1f".format(settings.q.getOrElse(index) { 1f })}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(settings.q.getOrElse(index) { 1f }, { viewModel.setQ(index, it) }, valueRange = 0.1f..10f, enabled = !overridden)
                }
            }
        }
    }
}

private fun gainToDb(value: Float): Int = (value * 12f).toInt()

@Composable private fun GlyphContent(frame: GlyphFrame, settings: GlyphSettings, status: GlyphStatus, viewModel: GlyphViewModel, track: Track?, onEditTrack: (Track) -> Unit, modifier: Modifier) {
    val overridden = track?.glyphMode != null || track?.glyphCustomPresetId != null || track?.glyphIntensity != null
    val mode = track?.glyphMode?.let { runCatching { GlyphMode.valueOf(it) }.getOrNull() } ?: settings.mode
    val intensity = track?.glyphIntensity ?: settings.intensity
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MatrixPreview(frame, Modifier.fillMaxWidth().heightIn(max = 320.dp), intensity)
        Text("${track?.glyphCustomPresetId?.let { "CUSTOM" } ?: mode.name} / ${glyphStatusText(status)}", color = NothingRed)
        if (overridden) {
            Text("This song uses its own Glyph preset.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            track?.let { TextButton(onClick = { onEditTrack(it) }) { Text("EDIT TRACK SETTINGS") } }
        }
        GlyphMode.entries.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { row.forEach { item -> FilterChip(!overridden && settings.mode == item, { viewModel.setMode(item) }, label = { Text(item.name) }, modifier = Modifier.weight(1f), enabled = !overridden) } } }
        Text("INTENSITY ${(intensity * 100).toInt()}%")
        Slider(intensity, viewModel::setIntensity, enabled = !overridden)
    }
}

@Composable
private fun PlayerDock(track: Track?, state: PlaybackState, selected: PlayerPanel, lyrics: () -> Unit, audio: () -> Unit, glyph: () -> Unit, previous: () -> Unit, next: () -> Unit, toggle: () -> Unit, repeat: () -> Unit, shuffle: () -> Unit, seek: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
            DockButton("LYRICS", selected == PlayerPanel.LYRICS, lyrics, Modifier.weight(1f))
            DockButton("GLYPH", selected == PlayerPanel.GLYPH, glyph, Modifier.weight(1f))
            DockButton("AUDIO", selected == PlayerPanel.AUDIO, audio, Modifier.weight(1f))
        }
        if (selected == PlayerPanel.LYRICS) {
            LyricsMiniDock(track, state, previous, next, toggle, seek)
        } else {
            WaveformSeekBar(trackKey = track?.uri, positionMs = state.positionMs, durationMs = state.durationMs, enabled = track != null, onSeekFinished = seek)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall)
                Text(formatDuration(state.durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                IconButton(onClick = shuffle, enabled = track != null) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (state.shuffleEnabled) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = previous, enabled = track != null) { Icon(Icons.Default.SkipPrevious, "Previous") }
                IconButton(onClick = toggle, enabled = track != null, modifier = Modifier.size(58.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape)) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play", tint = MaterialTheme.colorScheme.background) }
                IconButton(onClick = next, enabled = track != null) { Icon(Icons.Default.SkipNext, "Next") }
                IconButton(onClick = repeat, enabled = track != null) { Icon(if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, "Repeat", tint = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else NothingRed) }
            }
        }
    }
}

@Composable private fun LyricsMiniDock(track: Track?, state: PlaybackState, previous: () -> Unit, next: () -> Unit, toggle: () -> Unit, seek: (Long) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = NothingSurface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(track?.artwork, "Artwork", Modifier.size(30.dp), 30.dp)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) { Text(track?.title ?: "Nothing playing", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold); Text(track?.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = previous, enabled = track != null, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.SkipPrevious, "Previous") }
                IconButton(onClick = toggle, enabled = track != null, modifier = Modifier.size(38.dp)) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play") }
                IconButton(onClick = next, enabled = track != null, modifier = Modifier.size(34.dp)) { Icon(Icons.Default.SkipNext, "Next") }
            }
            DottedWaveformSeekBar(trackKey = track?.uri, positionMs = state.positionMs, durationMs = state.durationMs, enabled = track != null, height = 20.dp, showBackground = false, showMarker = false, onSeekFinished = seek)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall); Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall) }
        }
    }
}
@Composable
private fun RowScope.DockButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(38.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) NothingSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        NothingDotTitle(label, Modifier.fillMaxWidth(), compact = true, color = if (selected) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun WaveformSeekBar(trackKey: String?, positionMs: Long, durationMs: Long, enabled: Boolean, onSeekFinished: (Long) -> Unit) {
    DottedWaveformSeekBar(
        trackKey = trackKey,
        positionMs = positionMs,
        durationMs = durationMs,
        enabled = enabled,
        height = 42.dp,
        showBackground = false,
        showMarker = false,
        onSeekFinished = onSeekFinished,
    )
}
private fun glyphStatusText(status: GlyphStatus): String = when (status) { GlyphStatus.Disabled -> "STANDBY"; GlyphStatus.Connecting -> "CONNECTING"; GlyphStatus.Ready -> "READY"; GlyphStatus.Active -> "ACTIVE"; GlyphStatus.Background -> "FOREGROUND ONLY"; GlyphStatus.SystemDisabled -> "SYSTEM GLYPHS OFF"; GlyphStatus.UnsupportedDevice -> "UNSUPPORTED DEVICE"; GlyphStatus.UpdateRequired -> "UPDATE REQUIRED"; is GlyphStatus.Error -> status.message.uppercase() }
