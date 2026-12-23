package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertTrue
import org.junit.Test


class DspRouterMedia3HandoffTest {
    @Test
    fun audioFxToNothingDspHandsPcmOwnershipBack() {
        PcmOwnerCoordinator.reset()
        val router = NativeRealtimeDspRouter()
        val processor = ParametricEqAudioProcessor()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatSotf())
            val input = FloatArray(512) { 0.2f }
            repeat(4) { router.process(input) }
            router.setSettings(flatAudioFx())
            waitForEngine(router, input, AudioEngineType.ANDROID_AUDIO_FX)
            processor.setSettings(flatNothing().copy(preampDb = 6f, limiterEnabled = false))
            processor.configure(androidx.media3.common.audio.AudioProcessor.AudioFormat(48_000, 2, androidx.media3.common.C.ENCODING_PCM_FLOAT))
            router.setSettings(flatNothing())
            val deadline = System.currentTimeMillis() + 5_000
            var owned = false
            while (System.currentTimeMillis() < deadline) {
                router.process(input)
                processor.setSettings(flatNothing().copy(preampDb = 6f, limiterEnabled = false))
                if (PcmOwnerCoordinator.active == AudioEngineType.NOTHING_DSP) {
                    owned = true
                    break
                }
                Thread.sleep(10)
            }
            assertTrue("Nothing DSP never regained PCM ownership after AudioFX; active=${PcmOwnerCoordinator.active}", owned)
            val status = DspRuntimeStatusRegistry.statuses.value[AudioEngineType.NOTHING_DSP]
            assertTrue("Nothing DSP stayed idle after AudioFX: ${status?.state} ${status?.message}", status?.message?.contains("idle") != true)
        } finally {
            processor.reset()
            router.close()
            PcmOwnerCoordinator.reset()
        }
    }


    private fun flatNothing() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.NOTHING_DSP,
        limiterEnabled = false,
    )


    private fun flatAudioFx() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.ANDROID_AUDIO_FX,
        limiterEnabled = false,
    )


    private fun flatSotf() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.SOTF_DSP_ENGINE,
        limiterEnabled = false,
    )


    private fun waitForEngine(router: NativeRealtimeDspRouter, input: FloatArray, engine: AudioEngineType) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            val output = router.process(input)
            if (output.isEmpty()) {
                Thread.sleep(10)
                continue
            }
            val peak = output.maxOf { kotlin.math.abs(it) }
            if (PcmOwnerCoordinator.active == engine && peak > 0.05f) return
            Thread.sleep(10)
        }
        throw AssertionError("Engine $engine did not become active with audible PCM; active=${PcmOwnerCoordinator.active}")
    }


}
