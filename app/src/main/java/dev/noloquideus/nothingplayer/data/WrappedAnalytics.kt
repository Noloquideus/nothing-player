package dev.noloquideus.nothingplayer.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class WrappedRange { TODAY, WEEK, MONTH, YEAR, ALL }

data class WrappedDateRange(val start: LocalDate, val end: LocalDate) {
    fun includes(day: Long) = day in start.toEpochDay()..end.toEpochDay()
}
data class WrappedTrack(val uri: String, val title: String, val artist: String, val milliseconds: Long, val starts: Int)
data class WrappedRank(val name: String, val milliseconds: Long, val starts: Int)
data class WrappedBucket(val label: String, val milliseconds: Long)
data class WrappedReport(
    val dateRange: WrappedDateRange,
    val totalMilliseconds: Long,
    val starts: Int,
    val tracks: List<WrappedTrack>,
    val artists: List<WrappedRank>,
    val activeDays: Int,
    val newTracks: List<WrappedTrack>,
    val sessions: List<ListeningSessionEntity>,
    val hourBuckets: List<Long>,
    val weekdayHourBuckets: List<List<Long>>,
    val trackedHourMilliseconds: Long,
    val chart: List<WrappedBucket>,
    val recentMonthChart: Boolean,
)

object WrappedAnalytics {
    fun range(period: WrappedRange, today: LocalDate, year: Int, earliest: LocalDate): WrappedDateRange {
        val start = when (period) {
            WrappedRange.TODAY -> today
            WrappedRange.WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            WrappedRange.MONTH -> today.withDayOfMonth(1)
            WrappedRange.YEAR -> LocalDate.of(year.coerceAtMost(today.year), 1, 1)
            WrappedRange.ALL -> earliest.coerceAtMost(today)
        }
        val end = if (period == WrappedRange.YEAR) minOf(today, start.with(TemporalAdjusters.lastDayOfYear())) else today
        return WrappedDateRange(start, end)
    }

    fun report(
        days: List<ListeningDayEntity>,
        sessions: List<ListeningSessionEntity>,
        hours: List<ListeningHourEntity>,
        period: WrappedRange,
        today: LocalDate,
        year: Int,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WrappedReport {
        val valid = days.filter { (it.playedMs > 0L || it.playCount > 0) && it.day <= today.toEpochDay() }
        val sessionDates = sessions.associateWith { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        val earliest = minOf(
            valid.minOfOrNull { LocalDate.ofEpochDay(it.day) } ?: today,
            sessionDates.values.minOrNull() ?: today,
        )
        val range = range(period, today, year, earliest)
        val rows = valid.filter { range.includes(it.day) }
        val ranked = rows.groupBy { it.trackUri }.map { (uri, values) ->
            val latest = values.maxBy { it.day }
            WrappedTrack(uri, latest.title, latest.artist, values.sumOf { it.playedMs.coerceAtLeast(0L) }, values.sumOf { it.playCount.coerceAtLeast(0) })
        }.sortedWith(compareByDescending<WrappedTrack> { it.milliseconds }.thenByDescending { it.starts }.thenBy { it.uri })
        val artists = ranked.filter { knownArtist(it.artist) }
            .groupBy { it.artist.trim().lowercase(Locale.ROOT) }
            .map { (_, values) -> WrappedRank(values.first().artist.trim(), values.sumOf { it.milliseconds }, values.sumOf { it.starts }) }
            .sortedWith(compareByDescending<WrappedRank> { it.milliseconds }.thenByDescending { it.starts }.thenBy { it.name })
        val firstDays = valid.groupBy { it.trackUri }.mapValues { (_, rows) -> rows.minOf { it.day } }.toMutableMap()
        for ((session, date) in sessionDates) {
            firstDays[session.trackUri] = minOf(firstDays[session.trackUri] ?: Long.MAX_VALUE, date.toEpochDay())
        }
        val discoveries = ranked.filter { firstDays[it.uri]?.let(range::includes) == true }
        val selectedSessions = sessions.filter { range.includes(sessionDates.getValue(it).toEpochDay()) && it.startedAt > 0L }
            .sortedByDescending { it.startedAt }
        val hourRows = hours.filter { range.includes(it.day) && it.hour in 0..23 && it.playedMs > 0L }
        val heat = List(7) { weekday ->
            List(12) { bucket ->
                hourRows.filter { LocalDate.ofEpochDay(it.day).dayOfWeek.value == weekday + 1 && it.hour / 2 == bucket }.sumOf { it.playedMs }
            }
        }
        val byHour = List(24) { hour -> hourRows.filter { it.hour == hour }.sumOf { it.playedMs } }
        fun time(predicate: (LocalDate) -> Boolean) = rows.filter { predicate(LocalDate.ofEpochDay(it.day)) }.sumOf { it.playedMs.coerceAtLeast(0L) }
        val chart = when (period) {
            WrappedRange.TODAY -> List(12) { bucket ->
                WrappedBucket((bucket * 2).toString().padStart(2, '0'), byHour[bucket * 2] + byHour[bucket * 2 + 1])
            }
            WrappedRange.WEEK -> List(7) { index ->
                val date = range.start.plusDays(index.toLong())
                WrappedBucket(date.dayOfMonth.toString(), time { it == date })
            }
            WrappedRange.MONTH -> List((today.lengthOfMonth() + 6) / 7) { index ->
                val start = index * 7 + 1
                val end = minOf(start + 6, today.lengthOfMonth())
                WrappedBucket("$start–$end", time { it.dayOfMonth in start..end })
            }
            WrappedRange.YEAR -> List(12) { index -> WrappedBucket((index + 1).toString(), time { it.monthValue == index + 1 }) }
            WrappedRange.ALL -> List(12) { index ->
                val month = today.minusMonths((11 - index).toLong())
                WrappedBucket(month.monthValue.toString(), time { it.year == month.year && it.monthValue == month.monthValue })
            }
        }
        return WrappedReport(
            range, ranked.sumOf { it.milliseconds }, ranked.sumOf { it.starts }, ranked, artists,
            rows.map { it.day }.distinct().size, discoveries, selectedSessions,
            byHour, heat, byHour.sum(), chart, period == WrappedRange.ALL,
        )
    }

    /** One actual tag per credited track. Unknown/missing tags never become guessed genres. */
    fun genreRanks(tracks: List<WrappedTrack>, genres: Map<String, String?>): List<WrappedRank> =
        tracks.mapNotNull { track ->
            genres[track.uri]?.trim()?.takeIf { it.isNotBlank() && !it.equals("unknown", true) }
                ?.let { it to track }
        }.groupBy { it.first.lowercase(Locale.ROOT) }.map { (_, values) ->
            WrappedRank(values.first().first, values.sumOf { it.second.milliseconds }, values.sumOf { it.second.starts })
        }.sortedWith(compareByDescending<WrappedRank> { it.milliseconds }.thenByDescending { it.starts }.thenBy { it.name })

    fun knownArtist(value: String): Boolean =
        value.isNotBlank() && value.trim().lowercase(Locale.ROOT) !in setOf("unknown", "unknown artist", "<unknown>", "неизвестный исполнитель", "неизвестен")
}
