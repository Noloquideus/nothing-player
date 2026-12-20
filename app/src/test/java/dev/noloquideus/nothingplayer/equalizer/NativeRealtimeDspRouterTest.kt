package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertTrue
import org.junit.Test


class NativeRealtimeDspRouterTest {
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


    private fun waitForBoost(router: NativeRealtimeDspRouter, input: FloatArray, baseline: Double): Boolean {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            if (tailPower(router.process(input)) > baseline * 1.3) return true
            Thread.sleep(20)
        }
        return false
    }
}
