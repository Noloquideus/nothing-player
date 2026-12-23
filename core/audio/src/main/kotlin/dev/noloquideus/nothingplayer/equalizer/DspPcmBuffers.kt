package dev.noloquideus.nothingplayer.equalizer

import java.util.concurrent.atomic.AtomicBoolean

internal class PcmFifo(capacity: Int = 8_192, private val maxSamples: Int = 384_000) {
    private var data = FloatArray(capacity.coerceAtLeast(1).coerceAtMost(maxSamples.coerceAtLeast(1)))
    private var start = 0
    private var size = 0


    fun available(): Int = size


    var producedFrames: Long = 0
        private set


    fun startFrame(channels: Int): Long = producedFrames - available() / channels.coerceAtLeast(1)


    fun write(samples: FloatArray, channels: Int = 2, count: Int = samples.size): Boolean {
        if (count <= 0) return true
        if (size + count > maxSamples) return false
        return writeFrom(samples, count, channels) == count
    }


    fun writeFrom(samples: FloatArray, count: Int = samples.size, channels: Int = 2): Int {
        if (count <= 0) return 0
        val width = channels.coerceAtLeast(1)
        val room = (maxSamples - size).coerceAtLeast(0)
        val raw = minOf(count, samples.size, room)
        val accepted = if (count % width == 0) raw - (raw % width) else raw
        if (accepted <= 0) return 0
        ensure(size + accepted)
        for (index in 0 until accepted) {
            data[(start + size) % data.size] = samples[index]
            size++
        }
        producedFrames += accepted / width
        return accepted
    }


    fun read(count: Int): FloatArray {
        val take = count.coerceAtMost(size).coerceAtLeast(0)
        val out = FloatArray(take)
        readInto(out, take)
        return out
    }


    fun readInto(dest: FloatArray, count: Int): Int = readInto(dest, 0, count)


    fun readInto(dest: FloatArray, offset: Int, count: Int): Int {
        val take = count.coerceAtMost(size).coerceAtMost((dest.size - offset).coerceAtLeast(0)).coerceAtLeast(0)
        for (index in 0 until take) dest[offset + index] = data[(start + index) % data.size]
        start = if (data.isEmpty()) 0 else (start + take) % data.size
        size -= take
        return take
    }


    fun drain(): FloatArray = read(size)


    fun clear() {
        start = 0
        size = 0
        producedFrames = 0
    }


    private fun ensure(needed: Int) {
        if (needed <= data.size) return
        var nextSize = data.size.coerceAtLeast(1)
        while (nextSize < needed) nextSize = (nextSize * 2).coerceAtMost(maxSamples)
        val next = FloatArray(nextSize)
        for (index in 0 until size) next[index] = data[(start + index) % data.size]
        data = next
        start = 0
    }
}

internal class ExclusiveEngine(private val delegate: RealtimeDspEngine) : RealtimeDspEngine {
    private val closed = AtomicBoolean(false)
    internal val statusOwner: Any get() = delegate
    override val name: String get() = delegate.name


    override fun configure(sampleRate: Int, channels: Int) = delegate.configure(sampleRate, channels)


    override fun setSettings(settings: EqualizerSettings) = delegate.setSettings(settings)


    override fun configurationAccepted(): Boolean = delegate.configurationAccepted()


    override fun process(input: FloatArray): FloatArray = delegate.process(input)


    override fun processInto(input: FloatArray, output: FloatArray): Int = delegate.processInto(input, output)


    override fun pendingOutputSamples(): Int = delegate.pendingOutputSamples()


    override fun drainPendingInto(output: FloatArray): Int = delegate.drainPendingInto(output)
    override fun drainPendingInto(output: FloatArray, maxSamples: Int): Int = delegate.drainPendingInto(output, maxSamples)


    override fun drain(): FloatArray = delegate.drain()


    override fun latencySamples(): Int = delegate.latencySamples()

    override fun preparedFirHeadroomDb(): Float? = delegate.preparedFirHeadroomDb()


    override fun gainReductionDb(): Float = delegate.gainReductionDb()


    override fun activeFilterCount(): Int = delegate.activeFilterCount()


    override fun fifoOccupancy(): Int = delegate.fifoOccupancy()


    override fun reset() = delegate.reset()


    override fun close() {
        if (closed.compareAndSet(false, true)) delegate.close()
    }
}
