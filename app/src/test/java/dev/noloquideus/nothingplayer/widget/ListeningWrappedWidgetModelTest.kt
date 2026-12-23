package dev.noloquideus.nothingplayer.widget

import dev.noloquideus.nothingplayer.data.ListeningDayEntity
import dev.noloquideus.nothingplayer.data.ListeningHourEntity
import org.junit.Assert.*
import org.junit.Test

class ListeningWrappedWidgetModelTest {
    private val today = 20_100L
    @Test fun onlyTodayActiveDurationAndKnownArtistsAreCounted() {
        val days = listOf(
            ListeningDayEntity(today - 1, "old", "Old", "Artist Z", 900_000L, 3),
            ListeningDayEntity(today, "one", "One", "  Artist A  ", 40_000L, 1),
            ListeningDayEntity(today, "two", "Two", "artist a", 30_000L, 1),
            ListeningDayEntity(today, "three", "Three", "Artist B", 60_000L, 8),
            ListeningDayEntity(today, "four", "Four", "Unknown Artist", 100_000L, 3),
            ListeningDayEntity(today, "starts", "Starts", "Other", 0L, 20),
            ListeningDayEntity(today, "invalid", "Invalid", "Other", -1L, 0),
        )
        val hours = listOf(
            ListeningHourEntity(today - 1, 0, 900_000L),
            ListeningHourEntity(today, 8, 40_000L), ListeningHourEntity(today, 19, 190_000L),
            ListeningHourEntity(today, -1, 7L), ListeningHourEntity(today, 24, 7L),
        )
        val model = ListeningWrappedWidgetModel.today(today, days, hours)
        assertEquals(230_000L, model.playedMs)
        assertEquals("Artist A", model.topArtist)
        assertEquals(24, model.hours.size)
        assertEquals(40_000L, model.hours[8])
        assertEquals(190_000L, model.hours[19])
        assertEquals(0L, model.hours[0])
        assertTrue(model.hasHourlyData)
    }

    @Test fun legacyDailyTotalsDoNotInventHourlyActivity() {
        val model = ListeningWrappedWidgetModel.today(today, listOf(ListeningDayEntity(today, "t", "T", "A", 65_000L)), emptyList())
        assertEquals(65_000L, model.playedMs)
        assertEquals("A", model.topArtist)
        assertFalse(model.hasHourlyData)
        assertTrue(model.hours.all { it == 0L })
    }

    @Test fun dayRolloverAndStartsOnlyAreEmpty() {
        val model = ListeningWrappedWidgetModel.today(today + 1,
            listOf(ListeningDayEntity(today, "old", "Old", "A", 5000L), ListeningDayEntity(today + 1, "new", "New", "B", 0L, 1)),
            listOf(ListeningHourEntity(today, 23, 5000L)))
        assertEquals(0L, model.playedMs)
        assertNull(model.topArtist)
        assertFalse(model.hasHourlyData)
    }
}