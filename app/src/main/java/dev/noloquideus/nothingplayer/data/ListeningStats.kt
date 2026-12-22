package dev.noloquideus.nothingplayer.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class ListeningPeriod(val milliseconds: Long, val plays: Int, val tracks: Int) {
    companion object {
        fun from(rows: List<ListeningDayEntity>) = ListeningPeriod(
            milliseconds = rows.sumOf { it.playedMs },
            plays = rows.sumOf { it.playCount },
            tracks = rows.filter { it.playedMs > 0L || it.playCount > 0 }.map { it.trackUri }.distinct().size,
        )
    }
}

object ListeningStats {
    fun week(rows: List<ListeningDayEntity>, today: LocalDate = LocalDate.now()): List<ListeningDayEntity> {
        val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        return rows.filter { it.day in start..today.toEpochDay() }
    }

    fun month(rows: List<ListeningDayEntity>, today: LocalDate = LocalDate.now()): List<ListeningDayEntity> {
        val start = today.withDayOfMonth(1).toEpochDay()
        return rows.filter { it.day in start..today.toEpochDay() }
    }

    fun year(rows: List<ListeningDayEntity>, year: Int): List<ListeningDayEntity> {
        val start = LocalDate.of(year, 1, 1).toEpochDay()
        val end = LocalDate.of(year, 12, 31).toEpochDay()
        return rows.filter { it.day in start..end }
    }

    fun formatTime(ms: Long): String {
        val minutes = ms / 60_000L
        return when {
            minutes >= 60 -> if (dev.noloquideus.nothingplayer.settings.AppLanguageStore.current == dev.noloquideus.nothingplayer.settings.AppLanguage.RUSSIAN) "${minutes / 60} ч ${minutes % 60} мин" else "${minutes / 60} h ${minutes % 60} min"
            minutes > 0 -> if (dev.noloquideus.nothingplayer.settings.AppLanguageStore.current == dev.noloquideus.nothingplayer.settings.AppLanguage.RUSSIAN) "$minutes мин" else "$minutes min"
            else -> if (dev.noloquideus.nothingplayer.settings.AppLanguageStore.current == dev.noloquideus.nothingplayer.settings.AppLanguage.RUSSIAN) "${ms / 1_000L} сек" else "${ms / 1_000L} sec"
        }
    }
}
