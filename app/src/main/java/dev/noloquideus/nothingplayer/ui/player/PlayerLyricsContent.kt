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
import androidx.compose.foundation.gestures.animateScrollBy
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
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
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import kotlin.math.pow
import kotlinx.coroutines.flow.first
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private enum class LyricsSection { DISPLAY, GROQ, WHISPER }

@Composable internal fun LyricsContent(track: Track?, positionMs: Long, loading: Boolean, error: String?, synced: Boolean, source: LyricsSource, generationMethod: LrcGenerationMethod, whisperModel: WhisperModel, whisperModelInstalled: Boolean, whisperDownload: WhisperModelDownloadState, onSyncedChange: (Boolean) -> Unit, onSourceChange: (LyricsSource) -> Unit, onFindOnline: () -> Unit, onGenerationMethodChange: (LrcGenerationMethod) -> Unit, onWhisperModelChange: (WhisperModel) -> Unit, onDownloadWhisperModel: () -> Unit, onDeleteWhisperModel: () -> Unit, onEdit: (Track) -> Unit, onSeekToLine: (Long) -> Unit, onGenerate: () -> Unit, modifier: Modifier) {
    val value = track?.let { current -> if (synced) current.lyricsLrc.ifBlank { current.lyrics } else current.lyrics }.orEmpty()
    val lrcLines = remember(value) { LrcParser.parse(value) }
    val activeLine = remember(lrcLines, positionMs) { LrcParser.lineAt(lrcLines, positionMs) }
    var section by remember(track?.uri) { mutableStateOf(LyricsSection.DISPLAY) }
    LaunchedEffect(value) { if (value.isNotBlank()) section = LyricsSection.DISPLAY }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (section) {
            LyricsSection.GROQ, LyricsSection.WHISPER -> {
                val method = if (section == LyricsSection.GROQ) LrcGenerationMethod.GROQ else LrcGenerationMethod.WHISPER_CPP
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (method == LrcGenerationMethod.GROQ) "GROQ LRC" else "WHISPER.CPP LRC", style = MaterialTheme.typography.titleMedium)
                            Text(tr("Generate synchronized lyrics separately from playback"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onSourceChange(source) }) { Text("SOURCE: ${source.title.uppercase()}", color = NothingRed) }
                    }
                    Text(tr(method.subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (method == LrcGenerationMethod.WHISPER_CPP) {
                        WhisperModelCard(whisperModel, whisperModelInstalled, whisperDownload, onWhisperModelChange, onDownloadWhisperModel, onDeleteWhisperModel)
                    }
                    OutlinedButton(onClick = onGenerate, enabled = track != null && !loading && (method != LrcGenerationMethod.WHISPER_CPP || whisperModelInstalled)) {
                        Text(if (loading) tr("GENERATING…") else tr("GENERATE LRC"))
                    }
                    if (value.isBlank()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (loading) tr("Searching LRCLIB…") else error?.let { tr(it) } ?: tr("No lyrics found"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            track?.let { TextButton(onClick = { onEdit(it) }) { Text(tr("EDIT TRACK")) } }
                        }
                    } else {
                        Text(tr("The generated result will appear in LYRICS."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            LyricsSection.DISPLAY -> {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // This is a format selector, not an availability indicator:
                    // keep it visible even when a track has no LRC yet, so the
                    // user can always return from generated/search views to the
                    // plain-text view. When LRC is missing, the synced view falls
                    // back to the available plain text below.
                    NothingSegmentedControl(
                        options = listOf(tr("SYNCED"), tr("PLAIN")),
                        selectedIndex = if (synced) 0 else 1,
                        onSelected = { onSyncedChange(it == 0) },
                        dotText = true,
                        selectedColor = NothingRed,
                        selectedContentColor = NothingWhite,
                        unselectedContentColor = NothingWhite.copy(alpha = 0.72f),
                    )
                    if (value.isBlank()) {
                        Surface(
                            onClick = { track?.let(onEdit) },
                            enabled = track != null,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(15.dp),
                            color = NothingRed,
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = NothingWhite, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                NothingDotTitle(tr("FIND TEXT"), compact = true, color = NothingWhite, modifier = Modifier.width(112.dp))
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        value.isBlank() -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                            Text(if (loading) tr("Searching lyrics…") else error?.let { tr(it) } ?: tr("No lyrics found"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        lrcLines.isEmpty() -> Text(value, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 24.dp), style = MaterialTheme.typography.bodyLarge)
                        !synced -> Text(lrcLines.joinToString("\n\n") { it.text }, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 24.dp), style = MaterialTheme.typography.bodyLarge)
                        else -> {
                            val listState = rememberLazyListState()
                            val motion = LocalMotionSettings.current
                            val animatedScroll = motion.enabled(MotionEffect.LYRICS_SCROLL)
                            val scrollSpec = motion.tween<Float>(MotionEffect.LYRICS_SCROLL)
                            LaunchedEffect(lrcLines, activeLine, animatedScroll) {
                                if (activeLine < 0 || listState.isScrollInProgress) return@LaunchedEffect
                                val layout = snapshotFlow { listState.layoutInfo }
                                    .first { it.viewportSize.height > 0 && activeLine < it.totalItemsCount }
                                if (listState.isScrollInProgress) return@LaunchedEffect
                                val anchor = layout.viewportSize.height / 3
                                val line = layout.visibleItemsInfo.firstOrNull { it.index == activeLine }
                                if (animatedScroll && line != null) {
                                    // Visible neighbors animate; distant seeks jump instead of scrolling past unrelated lyrics.
                                    listState.animateScrollBy((line.offset - anchor).toFloat(), scrollSpec)
                                } else {
                                    listState.scrollToItem(activeLine, scrollOffset = -anchor)
                                }
                            }
                            Box(Modifier.fillMaxSize()) {
                                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)) {
                                    itemsIndexed(lrcLines) { index, line ->
                                        val active = index == activeLine
                                        val color by animateColorAsState(
                                            if (active) NothingWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                            animationSpec = motion.tween(MotionEffect.LYRICS_HIGHLIGHT),
                                            label = "lrc-line-color",
                                        )
                                        val highlight by animateColorAsState(
                                            if (active) NothingRed.copy(alpha = .8f) else Color.Transparent,
                                            animationSpec = motion.tween(MotionEffect.LYRICS_HIGHLIGHT),
                                            label = "lrc-line-highlight",
                                        )
                                        Text(
                                            line.text,
                                            color = color,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(highlight).clickable { onSeekToLine(line.timeMs) }.padding(horizontal = 12.dp, vertical = 6.dp),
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
                Text(tr("OFFLINE MODEL"), style = MaterialTheme.typography.labelLarge, color = NothingRed)
                Text("Whisper.cpp", style = MaterialTheme.typography.titleMedium)
            }
            Text(if (installed) tr("READY") else tr("NOT INSTALLED"), color = if (installed) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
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
        Text(tr(model.subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        if (download.running) {
            LinearProgressIndicator(progress = { download.progress / 100f }, modifier = Modifier.fillMaxWidth(), color = NothingRed)
            Text("${download.progress}% · ${formatBytes(download.downloadedBytes)} / ${formatBytes(download.totalBytes.takeIf { it > 0 } ?: model.approximateBytes)}", style = MaterialTheme.typography.labelSmall)
        }
        download.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onDownload, enabled = !installed && !download.running, modifier = Modifier.weight(1f)) {
                Text(if (download.running) tr("DOWNLOADING…") else tr("DOWNLOAD"))
            }
            if (installed) OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) { Text(tr("DELETE")) }
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> trNow("%.0f MB").format(bytes / (1024f * 1024f))
    bytes >= 1024L -> trNow("%.0f KB").format(bytes / 1024f)
    else -> "$bytes B"
}
