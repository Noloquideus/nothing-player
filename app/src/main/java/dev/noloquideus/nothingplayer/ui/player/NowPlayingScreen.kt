package dev.noloquideus.nothingplayer.ui.player

import dev.noloquideus.nothingplayer.ui.theme.DesignHeader
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.readableOn
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.motion.MotionSwitch as Switch
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import dev.noloquideus.nothingplayer.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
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
import dev.noloquideus.nothingplayer.playback.PlaybackFailure
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.LiveCover
import dev.noloquideus.nothingplayer.ui.components.ProgressVisualFrame
import dev.noloquideus.nothingplayer.ui.components.rememberProgressVisual
import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import androidx.compose.runtime.State
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import kotlinx.coroutines.flow.StateFlow
import dev.noloquideus.nothingplayer.ui.components.formatDuration
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingLabel
import dev.noloquideus.nothingplayer.ui.components.NothingSegmentedControl
import dev.noloquideus.nothingplayer.ui.components.NothingOutlineCard
import dev.noloquideus.nothingplayer.ui.components.WaveformSeekBar as DottedWaveformSeekBar
import dev.noloquideus.nothingplayer.ui.components.StyledProgressBar
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressSegmentStyle
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private enum class PlayerPanel { MAIN, LYRICS, AUDIO, EQUALIZER, GLYPH }
@Composable
fun NowPlayingScreen(viewModel: PlayerViewModel, glyphViewModel: GlyphViewModel, equalizerViewModel: EqualizerViewModel, onBack: () -> Unit, onOpenGlyph: () -> Unit, onOpenAudioDna: (String) -> Unit, onOpenQueueBuilder: () -> Unit = {}, onEditTrack: (Track) -> Unit, progressBarSettings: ProgressBarSettingsRepository, openAudioOnStart: Boolean = false, sharedArtworkModifier: Modifier = Modifier, sharedTitleModifier: Modifier = Modifier, openLyricsRequest: Boolean = false, onLyricsOpened: () -> Unit = {}) {
    val track by viewModel.currentTrack.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val frame by glyphViewModel.frame.collectAsStateWithLifecycle()
    val analysis = glyphViewModel.analysis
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
    val globalProgress by progressBarSettings.settings.collectAsStateWithLifecycle(initialValue = dev.noloquideus.nothingplayer.progress.ProgressBarSettings())
    var panel by remember { mutableStateOf(if (openAudioOnStart) PlayerPanel.AUDIO else PlayerPanel.MAIN) }
    LaunchedEffect(openLyricsRequest) {
        if (openLyricsRequest) {
            panel = PlayerPanel.LYRICS
            onLyricsOpened()
        }
    }
    val effectiveProgress = globalProgress.copy(
        barStyle = track?.progressBarStyle?.let { runCatching { ProgressBarStyle.valueOf(it) }.getOrNull() } ?: globalProgress.barStyle,
        segmentStyle = track?.progressSegmentStyle?.let { runCatching { ProgressSegmentStyle.valueOf(it) }.getOrNull() } ?: globalProgress.segmentStyle,
    )
    val visualFrame = rememberProgressVisual(track?.uri, effectiveProgress.barStyle, effectiveProgress.reactionMode,
        playback.isPlaying && !openAudioOnStart && panel != PlayerPanel.LYRICS, analysis)
    // PlaybackState is the source of truth. Do not keep a second local copy:
    // the screen can be recreated while the Media3 player keeps running.
    val speed = playback.speed
    val pitch = (12f * log2(playback.pitch.coerceAtLeast(.0001f))).coerceIn(-6f, 6f)
    var showLyricsSources by remember { mutableStateOf(false) }
    var showLyricsSearch by remember { mutableStateOf(false) }
    var showGroqKeyDialog by remember { mutableStateOf(false) }
    var showHiResInfo by remember { mutableStateOf(false) }
    var showQueueMenu by remember { mutableStateOf(false) }
    var groqKeyDraft by remember { mutableStateOf("") }
    var syncedLyrics by remember(track?.uri) { mutableStateOf(true) }
    LaunchedEffect(track?.uri, track?.lyrics, track?.lyricsLrc, lyricsSource) { viewModel.fetchLyricsIfMissing(track) }
    BackHandler(enabled = panel != PlayerPanel.MAIN) { if (openAudioOnStart) onBack() else panel = PlayerPanel.MAIN }
    val motion = LocalMotionSettings.current
    val isFullPlayer = !openAudioOnStart && panel == PlayerPanel.MAIN
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val dismissDistance = with(density) { 104.dp.toPx() }
    val dismissVelocity = with(density) { 640.dp.toPx() }
    val flingDistance = with(density) { 24.dp.toPx() }
    val verticalDrag = rememberDraggableState { delta ->
        dragOffset = (dragOffset + delta).coerceAtLeast(0f)
    }
    val dragModifier = Modifier.draggable(
        state = verticalDrag,
        orientation = Orientation.Vertical,
        enabled = isFullPlayer,
        onDragStopped = { velocity ->
            if (dragOffset >= dismissDistance ||
                (dragOffset >= flingDistance && velocity >= dismissVelocity)
            ) {
                onBack()
            } else if (motion.enabled(MotionEffect.PLAYER_DRAG) && dragOffset > 0) {
                animate(dragOffset, 0f, animationSpec = motion.tween(MotionEffect.PLAYER_DRAG)) { value, _ ->
                    dragOffset = value
                }
            } else {
                dragOffset = 0f
            }
        },
    )
    val animatesControls = !openAudioOnStart && motion.enabled(MotionEffect.PLAYER_CONTROLS)
    var revealControls by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealControls = true }
    val controlsAlpha by animateFloatAsState(
        targetValue = if (revealControls || !animatesControls) 1f else 0f,
        animationSpec = motion.tween(MotionEffect.PLAYER_CONTROLS),
        label = "player controls reveal",
    )
    LaunchedEffect(isFullPlayer) { if (!isFullPlayer) dragOffset = 0f }
    Surface(
        Modifier.fillMaxSize().graphicsLayer { translationY = dragOffset },
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = if (panel == PlayerPanel.MAIN) 14.dp else 22.dp, vertical = if (panel == PlayerPanel.LYRICS) 8.dp else 18.dp)) {
            PlayerHeader(
                if (panel == PlayerPanel.MAIN) LocalDesignState.current.active.headerTitle(DesignHeader.PLAYER, "") else panelTitle(panel),
                { if (panel == PlayerPanel.MAIN || openAudioOnStart) onBack() else panel = PlayerPanel.MAIN },
                showInfo = panel == PlayerPanel.MAIN,
                onInfo = { showHiResInfo = true },
            )
            playback.playbackError?.let { error ->
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        stringResource(when (error) {
                            PlaybackFailure.SOURCE_UNAVAILABLE -> R.string.playback_source_unavailable
                            PlaybackFailure.UNSUPPORTED_AUDIO -> R.string.playback_unsupported_audio
                            PlaybackFailure.TRACK_SKIPPED -> R.string.playback_track_skipped
                            PlaybackFailure.UNKNOWN -> R.string.playback_unknown_error
                        }),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(if (panel == PlayerPanel.LYRICS) 4.dp else 12.dp))
            when (panel) {
                PlayerPanel.MAIN -> MainContent(track, effectiveProgress.barStyle == ProgressBarStyle.RADIAL, Modifier.weight(1f).then(dragModifier), sharedArtworkModifier, sharedTitleModifier, analysis, playback.isPlaying, effectiveProgress, visualFrame)
                PlayerPanel.LYRICS -> LyricsContent(
                    track = track,
                    positionMs = playback.positionMs,
                    loading = lyricsLoading,
                    error = lyricsError,
                    synced = syncedLyrics,
                    source = lyricsSource,
                    generationMethod = lrcGenerationMethod,
                    whisperModel = whisperModel,
                    whisperModelInstalled = whisperModelInstalled,
                    whisperDownload = whisperDownload,
                    onSyncedChange = { syncedLyrics = it },
                    onSourceChange = {},
                    onFindOnline = {},
                    onGenerationMethodChange = {},
                    onWhisperModelChange = {},
                    onDownloadWhisperModel = {},
                    onDeleteWhisperModel = {},
                    onEdit = onEditTrack,
                    onSeekToLine = viewModel::seekTo,
                    onGenerate = {},
                    modifier = Modifier.weight(1f),
                )
                PlayerPanel.AUDIO -> AudioContent(speed, pitch, viewModel::setPlaybackSpeed, { viewModel.setPlaybackPitch(2f.pow(it / 12f)) }, Modifier.weight(1f))
                PlayerPanel.EQUALIZER -> EqualizerContent(track?.personalSettings()?.equalizer ?: eqSettings, equalizerViewModel, track, onEditTrack, Modifier.weight(1f))
                PlayerPanel.GLYPH -> GlyphContent(frame, glyphSettings, glyphStatus, glyphViewModel, track, onEditTrack, Modifier.weight(1f))
            }
            // Speed & pitch is a standalone Studio screen. It reuses the audio
            // controls from Now Playing, but must not render Now Playing's dock
            // underneath it.
            if (!openAudioOnStart) {
                Box(Modifier.graphicsLayer { alpha = controlsAlpha }) {
                    PlayerDock(track, playback, analysis, panel, effectiveProgress, visualFrame, { panel = PlayerPanel.LYRICS }, { panel = PlayerPanel.AUDIO }, { panel = PlayerPanel.GLYPH }, { track?.let { onOpenAudioDna(it.uri) } }, { showQueueMenu = true }, viewModel::previous, viewModel::next, viewModel::togglePlayPause, viewModel::cycleRepeatMode, viewModel::toggleShuffle, viewModel::seekTo)
                }
            }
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
            onSearch = { kind, source, title, artist -> viewModel.searchLyrics(track, kind, source, title, artist) },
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
                    Text(tr("Your key stays encrypted on this phone and is sent only to Groq for transcription."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(groqKeyDraft, { groqKeyDraft = it }, singleLine = true, label = { Text(tr("Groq API key")) })
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveGroqApiKey(groqKeyDraft); showGroqKeyDialog = false; viewModel.generateLyrics(track, LrcGenerationMethod.GROQ) }) { Text(tr("SAVE & GENERATE"), color = NothingRed) }
            },
            dismissButton = { TextButton(onClick = { showGroqKeyDialog = false }) { Text(tr("CANCEL")) } },
        )
    }
    if (showHiResInfo) {
        AlertDialog(
            onDismissRequest = { showHiResInfo = false },
            title = { Text(tr("HI-RES AUDIO")) },
            text = { HiResAudioCard(track, track?.eqEnabled ?: eqSettings.enabled) },
            confirmButton = {
                TextButton(onClick = { showHiResInfo = false }) { Text(tr("CLOSE"), color = NothingRed) }
            },
        )
    }
    if (showQueueMenu) {
        QueueAndSettingsSheet(
            randomEnabled = playback.shuffleEnabled,
            onRandom = { showQueueMenu = false; viewModel.startRandomQueue() },
            onDiscovery = { showQueueMenu = false; viewModel.startDiscoveryQueue() },
            onDna = { showQueueMenu = false; viewModel.startDnaQueue() },
            onHarmony = { showQueueMenu = false; viewModel.startHarmonyQueue() },
            onOpenQueueBuilder = { showQueueMenu = false; onOpenQueueBuilder() },
            onEditTrack = { showQueueMenu = false; track?.let(onEditTrack) },
            onDismiss = { showQueueMenu = false },
        )
    }
}

