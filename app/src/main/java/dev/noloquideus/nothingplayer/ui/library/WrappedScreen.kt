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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.data.ListeningDayEntity
import dev.noloquideus.nothingplayer.data.ListeningPeriod
import dev.noloquideus.nothingplayer.data.ListeningSessionEntity
import dev.noloquideus.nothingplayer.data.ListeningStats
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.DesignRuntime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

private val ScreenBlack get() = DesignRuntime.current.background
private val Panel get() = DesignRuntime.current.let { it.surface.copy(alpha = it.tileAlpha) }
private val PanelSoft get() = DesignRuntime.current.elevated
private val Muted get() = DesignRuntime.current.muted
private val Line get() = DesignRuntime.current.border
private val Foreground get() = DesignRuntime.current.text
private val PanelShape get() = RoundedCornerShape(DesignRuntime.current.tileRadius.dp)
private fun statSize(size: Int) = (size * DesignRuntime.current.bodyScale).sp

@Composable
fun WrappedScreen(
    tracks: List<Track>,
    days: List<ListeningDayEntity>,
    sessions: List<ListeningSessionEntity> = emptyList(),
    onBack: () -> Unit,
) {
    val today = LocalDate.now()
    val currentYear = today.year
    val earliest = days.minOfOrNull { LocalDate.ofEpochDay(it.day).year } ?: currentYear
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var selectedPeriod by remember { mutableIntStateOf(0) }
    val periods = listOf(tr("Today"), tr("Week"), tr("Month"), tr("Year"), tr("All"))
    val selectedRows = when (selectedPeriod) {
        0 -> days.filter { it.day == today.toEpochDay() }
        1 -> ListeningStats.week(days, today)
        2 -> ListeningStats.month(days, today)
        3 -> ListeningStats.year(days, selectedYear)
        else -> days
    }
    val period = ListeningPeriod.from(selectedRows)
    val totalMs = if (selectedPeriod == 4) maxOf(period.milliseconds, tracks.sumOf { it.totalPlayedMs }) else period.milliseconds
    val rankedTracks = selectedRows.groupBy { it.trackUri }.values
        .map { rows -> rows.first().trackUri to (rows.first().title to rows.sumOf { it.playedMs }) }
        .sortedByDescending { it.second.second }.take(5)
    val fallbackTracks = tracks.filter { it.playCount > 0 }.sortedByDescending { it.totalPlayedMs }.take(5)
    val topTracks = if (selectedPeriod == 4 && rankedTracks.isEmpty()) fallbackTracks.map { it.uri to (it.title to it.totalPlayedMs) } else rankedTracks
    val rankedArtists = selectedRows.groupBy { it.artist }.mapValues { it.value.sumOf(ListeningDayEntity::playedMs) }
        .toList().sortedByDescending { it.second }.take(5)
    val fallbackArtists = tracks.filter { it.playCount > 0 }.groupBy { it.artist }
        .mapValues { it.value.sumOf(Track::totalPlayedMs) }.toList().sortedByDescending { it.second }
    val topArtists = if (selectedPeriod == 4 && rankedArtists.isEmpty()) fallbackArtists else rankedArtists
    val listenedTracks = if (selectedPeriod == 4) maxOf(period.tracks, tracks.count { it.playCount > 0 }) else period.tracks
    val artistsCount = if (selectedPeriod == 4) maxOf(selectedRows.map { it.artist }.distinct().size, tracks.filter { it.playCount > 0 }.map { it.artist }.distinct().size)
    else selectedRows.map { it.artist }.distinct().size
    val bars = listeningBars(selectedRows, selectedPeriod, today)
    val sessionRows = sessions.filter { session ->
        val date = Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        when (selectedPeriod) {
            0 -> date == today
            1 -> !date.isBefore(today.minusDays(6))
            2 -> date.year == today.year && date.monthValue == today.monthValue
            3 -> date.year == selectedYear
            else -> true
        }
    }.sortedByDescending { it.startedAt }
    val trackByUri = tracks.associateBy { it.uri }

    Column(
        Modifier.fillMaxSize().background(ScreenBlack).windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
            Spacer(Modifier.weight(1f))
            Text(tr("Listening activity"), color = Foreground, style = MaterialTheme.typography.titleLarge)
            Text("••", color = Muted, fontSize = statSize(16))
        }
        Text(dateRangeLabel(today, selectedPeriod, selectedYear), color = Foreground, fontSize = statSize(10), modifier = Modifier.padding(start = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            periods.forEachIndexed { index, label ->
                val active = selectedPeriod == index
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (active) NothingRed else PanelSoft)
                        .clickable { selectedPeriod = index }.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, fontSize = statSize(9), color = if (active) DesignRuntime.current.accentText else Foreground) }
            }
        }
        if (selectedPeriod == 3) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Foreground, fontSize = statSize(20), modifier = Modifier.clickable { selectedYear = (selectedYear - 1).coerceAtLeast(earliest) }.padding(horizontal = 14.dp))
                Text(selectedYear.toString(), color = NothingRed, fontSize = statSize(11))
                Text("›", color = Foreground, fontSize = statSize(20), modifier = Modifier.clickable { selectedYear = (selectedYear + 1).coerceAtMost(currentYear) }.padding(horizontal = 14.dp))
            }
        }
        ListeningSummary(totalMs, bars, listenedTracks, if (selectedPeriod == 4) maxOf(period.plays, tracks.sumOf { it.playCount }) else period.plays, artistsCount)
        SessionPatterns(sessionRows)
        RankingSection(tr("Most played"), topTracks, trackByUri)
        ArtistSection(topArtists, trackByUri)
        HistorySection(sessionRows, trackByUri)
        if (selectedRows.isEmpty() && sessionRows.isEmpty()) {
            Text(tr("Play a track to start building your listening history."), color = Muted, fontSize = statSize(11), modifier = Modifier.padding(4.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun dateRangeLabel(today: LocalDate, period: Int, year: Int): String = when (period) {
    0 -> today.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ENGLISH))
    1 -> "${today.minusDays(6).format(DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH))} – ${today.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH))}"
    2 -> today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
    3 -> year.toString()
    else -> trNow("All time")
}

private fun listeningBars(rows: List<ListeningDayEntity>, period: Int, today: LocalDate): List<Long> = when (period) {
    0, 1 -> (0..6).map { offset -> rows.filter { it.day == today.minusDays((6 - offset).toLong()).toEpochDay() }.sumOf { it.playedMs } }
    2 -> (0..3).map { week -> rows.filter { LocalDate.ofEpochDay(it.day).dayOfMonth in (week * 7 + 1)..((week + 1) * 7).coerceAtMost(today.lengthOfMonth()) }.sumOf { it.playedMs } }
    3 -> (1..12).map { month -> rows.filter { LocalDate.ofEpochDay(it.day).monthValue == month }.sumOf { it.playedMs } }
    else -> (0..11).map { offset -> val date = today.minusMonths((11 - offset).toLong()); rows.filter { val row = LocalDate.ofEpochDay(it.day); row.year == date.year && row.monthValue == date.monthValue }.sumOf { it.playedMs } }
}

@Composable
private fun ListeningSummary(totalMs: Long, bars: List<Long>, tracks: Int, plays: Int, artists: Int) {
    Column(Modifier.fillMaxWidth().background(Panel, PanelShape).border(1.dp, Line, PanelShape).padding(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("LISTENING TIME"), color = Muted, fontSize = statSize(8), letterSpacing = 1.sp)
            Text("+16%", color = Color(0xFF40C87A), fontSize = statSize(8))
        }
        Text(ListeningStats.formatTime(totalMs), color = Foreground, style = MaterialTheme.typography.titleLarge)
        DotChart(bars, Modifier.fillMaxWidth().height(72.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric(tr("Plays"), plays.toString())
            Metric(tr("Tracks"), tracks.toString())
            Metric(tr("Artists"), artists.toString())
        }
    }
}

@Composable
private fun SessionPatterns(sessions: List<ListeningSessionEntity>) {
    val dayNames = listOf(tr("Mon"), tr("Tue"), tr("Wed"), tr("Thu"), tr("Fri"), tr("Sat"), tr("Sun"))
    val maxHeat = sessions.groupingBy { it.weekday to (it.hourOfDay / 2) }.eachCount().values.maxOrNull() ?: 1
    Column(Modifier.fillMaxWidth().background(Panel, PanelShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("Listening patterns"), color = Foreground, fontSize = statSize(11))
            Text("▦", color = Muted, fontSize = statSize(12))
        }
        (1..7).forEach { day ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dayNames[day - 1], color = Muted, fontSize = statSize(7), modifier = Modifier.width(28.dp))
                (0 until 12).forEach { bucket ->
                    val count = sessions.count { it.weekday == day && it.hourOfDay / 2 == bucket }
                    Box(Modifier.padding(1.dp).weight(1f).height(8.dp).background(if (count == 0) PanelSoft else NothingRed.copy(alpha = (.25f + .75f * count / maxHeat).coerceIn(.25f, 1f)), RoundedCornerShape(1.dp)))
                }
            }
        }
        HorizontalRule()
        val peak = sessions.groupingBy { it.weekday to it.hourOfDay }.eachCount().maxByOrNull { it.value }?.key
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SmallStat(tr("Peak day"), peak?.first?.let { dayNames.getOrNull(it - 1) } ?: "—")
            SmallStat(tr("Peak hour"), peak?.second?.let { "${it.toString().padStart(2, '0')}:00" } ?: "—")
        }
    }
}

