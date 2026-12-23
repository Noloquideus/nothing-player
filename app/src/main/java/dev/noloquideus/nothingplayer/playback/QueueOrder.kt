package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.model.Track

/** Repository emissions refresh the metadata without replacing a user's queue order/membership. */
internal fun reconcileQueueOrder(ids: List<String>?, available: List<Track>, catalog: List<Track>): List<Track> {
    if (ids == null) return available.filter(Track::isAvailable).distinctBy(Track::uri)
    val byId = (catalog + available).filter(Track::isAvailable).associateBy(Track::uri)
    return ids.distinct().mapNotNull(byId::get)
}

/** Media3's move target is the final index after removal, so items before current cause a shift. */
internal fun playNextInsertIndex(current: Int, source: Int): Int = if (source in 0 until current) current else current + 1

internal fun queueRestorePosition(current: String?, saved: String?, selected: String, currentMs: Long, savedMs: Long, remember: Boolean): Long = when {
    current != null -> if (current == selected) currentMs.coerceAtLeast(0) else 0
    saved == selected && remember -> savedMs.coerceAtLeast(0)
    else -> 0
}

internal data class PendingPlayNext(
    val currentMediaId: String, val nextMediaId: String, val expectedOrder: List<String>,
    val createdNanos: Long = System.nanoTime(),
) {
    fun expired(nowNanos: Long = System.nanoTime()): Boolean = nowNanos - createdNanos > 3_000_000_000L
}

/** Put one requested index immediately after current without reshuffling the others. */
internal fun promoteShuffledNext(order: List<Int>, current: Int, next: Int): List<Int> {
    if (current == next || current !in order || next !in order) return order
    val remaining = order.filterNot { it == next }.toMutableList()
    remaining.add(remaining.indexOf(current) + 1, next)
    return remaining
}
