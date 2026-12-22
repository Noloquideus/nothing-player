package dev.noloquideus.nothingplayer.ui.player

import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSourceSheet(
    selected: LyricsSource,
    order: List<LyricsSource>,
    onSelected: (LyricsSource) -> Unit,
    onOrderChanged: (List<LyricsSource>) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NothingBlack) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            Spacer(Modifier.height(4.dp))
            order.forEach { source ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .clickable { onSelected(source); onDismiss() }
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(Modifier.size(32.dp), shape = RoundedCornerShape(8.dp), color = if (selected == source) NothingRed.copy(alpha = .18f) else NothingSurface) {
                        Text(source.glyph, modifier = Modifier.padding(6.dp), color = if (selected == source) NothingRed else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tr(source.title), style = MaterialTheme.typography.titleMedium)
                        Text(tr(source.subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected == source) Icon(Icons.Default.Check, "Selected", tint = NothingRed)
                    else if (source != LyricsSource.AUTO) Icon(Icons.Default.DragHandle, "Source order", tint = MaterialTheme.colorScheme.outline)
                }
            }
            TextButton(onClick = { onOrderChanged(order); onDismiss() }, modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(tr("AUTOMATIC SEARCH ORDER  ›"), color = NothingRed)
            }
        }
    }
}
