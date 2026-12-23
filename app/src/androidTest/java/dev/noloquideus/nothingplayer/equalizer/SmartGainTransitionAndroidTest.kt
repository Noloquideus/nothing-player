package dev.noloquideus.nothingplayer.equalizer

import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.noloquideus.nothingplayer.playback.LoudnessSample
import dev.noloquideus.nothingplayer.playback.SmartGainAudioProcessor
import dev.noloquideus.nothingplayer.playback.SmartGainMode
import dev.noloquideus.nothingplayer.playback.SmartGainPlanner
import dev.noloquideus.nothingplayer.playback.SmartGainSafetyController
import dev.noloquideus.nothingplayer.playback.SmartGainSettings
import dev.noloquideus.nothingplayer.playback.SmartGainSource
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Synthetic PCM, real app DSP. No playback, device volume or user settings touched. */
@RunWith(AndroidJUnit4::class)
class SmartGainTransitionAndroidTest {
    @Test fun queuedBoostWaitsForProtectedPcm() = DspRuntimeStatusRegistry.offlineDiagnostics({}) {
        val rate = 48_000
        val initial = EqualizerSettings(enabled = true, limiterEnabled = false)
        val boosted = initial.copy(preampDb = 6f, gains = List(10) { if (it == 4) 1f else 0f })
        val prefs = SmartGainSettings(SmartGainMode.TRACK)
        val plan = SmartGainPlanner.plan(prefs, LoudnessSample(-30f, -12f, 1000), SmartGainPlanner.headroom(initial, rate), SmartGainSource.TRACK)
            .copy(plannedEqualizer = initial, plannedPreferences = prefs)
        val router = NativeRealtimeDspRouter()
        val gain = SmartGainAudioProcessor()
        val safety = SmartGainSafetyController()
        var requested = initial
        var protected: EqualizerSettings? = null
        try {
            router.setSettings(initial)
            router.configure(rate, 2)
            gain.gainProvider = { safety.command(plan, prefs, requested, router.gainConfiguration(), it) }
            gain.onCommandProcessed = { protected = it.protectedConfiguration }
            router.settingsReadyForAudio = { it == protected }
            gain.configure(AudioProcessor.AudioFormat(rate, 2, C.ENCODING_PCM_FLOAT))
            gain.flush()
            var frame = 0
            fun input(): FloatArray {
                val bytes = ByteBuffer.allocateDirect(256 * 2 * 4).order(ByteOrder.nativeOrder())
                repeat(256) {
                    val sample = (.25 * sin(frame++ * 2.0 * PI * 1000 / rate)).toFloat()
                    bytes.putFloat(sample).putFloat(sample)
                }
                bytes.flip()
                gain.queueInput(bytes)
                val output = gain.output.order(ByteOrder.nativeOrder())
                return FloatArray(output.remaining() / 4) { output.float }
            }
            repeat(100) { router.process(input()) }
            val oldGainBlock = input()
            requested = boosted
            router.setSettings(boosted)
            // Config changes between gain and DSP: the buffered unprotected block must use old DSP.
            router.process(oldGainBlock)
            assertNotEquals(boosted.acceptedForRuntime(rate), router.gainConfiguration().current)
            var peak = 0f
            val deadline = System.nanoTime() + 2_000_000_000L
            do {
                val result = router.process(input())
                result.forEach { peak = maxOf(peak, abs(it)) }
                if (router.gainConfiguration().current == boosted.acceptedForRuntime(rate)) break
                Thread.sleep(2)
            } while (System.nanoTime() < deadline)
            assertEquals("Protected requested DSP was never installed", boosted.acceptedForRuntime(rate), router.gainConfiguration().current)
            repeat(40) { router.process(input()).forEach { peak = maxOf(peak, abs(it)) } }
            Log.i("SmartGainTransition", "Protected 6dB preamp + EQ switch, synthetic PCM peak=$peak")
            assertTrue("Synthetic protected transition clipped", peak < 1f)
        } finally { router.close(); gain.reset() }
    }
}
