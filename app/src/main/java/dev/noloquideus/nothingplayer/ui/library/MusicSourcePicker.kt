package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.download.MusicSource

@Composable
fun MusicSourcePicker(selected: Set<MusicSource>, onChange: (Set<MusicSource>) -> Unit) {
    val all = MusicSource.entries.toSet()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = selected == all, onClick = { onChange(all) }, label = { Text("ALL") })
        MusicSource.entries.forEach { source ->
            FilterChip(
                selected = source in selected,
                onClick = {
                    onChange(if (selected == all) setOf(source) else if (source in selected) selected - source else selected + source)
                },
                label = { Text(source.label) },
            )
        }
    }
}
