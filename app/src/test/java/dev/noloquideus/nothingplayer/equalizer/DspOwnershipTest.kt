package dev.noloquideus.nothingplayer.equalizer

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class DspOwnershipTest {
    @Before
    fun resetOwner() {
        PcmOwnerCoordinator.reset()
    }


    @After
    fun clearOwner() {
        PcmOwnerCoordinator.reset()
    }


    @Test
    fun processDoesNotOverlapSetSettingsOrRunAfterClose() {
        val created = CopyOnWriteArrayList<GuardEngine>()
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.engineFactory = { type ->
                GuardEngine(type).also { created += it }
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(4) { router.process(input) }
            val running = AtomicBoolean(true)
            val audio = Thread {
                while (running.get()) {
                    router.process(input)
                    router.latencySamples()
                    router.activeFilterCount()
                }
            }
            audio.start()
            repeat(40) { step ->
                val engine = if (step % 2 == 0) AudioEngineType.FIR_CONVOLUTION_ENGINE else AudioEngineType.NOTHING_DSP
                router.setSettings(nothing.copy(selectedEngine = engine, gains = List(10) { if (it == 5) (step % 5) / 10f else 0f }))
                if (step % 7 == 0) router.reset()
                Thread.sleep(5)
            }
            running.set(false)
            audio.join(2_000)
            created.forEach { engine ->
                assertFalse("process overlapped setSettings on ${engine.name}", engine.overlap.get())
                assertFalse("process ran after close on ${engine.name}", engine.processAfterClose.get())
            }
        } finally {
            router.close()
        }
        created.forEach { engine ->
            assertEquals("engine ${engine.name} closed ${engine.closeCount.get()} times", 1, engine.closeCount.get())
            assertFalse("process ran after close on ${engine.name}", engine.processAfterClose.get())
        }
    }


    @Test
    fun closeDuringEnginePreparationClosesThePreparedEngine() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val created = CopyOnWriteArrayList<GuardEngine>()
        val router = NativeRealtimeDspRouter()
        router.configure(48_000, 2)
        router.engineFactory = { type ->
            GuardEngine(type, configureEntered = entered, configureRelease = release).also { created += it }
        }
        val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
        router.setSettings(nothing)
        router.process(FloatArray(256) { 0.2f })
        router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
        assertTrue(entered.await(2, TimeUnit.SECONDS))
        val closer = Thread { router.close() }
        closer.start()
        Thread.sleep(30)
        release.countDown()
        closer.join(2_000)
        assertFalse(closer.isAlive)
        created.filter { it.name == AudioEngineType.FIR_CONVOLUTION_ENGINE.name }.forEach { engine ->
            assertEquals("prepared engine closed ${engine.closeCount.get()} times", 1, engine.closeCount.get())
        }
    }


    @Test
    fun staleInitialEngineIsNotActivatedAfterSettingsChange() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val created = CopyOnWriteArrayList<GuardEngine>()
        val router = NativeRealtimeDspRouter()
        router.engineFactory = { type ->
            GuardEngine(type, configureEntered = entered, configureRelease = release).also { created += it }
        }
        val first = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 0f)
        router.setSettings(first)
        val configuring = Thread { router.configure(48_000, 2) }
        configuring.start()
        assertTrue(entered.await(2, TimeUnit.SECONDS))
        router.setSettings(first.copy(preampDb = 6f))
        release.countDown()
        configuring.join(2_000)
        val deadline = System.currentTimeMillis() + 2_000
        while (System.currentTimeMillis() < deadline && created.none { it.settings.preampDb == 6f && it.closeCount.get() == 0 }) {
            router.process(FloatArray(256) { 0.1f })
            Thread.sleep(10)
        }
        assertTrue("Router activated an engine with stale settings", created.any { it.settings.preampDb == 6f && it.closeCount.get() == 0 })
        router.close()
    }


    @Test
    fun failedPreAudioReplacementKeepsThePreviousEngineRequest() {
        val created = CopyOnWriteArrayList<GuardEngine>()
        val failFir = AtomicBoolean(true)
        val router = NativeRealtimeDspRouter()
        try {
            router.engineFactory = { type ->
                GuardEngine(type, failConfigure = type == AudioEngineType.FIR_CONVOLUTION_ENGINE && failFir.get()).also { created += it }
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(nothing)
            router.configure(48_000, 2)
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            router.process(FloatArray(256) { 0.2f })
            assertEquals(AudioEngineType.NOTHING_DSP, PcmOwnerCoordinator.active)
            assertTrue(created.any { it.name == AudioEngineType.NOTHING_DSP.name && it.closeCount.get() == 0 })
            failFir.set(false)
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, preampDb = 1f))
            val deadline = System.currentTimeMillis() + 2_000
            while (System.currentTimeMillis() < deadline && created.none { it.name == AudioEngineType.FIR_CONVOLUTION_ENGINE.name && it.closeCount.get() == 0 && it.settings.preampDb == 1f }) {
                router.process(FloatArray(256) { 0.2f })
                Thread.sleep(10)
            }
            assertTrue("Failed replacement kept the new engine request on the previous DSP", created.any { it.name == AudioEngineType.FIR_CONVOLUTION_ENGINE.name && it.closeCount.get() == 0 && it.settings.preampDb == 1f })
            val activeDeadline = System.currentTimeMillis() + 2_000
            while (System.currentTimeMillis() < activeDeadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                router.process(FloatArray(256) { 0.2f })
                Thread.sleep(10)
            }
            assertEquals(AudioEngineType.FIR_CONVOLUTION_ENGINE, PcmOwnerCoordinator.active)
        } finally {
            router.close()
        }
    }


    @Test
    fun formatChangeDoesNotRestoreAnIncompatiblePreviousEngine() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val created = CopyOnWriteArrayList<GuardEngine>()
        val router = NativeRealtimeDspRouter()
        try {
            val blockedFir = AtomicBoolean(true)
            router.engineFactory = { type ->
                val engine = if (type == AudioEngineType.FIR_CONVOLUTION_ENGINE && blockedFir.compareAndSet(true, false)) {
                    GuardEngine(type, configureEntered = entered, configureRelease = release)
                } else {
                    GuardEngine(type)
                }
                created += engine
                engine
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(nothing)
            router.configure(48_000, 2)
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val switching = Thread { router.process(FloatArray(256) { 0.2f }) }
            switching.start()
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            router.configure(44_100, 2)
            release.countDown()
            switching.join(2_000)
            assertFalse(switching.isAlive)
            val closeDeadline = System.currentTimeMillis() + 2_000
            while (System.currentTimeMillis() < closeDeadline && created.any { it.sampleRate == 48_000 && it.closeCount.get() == 0 }) {
                Thread.sleep(10)
            }
            created.filter { it.sampleRate == 48_000 }.forEach { engine ->
                assertEquals("engine configured for the old format stayed open", 1, engine.closeCount.get())
            }
            assertTrue(created.any { it.sampleRate == 44_100 && it.closeCount.get() == 0 })
        } finally {
            router.close()
        }
    }


    @Test
    fun closeDuringBlockedProcessWaitsAndClosesOnce() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val created = CopyOnWriteArrayList<GuardEngine>()
        val router = NativeRealtimeDspRouter()
        router.configure(48_000, 2)
        router.engineFactory = { type ->
            GuardEngine(type, entered, release).also { created += it }
        }
        router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false))
        val input = FloatArray(256) { 0.15f }
        val audio = Thread { router.process(input) }
        audio.start()
        assertTrue(entered.await(2, TimeUnit.SECONDS))
        val closer = Thread { router.close() }
        closer.start()
        Thread.sleep(30)
        created.forEach { engine ->
            assertEquals("close ran while process was still inside the engine", 0, engine.closeCount.get())
        }
        release.countDown()
        audio.join(2_000)
        closer.join(2_000)
        created.forEach { engine ->
            assertEquals(1, engine.closeCount.get())
            assertFalse(engine.processAfterClose.get())
        }
    }


    private class GuardEngine(
        private val type: AudioEngineType,
        private val entered: CountDownLatch? = null,
        private val release: CountDownLatch? = null,
        private val configureEntered: CountDownLatch? = null,
        private val configureRelease: CountDownLatch? = null,
        private val failConfigure: Boolean = false,
    ) : RealtimeDspEngine {
        override val name: String = type.name
        val overlap = AtomicBoolean(false)
        val processAfterClose = AtomicBoolean(false)
        val closeCount = AtomicInteger(0)
        private val busy = AtomicInteger(0)
        private val closed = AtomicBoolean(false)
        @Volatile var settings = EqualizerSettings()
            private set
        @Volatile var sampleRate = 0
            private set


        override fun configure(sampleRate: Int, channels: Int) {
            this.sampleRate = sampleRate
            configureEntered?.countDown()
            configureRelease?.await(2, TimeUnit.SECONDS)
            if (failConfigure) error("configure failed")
        }


        override fun setSettings(settings: EqualizerSettings) {
            if (busy.get() > 0) overlap.set(true)
            this.settings = settings
        }


        override fun process(input: FloatArray): FloatArray {
            val output = FloatArray(input.size)
            processInto(input, output)
            return output
        }


        override fun processInto(input: FloatArray, output: FloatArray): Int {
            if (closed.get()) processAfterClose.set(true)
            if (busy.incrementAndGet() > 1) overlap.set(true)
            try {
                entered?.countDown()
                release?.await(2, TimeUnit.SECONDS)
                val count = minOf(input.size, output.size)
                input.copyInto(output, endIndex = count)
                return count
            } finally {
                busy.decrementAndGet()
            }
        }


        override fun reset() = Unit


        override fun close() {
            closed.set(true)
            closeCount.incrementAndGet()
        }
    }
}
