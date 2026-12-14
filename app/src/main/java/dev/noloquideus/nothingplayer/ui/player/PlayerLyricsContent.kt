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
import androidx.compose.ui.res.stringResource
import dev.noloquideus.nothingplayer.R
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
import dev.noloquideus.nothingplayer.playback.PlaybackFailure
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

private enum class LyricsSection { DISPLAY, GROQ, WHISPER }

@Composable internal fun LyricsContent(track: Track?, positionMs: Long, loading: Boolean, error: String?, synced: Boolean, source: LyricsSource, generationMethod: LrcGenerationMethod, whisperModel: WhisperModel, whisperModelInstalled: Boolean, whisperDownload: WhisperModelDownloadState, onSyncedChange: (Boolean) -> Unit, onSourceChange: (LyricsSource) -> Unit, onFindOnline: () -> Unit, onGenerationMethodChange: (LrcGenerationMethod) -> Unit, onWhisperModelChange: (WhisperModel) -> Unit, onDownloadWhisperModel: () -> Unit, onDeleteWhisperModel: () -> Unit, onEdit: (Track) -> Unit, onSeekToLine: (Long) -> Unit, onGenerate: () -> Unit, modifier: Modifier) {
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
                    // This is a format selector, not an availability indicator:
                    // keep it visible even when a track has no LRC yet, so the
                    // user can always return from generated/search views to the
                    // plain-text view. When LRC is missing, the synced view falls
                    // back to the available plain text below.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to "LRC / SYNCED", false to "PLAIN TEXT").forEach { (isSynced, label) ->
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
