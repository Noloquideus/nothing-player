package dev.noloquideus.nothingplayer.ui.dna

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
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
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
            runCatching { context.contentResolver.openOutputStream(output)?.use { it.write(validProfile!!.toJson().toByteArray()) } ?: error("Cannot open output") }
                .onSuccess { Toast.makeText(context, "Audio DNA saved", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, it.message ?: "Save failed", Toast.LENGTH_LONG).show() }
        }
    }
    LaunchedEffect(track?.uri, validProfile?.sourceHash) {
        if (track != null && validProfile == null) repository.analyze(track)
    }
    val running = work?.state == WorkInfo.State.RUNNING || work?.state == WorkInfo.State.ENQUEUED
    val error = if (work?.state == WorkInfo.State.FAILED) work?.outputData?.getString("error") else null

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    Text("Nothing Player", color = MaterialTheme.colorScheme.onSurface, letterSpacing = 3.sp)
                }
                Spacer(Modifier.height(8.dp))
                NothingDotTitle("AUDIO DNA")
                Text("Track analysis · local estimates", color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 2.sp)
            }
            item {
                NothingOutlineCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ArtworkImage(track?.artwork, "Cover", Modifier, 76.dp)
                        Column(Modifier.weight(1f)) {
                            Text(track?.title ?: "Track unavailable", fontSize = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track?.artist.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Spacer(Modifier.height(7.dp))
                            Text(when { running -> "● Analyzing audio…"; validProfile != null -> "✓ Analysis saved"; error != null -> "Analysis failed"; else -> "Waiting for audio" }, color = if (error != null) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        if (playbackState.currentMediaId == trackUri) IconButton(onClick = playback::togglePlayPause) {
                            Icon(if (playbackState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause")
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
            if (validProfile != null) {
                item { ProfileCard(validProfile!!) }
                item { SuggestedGlyph(validProfile!!, onApply = { mode, intensity -> scope.launch { trackRepository.updateGlyphOverride(trackUri, mode.name, intensity, null); Toast.makeText(context, "Glyph preset applied", Toast.LENGTH_SHORT).show() } }) }
                item { Text("SIMILAR TRACKS", letterSpacing = 2.sp, fontSize = 13.sp) }
                if (similar.isEmpty()) item { Text("Add more songs to build a mix", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(similar.take(5), key = { it.uri }) { candidate ->
                    Row(Modifier.fillMaxWidth().clickable { onOpenTrack(candidate.uri) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArtworkImage(candidate.artwork, "Cover", Modifier, 46.dp)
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
                    ) { NothingDotTitle("CREATE SMART MIX", compact = true) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { exporting.launch("${track?.title?.replace(Regex("[^\\p{L}\\p{N}._-]"), "_") ?: "track"}-audio-dna.json") }, modifier = Modifier.weight(1f), enabled = validProfile != null) {
                        Icon(Icons.Default.SaveAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Save analysis", maxLines = 1)
                    }
                    OutlinedButton(onClick = { if (track != null) scope.launch { repository.analyze(track, force = true) } }, modifier = Modifier.weight(1f), enabled = track?.isAvailable == true && !running) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Re-run")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("BPM, key, mood and traits are estimates. Loudness and peak values are offline approximations, not certified EBU R128 measurements.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}

@Composable private fun ProfileCard(profile: AudioDnaEntity) {
    NothingOutlineCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DnaMetric("BPM", if (profile.bpm == 0) "—" else "${profile.bpm} (${(profile.bpmConfidence * 100).roundToInt()}%)")
                DnaMetric("KEY EST.", "${profile.musicalKey} (${(profile.keyConfidence * 100).roundToInt()}%)")
                DnaMetric("ENERGY", "${profile.energyNormalized}%")
                DnaMetric("BASS", "${profile.bass}%")
                DnaMetric("LUFS-I approx", String.format(Locale.US, "%.1f LUFS", profile.loudnessLufs))
                DnaMetric("PEAK approx", String.format(Locale.US, "%.1f dBTP", profile.truePeakDbtp))
                DnaMetric("DYNAMICS", String.format(Locale.US, "%.1f dB / %.1f LU", profile.crestFactorDb, profile.loudnessRangeLu))
                DnaMetric("MOOD", profile.mood)
            }
            VerticalDivider(Modifier.height(150.dp), color = MaterialTheme.colorScheme.outlineVariant)
            DnaRadar(profile, Modifier.size(138.dp))
        }
        DnaWaveform((profile.waveformMedium.ifBlank { profile.waveform }).split(',').mapNotNull(String::toIntOrNull), Modifier.fillMaxWidth().height(52.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("AUDIO TRAITS", letterSpacing = 2.sp, fontSize = 12.sp)
        TraitBar("Rhythmic", profile.rhythmic)
        TraitBar("Dynamic", profile.dynamic)
        TraitBar("Atmospheric", profile.atmospheric)
    }
}

@Composable private fun DnaMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.sp, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable private fun DnaRadar(profile: AudioDnaEntity, modifier: Modifier) {
    val values = listOf(profile.energy, profile.bass, profile.warmth, profile.brightness)
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = min(size.width, size.height) * 0.43f
        for (ring in 1..4) {
            val path = Path()
            repeat(4) { i ->
                val angle = -PI / 2 + i * PI / 2
                val point = Offset(center.x + (radius * ring / 4 * cos(angle)).toFloat(), center.y + (radius * ring / 4 * sin(angle)).toFloat())
                if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            path.close(); drawPath(path, Color.Gray.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
        }
        val valuePath = Path()
        values.forEachIndexed { i, value ->
            val angle = -PI / 2 + i * PI / 2
            val point = Offset(center.x + (radius * value / 100 * cos(angle)).toFloat(), center.y + (radius * value / 100 * sin(angle)).toFloat())
            if (i == 0) valuePath.moveTo(point.x, point.y) else valuePath.lineTo(point.x, point.y)
        }
        valuePath.close()
        drawPath(valuePath, NothingRed.copy(alpha = 0.23f))
        drawPath(valuePath, NothingRed, style = Stroke(2.dp.toPx()))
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
        Text("SUGGESTED GLYPH", letterSpacing = 2.sp, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                NothingDotTitle(mode.name, compact = true)
                Text("Intensity ${(intensity * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DotGlyphPreview(mode, Modifier.size(110.dp))
        }
        TextButton(onClick = { onApply(mode, intensity) }) { Text("USE THIS PRESET", color = NothingRed) }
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
    put("trackUri", trackUri); put("analyzedAt", analyzedAt); put("bpm", bpm); put("keyEstimate", musicalKey)
    put("energyPercent", energy); put("bassPercent", bass); put("brightnessPercent", brightness)
    put("warmthPercent", warmth); put("dynamicPercent", dynamic); put("rhythmicPercent", rhythmic)
    put("atmosphericPercent", atmospheric); put("loudnessRmsDbfs", loudnessDbfs); put("moodEstimate", mood)
    put("waveform", JSONArray(waveformBars()))
}.toString(2)
