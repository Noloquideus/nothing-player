package dev.noloquideus.nothingplayer.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.glyph.GlyphFrame
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackState
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.formatDuration
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.NothingSegmentedControl
import dev.noloquideus.nothingplayer.ui.components.NothingOutlineCard
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import kotlin.math.pow

private enum class PlayerPanel { MAIN, LYRICS, AUDIO, EQUALIZER, GLYPH }

@Composable
fun NowPlayingScreen(viewModel: PlayerViewModel, glyphViewModel: GlyphViewModel, equalizerViewModel: EqualizerViewModel, onBack: () -> Unit, onOpenGlyph: () -> Unit, onEditTrack: (Track) -> Unit) {
    val track by viewModel.currentTrack.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val frame by glyphViewModel.frame.collectAsStateWithLifecycle()
    val glyphSettings by glyphViewModel.settings.collectAsStateWithLifecycle()
    val glyphStatus by glyphViewModel.glyphStatus.collectAsStateWithLifecycle()
    val lyricsLoading by viewModel.lyricsLoading.collectAsStateWithLifecycle()
    val lyricsError by viewModel.lyricsError.collectAsStateWithLifecycle()
    val eqSettings by equalizerViewModel.settings.collectAsStateWithLifecycle()
    var panel by remember { mutableStateOf(PlayerPanel.MAIN) }
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(0f) }
    var syncedLyrics by remember(track?.uri) { mutableStateOf(true) }
    LaunchedEffect(track?.uri) { viewModel.fetchLyricsIfMissing(track) }
    BackHandler(enabled = panel != PlayerPanel.MAIN) { panel = PlayerPanel.MAIN }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 22.dp, vertical = 18.dp)) {
            PlayerHeader(if (panel == PlayerPanel.MAIN) "NOW PLAYING" else panelTitle(panel)) { if (panel == PlayerPanel.MAIN) onBack() else panel = PlayerPanel.MAIN }
            Spacer(Modifier.height(12.dp))
            when (panel) {
                PlayerPanel.MAIN -> MainContent(track, playback, glyphStatus, onOpenGlyph, Modifier.weight(1f))
                PlayerPanel.LYRICS -> LyricsContent(track, playback.positionMs, lyricsLoading, lyricsError, syncedLyrics, { syncedLyrics = it }, onEditTrack, Modifier.weight(1f))
                PlayerPanel.AUDIO -> AudioContent(speed, pitch, { speed = it; viewModel.setPlaybackSpeed(it) }, { pitch = it; viewModel.setPlaybackPitch(2f.pow(it / 12f)) }, Modifier.weight(1f))
                PlayerPanel.EQUALIZER -> EqualizerContent(eqSettings, equalizerViewModel, Modifier.weight(1f))
                PlayerPanel.GLYPH -> GlyphContent(frame, glyphSettings, glyphStatus, glyphViewModel, Modifier.weight(1f))
            }
            PlayerDock(track, playback, panel, { panel = PlayerPanel.LYRICS }, { panel = PlayerPanel.AUDIO }, { panel = PlayerPanel.GLYPH }, viewModel::previous, viewModel::next, viewModel::togglePlayPause, viewModel::cycleRepeatMode, viewModel::seekTo)
        }
    }
}

@Composable private fun PlayerHeader(title: String, onBack: () -> Unit) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }; NothingDotTitle(title, Modifier.weight(1f), compact = true); Icon(Icons.Default.MoreVert, "More") } }
private fun panelTitle(panel: PlayerPanel) = when (panel) { PlayerPanel.LYRICS -> "LYRICS"; PlayerPanel.AUDIO -> "SPEED / PITCH"; PlayerPanel.EQUALIZER -> "EQUALIZER"; PlayerPanel.GLYPH -> "GLYPH"; PlayerPanel.MAIN -> "NOW PLAYING" }

