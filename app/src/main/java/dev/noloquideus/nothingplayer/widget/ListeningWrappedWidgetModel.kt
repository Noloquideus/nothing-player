package dev.noloquideus.nothingplayer.widget

import dev.noloquideus.nothingplayer.data.ListeningDayEntity
import dev.noloquideus.nothingplayer.data.ListeningHourEntity
import dev.noloquideus.nothingplayer.data.WrappedAnalytics
import java.util.Locale

internal data class ListeningWrappedWidgetModel(
    val playedMs: Long,
    val topArtist: String?,
    val hours: List<Long>,
) {
    val hasHourlyData: Boolean get() = hours.any { it > 0L }

    companion object {
        fun today(day: Long, days: List<ListeningDayEntity>, hours: List<ListeningHourEntity>): ListeningWrappedWidgetModel {
            // Include persisted active-playback duration only, not track length or play starts.
            val rows = days.filter { it.day == day && it.playedMs > 0L }
            val top = rows.filter { WrappedAnalytics.knownArtist(it.artist) }
                .groupBy { it.artist.trim().lowercase(Locale.ROOT) }
                .map { (_, group) -> ArtistTotal(group.first().artist.trim(), group.sumOf { it.playedMs }) }
                .sortedWith(compareByDescending<ArtistTotal> { it.playedMs }.thenBy { it.name.lowercase(Locale.ROOT) })
                .firstOrNull()?.name
            val hourly = MutableList(24) { 0L }
            hours.filter { it.day == day && it.hour in 0..23 && it.playedMs > 0L }.forEach { row ->
                hourly[row.hour] += row.playedMs
            }
            return ListeningWrappedWidgetModel(rows.sumOf { it.playedMs }, top, hourly)
        }
    }

    private data class ArtistTotal(val name: String, val playedMs: Long)
}