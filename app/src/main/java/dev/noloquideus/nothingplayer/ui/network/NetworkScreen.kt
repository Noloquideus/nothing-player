package dev.noloquideus.nothingplayer.ui.network

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import kotlin.math.cos
import kotlin.math.sin

private enum class NetworkMode(val title: String) { DNA("Audio DNA"), ARTIST("Artist"), BPM("BPM"), KEY("Key") }
private data class NetworkNode(val track: Track, val profile: AudioDnaEntity?, val position: Offset, val group: String)

@Composable
fun NetworkScreen(trackRepository: TrackRepository, playback: PlaybackConnection, onBack: () -> Unit) {
    val context = LocalContext.current
    val tracks by trackRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by remember { AudioDnaRepository(context).allProfiles }.collectAsStateWithLifecycle(initialValue = emptyList())
    var mode by remember { mutableStateOf(NetworkMode.DNA) }
    var selectedUri by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val playbackState by playback.state.collectAsStateWithLifecycle()
    val currentUri = playbackState.currentMediaId
    val nodes = remember(tracks, profiles, mode) { buildNodes(tracks, profiles, mode) }
    val groups = remember(nodes) { nodes.groupBy { it.group }.values.toList() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                NothingDotTitle("NETWORK", compact = false)
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF050505)).padding(8.dp),
            ) {
                Canvas(
                    Modifier.fillMaxSize()
                        .transformable(rememberTransformableState { zoomChange, panChange, rotationChange ->
                            zoom = (zoom * zoomChange).coerceIn(.65f, 2.4f)
                            pan += panChange
                            rotation += rotationChange
                        })
                        .pointerInput(nodes, zoom, rotation, pan) {
                            detectTapGestures { tap ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val local = (tap - center - pan) / zoom
                                val radians = -rotation * Math.PI.toFloat() / 180f
                                val transformed = Offset(
                                    local.x * cos(radians) - local.y * sin(radians),
                                    local.x * sin(radians) + local.y * cos(radians),
                                )
                                nodes.minByOrNull { (it.position - transformed).getDistance() }
                                    ?.takeIf { (it.position - transformed).getDistance() < 54.dp.toPx() }
                                    ?.let { selectedUri = it.track.uri; playback.playTrack(it.track, listOf(it.track)) }
                            }
                        },
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    withTransform({
                        translate(center.x + pan.x, center.y + pan.y)
                        rotate(rotation)
                        scale(zoom, zoom)
                    }) {
                        groups.forEach { group ->
                            group.zipWithNext().forEach { (a, b) ->
                                drawLine(NothingSurfaceHigh.copy(alpha = .38f), a.position, b.position, 1.dp.toPx())
                            }
                        }
                        nodes.forEach { node ->
                            val radius = (5f + (node.track.playCount.coerceAtMost(30) / 30f) * 9f)
                            val active = node.track.uri == (currentUri ?: selectedUri)
                            drawCircle(if (active) NothingRed else NothingWhite.copy(alpha = .78f), radius, node.position)
                            if (active) drawCircle(NothingRed.copy(alpha = .25f), radius * 2.3f, node.position)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("SELECT A NODE", style = MaterialTheme.typography.labelSmall, color = NothingWhite)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NetworkMode.values().forEach { item ->
                    FilterChip(selected = mode == item, onClick = { mode = item }, label = { Text(item.title) })
                }
            }
        }
    }
}

private fun buildNodes(tracks: List<Track>, profiles: List<AudioDnaEntity>, mode: NetworkMode): List<NetworkNode> {
    val byUri = profiles.associateBy { it.trackUri }
    val available = tracks.filter(Track::isAvailable).take(48)
    val grouped = available.groupBy { track ->
        val profile = byUri[track.uri]
        when (mode) {
            NetworkMode.DNA -> profile?.mood ?: "Unanalyzed"
            NetworkMode.ARTIST -> track.artist.ifBlank { "Unknown" }
            NetworkMode.BPM -> profile?.bpm?.let { "${it / 20 * 20}" } ?: "Unknown"
            NetworkMode.KEY -> profile?.musicalKey ?: "Unknown"
        }
    }.entries.toList()
    val result = mutableListOf<NetworkNode>()
    grouped.forEachIndexed { groupIndex, entry ->
        val groupAngle = groupIndex.toFloat() / grouped.size.coerceAtLeast(1) * (2f * Math.PI.toFloat())
        val groupCenter = Offset(cos(groupAngle) * 220f, sin(groupAngle) * 150f)
        entry.value.forEachIndexed { index, track ->
            val angle = index.toFloat() / entry.value.size.coerceAtLeast(1) * (2f * Math.PI.toFloat())
            val radius = 30f + (index % 3) * 24f
            result += NetworkNode(track, byUri[track.uri], groupCenter + Offset(cos(angle) * radius, sin(angle) * radius), entry.key)
        }
    }
    val center = Offset(0f, 0f)
    return result.map { it.copy(position = it.position + center) }
}
