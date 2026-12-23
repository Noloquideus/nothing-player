package dev.noloquideus.nothingplayer.data

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WrappedAnalyticsTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val zone = ZoneId.of("UTC")
    private fun day(date: LocalDate, uri: String, ms: Long, starts: Int = 1, artist: String = "Artist") =
        ListeningDayEntity(date.toEpochDay(), uri, uri, artist, ms, starts)
    private fun session(date: LocalDate, uri: String) = ListeningSessionEntity(
        startedAt = date.atStartOfDay(zone).toInstant().toEpochMilli(),
        weekday = date.dayOfWeek.value, hourOfDay = 0, trackUri = uri, title = uri, artist = "Artist",
    )

    @Test fun monthIncludesEveryDayAndPreservesDeletedTrackHistory() {
        val rows = listOf(day(today.minusDays(2), "deleted", 1500L), day(today, "local", 2000L))
        val report = WrappedAnalytics.report(rows, emptyList(), emptyList(), WrappedRange.MONTH, today, 2026, zone)
        assertEquals(3500L, report.totalMilliseconds)
        assertEquals(3500L, report.chart.sumOf { it.milliseconds })
        assertEquals(3500L, report.chart.last().milliseconds)
        assertEquals(2, report.tracks.size)
        assertEquals(listOf("local", "deleted"), report.tracks.map { it.uri })
        assertEquals(0L, report.trackedHourMilliseconds)
    }

    @Test fun weekUsesCalendarWeekForTotalsAndSessions() {
        val monday = LocalDate.of(2026, 12, 28)
        val sunday = monday.minusDays(1)
        val rows = listOf(day(sunday, "old", 1000), day(monday, "new", 2000), day(today, "old", 3000))
        val history = listOf(session(sunday, "old"), session(monday, "new"), session(today, "old"))
        val report = WrappedAnalytics.report(rows, history, emptyList(), WrappedRange.WEEK, today, 2026, zone)
        assertEquals(monday, report.dateRange.start)
        assertEquals(5000L, report.totalMilliseconds)
        assertEquals(2, report.sessions.size)
        assertEquals(listOf("new"), report.newTracks.map { it.uri })
    }

    @Test fun hourDistributionUsesDurationNotNumberOfStarts() {
        val rows = listOf(day(today, "long", 80_000L), day(today, "short", 20_000L, 10))
        val hours = listOf(ListeningHourEntity(today.toEpochDay(), 7, 80_000L), ListeningHourEntity(today.toEpochDay(), 21, 20_000L))
        val report = WrappedAnalytics.report(rows, emptyList(), hours, WrappedRange.TODAY, today, 2026, zone)
        assertEquals(100_000L, report.trackedHourMilliseconds)
        assertEquals(100_000L, report.chart.sumOf { it.milliseconds })
        assertEquals(80_000L, report.hourBuckets[7])
        assertEquals(80_000L, report.weekdayHourBuckets[today.dayOfWeek.value - 1][3])
        assertEquals("long", report.tracks.first().uri)
    }

    @Test fun unknownMetadataNeverInventsGenresOrArtists() {
        val rows = listOf(day(today, "one", 1000, artist = "Unknown artist"), day(today, "two", 2000, artist = "Artist"), day(today, "three", 3000, artist = "artist"))
        val report = WrappedAnalytics.report(rows, emptyList(), emptyList(), WrappedRange.ALL, today, 2026, zone)
        assertEquals(1, report.artists.size)
        assertEquals(5000L, report.artists.single().milliseconds)
        val genres = WrappedAnalytics.genreRanks(report.tracks, mapOf("one" to null, "two" to "Jazz", "three" to "jazz"))
        assertEquals(1, genres.size)
        assertEquals(5000L, genres.single().milliseconds)
    }

    @Test fun emptyRangeHasNoSyntheticValues() {
        val report = WrappedAnalytics.report(emptyList(), emptyList(), emptyList(), WrappedRange.YEAR, today, 2025, zone)
        assertEquals(0L, report.totalMilliseconds)
        assertEquals(0, report.starts)
        assertTrue(report.tracks.isEmpty())
        assertTrue(report.artists.isEmpty())
        assertTrue(report.newTracks.isEmpty())
        assertEquals(12, report.chart.size)
        assertEquals(0L, report.chart.sumOf { it.milliseconds })
    }
}

class ListeningTimelineTrackerTest {
    private val zone = ZoneId.of("UTC")
    private val anchor = Instant.parse("2026-12-31T23:59:58Z").toEpochMilli()
    private fun obs(ms: Long, uri: String? = "A", playing: Boolean = true) = ListeningObservation(uri, playing, ms, anchor + ms, zone)

    @Test fun recordsOnlyActualPlaybackAndNotPauseResumeAsNewStart() {
        val tracker = ListeningTimelineTracker()
        assertNull(tracker.observe(obs(0, playing = false)).start)
        assertEquals("A", tracker.observe(obs(100)).start!!.trackUri)
        assertNull(tracker.observe(obs(600)).start)
        val paused = tracker.observe(obs(1100, playing = false))
        assertEquals(1000L, paused.time.sumOf { it.playedMs })
        assertNull(tracker.observe(obs(1600, playing = false)).start)
        assertNull(tracker.observe(obs(3100)).start)
        val switched = tracker.observe(obs(3600, uri = "B"))
        assertEquals("B", switched.start!!.trackUri)
        assertEquals(500L, switched.time.sumOf { it.playedMs })
    }

    @Test fun intervalSplitsAtMidnight() {
        val slices = splitListeningInterval("A", anchor, 5000L, zone)
        assertEquals(2, slices.size)
        assertEquals(2000L, slices[0].playedMs)
        assertEquals(23, slices[0].hour)
        assertEquals(3000L, slices[1].playedMs)
        assertEquals(0, slices[1].hour)
        assertEquals(slices[0].day + 1, slices[1].day)
    }

    @Test fun unknownGapDoesNotInventListeningTime() {
        val tracker = ListeningTimelineTracker()
        tracker.observe(obs(0))
        assertTrue(tracker.observe(obs(60_000, playing = false)).time.isEmpty())
    }

    @Test fun batchesArePersistedAtFiveSeconds() {
        val tracker = ListeningTimelineTracker()
        val updates = (0..10).map { tracker.observe(obs(it * 500L)) } + tracker.observe(obs(5000, playing = false))
        assertEquals(5000L, updates.flatMap { it.time }.sumOf { it.playedMs })
        assertEquals(1, updates.count { it.start != null })
    }
}
