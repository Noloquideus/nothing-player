package dev.noloquideus.nothingplayer.equalizer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong


data class DspPerformanceSnapshot(
    val sampleRate: Int = 48_000,
    val framesPerBlock: Int = 0,
    val budgetMs: Float = 0f,
    val processingMs: Float = 0f,
    val p50Ms: Float = 0f,
    val p95Ms: Float = 0f,
    val p99Ms: Float = 0f,
    val maxProcessingMs: Float = 0f,
    val budgetUsage: Float = 0f,
    val underruns: Int = 0,
    val allocationsPerSecond: Int = 0,
    val prepareMs: Float = 0f,
    val jniMs: Float = 0f,
    val activeFilters: Int = 0,
    val fifoOccupancy: Int = 0,
    val live: Boolean = false,
)


object DspPerformanceMonitor {
    private val _snapshot = MutableStateFlow(DspPerformanceSnapshot())
    val snapshot: StateFlow<DspPerformanceSnapshot> = _snapshot.asStateFlow()
    private val allocations = AtomicInteger(0)
    private val underruns = AtomicInteger(0)
    private val maxProcessingNs = AtomicLong(0L)
    private val timesNs = LongArray(128)
    private var timeCount = 0
    private var timeIndex = 0
    private var windowStartNs = System.nanoTime()
    private var lastAllocations = 0
    private var lastPublishNs = 0L
    private var prepareMs = 0f
    private var jniMs = 0f


    fun recordAllocation(count: Int = 1) {
        if (count > 0) allocations.addAndGet(count)
    }


    fun recordProcess(sampleRate: Int, frames: Int, elapsedNs: Long, activeFilters: Int, fifoOccupancy: Int) {
        val rate = sampleRate.coerceAtLeast(1)
        val budgetNs = if (frames > 0) frames * 1_000_000_000L / rate else 0L
        if (budgetNs > 0L && elapsedNs > budgetNs) underruns.incrementAndGet()
        maxProcessingNs.updateAndGet { current -> maxOf(current, elapsedNs) }
        synchronized(timesNs) {
            timesNs[timeIndex] = elapsedNs
            timeIndex = (timeIndex + 1) % timesNs.size
            if (timeCount < timesNs.size) timeCount++
        }
        val now = System.nanoTime()
        val elapsedWindow = now - windowStartNs
        var allocPerSec = _snapshot.value.allocationsPerSecond
        if (elapsedWindow >= 1_000_000_000L) {
            val total = allocations.get()
            allocPerSec = ((total - lastAllocations) * 1_000_000_000L / elapsedWindow).toInt()
            lastAllocations = total
            windowStartNs = now
        }
        if (now - lastPublishNs < 50_000_000L && _snapshot.value.live) return
        lastPublishNs = now
        val processingMs = elapsedNs / 1_000_000f
        val budgetMs = budgetNs / 1_000_000f
        val percentiles = percentilesMs()
        _snapshot.value = _snapshot.value.copy(
            sampleRate = rate,
            framesPerBlock = frames,
            budgetMs = budgetMs,
            processingMs = processingMs,
            p50Ms = percentiles[0],
            p95Ms = percentiles[1],
            p99Ms = percentiles[2],
            maxProcessingMs = maxProcessingNs.get() / 1_000_000f,
            budgetUsage = if (budgetMs > 0f) (processingMs / budgetMs).coerceAtLeast(0f) else 0f,
            underruns = underruns.get(),
            allocationsPerSecond = allocPerSec,
            prepareMs = prepareMs,
            jniMs = jniMs,
            activeFilters = activeFilters,
            fifoOccupancy = fifoOccupancy,
            live = true,
        )
    }


    fun recordPrepare(elapsedNs: Long) {
        prepareMs = elapsedNs / 1_000_000f
        _snapshot.value = _snapshot.value.copy(prepareMs = prepareMs)
    }


    fun recordJni(elapsedNs: Long) {
        jniMs = elapsedNs / 1_000_000f
    }


    fun resetPeaks() {
        maxProcessingNs.set(0L)
        underruns.set(0)
        synchronized(timesNs) {
            timeCount = 0
            timeIndex = 0
        }
        _snapshot.value = _snapshot.value.copy(maxProcessingMs = 0f, underruns = 0, p50Ms = 0f, p95Ms = 0f, p99Ms = 0f)
    }


    private fun percentilesMs(): FloatArray {
        val copy: LongArray
        val count: Int
        synchronized(timesNs) {
            count = timeCount
            if (count == 0) return floatArrayOf(0f, 0f, 0f)
            copy = LongArray(count)
            val start = if (timeCount < timesNs.size) 0 else timeIndex
            for (index in 0 until count) copy[index] = timesNs[(start + index) % timesNs.size]
        }
        copy.sort()
        fun at(fraction: Float): Float {
            val index = ((count - 1) * fraction).toInt().coerceIn(0, count - 1)
            return copy[index] / 1_000_000f
        }
        return floatArrayOf(at(.50f), at(.95f), at(.99f))
    }
}
