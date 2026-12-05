package dev.noloquideus.nothingplayer.ui.player

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.ui.components.formatDuration
import dev.noloquideus.nothingplayer.ui.components.MatrixPreview
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.glyph.GlyphStatus
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.lyrics.LrcParser

@Composable
fun NowPlayingScreen(
    viewModel: PlayerViewModel,
    glyphViewModel: GlyphViewModel,
    onBack: () -> Unit,
    onOpenGlyph: () -> Unit,
    onEditTrack: (dev.noloquideus.nothingplayer.model.Track) -> Unit,
) {
    BackHandler(onBack = onBack)
    val track by viewModel.currentTrack.collectAsStateWithLifecycle()
    val state by viewModel.playbackState.collectAsStateWithLifecycle()
    val frame by glyphViewModel.frame.collectAsStateWithLifecycle()
    val glyphStatus by glyphViewModel.glyphStatus.collectAsStateWithLifecycle()
    val glyphSettings by glyphViewModel.settings.collectAsStateWithLifecycle()
    val lyricsLoading by viewModel.lyricsLoading.collectAsStateWithLifecycle()
    val lyricsError by viewModel.lyricsError.collectAsStateWithLifecycle()
    var showLyrics by remember { mutableStateOf(true) }
    var showArtwork by remember { mutableStateOf(false) }
    var syncedLyrics by remember(track?.uri) { mutableStateOf(true) }
    LaunchedEffect(showLyrics, track?.uri) {
        if (showLyrics) viewModel.fetchLyricsIfMissing(track)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to library") }
            Text("NOW PLAYING", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = viewModel::cycleRepeatMode, enabled = track != null) {
                Icon(
                    if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    "Repeat mode",
                    tint = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.onSurfaceVariant else NothingRed,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(track?.title ?: "Nothing playing", style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track?.artist ?: "Import a track from Library", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("GLYPH / ${glyphStatusText(glyphStatus)}", color = NothingRed, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { showArtwork = true; showLyrics = false }) {
                Text("ARTWORK", color = if (showArtwork) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { showArtwork = false; showLyrics = true }) {
                Text("LYRICS", color = if (showLyrics && !showArtwork) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { showArtwork = false; showLyrics = false }) {
                Text("GLYPH", color = if (!showLyrics && !showArtwork) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (showArtwork) {
            ArtworkCard(track)
        } else if (showLyrics) {
            Column(
                Modifier.fillMaxWidth().weight(1f).background(NothingSurface, RoundedCornerShape(18.dp))
                    .padding(18.dp),
            ) {
                val current = track
                if (current?.lyrics.isNullOrBlank()) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(if (lyricsLoading) "Searching LRCLIB…" else lyricsError ?: "No lyrics found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (current != null) {
                            TextButton(onClick = { onEditTrack(current) }) { Text("EDIT TRACK") }
                        }
                    }
                } else {
                    val lrcLines = remember(current?.lyrics) { LrcParser.parse(current?.lyrics.orEmpty()) }
                    if (lrcLines.isEmpty()) {
                        Text(
                            current?.lyrics.orEmpty(),
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        val activeLine = LrcParser.lineAt(lrcLines, state.positionMs)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton(onClick = { syncedLyrics = true }) {
                                Text("SYNCED LRC", color = if (syncedLyrics) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { syncedLyrics = false }) {
                                Text("PLAIN TEXT", color = if (!syncedLyrics) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            if (!syncedLyrics) {
                                Text(lrcLines.joinToString("\n") { it.text }, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).animateContentSize(), style = MaterialTheme.typography.bodyLarge)
                            } else {
                                val lyricsListState = rememberLazyListState()
                                LaunchedEffect(activeLine, lrcLines.size) { if (activeLine >= 0) lyricsListState.animateScrollToItem(activeLine) }
                                LazyColumn(state = lyricsListState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    itemsIndexed(lrcLines) { index, line ->
                                        val color by animateColorAsState(if (index == activeLine) NothingRed else MaterialTheme.colorScheme.onBackground, label = "lyrics-line-color")
                                        Text(line.text, color = color, style = if (index == activeLine) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge, modifier = Modifier.animateContentSize())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            MatrixPreview(frame, Modifier.fillMaxWidth().weight(1f), glyphSettings.intensity)
        }
        Spacer(Modifier.height(20.dp))
        Spacer(Modifier.height(14.dp))
        Slider(
            value = state.positionMs.toFloat().coerceAtMost(state.durationMs.toFloat().coerceAtLeast(1f)),
            onValueChange = { viewModel.seekTo(it.toLong()) },
            valueRange = 0f..state.durationMs.toFloat().coerceAtLeast(1f),
            enabled = track != null,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelLarge)
            Text(formatDuration(state.durationMs), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::previous, enabled = track != null) {
                Icon(Icons.Default.SkipPrevious, "Previous track", modifier = Modifier.size(42.dp))
            }
            IconButton(
                onClick = viewModel::togglePlayPause,
                enabled = track != null,
                modifier = Modifier.size(76.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape),
            ) {
                Icon(
                    if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (state.isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.background,
                    modifier = Modifier.size(42.dp),
                )
            }
            IconButton(onClick = viewModel::next, enabled = track != null) {
                Icon(Icons.Default.SkipNext, "Next track", modifier = Modifier.size(42.dp))
            }
        }
        Button(
            onClick = onOpenGlyph,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
        ) { Text("GLYPH STUDIO") }
        Spacer(Modifier.height(18.dp))
    }
    }
}

private fun glyphStatusText(status: GlyphStatus): String = when (status) {
    GlyphStatus.Disabled -> "OFF"
    GlyphStatus.Connecting -> "CONNECTING"
    GlyphStatus.Ready -> "READY"
    GlyphStatus.Active -> "ACTIVE"
    GlyphStatus.Background -> "FOREGROUND ONLY"
    GlyphStatus.UnsupportedDevice -> "UNSUPPORTED DEVICE"
    GlyphStatus.UpdateRequired -> "UPDATE REQUIRED"
    is GlyphStatus.Error -> status.message.uppercase()
}

@Composable
private fun ArtworkCard(track: dev.noloquideus.nothingplayer.model.Track?) {
    val bitmap = androidx.compose.runtime.remember(track?.uri, track?.artwork) {
        track?.artwork?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    Box(
        Modifier.fillMaxWidth().height(360.dp).background(NothingSurface, RoundedCornerShape(18.dp)).padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap.asImageBitmap(),
                contentDescription = "Album artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)),
            )
        } else {
            Text("NO ARTWORK", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
        }
    }
}
