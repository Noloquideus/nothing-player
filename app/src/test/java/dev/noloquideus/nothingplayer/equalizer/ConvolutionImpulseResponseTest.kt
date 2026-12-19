package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ConvolutionImpulseResponseTest {
    @Test
    fun monoKernel_isCopiedAndCanBeAppliedToAnyPcmChannel() {
        val source = floatArrayOf(.5f, .25f)
        val response = ConvolutionImpulseResponse.mono(0, source)
        source[0] = 99f

        assertEquals(listOf(.5f, .25f), response.channels.single())
        assertEquals(floatArrayOf(.5f, .25f).toList(), response.tapsForChannel(1, 2).toList())
    }

    @Test
    fun identity_hasOneUnitTapPerChannel() {
        val response = ConvolutionImpulseResponse.identity(48_000, 2)

        assertEquals(48_000, response.sampleRate)
        assertEquals(listOf(listOf(1f), listOf(1f)), response.channels)
    }

    @Test
    fun oversizedKernel_isRejectedBeforePlayback() {
        assertThrows(IllegalArgumentException::class.java) {
            ConvolutionImpulseResponse.mono(
                sampleRate = 48_000,
                taps = FloatArray(ConvolutionImpulseResponse.MAX_TAP_COUNT + 1),
            )
        }
    }
}
