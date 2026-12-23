package dev.noloquideus.nothingplayer.playback

/** A/B points belong to one queue item, never to the next track. */
internal data class TrackLoop(val mediaId: String? = null, val startMs: Long? = null, val endMs: Long? = null) {
    fun isActiveFor(id: String?): Boolean = id != null && id == mediaId && startMs != null && endMs != null && endMs > startMs
    fun setStart(id: String?, position: Long): TrackLoop {
        if (id == null) return TrackLoop()
        val start = position.coerceAtLeast(0L)
        return TrackLoop(id, start, endMs?.takeIf { id == mediaId && it > start })
    }
    fun setEnd(id: String?, position: Long): TrackLoop {
        if (id != mediaId || startMs == null) return this
        return copy(endMs = position.takeIf { it > startMs })
    }
    fun transition(id: String?): TrackLoop = if (id == mediaId) this else TrackLoop()
    fun seekTarget(id: String?, position: Long): Long? = startMs?.takeIf { isActiveFor(id) && position >= endMs!! }
}
