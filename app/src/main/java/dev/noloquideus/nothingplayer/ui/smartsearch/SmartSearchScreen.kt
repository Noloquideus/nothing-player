package dev.noloquideus.nothingplayer.ui.smartsearch

import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.AlbumRepository
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.dna.compareAudioDna
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.DnaRadarChart
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.math.abs
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private enum class SearchMode { TRACKS, DNA, SIMILAR }
private data class SearchResult(val track: Track, val match: Int? = null)

@Composable
fun SmartSearchScreen(
    trackRepository: TrackRepository,
    audioDnaRepository: AudioDnaRepository,
    albumRepository: AlbumRepository,
    playback: PlaybackConnection,
    seedUri: String? = null,
    onBack: () -> Unit,
    onOpenQueueBuilder: () -> Unit,
) {
    val tracks by trackRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by audioDnaRepository.allProfiles.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(SearchMode.DNA) }
    var query by remember { mutableStateOf("") }
    var minBpm by remember { mutableFloatStateOf(60f) }
    var maxBpm by remember { mutableFloatStateOf(180f) }
    var key by remember { mutableStateOf(trNow("Any")) }
    var page by remember { mutableIntStateOf(1) }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    val axes = listOf(tr("Energy"), tr("Bass"), tr("Brightness"), tr("Atmosphere"), tr("Dynamics"), tr("Rhythm"))
    val values = remember { mutableStateOf(listOf(70, 70, 70, 70, 70, 70)) }

    LaunchedEffect(mode, query, minBpm, maxBpm, key, values.value, tracks.size, profiles.size) { page = 1 }
    val profileByUri = profiles.associateBy { it.trackUri }
    val target = values.value
    val results: List<SearchResult> = remember(mode, query, minBpm, maxBpm, key, target, tracks, profiles, seedUri) {
        val available = tracks.filter { it.isAvailable }
        when (mode) {
            SearchMode.TRACKS -> available
                .filter { query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) }
                .map { SearchResult(it) }
            SearchMode.DNA, SearchMode.SIMILAR -> available.mapNotNull { track ->
                val dna = profileByUri[track.uri] ?: return@mapNotNull null
                if (dna.bpm > 0 && (dna.bpm < minBpm || dna.bpm > maxBpm)) return@mapNotNull null
                if (key != "Any" && !dna.musicalKey.equals(key, true)) return@mapNotNull null
                val score = if (mode == SearchMode.SIMILAR) {
                    val seed = seedUri?.let(profileByUri::get)
                    if (seed == null || seed.trackUri == dna.trackUri) return@mapNotNull null
                    compareAudioDna(seed, dna).similarity.toInt()
                } else dnaTargetScore(dna, target)
                track to score
            }.sortedByDescending { it.second }.map { SearchResult(it.first, it.second) }
        }
    }
    val visible = results.take((page * 20).coerceAtMost(results.size))

    LazyColumn(
        Modifier.fillMaxSize().background(NothingBlack).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(tr("SMART SEARCH"), color = NothingWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchMode.values().forEach { item ->
                    FilterChip(selected = mode == item, onClick = { mode = item }, label = { Text(item.name) })
                }
            }
        }
        if (mode == SearchMode.TRACKS) {
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(tr("Search title or artist")) }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
            }
        } else {
            item {
                SectionCard(tr("TARGET SOUND")) {
                    DnaRadarChart(axes.zip(target), modifier = Modifier.fillMaxWidth().height(220.dp))
                    axes.forEachIndexed { index, label ->
                        Text("$label  ${target[index]}", color = NothingWhite, fontSize = 12.sp)
                        Slider(value = target[index].toFloat(), onValueChange = { next -> values.value = target.toMutableList().also { it[index] = next.toInt() } }, valueRange = 0f..100f, colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = NothingWhite, activeTrackColor = NothingRed))
                    }
                }
            }
            item {
                SectionCard(tr("AUDIO FILTERS")) {
                    Text("Minimum BPM  ${minBpm.toInt()}", color = NothingWhite, fontSize = 12.sp)
                    Slider(minBpm, { minBpm = it.coerceAtMost(maxBpm) }, valueRange = 40f..220f)
                    Text("Maximum BPM  ${maxBpm.toInt()}", color = NothingWhite, fontSize = 12.sp)
                    Slider(maxBpm, { maxBpm = it.coerceAtLeast(minBpm) }, valueRange = 40f..220f)
                    Text(tr("Musical key"), color = NothingGray, fontSize = 12.sp)
                    OutlinedTextField(key, { key = it.ifBlank { trNow("Any") } }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(trNow("Any")) })
                    Text(trNow("Reset filters"), color = NothingRed, modifier = Modifier.clickable { values.value = List(6) { 70 }; minBpm = 60f; maxBpm = 180f; key = trNow("Any") }.padding(top = 8.dp))
                }
            }
        }
        item {
            SectionCard(tr("SEARCH RESULTS")) {
                Text("${results.size} tracks · ${if (mode == SearchMode.TRACKS) "metadata" else "ranked by Audio DNA"}", color = NothingGray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { visible.firstOrNull()?.let { playback.playTrack(it.track, visible.map(SearchResult::track)) } }, colors = ButtonDefaults.buttonColors(containerColor = NothingRed), modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text(" Play all") }
                    Button(onClick = { scope.launch { val id = albumRepository.create(trNow("Smart Search"), null); visible.forEach { albumRepository.addTrack(id, it.track) }; savedMessage = trNow("Playlist saved") } }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.BookmarkBorder, null); Text(" Save") }
                }
            }
        }
        items(visible, key = { it.track.uri }) { result ->
            TrackResultRow(result, onPlay = { playback.playTrack(result.track, visible.map(SearchResult::track)) })
        }
        if (visible.size < results.size) item { Text(tr("Load more"), color = NothingRed, modifier = Modifier.fillMaxWidth().clickable { page++ }.padding(16.dp)) }
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.QueueMusic, null, tint = NothingRed); Text(" Send to Queue Builder", color = NothingWhite, modifier = Modifier.clickable(onClick = onOpenQueueBuilder).padding(10.dp)); Spacer(Modifier.weight(1f)); savedMessage?.let { Text(it, color = Color(0xFF61D095), fontSize = 11.sp) } } }
    }
}

@Composable private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = NothingSurface), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { Text(title, color = NothingWhite, fontWeight = FontWeight.Bold); content() }
    }
}

@Composable private fun TrackResultRow(result: SearchResult, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(NothingSurface, RoundedCornerShape(12.dp)).clickable(onClick = onPlay).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.PlayArrow, null, tint = NothingRed, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { Text(result.track.title, color = NothingWhite, fontWeight = FontWeight.SemiBold); Text(result.track.artist, color = NothingGray, fontSize = 12.sp) }
        result.match?.let { Text("$it%\nMATCH", color = NothingRed, fontSize = 11.sp) }
    }
}

private fun dnaTargetScore(profile: AudioDnaEntity, target: List<Int>): Int {
    val actual = listOf(profile.energy, profile.bass, profile.brightness, profile.atmospheric, profile.dynamic, profile.rhythmic)
    val distance = actual.zip(target).map { (a, b) -> abs(a - b) / 100f }.average().toFloat()
    return ((1f - distance).coerceIn(0f, 1f) * 100f).toInt()
}