@Composable private fun PlayerHeader(title: String, onBack: () -> Unit, showInfo: Boolean = false, onInfo: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        if (showInfo) IconButton(onClick = onInfo) { Icon(Icons.Default.Info, tr("Audio information")) }
        if (title.isNotBlank()) Text(title, color = NothingWhite, style = MaterialTheme.typography.titleLarge)
    }
}
private fun panelTitle(panel: PlayerPanel) = when (panel) { PlayerPanel.LYRICS -> trNow("LYRICS"); PlayerPanel.AUDIO -> trNow("SPEED / PITCH"); PlayerPanel.EQUALIZER -> trNow("EQUALIZER"); PlayerPanel.GLYPH -> "GLYPH"; PlayerPanel.MAIN -> trNow("NOW PLAYING") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueAndSettingsSheet(
    randomEnabled: Boolean,
    onRandom: () -> Unit,
    onDiscovery: () -> Unit,
    onDna: () -> Unit,
    onHarmony: () -> Unit,
    onOpenQueueBuilder: () -> Unit,
    onEditTrack: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("QUEUE"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            QueueMenuAction(Icons.Default.QueueMusic, tr("Queue builder"), tr("Create and edit playback queues"), onOpenQueueBuilder, false)
            QueueMenuAction(Icons.Default.Shuffle, if (randomEnabled) tr("Random · ON") else tr("Random"), tr("Shuffle order"), onRandom, randomEnabled)
            QueueMenuAction(Icons.Default.Explore, tr("Discovery"), tr("Tracks with the fewest plays"), onDiscovery, false)
            QueueMenuAction(Icons.Default.GraphicEq, tr("DNA queue"), tr("Queue by acoustic similarity"), onDna, false)
            QueueMenuAction(Icons.Default.MusicNote, tr("Harmony"), tr("Popular tracks in compatible keys"), onHarmony, false)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = .7f))
            QueueMenuAction(Icons.Default.Edit, tr("Edit track"), tr("Current track settings"), onEditTrack, false)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun QueueMenuAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit, selected: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) NothingRed else NothingSurface), contentAlignment = Alignment.Center) {
            Icon(icon, tr(title), tint = if (selected) readableOn(NothingRed) else NothingWhite, modifier = Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(tr(title), style = MaterialTheme.typography.titleMedium)
            Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) Icon(Icons.Default.Check, tr("Selected"), tint = NothingRed)
    }
}

