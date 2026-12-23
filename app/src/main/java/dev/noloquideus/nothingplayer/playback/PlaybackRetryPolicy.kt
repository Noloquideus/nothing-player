package dev.noloquideus.nothingplayer.playback

/** Per-chain budget: a repeat-all queue consisting of broken files must not spin forever. */
internal class PlaybackRetryPolicy {
    data class Action(val retry: Boolean, val delayMs: Long)
    private val failed = mutableSetOf<String>()
    private var id: String? = null
    private var attempts = 0

    fun failure(mediaId: String, radio: Boolean, permanent: Boolean): Action {
        if (id != mediaId) { id = mediaId; attempts = 0 }
        attempts++
        val retry = !permanent && attempts <= (if (radio) 4 else 3)
        if (!retry) failed += mediaId
        return Action(retry, if (retry) (attempts * (if (radio) 1_500L else 1_000L)).coerceAtMost(6_000L) else 250L)
    }

    fun canSkipTo(next: String?): Boolean = next != null && next != id && next !in failed
    fun reset() { id = null; attempts = 0; failed.clear() }
}
