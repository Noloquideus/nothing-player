package dev.noloquideus.nothingplayer.performance

import android.view.Window
import androidx.metrics.performance.FrameData
import androidx.metrics.performance.JankStats
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * In-memory frame diagnostics for local profiling only. Nothing is persisted or
 * uploaded; the values are intentionally process-local and reset on restart.
 */
class PerformanceMonitor(window: Window) {
    private val frames = AtomicLong(0)
    private val jankyFrames = AtomicLong(0)
    private val maxFrameNs = AtomicLong(0)
    private val latestState = AtomicReference<String?>(null)

    private val stats = JankStats.createAndTrack(window, object : JankStats.OnFrameListener {
        override fun onFrame(frameData: FrameData) {
            frames.incrementAndGet()
            if (frameData.isJank) jankyFrames.incrementAndGet()
            maxFrameNs.updateAndGet { current -> maxOf(current, frameData.frameDurationUiNanos) }
            latestState.set(frameData.states.joinToString(",") { "${it.key}=${it.value}" })
        }
    })

    fun start() {
        stats.isTrackingEnabled = true
    }

    fun stop() {
        stats.isTrackingEnabled = false
    }

    fun snapshot(): Snapshot = Snapshot(
        frames = frames.get(),
        jankyFrames = jankyFrames.get(),
        maxFrameMs = maxFrameNs.get() / 1_000_000f,
        latestState = latestState.get(),
    )

    data class Snapshot(
        val frames: Long,
        val jankyFrames: Long,
        val maxFrameMs: Float,
        val latestState: String?,
    )
}
