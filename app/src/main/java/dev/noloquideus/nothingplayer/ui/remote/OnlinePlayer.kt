package dev.noloquideus.nothingplayer.ui.remote

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.LiveCover
import dev.noloquideus.nothingplayer.ui.components.rememberProgressVisual
import dev.noloquideus.nothingplayer.ui.components.StyledProgressBar
import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import dev.noloquideus.nothingplayer.progress.ProgressBarStyle
import dev.noloquideus.nothingplayer.progress.ProgressBarSettings
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val artworkClient = OkHttpClient.Builder().connectTimeout(6, TimeUnit.SECONDS)
    .readTimeout(8, TimeUnit.SECONDS).callTimeout(12, TimeUnit.SECONDS).build()

@Composable
internal fun OnlinePlayer(state: RemoteMusicState, vm: RemoteMusicViewModel, progressStore: ProgressBarSettingsRepository, analysis: StateFlow<AudioAnalysisFrame>, modifier: Modifier) {
    val current = state.nowPlayingTrack
    val colors = MaterialTheme.colorScheme
    val progress by progressStore.settings.collectAsStateWithLifecycle(initialValue = ProgressBarSettings())
    val visualFrame = rememberProgressVisual(state.nowPlayingId, progress.barStyle, progress.reactionMode, state.playing, analysis)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (current == null) {
            Spacer(Modifier.height(40.dp))
            Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(80.dp), tint = colors.primary)
            Text(tr("Choose music from Browse or your imported library."))
            return@Column
        }
        val art by produceState<ByteArray?>(null, current.artworkUrl) {
            value = null
            val url = current.artworkUrl ?: return@produceState
            value = withContext(Dispatchers.IO) {
                try {
                    artworkClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val body = response.body ?: return@use null
                        val source = body.source()
                        if (source.request(2L * 1024 * 1024 + 1)) null else source.readByteArray()
                    }
                } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            }
        }
        LiveCover(analysis, state.playing, Modifier.size(if (progress.barStyle == ProgressBarStyle.RADIAL) 140.dp else 200.dp), progress, visualFrame) {
            ArtworkImage(art, tr("Album artwork"), Modifier.fillMaxSize())
        }
        Text(current.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, maxLines = 2, textAlign = TextAlign.Center)
        Text(current.artist, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        val duration = state.durationMs.coerceAtLeast(0)
        StyledProgressBar(
            trackKey = state.nowPlayingId, positionMs = state.positionMs, durationMs = duration,
            enabled = duration > 0, style = progress.barStyle, segments = progress.segmentStyle,
            analysis = analysis, playing = state.playing, intensity = progress.intensity,
            colorArgb = progress.colorArgb, reactionMode = progress.reactionMode,
            visualFrame = visualFrame,
            height = when (progress.barStyle) {
                ProgressBarStyle.RADIAL -> 160.dp
                ProgressBarStyle.WAVEFORM, ProgressBarStyle.EQUALIZER -> 64.dp
                else -> 60.dp
            },
            onSeekFinished = vm::seek,
        )
        if (progress.barStyle != ProgressBarStyle.RADIAL) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeLabel(state.positionMs), style = MaterialTheme.typography.labelSmall)
            Text(timeLabel(duration), style = MaterialTheme.typography.labelSmall)
        }
        if (state.buffering && state.playRequested) Text(tr("Buffering…"), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(vm::shuffle) { Icon(Icons.Default.Shuffle, tr("Shuffle"), tint = if (state.shuffle) colors.primary else colors.onSurfaceVariant) }
            IconButton(vm::previous) { Icon(Icons.Default.SkipPrevious, tr("Previous")) }
            FilledIconButton(vm::togglePlayback, Modifier.size(56.dp)) { Icon(if (state.playRequested) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Play or pause")) }
            IconButton(vm::next) { Icon(Icons.Default.SkipNext, tr("Next")) }
            IconButton(vm::repeat) { Icon(if (state.repeatMode == 2) Icons.Default.RepeatOne else Icons.Default.Repeat, tr("Repeat"), tint = if (state.repeatMode != 0) colors.primary else colors.onSurfaceVariant) }
        }
        if (state.playbackError) Text(tr("This stream could not be played. Try another available source."), color = colors.error, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text("${tr("Queue")} · ${state.queue.size}", Modifier.align(Alignment.Start), fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f)) {
            items(state.queue.withIndex().toList(), key = { it.index }) { indexed ->
                RemoteTrackRow(indexed.value, indexed.value.id == current.id && indexed.value.accountId == current.accountId) { vm.playQueue(it, state.queue) }
            }
        }
    }
}

private fun timeLabel(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
