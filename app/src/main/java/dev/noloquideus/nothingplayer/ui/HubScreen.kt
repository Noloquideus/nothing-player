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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenQueueBuilder: () -> Unit,
    onOpenDoctor: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSmartSearch: () -> Unit,
    onOpenAcousticLab: () -> Unit,
    onOpenDspPerformance: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text("HUB", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("QUEUE BUILDER", "Create and edit playback queues", Icons.Default.QueueMusic, Modifier.weight(1f), onOpenQueueBuilder)
                HubTile("LISTENING STATS", "History, sessions and tracks", Icons.Default.GraphicEq, Modifier.weight(1f), onOpenWrapped)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("BACKUP & RECOVERY", "Protect the local library", Icons.Default.Backup, Modifier.weight(1f), onOpenBackup)
                HubTile("ONLINE LISTENING", "Remote sources", Icons.Default.Language, Modifier.weight(1f), onOpenRemote)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("LIBRARY DOCTOR", "Check library health", Icons.Default.Build, Modifier.weight(1f), onOpenDoctor)
                HubTile("SMART SEARCH", "Search the whole library", Icons.Default.Search, Modifier.weight(1f), onOpenSmartSearch)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("ACOUSTIC LAB", "Device profiles and correction", Icons.Default.Tune, Modifier.weight(1f), onOpenAcousticLab)
                HubTile("DSP PERFORMANCE", "Realtime budget and underruns", Icons.Default.Speed, Modifier.weight(1f), onOpenDspPerformance)
            }
        }
    }
}

@Composable
private fun HubTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.background(Color(0xFF171717), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(16.dp).then(modifier).aspectRatio(1f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, title, tint = NothingRed, modifier = Modifier.size(28.dp))
        Text(title, color = Color.White, style = MaterialTheme.typography.titleSmall)
        Text(subtitle, color = Color(0xFF9A9A9A), fontSize = 11.sp)
    }
}


