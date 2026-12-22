package dev.noloquideus.nothingplayer.ui.network

import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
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
import dev.noloquideus.nothingplayer.data.AlbumRepository
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.dna.compareAudioDna
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private enum class NetworkMode(val title: String) { DNA(trNow("Audio DNA")), ARTIST(trNow("Artist")), BPM("BPM"), KEY(trNow("Key")) }
private data class NetworkNode(val track: Track, val profile: AudioDnaEntity?, val position: Offset, val group: String)
private data class NetworkEdge(val from: String, val to: String, val weight: Float)
private data class NetworkGraph(val nodes: List<NetworkNode>, val edges: List<NetworkEdge>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkScreen(trackRepository: TrackRepository, albumRepository: AlbumRepository, playback: PlaybackConnection, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tracks by trackRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val profiles by remember { AudioDnaRepository(context).allProfiles }.collectAsStateWithLifecycle(initialValue = emptyList())
    var mode by remember { mutableStateOf(NetworkMode.DNA) }
    var nodeLimit by remember { mutableIntStateOf(24) }
    var selectedUri by remember { mutableStateOf<String?>(null) }
    var showFilters by remember { mutableStateOf(false) }
    var showNodeLimit by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val playbackState by playback.state.collectAsStateWithLifecycle()
    val maxSelectableNodes = tracks.count(Track::isAvailable).coerceAtLeast(1)
    val effectiveNodeLimit = nodeLimit.coerceIn(1, maxSelectableNodes)
    val graph by produceState(NetworkGraph(emptyList(), emptyList()), tracks, profiles, mode, effectiveNodeLimit) {
        value = withContext(Dispatchers.Default) { buildGraph(tracks, profiles, mode, effectiveNodeLimit) }
    }
    val selectedNode = graph.nodes.firstOrNull { it.track.uri == selectedUri }
    val cluster = selectedNode?.let { node -> connectedCluster(node.track.uri, graph) }.orEmpty()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(tr("NETWORK"), color = NothingWhite, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(10.dp)).background(NothingBlack).padding(8.dp)) {
                Canvas(
                    Modifier.fillMaxSize()
                        .transformable(rememberTransformableState { zoomChange, panChange, rotationChange ->
                            zoom = (zoom * zoomChange).coerceIn(.65f, 2.4f)
                            pan += panChange
                            rotation += rotationChange
                        })
                        .pointerInput(graph, zoom, rotation, pan) {
                            detectTapGestures { tap ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val local = (tap - center - pan) / zoom
                                val radians = -rotation * Math.PI.toFloat() / 180f
                                val point = Offset(local.x * cos(radians) - local.y * sin(radians), local.x * sin(radians) + local.y * cos(radians))
                                graph.nodes.minByOrNull { (it.position - point).getDistance() }
                                    ?.takeIf { (it.position - point).getDistance() < 58.dp.toPx() }
                                    ?.let { selectedUri = it.track.uri }
                            }
                        },
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val byUri = graph.nodes.associateBy { it.track.uri }
                    withTransform({ translate(center.x + pan.x, center.y + pan.y); rotate(rotation); scale(zoom, zoom) }) {
                        graph.edges.forEach { edge ->
                            val a = byUri[edge.from]?.position ?: return@forEach
                            val b = byUri[edge.to]?.position ?: return@forEach
                            drawLine(NothingSurfaceHigh.copy(alpha = (.12f + edge.weight * .42f).coerceIn(.12f, .55f)), a, b, (0.7f + edge.weight * 1.4f).dp.toPx())
                        }
                        graph.nodes.forEach { node ->
                            val radius = (5f + node.track.playCount.coerceAtMost(30) / 30f * 9f)
                            val active = node.track.uri == (playbackState.currentMediaId ?: selectedUri)
                            drawCircle(if (active) NothingRed else NothingWhite.copy(alpha = .82f), radius, node.position)
                            if (active) drawCircle(NothingRed.copy(alpha = .25f), radius * 2.4f, node.position)
                        }
                    }
                }
            }
            selectedNode?.let { node ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(node.track.title, maxLines = 1)
                        Text("${node.track.artist} · ${node.group} · ${node.profile?.musicalKey ?: "DNA unavailable"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    IconButton(onClick = { playback.playTrack(node.track, listOf(node.track)) }) { Icon(Icons.Default.PlayArrow, tr("Play")) }
                    TextButton(enabled = cluster.size > 1, onClick = {
                        scope.launch {
                            val id = albumRepository.create("Network · ${node.group}", null)
                            cluster.forEach { albumRepository.addTrack(id, it) }
                            Toast.makeText(context, "Playlist created: ${cluster.size} tracks", Toast.LENGTH_SHORT).show()
                        }
                    }) { Icon(Icons.Default.QueueMusic, null); Spacer(Modifier.width(4.dp)); Text(tr("CREATE")) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showFilters = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FilterList, null); Spacer(Modifier.width(6.dp)); Text("FILTERS · ${mode.title}")
                }
                OutlinedButton(onClick = { showNodeLimit = true }, modifier = Modifier.weight(1f)) { Text("NODES · ${effectiveNodeLimit}") }
            }
        }
    }
    if (showFilters) {
        ModalBottomSheet(onDismissRequest = { showFilters = false }, containerColor = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("GROUP NETWORK BY"), style = MaterialTheme.typography.titleMedium)
                NetworkMode.values().forEach { item ->
                    FilterChip(selected = mode == item, onClick = { mode = item; showFilters = false }, label = { Text(item.title) }, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
    if (showNodeLimit) {
        ModalBottomSheet(onDismissRequest = { showNodeLimit = false }, containerColor = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("NUMBER OF TRACKS"), style = MaterialTheme.typography.titleMedium)
                Text("${effectiveNodeLimit} tracks will participate in the network", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = effectiveNodeLimit.toFloat(),
                    onValueChange = { nodeLimit = it.roundToInt().coerceIn(1, maxSelectableNodes) },
                    valueRange = 1f..maxSelectableNodes.toFloat(),
                    steps = (maxSelectableNodes - 1).coerceAtLeast(0),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("1")
                    Text("$maxSelectableNodes")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

private fun buildGraph(tracks: List<Track>, profiles: List<AudioDnaEntity>, mode: NetworkMode, maxNodes: Int): NetworkGraph {
    val available = tracks.filter(Track::isAvailable).take(maxNodes.coerceIn(1, tracks.count(Track::isAvailable).coerceAtLeast(1)))
    val byUri = profiles.asSequence()
        .filter { profile -> available.any { track -> track.uri == profile.trackUri && AudioDnaRepository.sourceHash(track) == profile.sourceHash } }
        .associateBy { it.trackUri }
    val groups = available.associateWith { track ->
        val profile = byUri[track.uri]
        when (mode) {
            NetworkMode.DNA -> profile?.mood ?: trNow("Unanalyzed")
            NetworkMode.ARTIST -> track.artist.ifBlank { trNow("Unknown") }
            NetworkMode.BPM -> profile?.bpm?.let { "${it / 20 * 20}" } ?: trNow("Unknown")
            NetworkMode.KEY -> profile?.musicalKey ?: trNow("Unknown")
        }
    }
    val positions = available.mapIndexed { index, _ ->
        val angle = index.toFloat() / available.size.coerceAtLeast(1) * (2f * Math.PI.toFloat())
        Offset(cos(angle) * 230f, sin(angle) * 170f)
    }.toMutableList()
    val edges = mutableListOf<NetworkEdge>()
    for (i in available.indices) for (j in i + 1 until available.size) {
        val a = byUri[available[i].uri]
        val b = byUri[available[j].uri]
        val weight = when (mode) {
            NetworkMode.DNA -> if (a != null && b != null) compareAudioDna(a, b).let { if (it.coverage >= .55f) it.similarity / 100f else 0f } else 0f
            else -> if (groups[available[i]] == groups[available[j]] && groups[available[i]] != "Unknown") 0.78f else 0f
        }
        if (weight >= .54f) edges += NetworkEdge(available[i].uri, available[j].uri, weight)
    }
    // Keep the graph readable for large libraries: retain only the strongest
    // local connections per node instead of drawing an O(N²) hairball.
    val retained = edges.groupBy { it.from }.flatMap { (_, values) -> values.sortedByDescending(NetworkEdge::weight).take(8) } +
        edges.groupBy { it.to }.flatMap { (_, values) -> values.sortedByDescending(NetworkEdge::weight).take(8) }
    val visibleEdges = retained.distinctBy { setOf(it.from, it.to) }
    val indexByUri = available.mapIndexed { index, track -> track.uri to index }.toMap()
    repeat(80) {
        val forces = MutableList(available.size) { Offset.Zero }
        for (i in available.indices) for (j in i + 1 until available.size) {
            val delta = positions[i] - positions[j]
            val distance = delta.getDistance().coerceAtLeast(12f)
            val force = delta / distance * (2600f / (distance * distance))
            forces[i] += force; forces[j] -= force
        }
        visibleEdges.forEach { edge ->
            val i = indexByUri[edge.from] ?: return@forEach
            val j = indexByUri[edge.to] ?: return@forEach
            if (i < 0 || j < 0) return@forEach
            val delta = positions[j] - positions[i]
            val distance = delta.getDistance().coerceAtLeast(1f)
            val target = 78f + (1f - edge.weight) * 90f
            val force = delta / distance * ((distance - target) * .012f * edge.weight)
            forces[i] += force; forces[j] -= force
        }
        positions.indices.forEach { index ->
            val force = forces[index]
            positions[index] = positions[index] + Offset(force.x.coerceIn(-7f, 7f), force.y.coerceIn(-7f, 7f))
        }
    }
    return NetworkGraph(available.mapIndexed { index, track -> NetworkNode(track, byUri[track.uri], positions[index], groups[track] ?: trNow("Unknown")) }, visibleEdges)
}

private fun connectedCluster(uri: String, graph: NetworkGraph): List<Track> {
    val adjacency = mutableMapOf<String, MutableSet<String>>()
    graph.edges.forEach { edge ->
        adjacency.getOrPut(edge.from) { mutableSetOf() }.add(edge.to)
        adjacency.getOrPut(edge.to) { mutableSetOf() }.add(edge.from)
    }
    val visited = mutableSetOf(uri)
    val pending = ArrayDeque<String>().apply { add(uri) }
    while (pending.isNotEmpty()) {
        adjacency[pending.removeFirst()].orEmpty().forEach { neighbor -> if (visited.add(neighbor)) pending.addLast(neighbor) }
    }
    return graph.nodes.filter { it.track.uri in visited }.map { it.track }
}
