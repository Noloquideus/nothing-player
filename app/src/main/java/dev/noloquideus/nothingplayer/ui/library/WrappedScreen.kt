package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import java.util.concurrent.TimeUnit

@Composable
fun WrappedScreen(tracks: List<Track>, onBack: () -> Unit) {
    val listenedMs = tracks.sumOf(Track::totalPlayedMs)
    val top = tracks.maxByOrNull { it.playCount }
    val topArtist = tracks.groupingBy { it.artist }.eachCount().maxByOrNull { it.value }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            NothingDotTitle("WRAPPED")
            TextButton(onClick = onBack) { Text("CLOSE", color = NothingRed) }
        }
        Text("YOUR LOCAL YEAR IN MUSIC", style = MaterialTheme.typography.labelLarge, color = NothingRed)
        Stat("Listening time", "%dh %02dm".format(TimeUnit.MILLISECONDS.toHours(listenedMs), TimeUnit.MILLISECONDS.toMinutes(listenedMs) % 60))
        Stat("Tracks in library", tracks.size.toString())
        Stat("Top track", top?.title ?: "No plays yet")
        Stat("Top artist", topArtist?.key ?: "No plays yet")
        Stat("Most played count", (top?.playCount ?: 0).toString())
        Text("Everything is calculated on this device. Nothing is uploaded.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun Stat(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}