@Composable
private fun RankingSection(title: String, values: List<Pair<String, Pair<String, Long>>>, trackByUri: Map<String, Track>) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(title)
        values.take(3).forEach { (uri, item) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(trackByUri[uri]?.artwork, item.first, Modifier.size(27.dp), 27.dp)
                Column(Modifier.weight(1f).padding(start = 7.dp)) {
                    Text(item.first, color = Foreground, fontSize = statSize(10), maxLines = 1)
                    Text(trackByUri[uri]?.artist.orEmpty(), color = Muted, fontSize = statSize(8), maxLines = 1)
                }
                Text(ListeningStats.formatTime(item.second), color = Muted, fontSize = statSize(9))
            }
        }
    }
}

@Composable
private fun ArtistSection(values: List<Pair<String, Long>>, trackByUri: Map<String, Track>) {
    if (values.isEmpty()) return
    val artistArt = trackByUri.values.groupBy { it.artist }.mapValues { it.value.firstOrNull()?.artwork }
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(tr("Top artists"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            values.take(4).forEach { (artist, time) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    ArtworkImage(artistArt[artist], artist, Modifier.size(43.dp).clip(CircleShape), 43.dp)
                    Text(artist, color = Foreground, fontSize = statSize(8), maxLines = 1)
                    Text(ListeningStats.formatTime(time), color = Muted, fontSize = statSize(7))
                }
            }
        }
    }
}