@Composable private fun MainContent(track: Track?, state: PlaybackState, status: GlyphStatus, onOpenGlyph: () -> Unit, modifier: Modifier) { Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) { Box(Modifier.fillMaxWidth().aspectRatio(1f).background(NothingSurface, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) { ArtworkImage(track?.artwork, track?.title ?: "Artwork", Modifier.fillMaxSize()) }; Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) { Column(Modifier.weight(1f)) { Text(track?.title ?: "Nothing playing", style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(track?.artist ?: "Import a track from Library", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }; Icon(Icons.Default.FavoriteBorder, "Favorite", tint = MaterialTheme.colorScheme.onSurfaceVariant) }; Spacer(Modifier.weight(1f)) } }

@Composable private fun LyricsContent(track: Track?, positionMs: Long, loading: Boolean, error: String?, synced: Boolean, onSyncedChange: (Boolean) -> Unit, onEdit: (Track) -> Unit, modifier: Modifier) {
    val value = track?.lyrics.orEmpty()
    val lrcLines = remember(value) { LrcParser.parse(value) }
    val activeLine = remember(lrcLines, positionMs) { LrcParser.lineAt(lrcLines, positionMs) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${track?.title ?: "Nothing playing"} · ${if (synced) "Synced" else "Plain text"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(Modifier.fillMaxWidth().weight(1f), color = NothingSurface, shape = RoundedCornerShape(18.dp)) {
            when {
                value.isBlank() -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text(if (loading) "Searching LRCLIB…" else error ?: "No lyrics found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    track?.let { TextButton(onClick = { onEdit(it) }) { Text("EDIT TRACK") } }
                }
                lrcLines.isEmpty() -> Text(value, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), style = MaterialTheme.typography.bodyLarge)
                else -> Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
                    NothingSegmentedControl(
                        options = listOf("SYNCED", "PLAIN TEXT"),
                        selectedIndex = if (synced) 0 else 1,
                        onSelected = { onSyncedChange(it == 0) },
                    )
                    if (!synced) {
                        Text(lrcLines.joinToString("\n") { it.text }, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        val listState = rememberLazyListState()
                        LaunchedEffect(activeLine) { if (activeLine >= 0) listState.animateScrollToItem(activeLine) }
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                            itemsIndexed(lrcLines) { index, line ->
                                val color by animateColorAsState(if (index == activeLine) NothingRed else MaterialTheme.colorScheme.onBackground, label = "lrc-line-color")
                                Text(
                                    line.text,
                                    color = color,
                                    style = if (index == activeLine) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun AudioContent(speed: Float, pitch: Float, onSpeed: (Float) -> Unit, onPitch: (Float) -> Unit, modifier: Modifier) { Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Playback controls", style = MaterialTheme.typography.titleMedium); Text("Speed ${(speed * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant); Slider(speed, onSpeed, valueRange = .5f..2f, steps = 5); Text("Pitch ${if (pitch >= 0) "+" else ""}${pitch.toInt()} semitones", color = MaterialTheme.colorScheme.onSurfaceVariant); Slider(pitch, onPitch, valueRange = -6f..6f, steps = 11); Text("Changes apply immediately to the current player.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }

@Composable private fun EqualizerContent(settings: dev.noloquideus.nothingplayer.equalizer.EqualizerSettings, viewModel: EqualizerViewModel, modifier: Modifier) { Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("PLAYER EQ", style = MaterialTheme.typography.titleMedium); Switch(settings.enabled, viewModel::setEnabled) }; EqualizerPreset.entries.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { row.forEach { preset -> FilterChip(settings.preset == preset, { viewModel.setPreset(preset) }, label = { Text(preset.name) }) } } }; settings.gains.forEachIndexed { index, gain -> Column { Text(listOf("60 Hz", "250 Hz", "1 kHz", "4 kHz", "12 kHz")[index]); Slider(gain, { viewModel.setGain(index, it) }, valueRange = -1f..1f) } } } }

@Composable private fun GlyphContent(frame: GlyphFrame, settings: GlyphSettings, status: GlyphStatus, viewModel: GlyphViewModel, modifier: Modifier) { Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { MatrixPreview(frame, Modifier.fillMaxWidth().heightIn(max = 320.dp), settings.intensity); Text("${settings.mode.name} / ${glyphStatusText(status)}", color = NothingRed); GlyphMode.entries.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { row.forEach { mode -> FilterChip(settings.mode == mode, { viewModel.setMode(mode) }, label = { Text(mode.name) }, modifier = Modifier.weight(1f)) } } }; Text("INTENSITY ${(settings.intensity * 100).toInt()}%"); Slider(settings.intensity, viewModel::setIntensity) } }

@Composable private fun PlayerDock(track: Track?, state: PlaybackState, selected: PlayerPanel, lyrics: () -> Unit, audio: () -> Unit, glyph: () -> Unit, previous: () -> Unit, next: () -> Unit, toggle: () -> Unit, repeat: () -> Unit, seek: (Long) -> Unit) { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { if (selected == PlayerPanel.LYRICS) { LyricsMiniDock(track, state, toggle, seek) } else { WaveformSeekBar(trackKey = track?.uri, positionMs = state.positionMs, durationMs = state.durationMs, enabled = track != null, onSeekFinished = seek); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall); Text(formatDuration(state.durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall) }; Row(Modifier.fillMaxWidth().padding(top = 2.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) { IconButton(onClick = { }, enabled = track != null) { Icon(Icons.Default.Shuffle, "Shuffle", tint = MaterialTheme.colorScheme.onSurfaceVariant) }; IconButton(onClick = previous, enabled = track != null) { Icon(Icons.Default.SkipPrevious, "Previous") }; IconButton(onClick = toggle, enabled = track != null, modifier = Modifier.size(58.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape)) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play", tint = MaterialTheme.colorScheme.background) }; IconButton(onClick = next, enabled = track != null) { Icon(Icons.Default.SkipNext, "Next") }; IconButton(onClick = repeat, enabled = track != null) { Icon(if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, "Repeat", tint = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else NothingRed) } } }; Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { DockButton("LYRICS", selected == PlayerPanel.LYRICS, lyrics, Modifier.weight(1f)); DockButton("GLYPH", selected == PlayerPanel.GLYPH, glyph, Modifier.weight(1f)); DockButton("AUDIO", selected == PlayerPanel.AUDIO, audio, Modifier.weight(1f)) } } }

@Composable private fun LyricsMiniDock(track: Track?, state: PlaybackState, toggle: () -> Unit, seek: (Long) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = NothingSurface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(track?.artwork, "Artwork", Modifier.size(42.dp), 42.dp)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { Text(track?.title ?: "Nothing playing", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold); Text(track?.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = toggle) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play") }
            }
            WaveformSeekBar(trackKey = track?.uri, positionMs = state.positionMs, durationMs = state.durationMs, enabled = track != null, onSeekFinished = seek)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall); Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall) }
        }
    }
}
@Composable private fun RowScope.DockButton(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) { TextButton(onClick, modifier = modifier) { NothingDotTitle(label, compact = true, color = if (selected) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun WaveformSeekBar(trackKey: String?, positionMs: Long, durationMs: Long, enabled: Boolean, onSeekFinished: (Long) -> Unit) {
    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Canvas(Modifier.fillMaxWidth().height(42.dp).pointerInput(trackKey, durationMs, enabled) { if (enabled) detectTapGestures { point -> onSeekFinished((point.x / size.width * durationMs).toLong().coerceIn(0L, durationMs)) } }) {
        val bars = 48
        val gap = size.width / bars
        repeat(bars) { index ->
            val x = index * gap + gap / 2
            val height = size.height * (0.25f + ((index * 37) % 70) / 100f * 0.65f)
            drawRoundRect(color = if (index.toFloat() / bars < progress) androidx.compose.ui.graphics.Color(0xFFFF3939) else androidx.compose.ui.graphics.Color(0xFF666666), topLeft = androidx.compose.ui.geometry.Offset(x - 2.dp.toPx(), (size.height - height) / 2), size = androidx.compose.ui.geometry.Size(4.dp.toPx(), height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        }
    }
}
private fun glyphStatusText(status: GlyphStatus): String = when (status) { GlyphStatus.Disabled -> "OFF"; GlyphStatus.Connecting -> "CONNECTING"; GlyphStatus.Ready -> "READY"; GlyphStatus.Active -> "ACTIVE"; GlyphStatus.Background -> "FOREGROUND ONLY"; GlyphStatus.UnsupportedDevice -> "UNSUPPORTED DEVICE"; GlyphStatus.UpdateRequired -> "UPDATE REQUIRED"; is GlyphStatus.Error -> status.message.uppercase() }
