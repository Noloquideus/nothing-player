package dev.noloquideus.nothingplayer.equalizer

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ConvolutionStudioTest {
    @Test
    fun parsesStereo16BitWavWithUnknownOddChunk() {
        val samples = byteArrayOf(0, 0x40, 0, 0xc0.toByte(), 0, 0x20, 0, 0)
        val impulse = ConvolutionWav.parse(wav(1, 16, 2, 48_000, samples, extra = true))
        assertEquals(48_000, impulse.sampleRate)
        assertEquals(2, impulse.tapCount)
        assertArrayEquals(floatArrayOf(.5f, .25f), impulse.channels[0].toFloatArray(), .00001f)
        assertArrayEquals(floatArrayOf(-.5f, 0f), impulse.channels[1].toFloatArray(), .00001f)
    }

    @Test
    fun parsesSigned24BitAndFloat32Wav() {
        val signed = ConvolutionWav.parse(wav(1, 24, 1, 44_100, byteArrayOf(0, 0, 0xc0.toByte())))
        assertEquals(-.5f, signed.channels[0][0], .00001f)
        val raw = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(.125f).array()
        val float = ConvolutionWav.parse(wav(3, 32, 1, 44_100, raw))
        assertEquals(.125f, float.channels[0][0], .00001f)
    }

    @Test
    fun rejectsMalformedCompressedSilentAndNonFiniteInputs() {
        val valid = wav(1, 16, 1, 48_000, byteArrayOf(0, 0x40))
        assertRejected { ConvolutionWav.parse(valid.copyOf(valid.size - 1)) }
        assertRejected { ConvolutionWav.parse(valid.copyOf().also { it[0] = 0 }) }
        assertRejected { ConvolutionWav.parse(wav(6, 16, 1, 48_000, byteArrayOf(0, 0x40))) }
        assertRejected { ConvolutionWav.parse(wav(1, 16, 1, 48_000, byteArrayOf(0, 0))) }
        assertRejected { ConvolutionWav.parse(wav(3, 32, 1, 48_000, ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(Float.NaN).array())) }
        assertRejected { ConvolutionWav.parse(wav(1, 16, 1, 48_000, ByteArray((ConvolutionWav.MAX_SOURCE_TAPS + 1) * 2) { 4 })) }
        assertRejected { ConvolutionWav.read(ByteArrayInputStream(ByteArray(ConvolutionWav.MAX_BYTES + 1))) }
    }

    @Test
    fun adaptsSampleRateAndChannelsWithoutUnsafeBoost() {
        val mono = ConvolutionImpulseResponse.mono(24_000, floatArrayOf(.25f, .5f, .25f))
        val up = ConvolutionWav.forPlayback(mono, 48_000, 2)
        assertEquals(6, up[0].size)
        assertArrayEquals(up[0], up[1], .00001f)
        assertTrue(up[0].all(Float::isFinite))
        assertTrue(up[0].sumOf { abs(it.toDouble()) } <= 1.00001)
        val stereo = ConvolutionImpulseResponse.perChannel(48_000, listOf(floatArrayOf(.5f, .25f), floatArrayOf(0f, .25f)))
        val downmix = ConvolutionWav.forPlayback(stereo, 48_000, 1).single()
        assertArrayEquals(floatArrayOf(.25f, .25f), downmix, .00001f)
        val loud = ConvolutionImpulseResponse.mono(48_000, floatArrayOf(1f, 1f))
        assertArrayEquals(floatArrayOf(.5f, .5f), ConvolutionWav.forPlayback(loud, 48_000, 1).single(), .00001f)
        assertTrue(ConvolutionWav.safeAttenuationDb(loud) < -6f)
    }

    @Test
    fun privateCodecRoundTripWithoutAlteringOriginalTaps() {
        val original = StudioImpulse("headphone.wav", ConvolutionImpulseResponse.mono(48_000, floatArrayOf(.9f, -.3f)), enabled = false)
        val bytes = ByteArrayOutputStream().also { ConvolutionStudioCodec.write(it, original) }.toByteArray()
        val restored = ConvolutionStudioCodec.read(ByteArrayInputStream(bytes))
        assertEquals(original.name, restored.name)
        assertEquals(original.enabled, restored.enabled)
        assertEquals(original.response.channels, restored.response.channels)
        assertRejected { ConvolutionStudioCodec.read(ByteArrayInputStream(bytes + 0.toByte())) }
    }

    @Test
    fun fftStereoKernelsDoNotLeakBetweenChannels() {
        val left = FloatArray(513).also { it[0] = .25f; it[511] = .5f }
        val right = FloatArray(513).also { it[0] = -.125f; it[512] = .75f }
        val processor = ImportedFirStage(listOf(left, right))
        val first = processor.process(floatArrayOf(1f, 1f)).copyOf()
        val tail = processor.process(FloatArray(512 * 2))
        assertArrayEquals(floatArrayOf(.25f, -.125f), first, .00001f)
        assertEquals(.5f, tail[(511 - 1) * 2], .00001f)
        assertEquals(0f, tail[(511 - 1) * 2 + 1], .00001f)
        assertEquals(0f, tail[(512 - 1) * 2], .00001f)
        assertEquals(.75f, tail[(512 - 1) * 2 + 1], .00001f)
        processor.reset()
        assertTrue(processor.process(FloatArray(100)).all { abs(it) < .00001f })
    }

    @Test
    fun activeFirActuallyAppliesImpulseAndDrainsTailButBypassDoesNot() {
        val engine = FirRealtimeDspEngine()
        val response = ConvolutionImpulseResponse.perChannel(48_000, listOf(floatArrayOf(.25f, .5f), floatArrayOf(.5f, -.25f)))
        val enabled = EqualizerSettings(enabled = true, limiterEnabled = false, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, externalImpulse = response)
        try {
            engine.configure(48_000, 2)
            engine.setSettings(enabled)
            assertArrayEquals(floatArrayOf(.25f, .5f), engine.process(floatArrayOf(1f, 1f)), .00001f)
            assertArrayEquals(floatArrayOf(.5f, -.25f), engine.drain(), .00001f)
            assertTrue(engine.drain().isEmpty())
            engine.reset()
            engine.setSettings(enabled.copy(enabled = false))
            assertArrayEquals(floatArrayOf(.2f, -.1f), engine.process(floatArrayOf(.2f, -.1f)), .00001f)
            assertTrue(engine.drain().isEmpty())
        } finally { engine.close() }
    }

    @Test
    fun projectionOnlyTouchesEnabledFirAndNeverPersistsInTrackCodec() {
        val impulse = StudioImpulse("a.wav", ConvolutionImpulseResponse.mono(48_000, floatArrayOf(.5f)), true)
        val fir = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE)
        assertSame(impulse.response, fir.withStudioImpulse(impulse).externalImpulse)
        assertNull(fir.copy(enabled = false).withStudioImpulse(impulse).externalImpulse)
        assertNull(fir.withEngine(AudioEngineType.NOTHING_DSP).withStudioImpulse(impulse).externalImpulse)
        assertNull(fir.withStudioImpulse(impulse.copy(enabled = false)).externalImpulse)
        assertNull(EqualizerSettingsCodec.decode(EqualizerSettingsCodec.encode(fir.withStudioImpulse(impulse))).externalImpulse)
    }

    private fun assertRejected(action: () -> Unit) {
        try {
            action()
            fail("Invalid WAV or impulse should not be accepted")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }

    private fun wav(encoding: Int, bits: Int, channels: Int, rate: Int, samples: ByteArray, extra: Boolean = false): ByteArray {
        val block = channels * (bits / 8)
        val extraBytes = if (extra) 10 else 0
        val padded = samples.size + samples.size % 2
        return ByteBuffer.allocate(44 + padded + extraBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(capacity() - 8); put("WAVE".toByteArray())
            if (extra) { put("JUNK".toByteArray()); putInt(1); put(16.toByte()); put(0.toByte()) }
            put("fmt ".toByteArray()); putInt(16); putShort(encoding.toShort()); putShort(channels.toShort())
            putInt(rate); putInt(rate * block); putShort(block.toShort()); putShort(bits.toShort())
            put("data".toByteArray()); putInt(samples.size); put(samples)
            if (samples.size % 2 != 0) put(0.toByte())
        }.array()
    }
}
