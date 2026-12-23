package dev.noloquideus.nothingplayer.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.data.*
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.settings.AppLanguage
import dev.noloquideus.nothingplayer.settings.LocalAppLanguage
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.ui.theme.DesignRuntime
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val background get() = DesignRuntime.current.background
private val panel get() = DesignRuntime.current.let { it.surface.copy(alpha = it.tileAlpha) }
private val elevated get() = DesignRuntime.current.elevated
private val muted get() = DesignRuntime.current.muted
private val border get() = DesignRuntime.current.border
private val foreground get() = DesignRuntime.current.text
private val shape get() = RoundedCornerShape(DesignRuntime.current.tileRadius.dp)
private fun size(value: Int) = (value * DesignRuntime.current.bodyScale).sp
@Composable private fun text(en: String, ru: String) = if (LocalAppLanguage.current == AppLanguage.RUSSIAN) ru else en

@Composable
fun WrappedScreen(
    tracks: List<Track>,
    days: List<ListeningDayEntity>,
    sessions: List<ListeningSessionEntity> = emptyList(),
    onBack: () -> Unit,
    hours: List<ListeningHourEntity> = emptyList(),
    onClearHistory: (suspend () -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val earliest = minOf(
        days.minOfOrNull { LocalDate.ofEpochDay(it.day).year } ?: today.year,
        sessions.minOfOrNull { Instant.ofEpochMilli(it.startedAt).atZone(zone).year } ?: today.year,
    ).coerceAtMost(today.year)
    var selectedYear by rememberSaveable { mutableIntStateOf(today.year) }
    var period by rememberSaveable { mutableStateOf(WrappedRange.MONTH) }
    val report by produceState<WrappedReport?>(null, days, sessions, hours, period, today, selectedYear, zone) {
        value = withContext(Dispatchers.Default) { WrappedAnalytics.report(days, sessions, hours, period, today, selectedYear, zone) }
    }
    val current = report
    if (current == null) {
        Column(Modifier.fillMaxSize().background(background).windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NothingRed)
            }
        }
        return
    }
    val byUri = remember(tracks) { tracks.associateBy { it.uri } }
    val genreSources = remember(current.tracks.map { it.uri }, tracks) {
        current.tracks.mapNotNull { byUri[it.uri]?.let(ListeningGenreSource::from) }.distinct()
    }
    val tagCache = remember { mutableStateMapOf<ListeningGenreSource, String?>() }
    // Read only available local tags on demand. A changing report cancels work;
    // already completed sources are retained for the session.
    LaunchedEffect(genreSources) {
        for (source in genreSources) {
            if (!tagCache.containsKey(source)) {
                val genre = withContext(Dispatchers.IO) { ListeningGenreReader.read(context, source) }
                tagCache[source] = genre
            }
        }
    }
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var clearFailed by remember { mutableStateOf(false) }
    val knownTags = genreSources.associate { it.uri to tagCache[it] }
    val genres = WrappedAnalytics.genreRanks(current.tracks, knownTags)
    val processedSources = genreSources.count { tagCache.containsKey(it) }
    val knownCount = knownTags.values.count { !it.isNullOrBlank() }
    val locale = if (LocalAppLanguage.current == AppLanguage.RUSSIAN) Locale.forLanguageTag("ru") else Locale.ENGLISH
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM yyyy", locale) }

    if (confirmClear && onClearHistory != null) {
        AlertDialog(
            onDismissRequest = { if (!clearing) confirmClear = false },
            title = { Text(text("Clear listening history?", "Очистить историю прослушиваний?")) },
            text = { Text(text("All recorded listening times and starts will be erased. Audio files are not changed. Currently playing music will begin a new history.",
                "Показатели времени и запусков будут удалены. Аудиофайлы не изменятся. Текущая музыка начнёт новую историю.")) },
            confirmButton = {
                TextButton(enabled = !clearing, onClick = {
                    clearing = true
                    confirmClear = false
                    clearFailed = false
                    scope.launch {
                        try {
                            onClearHistory()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            clearFailed = true
                        } finally {
                            clearing = false
                        }
                    }
                }) { Text(text("Clear history", "Очистить историю"), color = NothingRed) }
            },
            dismissButton = { TextButton(enabled = !clearing, onClick = { confirmClear = false }) { Text(text("Cancel", "Отмена")) } },
        )
    }

    Column(
        Modifier.fillMaxSize().background(background).windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
            Column(Modifier.weight(1f)) {
                Text(text("LISTENING WRAPPED", "МОЯ МУЗЫКА"), color = muted, fontSize = size(10), letterSpacing = 1.sp)
                Text(text("Your listening story", "История прослушиваний"), style = MaterialTheme.typography.titleLarge, color = foreground)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val names = listOf(text("Today", "День"), text("Week", "Неделя"), text("Month", "Месяц"), text("Year", "Год"), text("All", "Всё"))
            WrappedRange.entries.forEachIndexed { index, item ->
                val active = period == item
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (active) NothingRed else elevated)
                        .clickable { period = item }.height(44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(names[index], color = if (active) DesignRuntime.current.accentText else foreground, fontSize = size(11), maxLines = 1)
                }
            }
        }
        if (period == WrappedRange.YEAR) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(elevated)
                    .clickable(enabled = selectedYear > earliest) { selectedYear-- }, contentAlignment = Alignment.Center) {
                    Text("‹", fontSize = size(25), color = if (selectedYear > earliest) foreground else muted)
                }
                Text(selectedYear.toString(), color = NothingRed, fontSize = size(18), modifier = Modifier.padding(horizontal = 20.dp))
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(elevated)
                    .clickable(enabled = selectedYear < today.year) { selectedYear++ }, contentAlignment = Alignment.Center) {
                    Text("›", fontSize = size(25), color = if (selectedYear < today.year) foreground else muted)
                }
            }
        }

        val dateLabel = if (current.dateRange.start == current.dateRange.end) current.dateRange.end.format(dateFormatter)
            else "${current.dateRange.start.format(dateFormatter)} – ${current.dateRange.end.format(dateFormatter)}"
        Card {
            Text(dateLabel, color = muted, fontSize = size(12))
            Text(text("TIME WITH MUSIC", "ВРЕМЯ С МУЗЫКОЙ"), color = muted, fontSize = size(11), letterSpacing = 1.sp)
            Text(ListeningStats.formatTime(current.totalMilliseconds), color = NothingRed,
                fontSize = size(36), fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(text("Recorded local playback · excludes pauses and seeks", "Локальное воспроизведение · без пауз и перемоток"),
                color = muted, fontSize = size(11))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric(text("Starts", "Запусков"), current.starts.toString(), Modifier.weight(1f))
                Metric(text("Tracks", "Треков"), current.tracks.size.toString(), Modifier.weight(1f))
                Metric(text("Artists", "Артистов"), current.artists.size.toString(), Modifier.weight(1f))
                Metric(text("Days", "Дней"), current.activeDays.toString(), Modifier.weight(1f))
            }
        }
        if (current.tracks.isEmpty() && current.sessions.isEmpty()) {
            Card {
                Text(text("No activity in this period", "Нет прослушиваний за этот период"), fontSize = size(18), color = foreground)
                Text(text("Play your local music and come back. Statistics stay on this device.",
                    "Послушайте музыку и возвращайтесь. Статистика хранится только на устройстве."), color = muted, fontSize = size(13))
            }
        } else {
            Card {
                SectionTitle(text("Listening timeline", "Динамика прослушиваний"))
                Text(
                    when {
                        current.recentMonthChart -> text("Last 12 months · all-time totals above", "Последние 12 месяцев · выше итоги за всё время")
                        period == WrappedRange.TODAY -> text("2-hour intervals · measured only", "Двухчасовые интервалы · измеренные данные")
                        period == WrappedRange.YEAR -> text("By month", "По месяцам")
                        period == WrappedRange.MONTH -> text("Days of month", "Дни месяца")
                        else -> text("Calendar week", "Календарная неделя")
                    },
                    color = muted, fontSize = size(11),
                )
                if (period == WrappedRange.TODAY && current.trackedHourMilliseconds <= 0L) {
                    Text(text("Hourly duration was not recorded for this history.", "Почасовая длительность для этой истории не записана."), color = muted, fontSize = size(12))
                } else {
                    TimelineChart(current.chart)
                }
                if (current.totalMilliseconds > current.trackedHourMilliseconds && period == WrappedRange.TODAY) {
                    Text(text("Older listening time has no hour breakdown.", "У старых прослушиваний нет почасовой разбивки."), color = muted, fontSize = size(11))
                }
            }
            PatternCard(current)
            Card {
                SectionTitle(text("Top tracks", "Топ треков"))
                current.tracks.take(5).forEachIndexed { index, track ->
                    TrackRank(index + 1, track, byUri[track.uri], current.tracks.firstOrNull()?.milliseconds ?: 0L)
                }
            }
            Card {
                SectionTitle(text("Top artists", "Топ артистов"))
                if (current.artists.isEmpty()) EmptyMetadata()
                current.artists.take(5).forEach { rank -> RankLine(rank, current.artists.firstOrNull()?.milliseconds ?: 0L) }
                if (current.tracks.any { !WrappedAnalytics.knownArtist(it.artist) }) {
                    Text(text("Tracks without an artist tag are not counted as known artists.", "Треки без исполнителя не учитываются в числе известных артистов."), color = muted, fontSize = size(11))
                }
            }
            Card {
                SectionTitle(text("Top genres", "Топ жанров"))
                Text(text("Actual embedded tags · $knownCount/${current.tracks.size} tracks", "Жанры из тегов · $knownCount/${current.tracks.size} треков"),
                    color = muted, fontSize = size(12))
                if (processedSources < genreSources.size) Text(
                    text("Reading local tags… $processedSources/${genreSources.size}", "Читаю теги… $processedSources/${genreSources.size}"),
                    color = muted, fontSize = size(11))
                if (genres.isEmpty() && processedSources == genreSources.size) EmptyMetadata()
                genres.take(5).forEach { rank -> RankLine(rank, genres.firstOrNull()?.milliseconds ?: 0L) }
                Text(text("Untagged and unavailable audio is excluded; genres are never guessed.", "Треки без тегов и недоступные файлы исключены. Жанры не угадываются."), color = muted, fontSize = size(11))
            }
            Card {
                SectionTitle(text("Discoveries", "Музыкальные открытия"))
                Text(current.newTracks.size.toString(), color = NothingRed, fontSize = size(28), fontWeight = FontWeight.Medium)
                Text(text("Tracks first heard in this recorded period", "Впервые прослушанные в этом периоде по истории"), color = muted, fontSize = size(12))
                current.newTracks.take(5).forEachIndexed { index, track ->
                    TrackRank(index + 1, track, byUri[track.uri], current.newTracks.firstOrNull()?.milliseconds ?: 0L)
                }
                if (current.newTracks.isEmpty()) Text(text("No first-time tracks in this period.", "В этом периоде нет новых треков."), color = muted, fontSize = size(12))
                Text(text("A first recorded play is not necessarily your first-ever listen.", "Первое прослушивание в истории не обязательно первое в жизни."), color = muted, fontSize = size(11))
            }
            HistoryCard(current.sessions, byUri, locale, zone)
        }
        if (period == WrappedRange.ALL) {
            Text(text("All recorded dates. Earlier undated lifetime counters are not included.",
                "Вся история по датам. Более ранние счётчики без дат не включены."), fontSize = size(11), color = muted)
        }
        if (onClearHistory != null) {
            if (clearFailed) Text(text("Could not clear history. Try again.", "Не удалось очистить историю. Попробуйте снова."), color = NothingRed, fontSize = size(12))
            TextButton(
                enabled = !clearing,
                onClick = { confirmClear = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (clearing) text("Clearing…", "Очищаю…") else text("Clear listening history", "Очистить историю прослушиваний"), color = NothingRed) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(panel, shape).border(1.dp, border, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
private fun SectionTitle(value: String) {
    Text(value, fontSize = size(18), color = foreground, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun EmptyMetadata() {
    Text(text("No available metadata yet.", "Пока нет доступных метаданных."), color = muted, fontSize = size(12))
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(elevated).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, color = foreground, fontSize = size(18), fontWeight = FontWeight.Medium, maxLines = 1)
        Text(label, color = muted, fontSize = size(10), maxLines = 1)
    }
}

@Composable
private fun TimelineChart(values: List<WrappedBucket>) {
    val max = values.maxOfOrNull { it.milliseconds }?.coerceAtLeast(1L) ?: 1L
    val accent = NothingRed
    val empty = border.copy(alpha = .55f)
    Canvas(Modifier.fillMaxWidth().height(100.dp)) {
        val columns = values.size.coerceAtLeast(1)
        val stepX = size.width / columns
        val stepY = 7.dp.toPx()
        val rows = (size.height / stepY).toInt().coerceAtLeast(1)
        values.forEachIndexed { column, value ->
            val filled = ((value.milliseconds.toFloat() / max) * rows).toInt().coerceAtLeast(if (value.milliseconds > 0) 1 else 0)
            for (row in 0 until rows) drawCircle(
                color = if (row < filled) accent else empty,
                radius = minOf(2.dp.toPx(), stepX / 3),
                center = Offset((column + .5f) * stepX, size.height - (row + .5f) * stepY),
            )
        }
    }
    Row(Modifier.fillMaxWidth()) {
        values.forEach { bucket -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(bucket.label, fontSize = size(9), color = muted, maxLines = 1)
        } }
    }
}

@Composable
private fun PatternCard(report: WrappedReport) {
    Card {
        SectionTitle(text("Listening patterns", "Ритм прослушиваний"))
        if (report.trackedHourMilliseconds <= 0L) {
            Text(text("Hourly listening duration starts recording with this update. Previous plays remain in history.",
                "Почасовая длительность записывается с этого обновления. Старые прослушивания сохранены."),
                color = muted, fontSize = size(12))
            return@Card
        }
        val names = listOf(text("Mon", "Пн"), text("Tue", "Вт"), text("Wed", "Ср"), text("Thu", "Чт"), text("Fri", "Пт"), text("Sat", "Сб"), text("Sun", "Вс"))
        val max = report.weekdayHourBuckets.flatten().maxOrNull()?.coerceAtLeast(1L) ?: 1L
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("00:00", color = muted, fontSize = size(10), modifier = Modifier.padding(start = 32.dp))
            Text("12:00", color = muted, fontSize = size(10))
            Text("24:00", color = muted, fontSize = size(10))
        }
        report.weekdayHourBuckets.forEachIndexed { day, values ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(names[day], color = muted, fontSize = size(11), modifier = Modifier.width(30.dp))
                values.forEach { value ->
                    val fill = if (value <= 0L) elevated else NothingRed.copy(alpha = (.18f + .82f * value.toFloat() / max).coerceIn(.18f, 1f))
                    Box(Modifier.weight(1f).height(14.dp).background(fill, RoundedCornerShape(3.dp)))
                }
            }
        }
        val peakHour = report.hourBuckets.indices.maxByOrNull { report.hourBuckets[it] } ?: 0
        val peakDay = report.weekdayHourBuckets.indices.maxByOrNull { report.weekdayHourBuckets[it].sum() } ?: 0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric(text("Peak day", "Самый активный день"), names[peakDay], Modifier.weight(1f))
            Metric(text("Peak hour", "Самый активный час"), "${peakHour.toString().padStart(2, '0')}:00", Modifier.weight(1f))
        }
        Text(text("Measured time: ${ListeningStats.formatTime(report.trackedHourMilliseconds)}", "Измеренное время: ${ListeningStats.formatTime(report.trackedHourMilliseconds)}"), color = muted, fontSize = size(12))
        if (report.trackedHourMilliseconds < report.totalMilliseconds) Text(
            text("Older playback has no hourly breakdown and is excluded here.", "Старые прослушивания без почасовой разбивки здесь не учитываются."),
            color = muted, fontSize = size(11))
    }
}

