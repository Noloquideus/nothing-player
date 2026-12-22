package dev.noloquideus.nothingplayer.equalizer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicLongArray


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
    val deadlineMisses: Int = 0,
    val underruns: Int = 0,
    val allocationsPerSecond: Int = 0,
    val prepareMs: Float = 0f,
    val jniMs: Float = 0f,
    val activeFilters: Int = 0,
    val fifoOccupancy: Int = 0,
    val fifoCapacity: Int = 384_000,
    val latencyMs: Float = 0f,
    val history: FloatArray = FloatArray(0),
    val stable: Boolean = false,
    val live: Boolean = false,
)


object DspPerformanceMonitor {
    private val _snapshot = MutableStateFlow(DspPerformanceSnapshot())
    val snapshot: StateFlow<DspPerformanceSnapshot> = _snapshot.asStateFlow()
    private val allocations = AtomicInteger(0)
    private val deadlineMisses = AtomicInteger(0)
    private val underruns = AtomicInteger(0)
    private val maxProcessingNs = AtomicLong(0L)
    private val timesNs = AtomicLongArray(128)
    private val history = FloatArray(64)
    private val timeCount = AtomicInteger(0)
    private val timeIndex = AtomicInteger(0)
    private val historyCount = AtomicInteger(0)
    private val historyIndex = AtomicInteger(0)
    private var windowStartNs = System.nanoTime()
    private var lastAllocations = 0
    private val publishQueued = AtomicBoolean(false)
    private var prepareMs = 0f
    private var jniMs = 0f
    private var lastSampleRate = 48_000
    private var lastFrames = 0
    private var lastElapsedNs = 0L
    private var lastBudgetNs = 0L
    private var lastActiveFilters = 0
    private var lastFifoOccupancy = 0
    private var lastLatencySamples = 0
    private val recentMisses = AtomicInteger(0)
    private val publisher = Executors.newSingleThreadExecutor { task ->
        Thread(task, "nothing-dsp-monitor").apply { isDaemon = true }
    }


    fun recordAllocation(count: Int = 1) {
        if (count > 0 && !DspRuntimeStatusRegistry.isOfflineDiagnostic()) allocations.addAndGet(count)
    }


    fun recordUnderrun() {
        underruns.incrementAndGet()
        schedulePublish()
    }


    private fun schedulePublish() {
        if (!publishQueued.compareAndSet(false, true)) return
        publisher.execute {
            publishQueued.set(false)
            publish(System.nanoTime())
        }
    }


    fun recordProcess(sampleRate: Int, frames: Int, elapsedNs: Long, activeFilters: Int, fifoOccupancy: Int, latencySamples: Int = 0) {
        val rate = sampleRate.coerceAtLeast(1)
        val budgetNs = if (frames > 0) frames * 1_000_000_000L / rate else 0L
        if (budgetNs > 0L && elapsedNs > budgetNs) {
            deadlineMisses.incrementAndGet()
            recentMisses.incrementAndGet()
        } else {
            recentMisses.updateAndGet { current -> if (current > 0) current - 1 else 0 }
        }
        maxProcessingNs.updateAndGet { current -> maxOf(current, elapsedNs) }
        val slot = timeIndex.getAndIncrement()
        timesNs.set(slot % timesNs.length(), elapsedNs)
        timeCount.updateAndGet { current -> if (current < timesNs.length()) current + 1 else current }
        val usage = if (budgetNs > 0L) elapsedNs.toFloat() / budgetNs.toFloat() else 0f
        val historySlot = historyIndex.getAndIncrement()
        history[historySlot % history.size] = usage
        historyCount.updateAndGet { current -> if (current < history.size) current + 1 else current }
        lastSampleRate = rate
        lastFrames = frames
        lastElapsedNs = elapsedNs
        lastBudgetNs = budgetNs
        lastActiveFilters = activeFilters
        lastFifoOccupancy = fifoOccupancy
        lastLatencySamples = latencySamples
        schedulePublish()
    }


    fun recordPrepare(elapsedNs: Long) {
        prepareMs = elapsedNs / 1_000_000f
    }


    fun recordJni(elapsedNs: Long) {
        if (!DspRuntimeStatusRegistry.isOfflineDiagnostic()) jniMs = elapsedNs / 1_000_000f
    }


    fun resetPeaks() {
        maxProcessingNs.set(0L)
        deadlineMisses.set(0)
        underruns.set(0)
        recentMisses.set(0)
        timeCount.set(0)
        timeIndex.set(0)
        historyCount.set(0)
        historyIndex.set(0)
        _snapshot.value = _snapshot.value.copy(
            maxProcessingMs = 0f,
            deadlineMisses = 0,
            underruns = 0,
            p50Ms = 0f,
            p95Ms = 0f,
            p99Ms = 0f,
            history = FloatArray(0),
            stable = false,
            live = false,
        )
    }


    private fun publish(now: Long) {
        val elapsedWindow = now - windowStartNs
        var allocPerSec = _snapshot.value.allocationsPerSecond
        if (elapsedWindow >= 1_000_000_000L) {
            val total = allocations.get()
            allocPerSec = ((total - lastAllocations) * 1_000_000_000L / elapsedWindow).toInt()
            lastAllocations = total
            windowStartNs = now
        }
        val processingMs = lastElapsedNs / 1_000_000f
        val budgetMs = lastBudgetNs / 1_000_000f
        val percentiles = percentilesMs()
        val usage = if (budgetMs > 0f) (processingMs / budgetMs).coerceAtLeast(0f) else 0f
        val p95Budget = if (budgetMs > 0f) percentiles[1] / budgetMs else 0f
        val p99Budget = if (budgetMs > 0f) percentiles[2] / budgetMs else 0f
        val stable = p95Budget < 0.5f && p99Budget < 0.8f && recentMisses.get() == 0
        _snapshot.value = DspPerformanceSnapshot(
            sampleRate = lastSampleRate,
            framesPerBlock = lastFrames,
            budgetMs = budgetMs,
            processingMs = processingMs,
            p50Ms = percentiles[0],
            p95Ms = percentiles[1],
            p99Ms = percentiles[2],
            maxProcessingMs = maxProcessingNs.get() / 1_000_000f,
            budgetUsage = usage,
            deadlineMisses = deadlineMisses.get(),
            underruns = underruns.get(),
            allocationsPerSecond = allocPerSec,
            prepareMs = prepareMs,
            jniMs = jniMs,
            activeFilters = lastActiveFilters,
            fifoOccupancy = lastFifoOccupancy,
            fifoCapacity = 384_000,
            latencyMs = if (lastSampleRate > 0) lastLatencySamples * 1_000f / lastSampleRate else 0f,
            history = historySnapshot(),
            stable = stable,
            live = true,
        )
    }


    private fun historySnapshot(): FloatArray {
        val count = historyCount.get()
        val out = FloatArray(count)
        val start = if (count < history.size) 0 else historyIndex.get() % history.size
        for (index in 0 until count) out[index] = history[(start + index) % history.size]
        return out
    }


    private fun percentilesMs(): FloatArray {
        val count = timeCount.get()
        if (count == 0) return floatArrayOf(0f, 0f, 0f)
        val copy = LongArray(count)
        val start = if (count < timesNs.length()) 0 else timeIndex.get() % timesNs.length()
        for (index in 0 until count) copy[index] = timesNs.get((start + index) % timesNs.length())
        copy.sort()
        fun at(fraction: Float): Float {
            val index = ((count - 1) * fraction).toInt().coerceIn(0, count - 1)
            return copy[index] / 1_000_000f
        }
        return floatArrayOf(at(.50f), at(.95f), at(.99f))
    }
}
