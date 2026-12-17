package dev.noloquideus.nothingplayer.ui.dna

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.dna.DnaComparison
import dev.noloquideus.nothingplayer.dna.compareAudioDna
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.components.NothingOutlineCard
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal enum class AudioDnaView { OVERVIEW, COMPARE, SPECTROGRAM, STRUCTURE }

@Composable
internal fun AudioDnaModeTabs(active: AudioDnaView, onSelect: (AudioDnaView) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            AudioDnaView.OVERVIEW to "DNA",
            AudioDnaView.COMPARE to "COMPARE",
            AudioDnaView.SPECTROGRAM to "SPECTRUM",
            AudioDnaView.STRUCTURE to "STRUCTURE",
        ).forEach { (mode, label) ->
            TextButton(
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = if (active == mode) NothingRed else Color.White),
            ) { Text(label, fontSize = 10.sp, letterSpacing = 0.8.sp, maxLines = 1) }
        }
    }
}

@Composable
internal fun AudioDnaCompareView(
    firstTrack: Track?,
    first: AudioDnaEntity,
    tracks: List<Track>,
    profiles: List<AudioDnaEntity>,
    onOpenTrack: (String) -> Unit,
) {
    val candidates = remember(tracks, profiles, first.trackUri) {
        val validUris = profiles.asSequence()
            .filter { profile -> tracks.any { it.uri == profile.trackUri && it.isAvailable && profile.sourceHash == AudioDnaRepository.sourceHash(it) } }
            .map { it.trackUri }
            .toSet()
        tracks.filter { it.uri != first.trackUri && it.uri in validUris && it.isAvailable }
    }
    var selectedUri by remember(first.trackUri, candidates) { mutableStateOf(candidates.firstOrNull()?.uri) }
    var chooserOpen by remember { mutableStateOf(false) }
    val secondTrack = tracks.firstOrNull { it.uri == selectedUri }
    val second = profiles.firstOrNull { it.trackUri == selectedUri }
    val comparison = second?.let { compareAudioDna(first, it) }

    NothingOutlineCard {
        DnaSectionTitleForViews("DNA COMPARE")
        Text("Compare two analyzed tracks offline", fontSize = 12.sp, color = Color.Gray)
        Spacer(Modifier.height(8.dp))
        CompareTrackRow(firstTrack, "A", onOpenTrack)
        TextButton(onClick = { chooserOpen = true }, enabled = candidates.isNotEmpty()) {
            Text(if (secondTrack == null) "SELECT TRACK B" else "CHANGE TRACK B", color = NothingRed, letterSpacing = 1.sp)
        }
        if (secondTrack != null) CompareTrackRow(secondTrack, "B", onOpenTrack)
        else EmptyDnaState("Analyze another available track to compare it here")
    }
    if (comparison != null && secondTrack != null) {
        DnaComparisonCard(comparison)
        DnaComparisonRadar(first, second!!)
        DnaMetricTable(comparison)
    }
    if (chooserOpen) {
        AlertDialog(
            onDismissRequest = { chooserOpen = false },
            title = { Text("SELECT TRACK B") },
            text = {
                LazyColumn(Modifier.height(300.dp)) {
                    items(candidates, key = { it.uri }, contentType = { "track" }) { candidate ->
                        Row(
                            Modifier.fillMaxWidth().clickable { selectedUri = candidate.uri; chooserOpen = false }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkImage(candidate.artwork, "Cover", Modifier.size(42.dp), 42.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(candidate.artist, fontSize = 12.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chooserOpen = false }) { Text("CLOSE") } },
        )
    }
}

@Composable
private fun CompareTrackRow(track: Track?, label: String, onOpenTrack: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = track != null) { track?.let { onOpenTrack(it.uri) } }.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = NothingRed, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
        ArtworkImage(track?.artwork, "Cover", Modifier.size(44.dp), 44.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(track?.title ?: "Current track", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track?.artist.orEmpty(), color = Color.Gray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DnaComparisonCard(comparison: DnaComparison) {
    NothingOutlineCard {
        DnaSectionTitleForViews("COMPARISON")
        DnaViewMetric("SIMILARITY", "${comparison.similarity.toInt()}%")
        DnaViewMetric("HARMONIC COMPATIBILITY", if (comparison.harmonicKnown) "${(comparison.harmonicCompatibility * 100).toInt()}% · conf ${(comparison.harmonicConfidence * 100).toInt()}%" else "Unknown")
        DnaViewMetric("TEMPO DIFFERENCE", if (comparison.tempoKnown) "${comparison.tempoDifference} BPM · conf ${(comparison.tempoConfidence * 100).toInt()}%" else "Unknown")
        DnaViewMetric("COVERAGE", "${(comparison.coverage * 100).toInt()}%")
        DnaViewMetric("LOUDNESS DIFFERENCE", if (comparison.loudnessDifference == 0f) "Unknown" else String.format(java.util.Locale.US, "%.1f LUFS", comparison.loudnessDifference))
    }
}

@Composable
private fun DnaComparisonRadar(first: AudioDnaEntity, second: AudioDnaEntity) {
    NothingOutlineCard {
        DnaSectionTitleForViews("DNA PROFILE")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(230.dp)) { ComparisonRadar(first, second, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f).align(Alignment.CenterVertically)) {
                Text("A", color = NothingRed, fontWeight = FontWeight.Bold)
                Text("Current track", fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text("B", color = Color.LightGray, fontWeight = FontWeight.Bold)
                Text("Selected track", fontSize = 12.sp)
            }
        }
        Text("Energy · Bass · Brightness · Warmth · Dynamic · Rhythm · Atmosphere", fontSize = 10.sp, color = Color.Gray)
    }
}

@Composable
private fun ComparisonRadar(first: AudioDnaEntity, second: AudioDnaEntity, modifier: Modifier) {
    val a = listOf(first.energy, first.bass, first.brightness, first.warmth, first.dynamic, first.rhythmic, first.atmospheric)
    val b = listOf(second.energy, second.bass, second.brightness, second.warmth, second.dynamic, second.rhythmic, second.atmospheric)
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = min(size.width, size.height) * .38f
        fun point(index: Int, value: Int): Offset {
            val angle = -PI / 2 + index * 2 * PI / 7
            return Offset(center.x + (radius * value / 100f * cos(angle)).toFloat(), center.y + (radius * value / 100f * sin(angle)).toFloat())
        }
        for (ring in 1..4) {
            val path = Path()
            repeat(7) { i ->
                val p = point(i, ring * 25)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, Color.Gray.copy(alpha = .4f), style = Stroke(1.dp.toPx()))
        }
        fun drawProfile(values: List<Int>, color: Color) {
            val path = Path()
            values.forEachIndexed { i, value ->
                val p = point(i, value)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            drawPath(path, color.copy(alpha = .16f))
            drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
        drawProfile(a, NothingRed)
        drawProfile(b, Color.LightGray)
    }
}

@Composable
private fun DnaMetricTable(comparison: DnaComparison) {
    NothingOutlineCard {
        DnaSectionTitleForViews("METRICS")
        comparison.metricDifferences.forEach { metric ->
            DnaViewMetric(metric.metric, "A ${metric.firstValue.toInt()} · B ${metric.secondValue.toInt()} · Δ ${metric.difference.times(100).toInt()}%")
        }
    }
}

@Composable
internal fun AudioDnaSpectrogramView(profile: AudioDnaEntity) {
    val bands = remember(profile.spectralBandsJson) { parseSpectralBands(profile.spectralBandsJson) }
    NothingOutlineCard {
        DnaSectionTitleForViews("SPECTROGRAM")
        Text("Offline spectral power profile", fontSize = 12.sp, color = Color.Gray)
        if (bands.isEmpty()) EmptyDnaState("Spectrogram data is not available. Re-run Audio DNA analysis.")
        else {
            Canvas(Modifier.fillMaxWidth().height(190.dp).padding(top = 12.dp)) {
                val columns = bands.size
                val cellWidth = size.width / columns
                val rows = 16
                bands.forEachIndexed { column, value ->
                    val normalized = (value / max(1.0, bands.maxOrNull() ?: 1.0)).toFloat()
                    for (row in 0 until rows) {
                        val threshold = (rows - row).toFloat() / rows
                        if (normalized >= threshold * .72f) {
                            val alpha = (.20f + normalized * .75f) * (1f - row / (rows * 3f))
                            drawCircle(NothingRed.copy(alpha = alpha.coerceIn(.18f, .92f)), min(cellWidth, size.height / rows) * .24f, Offset((column + .5f) * cellWidth, (row + .5f) * size.height / rows))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("20 Hz", fontSize = 10.sp, color = Color.Gray)
                Text("20 kHz", fontSize = 10.sp, color = Color.Gray)
            }
            Text("Stored analyzer output contains a spectral profile, not time-sliced STFT frames yet.", fontSize = 11.sp, color = Color.Gray)
        }
    }
}

@Composable
internal fun AudioDnaStructureView(profile: AudioDnaEntity) {
    val sections = remember(profile.structureJson) { parseStructure(profile.structureJson) }
    NothingOutlineCard {
        DnaSectionTitleForViews("TRACK STRUCTURE")
        Text("Detected sections from Audio DNA", fontSize = 12.sp, color = Color.Gray)
        if (sections.isEmpty()) EmptyDnaState("Track structure is not available for this analysis.")
        else {
            sections.forEachIndexed { index, section ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(NothingRed, RoundedCornerShape(4.dp)))
                    Spacer(Modifier.width(10.dp))
                    Text(section.label.ifBlank { "Section ${index + 1}" }, Modifier.weight(1f))
                    Text("${section.startMs / 1000}s – ${section.endMs / 1000}s", fontSize = 12.sp, color = Color.Gray)
                }
                if (index != sections.lastIndex) HorizontalDivider(color = NothingSurfaceHigh)
            }
        }
    }
}

internal data class StructureSection(val label: String, val startMs: Long, val endMs: Long)

internal fun parseSpectralBands(raw: String?): List<Double> = raw.orEmpty().split(',').mapNotNull { it.trim().toDoubleOrNull()?.takeIf { value -> value.isFinite() && value >= 0.0 } }

internal fun parseStructure(raw: String?): List<StructureSection> = runCatching {
    if (raw.isNullOrBlank()) return@runCatching emptyList()
    val value = raw.trim()
    val array = if (value.startsWith("[")) JSONArray(value) else JSONObject(value).optJSONArray("sections") ?: return@runCatching emptyList()
    buildList {
        for (index in 0 until array.length()) {
            val item = runCatching { array.get(index) as? JSONObject }.getOrNull() ?: continue
            val start = item.longValue("startMs") ?: item.longValue("start") ?: -1L
            val end = item.longValue("endMs") ?: item.longValue("end") ?: -1L
            if (start >= 0L && end > start) add(StructureSection(item.optString("label", item.optString("name", "")), start, end))
        }
    }
}.getOrDefault(emptyList())

private fun JSONObject.longValue(key: String): Long? = when (val value = opt(key)) {
    is Number -> value.toLong()
    is String -> value.toLongOrNull()
    else -> null
}

@Composable
private fun EmptyDnaState(message: String) { Text(message, Modifier.padding(vertical = 12.dp), color = Color.Gray, fontSize = 12.sp) }

@Composable
private fun DnaSectionTitleForViews(title: String) { NothingDotTitle(title, compact = true) }

@Composable
private fun DnaViewMetric(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.sp, letterSpacing = 1.sp, color = Color.Gray)
        Text(value, fontSize = 14.sp)
    }
}
