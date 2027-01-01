package dev.noloquideus.nothingplayer.progress

/** Supported UI update targets. A display or audio source can provide fewer frames. */
object VisualizationFrameRate {
    val options = listOf(15, 30, 60, 120)
    fun normalize(fps: Int): Int = fps.takeIf { it in options } ?: 30
    fun periodNanos(fps: Int): Long = 1_000_000_000L / normalize(fps)
}

/** Retains fractional timing across callbacks and skips missed frames instead of catching up. */
class VisualizationFramePacer(fps: Int) {
    private val period = VisualizationFrameRate.periodNanos(fps)
    private var next: Long? = null

    fun accepts(frameNanos: Long): Boolean {
        val deadline = next
        if (deadline == null) {
            next = frameNanos + period
            return true
        }
        // Allow sub-millisecond display timestamp jitter without halving 120 Hz to 60 Hz.
        val elapsed = frameNanos + 250_000L - deadline
        if (elapsed < 0) return false
        next = deadline + (elapsed / period + 1) * period
        return true
    }
}
