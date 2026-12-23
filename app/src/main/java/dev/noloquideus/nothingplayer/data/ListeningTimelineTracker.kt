package dev.noloquideus.nothingplayer.data

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class ListeningTimeSlice(val trackUri: String, val day: Long, val hour: Int, val playedMs: Long)
data class ListeningStart(val trackUri: String, val wallMs: Long, val day: Long)
data class ListeningObservation(
    val trackUri: String?,
    val isPlaying: Boolean,
    val monotonicMs: Long,
    val wallMs: Long,
    val zone: ZoneId,
)
data class ListeningUpdate(val start: ListeningStart?, val time: List<ListeningTimeSlice>)

/**
 * The poll snapshots arrive every 500ms during playback. Measure active elapsed
 * time, not position jumps (seeks, speed changes or loops). On an unobserved
 * gap longer than five seconds avoid inventing listening time.
 */
class ListeningTimelineTracker {
    private var previous: ListeningObservation? = null
    private var startedTrack: String? = null
    private val pending = linkedMapOf<Triple<String, Long, Int>, Long>()

    fun observe(current: ListeningObservation): ListeningUpdate {
        val old = previous
        val oldTrack = old?.trackUri
        val changed = current.trackUri != oldTrack
        if (changed) startedTrack = null

        if (old != null && oldTrack != null && old.isPlaying) {
            val elapsed = current.monotonicMs - old.monotonicMs
            if (elapsed in 1..5_000L) {
                for (slice in splitListeningInterval(oldTrack, old.wallMs, elapsed, old.zone)) {
                    val key = Triple(slice.trackUri, slice.day, slice.hour)
                    pending[key] = (pending[key] ?: 0L) + slice.playedMs
                }
            }
        }

        val start = current.trackUri?.takeIf { current.isPlaying && it != startedTrack }?.let {
            startedTrack = it
            ListeningStart(it, current.wallMs, Instant.ofEpochMilli(current.wallMs).atZone(current.zone).toLocalDate().toEpochDay())
        }
        val shouldFlush = changed || !current.isPlaying || pending.values.sum() >= 5_000L || pending.size > 1
        val time = if (shouldFlush) pending.map { (key, ms) ->
            ListeningTimeSlice(key.first, key.second, key.third, ms)
        }.also { pending.clear() } else emptyList()
        previous = current
        return ListeningUpdate(start, time)
    }
}

internal fun splitListeningInterval(uri: String, wallMs: Long, elapsedMs: Long, zone: ZoneId): List<ListeningTimeSlice> {
    if (elapsedMs <= 0L) return emptyList()
    val end = wallMs + elapsedMs
    var cursor = wallMs
    val slices = mutableListOf<ListeningTimeSlice>()
    while (cursor < end) {
        val date = Instant.ofEpochMilli(cursor).atZone(zone)
        val nextHour = date.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
        val limit = minOf(end, nextHour.coerceAtLeast(cursor + 1L))
        slices += ListeningTimeSlice(uri, date.toLocalDate().toEpochDay(), date.hour, limit - cursor)
        cursor = limit
    }
    return slices
}
