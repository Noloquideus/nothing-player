package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.data.ListeningSessionEntity
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(
    trackRepository: TrackRepository,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    var statsOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    val sessions by trackRepository.listeningSessions.collectAsStateWithLifecycle(initialValue = emptyList())
    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹  BACK", color = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text("HUB", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("QUEUE BUILDER", "Random · Discovery · DNA · Harmony", Icons.Default.QueueMusic, Modifier.weight(1f)) { queueOpen = true }
                HubTile("LISTENING STATS", "Sessions, days and tracks", Icons.Default.GraphicEq, Modifier.weight(1f)) { statsOpen = true }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("BACKUP & RECOVERY", "Protect the local library", Icons.Default.Backup, Modifier.weight(1f), onOpenSettings)
                HubTile("ONLINE LISTENING", "Remote sources", Icons.Default.Language, Modifier.weight(1f), onOpenRemote)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("LIBRARY DOCTOR", "Check library health", Icons.Default.Build, Modifier.weight(1f), onOpenLibrary)
                HubTile("SMART SEARCH", "Search the whole library", Icons.Default.Search, Modifier.weight(1f), onOpenLibrary)
            }
        }
    }
    if (queueOpen) {
        ModalBottomSheet(onDismissRequest = { queueOpen = false }, containerColor = Color(0xFF151515)) {
            Text("QUEUE BUILDER", color = Color.White, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
            QueueAction("Random", "Shuffle all library tracks") { queueOpen = false; playerViewModel.startRandomQueue() }
            QueueAction("Discovery", "Least-played tracks first") { queueOpen = false; playerViewModel.startDiscoveryQueue() }
            QueueAction("DNA queue", "Build from acoustic similarity") { queueOpen = false; playerViewModel.startDnaQueue() }
            QueueAction("Harmony", "Build from compatible keys") { queueOpen = false; playerViewModel.startHarmonyQueue() }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (statsOpen) ListeningStatisticsScreen(sessions, onBack = { statsOpen = false })
}

@Composable
private fun HubTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.background(Color(0xFF171717), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(16.dp).then(modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, title, tint = NothingRed, modifier = Modifier.size(28.dp))
        Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
        Text(subtitle, color = Color(0xFF9A9A9A), fontSize = 11.sp)
    }
}

@Composable
private fun QueueAction(title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Tune, null, tint = NothingRed, modifier = Modifier.size(24.dp))
        Column(Modifier.padding(start = 14.dp)) {
            Text(title, color = Color.White)
            Text(subtitle, color = Color(0xFF969696), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ListeningStatisticsScreen(sessions: List<ListeningSessionEntity>, onBack: () -> Unit) {
    val weekdayNames = listOf("—", "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    Column(Modifier.fillMaxSize().background(Color.Black).padding(20.dp)) {
        TextButton(onClick = onBack) { Text("‹  BACK", color = NothingRed) }
        Text("LISTENING SESSIONS", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        StatPanel("BY WEEKDAY") {
            (1..7).forEach { day ->
                val count = sessions.count { it.weekday == day }
                StatRow(weekdayNames[day], count.toString())
            }
        }
        Spacer(Modifier.height(12.dp))
        StatPanel("BY TIME") {
            val hours = sessions.groupingBy { it.hourOfDay }.eachCount().toList().sortedBy { it.first }
            if (hours.isEmpty()) Text("No sessions yet", color = Color(0xFF888888))
            else hours.forEach { (hour, count) -> StatRow("${hour.toString().padStart(2, '0')}:00", count.toString()) }
        }
        Spacer(Modifier.height(12.dp))
        StatPanel("TRACKS PLAYED") {
            val tracks = sessions.groupingBy { it.trackUri }.eachCount().toList().sortedByDescending { it.second }.take(12)
            if (tracks.isEmpty()) Text("No sessions yet", color = Color(0xFF888888))
            else tracks.forEach { (uri, count) ->
                val row = sessions.first { it.trackUri == uri }
                StatRow("${row.title} · ${row.artist}", count.toString())
            }
        }
    }
}

@Composable private fun StatPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color(0xFF171717), RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = NothingRed, fontSize = 11.sp)
        content()
    }
}

@Composable private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, maxLines = 1)
        Text(value, color = Color(0xFFBDBDBD))
    }
}
