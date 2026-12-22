package dev.noloquideus.nothingplayer.performance

import android.view.Window
import androidx.metrics.performance.FrameData
import androidx.metrics.performance.JankStats
import kotlin.math.ceil

/** Bounded, process-local UI timing. No screen content, identifiers or logs are retained. */
internal class FrameTimingAccumulator(private val capacity: Int = 256) {
    init { require(capacity > 0) }
    private val recent = LongArray(capacity)
    private var count = 0
    private var next = 0
    private var frames = 0L
    private var janky = 0L
    private var maximum = 0L

    @Synchronized fun record(durationNs: Long, isJank: Boolean) {
        val duration = durationNs.coerceAtLeast(0)
        frames++
        if (isJank) janky++
        maximum = maxOf(maximum, duration)
        recent[next] = duration
        next = (next + 1) % capacity
        count = (count + 1).coerceAtMost(capacity)
    }

    @Synchronized fun reset() {
        frames = 0
        janky = 0
        maximum = 0
        count = 0
        next = 0
    }

    @Synchronized fun snapshot(): PerformanceMonitor.Snapshot {
        val start = if (count < capacity) 0 else next
        val samples = LongArray(count) { recent[(start + it) % capacity] }
        val ordered = samples.sortedArray()
        fun percentile(fraction: Double): Float =
            if (ordered.isEmpty()) 0f else ordered[(ceil(ordered.size * fraction).toInt() - 1).coerceIn(0, ordered.lastIndex)] / 1_000_000f
        return PerformanceMonitor.Snapshot(
            frames = frames, jankyFrames = janky, maxFrameMs = maximum / 1_000_000f,
            p50Ms = percentile(.50), p95Ms = percentile(.95), p99Ms = percentile(.99),
            recentMs = samples.map { it / 1_000_000f },
        )
    }
}

/** Local foreground-window measurements. Nothing is persisted or uploaded. */
class PerformanceMonitor(window: Window) {
    private val timings = FrameTimingAccumulator()
    private val stats = JankStats.createAndTrack(window, object : JankStats.OnFrameListener {
        override fun onFrame(frameData: FrameData) {
            timings.record(frameData.frameDurationUiNanos, frameData.isJank)
        }
    })
    fun start() { stats.isTrackingEnabled = true }
    fun stop() { stats.isTrackingEnabled = false }
    fun reset() = timings.reset()
    fun snapshot(): Snapshot = timings.snapshot()

    data class Snapshot(
        val frames: Long = 0,
        val jankyFrames: Long = 0,
        val maxFrameMs: Float = 0f,
        val p50Ms: Float = 0f,
        val p95Ms: Float = 0f,
        val p99Ms: Float = 0f,
        val recentMs: List<Float> = emptyList(),
    ) {
        val jankPercent: Float get() = if (frames > 0) jankyFrames * 100f / frames else 0f
    }
}
