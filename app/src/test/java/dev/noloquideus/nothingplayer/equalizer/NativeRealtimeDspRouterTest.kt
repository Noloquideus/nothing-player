package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertTrue
import org.junit.Test


class NativeRealtimeDspRouterTest {
    @Test fun queuedDspChangeWaitsForUpstreamProtectiveGainToken() {
        val router = NativeRealtimeDspRouter()
        try {
            val initial = EqualizerSettings(enabled = true, limiterEnabled = false)
            router.setSettings(initial)
            router.configure(48_000, 2)
            val pcm = FloatArray(1024) { .1f }
            repeat(3) { router.process(pcm) }
            val stronger = initial.copy(preampDb = 6f)
            var protected: EqualizerSettings? = null
            router.settingsReadyForAudio = { it == protected }
            router.setSettings(stronger)
            repeat(3) { router.process(pcm) }
            assertTrue("Router installed unprotected settings", router.gainConfiguration().current != stronger)
            protected = stronger
            val deadline = System.currentTimeMillis() + 2_000L
            while (System.currentTimeMillis() < deadline && router.gainConfiguration().current != stronger) {
                router.process(pcm)
                Thread.sleep(5)
            }
            assertTrue("Protected DSP settings never applied", router.gainConfiguration().current == stronger)
        } finally { router.close() }
    }

    @Test
    fun seekDoesNotCancelPendingEngineSwitch() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatSotf())
            val input = sine()
            val baseline = tailPower(router.process(input))
            router.setSettings(boostedFir())
            router.reset()
            val switched = waitForBoost(router, input, baseline)
            assertTrue("Seek cancelled the pending FIR engine switch", switched)
        } finally {
            router.close()
        }
    }


    @Test
    fun liveGainChangeAppliesWithoutWaitingForEngineRebuild() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatSotf())
            val input = sine()
            val baseline = tailPower(router.process(input))
            router.setSettings(flatSotf().copy(gains = List(10) { if (it == 5) .5f else 0f }))
            val boosted = tailPower(router.process(input))
            assertTrue("EQ gain waited for a full DSP rebuild", boosted > baseline * 1.3)
        } finally {
            router.close()
        }
    }


    @Test
    fun unchangedSettingsKeepCurrentEngine() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val settings = flatSotf().copy(gains = List(10) { if (it == 5) .5f else 0f })
            router.setSettings(settings)
            val input = sine()
            val first = tailPower(router.process(input))
            router.setSettings(settings)
            val second = tailPower(router.process(input))
            assertTrue("Unchanged settings dropped EQ", first > 0.0 && second > first * 0.7)
        } finally {
            router.close()
        }
    }


    @Test
    fun rapidFirGainChangesSettleOnLatestCurve() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatFir())
            val input = sine()
            val baseline = tailPower(router.process(input))
            repeat(12) { step ->
                val gain = (step + 1) / 24f
                router.setSettings(flatFir().copy(gains = List(10) { if (it == 5) gain else 0f }))
            }
            val settled = waitForBoost(router, input, baseline)
            assertTrue("Latest FIR curve was not applied after rapid slider updates", settled)
        } finally {
            router.close()
        }
    }


    @Test
    fun engineSwitchDoesNotInsertASilentGap() {
        PcmOwnerCoordinator.reset()
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatSotf())
            val input = FloatArray(4_800) { 0.2f }
            repeat(4) { router.process(input) }
            router.setSettings(boostedFir())
            var silentBlocks = 0
            var minPeak = 1f
            val deadline = System.currentTimeMillis() + 5_000
            var sawFir = false
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(input)
                if (output.isEmpty()) continue
                val peak = output.maxOf { kotlin.math.abs(it) }
                if (peak < minPeak) minPeak = peak
                if (peak < 0.02f) silentBlocks++
                if (peak > 0.15f && PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE) sawFir = true
                if (sawFir && silentBlocks == 0 && PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE) break
                Thread.sleep(10)
            }
            assertTrue("Engine switch inserted silent PCM blocks: silent=$silentBlocks minPeak=$minPeak sawFir=$sawFir active=${PcmOwnerCoordinator.active}", silentBlocks == 0)
            assertTrue("FIR engine never became active after the switch", sawFir)
        } finally {
            router.close()
            PcmOwnerCoordinator.reset()
        }
    }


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


    @Test
    fun shortBlocksSurviveBidirectionalEngineSwitch() {
        PcmOwnerCoordinator.reset()
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatSotf())
            val shortBlock = FloatArray(128) { 0.2f }
            repeat(8) { router.process(shortBlock) }
            router.setSettings(flatFir())
            waitForEngine(router, shortBlock, AudioEngineType.FIR_CONVOLUTION_ENGINE)
            router.setSettings(flatSotf())
            waitForEngine(router, shortBlock, AudioEngineType.SOTF_DSP_ENGINE)
            val output = router.process(shortBlock)
            assertTrue(output.maxOf { kotlin.math.abs(it) } > 0.05f)
        } finally {
            router.close()
            PcmOwnerCoordinator.reset()
        }
    }


    @Test
    fun seekDuringPreparationKeepsAudibleOutput() {
        PcmOwnerCoordinator.reset()
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flatSotf())
            val input = FloatArray(512) { 0.2f }
            repeat(4) { router.process(input) }
            router.setSettings(boostedFir())
            router.reset()
            waitForEngine(router, input, AudioEngineType.FIR_CONVOLUTION_ENGINE)
            val output = router.process(input)
            assertTrue(output.maxOf { kotlin.math.abs(it) } > 0.05f)
        } finally {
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


    private fun flatFir() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE,
        limiterEnabled = false,
    )


    private fun boostedFir() = flatFir().copy(gains = List(10) { if (it == 5) .5f else 0f })


    private fun sine() = FloatArray(24_000) { index ->
        (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
    }


    private fun tailPower(output: FloatArray) = output.takeLast(4_800).map { it * it }.average()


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


    private fun waitForBoost(router: NativeRealtimeDspRouter, input: FloatArray, baseline: Double): Boolean {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            if (tailPower(router.process(input)) > baseline * 1.3) return true
            Thread.sleep(20)
        }
        return false
    }
}
