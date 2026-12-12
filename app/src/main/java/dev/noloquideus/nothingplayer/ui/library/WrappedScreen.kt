package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.data.ListeningDayEntity
import dev.noloquideus.nothingplayer.data.ListeningPeriod
import dev.noloquideus.nothingplayer.data.ListeningStats
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.NothingDotTitle
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import java.time.LocalDate

@Composable
fun WrappedScreen(tracks: List<Track>, days: List<ListeningDayEntity>, onBack: () -> Unit) {
    val today = LocalDate.now()
    val currentYear = today.year
    val earliest = days.minOfOrNull { LocalDate.ofEpochDay(it.day).year } ?: currentYear
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var selectedPeriod by remember { mutableIntStateOf(0) }
    val periods = listOf("ВСЕГО", "НЕДЕЛЯ", "МЕСЯЦ", "ГОД")
    val selectedRows = when (selectedPeriod) {
        1 -> ListeningStats.week(days, today)
        2 -> ListeningStats.month(days, today)
        3 -> ListeningStats.year(days, selectedYear)
        else -> days
    }
    val period = ListeningPeriod.from(selectedRows)
    val totalMs = if (selectedPeriod == 0) maxOf(period.milliseconds, tracks.sumOf { it.totalPlayedMs }) else period.milliseconds
    val rankedTracks = selectedRows.groupBy { it.trackUri }.values
        .map { rows -> rows.first().title to rows.sumOf { it.playedMs } }
        .sortedByDescending { it.second }.take(5)
    val topTracks = if (selectedPeriod == 0 && rankedTracks.isEmpty()) tracks.filter { it.playCount > 0 }
        .sortedByDescending { it.totalPlayedMs }.take(5).map { it.title to it.totalPlayedMs } else rankedTracks
    val rankedArtists = selectedRows.groupBy { it.artist }.mapValues { it.value.sumOf(ListeningDayEntity::playedMs) }
        .toList().sortedByDescending { it.second }.take(5)
    val topArtists = if (selectedPeriod == 0 && rankedArtists.isEmpty()) tracks.filter { it.playCount > 0 }
        .groupBy { it.artist }.mapValues { it.value.sumOf(Track::totalPlayedMs) }
        .toList().sortedByDescending { it.second }.take(5) else rankedArtists
    val listenedTracks = if (selectedPeriod == 0) maxOf(period.tracks, tracks.count { it.playCount > 0 }) else period.tracks
    val artistsCount = if (selectedPeriod == 0) maxOf(selectedRows.map { it.artist }.distinct().size, tracks.filter { it.playCount > 0 }.map { it.artist }.distinct().size)
        else selectedRows.map { it.artist }.distinct().size
    val bars = when (selectedPeriod) {
        1 -> (0..6).map { offset -> selectedRows.filter { it.day == today.minusDays((6 - offset).toLong()).toEpochDay() }.sumOf { it.playedMs } }
        2 -> (1..today.lengthOfMonth()).map { day -> selectedRows.filter { LocalDate.ofEpochDay(it.day).dayOfMonth == day }.sumOf { it.playedMs } }
        3 -> (1..12).map { month -> selectedRows.filter { LocalDate.ofEpochDay(it.day).monthValue == month }.sumOf { it.playedMs } }
        else -> (0..11).map { offset -> selectedRows.filter { LocalDate.ofEpochDay(it.day).monthValue == today.minusMonths((11 - offset).toLong()).monthValue && LocalDate.ofEpochDay(it.day).year == today.minusMonths((11 - offset).toLong()).year }.sumOf { it.playedMs } }
    }
    Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack) { Text("‹  НАЗАД", color = NothingRed) }
        NothingDotTitle("LISTENING", compact = true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            periods.forEachIndexed { index, label ->
                val active = selectedPeriod == index
                Box(Modifier.weight(1f).background(if (active) Color(0xFFF4F4F4) else Color(0xFF202020), RoundedCornerShape(18.dp))
                    .clickable { selectedPeriod = index }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 10.sp, color = if (active) Color.Black else Color.White)
                }
            }
        }
        if (selectedPeriod == 3) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedYear = (selectedYear - 1).coerceAtLeast(earliest) }) { Text("‹", color = Color.White, fontSize = 22.sp) }
                Text(if (selectedYear == currentYear) "$selectedYear · ИДЁТ" else "$selectedYear · ИТОГ ГОДА", color = NothingRed, style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { selectedYear = (selectedYear + 1).coerceAtMost(currentYear) }) { Text("›", color = Color.White, fontSize = 22.sp) }
            }
        }
        Column(Modifier.fillMaxWidth().border(1.dp, Color(0xFF414141), RoundedCornerShape(24.dp)).padding(18.dp)) {
            Text("ВРЕМЯ ПРОСЛУШИВАНИЯ", color = Color(0xFFAAAAAA), fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            Text(ListeningStats.formatTime(totalMs), style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Spacer(Modifier.height(18.dp))
            DotChart(bars)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("ТРЕКОВ", listenedTracks.toString())
                Metric("ЗАПУСКОВ", if (selectedPeriod == 0) maxOf(period.plays, tracks.sumOf { it.playCount }).toString() else period.plays.toString())
                Metric("АРТИСТОВ", artistsCount.toString())
            }
        }
        if (selectedPeriod == 3 && selectedYear < currentYear) Text("Итоги года сформированы из записей с 1 января по 31 декабря.", color = NothingRed, fontSize = 12.sp)
        if (selectedRows.isEmpty()) Text("Статистика по датам появится после воспроизведения музыки в этой версии приложения.", color = Color(0xFFAAAAAA), fontSize = 13.sp)
        Ranking("ЧАЩЕ ВСЕГО СЛУШАЛИ", topTracks)
        Ranking("ЛЮБИМЫЕ ИСПОЛНИТЕЛИ", topArtists)
        Text("Статистика хранится только на устройстве.", color = Color(0xFF777777), fontSize = 11.sp)
    }
}

@Composable private fun Metric(label: String, value: String) {
    Column { Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge); Text(label, color = Color(0xFF999999), fontSize = 10.sp) }
}

@Composable private fun Ranking(title: String, values: List<Pair<String, Long>>) {
    if (values.isEmpty()) return
    Column(Modifier.fillMaxWidth().border(1.dp, Color(0xFF343434), RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = NothingRed, fontSize = 11.sp, letterSpacing = 1.sp)
        values.forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${index + 1}. ${item.first}", color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                Spacer(Modifier.width(10.dp))
                Text(ListeningStats.formatTime(item.second), color = Color(0xFFAAAAAA))
            }
        }
    }
}

@Composable private fun DotChart(values: List<Long>) {
    val peak = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(Modifier.fillMaxWidth().height(100.dp)) {
        val columns = values.size.coerceAtLeast(1)
        val stepX = size.width / columns
        val dotStep = 7.dp.toPx()
        val rows = (size.height / dotStep).toInt().coerceAtLeast(1)
        values.forEachIndexed { column, value ->
            val filled = ((value.toFloat() / peak) * rows).toInt().coerceAtLeast(if (value > 0) 1 else 0)
            for (row in 0 until rows) {
                val y = size.height - (row + 0.5f) * dotStep
                drawCircle(if (row < filled) NothingRed else Color(0xFF353535), radius = 1.7.dp.toPx(), center = Offset((column + 0.5f) * stepX, y))
            }
        }
    }
}
