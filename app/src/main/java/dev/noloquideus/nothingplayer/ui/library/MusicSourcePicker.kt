package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurfaceHigh

@Composable
fun MusicSourcePicker(selected: Set<MusicSource>, onChange: (Set<MusicSource>) -> Unit) {
    val all = MusicSource.entries.toSet()
    val colors = FilterChipDefaults.filterChipColors(
        containerColor = NothingSurfaceHigh,
        selectedContainerColor = NothingRed,
        selectedLabelColor = LocalDesignState.current.active.accentText,
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FilterChip(selected = selected == all, onClick = { onChange(all) }, label = { Text("ALL") }, colors = colors)
        MusicSource.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { source ->
                    FilterChip(
                        selected = selected != all && source in selected,
                        onClick = {
                            onChange(if (selected == all) setOf(source) else if (source in selected) selected - source else selected + source)
                        },
                        label = { Text(source.label) },
                        colors = colors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
