package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import dev.noloquideus.nothingplayer.playback.AudioSignalMeter
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class SignalMonitorTapTest {
    @Before
    fun resetOwner() {
        PcmOwnerCoordinator.reset()
    }


    @After
    fun clearOwner() {
        PcmOwnerCoordinator.reset()
    }


    @Test
    fun sixDbPreampRaisesOutputAndLeavesInputUnchanged() {
        val chain = MonitorChain()
        try {
            chain.apply(
                EqualizerSettings(
                    enabled = true,
                    selectedEngine = AudioEngineType.NOTHING_DSP,
                    limiterEnabled = false,
                    preampDb = 6f,
                ),
            )
            chain.process(constantStereo(0.2f, 4_096))
            val input = chain.requireInput()
            val output = chain.requireOutput()
            val expectedInput = db(0.2f)
            val expectedOutput = db(0.2f * dbToLinear(6f))
            assertEquals(expectedInput, input.leftPeakDbfs, 0.35f)
            assertEquals(expectedInput, input.rightPeakDbfs, 0.35f)
            assertEquals(expectedOutput, output.leftPeakDbfs, 0.5f)
            assertEquals(expectedOutput, output.rightPeakDbfs, 0.5f)
            assertTrue(output.leftPeakDbfs > input.leftPeakDbfs + 5f)
            assertFalse(output.excludesSystemPostEffect)
        } finally {
            chain.close()
        }
    }


    @Test
    fun audioFxMonitorKeepsMedia3PcmAndMarksSystemPostEffect() {
        val chain = MonitorChain()
        try {
            chain.apply(
                EqualizerSettings(
                    enabled = true,
                    selectedEngine = AudioEngineType.ANDROID_AUDIO_FX,
                    limiterEnabled = false,
                    preampDb = 6f,
                ),
            )
            chain.process(constantStereo(0.2f, 4_096))
            val input = chain.requireInput()
            val output = chain.requireOutput()
            assertEquals(db(0.2f), input.leftPeakDbfs, 0.35f)
            assertEquals(input.leftPeakDbfs, output.leftPeakDbfs, 0.35f)
            assertTrue(output.excludesSystemPostEffect)
        } finally {
            chain.close()
        }
    }


    @Test
    fun resetAndReleaseDuringAnalysisDoNotCrashTheWorker() {
        val meter = AudioSignalMeter()
        meter.onMetrics = { }
        meter.configure(48_000, 2)
        val samples = FloatArray(512) { 0.2f }
        val worker = Thread {
            repeat(200) { meter.observeInterleaved(samples) }
        }
        worker.start()
        repeat(40) {
            meter.resetStream()
            meter.reset()
        }
        worker.join(2_000)
        meter.release()
        meter.configure(48_000, 2)
        meter.observeInterleaved(samples)
        meter.release()
        assertFalse(worker.isAlive)
    }


    @Test
    fun fullControlQueueKeepsConfigureResetAndRelease() {
        val meter = AudioSignalMeter()
        var latest: AudioSignalMetrics? = null
        meter.onMetrics = { latest = it }
        meter.configure(48_000, 1)
        val mono = FloatArray(2_048) { 0.2f }
        repeat(32) { meter.observeInterleaved(mono) }
        meter.reset()
        meter.configure(48_000, 2)
        meter.resetStream()
        val stereo = FloatArray(4_096) { 0.4f }
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && (latest == null || latest!!.leftPeakDbfs < -12f)) {
            meter.observeInterleaved(stereo)
            Thread.sleep(5)
        }
        val published = requireNotNull(latest) { "Signal Monitor published nothing after configure/reset" }
        assertEquals(db(0.4f), published.leftPeakDbfs, 0.4f)
        meter.release()
        meter.configure(48_000, 2)
        latest = null
        val after = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < after && latest == null) {
            meter.observeInterleaved(stereo)
            Thread.sleep(5)
        }
        assertTrue("Release was lost and blocked the next configure", latest != null)
        meter.release()
    }


    @Test
    fun configureReleaseCyclesStopTheMonitorWorker() {
        val meter = AudioSignalMeter()
        meter.onMetrics = { }
        val samples = FloatArray(512) { 0.2f }
        val baseline = monitorThreadCount()
        repeat(100) {
            meter.configure(48_000, 2)
            meter.observeInterleaved(samples)
            meter.release()
        }
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && monitorThreadCount() > baseline) Thread.sleep(10)
        assertTrue("Signal Monitor worker stayed alive after release", monitorThreadCount() <= baseline)
        meter.configure(48_000, 2)
        meter.observeInterleaved(samples)
        meter.release()
    }


    @Test
    fun controlCommandDoesNotLeaveQueuedPcmUnprocessed() {
        val meter = AudioSignalMeter()
        var latest: AudioSignalMetrics? = null
        meter.onMetrics = { latest = it }
        meter.configure(48_000, 2)
        val samples = FloatArray(4_800) { 0.35f }
        meter.reset()
        meter.observeInterleaved(samples)
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && latest == null) Thread.sleep(5)
        val published = requireNotNull(latest) { "Queued PCM stayed unprocessed after a control command" }
        assertEquals(db(0.35f), published.leftPeakDbfs, 0.4f)
        meter.release()
    }


    @Test
    fun producerAndReleaseDoNotShareDecodeScratch() {
        val meter = AudioSignalMeter()
        var latest: AudioSignalMetrics? = null
        meter.onMetrics = { latest = it }
        meter.configure(48_000, 2)
        val start = java.util.concurrent.CountDownLatch(1)
        val producer = Thread {
            start.await()
            val buffer = floatBuffer(FloatArray(4_096) { 0.3f })
            repeat(40) {
                buffer.position(0)
                meter.observeByteBuffer(buffer, C.ENCODING_PCM_FLOAT)
            }
        }
        producer.start()
        start.countDown()
        meter.release()
        producer.join(2_000)
        meter.configure(48_000, 2)
        val after = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < after && latest == null) {
            meter.observeInterleaved(FloatArray(4_096) { 0.3f })
            Thread.sleep(5)
        }
        assertTrue("Meter did not recover after concurrent release", latest != null)
        meter.release()
        assertFalse(producer.isAlive)
    }


    @Test
    fun fullAnalysisQueueCountsSkippedFramesAndMarksMetricsIncomplete() {
        val meter = AudioSignalMeter()
        var latest: AudioSignalMetrics? = null
        meter.onMetrics = { latest = it }
        meter.configure(48_000, 2)
        val samples = FloatArray(4_096) { 0.25f }
        repeat(400) { meter.observeInterleaved(samples) }
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && (latest == null || meter.skippedFrameCount() == 0)) {
            meter.observeInterleaved(samples)
            Thread.sleep(5)
        }
        assertTrue("Signal Monitor skipped no frames after queue overflow", meter.skippedFrameCount() > 0)
        val published = latest
        if (published != null) assertTrue(published.incomplete)
        meter.release()
    }


    private inner class MonitorChain {
        private val parametric = ParametricEqAudioProcessor()
        private val native = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        private var input: AudioSignalMetrics? = null
        private var output: AudioSignalMetrics? = null


        fun apply(settings: EqualizerSettings) {
            parametric.onInputMetrics = { input = it }
            native.onOutputMetrics = { output = it }
            parametric.setSettings(settings)
            native.setSettings(settings)
            val format = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
            parametric.configure(format)
            native.configure(format)
        }


        fun process(samples: FloatArray) {
            parametric.queueInput(floatBuffer(samples))
            native.queueInput(parametric.getOutput().order(ByteOrder.LITTLE_ENDIAN))
            native.getOutput()
        }


        fun requireInput(): AudioSignalMetrics {
            val deadline = System.currentTimeMillis() + 1_000
            while (input == null && System.currentTimeMillis() < deadline) Thread.sleep(10)
            return requireNotNull(input) { "pre-DSP monitor published nothing" }
        }


        fun requireOutput(): AudioSignalMetrics {
            val deadline = System.currentTimeMillis() + 1_000
            while (output == null && System.currentTimeMillis() < deadline) Thread.sleep(10)
            return requireNotNull(output) { "post-DSP monitor published nothing" }
        }


        fun close() {
            parametric.reset()
            native.reset()
        }
    }


    private fun constantStereo(value: Float, frames: Int): FloatArray = FloatArray(frames * 2) { value }


    private fun floatBuffer(samples: FloatArray): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.asFloatBuffer().put(samples)
        buffer.position(0)
        return buffer
    }


    private fun db(value: Float): Float = (20f * log10(value.coerceAtLeast(1e-6f))).coerceIn(-120f, 6f)


    private fun dbToLinear(db: Float): Float = Math.pow(10.0, db / 20.0).toFloat()


    private fun monitorThreadCount(): Int = Thread.getAllStackTraces().keys.count { it.name == "nothing-signal-monitor" && it.isAlive }
}
