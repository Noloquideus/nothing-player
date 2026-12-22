package dev.noloquideus.nothingplayer.ui.dna

import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaTaskStatus
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.DnaRadarChart
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingOutlineCard
import dev.noloquideus.nothingplayer.ui.components.formatDuration
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

@Composable
fun AudioDnaScreen(
    trackUri: String,
    trackRepository: TrackRepository,
    playback: PlaybackConnection,
    onBack: () -> Unit,
    onOpenTrack: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { AudioDnaRepository(context) }
    val tracks by trackRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by repository.allProfiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val analysisTasks by repository.analysisTasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profile by remember(trackUri) { repository.observe(trackUri) }.collectAsStateWithLifecycle(initialValue = null)
    val work by remember(trackUri) { repository.work(trackUri) }.collectAsStateWithLifecycle(initialValue = null)
    val playbackState by playback.state.collectAsStateWithLifecycle()
    val track = tracks.firstOrNull { it.uri == trackUri }
    val validProfile = profile?.takeIf { track != null && it.sourceHash == AudioDnaRepository.sourceHash(track) }
    val similar = remember(validProfile, tracks, profiles) {
        validProfile?.let { AudioDnaRepository.similar(it, tracks, profiles) }.orEmpty()
    }
    val exporting = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { output ->
        if (output != null && validProfile != null) {
            runCatching { context.contentResolver.openOutputStream(output)?.use { it.write(validProfile!!.toJson().toByteArray()) } ?: error(trNow("Cannot open output")) }
                .onSuccess { Toast.makeText(context, trNow("Audio DNA saved"), Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.message ?: trNow("Save failed"), Toast.LENGTH_LONG).show() }
        }
    }
    LaunchedEffect(track?.uri, validProfile?.sourceHash) {
        if (track != null && validProfile == null) repository.analyze(track)
    }
    val running = work?.state == WorkInfo.State.RUNNING || work?.state == WorkInfo.State.ENQUEUED
    val error = if (work?.state == WorkInfo.State.FAILED) work?.outputData?.getString("error") else null
    val analysisTask = analysisTasks.firstOrNull { it.trackUri == trackUri }
    val availableTracks = tracks.filter(Track::isAvailable)
    val rebuildRunning = analysisTasks.any { it.taskStatus() == AudioDnaTaskStatus.PENDING || it.taskStatus() == AudioDnaTaskStatus.RUNNING }
    var activeView by remember { mutableStateOf(AudioDnaView.OVERVIEW) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
                    Spacer(Modifier.weight(1f))
                    Text(tr("AUDIO DNA"), color = NothingWhite, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(8.dp))
            }
            item { AudioDnaModeTabs(activeView) { activeView = it } }
            item {
                NothingOutlineCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ArtworkImage(track?.artwork, tr("Cover"), Modifier, 76.dp)
                        Column(Modifier.weight(1f)) {
                            Text(track?.title ?: tr("Track unavailable"), fontSize = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track?.artist.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Spacer(Modifier.height(7.dp))
                            Text(when { running -> "● Analyzing audio…"; validProfile != null -> "✓ Analysis saved"; error != null -> "Analysis failed"; else -> "Waiting for audio" }, color = if (error != null) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        if (playbackState.currentMediaId == trackUri) IconButton(onClick = playback::togglePlayPause) {
                            Icon(if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Play or pause"))
                        }
                    }
                    if (playbackState.currentMediaId == trackUri && playbackState.durationMs > 0) {
                        LinearProgressIndicator(progress = { (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = NothingRed)
                        Text("${formatDuration(playbackState.positionMs)} / ${formatDuration(playbackState.durationMs)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (error != null) Text(error, color = NothingRed, fontSize = 12.sp)
                }
            }
            if (running) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = NothingRed) }
            if (analysisTask != null) {
                item {
                    NothingOutlineCard(Modifier.fillMaxWidth()) {
                        Text(tr("ANALYSIS CONTROL"), fontSize = 12.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Text("${analysisTask.taskStatus().name} · ${analysisTask.progress}%", fontSize = 13.sp)
                        analysisTask.error?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(tr("Rebuild saved Audio DNA profiles for every available library track."), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { scope.launch { repository.analyze(track ?: return@launch, force = true) } },
                                modifier = Modifier.weight(1f),
                                enabled = track != null && analysisTask.taskStatus() != AudioDnaTaskStatus.RUNNING,
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) { Text(tr("RETRY"), fontSize = 10.sp, maxLines = 1) }
                            OutlinedButton(
                                onClick = { scope.launch { repository.cancel(trackUri) } },
                                modifier = Modifier.weight(1f),
                                enabled = analysisTask.taskStatus() == AudioDnaTaskStatus.PENDING || analysisTask.taskStatus() == AudioDnaTaskStatus.RUNNING,
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) { Text(tr("CANCEL"), fontSize = 10.sp, maxLines = 1) }
                            Button(
                                onClick = {
                                    scope.launch {
                                        repository.rebuildAll(availableTracks)
                                        Toast.makeText(context, "Audio DNA rebuild queued: ${availableTracks.size} tracks", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = availableTracks.isNotEmpty() && !rebuildRunning,
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                            ) {
                                Text(if (rebuildRunning) tr("REBUILDING") else tr("REBUILD ALL"), fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
            if (validProfile != null && activeView == AudioDnaView.OVERVIEW) {
                item { DnaOverviewCard(validProfile!!) }
                item { DnaExtendedTraitsCard(validProfile!!) }
                item { DnaTempoCard(validProfile!!) }
                item { DnaKeyCard(validProfile!!) }
                item { DnaLoudnessCard(validProfile!!) }
                item { DnaSpectrumCard(validProfile!!) }
                item { DnaDynamicsCard(validProfile!!) }
                item { SuggestedGlyph(validProfile!!, onApply = { mode, intensity -> scope.launch { trackRepository.updateGlyphOverride(trackUri, mode.name, intensity, null); Toast.makeText(context, trNow("Glyph preset applied"), Toast.LENGTH_SHORT).show() } }) }
                item { Text(tr("SIMILAR TRACKS"), letterSpacing = 2.sp, fontSize = 13.sp) }
                if (similar.isEmpty()) item { Text(tr("Add more songs to build a mix"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(similar.take(5), key = { it.uri }) { candidate ->
                    Row(Modifier.fillMaxWidth().clickable { onOpenTrack(candidate.uri) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArtworkImage(candidate.artwork, tr("Cover"), Modifier, 46.dp)
                        Column(Modifier.weight(1f)) {
                            Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(candidate.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                        }
                        IconButton(onClick = { playback.playTrack(candidate, tracks) }) { Icon(Icons.Default.PlayArrow, "Play ${candidate.title}") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                item {
                    Button(
                        onClick = {
                            val mix = listOfNotNull(track) + similar
                            if (track != null && playbackState.currentMediaId == track.uri) playback.setQueue(mix, force = true)
                            else if (track != null) playback.playTrack(track, mix)
                            Toast.makeText(context, "Smart mix: ${mix.size} tracks", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        enabled = track != null && similar.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = NothingRed),
                    ) { NothingDotTitle(tr("CREATE SMART MIX"), compact = true) }
                }
            }
            if (validProfile != null && activeView == AudioDnaView.COMPARE) {
                item {
                    AudioDnaCompareView(
                        firstTrack = track,
                        first = validProfile!!,
                        tracks = tracks,
                        profiles = profiles,
                        onOpenTrack = onOpenTrack,
                    )
                }
            }
            if (validProfile != null && activeView == AudioDnaView.SPECTROGRAM) {
                item { AudioDnaSpectrogramView(validProfile!!) }
            }
            if (validProfile != null && activeView == AudioDnaView.STRUCTURE) {
                item { AudioDnaStructureView(validProfile!!) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { exporting.launch("${track?.title?.replace(Regex("[^\\p{L}\\p{N}._-]"), "_") ?: "track"}-audio-dna.json") }, modifier = Modifier.weight(1f), enabled = validProfile != null) {
                        Icon(Icons.Default.SaveAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Save analysis"), maxLines = 1)
                    }
                    OutlinedButton(onClick = { if (track != null) scope.launch { repository.analyze(track, force = true) } }, modifier = Modifier.weight(1f), enabled = track?.isAvailable == true && !running) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Re-run"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(tr("Tempo, beat grid, key, mood and traits are experimental estimates. RMS and sample peak come from decoded PCM. Integrated LUFS, true peak and loudness range are measured for supported mono and stereo audio."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}

@Composable private fun DnaOverviewCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        Text(tr("AUDIO TRAITS · EXPERIMENTAL"), letterSpacing = 2.sp, fontSize = 12.sp)
        DnaRadarChart(
            listOf(
                tr("Energy") to profile.energy,
                tr("Bass") to profile.bass,
                tr("Brightness") to profile.brightness,
                tr("Atmosphere") to profile.atmospheric,
                tr("Dynamics") to profile.dynamic,
                tr("Rhythm") to profile.rhythmic,
            ),
            modifier = Modifier.fillMaxWidth().height(220.dp),
        )
        DnaWaveform((profile.waveformMedium.ifBlank { profile.waveform }).split(',').mapNotNull(String::toIntOrNull), Modifier.fillMaxWidth().height(52.dp))
        Text(tr("Waveform · full track · experimental traits"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TraitBar(tr("Rhythmic"), profile.rhythmic)
        TraitBar(tr("Dynamic"), profile.dynamic)
        TraitBar(tr("Atmospheric"), profile.atmospheric)
        DnaMetric(tr("MOOD EST."), profile.mood)
    }
}

@Composable private fun DnaExtendedTraitsCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        DnaSectionTitle(tr("EXTENDED DNA · LOCAL ESTIMATE"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                DnaMetric(tr("ACOUSTICNESS"), "${profile.acousticness}%")
                DnaMetric(tr("DANCEABILITY"), "${profile.danceability}%")
                DnaMetric(tr("VALENCE"), "${profile.valence}%")
            }
            Column(Modifier.weight(1f)) {
                DnaMetric(tr("INSTRUMENTAL"), "${profile.instrumentalness}%")
                DnaMetric(tr("LIVENESS"), "${profile.liveness}%")
                DnaMetric(tr("SPEECHINESS"), "${profile.speechiness}%")
            }
        }
        Text(tr("Calculated offline from decoded PCM; these values are not a cloud classification."), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun DnaTempoCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        DnaSectionTitle(tr("TEMPO"))
        DnaMetric("BPM EST.", if (profile.bpm == 0 || profile.bpmConfidence < 0.15f) "Unknown" else "${profile.bpm}")
        DnaMetric(tr("SCORE"), String.format(Locale.US, "%.2f", profile.bpmConfidence))
        val beats = remember(profile.beatTimesJson) {
            runCatching { JSONArray(profile.beatTimesJson ?: "[]") }.getOrNull()?.let { data ->
                (0 until data.length()).mapNotNull { index -> runCatching { data.getLong(index) }.getOrNull() }
            }.orEmpty()
        }
        if (beats.isNotEmpty() && (profile.analyzedDurationMs ?: 0L) > 0) {
            Text(tr("ESTIMATED BEAT GRID"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                val duration = profile.analyzedDurationMs!!.toFloat()
                drawLine(Color.Gray, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx())
                beats.forEach { beat ->
                    val x = beat / duration * size.width
                    drawLine(NothingRed, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
            }
        } else Text(tr("Beat grid unavailable for this signal"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun DnaKeyCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        DnaSectionTitle(tr("KEY"))
        DnaMetric(tr("KEY EST."), if (profile.keyConfidence < 0.10f) tr("Unknown") else profile.musicalKey)
        DnaMetric(tr("SCORE"), String.format(Locale.US, "%.2f", profile.keyConfidence))
        Text(tr("Experimental tonal estimate; ambiguous recordings are shown as Unknown."), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun DnaLoudnessCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        DnaSectionTitle(tr("LOUDNESS"))
        DnaMetric("RMS", String.format(Locale.US, tr("%.1f dBFS"), profile.loudnessDbfs))
        DnaMetric(tr("SAMPLE PEAK"), profile.samplePeakDbfs?.let { String.format(Locale.US, tr("%.1f dBFS"), it) } ?: tr("Not measured"))
        DnaMetric(tr("INTEGRATED"), profile.integratedLufsMeasured?.let { String.format(Locale.US, tr("%.1f LUFS"), it) } ?: tr("Not measured"))
        DnaMetric(tr("TRUE PEAK"), profile.truePeakDbtpMeasured?.let { String.format(Locale.US, tr("%.1f dBTP"), it) } ?: tr("Not measured"))
    }
}

@Composable private fun DnaSpectrumCard(profile: AudioDnaEntity) {
    val bands = remember(profile.spectralBandsJson) {
        profile.spectralBandsJson?.split(',')?.mapNotNull(String::toDoubleOrNull).orEmpty()
    }
    val names = listOf(tr("20–60 Hz"), tr("60–250 Hz"), tr("250–500 Hz"), tr("500–2k Hz"), tr("2–4k Hz"), tr("4–6k Hz"), tr("6–20k Hz"))
    val edges = intArrayOf(60, 250, 500, 2_000, 4_000, 6_000, 20_000)
    NothingOutlineCard {
        DnaSectionTitle(tr("SPECTRUM"))
        Text(tr("Share of analyzed spectral power"), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (bands.size == 7) names.forEachIndexed { index, name ->
            val available = (profile.sampleRateHz ?: 0) / 2 > (if (index == 0) 20 else edges[index - 1])
            DnaMetric(name, if (available) String.format(Locale.US, "%.1f%%", bands[index]) else tr("Unavailable"))
        } else Text(tr("Spectrum unavailable; re-run analysis"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun DnaDynamicsCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        DnaSectionTitle(tr("DYNAMICS"))
        DnaMetric(tr("CREST FACTOR"), String.format(Locale.US, tr("%.1f dB"), profile.crestFactorDb))
        DnaMetric(tr("LOUDNESS RANGE"), profile.loudnessRangeLuMeasured?.let { String.format(Locale.US, tr("%.1f LU"), it) } ?: tr("Not measured"))
        DnaMetric(tr("DYNAMIC SCORE"), "${profile.dynamic}/100 · experimental")
    }
}

@Composable private fun DnaSectionTitle(title: String) {
    Text(title, letterSpacing = 2.sp, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}

@Composable private fun DnaMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.sp, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp)
    }
}

@Composable private fun TraitBar(label: String, value: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, Modifier.width(90.dp), fontSize = 12.sp)
        Box(Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)).background(NothingSurfaceHigh)) {
            Box(Modifier.fillMaxWidth(value / 100f).fillMaxHeight().background(NothingRed))
        }
        Text("$value%", Modifier.width(38.dp), fontSize = 12.sp)
    }
}

@Composable private fun DnaWaveform(bars: List<Int>, modifier: Modifier) {
    Canvas(modifier) {
        if (bars.isEmpty()) return@Canvas
        val step = size.width / bars.size
        bars.forEachIndexed { index, value ->
            val half = (value / 100f) * size.height * 0.46f
            val x = (index + 0.5f) * step
            drawLine(if (index in bars.size * 4 / 10..bars.size * 6 / 10) NothingRed else Color.LightGray, Offset(x, size.height / 2 - half), Offset(x, size.height / 2 + half), strokeWidth = (step * 0.36f).coerceAtLeast(1f))
        }
    }
}

@Composable private fun SuggestedGlyph(profile: AudioDnaEntity, onApply: (GlyphMode, Float) -> Unit) {
    val mode = when {
        profile.bass >= 68 -> GlyphMode.BASS
        profile.rhythmic >= 65 -> GlyphMode.BEAT
        profile.atmospheric >= 65 -> GlyphMode.WAVE
        else -> GlyphMode.SPECTRUM
    }
    val intensity = (0.35f + profile.energy / 200f).coerceIn(0.35f, 0.85f)
    NothingOutlineCard {
        Text(tr("SUGGESTED GLYPH"), letterSpacing = 2.sp, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                NothingDotTitle(mode.name, compact = true)
                Text("Intensity ${(intensity * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DotGlyphPreview(mode, Modifier.size(110.dp))
        }
        TextButton(onClick = { onApply(mode, intensity) }) { Text(tr("USE THIS PRESET"), color = NothingRed) }
    }
}

@Composable private fun DotGlyphPreview(mode: GlyphMode, modifier: Modifier) {
    Canvas(modifier.background(NothingSurfaceHigh, RoundedCornerShape(12.dp))) {
        val cell = min(size.width, size.height) / 15f
        val left = (size.width - cell * 13) / 2f
        val top = (size.height - cell * 13) / 2f
        repeat(13 * 13) { index ->
            val x = index % 13
            val y = index / 13
            val lit = when (mode) {
                GlyphMode.BASS -> abs(hypot((x - 6).toFloat(), (y - 6).toFloat()) - 4.5f) < 0.8f
                GlyphMode.BEAT -> hypot((x - 6).toFloat(), (y - 6).toFloat()) < 4f
                GlyphMode.WAVE -> abs(y - (6 + sin(x * 0.7) * 2.5)) < 0.8
                else -> y >= 13 - intArrayOf(2, 4, 7, 9, 6, 11, 8, 5, 10, 7, 4, 8, 3)[x]
            }
            drawCircle(
                color = Color.White.copy(alpha = if (lit) 0.95f else 0.13f),
                radius = cell * 0.31f,
                center = Offset(left + (x + 0.5f) * cell, top + (y + 0.5f) * cell),
            )
        }
    }
}

private fun AudioDnaEntity.toJson(): String = JSONObject().apply {
    put("schemaVersion", 3)
    put("algorithmVersion", analysisVersion)
    put("analyzedAtEpochMs", analyzedAt)
    put("source", JSONObject().apply {
        put("sampleRateHz", sampleRateHz ?: JSONObject.NULL)
        put("channels", channelCount ?: JSONObject.NULL)
        put("analyzedDurationMs", analyzedDurationMs ?: JSONObject.NULL)
    })
    put("tempo", JSONObject().apply {
        put("bpm", if (bpm > 0) bpm else JSONObject.NULL)
        put("score", bpmConfidence)
        put("status", if (bpm > 0 && bpmConfidence >= 0.15f) trNow("EXPERIMENTAL") else trNow("UNKNOWN"))
        put("beatTimesMs", runCatching { JSONArray(beatTimesJson ?: "[]") }.getOrDefault(JSONArray()))
    })
    put("key", JSONObject().apply {
        put("value", if (keyConfidence >= 0.10f) musicalKey else JSONObject.NULL)
        put("score", keyConfidence)
        put("status", if (keyConfidence >= 0.10f) trNow("EXPERIMENTAL") else trNow("UNKNOWN"))
    })
    put("loudness", JSONObject().apply {
        put("rms", dnaMetric(loudnessDbfs, "dBFS", "MEASURED_PCM"))
        put("samplePeak", dnaMetric(samplePeakDbfs, "dBFS", "MEASURED_PCM"))
        put("integrated", dnaMetric(integratedLufsMeasured, "LUFS", trNow("MEASURED")))
        put("truePeak", dnaMetric(truePeakDbtpMeasured, "dBTP", trNow("MEASURED")))
        put("loudnessRange", dnaMetric(loudnessRangeLuMeasured, "LU", trNow("MEASURED")))
        put("crestFactor", dnaMetric(crestFactorDb, "dB", "MEASURED_PCM"))
    })
    put("spectralPowerSharePercent", runCatching {
        JSONArray(spectralBandsJson?.split(',')?.mapNotNull(String::toDoubleOrNull).orEmpty())
    }.getOrDefault(JSONArray()))
    put("waveformOverview", JSONArray(waveformBars()))
    put("waveformMedium", JSONArray(waveformMedium.split(',').mapNotNull(String::toIntOrNull)))
    put("waveformFine", JSONArray(waveformFine.split(',').mapNotNull(String::toIntOrNull)))
    put("traits", JSONObject().apply {
        put("status", trNow("EXPERIMENTAL"))
        put("energyScore", energy)
        put("bassScore", bass)
        put("brightnessScore", brightness)
        put("warmthScore", warmth)
        put("dynamicScore", dynamic)
        put("rhythmicScore", rhythmic)
        put("atmosphericScore", atmospheric)
        put("moodEstimate", mood)
    })
}.toString(2)

private fun dnaMetric(value: Number?, unit: String, presentStatus: String): JSONObject = JSONObject().apply {
    put("value", value ?: JSONObject.NULL)
    put("unit", unit)
    put("status", if (value == null) "NOT_MEASURED" else presentStatus)
}