@Composable
private fun TrackRank(index: Int, track: WrappedTrack, model: Track?, max: Long) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(index.toString().padStart(2, '0'), color = NothingRed, fontSize = size(11))
        ArtworkImage(model?.artwork, track.title, Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)), 42.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(track.title.ifBlank { text("Unknown track", "Без названия") }, color = foreground, fontSize = size(14), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist.ifBlank { text("Unknown artist", "Неизвестный артист") }, color = muted, fontSize = size(11), maxLines = 1, overflow = TextOverflow.Ellipsis)
            RankBar(track.milliseconds, max)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(ListeningStats.formatTime(track.milliseconds), fontSize = size(12), color = foreground)
            Text(text("${track.starts} starts", "${track.starts} запусков"), fontSize = size(10), color = muted)
        }
    }
}

@Composable
private fun RankLine(rank: WrappedRank, max: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(rank.name, Modifier.weight(1f), color = foreground, fontSize = size(14), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ListeningStats.formatTime(rank.milliseconds), color = muted, fontSize = size(12))
        }
        RankBar(rank.milliseconds, max)
    }
}

@Composable
private fun RankBar(value: Long, max: Long) {
    val fraction = if (max > 0L) (value.toFloat() / max).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(4.dp).background(elevated, RoundedCornerShape(3.dp))) {
        if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(NothingRed, RoundedCornerShape(3.dp)))
    }
}

@Composable
private fun HistoryCard(sessions: List<ListeningSessionEntity>, byUri: Map<String, Track>, locale: Locale, zone: ZoneId) {
    Card {
        SectionTitle(text("Recent starts", "История запусков"))
        Text(text("Last 20 starts in this period; resuming is not a new start.", "Последние 20 запусков за период; продолжение после паузы не считается новым запуском."), color = muted, fontSize = size(11))
        if (sessions.isEmpty()) Text(text("No recorded starts.", "Нет зарегистрированных запусков."), color = muted, fontSize = size(12))
        val formatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM · HH:mm", locale) }
        sessions.take(20).forEach { session ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArtworkImage(byUri[session.trackUri]?.artwork, session.title, Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)), 34.dp)
                Column(Modifier.weight(1f)) {
                    Text(session.title, color = foreground, fontSize = size(13), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(session.artist, color = muted, fontSize = size(11), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(Instant.ofEpochMilli(session.startedAt).atZone(zone).format(formatter), color = muted, fontSize = size(11))
            }
        }
    }
}