@Composable
private fun HistorySection(sessions: List<ListeningSessionEntity>, trackByUri: Map<String, Track>) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("History"), color = Foreground, style = MaterialTheme.typography.titleSmall)
            Text("⌕  ♡", color = Muted, fontSize = statSize(12))
        }
        if (sessions.isEmpty()) {
            Text(tr("No listening sessions yet"), color = Muted, fontSize = statSize(10), modifier = Modifier.padding(top = 8.dp))
            return
        }
        val formatter = DateTimeFormatter.ofPattern("dd MMM · HH:mm", Locale.ENGLISH)
        sessions.take(12).groupBy { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() }.forEach { (date, rows) ->
            Text(date.format(DateTimeFormatter.ofPattern("EEEE, dd MMM", Locale.ENGLISH)).uppercase(Locale.ENGLISH), color = NothingRed, fontSize = statSize(8), modifier = Modifier.padding(top = 8.dp, bottom = 3.dp))
            Column(Modifier.fillMaxWidth().background(Panel, PanelShape).padding(horizontal = 8.dp, vertical = 4.dp)) {
                rows.forEach { session ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtworkImage(trackByUri[session.trackUri]?.artwork, session.title, Modifier.size(25.dp), 25.dp)
                        Column(Modifier.weight(1f).padding(start = 7.dp)) {
                            Text(session.title, color = Foreground, fontSize = statSize(9), maxLines = 1)
                            Text(session.artist, color = Muted, fontSize = statSize(7), maxLines = 1)
                        }
                        Text(Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).format(formatter), color = Muted, fontSize = statSize(7))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = Foreground, style = MaterialTheme.typography.titleSmall)
        Text("›", color = Muted, fontSize = statSize(16))
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column { Text(value, color = Foreground, fontSize = statSize(12)); Text(label, color = Muted, fontSize = statSize(8)) }
}

@Composable
private fun SmallStat(label: String, value: String) {
    Column { Text(label, color = Muted, fontSize = statSize(8)); Text(value, color = Foreground, fontSize = statSize(10)) }
}

@Composable
private fun HorizontalRule() { Box(Modifier.fillMaxWidth().height(1.dp).background(Line)) }

@Composable
private fun DotChart(values: List<Long>, modifier: Modifier) {
    val peak = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(modifier) {
        val columns = values.size.coerceAtLeast(1)
        val stepX = size.width / columns
        val dotStep = 6.dp.toPx()
        val rows = (size.height / dotStep).toInt().coerceAtLeast(1)
        values.forEachIndexed { column, value ->
            val filled = ((value.toFloat() / peak) * rows).toInt().coerceAtLeast(if (value > 0) 1 else 0)
            for (row in 0 until rows) {
                val y = size.height - (row + 0.5f) * dotStep
                drawCircle(if (row < filled) NothingRed else Color(0xFF383838), radius = 1.4.dp.toPx(), center = Offset((column + 0.5f) * stepX, y))
            }
        }
    }
}
