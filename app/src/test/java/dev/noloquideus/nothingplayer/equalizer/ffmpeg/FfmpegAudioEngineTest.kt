package dev.noloquideus.nothingplayer.equalizer.ffmpeg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FfmpegAudioEngineTest {
    @Test
    fun rejectsUnsupportedFormatBeforeCallingBackend() {
        var calls = 0
        val engine = FfmpegAudioEngine(object : FfmpegAudioEngine.Backend {
            override val isAvailable = true
            override fun resample(pcm: FloatArray, inputSampleRate: Int, outputSampleRate: Int, channels: Int, outputFramesCapacity: Int): FloatArray? {
                calls++
                return pcm
            }
        })

        val result = engine.resample(
            pcm = floatArrayOf(0f, 0f),
            input = FfmpegAudioEngine.PcmFormat(48_000, 3),
            output = FfmpegAudioEngine.PcmFormat(44_100, 3),
        )

        assertTrue(result is FfmpegAudioEngine.Result.Rejected)
        assertEquals(0, calls)
    }

    @Test
    fun unavailableBackendFailsClosed() {
        val engine = FfmpegAudioEngine(object : FfmpegAudioEngine.Backend {
            override val isAvailable = false
            override fun resample(pcm: FloatArray, inputSampleRate: Int, outputSampleRate: Int, channels: Int, outputFramesCapacity: Int): FloatArray? = error("must not run")
        })

        val result = engine.resample(
            pcm = FloatArray(480),
            input = FfmpegAudioEngine.PcmFormat(48_000, 2),
            output = FfmpegAudioEngine.PcmFormat(44_100, 2),
        )

        assertTrue(result is FfmpegAudioEngine.Result.Unavailable)
    }

    @Test
    fun successfulBackendReceivesBoundedCapacityAndPreservesFormat() {
        var capacity = 0
        val outputPcm = FloatArray(440)
        val engine = FfmpegAudioEngine(object : FfmpegAudioEngine.Backend {
            override val isAvailable = true
            override fun resample(pcm: FloatArray, inputSampleRate: Int, outputSampleRate: Int, channels: Int, outputFramesCapacity: Int): FloatArray? {
                capacity = outputFramesCapacity
                return outputPcm
            }
        })

        val format = FfmpegAudioEngine.PcmFormat(44_100, 2)
        val result = engine.resample(FloatArray(480), FfmpegAudioEngine.PcmFormat(48_000, 2), format)

        assertTrue(result is FfmpegAudioEngine.Result.Success)
        assertEquals(format, (result as FfmpegAudioEngine.Result.Success).format)
        assertEquals(outputPcm.size, result.pcm.size)
        assertTrue(capacity in 1..FfmpegAudioEngine.MAX_OUTPUT_FRAMES)
    }

    @Test
    fun rejectsBlocksThatCouldExhaustMemory() {
        val engine = FfmpegAudioEngine(object : FfmpegAudioEngine.Backend {
            override val isAvailable = true
            override fun resample(pcm: FloatArray, inputSampleRate: Int, outputSampleRate: Int, channels: Int, outputFramesCapacity: Int): FloatArray? = error("must not run")
        })

        val result = engine.resample(
            FloatArray((FfmpegAudioEngine.MAX_INPUT_FRAMES + 1) * 2),
            FfmpegAudioEngine.PcmFormat(48_000, 2),
            FfmpegAudioEngine.PcmFormat(48_000, 2),
        )

        assertTrue(result is FfmpegAudioEngine.Result.Rejected)
    }
}