@Composable
private fun MainContent(
    track: Track?,
    radialProgress: Boolean,
    modifier: Modifier,
    sharedArtworkModifier: Modifier,
    sharedTitleModifier: Modifier,
    analysis: StateFlow<AudioAnalysisFrame>,
    playing: Boolean,
    progress: ProgressBarSettings,
    visualFrame: State<ProgressVisualFrame>,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (radialProgress) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerCover(track, Modifier.weight(.62f).then(sharedArtworkModifier).aspectRatio(1f), analysis, playing, progress, visualFrame)
                PlayerTrackMetadata(
                    track, Modifier.weight(1f).padding(start = 16.dp).then(sharedTitleModifier), compact = true,
                )
            }
        } else {
            PlayerCover(track, Modifier.fillMaxWidth().padding(horizontal = 10.dp).then(sharedArtworkModifier).aspectRatio(1f), analysis, playing, progress, visualFrame)
            PlayerTrackMetadata(track, Modifier.fillMaxWidth().then(sharedTitleModifier), compact = false)
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun PlayerCover(track: Track?, modifier: Modifier, analysis: StateFlow<AudioAnalysisFrame>, playing: Boolean, progress: ProgressBarSettings, visualFrame: State<ProgressVisualFrame>) {
    val motion = LocalMotionSettings.current
    val title = track?.title ?: tr("Artwork")
    val cover = track?.artwork
    LiveCover(analysis, playing && track != null, modifier.clip(RoundedCornerShape(18.dp)).background(NothingSurface), progress, visualFrame) {
        if (motion.enabled(MotionEffect.ARTWORK) && motion.animatedArtwork) {
            Crossfade(cover, modifier = Modifier.fillMaxSize(), animationSpec = motion.tween(MotionEffect.ARTWORK), label = "player artwork") {
                ArtworkImage(it, title, Modifier.fillMaxSize())
            }
        } else {
            ArtworkImage(cover, title, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PlayerTrackMetadata(track: Track?, modifier: Modifier, compact: Boolean) {
    val motion = LocalMotionSettings.current
    val metadata = (track?.title ?: tr("Nothing playing")) to
        (track?.artist ?: tr("Import a track from Library"))
    val content: @Composable (Pair<String, String>) -> Unit = { (title, artist) ->
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 0.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = if (compact) 24.sp else 29.sp), maxLines = if (compact) 2 else 1, overflow = TextOverflow.Ellipsis)
            Text(artist, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (compact) 2 else 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (motion.enabled(MotionEffect.TRACK_METADATA)) {
        Crossfade(metadata, modifier, animationSpec = motion.tween(MotionEffect.TRACK_METADATA), label = "player track metadata", content = content)
    } else {
        Box(modifier) { content(metadata) }
    }
}

private data class AudioTechnicalInfo(
    val format: String = "—",
    val bitrate: String = "—",
    val sampleRate: String = "—",
    val bitDepth: String = "—",
)

@Composable
private fun HiResAudioCard(track: Track?, dspEnabled: Boolean) {
    val context = LocalContext.current
    var info by remember(track?.uri) { mutableStateOf(AudioTechnicalInfo()) }
    var output by remember { mutableStateOf(trNow("System output")) }

    LaunchedEffect(track?.uri, track?.localFilePath) {
        info = if (track == null) AudioTechnicalInfo() else withContext(Dispatchers.IO) {
            inspectAudio(context, track)
        }
    }
    LaunchedEffect(Unit) {
        output = withContext(Dispatchers.Default) {
            val audioManager = context.getSystemService(AudioManager::class.java)
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.firstOrNull { it.isSink }
                ?.let(::audioOutputName)
                ?: trNow("System output")
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = NothingSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("HI-RES AUDIO"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(tr("Original format preserved"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (dspEnabled) tr("DSP ACTIVE") else tr("DSP BYPASS"), style = MaterialTheme.typography.labelSmall, color = if (dspEnabled) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioInfoCell(tr("FORMAT"), info.format, Modifier.weight(1f))
                AudioInfoCell(tr("BITRATE"), info.bitrate, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioInfoCell(tr("SAMPLE RATE"), info.sampleRate, Modifier.weight(1f))
                AudioInfoCell(tr("BIT DEPTH"), info.bitDepth, Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VolumeUp, null, modifier = Modifier.size(18.dp), tint = NothingWhite)
                Spacer(Modifier.width(8.dp))
                Text("OUTPUT  $output", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AudioInfoCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun inspectAudio(context: android.content.Context, track: Track): AudioTechnicalInfo {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(context, dev.noloquideus.nothingplayer.data.audioLocationUri(track.uri, track.localFilePath), null)
        val format = (0 until extractor.trackCount).asSequence()
            .map(extractor::getTrackFormat)
            .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            ?: return AudioTechnicalInfo(format = fileExtension(track))
        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
        val sampleRate = format.getIntegerOrNull(MediaFormat.KEY_SAMPLE_RATE)
        val bitrate = format.getIntegerOrNull(MediaFormat.KEY_BIT_RATE)
        val depth = format.getIntegerOrNull(MediaFormat.KEY_PCM_ENCODING)?.let(::pcmBitDepth)
        AudioTechnicalInfo(
            format = audioFormatName(mime, track),
            bitrate = bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" } ?: "—",
            sampleRate = sampleRate?.takeIf { it > 0 }?.let { "${(it / 1000f).removeTrailingZero()} kHz" } ?: "—",
            bitDepth = depth?.let { "$it-bit" } ?: "—",
        )
    } catch (_: Exception) {
        AudioTechnicalInfo(format = fileExtension(track))
    } finally {
        extractor.release()
    }
}

private fun MediaFormat.getIntegerOrNull(key: String): Int? = if (containsKey(key)) getInteger(key) else null
private fun pcmBitDepth(encoding: Int): Int? = when (encoding) {
    android.media.AudioFormat.ENCODING_PCM_8BIT -> 8
    android.media.AudioFormat.ENCODING_PCM_16BIT -> 16
    android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
    android.media.AudioFormat.ENCODING_PCM_32BIT, android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
    else -> null
}
private fun audioFormatName(mime: String, track: Track): String = when {
    mime.contains("flac", true) -> "FLAC"
    mime.contains("wav", true) || mime.contains("wave", true) -> "WAV"
    mime.contains("alac", true) -> "ALAC"
    mime.contains("opus", true) -> "OPUS"
    mime.contains("aac", true) -> "AAC"
    else -> fileExtension(track)
}
private fun fileExtension(track: Track): String = (track.localFilePath ?: track.uri).substringAfterLast('.', trNow("AUDIO")).uppercase()
private fun Float.removeTrailingZero(): String = if (this % 1f == 0f) toInt().toString() else "%.1f".format(this)
private fun audioOutputName(device: AudioDeviceInfo): String = when (device.type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> trNow("Phone speaker")
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> trNow("Earpiece")
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> trNow("Wired headphones")
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET -> trNow("Bluetooth")
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> trNow("USB audio")
    else -> device.productName?.toString()?.takeIf(String::isNotBlank) ?: trNow("System output")
}

@Composable private fun AudioContent(speed: Float, pitch: Float, onSpeed: (Float) -> Unit, onPitch: (Float) -> Unit, modifier: Modifier) {
    var pitchLock by rememberSaveable { mutableStateOf(true) }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpeedControlCard(speed, onSpeed)
        PitchControlCard(pitch, onPitch)
        Surface(Modifier.fillMaxWidth(), color = NothingSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Playback presets"), color = NothingWhite, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(tr("Original") to (1f to 0f), tr("Slowed") to (.85f to -2f), tr("Nightcore") to (1.25f to 4f), tr("Practice") to (.75f to 0f)).forEach { (name, values) ->
                        Surface(
                            onClick = { onSpeed(values.first); onPitch(values.second) },
                            modifier = Modifier.weight(1f),
                            color = if (kotlin.math.abs(speed - values.first) < .01f && kotlin.math.abs(pitch - values.second) < .1f) NothingRed else NothingSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(name, Modifier.padding(vertical = 9.dp), color = if (kotlin.math.abs(speed - values.first) < .01f && kotlin.math.abs(pitch - values.second) < .1f) readableOn(NothingRed) else NothingWhite, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(tr("Pitch lock"), color = NothingWhite, fontWeight = FontWeight.SemiBold)
                        Text(tr("Keep the musical key while changing speed"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = pitchLock, onCheckedChange = { pitchLock = it })
                }
            }
        }
    }
}

@Composable
private fun SpeedControlCard(speed: Float, onSpeed: (Float) -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        color = NothingSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f)),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text(tr("Speed"), color = NothingWhite, fontWeight = FontWeight.SemiBold)
                    Text(tr("Playback rate"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                Text("${"%.2f".format(speed)}x", color = NothingRed, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            SpeedGauge(speed, Modifier.fillMaxWidth().height(132.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundAdjustButton("−", enabled = speed > .5f) { onSpeed((speed - .05f).coerceAtLeast(.5f)) }
                Slider(
                    value = speed,
                    onValueChange = onSpeed,
                    valueRange = .5f..2f,
                    modifier = Modifier.weight(1f),
                )
                RoundAdjustButton("+", enabled = speed < 2f) { onSpeed((speed + .05f).coerceAtMost(2f)) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0.5x", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text("2.0x", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun PitchControlCard(pitch: Float, onPitch: (Float) -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        color = NothingSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f)),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text(tr("Pitch"), color = NothingWhite, fontWeight = FontWeight.SemiBold)
                    Text(tr("Semitones"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                Text("${if (pitch > 0) "+" else ""}${"%.1f".format(pitch)} st", color = NothingRed, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Slider(value = pitch, onValueChange = onPitch, valueRange = -6f..6f, steps = 11)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("−6 st"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text(tr("Original"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text(tr("+6 st"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun RoundAdjustButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(32.dp),
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) .75f else .3f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = if (enabled) NothingWhite else NothingGray, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SpeedGauge(speed: Float, modifier: Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height * .83f)
        val radius = minOf(size.width * .42f, size.height * .76f)
        val startAngle = 200f
        val sweep = 140f
        val progress = ((speed - .5f) / 1.5f).coerceIn(0f, 1f)
        val tickCount = 21
        repeat(tickCount) { index ->
            val angle = (startAngle + sweep * index / (tickCount - 1)) * PI.toFloat() / 180f
            val outer = Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius)
            val innerRadius = if (index % 5 == 0) radius - 12.dp.toPx() else radius - 7.dp.toPx()
            val inner = Offset(center.x + cos(angle) * innerRadius, center.y + sin(angle) * innerRadius)
            drawLine(
                color = if (index.toFloat() / (tickCount - 1) <= progress) NothingRed else Color(0xFF444444),
                start = inner,
                end = outer,
                strokeWidth = if (index % 5 == 0) 2.dp.toPx() else 1.dp.toPx(),
            )
        }
        val needleAngle = (startAngle + sweep * progress) * PI.toFloat() / 180f
        val needleEnd = Offset(center.x + cos(needleAngle) * (radius - 20.dp.toPx()), center.y + sin(needleAngle) * (radius - 20.dp.toPx()))
        drawLine(NothingRed, center, needleEnd, strokeWidth = 2.dp.toPx())
        drawCircle(NothingRed, 5.dp.toPx(), center)
    }
}

@Composable private fun EqualizerContent(settings: dev.noloquideus.nothingplayer.equalizer.EqualizerSettings, viewModel: EqualizerViewModel, track: Track?, onEditTrack: (Track) -> Unit, modifier: Modifier) {
    val overridden = track?.eqEnabled != null
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (overridden) {
            Text(tr("This song uses its own equalizer."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            track?.let { TextButton(onClick = { onEditTrack(it) }) { Text(tr("EDIT TRACK SETTINGS")) } }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(tr("PLAYER EQ"), style = MaterialTheme.typography.titleMedium); Switch(settings.enabled, viewModel::setEnabled, enabled = !overridden) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(tr("PARAMETRIC"), style = MaterialTheme.typography.labelLarge); Switch(settings.parametric, viewModel::setParametric, enabled = !overridden) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PREAMP ${settings.preampDb.toInt()} dB", style = MaterialTheme.typography.labelLarge)
                Slider(settings.preampDb, viewModel::setPreamp, valueRange = -12f..0f, enabled = !overridden)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("LIMITER"), style = MaterialTheme.typography.labelSmall)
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
        MatrixPreview(frame, Modifier.fillMaxWidth().heightIn(max = 320.dp), intensity, settings.phoneProfile)
        Text("${track?.glyphCustomPresetId?.let { "CUSTOM" } ?: mode.name} / ${glyphStatusText(status)}", color = NothingRed)
        if (overridden) {
            Text(tr("This song uses its own Glyph preset."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            track?.let { TextButton(onClick = { onEditTrack(it) }) { Text(tr("EDIT TRACK SETTINGS")) } }
        }
        GlyphMode.entries.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { row.forEach { item -> FilterChip(!overridden && settings.mode == item, { viewModel.setMode(item) }, label = { Text(item.name) }, modifier = Modifier.weight(1f), enabled = !overridden) } } }
        Text("INTENSITY ${(intensity * 100).toInt()}%")
        Slider(intensity, viewModel::setIntensity, enabled = !overridden)
    }
}

@Composable
private fun PlayerDock(track: Track?, state: PlaybackState, analysis: kotlinx.coroutines.flow.StateFlow<dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame>, selected: PlayerPanel, globalProgress: ProgressBarSettings, visualFrame: State<ProgressVisualFrame>, lyrics: () -> Unit, audio: () -> Unit, glyph: () -> Unit, audioDna: () -> Unit, more: () -> Unit, previous: () -> Unit, next: () -> Unit, toggle: () -> Unit, repeat: () -> Unit, shuffle: () -> Unit, seek: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (selected == PlayerPanel.LYRICS) {
            LyricsMiniDock(track, state, previous, next, toggle, seek)
        } else {
            val effectiveStyle = globalProgress.barStyle
            val effectiveSegments = globalProgress.segmentStyle
            Box(
                Modifier.fillMaxWidth().height(if (effectiveStyle == ProgressBarStyle.RADIAL) 250.dp else if (effectiveStyle == ProgressBarStyle.WAVEFORM || effectiveStyle == ProgressBarStyle.EQUALIZER) 76.dp else 63.dp),
                contentAlignment = Alignment.Center,
            ) {
                StyledProgressBar(
                    trackKey = track?.uri,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    enabled = track != null,
                    modifier = Modifier.fillMaxWidth(if (effectiveStyle == ProgressBarStyle.RECTANGLE) 0.98f else 0.9f),
                    // A local track/playlist override wins independently for each setting.
                    // The global style is used only when that setting is explicitly GLOBAL.
                    style = effectiveStyle,
                    segments = effectiveSegments,
                    height = if (effectiveStyle == ProgressBarStyle.RADIAL) 220.dp else if (effectiveStyle == ProgressBarStyle.WAVEFORM || effectiveStyle == ProgressBarStyle.EQUALIZER) 76.dp else 63.dp,
                    analysis = analysis,
                    playing = state.isPlaying,
                    intensity = globalProgress.intensity,
                    colorArgb = globalProgress.colorArgb,
                    reactionMode = globalProgress.reactionMode,
                    visualFrame = visualFrame,
                    onSeekFinished = seek,
                )
            }
            if (effectiveStyle == ProgressBarStyle.RADIAL) Spacer(Modifier.height(28.dp))
            if (effectiveStyle != ProgressBarStyle.RADIAL) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(formatDuration(state.durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                IconButton(onClick = shuffle, enabled = track != null, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.Shuffle, "Shuffle", modifier = Modifier.size(28.dp), tint = if (state.shuffleEnabled) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = previous, enabled = track != null, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.SkipPrevious, "Previous", modifier = Modifier.size(28.dp)) }
                IconButton(onClick = toggle, enabled = track != null, modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape)) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play", modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.background) }
                IconButton(onClick = next, enabled = track != null, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.SkipNext, "Next", modifier = Modifier.size(28.dp)) }
                IconButton(onClick = repeat, enabled = track != null, modifier = Modifier.size(52.dp)) { Icon(if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, "Repeat", modifier = Modifier.size(28.dp), tint = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else NothingRed) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            FeatureButton(Icons.Default.MenuBook, "Lyrics", selected == PlayerPanel.LYRICS, lyrics)
            FeatureButton(Icons.Default.AutoAwesome, "Glyph", selected == PlayerPanel.GLYPH, glyph)
            FeatureButton(Icons.Default.Speed, "Audio", selected == PlayerPanel.AUDIO, audio)
            FeatureButton(Icons.Default.GraphicEq, tr("Audio DNA"), false, audioDna)
            FeatureButton(Icons.Default.MoreVert, tr("More settings"), false, more)
        }
    }
}

@Composable private fun LyricsMiniDock(track: Track?, state: PlaybackState, previous: () -> Unit, next: () -> Unit, toggle: () -> Unit, seek: (Long) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = NothingSurface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(track?.artwork, tr("Artwork"), Modifier.size(30.dp), 30.dp)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) { Text(track?.title ?: tr("Nothing playing"), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold); Text(track?.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = previous, enabled = track != null) { Icon(Icons.Default.SkipPrevious, "Previous track") }
                IconButton(onClick = toggle, enabled = track != null) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, if (state.isPlaying) "Pause" else "Play") }
                IconButton(onClick = next, enabled = track != null) { Icon(Icons.Default.SkipNext, "Next track") }
            }
            DottedWaveformSeekBar(trackKey = track?.uri, positionMs = state.positionMs, durationMs = state.durationMs, enabled = track != null, height = 20.dp, showBackground = false, showMarker = false, onSeekFinished = seek)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall); Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall) }
        }
    }
}
@Composable
private fun FeatureButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) NothingSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, modifier = Modifier.size(28.dp), tint = NothingWhite)
    }
}
@Composable private fun WaveformSeekBar(trackKey: String?, positionMs: Long, durationMs: Long, enabled: Boolean, modifier: Modifier = Modifier, onSeekFinished: (Long) -> Unit) {
    DottedWaveformSeekBar(
        trackKey = trackKey,
        positionMs = positionMs,
        durationMs = durationMs,
        enabled = enabled,
        modifier = modifier,
        height = 63.dp,
        showBackground = false,
        showMarker = false,
        onSeekFinished = onSeekFinished,
    )
}
private fun glyphStatusText(status: GlyphStatus): String = when (status) { GlyphStatus.Disabled -> trNow("STANDBY"); GlyphStatus.Connecting -> trNow("CONNECTING"); GlyphStatus.Ready -> trNow("READY"); GlyphStatus.Active -> trNow("ACTIVE"); GlyphStatus.Background -> trNow("FOREGROUND ONLY"); GlyphStatus.SystemDisabled -> trNow("SYSTEM GLYPHS OFF"); GlyphStatus.UnsupportedDevice -> trNow("UNSUPPORTED DEVICE"); GlyphStatus.DeviceMismatch -> trNow("SELECT THIS PHONE"); GlyphStatus.UpdateRequired -> trNow("UPDATE REQUIRED"); is GlyphStatus.Error -> status.message.uppercase() }
